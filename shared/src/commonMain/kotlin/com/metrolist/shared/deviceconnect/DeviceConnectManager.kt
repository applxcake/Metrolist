/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * DeviceConnect manager (shared). Orchestrates:
 *  - a local WebSocket server (accepts peer links),
 *  - LAN service discovery (finds peers),
 *  - the encrypted ECDH + account-proof handshake,
 *  - heartbeat + logging for the debug UI.
 */

package com.metrolist.shared.deviceconnect

import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.Logger
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.ClientWebSocketSession
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.url
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.consumeEach
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.milliseconds

/** Log severity for [LogEntry]; DEBUG is wire-level frame/ping tracing. */
internal const val DEVICE_CONNECT_MAX_FRAME_BYTES = 256L * 1024

enum class LogLevel { DEBUG, INFO, WARN, ERROR }

/** Timestamped, leveled log entry surfaced in the Device Connect debug sheet. */
data class LogEntry(
    val level: LogLevel,
    val timestamp: String,
    val message: String,
) {
    val formatted: String
        get() = "$timestamp • $message"
}

class DeviceConnectManager {
    enum class PeerState {
        DISCOVERED,
        CONNECTING,
        HANDSHAKING,
        CONNECTED,
        APPROVAL_REQUIRED,
        ACCOUNT_MISMATCH,
        DISCONNECTED,
        ERROR,
    }

    data class PeerDevice(
        val id: String,
        val name: String,
        val host: String,
        val port: Int,
        val state: PeerState,
        val model: String = "",
        val isActive: Boolean = false,
        val pairingCode: String = "",
        val connectionId: String? = null,
    ) {
        internal fun matchesPendingApproval(current: PeerDevice): Boolean =
            connectionId != null && connectionId == current.connectionId &&
                state == PeerState.APPROVAL_REQUIRED && current.state == PeerState.APPROVAL_REQUIRED &&
                pairingCode == current.pairingCode
    }

    data class State(
        val enabled: Boolean = false,
        val localDeviceId: String = "",
        val localDeviceName: String = "",
        val serverRunning: Boolean = false,
        val serverPort: Int = 0,
        val localAddress: String = "",
        val requiresPermission: Boolean = false,
        val anonymous: Boolean = false,
        val peers: List<PeerDevice> = emptyList(),
        val log: List<LogEntry> = emptyList(),
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    private var context: Any? = null
    private var server: LocalDeviceServer? = null
    private var discovery: DeviceDiscoveryController? = null
    private var httpClient: HttpClient? = null

    private val peerById = mutableMapOf<String, PeerDevice>()

    // Keyed by connectionId for live links. Accessed via stateMutex for mutations
    // and from scope coroutines for reads (benign races on Native).
    private val connections = mutableMapOf<String, PeerSession>()

    private var connectionCounter = 0
    private val connectionSlots = Semaphore(MAX_CONNECTIONS)
    private val lifecycleMutex = Mutex()
    private val stateMutex = Mutex()

    private var account: DeviceConnectAccount? = null
    private var accountHints: Map<String, String> = emptyMap()

    // Written from the UI thread (updateDeviceName) and read from scope coroutines
    // (Dispatchers.Default), so visibility must be guaranteed.
    @Volatile
    private var localInfo: DeviceInfoPayload? = null

    suspend fun enable(context: Any?) {
        lifecycleMutex.withLock {
            disposeLocked()
            this.context = context
            val account = AccountIdentity.account()
            this.account = account
            this.accountHints = AccountIdentity.accountHints(account)
            val anonymous = account.anonymous
            if (anonymous) {
                logInfo("Open mode: not signed in — any nearby device can pair on this LAN.")
            } else {
                logInfo("Account mode: only devices on the same YouTube Music account can pair.")
            }
            val local = buildLocalDeviceInfo(isActive = true)
            this.localInfo = local
            // Always bind a fresh port (0 = OS picks) to avoid colliding with a lingering
            // socket from a previous session that may still be in TIME_WAIT.
            val actualPort = startServer(0)
            if (actualPort <= 0) {
                logError("Failed to start local server.")
                return@withLock
            }

            startDiscovery(local.deviceName, actualPort)
            startHeartbeat()

            stateMutex.withLock {
                _state.value =
                    _state.value.copy(
                        enabled = true,
                        anonymous = anonymous,
                        localDeviceId = local.deviceId,
                        localDeviceName = local.deviceName,
                        serverRunning = true,
                        serverPort = actualPort,
                        localAddress = getLocalIpV4Address().orEmpty(),
                    )
            }
            logInfo("DeviceConnect enabled on port $actualPort (id=${local.deviceId}).")
        }
    }

    fun disable() {
        scope.launch { dispose() }
        logInfo("DeviceConnect disabled.")
    }

    /** Synchronous teardown; safe to call from [release] via runBlocking. */
    private suspend fun dispose() = lifecycleMutex.withLock { disposeLocked() }

    private suspend fun disposeLocked() {
        val sessions =
            stateMutex.withLock {
                connections.values.toList().also { connections.clear() }
            }
        sessions.forEach { it.close() }
        server?.stop()
        server = null
        discovery?.unregisterService()
        discovery?.stopDiscovery()
        discovery = null
        httpClient?.close()
        httpClient = null
        stateMutex.withLock {
            peerById.clear()
            _state.value =
                _state.value.copy(
                    enabled = false,
                    serverRunning = false,
                    serverPort = 0,
                    localAddress = "",
                    peers = emptyList(),
                )
        }
    }

    /** Connect to a discovered peer by device id. */
    fun connectToDiscovered(deviceId: String) {
        scope.launch {
            val peer = stateMutex.withLock { peerById[deviceId] } ?: return@launch
            if (peer.state != PeerState.CONNECTED && peer.state != PeerState.CONNECTING) {
                connectTo(peer.host, peer.port, deviceId, peer.name)
            }
        }
    }

    /** Loopback self-test: connect to our own local server over localhost. */
    fun loopbackTest() {
        if (!_state.value.serverRunning) {
            logWarn("Start DeviceConnect before running the loopback test.")
            return
        }
        scope.launch {
            logInfo("Loopback test: connecting to self over 127.0.0.1:${_state.value.serverPort} ...")
            connectTo("127.0.0.1", _state.value.serverPort, "loopback-self", "Loopback")
        }
    }

    fun approve(peer: PeerDevice) {
        val connectionId = peer.connectionId ?: return
        scope.launch {
            val session =
                stateMutex.withLock {
                    connections[connectionId]?.takeIf { peer.matchesPendingApproval(it.device) }
                }
            session?.approve()
        }
    }

    fun disconnect(deviceId: String) {
        scope.launch {
            // A peer may be keyed by its mDNS service id (discovered) or its handshake
            // device id (connected); match either, and fall back to host:port.
            val sessions =
                stateMutex.withLock {
                    val peer = peerById[deviceId]
                    val targetHost = peer?.host
                    val targetPort = peer?.port
                    connections.values.filter {
                        it.device.id == deviceId ||
                            (targetHost != null && targetPort != 0 && it.device.host == targetHost && it.device.port == targetPort)
                    }
                }
            sessions.forEach { it.close() }
        }
    }

    /** Re-run discovery/registration to pick up peers that may have appeared or changed. */
    fun rescan() {
        val running = _state.value.serverRunning
        val port = _state.value.serverPort
        val info = localInfo
        if (!running || port <= 0 || info == null) {
            logWarn("Start DeviceConnect before rescanning.")
            return
        }
        scope.launch {
            logInfo("Rescanning for devices…")
            discovery?.stopDiscovery()
            discovery?.unregisterService()
            discovery = null
            startDiscovery(info.deviceName, port)
        }
    }

    // -------------------------------------------------------------------------
    // Server / discovery
    // -------------------------------------------------------------------------

    private fun startServer(port: Int): Int {
        // Stop any prior server first so re-enabling never leaks an EmbeddedServer.
        server?.stop()
        server = null
        val srv = LocalDeviceServer()
        val actual =
            try {
                srv.start(port) { channel -> handleIncomingChannel(channel) }
            } catch (e: Exception) {
                logError("Server error: ${e.message}", e)
                return -1
            }
        server = srv
        return actual
    }

    private fun startDiscovery(
        instanceName: String,
        port: Int,
    ) {
        if (context == null) {
            logWarn("No context available for discovery.")
            return
        }
        try {
            val controller =
                DeviceDiscoveryController(context!!) { message, throwable ->
                    logWarn(message, throwable)
                }
            controller.registerService("Metrolist-$instanceName", port)
            controller.startDiscovery(
                onFound = { device ->
                    scope.launch { onDeviceDiscovered(device) }
                },
                onLost = { device ->
                    scope.launch { onDeviceLost(device) }
                },
            )
            discovery = controller
            logInfo("Service discovery started.")
        } catch (e: Exception) {
            logError("Discovery error: ${e.message}", e)
        }
    }

    private suspend fun onDeviceDiscovered(device: DiscoveredDevice) {
        stateMutex.withLock {
            val existing = peerById[device.deviceId]
            peerById[device.deviceId] =
                (existing ?: PeerDevice(device.deviceId, device.deviceName, device.host, device.port, PeerState.DISCOVERED))
                    .copy(
                        name = device.deviceName.ifBlank { device.serviceName },
                        host = device.host,
                        port = device.port,
                    )
            rebuildPeers()
        }
        logInfo("Discovered ${device.deviceName} @ ${device.host}:${device.port}")
    }

    private suspend fun onDeviceLost(device: DiscoveredDevice) {
        stateMutex.withLock {
            peerById.remove(device.deviceId)
            // Also drop any connection-derived entry for the same host:port (the handshake
            // device id differs from the mDNS service id).
            if (device.port != 0) {
                val dup =
                    peerById.entries.firstOrNull {
                        it.value.host == device.host && it.value.port == device.port
                    }
                if (dup != null) peerById.remove(dup.key)
            }
            rebuildPeers()
        }
        logInfo("Lost ${device.deviceName}")
    }

    private suspend fun handleIncomingChannel(channel: DeviceChannel) {
        val connId = nextConnectionId("in")
        val remote = channel.remoteHost
        if (!connectionSlots.tryAcquire()) {
            logWarn("[$connId] rejecting incoming WebSocket from ${remote ?: "unknown"}: limit ($MAX_CONNECTIONS) reached.")
            channel.close()
            return
        }
        logInfo("[$connId] incoming WebSocket from ${remote ?: "unknown address"} (connection accepted).")
        val placeholder =
            PeerDevice(
                id = connId,
                name = "Incoming",
                host = remote ?: "",
                port = 0,
                state = PeerState.HANDSHAKING,
            )
        val session =
            runCatching { PeerSession(connId, placeholder, channel, isIncoming = true) }
                .getOrElse {
                    connectionSlots.release()
                    channel.close()
                    return
                }
        stateMutex.withLock { connections[connId] = session }
        session.start()
        // Keep this coroutine (and the Ktor webSocket block that invoked us) alive until
        // the link is torn down. If we returned here, Ktor would close the session.
        session.awaitClosed()
    }

    private suspend fun connectTo(
        host: String,
        port: Int,
        deviceId: String,
        deviceName: String,
    ) {
        val client = httpClient ?: createDeviceConnectHttpClient().also { httpClient = it }
        val connId = nextConnectionId("out")
        if (!connectionSlots.tryAcquire()) {
            logWarn("[$connId] rejecting outgoing connection: limit ($MAX_CONNECTIONS) reached.")
            return
        }
        setStateFor(deviceId, PeerState.CONNECTING, host, port, deviceName)
        var ownsSlot = true
        try {
            logInfo("Connecting to $deviceName ($host:$port)…")
            val sessionWs: ClientWebSocketSession = client.webSocketSession { url(deviceConnectWebSocketUrl(host, port)) }
            val channel = ClientDeviceChannel(sessionWs, host)
            val peer =
                stateMutex.withLock { peerById[deviceId] } ?: PeerDevice(
                    id = deviceId,
                    name = deviceName,
                    host = host,
                    port = port,
                    state = PeerState.CONNECTING,
                )
            val link =
                PeerSession(
                    connectionId = connId,
                    initial = peer.copy(state = PeerState.HANDSHAKING),
                    channel = channel,
                    isIncoming = false,
                )
            stateMutex.withLock { connections[connId] = link }
            link.start()
            ownsSlot = false
            logInfo("Outgoing connection to $deviceName ($host:$port) opened.")
        } catch (e: Exception) {
            if (ownsSlot) connectionSlots.release()
            logError("Connect to $deviceName failed: ${e.message}", e)
            setStateFor(deviceId, PeerState.ERROR, host, port, deviceName)
        }
    }

    // -------------------------------------------------------------------------
    // Heartbeat
    // -------------------------------------------------------------------------

    private fun startHeartbeat() {
        scope.launch {
            while (isActive && _state.value.serverRunning) {
                delay(PING_INTERVAL.milliseconds)
                val now =
                    kotlin.time.Clock.System
                        .now()
                        .toEpochMilliseconds()
                stateMutex.withLock { connections.values.toList() }.forEach { it.ping(now) }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Peer session (handshake + encrypted messaging)
    // -------------------------------------------------------------------------

    private inner class PeerSession(
        val connectionId: String,
        initial: PeerDevice,
        val channel: DeviceChannel,
        val isIncoming: Boolean,
    ) {
        private val keypair = DeviceCrypto.generateEcKeyPair()
        private var peerPub: ByteArray? = null
        private var sessionKey: ByteArray? = null
        private var outgoingKey: ByteArray? = null
        private var incomingKey: ByteArray? = null

        @Volatile var device: PeerDevice = initial.copy(connectionId = connectionId)
            private set
        private var collectJob: Job? = null
        private var handshakeTimeoutJob: Job? = null
        private var pendingProof: AuthProofPayload? = null
        private var localApproved = false
        private var peerApproved = false
        private var handshakeCompleted = false
        private val done = CompletableDeferred<Unit>()

        // Replay protection: per-direction monotonic counters.
        private val authMutex = Mutex()
        private val sendMutex = Mutex()
        private var outSeq = 0L
        private var lastInSeq = -1L

        private val logTag: String
            get() = "[$connectionId]"

        /** Suspends until this link is fully closed. Used by the server webSocket block
         *  to keep the session alive for the whole connection lifetime. */
        suspend fun awaitClosed() = done.await()

        fun start() {
            logInfo("$logTag ${if (isIncoming) "incoming" else "outgoing"} session started; sending HELLO.")
            collectJob =
                scope.launch {
                    try {
                        channel.incoming.collect { handleText(it) }
                    } catch (e: Exception) {
                        // The collect loop always ends with an exception (clean close included);
                        // onClosed() below logs the actual teardown.
                        logInfo("$logTag channel closed: ${e.message}")
                    } finally {
                        onClosed()
                    }
                }
            // Send our ephemeral public key first.
            scope.launch { sendHello() }
            // Handshake timeout: if not connected in time, give up.
            handshakeTimeoutJob =
                scope.launch {
                    delay(HANDSHAKE_TIMEOUT.milliseconds)
                    if (device.state != PeerState.CONNECTED) {
                        logWarn("$logTag handshake timed out.")
                        close()
                    }
                }
        }

        private suspend fun sendHello() {
            val wire = DcWire(DcMessageTypes.HELLO, keypair.publicKeyUncompressed.toBase64(), encrypted = false)
            channel.send(DcJson.encodeToString(wire))
            logDebug("$logTag → hello (cleartext)")
        }

        private suspend fun handleText(text: String) {
            val wire =
                try {
                    DcJson.decodeFromString<DcWire>(text)
                } catch (_: Exception) {
                    logWarn("$logTag received malformed frame (ignored).")
                    return
                }
            logDebug("$logTag ← ${wire.type}${if (wire.encrypted) " (enc)" else ""}")
            if (wire.type == DcMessageTypes.HELLO) {
                if (!wire.encrypted) onHello(wire)
                return
            }
            if (!wire.encrypted || wire.type !in DcMessageTypes.ENCRYPTED_TYPES) {
                logWarn("$logTag rejected a message without the required encryption.")
                return
            }
            if (wire.seq <= lastInSeq) {
                logWarn("$logTag dropped replayed/old frame (seq=${wire.seq}, last=$lastInSeq).")
                return
            }
            val key = incomingKey ?: return
            val json =
                try {
                    decryptAuthenticatedPayload(key, wire)
                } catch (_: Exception) {
                    logWarn("$logTag rejected an unauthenticated encrypted frame.")
                    return
                }
            lastInSeq = wire.seq
            when (wire.type) {
                DcMessageTypes.AUTH_PROOF -> {
                    onAuthProof(json)
                }

                DcMessageTypes.AUTH_RESULT -> {
                    onAuthResult(json)
                }

                DcMessageTypes.DEVICE_INFO -> {
                    onDeviceInfo(json)
                }

                DcMessageTypes.PING -> {
                    onPing(json)
                }

                DcMessageTypes.BYE -> {
                    logInfo("$logTag peer said bye.")
                    close()
                }

                else -> {}
            }
        }

        private suspend fun onHello(wire: DcWire) {
            // Ignore a re-key attempt once the session is established; a mid-session HELLO
            // would silently reset the session key and break an active link.
            if (sessionKey != null) {
                logWarn("$logTag duplicate HELLO ignored (possible re-key/replay).")
                return
            }
            val pub = wire.payload.fromBase64()
            if (pub.isEmpty()) return
            peerPub = pub
            val shared = DeviceCrypto.deriveSharedSecret(keypair.privateKeyPkcs8, pub)
            val sessionKey = DeviceCrypto.hkdfSha256(shared, null, HKDF_INFO.encodeToByteArray())
            val directionalKeys = deriveDirectionalSessionKeys(sessionKey, keypair.publicKeyUncompressed, pub)
            this.sessionKey = sessionKey
            outgoingKey = directionalKeys.outgoing
            incomingKey = directionalKeys.incoming
            logInfo("$logTag HELLO received; ECDH session key derived.")
            sendAuthProof()
        }

        private suspend fun sendAuthProof() {
            val key = sessionKey ?: return
            val info = localInfo ?: return
            val proofSecret = account?.proofSecret ?: return
            val payload =
                AuthProofPayload(
                    accountHints = accountHints,
                    challenge = AccountIdentity.accountProof(key, proofSecret, keypair.publicKeyUncompressed),
                    deviceId = info.deviceId,
                    deviceName = info.deviceName,
                )
            sendEncrypted(DcMessageTypes.AUTH_PROOF, payload)
        }

        private suspend fun onAuthProof(json: String) {
            val key = sessionKey ?: return
            val payload = decodePayload(DcMessageTypes.AUTH_PROOF, json) as? AuthProofPayload ?: return
            if (authMutex.withLock { pendingProof != null || handshakeCompleted }) return
            when (
                AccountIdentity.authDecision(
                    sessionKey = key,
                    account = account ?: return,
                    peerHints = payload.accountHints,
                    peerProof = payload.challenge,
                    peerPublicKey = peerPub ?: return,
                )
            ) {
                AccountAuthDecision.REJECT -> {
                    logWarn("$logTag account mismatch.")
                    sendEncrypted(DcMessageTypes.AUTH_RESULT, AuthResultPayload(false, "account mismatch"))
                    notifyPeerState(payload.deviceId, payload.deviceName, PeerState.ACCOUNT_MISMATCH)
                    close()
                }

                AccountAuthDecision.TRUSTED -> {
                    authMutex.withLock {
                        pendingProof = payload
                        localApproved = true
                    }
                    sendEncrypted(DcMessageTypes.AUTH_RESULT, AuthResultPayload(true))
                    completeHandshakeIfMutual()
                }

                AccountAuthDecision.CONFIRM -> {
                    authMutex.withLock { pendingProof = payload }
                    handshakeTimeoutJob?.cancel()
                    handshakeTimeoutJob =
                        scope.launch {
                            delay(APPROVAL_TIMEOUT.milliseconds)
                            if (device.state == PeerState.APPROVAL_REQUIRED) close()
                        }
                    notifyPeerState(
                        id = payload.deviceId,
                        name = payload.deviceName,
                        state = PeerState.APPROVAL_REQUIRED,
                        pairingCode = AccountIdentity.confirmationCode(key),
                    )
                }
            }
        }

        private suspend fun onAuthResult(json: String) {
            val payload = decodePayload(DcMessageTypes.AUTH_RESULT, json) as? AuthResultPayload ?: return
            if (!payload.accepted) {
                notifyPeerState(device.id, device.name, PeerState.ACCOUNT_MISMATCH)
                logWarn("$logTag handshake rejected: ${payload.reason}")
                close()
                return
            }
            authMutex.withLock { peerApproved = true }
            completeHandshakeIfMutual()
        }

        fun approve() {
            scope.launch {
                val shouldApprove =
                    authMutex.withLock {
                        if (device.state != PeerState.APPROVAL_REQUIRED || localApproved) {
                            false
                        } else {
                            localApproved = true
                            true
                        }
                    }
                if (!shouldApprove) return@launch
                sendEncrypted(DcMessageTypes.AUTH_RESULT, AuthResultPayload(true))
                completeHandshakeIfMutual()
            }
        }

        private suspend fun completeHandshakeIfMutual() {
            val payload =
                authMutex.withLock {
                    val pending = pendingProof
                    if (pending == null || !localApproved || !peerApproved || handshakeCompleted) {
                        null
                    } else {
                        handshakeCompleted = true
                        pending
                    }
                } ?: return
            notifyPeerState(payload.deviceId, payload.deviceName, PeerState.CONNECTED)
            sendDeviceInfo()
            logInfo("$logTag handshake accepted.")
        }

        private suspend fun onDeviceInfo(json: String) {
            if (device.state != PeerState.CONNECTED) return
            val payload = decodePayload(DcMessageTypes.DEVICE_INFO, json) as? DeviceInfoPayload ?: return
            // Frame is already authenticated/encrypted under the session, so always apply.
            notifyPeerState(payload.deviceId, payload.deviceName, PeerState.CONNECTED, payload.model)
        }

        private suspend fun onPing(json: String) {
            val payload = decodePayload(DcMessageTypes.PING, json) as? PingPayload ?: return
            sendEncrypted(DcMessageTypes.PONG, PongPayload(payload.t))
        }

        fun ping(now: Long) {
            if (device.state == PeerState.CONNECTED) {
                scope.launch { sendEncrypted(DcMessageTypes.PING, PingPayload(now)) }
            }
        }

        /** Re-announce our device info (name/model) to the peer, e.g. after a rename. */
        suspend fun sendDeviceInfo() {
            val info = localInfo ?: return
            sendEncrypted(DcMessageTypes.DEVICE_INFO, info)
        }

        private suspend inline fun <reified T> sendEncrypted(
            type: String,
            payload: T,
        ) {
            val key = outgoingKey ?: return
            val json = DcJson.encodeToString(payload)
            sendMutex.withLock {
                val seq = ++outSeq
                val wire = DcWire(type, encryptAuthenticatedPayload(key, type, seq, json), encrypted = true, seq = seq)
                channel.send(DcJson.encodeToString(wire))
                logDebug("$logTag → $type (enc, seq=$seq)")
            }
        }

        fun close() {
            collectJob?.cancel()
            handshakeTimeoutJob?.cancel()
            scope.launch {
                try {
                    channel.close()
                } catch (_: Exception) {
                }
            }
        }

        private suspend fun onClosed() {
            if (!closeOnce()) return
            logInfo("$logTag session closed.")
            if (!done.isCompleted) done.complete(Unit)
            val id = device.id
            val host = device.host
            val port = device.port
            connectionSlots.release()
            stateMutex.withLock {
                if (connections.remove(connectionId) !== this@PeerSession) return@withLock
                // Remove the peer entirely rather than leaving a stale DISCONNECTED row;
                // discovery will re-advertise it if the device is still present.
                peerById.remove(id)
                if (host.isNotBlank() && port != 0) {
                    val dup =
                        peerById.entries.firstOrNull { it.value.host == host && it.value.port == port }
                    if (dup != null) peerById.remove(dup.key)
                }
                rebuildPeers()
            }
        }

        @Volatile private var closed = false

        private fun closeOnce(): Boolean {
            if (closed) return false
            closed = true
            return true
        }

        private suspend fun notifyPeerState(
            id: String,
            name: String,
            state: PeerState,
            model: String = device.model,
            pairingCode: String = "",
        ) {
            if (state != PeerState.APPROVAL_REQUIRED) handshakeTimeoutJob?.cancel()
            val safeName = sanitizeDeviceName(name)
            stateMutex.withLock {
                if (connections[connectionId] !== this@PeerSession) return@withLock
                val prev = peerById[id]
                val host = prev?.host?.takeIf { it.isNotBlank() } ?: device.host
                val port = prev?.port?.takeIf { it != 0 } ?: device.port
                device =
                    device.copy(
                        id = id,
                        name = safeName,
                        state = state,
                        model = model,
                        host = host,
                        port = port,
                        pairingCode = pairingCode,
                    )
                // Merge any other entry that is the same physical device (same host:port) but
                // was keyed differently (e.g. a discovered mDNS id vs the handshake device id).
                // Without this, one device shows up twice in the list.
                val dup =
                    peerById.entries.firstOrNull {
                        it.key != id && it.value.host == device.host && it.value.port == device.port && device.port != 0
                    }
                if (dup != null) peerById.remove(dup.key)
                peerById[id] = device
                rebuildPeers()
            }
        }
    }

    // -------------------------------------------------------------------------
    // State helpers
    // -------------------------------------------------------------------------

    private suspend fun nextConnectionId(prefix: String): String = stateMutex.withLock { "$prefix-${++connectionCounter}" }

    private suspend fun setStateFor(
        deviceId: String,
        state: PeerState,
        host: String,
        port: Int,
        name: String,
    ) {
        stateMutex.withLock {
            val existing = peerById[deviceId]
            val safeName = sanitizeDeviceName(name).ifBlank { existing?.name ?: deviceId }
            peerById[deviceId] =
                (existing ?: PeerDevice(deviceId, safeName, host, port, state))
                    .copy(state = state, host = host, port = port, name = safeName)
            rebuildPeers()
        }
    }

    private fun rebuildPeers() {
        _state.value = _state.value.copy(peers = peerById.values.toList())
    }

    private fun logDebug(msg: String) = log(LogLevel.DEBUG, msg, null)

    private fun logInfo(msg: String) = log(LogLevel.INFO, msg, null)

    private fun logWarn(
        msg: String,
        throwable: Throwable? = null,
    ) = log(LogLevel.WARN, msg, throwable)

    private fun logError(
        msg: String,
        throwable: Throwable? = null,
    ) = log(LogLevel.ERROR, msg, throwable)

    /**
     * Writes every level to the in-app connection log (debug sheet) and the platform
     * logger (Timber/logcat on Android, stdout on desktop), so the sheet is a complete
     * debugging view on its own. Entries are timestamped; DEBUG (frame/ping traces) is
     * included too.
     */
    private fun log(
        level: LogLevel,
        msg: String,
        throwable: Throwable?,
    ) {
        val safeMessage = msg.take(MAX_LOG_MESSAGE_CHARS)
        when (level) {
            LogLevel.DEBUG -> Logger.d(loggerTag, safeMessage)
            LogLevel.INFO -> Logger.i(loggerTag, safeMessage)
            LogLevel.WARN -> Logger.w(loggerTag, safeMessage, throwable)
            LogLevel.ERROR -> Logger.e(loggerTag, safeMessage, throwable)
        }
        val entry =
            LogEntry(
                level,
                formatTimestampMs(
                    kotlin.time.Clock.System
                        .now()
                        .toEpochMilliseconds(),
                ),
                safeMessage,
            )
        scope.launch {
            stateMutex.withLock {
                var totalChars = 0
                val next =
                    buildList {
                        for (item in listOf(entry) + _state.value.log) {
                            if (size >= MAX_LOG_ENTRIES || totalChars + item.message.length > MAX_LOG_CHARS) break
                            add(item)
                            totalChars += item.message.length
                        }
                    }
                _state.value = _state.value.copy(log = next)
            }
        }
    }

    private val loggerTag = "DeviceConnect"

    /**
     * Change the local device name: persists it, re-advertises mDNS so peers see the
     * new instance name while running, and re-announces DEVICE_INFO to connected peers.
     */
    fun updateDeviceName(name: String) {
        Settings_shared.deviceConnectDeviceName = sanitizeDeviceName(name)
        localInfo = buildLocalDeviceInfo(isActive = true)
        val info = localInfo ?: return
        scope.launch {
            stateMutex.withLock {
                _state.value = _state.value.copy(localDeviceName = info.deviceName)
            }
            val running = _state.value.serverRunning
            val port = _state.value.serverPort
            if (running && port > 0) {
                discovery?.unregisterService()
                discovery?.stopDiscovery()
                discovery = null
                startDiscovery(info.deviceName, port)
            }
            stateMutex.withLock { connections.values.toList() }.forEach { session -> session.sendDeviceInfo() }
            logInfo("Local device name set to \"${info.deviceName}\".")
        }
    }

    fun release() {
        // Run teardown to completion before cancelling the scope, otherwise the cleanup
        // coroutine launched by disable() would be cancelled mid-flight (server/discovery leak).
        kotlinx.coroutines.runBlocking { dispose() }
        scope.cancel()
    }

    companion object {
        const val SERVICE_TYPE = "_metrolist-connect._tcp."
        private const val HKDF_INFO = "metrolist-device-connect-v1"
        private const val PING_INTERVAL = 5_000L
        private const val HANDSHAKE_TIMEOUT = 10_000L
        private const val APPROVAL_TIMEOUT = 120_000L
        private const val MAX_CONNECTIONS = 8
        private const val MAX_LOG_ENTRIES = 200
        private const val MAX_LOG_MESSAGE_CHARS = 4_096
        private const val MAX_LOG_CHARS = 64 * 1_024
    }
}

private fun formatTimestampMs(epochMs: Long): String {
    val totalSeconds = epochMs / 1000
    val ms = epochMs % 1000
    val seconds = (totalSeconds % 60).toInt()
    val minutes = ((totalSeconds / 60) % 60).toInt()
    val hours = ((totalSeconds / 3600) % 24).toInt()
    return listOf(hours, minutes, seconds).joinToString(":") { it.toString().padStart(2, '0') } +
        ".${ms.toString().padStart(3, '0')}"
}

internal fun sanitizeDeviceName(value: String): String =
    value
        .filterNot(Char::isISOControl)
        .trim()
        .replace(Regex("\\s+"), " ")
        .take(64)

internal fun deviceConnectWebSocketUrl(
    host: String,
    port: Int,
): String {
    val unwrappedHost = host.removePrefix("[").removeSuffix("]")
    val authorityHost =
        if (':' in unwrappedHost) {
            "[${unwrappedHost.replace("%", "%25")}]"
        } else {
            unwrappedHost
        }
    return "ws://$authorityHost:$port/connect"
}

/** Adapter from a Ktor client WebSocket session to [DeviceChannel]. */
private class ClientDeviceChannel(
    private val session: ClientWebSocketSession,
    override val remoteHost: String?,
) : DeviceChannel {
    override val incoming: Flow<String> =
        flow {
            session.incoming.consumeEach { frame ->
                if (frame is Frame.Text) emit(frame.readText())
            }
        }

    override suspend fun send(text: String) {
        session.send(Frame.Text(text))
    }

    override suspend fun close() {
        try {
            session.close()
        } catch (_: Exception) {
        }
    }
}

/**
 * Accessor for [Settings.shared] kept local to avoid name clashes.
 */
private val Settings_shared
    get() = Settings.shared
