/**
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
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.milliseconds

/** Log severity for [LogEntry]; DEBUG is wire-level frame/ping tracing. */
internal const val DEVICE_CONNECT_MAX_FRAME_BYTES = 64L * 1024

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
    )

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

    // Keyed by connectionId for live links. Guarded by [stateMutex].
    private val connections = mutableMapOf<String, PeerSession>()

    @Volatile
    private var connectionCounter = 0
    private val connectionSlots = Semaphore(MAX_CONNECTIONS)
    private val stateMutex = Mutex()
    private val lifecycleMutex = Mutex()
    private var heartbeatJob: Job? = null

    @Volatile private var discoveryGeneration = 0L

    private var accountIdentity: AccountIdentitySnapshot? = null

    // Written from the UI thread (updateDeviceName) and read from scope coroutines
    // (Dispatchers.Default), so visibility must be guaranteed.
    @Volatile
    private var localInfo: DeviceInfoPayload? = null

    suspend fun enable(context: Any?) =
        lifecycleMutex.withLock {
            if (_state.value.enabled) return@withLock
            this.context = context
            val identity = refreshAccountIdentity()
            if (identity.anonymous) {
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

            stateMutex.withLock {
                _state.value =
                    _state.value.copy(
                        enabled = true,
                        anonymous = identity.anonymous,
                        localDeviceId = local.deviceId,
                        localDeviceName = local.deviceName,
                        serverRunning = true,
                        serverPort = actualPort,
                        localAddress = getLocalIpV4Address().orEmpty(),
                    )
            }
            startDiscovery(local.deviceName, actualPort)
            startHeartbeat()
            logInfo("DeviceConnect enabled on port $actualPort (id=${local.deviceId}).")
        }

    fun disable() {
        scope.launch {
            lifecycleMutex.withLock { disposeLocked() }
            logInfo("DeviceConnect disabled.")
        }
    }

    /** Caller must hold [lifecycleMutex]. */
    private suspend fun disposeLocked() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        val sessions =
            stateMutex.withLock {
                _state.value =
                    _state.value.copy(
                        enabled = false,
                        serverRunning = false,
                        serverPort = 0,
                        localAddress = "",
                    )
                connections.values.toList().also { connections.clear() }
            }
        sessions.forEach { it.close() }
        withTimeoutOrNull(2_000) {
            sessions.forEach { it.awaitClosed() }
        }
        runCatching { server?.stop() }
            .onFailure { logWarn("Server shutdown failed: ${it.message}", it) }
        server = null
        stopDiscovery()
        val client =
            stateMutex.withLock {
                httpClient.also { httpClient = null }
            }
        client?.close()
        stateMutex.withLock {
            accountIdentity = null
            peerById.clear()
            _state.value =
                _state.value.copy(
                    enabled = false,
                    anonymous = false,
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
            connectTo(peer.host, peer.port, deviceId, peer.name)
        }
    }

    /** Loopback self-test: connect to our own local server over localhost. */
    fun loopbackTest() {
        if (!_state.value.serverRunning) {
            logWarn("Start DeviceConnect before running the loopback test.")
            return
        }
        scope.launch {
            val info = localInfo ?: return@launch
            logInfo("Loopback test: connecting to self over 127.0.0.1:${_state.value.serverPort} ...")
            connectTo("127.0.0.1", _state.value.serverPort, "loopback-self", info.deviceName)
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
            lifecycleMutex.withLock {
                if (!_state.value.serverRunning || _state.value.serverPort != port) return@withLock
                refreshAccountIdentity()
                logInfo("Rescanning for devices…")
                stopDiscovery()
                startDiscovery(info.deviceName, port)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Server / discovery
    // -------------------------------------------------------------------------

    private fun startServer(port: Int): Int {
        // Stop any prior server first so re-enabling never leaks an EmbeddedServer.
        runCatching { server?.stop() }
            .onFailure { logWarn("Prior server shutdown failed: ${it.message}", it) }
        server = null
        val srv = LocalDeviceServer()
        val actual =
            try {
                srv.start(port) { channel -> handleIncomingChannel(channel) }
            } catch (e: Exception) {
                runCatching { srv.stop() }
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
        var controller: DeviceDiscoveryController? = null
        try {
            val generation = ++discoveryGeneration
            val started =
                DeviceDiscoveryController(context!!) { message, throwable ->
                    logWarn(message, throwable)
                }
            controller = started
            started.registerService(instanceName, port)
            started.startDiscovery(
                onFound = { device ->
                    scope.launch {
                        onDeviceDiscovered(device, generation)
                    }
                },
                onLost = { device ->
                    scope.launch {
                        onDeviceLost(device, generation)
                    }
                },
            )
            discovery = started
            logInfo("Service discovery started.")
        } catch (e: Exception) {
            controller?.close()
            logError("Discovery error: ${e.message}", e)
        }
    }

    private fun stopDiscovery() {
        discoveryGeneration++
        val controller = discovery
        discovery = null
        runCatching { controller?.close() }
            .onFailure { logWarn("mDNS close failed: ${it.message}", it) }
    }

    private suspend fun onDeviceDiscovered(
        device: DiscoveredDevice,
        generation: Long,
    ) {
        if (!isValidDeviceId(device.deviceId) || device.port !in 1..65535) {
            logWarn("Ignored invalid discovery record from ${device.host}.")
            return
        }
        val safeName = sanitizeDeviceName(device.deviceName.ifBlank { device.serviceName })
        stateMutex.withLock {
            if (!_state.value.enabled || generation != discoveryGeneration) return
            val existing = peerById[device.deviceId]
            val state =
                when (existing?.state) {
                    PeerState.CONNECTED,
                    PeerState.CONNECTING,
                    PeerState.HANDSHAKING,
                    PeerState.ACCOUNT_MISMATCH,
                    -> existing.state

                    else -> PeerState.DISCOVERED
                }
            peerById[device.deviceId] =
                PeerDevice(
                    id = device.deviceId,
                    name = safeName,
                    host = device.host,
                    port = device.port,
                    state = state,
                    model = existing?.model.orEmpty(),
                )
            rebuildPeers()
        }
        logInfo("Discovered $safeName @ ${device.host}:${device.port}")
    }

    private suspend fun onDeviceLost(
        device: DiscoveredDevice,
        generation: Long,
    ) {
        stateMutex.withLock {
            if (!_state.value.enabled || generation != discoveryGeneration) return
            peerById[device.deviceId]
                ?.takeUnless { it.state.isLiveConnectionState() }
                ?.let { peerById.remove(device.deviceId) }
            if (device.port != 0) {
                peerById.entries
                    .filter {
                        it.key != device.deviceId &&
                            it.value.host == device.host &&
                            it.value.port == device.port &&
                            !it.value.state.isLiveConnectionState()
                    }.forEach { peerById.remove(it.key) }
            }
            rebuildPeers()
        }
        logInfo("Lost ${sanitizeDeviceName(device.deviceName)}")
    }

    private suspend fun handleIncomingChannel(channel: DeviceChannel) {
        val identity = refreshAccountIdentity()
        val connId = "in-${stateMutex.withLock { ++connectionCounter }}"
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
            runCatching { PeerSession(connId, placeholder, channel, isIncoming = true, identity = identity) }
                .getOrElse {
                    connectionSlots.release()
                    channel.close()
                    return
                }
        val registered =
            stateMutex.withLock {
                if (!_state.value.serverRunning) {
                    false
                } else {
                    connections[connId] = session
                    true
                }
            }
        if (!registered) {
            connectionSlots.release()
            channel.close()
            return
        }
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
        if (host.isBlank() || port !in 1..65535 || !isValidDeviceId(deviceId)) {
            logWarn("Ignored invalid connection target.")
            return
        }
        val safeName = sanitizeDeviceName(deviceName).ifBlank { deviceId }
        val shouldConnect =
            stateMutex.withLock {
                val existing = peerById[deviceId]
                if (!_state.value.enabled || existing?.state?.isLiveConnectionState() == true) {
                    false
                } else {
                    peerById[deviceId] =
                        (existing ?: PeerDevice(deviceId, safeName, host, port, PeerState.CONNECTING))
                            .copy(name = safeName, host = host, port = port, state = PeerState.CONNECTING)
                    rebuildPeers()
                    true
                }
            }
        if (!shouldConnect) return
        val identity = refreshAccountIdentity()
        val client =
            stateMutex.withLock {
                httpClient ?: createDeviceConnectHttpClient().also { httpClient = it }
            }
        val connId = "out-${stateMutex.withLock { ++connectionCounter }}"
        if (!connectionSlots.tryAcquire()) {
            logWarn("[$connId] rejecting outgoing connection: limit ($MAX_CONNECTIONS) reached.")
            setStateFor(deviceId, PeerState.ERROR, host, port, safeName)
            return
        }
        var ownsSlot = true
        try {
            logInfo("Connecting to $safeName ($host:$port)…")
            val sessionWs: ClientWebSocketSession = client.webSocketSession { url(deviceConnectWebSocketUrl(host, port)) }
            val channel = ClientDeviceChannel(sessionWs, host)
            val peer =
                stateMutex.withLock {
                    peerById[deviceId] ?: PeerDevice(
                        id = deviceId,
                        name = safeName,
                        host = host,
                        port = port,
                        state = PeerState.CONNECTING,
                    )
                }
            val link =
                PeerSession(
                    connectionId = connId,
                    initial = peer.copy(state = PeerState.HANDSHAKING),
                    channel = channel,
                    isIncoming = false,
                    identity = identity,
                )
            val registered =
                stateMutex.withLock {
                    if (!_state.value.enabled) {
                        false
                    } else {
                        connections[connId] = link
                        true
                    }
                }
            if (!registered) {
                channel.close()
                connectionSlots.release()
                return
            }
            link.start()
            ownsSlot = false
            logInfo("Outgoing connection to $safeName ($host:$port) opened.")
        } catch (e: Exception) {
            if (ownsSlot) connectionSlots.release()
            logError("Connect to $safeName failed: ${e.message}", e)
            setStateFor(deviceId, PeerState.ERROR, host, port, safeName)
        }
    }

    // -------------------------------------------------------------------------
    // Heartbeat
    // -------------------------------------------------------------------------

    private fun startHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob =
            scope.launch {
                while (isActive && _state.value.serverRunning) {
                    delay(PING_INTERVAL.milliseconds)
                    refreshAccountIdentity()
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
        private val identity: AccountIdentitySnapshot,
    ) {
        private val keypair = DeviceCrypto.generateEcKeyPair()
        private var peerPub: ByteArray? = null
        private var sessionKey: ByteArray? = null
        private var peerAuthenticated = false
        private var ourProofAccepted = false

        @Volatile var device: PeerDevice = initial
            private set
        private var collectJob: Job? = null
        private var handshakeTimeoutJob: Job? = null
        private val done = CompletableDeferred<Unit>()

        // Replay protection: per-direction monotonic counters.
        private val sendMutex = Mutex()
        private var outSeq = 0L
        private var lastInSeq = -1L

        @Volatile private var lastReceivedAt = nowMs()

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
            if (text.length.toLong() > DEVICE_CONNECT_MAX_FRAME_BYTES) {
                protocolViolation("oversized frame")
                return
            }
            val wire =
                try {
                    DcJson.decodeFromString<DcWire>(text)
                } catch (_: Exception) {
                    protocolViolation("malformed frame")
                    return
                }
            val safeType = sanitizeDeviceName(wire.type).ifBlank { "unknown message" }
            if (wire.type == DcMessageTypes.HELLO) {
                if (wire.encrypted || wire.seq != 0L) {
                    protocolViolation("invalid HELLO envelope")
                    return
                }
                logDebug("$logTag ← $safeType")
                onHello(wire)
                return
            }
            if (!wire.encrypted || wire.seq <= 0L) {
                protocolViolation("cleartext or unsequenced $safeType")
                return
            }
            if (wire.seq <= lastInSeq) {
                logWarn("$logTag dropped replayed/old frame (seq=${wire.seq}, last=$lastInSeq).")
                return
            }
            val key = sessionKey
            if (key == null) {
                protocolViolation("encrypted $safeType before HELLO")
                return
            }
            val payloadJson =
                try {
                    DeviceCrypto
                        .aesGcmDecrypt(key, wire.payload.fromBase64(), deviceConnectAad(wire.type, wire.seq))
                        .decodeToString()
                } catch (_: Exception) {
                    protocolViolation("unauthenticated $safeType frame (seq=${wire.seq})")
                    return
                }
            lastInSeq = wire.seq
            lastReceivedAt = nowMs()
            logDebug("$logTag ← $safeType (enc, seq=${wire.seq})")
            val payload =
                try {
                    decodePayload(wire.type, payloadJson)
                } catch (_: Exception) {
                    protocolViolation("invalid $safeType payload")
                    return
                }
            val isHandshakeMessage =
                wire.type == DcMessageTypes.AUTH_PROOF || wire.type == DcMessageTypes.AUTH_RESULT
            if ((device.state == PeerState.CONNECTED) == isHandshakeMessage) {
                protocolViolation("$safeType in ${device.state} state")
                return
            }
            when (payload) {
                is AuthProofPayload -> {
                    onAuthProof(payload)
                }

                is AuthResultPayload -> {
                    onAuthResult(payload)
                }

                is DeviceInfoPayload -> {
                    onDeviceInfo(payload)
                }

                is PingPayload -> {
                    onPing(payload)
                }

                is PongPayload -> {
                    logDebug("$logTag heartbeat acknowledged (${(nowMs() - payload.t).coerceAtLeast(0)}ms).")
                }

                is ByePayload -> {
                    logInfo("$logTag peer said bye.")
                    close()
                }

                null -> {
                    logWarn("$logTag ignored unknown encrypted message type $safeType.")
                }

                else -> {
                    logDebug("$logTag ignored unsupported $safeType payload.")
                }
            }
        }

        private suspend fun onHello(wire: DcWire) {
            // Ignore a re-key attempt once the session is established; a mid-session HELLO
            // would silently reset the session key and break an active link.
            if (peerPub != null) {
                protocolViolation("duplicate HELLO")
                return
            }
            val pub =
                try {
                    wire.payload.fromBase64().also {
                        require(it.isNotEmpty()) { "empty key" }
                        val shared = DeviceCrypto.deriveSharedSecret(keypair.privateKeyPkcs8, it)
                        sessionKey = DeviceCrypto.hkdfSha256(shared, null, HKDF_INFO.encodeToByteArray())
                    }
                } catch (_: Exception) {
                    protocolViolation("invalid HELLO key")
                    return
                }
            peerPub = pub
            logInfo("$logTag HELLO received; ECDH session key derived.")
            sendAuthProof()
        }

        private suspend fun sendAuthProof() {
            val key = sessionKey ?: return
            val info = localInfo ?: return
            val payload =
                AuthProofPayload(
                    fingerprint = identity.fingerprint,
                    challenge = AccountIdentity.accountProof(key, identity.secret),
                    deviceId = info.deviceId,
                    deviceName = info.deviceName,
                )
            sendEncrypted(DcMessageTypes.AUTH_PROOF, payload)
        }

        private suspend fun onAuthProof(payload: AuthProofPayload) {
            if (peerAuthenticated) {
                protocolViolation("duplicate auth proof")
                return
            }
            val key = sessionKey
            if (key == null) {
                logWarn("$logTag auth proof before hello — ignoring.")
                return
            }
            if (!isValidDeviceId(payload.deviceId)) {
                rejectAndClose("invalid device id")
                return
            }
            val safeName = sanitizeDeviceName(payload.deviceName).ifBlank { payload.deviceId }
            val sameAccount =
                payload.fingerprint == identity.fingerprint &&
                    AccountIdentity.verifyAccountProof(key, identity.secret, payload.challenge)
            if (!sameAccount) {
                logWarn(
                    "$logTag account mismatch — devices must be signed into the SAME YouTube Music account (or both signed out).",
                )
                sendEncrypted(DcMessageTypes.AUTH_RESULT, AuthResultPayload(false, "account mismatch"))
                notifyPeerState(payload.deviceId, safeName, PeerState.ACCOUNT_MISMATCH)
                close()
                return
            }
            // Same account + valid proof: accept.
            peerAuthenticated = true
            device = device.copy(id = payload.deviceId, name = safeName)
            sendEncrypted(DcMessageTypes.AUTH_RESULT, AuthResultPayload(true))
            completeHandshakeIfReady()
        }

        private suspend fun onAuthResult(payload: AuthResultPayload) {
            if (ourProofAccepted) {
                protocolViolation("duplicate auth result")
                return
            }
            if (payload.accepted) {
                ourProofAccepted = true
                completeHandshakeIfReady()
            } else {
                notifyPeerState(device.id, device.name, PeerState.ACCOUNT_MISMATCH)
                logWarn("$logTag handshake rejected: ${sanitizeDeviceName(payload.reason)}")
                close()
            }
        }

        private suspend fun completeHandshakeIfReady() {
            if (!isHandshakeComplete(peerAuthenticated, ourProofAccepted) || device.state == PeerState.CONNECTED) return
            if (!notifyPeerState(device.id, device.name, PeerState.CONNECTED)) return
            sendDeviceInfo()
            logInfo("$logTag handshake accepted; connected to ${device.name} (same account).")
        }

        private suspend fun onDeviceInfo(payload: DeviceInfoPayload) {
            if (!isValidDeviceId(payload.deviceId) || payload.deviceId != device.id) {
                protocolViolation("invalid device info id")
                return
            }
            // Frame is already authenticated/encrypted under the session, so always apply.
            notifyPeerState(payload.deviceId, payload.deviceName, PeerState.CONNECTED, payload.model)
        }

        private suspend fun onPing(payload: PingPayload) {
            sendEncrypted(DcMessageTypes.PONG, PongPayload(payload.t))
        }

        fun ping(now: Long) {
            if (device.state == PeerState.CONNECTED) {
                if (isHeartbeatExpired(lastReceivedAt, now, HEARTBEAT_TIMEOUT)) {
                    logWarn("$logTag heartbeat timed out; closing stale connection.")
                    close()
                } else {
                    scope.launch {
                        runCatching { sendEncrypted(DcMessageTypes.PING, PingPayload(now)) }
                            .onFailure { close() }
                    }
                }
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
            val key = sessionKey ?: return
            val json = DcJson.encodeToString(payload)
            var sentSeq = 0L
            sendMutex.withLock {
                sentSeq = ++outSeq
                val ct = DeviceCrypto.aesGcmEncrypt(key, json.encodeToByteArray(), deviceConnectAad(type, sentSeq))
                val wire = DcWire(type, ct.toBase64(), encrypted = true, seq = sentSeq)
                channel.send(DcJson.encodeToString(wire))
            }
            logDebug("$logTag → $type (enc, seq=$sentSeq)")
        }

        private fun protocolViolation(reason: String) {
            logWarn("$logTag protocol violation: $reason.")
            close()
        }

        private suspend fun rejectAndClose(reason: String) {
            sendEncrypted(DcMessageTypes.AUTH_RESULT, AuthResultPayload(false, reason))
            close()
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
            logInfo("$logTag session closed.")
            val id = device.id
            val host = device.host
            val port = device.port
            connectionSlots.release()
            stateMutex.withLock {
                connections.remove(connectionId)
                val stillConnected =
                    connections.values.any {
                        it.device.id == id && it.device.state == PeerState.CONNECTED
                    }
                if (!stillConnected) {
                    val current = peerById[id]
                    if (current != null && current.host.isNotBlank() && current.port in 1..65535) {
                        if (current.state != PeerState.ACCOUNT_MISMATCH) {
                            peerById[id] = current.copy(state = PeerState.DISCONNECTED)
                        }
                    } else {
                        peerById.remove(id)
                    }
                }
                rebuildPeers()
            }
            if (!done.isCompleted) done.complete(Unit)
        }

        private suspend fun notifyPeerState(
            id: String,
            name: String,
            state: PeerState,
            model: String = device.model,
        ): Boolean {
            handshakeTimeoutJob?.cancel()
            val safeName =
                sanitizeDeviceName(name)
                    .ifBlank { device.name.ifBlank { id } }
            val safeModel = sanitizeDeviceName(model)
            val losers =
                stateMutex.withLock {
                    val prev = peerById[id]
                    val host = prev?.host?.takeIf { it.isNotBlank() } ?: device.host
                    val port = prev?.port?.takeIf { it != 0 } ?: device.port
                    device = device.copy(id = id, name = safeName, state = state, model = safeModel, host = host, port = port)
                    // Merge any other entry that is the same physical device (same host:port) but
                    // was keyed differently (e.g. a discovered mDNS id vs the handshake device id).
                    // Without this, one device shows up twice in the list.
                    val dup =
                        peerById.entries.firstOrNull {
                            it.key != id && it.value.host == host && it.value.port == port && port != 0
                        }
                    if (dup != null) peerById.remove(dup.key)
                    peerById[id] = PeerDevice(id, safeName, host, port, state, safeModel)
                    rebuildPeers()
                    if (state != PeerState.CONNECTED) {
                        emptyList()
                    } else {
                        duplicateConnectionLosers(id)
                    }
                }
            losers.forEach { it.close() }
            return this !in losers
        }

        private fun duplicateConnectionLosers(peerId: String): List<PeerSession> {
            if (peerId == localInfo?.deviceId) return emptyList()
            val candidates =
                connections.values.filter {
                    it.device.id == peerId && it.device.state == PeerState.CONNECTED
                }
            if (candidates.size < 2) return emptyList()
            val preferIncoming = (localInfo?.deviceId ?: return emptyList()) > peerId
            val preferred = candidates.filter { it.isIncoming == preferIncoming }
            val winner = (preferred.ifEmpty { candidates }).minBy { it.connectionId }
            return candidates - winner
        }
    }

    // -------------------------------------------------------------------------
    // State helpers
    // -------------------------------------------------------------------------

    private suspend fun setStateFor(
        deviceId: String,
        state: PeerState,
        host: String,
        port: Int,
        name: String,
    ) {
        stateMutex.withLock {
            if (!_state.value.enabled) return
            val existing = peerById[deviceId]
            val safeName = sanitizeDeviceName(name).ifBlank { existing?.name ?: deviceId }
            peerById[deviceId] =
                (existing ?: PeerDevice(deviceId, safeName, host, port, state))
                    .copy(state = state, host = host, port = port, name = safeName)
            rebuildPeers()
        }
    }

    private suspend fun refreshAccountIdentity(): AccountIdentitySnapshot {
        val current = AccountIdentity.snapshot()
        val sessions =
            stateMutex.withLock {
                val previous = accountIdentity
                if (current == previous) return current
                accountIdentity = current
                if (previous == null) return current

                peerById.entries
                    .filter { it.value.state == PeerState.ACCOUNT_MISMATCH }
                    .forEach { (id, peer) -> peerById[id] = peer.copy(state = PeerState.DISCOVERED) }
                _state.value = _state.value.copy(anonymous = current.anonymous)
                rebuildPeers()
                connections.values.toList()
            }
        sessions.forEach { it.close() }
        logInfo("Account identity changed; prior Device Connect links and mismatch results were cleared.")
        return current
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
            lifecycleMutex.withLock {
                val running = _state.value.serverRunning
                val port = _state.value.serverPort
                if (running && port > 0) {
                    stopDiscovery()
                    startDiscovery(info.deviceName, port)
                }
            }
            stateMutex.withLock { connections.values.toList() }.forEach { session -> session.sendDeviceInfo() }
            logInfo("Local device name set to \"${info.deviceName}\".")
        }
    }

    suspend fun release() {
        logInfo("Device Connect release started.")
        lifecycleMutex.withLock { disposeLocked() }
        logInfo("Device Connect release completed.")
        scope.cancel()
    }

    companion object {
        const val SERVICE_TYPE = "_metrolist-connect._tcp."
        private const val HKDF_INFO = "metrolist-device-connect-v1"
        private const val PING_INTERVAL = 5_000L
        private const val HEARTBEAT_TIMEOUT = 20_000L
        private const val HANDSHAKE_TIMEOUT = 10_000L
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

private fun DeviceConnectManager.PeerState.isLiveConnectionState(): Boolean =
    this == DeviceConnectManager.PeerState.CONNECTING ||
        this == DeviceConnectManager.PeerState.HANDSHAKING ||
        this == DeviceConnectManager.PeerState.CONNECTED

internal fun isValidDeviceId(value: String): Boolean =
    value.length in 1..128 &&
        value.all { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it == '-' || it == '_' }

internal fun deviceConnectAad(
    type: String,
    seq: Long,
): ByteArray = "$type:$seq".encodeToByteArray()

internal fun isHeartbeatExpired(
    lastReceivedAt: Long,
    now: Long,
    timeout: Long,
): Boolean = now - lastReceivedAt > timeout

internal fun isHandshakeComplete(
    peerAuthenticated: Boolean,
    ourProofAccepted: Boolean,
): Boolean = peerAuthenticated && ourProofAccepted

private fun nowMs(): Long =
    kotlin.time.Clock.System
        .now()
        .toEpochMilliseconds()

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
