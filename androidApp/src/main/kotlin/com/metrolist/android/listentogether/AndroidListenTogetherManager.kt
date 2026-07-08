package com.metrolist.android.listentogether

import android.content.Context
import android.util.Log
import com.metrolist.android.playback.PlayerConnection
import com.metrolist.shared.listentogether.network.*
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.HttpTimeoutConfig
import io.ktor.client.plugins.websocket.DefaultClientWebSocketSession
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocketSession
import io.ktor.client.request.url
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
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

object AndroidListenTogetherManager {

    private val codec = AndroidListenTogetherCodec(compressionEnabled = true)

    private fun decode(data: ByteArray): Pair<String, ByteArray> {
        if (data.isEmpty()) return Pair("", byteArrayOf())
        return try {
            codec.decode(data)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode message: ${e.message}", e)
            Pair("", byteArrayOf())
        }
    }

    private fun decodePayload(msgType: String, payloadBytes: ByteArray): Any? {
        return try {
            codec.decodePayload(msgType, payloadBytes)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode payload for $msgType: ${e.message}", e)
            null
        }
    }

    private const val TAG = "AndroidListenTogether"
    enum class ConnectionState { DISCONNECTED, CONNECTING, CONNECTED, RECONNECTING, ERROR }
    enum class RoomRole { HOST, GUEST, NONE }
    enum class LogLevel { INFO, WARNING, ERROR, DEBUG }

    data class ListenTogetherServer(
        val name: String,
        val url: String,
        val location: String,
        val operator: String,
        val isCustom: Boolean = false,
    )

    data class LogEntry(
        val timestamp: String,
        val level: LogLevel,
        val message: String,
        val details: String? = null,
    )

    data class JoinRequest(
        val userId: String,
        val username: String,
    )

    data class SongSuggestion(
        val id: String,
        val fromUserId: String,
        val fromUsername: String,
        val trackInfo: TrackInfo,
    )

    sealed class Event {
        data class ToastMessage(val message: String) : Event()
        data class Error(val message: String) : Event()
    }

    private const val DEFAULT_SERVER_URL = "wss://metroserverx.meowery.eu/ws"
    private val DEFAULT_SERVER = ListenTogetherServer("The Meowery", DEFAULT_SERVER_URL, "Poland", "Nyx")
    private const val MAX_RECONNECT_ATTEMPTS = 10
    private const val PING_INTERVAL_MS = 25_000L
    private const val SYNC_DEBOUNCE_MS = 800L
    private const val MAX_LOG_ENTRIES = 500
    private const val LIST_SEPARATOR = "\n"
    private val logTimestampFormatter = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _connectionState = MutableStateFlow(ConnectionState.DISCONNECTED)
    val connectionState: StateFlow<ConnectionState> = _connectionState.asStateFlow()
    private val _roomState = MutableStateFlow<RoomState?>(null)
    val roomState: StateFlow<RoomState?> = _roomState.asStateFlow()
    private val _role = MutableStateFlow(RoomRole.NONE)
    val role: StateFlow<RoomRole> = _role.asStateFlow()
    private val _userId = MutableStateFlow<String?>(null)
    val userId: StateFlow<String?> = _userId.asStateFlow()
    private val _username = MutableStateFlow("")
    val username: StateFlow<String> = _username.asStateFlow()
    private val _serverUrl = MutableStateFlow(DEFAULT_SERVER_URL)
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()
    private val _events = MutableSharedFlow<Event>()
    val events: SharedFlow<Event> = _events.asSharedFlow()
    private val _pairedRoomCode = MutableStateFlow("")
    val pairedRoomCode: StateFlow<String> = _pairedRoomCode.asStateFlow()
    private val _autoJoinPairedRoom = MutableStateFlow(false)
    val autoJoinPairedRoom: StateFlow<Boolean> = _autoJoinPairedRoom.asStateFlow()
    private val _isInRoom = MutableStateFlow(false)
    val isInRoom: StateFlow<Boolean> = _isInRoom.asStateFlow()
    private val _autoApproveJoinRequests = MutableStateFlow(false)
    val autoApproveJoinRequests: StateFlow<Boolean> = _autoApproveJoinRequests.asStateFlow()
    private val _autoApproveSongSuggestions = MutableStateFlow(false)
    val autoApproveSongSuggestions: StateFlow<Boolean> = _autoApproveSongSuggestions.asStateFlow()
    private val _syncHostVolume = MutableStateFlow(true)
    val syncHostVolume: StateFlow<Boolean> = _syncHostVolume.asStateFlow()
    private val _blockedUsernames = MutableStateFlow<Set<String>>(emptySet())
    val blockedUsernames: StateFlow<Set<String>> = _blockedUsernames.asStateFlow()
    private val _pendingJoinRequests = MutableStateFlow<List<JoinRequest>>(emptyList())
    val pendingJoinRequests: StateFlow<List<JoinRequest>> = _pendingJoinRequests.asStateFlow()
    private val _pendingSuggestions = MutableStateFlow<List<SongSuggestion>>(emptyList())
    val pendingSuggestions: StateFlow<List<SongSuggestion>> = _pendingSuggestions.asStateFlow()
    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()
    private val _servers = MutableStateFlow(listOf(DEFAULT_SERVER))
    val servers: StateFlow<List<ListenTogetherServer>> = _servers.asStateFlow()

    private var playerConnection: PlayerConnection? = null
    private var webSocketSession: DefaultClientWebSocketSession? = null
    private var listenerJob: Job? = null
    private var pingJob: Job? = null
    private var playerSyncJob: Job? = null
    private var reconnectAttempts = 0
    private var isApplyingRemoteState = false
    private var sessionToken: String? = null
    private var pendingCreateRoom = false
    private var pendingJoinRoomCode: String? = null
    private var initialized = false
    private var lastSyncedQueueSignature: String? = null
    private var lastSyncedVolume: Float? = null

    val isGuestPlaybackLocked: Boolean
        get() = _role.value == RoomRole.GUEST && _isInRoom.value && !isApplyingRemoteState

    private val client = HttpClient(OkHttp) {
        install(WebSockets)
        install(HttpTimeout) {
            connectTimeoutMillis = 30_000
            requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
            socketTimeoutMillis = 60_000
        }
    }

    fun initialize(context: Context, playerConnection: PlayerConnection) {
        this.playerConnection = playerConnection
        if (!initialized) {
            _username.value = Settings.shared.listenTogetherUsername.ifBlank {
                Settings.shared.accountName.ifBlank { Settings.shared.accountChannelHandle }.ifBlank {
                    Settings.shared.accountEmail.substringBefore('@').ifBlank { "AndroidUser" }
                }
            }
            _serverUrl.value = Settings.shared.listenTogetherServerUrl.ifBlank { DEFAULT_SERVER_URL }
            _autoApproveJoinRequests.value = Settings.shared.listenTogetherAutoApproveJoinRequests
            _autoApproveSongSuggestions.value = Settings.shared.listenTogetherAutoApproveSongSuggestions
            _syncHostVolume.value = Settings.shared.listenTogetherSyncHostVolume
            _blockedUsernames.value = parseStringSet(Settings.shared.listenTogetherBlockedUsers)
            refreshServers()
            _pairedRoomCode.value = Settings.shared.listenTogetherPairedRoomCode
            _autoJoinPairedRoom.value = Settings.shared.listenTogetherAutoJoinPairedRoom
            initialized = true
        }
        startPlayerSyncObserver(playerConnection)
        if (_autoJoinPairedRoom.value && _pairedRoomCode.value.isNotBlank() && !_isInRoom.value && _username.value.isNotBlank()) {
            joinRoom(_pairedRoomCode.value)
        }
    }

    private fun startPlayerSyncObserver(playerConnection: PlayerConnection) {
        playerSyncJob?.cancel()
        playerSyncJob = scope.launch {
            var lastTrackId: String? = null
            var lastPlaying: Boolean? = null
            var lastPositionBucket: Long? = null
            while (true) {
                delay(SYNC_DEBOUNCE_MS)
                if (_role.value != RoomRole.HOST || !_isInRoom.value || isApplyingRemoteState) continue
                val song = playerConnection.currentSong.value
                val trackId = song?.id
                val isPlaying = playerConnection.isPlaying.value
                val position = playerConnection.currentPosition.value
                val volume = playerConnection.volume.value
                val positionBucket = position / 3000L

                _roomState.value?.let { state ->
                    _roomState.value =
                        state.copy(
                            currentTrack = song.toTrackInfo(),
                            isPlaying = isPlaying,
                            position = position,
                            lastUpdate = System.currentTimeMillis(),
                            volume = volume,
                            queue = playerConnection.queueSongs.value.mapNotNull { it.toTrackInfo() },
                        )
                }

                if (trackId != null && trackId != lastTrackId) {
                    sendPlaybackAction(PlaybackActionPayload(action = PlaybackActions.CHANGE_TRACK, trackId = trackId, position = 0L, trackInfo = song.toTrackInfo(), serverTime = System.currentTimeMillis()))
                    lastTrackId = trackId
                    lastPlaying = null
                    lastPositionBucket = null
                }

                sendQueueSnapshot()

                val previousVolume = lastSyncedVolume
                if (previousVolume == null || kotlin.math.abs(previousVolume - volume) > 0.01f) {
                    sendPlaybackAction(PlaybackActionPayload(action = PlaybackActions.SET_VOLUME, volume = volume, serverTime = System.currentTimeMillis()))
                    lastSyncedVolume = volume
                }

                if (trackId != null && lastPlaying != isPlaying) {
                    sendPlaybackAction(PlaybackActionPayload(action = if (isPlaying) PlaybackActions.PLAY else PlaybackActions.PAUSE, trackId = trackId, position = position, serverTime = System.currentTimeMillis()))
                    lastPlaying = isPlaying
                } else if (trackId != null && isPlaying && lastPositionBucket != positionBucket) {
                    sendPlaybackAction(PlaybackActionPayload(action = PlaybackActions.SEEK, trackId = trackId, position = position, serverTime = System.currentTimeMillis()))
                    lastPositionBucket = positionBucket
                }
            }
        }
    }

    private fun parseStringSet(raw: String): Set<String> =
        raw.split(LIST_SEPARATOR)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()

    private fun persistStringSet(values: Set<String>): String = values.sorted().joinToString(LIST_SEPARATOR)

    private fun refreshServers() {
        val customServers =
            Settings.shared.listenTogetherCustomServers
                .split(LIST_SEPARATOR)
                .map { it.trim() }
                .filter { it.startsWith("ws://") || it.startsWith("wss://") }
                .distinct()
                .map { ListenTogetherServer("Custom server", it, "Custom", "User", isCustom = true) }
        _servers.value = listOf(DEFAULT_SERVER) + customServers
    }

    private fun log(level: LogLevel, message: String, details: String? = null) {
        val entry = LogEntry(LocalDateTime.now().format(logTimestampFormatter), level, message, details)
        _logs.value = (_logs.value + entry).takeLast(MAX_LOG_ENTRIES)
        when (level) {
            LogLevel.ERROR -> Log.e(TAG, "$message ${details.orEmpty()}")
            LogLevel.WARNING -> Log.w(TAG, "$message ${details.orEmpty()}")
            else -> Log.d(TAG, "$message ${details.orEmpty()}")
        }
    }

    fun setUsername(value: String) {
        _username.value = value
        Settings.shared.listenTogetherUsername = value
    }

    fun setServerUrl(value: String) {
        val normalized = value.ifBlank { DEFAULT_SERVER_URL }
        _serverUrl.value = normalized
        Settings.shared.listenTogetherServerUrl = normalized
    }

    fun addCustomServer(url: String) {
        val normalized = url.trim()
        if (normalized.isBlank() || (!normalized.startsWith("ws://") && !normalized.startsWith("wss://"))) return
        val customServers =
            Settings.shared.listenTogetherCustomServers
                .split(LIST_SEPARATOR)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .toMutableSet()
        customServers += normalized
        Settings.shared.listenTogetherCustomServers = customServers.joinToString(LIST_SEPARATOR)
        refreshServers()
        setServerUrl(normalized)
    }

    fun setAutoApproveJoinRequests(enabled: Boolean) {
        _autoApproveJoinRequests.value = enabled
        Settings.shared.listenTogetherAutoApproveJoinRequests = enabled
    }

    fun setAutoApproveSongSuggestions(enabled: Boolean) {
        _autoApproveSongSuggestions.value = enabled
        Settings.shared.listenTogetherAutoApproveSongSuggestions = enabled
    }

    fun setSyncHostVolume(enabled: Boolean) {
        _syncHostVolume.value = enabled
        Settings.shared.listenTogetherSyncHostVolume = enabled
    }

    fun blockUser(username: String) {
        val name = username.trim()
        if (name.isBlank()) return
        _blockedUsernames.value = _blockedUsernames.value + name
        Settings.shared.listenTogetherBlockedUsers = persistStringSet(_blockedUsernames.value)
        _pendingJoinRequests.value = _pendingJoinRequests.value.filterNot { it.username.equals(name, ignoreCase = true) }
    }

    fun unblockUser(username: String) {
        _blockedUsernames.value = _blockedUsernames.value.filterNot { it.equals(username, ignoreCase = true) }.toSet()
        Settings.shared.listenTogetherBlockedUsers = persistStringSet(_blockedUsernames.value)
    }

    fun clearLogs() {
        _logs.value = emptyList()
    }

    fun setPairedRoomCode(value: String) {
        val sanitized = value.filter { it.isLetterOrDigit() }.take(8).uppercase()
        _pairedRoomCode.value = sanitized
        Settings.shared.listenTogetherPairedRoomCode = sanitized
    }
    fun setAutoJoinPairedRoom(enabled: Boolean) {
        _autoJoinPairedRoom.value = enabled
        Settings.shared.listenTogetherAutoJoinPairedRoom = enabled
    }
    fun pairCurrentRoom() {
        _roomState.value?.roomCode?.let {
            setPairedRoomCode(it)
            setAutoJoinPairedRoom(true)
        }
    }

    fun connect() {
        Log.d(TAG, "connect: state=${_connectionState.value} server=${_serverUrl.value}")
        if (_connectionState.value == ConnectionState.CONNECTING || _connectionState.value == ConnectionState.CONNECTED) return
        _connectionState.value = if (reconnectAttempts > 0) ConnectionState.RECONNECTING else ConnectionState.CONNECTING
        scope.launch {
            try {
                val session = client.webSocketSession { url(_serverUrl.value) }
                webSocketSession = session
                _connectionState.value = ConnectionState.CONNECTED
                Log.d(TAG, "websocket connected")
                reconnectAttempts = 0
                startPingJob()
                sendPendingAction()
                listenerJob?.cancel()
                listenerJob = launch {
                    try {
                        for (frame in session.incoming) {
                            when (frame) {
                                is Frame.Binary -> handleBinaryMessage(frame.data)
                                is Frame.Text -> Log.d(TAG, "ignoring text frame: ${frame.readText().take(200)}")
                                is Frame.Close -> handleDisconnect(false)
                                else -> Unit
                            }
                        }
                    } catch (e: Exception) {
                        Log.e(TAG, "websocket listener failed", e)
                        handleDisconnect(true)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "connect failed", e)
                _connectionState.value = ConnectionState.ERROR
                _events.emit(Event.Error(e.message ?: "Connection failed"))
            }
        }
    }

    private suspend fun sendPendingAction() {
        Log.d(TAG, "sendPendingAction: sessionToken=${sessionToken != null} pendingCreate=$pendingCreateRoom pendingJoin=$pendingJoinRoomCode username=${_username.value}")
        if (sessionToken != null) {
            sendMessage(MessageTypes.RECONNECT, ReconnectPayload(sessionToken!!))
            return
        }
        if (pendingCreateRoom) {
            pendingCreateRoom = false
            sendMessage(MessageTypes.CREATE_ROOM, CreateRoomPayload(_username.value))
            return
        }
        pendingJoinRoomCode?.let {
            pendingJoinRoomCode = null
            sendMessage(MessageTypes.JOIN_ROOM, JoinRoomPayload(it, _username.value))
        }
    }

    fun createRoom() {
        Log.d(TAG, "createRoom tapped username=${_username.value} state=${_connectionState.value}")
        if (_username.value.isBlank()) return
        pendingCreateRoom = true
        pendingJoinRoomCode = null
        if (_connectionState.value == ConnectionState.CONNECTED) scope.launch { sendPendingAction() } else connect()
    }

    fun joinRoom(roomCode: String) {
        Log.d(TAG, "joinRoom tapped room=$roomCode username=${_username.value} state=${_connectionState.value}")
        if (_username.value.isBlank()) return
        pendingCreateRoom = false
        pendingJoinRoomCode = roomCode.uppercase()
        if (_connectionState.value == ConnectionState.CONNECTED) scope.launch { sendPendingAction() } else connect()
    }

    fun leaveRoom() {
        scope.launch {
            runCatching { sendMessageNoPayload(MessageTypes.LEAVE_ROOM) }
            cleanupRoomState(true)
            runCatching { webSocketSession?.close(CloseReason(CloseReason.Codes.NORMAL, "User disconnected")) }
            webSocketSession = null
            _connectionState.value = ConnectionState.DISCONNECTED
        }
    }

    fun requestSync() { scope.launch { sendMessageNoPayload(MessageTypes.REQUEST_SYNC) } }

    fun approveJoin(userId: String) {
        scope.launch {
            sendMessage(MessageTypes.APPROVE_JOIN, ApproveJoinPayload(userId))
            _pendingJoinRequests.value = _pendingJoinRequests.value.filterNot { it.userId == userId }
        }
    }

    fun rejectJoin(userId: String, reason: String? = null) {
        scope.launch {
            sendMessage(MessageTypes.REJECT_JOIN, RejectJoinPayload(userId, reason))
            _pendingJoinRequests.value = _pendingJoinRequests.value.filterNot { it.userId == userId }
        }
    }

    fun kickUser(userId: String, reason: String? = null) {
        scope.launch { sendMessage(MessageTypes.KICK_USER, KickUserPayload(userId, reason)) }
    }

    fun blockUser(user: UserInfo) {
        blockUser(user.username)
        if (_role.value == RoomRole.HOST) kickUser(user.userId, "Blocked by host")
    }

    fun approveSuggestion(suggestionId: String) {
        scope.launch {
            sendMessage(MessageTypes.APPROVE_SUGGESTION, ApproveSuggestionPayload(suggestionId))
            _pendingSuggestions.value = _pendingSuggestions.value.filterNot { it.id == suggestionId }
        }
    }

    fun rejectSuggestion(suggestionId: String, reason: String? = null) {
        scope.launch {
            sendMessage(MessageTypes.REJECT_SUGGESTION, RejectSuggestionPayload(suggestionId, reason))
            _pendingSuggestions.value = _pendingSuggestions.value.filterNot { it.id == suggestionId }
        }
    }

    fun suggestTrack(song: SongItem) {
        scope.launch {
            if (_role.value != RoomRole.GUEST || !_isInRoom.value) return@launch
            sendMessage(MessageTypes.SUGGEST_TRACK, SuggestTrackPayload(song.toTrackInfo() ?: return@launch))
        }
    }

    fun copyRoomCode(): String? = _roomState.value?.roomCode

    fun roomLink(): String? = _roomState.value?.roomCode?.let { "https://metrolist.cc/listen?code=$it" }

    fun cleanup() {
        listenerJob?.cancel(); pingJob?.cancel(); playerSyncJob?.cancel()
        scope.launch { runCatching { webSocketSession?.close() } }
        webSocketSession = null
        cleanupRoomState(false)
        _connectionState.value = ConnectionState.DISCONNECTED
    }

    private fun cleanupRoomState(clearSession: Boolean) {
        _roomState.value = null
        _role.value = RoomRole.NONE
        _userId.value = null
        _isInRoom.value = false
        _pendingJoinRequests.value = emptyList()
        _pendingSuggestions.value = emptyList()
        lastSyncedQueueSignature = null
        lastSyncedVolume = null
        if (clearSession) sessionToken = null
    }

    private fun startPingJob() {
        pingJob?.cancel()
        pingJob = scope.launch {
            while (true) {
                delay(PING_INTERVAL_MS)
                sendMessageNoPayload(MessageTypes.PING)
            }
        }
    }

    private suspend fun handleDisconnect(allowReconnect: Boolean) {
        webSocketSession = null
        pingJob?.cancel()
        _connectionState.value = ConnectionState.DISCONNECTED
        if (allowReconnect && (sessionToken != null || _isInRoom.value) && reconnectAttempts < MAX_RECONNECT_ATTEMPTS) {
            reconnectAttempts++
            delay((1000L * reconnectAttempts).coerceAtMost(10_000L))
            connect()
        }
    }

    private suspend fun handleBinaryMessage(data: ByteArray) {
        Log.d(TAG, "received binary frame bytes=${data.size}")
        val (type, payloadBytes) = decode(data)
        Log.d(TAG, "decoded message type=$type payloadBytes=${payloadBytes.size}")
        when (type) {
            MessageTypes.ROOM_CREATED -> {
                val payload = decodePayload(type, payloadBytes) as? RoomCreatedPayload ?: return
                sessionToken = payload.sessionToken
                _userId.value = payload.userId
                _role.value = RoomRole.HOST
                _isInRoom.value = true
                _roomState.value = RoomState(payload.roomCode, payload.userId, listOf(UserInfo(payload.userId, _username.value, true)), null, false, 0L, System.currentTimeMillis(), playerConnection?.volume?.value ?: 1f, emptyList())
                log(LogLevel.INFO, "Room created", payload.roomCode)
                _events.emit(Event.ToastMessage("Room created: ${payload.roomCode}"))
            }
            MessageTypes.JOIN_REQUEST -> {
                val payload = decodePayload(type, payloadBytes) as? JoinRequestPayload ?: return
                if (_blockedUsernames.value.any { it.equals(payload.username, ignoreCase = true) }) {
                    rejectJoin(payload.userId, "You are blocked")
                    log(LogLevel.INFO, "Rejected blocked join request", payload.username)
                    return
                }
                if (_autoApproveJoinRequests.value) {
                    approveJoin(payload.userId)
                    log(LogLevel.INFO, "Auto-approved join request", payload.username)
                } else {
                    _pendingJoinRequests.value = (_pendingJoinRequests.value.filterNot { it.userId == payload.userId } + JoinRequest(payload.userId, payload.username))
                    log(LogLevel.INFO, "Join request received", payload.username)
                }
            }
            MessageTypes.JOIN_APPROVED -> {
                val payload = decodePayload(type, payloadBytes) as? JoinApprovedPayload ?: return
                sessionToken = payload.sessionToken
                _userId.value = payload.userId
                _role.value = RoomRole.GUEST
                _isInRoom.value = true
                _roomState.value = payload.state
                log(LogLevel.INFO, "Joined room", payload.roomCode)
                applyRoomState(payload.state)
            }
            MessageTypes.JOIN_REJECTED -> {
                val payload = decodePayload(type, payloadBytes) as? JoinRejectedPayload ?: return
                log(LogLevel.WARNING, "Join rejected", payload.reason)
                _events.emit(Event.Error(payload.reason))
            }
            MessageTypes.USER_JOINED -> {
                val payload = decodePayload(type, payloadBytes) as? UserJoinedPayload ?: return
                val state = _roomState.value
                if (state != null) {
                    _roomState.value = state.copy(users = state.users.filterNot { it.userId == payload.userId } + UserInfo(payload.userId, payload.username, false))
                    _pendingJoinRequests.value = _pendingJoinRequests.value.filterNot { it.userId == payload.userId }
                    log(LogLevel.INFO, "User joined", payload.username)
                    if (_role.value == RoomRole.HOST) sendQueueSnapshot()
                }
            }
            MessageTypes.USER_LEFT -> {
                val payload = decodePayload(type, payloadBytes) as? UserLeftPayload ?: return
                val state = _roomState.value
                if (state != null) _roomState.value = state.copy(users = state.users.filterNot { it.userId == payload.userId })
                log(LogLevel.INFO, "User left", payload.username)
            }
            MessageTypes.HOST_CHANGED -> {
                val payload = decodePayload(type, payloadBytes) as? HostChangedPayload ?: return
                val state = _roomState.value
                if (state != null) {
                    _roomState.value = state.copy(
                        hostId = payload.newHostId,
                        users = state.users.map { it.copy(isHost = it.userId == payload.newHostId) },
                    )
                }
                _role.value = if (_userId.value == payload.newHostId) RoomRole.HOST else RoomRole.GUEST
                log(LogLevel.INFO, "Host changed", payload.newHostName)
            }
            MessageTypes.SYNC_PLAYBACK -> {
                val payload = decodePayload(type, payloadBytes) as? PlaybackActionPayload ?: return
                updateRoomState(payload)
                applyPlaybackAction(payload)
            }
            MessageTypes.SYNC_STATE -> {
                val payload = decodePayload(type, payloadBytes) as? SyncStatePayload ?: return
                _roomState.value = _roomState.value?.copy(
                    currentTrack = payload.currentTrack,
                    isPlaying = payload.isPlaying,
                    position = payload.position,
                    lastUpdate = payload.lastUpdate,
                    queue = payload.queue ?: _roomState.value?.queue.orEmpty(),
                    volume = payload.volume ?: _roomState.value?.volume ?: 1f,
                )
                applySyncState(payload)
            }
            MessageTypes.RECONNECTED -> {
                val payload = decodePayload(type, payloadBytes) as? ReconnectedPayload ?: return
                _userId.value = payload.userId
                _role.value = if (payload.isHost) RoomRole.HOST else RoomRole.GUEST
                _isInRoom.value = true
                _roomState.value = payload.state
                log(LogLevel.INFO, "Reconnected to room", payload.roomCode)
                if (!payload.isHost) applyRoomState(payload.state)
            }
            MessageTypes.USER_RECONNECTED -> {
                val payload = decodePayload(type, payloadBytes) as? UserReconnectedPayload ?: return
                _roomState.value = _roomState.value?.let { state ->
                    state.copy(users = state.users.map { if (it.userId == payload.userId) it.copy(isConnected = true) else it })
                }
                log(LogLevel.INFO, "User reconnected", payload.username)
            }
            MessageTypes.USER_DISCONNECTED -> {
                val payload = decodePayload(type, payloadBytes) as? UserDisconnectedPayload ?: return
                _roomState.value = _roomState.value?.let { state ->
                    state.copy(users = state.users.map { if (it.userId == payload.userId) it.copy(isConnected = false) else it })
                }
                log(LogLevel.WARNING, "User disconnected", payload.username)
            }
            MessageTypes.SUGGESTION_RECEIVED -> {
                val payload = decodePayload(type, payloadBytes) as? SuggestionReceivedPayload ?: return
                if (_autoApproveSongSuggestions.value && _role.value == RoomRole.HOST) {
                    approveSuggestion(payload.suggestionId)
                    log(LogLevel.INFO, "Auto-approved song suggestion", payload.trackInfo.title)
                } else {
                    _pendingSuggestions.value = _pendingSuggestions.value.filterNot { it.id == payload.suggestionId } +
                        SongSuggestion(payload.suggestionId, payload.fromUserId, payload.fromUsername, payload.trackInfo)
                    log(LogLevel.INFO, "Song suggestion received", "${payload.fromUsername}: ${payload.trackInfo.title}")
                }
            }
            MessageTypes.SUGGESTION_APPROVED -> {
                val payload = decodePayload(type, payloadBytes) as? SuggestionApprovedPayload ?: return
                _pendingSuggestions.value = _pendingSuggestions.value.filterNot { it.id == payload.suggestionId }
                log(LogLevel.INFO, "Song suggestion approved", payload.trackInfo.title)
            }
            MessageTypes.SUGGESTION_REJECTED -> {
                val payload = decodePayload(type, payloadBytes) as? SuggestionRejectedPayload ?: return
                _pendingSuggestions.value = _pendingSuggestions.value.filterNot { it.id == payload.suggestionId }
                log(LogLevel.INFO, "Song suggestion rejected", payload.reason)
            }
            MessageTypes.KICKED -> {
                val payload = decodePayload(type, payloadBytes) as? KickedPayload ?: return
                cleanupRoomState(true)
                log(LogLevel.WARNING, "Kicked from room", payload.reason)
                _events.emit(Event.Error(payload.reason))
            }
            MessageTypes.ERROR -> {
                val payload = decodePayload(type, payloadBytes) as? ErrorPayload ?: return
                log(LogLevel.ERROR, "Server error", "${payload.code}: ${payload.message}")
                _events.emit(Event.Error(payload.message))
            }
        }
    }

    private fun updateRoomState(payload: PlaybackActionPayload) {
        _roomState.value = _roomState.value?.let { state ->
            when (payload.action) {
                PlaybackActions.PLAY -> state.copy(isPlaying = true, position = payload.position ?: state.position, lastUpdate = System.currentTimeMillis())
                PlaybackActions.PAUSE -> state.copy(isPlaying = false, position = payload.position ?: state.position, lastUpdate = System.currentTimeMillis())
                PlaybackActions.SEEK -> state.copy(position = payload.position ?: state.position, lastUpdate = System.currentTimeMillis())
                PlaybackActions.CHANGE_TRACK -> state.copy(currentTrack = payload.trackInfo, position = payload.position ?: 0L, isPlaying = false, lastUpdate = System.currentTimeMillis())
                PlaybackActions.SYNC_QUEUE -> state.copy(queue = payload.queue ?: emptyList(), lastUpdate = System.currentTimeMillis())
                PlaybackActions.SET_VOLUME -> state.copy(volume = payload.volume ?: state.volume, lastUpdate = System.currentTimeMillis())
                else -> state
            }
        }
    }

    private suspend fun applyRoomState(state: RoomState) {
        if (_role.value != RoomRole.GUEST) return
        val track = state.currentTrack ?: return
        isApplyingRemoteState = true
        try {
            val queue = state.queue.takeIf { it.isNotEmpty() }
            if (queue != null) {
                playTrackQueue(queue, track.id, state.position, state.isPlaying)
            } else {
                playTrackInfo(track, state.position, state.isPlaying)
            }
            applyHostVolumeIfNeeded(state.volume)
        } finally {
            delay(250)
            isApplyingRemoteState = false
        }
    }

    private suspend fun applySyncState(state: SyncStatePayload) {
        if (_role.value != RoomRole.GUEST) return
        val track = state.currentTrack ?: return
        isApplyingRemoteState = true
        try {
            val queue = state.queue?.takeIf { it.isNotEmpty() }
            if (queue != null) {
                playTrackQueue(queue, track.id, state.position, state.isPlaying)
            } else {
                playTrackInfo(track, state.position, state.isPlaying)
            }
            applyHostVolumeIfNeeded(state.volume)
        } finally {
            delay(250)
            isApplyingRemoteState = false
        }
    }

    private suspend fun applyPlaybackAction(payload: PlaybackActionPayload) {
        if (_role.value != RoomRole.GUEST) return
        val player = playerConnection ?: return
        isApplyingRemoteState = true
        try {
            when (payload.action) {
                PlaybackActions.PLAY -> {
                    payload.position?.let { player.seekToFromRemote(it) }
                    player.setPlayingFromRemote(true)
                }
                PlaybackActions.PAUSE -> {
                    payload.position?.let { player.seekToFromRemote(it) }
                    player.setPlayingFromRemote(false)
                }
                PlaybackActions.SEEK -> payload.position?.let { player.seekToFromRemote(it) }
                PlaybackActions.CHANGE_TRACK -> payload.trackInfo?.let { playTrackInfo(it, payload.position ?: 0L, false) }
                PlaybackActions.SKIP_NEXT -> player.skipToNext()
                PlaybackActions.SKIP_PREV -> player.skipToPrevious()
                PlaybackActions.QUEUE_ADD -> payload.trackInfo?.let { player.addToQueue(it.toSongItem(), playNext = payload.insertNext == true) }
                PlaybackActions.QUEUE_REMOVE -> {
                    val index = player.queueSongs.value.indexOfFirst { it.id == payload.trackId }
                    if (index >= 0) player.removeQueueItem(index)
                }
                PlaybackActions.QUEUE_CLEAR -> player.queueSongs.value.indices.reversed().forEach { player.removeQueueItem(it) }
                PlaybackActions.SYNC_QUEUE -> {
                    val state = _roomState.value
                    if (state != null) _roomState.value = state.copy(queue = payload.queue ?: emptyList())
                }
                PlaybackActions.SET_VOLUME -> applyHostVolumeIfNeeded(payload.volume)
            }
        } finally {
            delay(250)
            isApplyingRemoteState = false
        }
    }

    private fun applyHostVolumeIfNeeded(volume: Float?) {
        if (!_syncHostVolume.value || _role.value != RoomRole.GUEST || !_isInRoom.value) return
        val target = volume?.coerceIn(0f, 1f) ?: return
        playerConnection?.setVolume(target)
    }

    private suspend fun sendPlaybackAction(payload: PlaybackActionPayload) = sendMessage(MessageTypes.PLAYBACK_ACTION, payload)

    private suspend fun sendQueueSnapshot() {
        val player = playerConnection ?: return
        val queue = player.queueSongs.value
        if (queue.isEmpty()) return
        val trackInfos = queue.mapNotNull { it.toTrackInfo() }
        val signature = trackInfos.joinToString("|") { it.id }
        if (signature == lastSyncedQueueSignature) return
        lastSyncedQueueSignature = signature
        sendPlaybackAction(PlaybackActionPayload(action = PlaybackActions.SYNC_QUEUE, queue = trackInfos, trackId = player.currentSong.value?.id, serverTime = System.currentTimeMillis()))
    }

    private suspend fun playTrackQueue(queue: List<TrackInfo>, trackId: String, positionMs: Long, shouldPlay: Boolean) {
        val player = playerConnection ?: return
        val songs = queue.map { it.toSongItem() }
        val targetIndex = queue.indexOfFirst { it.id == trackId }.let { if (it >= 0) it else 0 }
        player.playQueue(songs, startIndex = targetIndex, queueTitle = "Listen together", finite = true)
        delay(300)
        player.seekToFromRemote(positionMs)
        player.setPlayingFromRemote(shouldPlay)
    }

    private suspend fun playTrackInfo(trackInfo: TrackInfo, positionMs: Long, shouldPlay: Boolean) {
        val player = playerConnection ?: return
        val queue = player.queueSongs.value
        val existingIndex = queue.indexOfFirst { it.id == trackInfo.id }
        if (existingIndex >= 0) {
            player.skipToQueueItem(existingIndex)
            player.seekToFromRemote(positionMs)
            player.setPlayingFromRemote(shouldPlay)
            return
        }
        val radio = runCatching { GlobalYouTubeRepository.instance.startRadio(trackInfo.id) }.getOrNull().orEmpty()
        if (radio.isEmpty()) return
        val targetIndex = radio.indexOfFirst { it.id == trackInfo.id }.let { if (it >= 0) it else 0 }
        player.playQueue(radio, startIndex = targetIndex, queueTitle = trackInfo.title, finite = true)
        delay(300)
        player.seekToFromRemote(positionMs)
        player.setPlayingFromRemote(shouldPlay)
    }

    private suspend fun sendMessage(type: String, payload: Any? = null) {
        val session = webSocketSession
        if (session == null) {
            Log.w(TAG, "sendMessage skipped, no websocket session for type=$type")
            return
        }
        val bytes = codec.encode(type, payload)
        Log.d(TAG, "sending type=$type bytes=${bytes.size} protobuf")
        session.send(Frame.Binary(true, bytes))
    }

    private suspend fun sendMessageNoPayload(type: String) = sendMessage(type, null)

    private fun SongItem?.toTrackInfo(): TrackInfo? {
        val song = this ?: return null
        return TrackInfo(song.id, song.title, song.artists.joinToString(", ") { it.name }, song.album?.name, (song.duration ?: 0L) * 1000L, song.thumbnail)
    }

    private fun TrackInfo.toSongItem(): SongItem =
        SongItem(
            id = id,
            title = title,
            thumbnail = thumbnail,
            artists = listOf(ArtistTiny(id = null, name = artist.ifBlank { "Unknown" })),
            album = album?.let { AlbumTiny(id = null, name = it) },
            duration = (duration / 1000L).takeIf { it > 0 },
        )
}
