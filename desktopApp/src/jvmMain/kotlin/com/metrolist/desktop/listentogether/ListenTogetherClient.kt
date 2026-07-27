/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.listentogether

import com.metrolist.listentogether.codec.MessageCodec
import com.metrolist.shared.listentogether.network.*
import com.metrolist.shared.listentogether.network.isAllowedListenTogetherServerUrl
import com.metrolist.shared.settings.Settings
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.url
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readBytes
import io.ktor.websocket.readReason
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.time.Duration.Companion.milliseconds

enum class ConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    ERROR,
}

enum class RoomRole {
    HOST,
    GUEST,
    NONE,
}

data class LogEntry(
    val timestamp: String,
    val level: LogLevel,
    val message: String,
    val details: String? = null,
)

enum class LogLevel {
    INFO,
    WARNING,
    ERROR,
    DEBUG,
}

sealed class PendingAction {
    data class CreateRoom(
        val username: String,
    ) : PendingAction()

    data class JoinRoom(
        val roomCode: String,
        val username: String,
    ) : PendingAction()
}

sealed class ListenTogetherEvent {
    data class Connected(
        val userId: String,
    ) : ListenTogetherEvent()

    data object Disconnected : ListenTogetherEvent()

    data class ConnectionError(
        val error: String,
    ) : ListenTogetherEvent()

    data class Reconnecting(
        val attempt: Int,
        val maxAttempts: Int,
    ) : ListenTogetherEvent()

    data class RoomCreated(
        val roomCode: String,
        val userId: String,
    ) : ListenTogetherEvent()

    data class JoinRequestReceived(
        val userId: String,
        val username: String,
    ) : ListenTogetherEvent()

    data class JoinApproved(
        val roomCode: String,
        val userId: String,
        val state: RoomState,
    ) : ListenTogetherEvent()

    data class JoinRejected(
        val reason: String,
    ) : ListenTogetherEvent()

    data class UserJoined(
        val userId: String,
        val username: String,
    ) : ListenTogetherEvent()

    data class UserLeft(
        val userId: String,
        val username: String,
    ) : ListenTogetherEvent()

    data class HostChanged(
        val newHostId: String,
        val newHostName: String,
        val wasHost: Boolean,
        val isHost: Boolean,
    ) : ListenTogetherEvent()

    data class Kicked(
        val reason: String,
    ) : ListenTogetherEvent()

    data class Reconnected(
        val roomCode: String,
        val userId: String,
        val state: RoomState,
        val isHost: Boolean,
    ) : ListenTogetherEvent()

    data class UserReconnected(
        val userId: String,
        val username: String,
    ) : ListenTogetherEvent()

    data class UserDisconnected(
        val userId: String,
        val username: String,
    ) : ListenTogetherEvent()

    data class PlaybackSync(
        val action: PlaybackActionPayload,
    ) : ListenTogetherEvent()

    data class BufferWait(
        val trackId: String,
        val waitingFor: List<String>,
    ) : ListenTogetherEvent()

    data class BufferComplete(
        val trackId: String,
    ) : ListenTogetherEvent()

    data class SyncStateReceived(
        val state: SyncStatePayload,
    ) : ListenTogetherEvent()

    data class SuggestionReceived(
        val suggestionId: String,
        val fromUserId: String,
        val fromUsername: String,
        val trackInfo: TrackInfo,
    ) : ListenTogetherEvent()

    data class SuggestionApproved(
        val suggestionId: String,
        val trackInfo: TrackInfo,
    ) : ListenTogetherEvent()

    data class SuggestionRejected(
        val suggestionId: String,
        val reason: String?,
    ) : ListenTogetherEvent()

    data class ServerError(
        val code: String,
        val message: String,
    ) : ListenTogetherEvent()
}

class ListenTogetherClient {
    companion object {
        private const val SECRET_SEPARATOR = "\n---\n"
        private const val TAG = "ListenTogether"
        private val DEFAULT_SERVER_URL = ListenTogetherServers.defaultServerUrl
        private const val MAX_RECONNECT_ATTEMPTS = 15
        private const val INITIAL_RECONNECT_DELAY_MS = 1000L
        private const val MAX_RECONNECT_DELAY_MS = 120000L
        private const val PING_INTERVAL_MS = 2_000L
        private const val MAX_LOG_ENTRIES = 500
        private const val MAX_FRAME_SIZE_BYTES = 256L * 1024
        private const val MESSAGE_QUEUE_CAPACITY = 64
        private const val SESSION_GRACE_PERIOD_MS = 10 * 60 * 1000L

        @Volatile
        private var instance: ListenTogetherClient? = null

        fun getInstance(): ListenTogetherClient =
            instance ?: synchronized(this) {
                instance ?: ListenTogetherClient().also { instance = it }
            }
    }

    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()

    private val _roomState = MutableStateFlow<RoomState?>(null)
    val roomState: StateFlow<RoomState?> = _roomState.asStateFlow()

    private val _role = MutableStateFlow(RoomRole.NONE)
    val role: StateFlow<RoomRole> = _role.asStateFlow()

    private val _userId = MutableStateFlow<String?>(null)
    val userId: StateFlow<String?> = _userId.asStateFlow()

    private val _pendingJoinRequests = MutableStateFlow<List<JoinRequestPayload>>(emptyList())
    val pendingJoinRequests: StateFlow<List<JoinRequestPayload>> = _pendingJoinRequests.asStateFlow()

    private val _bufferingUsers = MutableStateFlow<List<String>>(emptyList())
    val bufferingUsers: StateFlow<List<String>> = _bufferingUsers.asStateFlow()

    private val _pendingSuggestions = MutableStateFlow<List<SuggestionReceivedPayload>>(emptyList())
    val pendingSuggestions: StateFlow<List<SuggestionReceivedPayload>> = _pendingSuggestions.asStateFlow()

    private val _blockedUsernames = MutableStateFlow<Set<String>>(emptySet())
    val blockedUsernames: StateFlow<Set<String>> = _blockedUsernames.asStateFlow()

    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()

    private val _events = MutableSharedFlow<ListenTogetherEvent>()
    val events: SharedFlow<ListenTogetherEvent> = _events.asSharedFlow()
    private val eventQueue =
        Channel<ListenTogetherEvent>(
            capacity = MESSAGE_QUEUE_CAPACITY,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )

    private data class OutgoingMessage(
        val session: DefaultClientWebSocketSession,
        val type: String,
        val data: ByteArray,
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (javaClass != other?.javaClass) return false

            other as OutgoingMessage

            if (session != other.session) return false
            if (type != other.type) return false
            if (!data.contentEquals(other.data)) return false

            return true
        }

        override fun hashCode(): Int {
            var result = session.hashCode()
            result = 31 * result + type.hashCode()
            result = 31 * result + data.contentHashCode()
            return result
        }
    }

    private val outgoingMessages =
        Channel<OutgoingMessage>(
            capacity = MESSAGE_QUEUE_CAPACITY,
        )

    private val codec = MessageCodec(true)

    private var webSocketSession: DefaultClientWebSocketSession? = null
    private var pingJob: Job? = null
    private var reconnectAttempts = 0

    @Volatile
    private var closed = false

    private var sessionToken: String? = null
    private var storedUsername: String? = null
    private var storedRoomCode: String? = null
    private var wasHost: Boolean = false
    private var sessionStartTime: Long = 0

    private var pendingAction: PendingAction? = null

    private var serverUrl: String = DEFAULT_SERVER_URL
    private val serverClock = ServerClock { System.nanoTime() / 1_000_000L }
    private var pingSequence = 0L
    private var lastPongSequence = 0L
    private var lastPlaybackRevision = 0L

    init {
        restorePersistedSession()
        scope.launch {
            for (event in eventQueue) _events.emit(event)
        }
        scope.launch {
            for (message in outgoingMessages) {
                if (webSocketSession !== message.session) continue
                runCatching {
                    message.session.send(Frame.Binary(fin = true, data = message.data))
                }.onFailure {
                    log(LogLevel.ERROR, "Failed to send message", "${message.type}: ${it.message}")
                }
            }
        }
    }

    private val client =
        HttpClient(CIO) {
            install(WebSockets) {
                maxFrameSize = MAX_FRAME_SIZE_BYTES
            }
            install(HttpTimeout) {
                connectTimeoutMillis = 30_000
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                socketTimeoutMillis = 60_000
            }
        }

    fun setServerUrl(url: String) {
        serverUrl = url.takeIf(::isAllowedListenTogetherServerUrl) ?: DEFAULT_SERVER_URL
    }

    private fun calculateBackoffDelay(attempt: Int): Long {
        val exponentialDelay = INITIAL_RECONNECT_DELAY_MS * (2 shl (minOf(attempt - 1, 4)))
        val cappedDelay = minOf(exponentialDelay, MAX_RECONNECT_DELAY_MS)
        val jitter = (cappedDelay * 0.2 * Math.random()).toLong()
        return cappedDelay + jitter
    }

    private fun log(
        level: LogLevel,
        message: String,
        details: String? = null,
    ) {
        val timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss.SSS"))
        val entry = LogEntry(timestamp, level, message, sanitizeLogDetails(message, details))

        _logs.value = (_logs.value + entry).takeLast(MAX_LOG_ENTRIES)

        println("[$TAG] ${level.name}: $message")
    }

    private fun sanitizeLogDetails(
        message: String,
        details: String?,
    ): String? =
        when (message) {
            "Ignored stale playback revision",
            "Received binary message",
            "Playback sync",
            "Waiting for buffering",
            "Sending message",
            -> details

            "Connection closed" -> details?.substringBefore(", Reason:")

            "Failed to send message", "Error encoding message", "Server error" -> details?.substringBefore(':')

            "Reconnected to room" -> details?.substringAfterLast(", ")

            else -> null
        }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun connect() {
        if (closed) return
        if (_connectionState.value == ConnectionState.CONNECTED ||
            _connectionState.value == ConnectionState.CONNECTING
        ) {
            log(LogLevel.WARNING, "Already connected or connecting")
            return
        }

        _connectionState.value = ConnectionState.CONNECTING
        log(LogLevel.INFO, "Connecting to server")

        scope.launch {
            try {
                val session =
                    client.webSocketSession {
                        url(serverUrl)
                    }
                webSocketSession = session
                log(LogLevel.INFO, "Connected to server")
                _connectionState.value = ConnectionState.CONNECTED
                reconnectAttempts = 0
                serverClock.reset()
                pingSequence = 0L
                lastPongSequence = 0L
                startPingJob()
                if (pendingAction != null) {
                    executePendingAction()
                } else {
                    sessionToken?.let { sendMessage(MessageTypes.RECONNECT, ReconnectPayload(it)) }
                }

                try {
                    for (frame in session.incoming) {
                        when (frame) {
                            is Frame.Text -> {
                                log(LogLevel.DEBUG, "Received text message (unexpected)", frame.readText())
                            }

                            is Frame.Binary -> {
                                handleMessage(frame.readBytes())
                            }

                            is Frame.Close -> {
                                val reason = frame.readReason()
                                val closeCode = reason?.code?.toInt() ?: 1000
                                val closeReason = reason?.message ?: ""
                                log(
                                    LogLevel.INFO,
                                    "Server closing connection",
                                    "Code: $closeCode, Reason: $closeReason",
                                )
                            }

                            else -> {}
                        }
                    }
                    val reason = session.closeReason.await()
                    val closeCode = reason?.code?.toInt() ?: 1000
                    val closeMessage = reason?.message ?: ""
                    log(LogLevel.INFO, "Connection closed", "Code: $closeCode, Reason: $closeMessage")
                    handleDisconnect(session)
                } catch (e: Exception) {
                    val reason = runCatching { session.closeReason.await() }.getOrNull()
                    if (reason != null) {
                        log(LogLevel.INFO, "Connection closed", "Code: ${reason.code}, Reason: ${reason.message}")
                        handleDisconnect(session)
                    } else {
                        log(LogLevel.ERROR, "Connection failure", e.message)
                        if (webSocketSession === session) handleConnectionFailure(e)
                    }
                } finally {
                    if (webSocketSession === session) {
                        webSocketSession = null
                    }
                }
            } catch (e: Exception) {
                log(LogLevel.ERROR, "Connection failure", e.message)
                handleConnectionFailure(e)
            }
        }
    }

    private fun executePendingAction() {
        val action = pendingAction ?: return
        pendingAction = null

        when (action) {
            is PendingAction.CreateRoom -> {
                log(LogLevel.INFO, "Executing pending create room", action.username)
                sendCreateRoom(action.username)
            }

            is PendingAction.JoinRoom -> {
                log(LogLevel.INFO, "Executing pending join room", "${action.roomCode} as ${action.username}")
                sendJoinRoom(action.roomCode.uppercase(), action.username)
            }
        }
    }

    private fun persistSession() {
        val token = sessionToken
        val roomCode = storedRoomCode
        val username = storedUsername
        if (token.isNullOrBlank() || roomCode.isNullOrBlank() || username.isNullOrBlank()) {
            clearPersistedSession()
            return
        }
        val raw =
            listOf(
                token,
                roomCode,
                username,
                wasHost.toString(),
                sessionStartTime.toString(),
                serverUrl,
            ).joinToString(SECRET_SEPARATOR)
        Settings.shared.listenTogetherDesktopSession = raw
    }

    private fun clearPersistedSession() {
        Settings.shared.listenTogetherDesktopSession = ""
    }

    private fun restorePersistedSession() {
        val raw = Settings.shared.listenTogetherDesktopSession
        if (raw.isBlank()) return
        val parts = raw.split(SECRET_SEPARATOR)
        if (parts.size < 3) return
        sessionToken = parts.getOrNull(0)
        storedRoomCode = parts.getOrNull(1)
        storedUsername = parts.getOrNull(2)
        wasHost = parts.getOrNull(3)?.toBooleanStrictOrNull() ?: false
        sessionStartTime = parts.getOrNull(4)?.toLongOrNull() ?: 0L
        serverUrl = parts.getOrNull(5).takeUnless { it.isNullOrBlank() } ?: serverUrl
    }

    fun tryResumeSession() {
        if (_connectionState.value == ConnectionState.CONNECTED || sessionToken.isNullOrBlank()) return
        connect()
    }

    fun disconnect() {
        log(LogLevel.INFO, "Disconnecting from server")
        pingJob?.cancel()
        pingJob = null
        val session = webSocketSession
        webSocketSession = null
        scope.launch {
            runCatching { session?.close(CloseReason(CloseReason.Codes.NORMAL, "User disconnected")) }
        }
        _connectionState.value = ConnectionState.DISCONNECTED

        sessionToken = null
        storedRoomCode = null
        storedUsername = null
        clearPersistedSession()
        pendingAction = null
        _roomState.value = null
        _role.value = RoomRole.NONE
        _userId.value = null
        _pendingJoinRequests.value = emptyList()
        _bufferingUsers.value = emptyList()
        lastPlaybackRevision = 0L
        serverClock.reset()

        reconnectAttempts = 0

        scope.launch { _events.emit(ListenTogetherEvent.Disconnected) }
    }

    private fun startPingJob() {
        pingJob?.cancel()
        pingJob =
            scope.launch {
                while (true) {
                    sendPing()
                    delay(PING_INTERVAL_MS.milliseconds)
                }
            }
    }

    private fun handleDisconnect(session: DefaultClientWebSocketSession) {
        if (webSocketSession !== session) return
        pingJob?.cancel()
        pingJob = null

        _connectionState.value = ConnectionState.DISCONNECTED
        _pendingJoinRequests.value = emptyList()
        _bufferingUsers.value = emptyList()

        if (sessionToken != null && _roomState.value != null) {
            log(LogLevel.INFO, "Connection lost, will attempt to reconnect")
            handleConnectionFailure(Exception("Connection lost"))
        } else {
            scope.launch { _events.emit(ListenTogetherEvent.Disconnected) }
        }
    }

    private fun handleConnectionFailure(t: Throwable) {
        pingJob?.cancel()
        pingJob = null

        val shouldReconnect = sessionToken != null || _roomState.value != null || pendingAction != null

        if (reconnectAttempts < MAX_RECONNECT_ATTEMPTS && shouldReconnect) {
            reconnectAttempts++
            _connectionState.value = ConnectionState.RECONNECTING

            val delayMs = calculateBackoffDelay(reconnectAttempts)
            val delaySeconds = delayMs / 1000

            log(
                LogLevel.INFO,
                "Attempting reconnect",
                "Attempt $reconnectAttempts/$MAX_RECONNECT_ATTEMPTS, waiting ${delaySeconds}s",
            )

            scope.launch {
                _events.emit(ListenTogetherEvent.Reconnecting(reconnectAttempts, MAX_RECONNECT_ATTEMPTS))
                delay(delayMs.milliseconds)

                if (_connectionState.value == ConnectionState.RECONNECTING ||
                    _connectionState.value == ConnectionState.DISCONNECTED
                ) {
                    connect()
                }
            }
        } else {
            _connectionState.value = ConnectionState.ERROR

            if (sessionToken != null) {
                log(
                    LogLevel.ERROR,
                    "Reconnection failed",
                    "Max attempts reached",
                )
                scope.launch {
                    _events.emit(
                        ListenTogetherEvent.ConnectionError(
                            "Connection failed after $MAX_RECONNECT_ATTEMPTS attempts. ${t.message ?: "Unknown error"}",
                        ),
                    )
                }
            } else {
                sessionToken = null
                storedRoomCode = null
                storedUsername = null
                _roomState.value = null
                _role.value = RoomRole.NONE

                scope.launch {
                    _events.emit(ListenTogetherEvent.ConnectionError(t.message ?: "Unknown error"))
                }
            }
        }
    }

    private fun acceptRevision(revision: Long): Boolean {
        if (revision <= 0L) return true
        if (revision < lastPlaybackRevision) {
            log(LogLevel.DEBUG, "Ignored stale playback revision", "$revision < $lastPlaybackRevision")
            return false
        }
        lastPlaybackRevision = maxOf(lastPlaybackRevision, revision)
        return true
    }

    private fun handleMessage(data: ByteArray) {
        log(LogLevel.DEBUG, "Received binary message", "${data.size} bytes")

        try {
            val (msgType, payloadBytes) = codec.decode(data)

            when (msgType) {
                MessageTypes.ROOM_CREATED -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? RoomCreatedPayload ?: return
                    _userId.value = payload.userId
                    _role.value = RoomRole.HOST
                    sessionToken = payload.sessionToken
                    storedRoomCode = payload.roomCode
                    wasHost = true
                    lastPlaybackRevision = 0L
                    sessionStartTime = System.currentTimeMillis()
                    persistSession()

                    _roomState.value =
                        RoomState(
                            roomCode = payload.roomCode,
                            hostId = payload.userId,
                            users = listOf(UserInfo(payload.userId, storedUsername ?: "", true)),
                            isPlaying = false,
                            position = 0,
                            lastUpdate = System.currentTimeMillis(),
                            volume = 1f,
                        )

                    log(LogLevel.INFO, "Room created", "Code: ${payload.roomCode}")
                    eventQueue.trySend(ListenTogetherEvent.RoomCreated(payload.roomCode, payload.userId))
                }

                MessageTypes.JOIN_REQUEST -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? JoinRequestPayload ?: return

                    if (isUserBlocked(payload.username)) {
                        log(LogLevel.INFO, "Join request from blocked user ignored", "User: ${payload.username}")
                        rejectJoin(payload.userId, "You are blocked")
                        return
                    }

                    _pendingJoinRequests.value += payload
                    log(LogLevel.INFO, "Join request received", "User: ${payload.username}")
                    eventQueue.trySend(ListenTogetherEvent.JoinRequestReceived(payload.userId, payload.username))
                }

                MessageTypes.JOIN_APPROVED -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? JoinApprovedPayload ?: return
                    _userId.value = payload.userId
                    _role.value = RoomRole.GUEST
                    sessionToken = payload.sessionToken
                    storedRoomCode = payload.roomCode
                    wasHost = false
                    sessionStartTime = System.currentTimeMillis()
                    persistSession()

                    _roomState.value = payload.state
                    lastPlaybackRevision = payload.state.revision

                    log(LogLevel.INFO, "Joined room", "Code: ${payload.roomCode}")
                    eventQueue.trySend(ListenTogetherEvent.JoinApproved(payload.roomCode, payload.userId, payload.state))
                }

                MessageTypes.JOIN_REJECTED -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? JoinRejectedPayload ?: return
                    log(LogLevel.WARNING, "Join rejected", payload.reason)
                    eventQueue.trySend(ListenTogetherEvent.JoinRejected(payload.reason))
                }

                MessageTypes.USER_JOINED -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? UserJoinedPayload ?: return
                    _roomState.value =
                        _roomState.value?.let { state ->
                            state.copy(
                                users = state.users + UserInfo(payload.userId, payload.username, false),
                            )
                        }
                    _pendingJoinRequests.value = _pendingJoinRequests.value.filter { it.userId != payload.userId }

                    log(LogLevel.INFO, "User joined", payload.username)
                    eventQueue.trySend(ListenTogetherEvent.UserJoined(payload.userId, payload.username))
                }

                MessageTypes.USER_LEFT -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? UserLeftPayload ?: return
                    _roomState.value =
                        _roomState.value?.let { state ->
                            state.copy(
                                users = state.users.filter { it.userId != payload.userId },
                            )
                        }
                    log(LogLevel.INFO, "User left", payload.username)
                    eventQueue.trySend(ListenTogetherEvent.UserLeft(payload.userId, payload.username))
                }

                MessageTypes.HOST_CHANGED -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? HostChangedPayload ?: return
                    val previousRole = _role.value
                    _roomState.value =
                        _roomState.value?.let { state ->
                            state.copy(
                                hostId = payload.newHostId,
                                users =
                                    state.users.map {
                                        it.copy(isHost = it.userId == payload.newHostId)
                                    },
                            )
                        }
                    if (payload.newHostId == _userId.value) {
                        _role.value = RoomRole.HOST
                    } else if (_role.value == RoomRole.HOST) {
                        _role.value = RoomRole.GUEST
                    }
                    log(LogLevel.INFO, "Host changed", "New host: ${payload.newHostName}")
                    eventQueue.trySend(
                        ListenTogetherEvent.HostChanged(
                            payload.newHostId,
                            payload.newHostName,
                            previousRole == RoomRole.HOST,
                            _role.value == RoomRole.HOST,
                        ),
                    )
                }

                MessageTypes.KICKED -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? KickedPayload ?: return
                    log(LogLevel.WARNING, "Kicked from room", payload.reason)
                    sessionToken = null
                    clearPersistedSession()
                    _roomState.value = null
                    _role.value = RoomRole.NONE
                    lastPlaybackRevision = 0L
                    eventQueue.trySend(ListenTogetherEvent.Kicked(payload.reason))
                }

                MessageTypes.SYNC_PLAYBACK -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? PlaybackActionPayload ?: return
                    if (!acceptRevision(payload.revision)) return
                    log(LogLevel.DEBUG, "Playback sync", "Action: ${payload.action}")

                    when (payload.action) {
                        PlaybackActions.PLAY -> {
                            _roomState.value =
                                _roomState.value?.let { state ->
                                    state.copy(
                                        isPlaying = true,
                                        position = payload.position ?: state.position,
                                        lastUpdate = payload.serverTime ?: state.lastUpdate,
                                        revision = maxOf(state.revision, payload.revision),
                                    )
                                }
                        }

                        PlaybackActions.PAUSE -> {
                            _roomState.value =
                                _roomState.value?.let { state ->
                                    state.copy(
                                        isPlaying = false,
                                        position = payload.position ?: state.position,
                                        lastUpdate = payload.serverTime ?: state.lastUpdate,
                                        revision = maxOf(state.revision, payload.revision),
                                    )
                                }
                        }

                        PlaybackActions.SEEK -> {
                            _roomState.value =
                                _roomState.value?.let { state ->
                                    state.copy(
                                        position = payload.position ?: state.position,
                                        lastUpdate = payload.serverTime ?: state.lastUpdate,
                                        revision = maxOf(state.revision, payload.revision),
                                    )
                                }
                        }

                        PlaybackActions.CHANGE_TRACK -> {
                            _roomState.value =
                                _roomState.value?.copy(
                                    currentTrack = payload.trackInfo,
                                    isPlaying = false,
                                    position = payload.position ?: 0,
                                    lastUpdate = payload.serverTime ?: _roomState.value?.lastUpdate ?: 0L,
                                    queue =
                                        if (payload.revision > 0L) {
                                            payload.queue.orEmpty()
                                        } else {
                                            _roomState.value?.queue.orEmpty()
                                        },
                                    revision = maxOf(_roomState.value?.revision ?: 0L, payload.revision),
                                )
                        }

                        PlaybackActions.QUEUE_ADD -> {
                            val ti = payload.trackInfo
                            if (ti != null) {
                                val currentQueue = _roomState.value?.queue ?: emptyList()
                                val updatedQueue =
                                    if (payload.revision > 0L) {
                                        payload.queue.orEmpty()
                                    } else {
                                        if (payload.insertNext == true) {
                                            listOf(ti) + currentQueue
                                        } else {
                                            currentQueue + ti
                                        }
                                    }
                                _roomState.value =
                                    _roomState.value?.copy(
                                        queue = updatedQueue,
                                        revision = maxOf(_roomState.value?.revision ?: 0L, payload.revision),
                                    )
                            }
                        }

                        PlaybackActions.QUEUE_REMOVE -> {
                            val id = payload.trackId
                            if (!id.isNullOrEmpty()) {
                                val currentQueue = _roomState.value?.queue ?: emptyList()
                                _roomState.value =
                                    _roomState.value?.copy(
                                        queue =
                                            if (payload.revision > 0L) {
                                                payload.queue.orEmpty()
                                            } else {
                                                currentQueue.filter { it.id != id }
                                            },
                                        revision = maxOf(_roomState.value?.revision ?: 0L, payload.revision),
                                    )
                            }
                        }

                        PlaybackActions.QUEUE_CLEAR -> {
                            _roomState.value =
                                _roomState.value?.copy(
                                    queue = emptyList(),
                                    revision = maxOf(_roomState.value?.revision ?: 0L, payload.revision),
                                )
                        }

                        PlaybackActions.SET_VOLUME -> {
                            val vol = payload.volume
                            if (vol != null) {
                                _roomState.value =
                                    _roomState.value?.copy(
                                        volume = vol.coerceIn(0f, 1f),
                                        revision = maxOf(_roomState.value?.revision ?: 0L, payload.revision),
                                    )
                            }
                        }

                        PlaybackActions.SYNC_QUEUE -> {
                            _roomState.value =
                                _roomState.value?.copy(
                                    queue = payload.queue.orEmpty(),
                                    revision = maxOf(_roomState.value?.revision ?: 0L, payload.revision),
                                )
                        }
                    }

                    eventQueue.trySend(ListenTogetherEvent.PlaybackSync(payload))
                }

                MessageTypes.BUFFER_WAIT -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? BufferWaitPayload ?: return
                    _bufferingUsers.value = payload.waitingFor
                    log(LogLevel.DEBUG, "Waiting for buffering", "Users: ${payload.waitingFor.size}")
                    eventQueue.trySend(ListenTogetherEvent.BufferWait(payload.trackId, payload.waitingFor))
                }

                MessageTypes.BUFFER_COMPLETE -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? BufferCompletePayload ?: return
                    _bufferingUsers.value = emptyList()
                    log(LogLevel.INFO, "All users buffered", "Track: ${payload.trackId}")
                    eventQueue.trySend(ListenTogetherEvent.BufferComplete(payload.trackId))
                }

                MessageTypes.SYNC_STATE -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? SyncStatePayload ?: return
                    if (!acceptRevision(payload.revision)) return
                    log(LogLevel.DEBUG, "Sync state received")
                    _roomState.value =
                        _roomState.value?.copy(
                            currentTrack = payload.currentTrack,
                            isPlaying = payload.isPlaying,
                            position = payload.position,
                            lastUpdate = payload.lastUpdate,
                            queue = payload.queue ?: _roomState.value?.queue.orEmpty(),
                            volume = payload.volume ?: _roomState.value?.volume ?: 1f,
                            revision = maxOf(_roomState.value?.revision ?: 0L, payload.revision),
                        )
                    eventQueue.trySend(ListenTogetherEvent.SyncStateReceived(payload))
                }

                MessageTypes.PONG -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? PongPayload ?: return
                    if (payload.sequence <= lastPongSequence) return
                    lastPongSequence = payload.sequence
                    val firstSample = serverClock.recordSample(payload.clientTime, payload.serverReceiveTime, payload.serverSendTime)
                    if (firstSample && isInRoom) requestSync()
                }

                MessageTypes.RECONNECTED -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? ReconnectedPayload ?: return
                    _userId.value = payload.userId
                    _role.value = if (payload.isHost) RoomRole.HOST else RoomRole.GUEST
                    _roomState.value = payload.state
                    lastPlaybackRevision = payload.state.revision
                    persistSession()
                    log(LogLevel.INFO, "Reconnected to room", "Code: ${payload.roomCode}, isHost: ${payload.isHost}")
                    eventQueue.trySend(ListenTogetherEvent.Reconnected(payload.roomCode, payload.userId, payload.state, payload.isHost))
                }

                MessageTypes.USER_RECONNECTED -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? UserReconnectedPayload ?: return
                    log(LogLevel.INFO, "User reconnected", payload.username)
                    eventQueue.trySend(ListenTogetherEvent.UserReconnected(payload.userId, payload.username))
                }

                MessageTypes.USER_DISCONNECTED -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? UserDisconnectedPayload ?: return
                    log(LogLevel.INFO, "User temporarily disconnected", payload.username)
                    eventQueue.trySend(ListenTogetherEvent.UserDisconnected(payload.userId, payload.username))
                }

                MessageTypes.SUGGESTION_RECEIVED -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? SuggestionReceivedPayload ?: return
                    _pendingSuggestions.value += payload
                    log(LogLevel.INFO, "Suggestion received", "${payload.fromUsername}: ${payload.trackInfo.title}")
                    eventQueue.trySend(
                        ListenTogetherEvent.SuggestionReceived(
                            payload.suggestionId,
                            payload.fromUserId,
                            payload.fromUsername,
                            payload.trackInfo,
                        ),
                    )
                }

                MessageTypes.SUGGESTION_APPROVED -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? SuggestionApprovedPayload ?: return
                    _pendingSuggestions.value =
                        _pendingSuggestions.value.filter { it.suggestionId != payload.suggestionId }
                    log(LogLevel.INFO, "Suggestion approved", payload.trackInfo.title)
                    eventQueue.trySend(ListenTogetherEvent.SuggestionApproved(payload.suggestionId, payload.trackInfo))
                }

                MessageTypes.SUGGESTION_REJECTED -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? SuggestionRejectedPayload ?: return
                    _pendingSuggestions.value =
                        _pendingSuggestions.value.filter { it.suggestionId != payload.suggestionId }
                    log(LogLevel.INFO, "Suggestion rejected", payload.suggestionId)
                    eventQueue.trySend(ListenTogetherEvent.SuggestionRejected(payload.suggestionId, payload.reason))
                }

                MessageTypes.ERROR -> {
                    val payload = codec.decodePayload(msgType, payloadBytes) as? ErrorPayload ?: return
                    log(LogLevel.ERROR, "Server error", "${payload.code}: ${payload.message}")
                    eventQueue.trySend(ListenTogetherEvent.ServerError(payload.code, payload.message))
                }
            }
        } catch (e: Exception) {
            log(LogLevel.ERROR, "Failed to handle message", e.message)
        }
    }

    private inline fun <reified T> sendMessage(
        type: String,
        payload: T?,
    ) {
        try {
            val data = codec.encode(type, payload)
            log(LogLevel.DEBUG, "Sending message", "$type (protobuf)")

            val session = webSocketSession
            if (session == null) {
                log(LogLevel.ERROR, "Failed to send message", "$type: socket not connected")
                return
            }
            if (outgoingMessages.trySend(OutgoingMessage(session, type, data)).isFailure) {
                log(LogLevel.ERROR, "Failed to send message", "$type: outgoing queue is full")
                scope.launch {
                    runCatching {
                        session.close(CloseReason(CloseReason.Codes.INTERNAL_ERROR, "Outgoing queue overflow"))
                    }
                }
            }
        } catch (e: Exception) {
            log(LogLevel.ERROR, "Error encoding message", "$type: ${e.message}")
        }
    }

    private fun sendMessageNoPayload(type: String) {
        sendMessage<Unit>(type, null)
    }

    private fun sendPing() {
        sendMessage(MessageTypes.PING, PingPayload(System.nanoTime() / 1_000_000L, ++pingSequence))
    }

    private fun sendCreateRoom(username: String) {
        sendMessage(MessageTypes.CREATE_ROOM, CreateRoomPayload(username))
    }

    private fun sendJoinRoom(
        roomCode: String,
        username: String,
    ) {
        sendMessage(MessageTypes.JOIN_ROOM, JoinRoomPayload(roomCode, username))
    }

    val isInRoom: Boolean get() = _roomState.value != null
    val isHost: Boolean get() = _role.value == RoomRole.HOST
    val hasPersistedSession: Boolean get() = sessionToken != null && storedRoomCode != null

    fun createRoom(username: String) {
        storedUsername = username
        if (_connectionState.value == ConnectionState.CONNECTED) {
            sendCreateRoom(username)
        } else {
            pendingAction = PendingAction.CreateRoom(username)
            connect()
        }
    }

    fun joinRoom(
        roomCode: String,
        username: String,
    ) {
        storedUsername = username
        storedRoomCode = roomCode
        if (_connectionState.value == ConnectionState.CONNECTED) {
            sendJoinRoom(roomCode, username)
        } else {
            pendingAction = PendingAction.JoinRoom(roomCode, username)
            connect()
        }
    }

    fun leaveRoom() {
        val session = webSocketSession
        val data = runCatching { codec.encode(MessageTypes.LEAVE_ROOM, null) }.getOrNull()
        scope.launch {
            if (session != null && data != null && webSocketSession === session) {
                runCatching { session.send(Frame.Binary(fin = true, data = data)) }
            }
            disconnect()
        }
    }

    fun approveJoin(userId: String) {
        sendMessage(MessageTypes.APPROVE_JOIN, ApproveJoinPayload(userId))
    }

    fun rejectJoin(
        userId: String,
        reason: String? = null,
    ) {
        sendMessage(MessageTypes.REJECT_JOIN, RejectJoinPayload(userId, reason))
    }

    fun kickUser(
        userId: String,
        reason: String? = null,
    ) {
        sendMessage(MessageTypes.KICK_USER, KickUserPayload(userId, reason))
    }

    fun transferHost(newHostId: String) {
        sendMessage(MessageTypes.TRANSFER_HOST, TransferHostPayload(newHostId))
    }

    fun sendPlaybackAction(
        action: String,
        trackId: String? = null,
        position: Long? = null,
        trackInfo: TrackInfo? = null,
        insertNext: Boolean? = null,
        queue: List<TrackInfo>? = null,
        queueTitle: String? = null,
        volume: Float? = null,
    ) {
        val payload =
            PlaybackActionPayload(
                action = action,
                trackId = trackId,
                position = position,
                trackInfo = trackInfo,
                insertNext = insertNext,
                queue = queue,
                queueTitle = queueTitle,
                volume = volume,
                capturedAtServerTime = serverClock.serverTimeNow(),
            )
        sendMessage(MessageTypes.PLAYBACK_ACTION, payload)
    }

    fun sendBufferReady(trackId: String) {
        sendMessage(MessageTypes.BUFFER_READY, BufferReadyPayload(trackId))
    }

    fun requestSync() {
        sendMessageNoPayload(MessageTypes.REQUEST_SYNC)
    }

    fun adjustedPosition(
        position: Long,
        effectiveAtServerTime: Long?,
        isPlaying: Boolean,
        duration: Long? = null,
    ): Long = serverClock.positionAt(position, effectiveAtServerTime, isPlaying, duration)

    fun serverTimeNow(): Long? = serverClock.serverTimeNow()

    fun suggestTrack(trackInfo: TrackInfo) {
        sendMessage(MessageTypes.SUGGEST_TRACK, SuggestTrackPayload(trackInfo))
    }

    fun approveSuggestion(suggestionId: String) {
        sendMessage(MessageTypes.APPROVE_SUGGESTION, ApproveSuggestionPayload(suggestionId))
        _pendingSuggestions.value = _pendingSuggestions.value.filter { it.suggestionId != suggestionId }
    }

    fun rejectSuggestion(
        suggestionId: String,
        reason: String? = null,
    ) {
        sendMessage(MessageTypes.REJECT_SUGGESTION, RejectSuggestionPayload(suggestionId, reason))
        _pendingSuggestions.value = _pendingSuggestions.value.filter { it.suggestionId != suggestionId }
    }

    fun blockUser(username: String) {
        _blockedUsernames.value += username
    }

    fun unblockUser(username: String) {
        _blockedUsernames.value -= username
    }

    fun isUserBlocked(username: String): Boolean = _blockedUsernames.value.contains(username)

    fun forceReconnect() {
        if (closed) return
        log(LogLevel.INFO, "Restarting connection transport")
        pingJob?.cancel()
        pingJob = null
        val session = webSocketSession
        webSocketSession = null
        _connectionState.value = ConnectionState.DISCONNECTED
        scope.launch {
            runCatching { session?.close(CloseReason(CloseReason.Codes.NORMAL, "Transport restart")) }
            connect()
        }
    }

    fun close() {
        if (closed) return
        closed = true
        pingJob?.cancel()
        pingJob = null
        val session = webSocketSession
        webSocketSession = null
        runCatching { session?.cancel() }
        client.close()
        scope.cancel()
        _connectionState.value = ConnectionState.DISCONNECTED
    }

    fun getPersistedRoomCode(): String? = storedRoomCode

    fun getSessionAge(): Long = if (sessionStartTime > 0) System.currentTimeMillis() - sessionStartTime else 0
}
