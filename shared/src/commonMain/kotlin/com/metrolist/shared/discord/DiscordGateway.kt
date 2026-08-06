package com.metrolist.shared.discord

import com.metrolist.shared.utils.Logger
import com.metrolist.shared.utils.MetrolistClock
import io.ktor.client.*
import io.ktor.client.plugins.websocket.*
import io.ktor.client.request.*
import io.ktor.http.*
import io.ktor.websocket.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.serialization.json.*
import kotlin.random.Random
import kotlin.time.Duration.Companion.milliseconds

sealed interface GatewayEvent {
    data class Hello(
        val heartbeatIntervalMs: Long,
    ) : GatewayEvent

    data class Ready(
        val sessionId: String,
        val resumeGatewayUrl: String?,
    ) : GatewayEvent

    data class Resumed(
        val sessionId: String,
    ) : GatewayEvent

    data class HeartbeatAck(
        val lastSeq: Int?,
    ) : GatewayEvent

    data class InvalidSession(
        val resumable: Boolean,
    ) : GatewayEvent

    data class Disconnected(
        val code: Int,
        val reason: String,
        val remote: Boolean,
    ) : GatewayEvent

    data object RefreshToken : GatewayEvent

    data class DiscordTextDispatch(
        val op: Int,
        val t: String?,
        val d: JsonElement,
    ) : GatewayEvent
}

class DiscordGateway(
    private val appId: String,
    private val tokenProvider: suspend () -> String,
    private val externalScope: CoroutineScope,
    private val httpClient: HttpClient,
) {
    private val _events =
        MutableSharedFlow<GatewayEvent>(
            replay = 0,
            extraBufferCapacity = 64,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    val events: SharedFlow<GatewayEvent> = _events.asSharedFlow()

    @Volatile private var _currentSeq: Int = 0
    val currentSeq: Int get() = _currentSeq

    @Volatile private var _sessionId: String? = null
    val sessionId: String? get() = _sessionId

    private var session: DefaultClientWebSocketSession? = null

    @Volatile private var isOpen: Boolean = false

    @Volatile private var gatewayUrl: String = DEFAULT_GATEWAY_URL

    @Volatile private var reconnectAttempts: Int = 0

    @Volatile private var heartbeatJob: Job? = null

    @Volatile private var lastAckAtMs: Long = 0L

    suspend fun connect() {
        val url = gatewayUrl
        Logger.i(TAG, "Connecting to gateway: $url")

        val connectedDeferred = CompletableDeferred<Unit>()

        externalScope.launch {
            try {
                httpClient.webSocket(url, request = {
                    header("User-Agent", DiscordSuperProperties.USER_AGENT)
                }) {
                    session = this
                    isOpen = true
                    reconnectAttempts = 0
                    lastAckAtMs = MetrolistClock.nowMs()
                    connectedDeferred.complete(Unit)

                    try {
                        for (frame in incoming) {
                            if (frame is Frame.Text) {
                                handleFrame(frame.readText())
                            }
                        }
                    } catch (e: Throwable) {
                        Logger.e(TAG, "WebSocket incoming loop error", e)
                    } finally {
                        isOpen = false
                        val reason = closeReason.await()
                        handleClose(reason?.code?.toInt() ?: 1000, reason?.message ?: "unknown", remote = true)
                    }
                }
            } catch (e: Throwable) {
                Logger.e(TAG, "WebSocket connection failed", e)
                if (!connectedDeferred.isCompleted) {
                    connectedDeferred.completeExceptionally(e)
                }
                isOpen = false
                handleClose(4000, e.message ?: "connection failed", remote = false)
            }
        }

        withTimeout(15000.milliseconds) {
            connectedDeferred.await()
        }
    }

    fun close(
        code: Int = 1000,
        reason: String? = null,
    ) {
        heartbeatJob?.cancel()
        heartbeatJob = null
        val s = session
        session = null
        isOpen = false
        if (s != null) {
            externalScope.launch {
                try {
                    s.close(CloseReason(code.toShort(), reason ?: ""))
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun send(frameJson: String) {
        val s = session
        if (s == null || !isOpen) {
            Logger.w(TAG, "send ignored: WebSocket not open")
            return
        }
        externalScope.launch {
            try {
                s.send(frameJson)
            } catch (e: Throwable) {
                Logger.e(TAG, "Failed to send frame", e)
            }
        }
    }

    fun identify(token: String) {
        val osName = System.getProperty("os.name").lowercase()
        val (os, browser, device) =
            when {
                osName.contains("win") -> Triple("Windows", "Discord Windows", "Metrolist Desktop")
                osName.contains("mac") -> Triple("Mac OS X", "Discord Mac", "Metrolist Desktop")
                osName.contains("linux") -> Triple("Linux", "Discord Linux", "Metrolist Desktop")
                else -> Triple("Android", "Discord Android", appId)
            }
        val d =
            buildJsonObject {
                put("token", token)
                put("intents", 0)
                put(
                    "properties",
                    buildJsonObject {
                        put("os", os)
                        put("browser", browser)
                        put("device", device)
                    },
                )
                put("compress", false)
            }
        send(wrapOp(OP_IDENTIFY, d))
        Logger.i(TAG, "IDENTIFY sent (token length=${token.length})")
    }

    fun presenceUpdate(presenceJson: String) {
        send(presenceJson)
    }

    fun resume(
        sessionId: String,
        seq: Int,
        token: String,
    ) {
        val d =
            buildJsonObject {
                put("token", token)
                put("session_id", sessionId)
                put("seq", seq)
            }
        send(wrapOp(OP_RESUME, d))
        Logger.i(TAG, "RESUME sent (seq=$seq)")
    }

    fun heartbeat(seq: Int) {
        val root =
            buildJsonObject {
                put("op", OP_HEARTBEAT)
                if (seq > 0) put("d", seq) else put("d", JsonNull)
            }
        send(root.toString())
    }

    private suspend fun handleFrame(text: String) {
        val json =
            try {
                Json.parseToJsonElement(text).jsonObject
            } catch (e: Throwable) {
                Logger.e(TAG, "handleFrame: invalid JSON", e)
                return
            }

        val op = json["op"]?.jsonPrimitive?.int ?: -1
        val d = json["d"]
        val t = json["t"]?.jsonPrimitive?.contentOrNull
        val s = json["s"]?.jsonPrimitive?.intOrNull

        if (s != null && s > 0) _currentSeq = s

        when (op) {
            OP_HELLO -> {
                val interval = ((d as? JsonObject)?.get("heartbeat_interval") as? JsonPrimitive)?.longOrNull ?: DEFAULT_HEARTBEAT_MS
                Logger.d(TAG, "HELLO received, heartbeatInterval=${interval}ms")
                startHeartbeat(interval)
                _events.emit(GatewayEvent.Hello(interval))
            }

            OP_HEARTBEAT_ACK -> {
                lastAckAtMs = MetrolistClock.nowMs()
                _events.emit(GatewayEvent.HeartbeatAck(_currentSeq))
            }

            OP_DISPATCH -> {
                when (t) {
                    "READY" -> {
                        val data = d as? JsonObject ?: buildJsonObject {}
                        _sessionId = (data["session_id"] as? JsonPrimitive)?.content
                        val resumeUrl = (data["resume_gateway_url"] as? JsonPrimitive)?.contentOrNull
                        if (resumeUrl != null) gatewayUrl = resumeUrl
                        Logger.i(TAG, "READY received session_id=$_sessionId")
                        _events.emit(GatewayEvent.Ready(_sessionId ?: "", resumeUrl))
                    }

                    "RESUMED" -> {
                        Logger.i(TAG, "RESUMED received")
                        _events.emit(GatewayEvent.Resumed(_sessionId.orEmpty()))
                    }

                    else -> {
                        _events.emit(GatewayEvent.DiscordTextDispatch(op, t, d ?: JsonNull))
                    }
                }
            }

            OP_INVALID_SESSION -> {
                val resumable = d?.jsonPrimitive?.booleanOrNull ?: false
                Logger.w(TAG, "INVALID_SESSION resumable=$resumable")
                if (!resumable) resetForFreshIdentify()
                _events.emit(GatewayEvent.InvalidSession(resumable))
                close(4000, "invalid session")
            }

            OP_HEARTBEAT -> {
                heartbeat(_currentSeq)
            }

            OP_RECONNECT -> {
                Logger.w(TAG, "RECONNECT requested")
                close(4000, "reconnect requested")
            }

            else -> {
                _events.emit(GatewayEvent.DiscordTextDispatch(op, t, d ?: JsonNull))
            }
        }
    }

    private suspend fun handleClose(
        code: Int,
        reason: String,
        remote: Boolean,
    ) {
        if (!isOpen && session == null) return
        isOpen = false
        heartbeatJob?.cancel()
        heartbeatJob = null
        session = null

        Logger.w(TAG, "handleClose code=$code reason=$reason remote=$remote")
        _events.emit(GatewayEvent.Disconnected(code, reason, remote))

        if (code == 1000 && remote) {
            resetForFreshIdentify()
            return
        }

        val action = DiscordReconnectStrategy.decide(code, _sessionId != null, _currentSeq, _sessionId)

        when (action) {
            is ReconnectAction.SurfaceFatal -> {
                resetForFreshIdentify()
            }

            is ReconnectAction.RefreshAndReIdentify -> {
                _events.emit(GatewayEvent.RefreshToken)
            }

            is ReconnectAction.Resume, is ReconnectAction.ReIdentify -> {
                if (reconnectAttempts >= MAX_RECONNECT_ATTEMPTS) {
                    Logger.e(TAG, "Max reconnect attempts reached")
                    _events.emit(GatewayEvent.Disconnected(4000, "max reconnect attempts", remote = false))
                    return
                }
                reconnectAttempts++
                val delay = if (code == 429) 60000L else reconnectDelayMs(reconnectAttempts)
                Logger.i(TAG, "Reconnecting in ${delay}ms (attempt $reconnectAttempts)")
                delay(delay.milliseconds)
                performReconnect(action)
            }
        }
    }

    private suspend fun performReconnect(action: ReconnectAction) {
        try {
            connect()
            val token = tokenProvider()
            when (action) {
                is ReconnectAction.Resume -> {
                    resume(action.sessionId, action.seq, token)
                }

                is ReconnectAction.ReIdentify -> {
                    identify(token)
                }

                else -> {}
            }
        } catch (e: Throwable) {
            Logger.e(TAG, "performReconnect failed", e)
        }
    }

    private fun startHeartbeat(intervalMs: Long) {
        heartbeatJob?.cancel()
        val jittered = (intervalMs * 0.9).toLong() // More aggressive jitter
        lastAckAtMs = MetrolistClock.nowMs()
        heartbeatJob =
            externalScope.launch {
                while (isActive && isOpen) {
                    delay(jittered.milliseconds)
                    if (!isActive || !isOpen) break
                    if (MetrolistClock.nowMs() - lastAckAtMs > intervalMs + 15000L) {
                        Logger.w(TAG, "Heartbeat timeout")
                        close(4000, "heartbeat timeout")
                        break
                    }
                    heartbeat(_currentSeq)
                }
            }
    }

    private fun wrapOp(
        op: Int,
        d: JsonObject,
    ): String =
        buildJsonObject {
            put("op", op)
            put("d", d)
        }.toString()

    private fun reconnectDelayMs(attempt: Int): Long = (1000L * (1 shl (attempt - 1))).coerceAtMost(64000L)

    fun resetForFreshIdentify() {
        _sessionId = null
        _currentSeq = 0
        reconnectAttempts = 0
        gatewayUrl = DEFAULT_GATEWAY_URL
    }

    companion object {
        private const val TAG = "DiscordSvc"
        private const val DEFAULT_GATEWAY_URL = "wss://gateway.discord.gg/?v=10&encoding=json"
        private const val DEFAULT_HEARTBEAT_MS = 41250L
        private const val MAX_RECONNECT_ATTEMPTS = 7

        private const val OP_DISPATCH = 0
        private const val OP_HEARTBEAT = 1
        private const val OP_IDENTIFY = 2
        private const val OP_PRESENCE_UPDATE = 3
        private const val OP_RESUME = 6
        private const val OP_RECONNECT = 7
        private const val OP_INVALID_SESSION = 9
        private const val OP_HELLO = 10
        private const val OP_HEARTBEAT_ACK = 11
    }
}
