package com.metrolist.android.listentogether

import android.content.Context
import android.util.Log
import com.metrolist.android.playback.PlayerConnection
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.listentogether.network.*
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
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
import com.metrolist.shared.listentogether.network.RoomCreatedPayload
import com.metrolist.shared.listentogether.network.JoinApprovedPayload
import com.metrolist.shared.listentogether.network.JoinRejectedPayload
import com.metrolist.shared.listentogether.network.UserJoinedPayload
import com.metrolist.shared.listentogether.network.UserLeftPayload
import com.metrolist.shared.listentogether.network.BufferWaitPayload
import com.metrolist.shared.listentogether.network.BufferCompletePayload
import com.metrolist.shared.listentogether.network.ErrorPayload
import com.metrolist.shared.listentogether.network.HostChangedPayload
import com.metrolist.shared.listentogether.network.KickedPayload
import com.metrolist.shared.listentogether.network.SyncStatePayload
import com.metrolist.shared.listentogether.network.ReconnectPayload
import com.metrolist.shared.listentogether.network.ReconnectedPayload
import com.metrolist.shared.listentogether.network.UserReconnectedPayload
import com.metrolist.shared.listentogether.network.UserDisconnectedPayload
import com.metrolist.shared.listentogether.network.PlaybackActionPayload
import com.metrolist.shared.listentogether.network.CreateRoomPayload
import com.metrolist.shared.listentogether.network.JoinRoomPayload
import com.metrolist.shared.listentogether.network.ApproveJoinPayload
import com.metrolist.shared.listentogether.network.RejectJoinPayload
import com.metrolist.shared.listentogether.network.ChatPayload
import com.metrolist.shared.listentogether.network.SuggestTrackPayload
import com.metrolist.shared.listentogether.network.SuggestionReceivedPayload
import com.metrolist.shared.listentogether.network.ApproveSuggestionPayload
import com.metrolist.shared.listentogether.network.RejectSuggestionPayload
import com.metrolist.shared.listentogether.network.SuggestionApprovedPayload
import com.metrolist.shared.listentogether.network.SuggestionRejectedPayload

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
    sealed class Event {
        data class ToastMessage(val message: String) : Event()
        data class Error(val message: String) : Event()
    }

    private const val DEFAULT_SERVER_URL = "wss://metroserverx.meowery.eu/ws"
    private const val MAX_RECONNECT_ATTEMPTS = 10
    private const val PING_INTERVAL_MS = 25_000L
    private const val SYNC_DEBOUNCE_MS = 800L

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
            _username.value = Settings.shared.accountName.ifBlank { Settings.shared.accountChannelHandle }.ifBlank {
                Settings.shared.accountEmail.substringBefore('@').ifBlank { "AndroidUser" }
            }
            _serverUrl.value = DEFAULT_SERVER_URL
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
                val positionBucket = position / 3000L

                if (trackId != null && trackId != lastTrackId) {
                    sendPlaybackAction(PlaybackActionPayload(action = PlaybackActions.CHANGE_TRACK, trackId = trackId, position = 0L, trackInfo = song.toTrackInfo(), serverTime = System.currentTimeMillis()))
                    sendQueueSnapshot()
                    lastTrackId = trackId
                    lastPlaying = null
                    lastPositionBucket = null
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

    fun setUsername(value: String) { _username.value = value }
    fun setServerUrl(value: String) { _serverUrl.value = value.ifBlank { DEFAULT_SERVER_URL } }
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
                    } catch (_: Exception) {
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
    fun copyRoomCode(): String? = _roomState.value?.roomCode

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
                _roomState.value = RoomState(payload.roomCode, payload.userId, emptyList(), null, false, 0L, System.currentTimeMillis(), 1f, emptyList())
                _events.emit(Event.ToastMessage("Room created: ${payload.roomCode}"))
            }
            MessageTypes.JOIN_APPROVED -> {
                val payload = decodePayload(type, payloadBytes) as? JoinApprovedPayload ?: return
                sessionToken = payload.sessionToken
                _userId.value = payload.userId
                _role.value = RoomRole.GUEST
                _isInRoom.value = true
                _roomState.value = payload.state
                applyRoomState(payload.state)
            }
            MessageTypes.JOIN_REJECTED -> {
                val payload = decodePayload(type, payloadBytes) as? JoinRejectedPayload ?: return
                _events.emit(Event.Error(payload.reason))
            }
            MessageTypes.USER_JOINED -> {
                val payload = decodePayload(type, payloadBytes) as? UserJoinedPayload ?: return
                val state = _roomState.value
                if (state != null) {
                    _roomState.value = state.copy(users = state.users + UserInfo(payload.userId, payload.username, false))
                    if (_role.value == RoomRole.HOST) sendQueueSnapshot()
                }
            }
            MessageTypes.USER_LEFT -> {
                val payload = decodePayload(type, payloadBytes) as? UserLeftPayload ?: return
                val state = _roomState.value
                if (state != null) _roomState.value = state.copy(users = state.users.filterNot { it.userId == payload.userId })
            }
            MessageTypes.HOST_CHANGED -> {
                val payload = decodePayload(type, payloadBytes) as? HostChangedPayload ?: return
                val state = _roomState.value
                if (state != null) _roomState.value = state.copy(hostId = payload.newHostId)
                _role.value = if (_userId.value == payload.newHostId) RoomRole.HOST else RoomRole.GUEST
            }
            MessageTypes.SYNC_PLAYBACK -> {
                val payload = decodePayload(type, payloadBytes) as? PlaybackActionPayload ?: return
                applyPlaybackAction(payload)
            }
            MessageTypes.SYNC_STATE -> {
                val payload = decodePayload(type, payloadBytes) as? SyncStatePayload ?: return
                applySyncState(payload)
            }
            MessageTypes.RECONNECTED -> {
                val payload = decodePayload(type, payloadBytes) as? ReconnectedPayload ?: return
                _userId.value = payload.userId
                _role.value = if (payload.isHost) RoomRole.HOST else RoomRole.GUEST
                _isInRoom.value = true
                _roomState.value = payload.state
                if (!payload.isHost) applyRoomState(payload.state)
            }
            MessageTypes.KICKED -> {
                val payload = decodePayload(type, payloadBytes) as? KickedPayload ?: return
                cleanupRoomState(true)
                _events.emit(Event.Error(payload.reason))
            }
            MessageTypes.ERROR -> {
                val payload = decodePayload(type, payloadBytes) as? ErrorPayload ?: return
                _events.emit(Event.Error(payload.message))
            }
        }
    }

    private suspend fun applyRoomState(state: RoomState) {
        applyPlaybackAction(PlaybackActionPayload(action = if (state.isPlaying) PlaybackActions.PLAY else PlaybackActions.PAUSE, trackId = state.currentTrack?.id, position = state.position, trackInfo = state.currentTrack))
    }

    private suspend fun applySyncState(state: SyncStatePayload) {
        applyPlaybackAction(PlaybackActionPayload(action = if (state.isPlaying) PlaybackActions.PLAY else PlaybackActions.PAUSE, trackId = state.currentTrack?.id, position = state.position, trackInfo = state.currentTrack))
    }

    private suspend fun applyPlaybackAction(payload: PlaybackActionPayload) {
        if (_role.value != RoomRole.GUEST) return
        val player = playerConnection ?: return
        isApplyingRemoteState = true
        try {
            when (payload.action) {
                PlaybackActions.PLAY -> { payload.position?.let { player.seekTo(it) }; if (!player.isPlaying.value) player.togglePlayPause() }
                PlaybackActions.PAUSE -> { payload.position?.let { player.seekTo(it) }; if (player.isPlaying.value) player.togglePlayPause() }
                PlaybackActions.SEEK -> payload.position?.let { player.seekTo(it) }
                PlaybackActions.CHANGE_TRACK -> payload.trackInfo?.let { playTrackInfo(it, payload.position ?: 0L, false) }
                PlaybackActions.SYNC_QUEUE -> {
                    val state = _roomState.value
                    if (state != null) _roomState.value = state.copy(queue = payload.queue ?: emptyList())
                }
            }
        } finally {
            delay(250)
            isApplyingRemoteState = false
        }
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

    private suspend fun playTrackInfo(trackInfo: TrackInfo, positionMs: Long, shouldPlay: Boolean) {
        val player = playerConnection ?: return
        val queue = player.queueSongs.value
        val existingIndex = queue.indexOfFirst { it.id == trackInfo.id }
        if (existingIndex >= 0) {
            player.skipToQueueItem(existingIndex)
            player.seekTo(positionMs)
            if (shouldPlay != player.isPlaying.value) player.togglePlayPause()
            return
        }
        val radio = runCatching { GlobalYouTubeRepository.instance.startRadio(trackInfo.id) }.getOrNull().orEmpty()
        if (radio.isEmpty()) return
        val targetIndex = radio.indexOfFirst { it.id == trackInfo.id }.let { if (it >= 0) it else 0 }
        player.playQueue(radio, startIndex = targetIndex, queueTitle = trackInfo.title, finite = true)
        delay(300)
        player.seekTo(positionMs)
        if (!shouldPlay && player.isPlaying.value) player.togglePlayPause()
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
}
