package com.metrolist.android.listentogether

import android.annotation.SuppressLint
import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.metrolist.android.R
import com.metrolist.android.playback.PlayerConnection
import com.metrolist.shared.listentogether.network.*
import com.metrolist.shared.listentogether.network.isAllowedListenTogetherServerUrl
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.network.AndroidNetworkInspector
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
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.time.Duration.Companion.milliseconds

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

    private fun decodePayload(
        msgType: String,
        payloadBytes: ByteArray,
    ): Any? =
        try {
            codec.decodePayload(msgType, payloadBytes)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode payload for $msgType: ${e.message}", e)
            null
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

    data class PendingQueueImport(
        val title: String,
        val songs: List<SongItem>,
    )

    sealed class Event {
        data class ToastMessage(
            val message: String,
        ) : Event()

        data class Error(
            val message: String,
        ) : Event()
    }

    private const val DEFAULT_SERVER_URL = "wss://metroserverx.meowery.eu/ws"
    private const val MAX_RECONNECT_ATTEMPTS = 10
    private const val INITIAL_PING_INTERVAL_MS = 2_000L
    private const val STEADY_PING_INTERVAL_MS = 15_000L
    private const val INITIAL_CLOCK_SAMPLE_COUNT = 5
    private const val SYNC_DEBOUNCE_MS = 800L
    private const val MIN_DRIFT_MS = 50L
    private const val SOFT_DRIFT_LIMIT_MS = 750L
    private const val DRIFT_CORRECTION_WINDOW_MS = 20_000L
    private const val MAX_DRIFT_SPEED_DELTA = 0.015f
    private const val MAX_DRIFT_CORRECTION_DURATION_MS = 60_000L
    private const val MAX_LOG_ENTRIES = 500
    private const val MAX_FRAME_SIZE_BYTES = 256L * 1024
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
    private val _pendingQueueImport = MutableStateFlow<PendingQueueImport?>(null)
    val pendingQueueImport: StateFlow<PendingQueueImport?> = _pendingQueueImport.asStateFlow()
    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val logs: StateFlow<List<LogEntry>> = _logs.asStateFlow()
    private val _servers = MutableStateFlow<List<ListenTogetherServer>>(emptyList())
    val servers: StateFlow<List<ListenTogetherServer>> = _servers.asStateFlow()

    @SuppressLint("StaticFieldLeak")
    private var playerConnection: PlayerConnection? = null
    private lateinit var applicationContext: Context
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
    private val serverClock = ServerClock(SystemClock::elapsedRealtime)
    private var pingSequence = 0L
    private var lastPongSequence = 0L
    private var lastPlaybackRevision = 0L
    private var driftCorrectionJob: Job? = null
    private var readinessRecoveryJob: Job? = null
    private var remotePlaybackJob: Job? = null
    private var remotePlaybackGeneration = 0
    private var loadingTrackId: String? = null
    private var loadingQueueIds: List<String>? = null
    private var bufferingTrackId: String? = null
    private var driftBaseSpeed = 1f

    @SuppressLint("StaticFieldLeak")
    private var driftCorrectedPlayer: PlayerConnection? = null
    private var driftCorrectionGeneration = 0

    val isGuestPlaybackLocked: Boolean
        get() = _role.value == RoomRole.GUEST && _isInRoom.value && !isApplyingRemoteState

    private val client =
        HttpClient(OkHttp) {
            install(WebSockets) {
                maxFrameSize = MAX_FRAME_SIZE_BYTES
            }
            install(HttpTimeout) {
                connectTimeoutMillis = 30_000
                requestTimeoutMillis = HttpTimeoutConfig.INFINITE_TIMEOUT_MS
                socketTimeoutMillis = 60_000
            }
            engine {
                config {
                    AndroidNetworkInspector.configure(this)
                }
            }
        }

    fun initialize(
        context: Context,
        playerConnection: PlayerConnection,
    ) {
        applicationContext = context.applicationContext
        val samePlayer = this.playerConnection === playerConnection
        val replacedPlayer = this.playerConnection?.takeIf { it !== playerConnection }
        if (replacedPlayer != null) {
            cancelDriftCorrection()
            cancelRemotePlayback()
        }
        this.playerConnection = playerConnection
        if (!initialized) {
            _username.value =
                Settings.shared.listenTogetherUsername.ifBlank {
                    Settings.shared.accountName.ifBlank { Settings.shared.accountChannelHandle }.ifBlank {
                        Settings.shared.accountEmail.substringBefore('@').ifBlank {
                            applicationContext.getString(R.string.listen_together_android_user)
                        }
                    }
                }
            _serverUrl.value =
                Settings.shared.listenTogetherServerUrl
                    .takeIf(::isAllowedListenTogetherServerUrl)
                    ?: DEFAULT_SERVER_URL
            _autoApproveJoinRequests.value = Settings.shared.listenTogetherAutoApproveJoinRequests
            _autoApproveSongSuggestions.value = Settings.shared.listenTogetherAutoApproveSongSuggestions
            _syncHostVolume.value = Settings.shared.listenTogetherSyncHostVolume
            _blockedUsernames.value = parseStringSet(Settings.shared.listenTogetherBlockedUsers)
            refreshServers()
            _pairedRoomCode.value = Settings.shared.listenTogetherPairedRoomCode
            _autoJoinPairedRoom.value = Settings.shared.listenTogetherAutoJoinPairedRoom
            initialized = true
        }
        if (!samePlayer || playerSyncJob?.isActive != true) {
            startPlayerSyncObserver(playerConnection)
        }
        if (replacedPlayer != null && _role.value == RoomRole.GUEST && _isInRoom.value) {
            scope.launch {
                val connected =
                    withTimeoutOrNull(5_000L.milliseconds) {
                        while (!playerConnection.isConnected.value) delay(50L.milliseconds)
                        true
                    } == true
                if (connected && this@AndroidListenTogetherManager.playerConnection === playerConnection) requestSync()
            }
        }
        if (_autoJoinPairedRoom.value && _pairedRoomCode.value.isNotBlank() && !_isInRoom.value && _username.value.isNotBlank()) {
            joinRoom(_pairedRoomCode.value)
        }
    }

    private fun startPlayerSyncObserver(playerConnection: PlayerConnection) {
        playerSyncJob?.cancel()
        playerSyncJob =
            scope.launch {
                val observingExistingHost = _role.value == RoomRole.HOST && _isInRoom.value
                if (observingExistingHost) {
                    while (!playerConnection.isConnected.value && this@AndroidListenTogetherManager.playerConnection === playerConnection) {
                        delay(50L.milliseconds)
                    }
                }
                var lastTrackId: String? =
                    playerConnection.currentSong.value
                        ?.id
                        .takeIf { observingExistingHost }
                var lastPlaying: Boolean? = playerConnection.isPlaying.value.takeIf { observingExistingHost }
                var lastPositionBucket: Long? = playerConnection.currentPositionMs().div(3000L).takeIf { observingExistingHost }
                while (true) {
                    delay(SYNC_DEBOUNCE_MS.milliseconds)
                    if (_role.value != RoomRole.HOST || !_isInRoom.value || isApplyingRemoteState) continue
                    val song = playerConnection.currentSong.value
                    if (kotlin.math.abs(playerConnection.playbackSpeed() - 1f) > 0.001f) {
                        playerConnection.setPlaybackSpeedFromRemote(1f)
                    }
                    val trackId = song?.id
                    val isPlaying = playerConnection.isPlaying.value
                    val position = playerConnection.currentPositionMs()
                    val volume = playerConnection.volume.value
                    val positionBucket = position / 3000L
                    val playerQueue = playerConnection.queueSongs.value
                    val currentQueueIndex = playerQueue.indexOfFirst { it.id == trackId }
                    val upcomingQueue = playerQueue.drop(if (currentQueueIndex >= 0) currentQueueIndex + 1 else 0)
                    val upcomingTrackInfos = upcomingQueue.mapNotNull { it.toTrackInfo() }

                    _roomState.value?.let { state ->
                        _roomState.value =
                            state.copy(
                                currentTrack = song.toTrackInfo(),
                                isPlaying = isPlaying,
                                position = position,
                                lastUpdate = serverClock.serverTimeNow() ?: System.currentTimeMillis(),
                                volume = volume,
                                queue = upcomingTrackInfos,
                            )
                    }

                    if (trackId != null && trackId != lastTrackId) {
                        sendPlaybackAction(
                            PlaybackActionPayload(
                                action = PlaybackActions.CHANGE_TRACK,
                                trackId = trackId,
                                position = position,
                                trackInfo = song.toTrackInfo(),
                                queue = upcomingTrackInfos,
                            ),
                        )
                        lastSyncedQueueSignature =
                            upcomingTrackInfos.takeIf { it.isNotEmpty() }?.joinToString("|") { it.id }
                        lastTrackId = trackId
                        lastPlaying = null
                        lastPositionBucket = null
                    }

                    sendQueueSnapshot()

                    val previousVolume = lastSyncedVolume
                    if (previousVolume == null || kotlin.math.abs(previousVolume - volume) > 0.01f) {
                        sendPlaybackAction(PlaybackActionPayload(action = PlaybackActions.SET_VOLUME, volume = volume))
                        lastSyncedVolume = volume
                    }

                    if (trackId != null && lastPlaying != isPlaying) {
                        sendPlaybackAction(
                            PlaybackActionPayload(
                                action = if (isPlaying) PlaybackActions.PLAY else PlaybackActions.PAUSE,
                                trackId = trackId,
                                position = position,
                            ),
                        )
                        lastPlaying = isPlaying
                    } else if (trackId != null && isPlaying && lastPositionBucket != positionBucket) {
                        sendPlaybackAction(PlaybackActionPayload(action = PlaybackActions.PLAY, trackId = trackId, position = position))
                        lastPositionBucket = positionBucket
                    }
                }
            }
    }

    private fun parseStringSet(raw: String): Set<String> =
        raw
            .split(LIST_SEPARATOR)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()

    private fun persistStringSet(values: Set<String>): String = values.sorted().joinToString(LIST_SEPARATOR)

    private fun refreshServers() {
        val customServers =
            Settings.shared.listenTogetherCustomServers
                .split(LIST_SEPARATOR)
                .map { it.trim() }
                .filter(::isAllowedListenTogetherServerUrl)
                .distinct()
                .map {
                    ListenTogetherServer(
                        applicationContext.getString(R.string.listen_together_custom_server),
                        it,
                        applicationContext.getString(R.string.listen_together_custom),
                        applicationContext.getString(R.string.listen_together_user),
                        isCustom = true,
                    )
                }
        val defaultServer =
            ListenTogetherServer(
                "The Meowery",
                DEFAULT_SERVER_URL,
                applicationContext.getString(R.string.country_poland),
                "Nyx",
            )
        _servers.value = listOf(defaultServer) + customServers
    }

    private fun log(
        level: LogLevel,
        message: String,
        details: String? = null,
    ) {
        val entry = LogEntry(LocalDateTime.now().format(logTimestampFormatter), level, message, details)
        _logs.value = (_logs.value + entry).takeLast(MAX_LOG_ENTRIES)
        when (level) {
            LogLevel.ERROR -> Log.e(TAG, message)
            LogLevel.WARNING -> Log.w(TAG, message)
            else -> Log.d(TAG, message)
        }
    }

    fun setUsername(value: String) {
        _username.value = value
        Settings.shared.listenTogetherUsername = value
    }

    fun setServerUrl(value: String) {
        val normalized = value.ifBlank { DEFAULT_SERVER_URL }
        if (!isAllowedListenTogetherServerUrl(normalized)) return
        _serverUrl.value = normalized
        Settings.shared.listenTogetherServerUrl = normalized
    }

    fun addCustomServer(url: String) {
        val normalized = url.trim()
        if (!isAllowedListenTogetherServerUrl(normalized)) return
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
        _blockedUsernames.value += name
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
                serverClock.reset()
                pingSequence = 0L
                lastPongSequence = 0L
                startPingJob(session)
                sendPendingAction()
                listenerJob?.cancel()
                listenerJob =
                    launch {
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
                            if (e !is CancellationException) Log.e(TAG, "websocket listener failed", e)
                        } finally {
                            if (webSocketSession === session) handleDisconnect(true)
                        }
                    }
            } catch (e: Exception) {
                Log.e(TAG, "connect failed", e)
                _connectionState.value = ConnectionState.ERROR
                _events.emit(Event.Error(e.message ?: applicationContext.getString(R.string.scrobble_connection_failed)))
            }
        }
    }

    private suspend fun sendPendingAction() {
        Log.d(
            TAG,
            "sendPendingAction: sessionToken=${sessionToken != null} pendingCreate=$pendingCreateRoom pendingJoin=$pendingJoinRoomCode username=${_username.value}",
        )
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
        Log.d(TAG, "Create room requested state=${_connectionState.value}")
        if (_username.value.isBlank()) return
        pendingCreateRoom = true
        pendingJoinRoomCode = null
        if (_connectionState.value == ConnectionState.CONNECTED) scope.launch { sendPendingAction() } else connect()
    }

    fun joinRoom(roomCode: String) {
        Log.d(TAG, "Join room requested state=${_connectionState.value}")
        if (_username.value.isBlank()) return
        pendingCreateRoom = false
        pendingJoinRoomCode = roomCode.uppercase()
        if (_connectionState.value == ConnectionState.CONNECTED) scope.launch { sendPendingAction() } else connect()
    }

    fun leaveRoom() {
        scope.launch {
            runCatching { sendMessageNoPayload(MessageTypes.LEAVE_ROOM) }
            pingJob?.cancel()
            pingJob = null
            listenerJob?.cancel()
            listenerJob = null
            cleanupRoomState(true)
            runCatching { webSocketSession?.close(CloseReason(CloseReason.Codes.NORMAL, "User disconnected")) }
            webSocketSession = null
            _connectionState.value = ConnectionState.DISCONNECTED
        }
    }

    fun requestSync() {
        scope.launch { sendMessageNoPayload(MessageTypes.REQUEST_SYNC) }
    }

    fun approveJoin(userId: String) {
        scope.launch {
            sendMessage(MessageTypes.APPROVE_JOIN, ApproveJoinPayload(userId))
            _pendingJoinRequests.value = _pendingJoinRequests.value.filterNot { it.userId == userId }
        }
    }

    fun rejectJoin(
        userId: String,
        reason: String? = null,
    ) {
        scope.launch {
            sendMessage(MessageTypes.REJECT_JOIN, RejectJoinPayload(userId, reason))
            _pendingJoinRequests.value = _pendingJoinRequests.value.filterNot { it.userId == userId }
        }
    }

    fun kickUser(
        userId: String,
        reason: String? = null,
    ) {
        scope.launch { sendMessage(MessageTypes.KICK_USER, KickUserPayload(userId, reason)) }
    }

    fun blockUser(user: UserInfo) {
        blockUser(user.username)
        if (_role.value == RoomRole.HOST) {
            kickUser(user.userId, applicationContext.getString(R.string.listen_together_blocked_by_host))
        }
    }

    fun approveSuggestion(suggestionId: String) {
        scope.launch {
            sendMessage(MessageTypes.APPROVE_SUGGESTION, ApproveSuggestionPayload(suggestionId))
            _pendingSuggestions.value = _pendingSuggestions.value.filterNot { it.id == suggestionId }
        }
    }

    fun rejectSuggestion(
        suggestionId: String,
        reason: String? = null,
    ) {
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

    fun prepareQueueImport(
        title: String,
        songs: List<SongItem>,
    ) {
        _pendingQueueImport.value = PendingQueueImport(title, songs.distinctBy { it.id })
    }

    fun cancelQueueImport() {
        _pendingQueueImport.value = null
    }

    fun addPendingQueueImport() {
        val pending = _pendingQueueImport.value ?: return
        when (_role.value) {
            RoomRole.HOST -> pending.songs.forEach { playerConnection?.addToQueue(it) }
            RoomRole.GUEST -> pending.songs.forEach(::suggestTrack)
            RoomRole.NONE -> return
        }
        _pendingQueueImport.value = null
    }

    fun replaceWithPendingQueueImport() {
        if (_role.value != RoomRole.HOST) return
        val pending = _pendingQueueImport.value ?: return
        if (pending.songs.isNotEmpty()) {
            playerConnection?.playQueue(pending.songs, queueTitle = pending.title, finite = true)
        }
        _pendingQueueImport.value = null
    }

    fun copyRoomCode(): String? = _roomState.value?.roomCode

    fun roomLink(): String? = _roomState.value?.roomCode?.let { "https://metrolist.cc/listen?code=$it" }

    fun cleanup() {
        listenerJob?.cancel()
        pingJob?.cancel()
        playerSyncJob?.cancel()
        cancelDriftCorrection()
        readinessRecoveryJob?.cancel()
        remotePlaybackJob?.cancel()
        scope.launch { runCatching { webSocketSession?.close() } }
        webSocketSession = null
        cleanupRoomState(false)
        _connectionState.value = ConnectionState.DISCONNECTED
    }

    private fun cleanupRoomState(clearSession: Boolean) {
        val wasInRoom = _isInRoom.value
        _roomState.value = null
        _role.value = RoomRole.NONE
        _userId.value = null
        _isInRoom.value = false
        _pendingJoinRequests.value = emptyList()
        _pendingSuggestions.value = emptyList()
        lastSyncedQueueSignature = null
        lastSyncedVolume = null
        lastPlaybackRevision = 0L
        cancelDriftCorrection()
        cancelRemotePlayback()
        serverClock.reset()
        if (wasInRoom) {
            playerConnection?.setPlaybackSpeedFromRemote(Settings.shared.playbackSpeed.coerceIn(0.5f, 2f))
        }
        if (clearSession) sessionToken = null
    }

    private fun markRoomActive() {
        _isInRoom.value = true
        playerConnection?.setPlaybackSpeedFromRemote(1f)
    }

    private fun startPingJob(session: DefaultClientWebSocketSession) {
        pingJob?.cancel()
        pingJob =
            scope.launch {
                while (webSocketSession === session) {
                    val clientTime = SystemClock.elapsedRealtime()
                    sendMessage(MessageTypes.PING, PingPayload(clientTime, ++pingSequence))
                    delay(
                        (
                            if (serverClock.sampleCount() < INITIAL_CLOCK_SAMPLE_COUNT) {
                                INITIAL_PING_INTERVAL_MS
                            } else {
                                STEADY_PING_INTERVAL_MS
                            }
                        ).milliseconds,
                    )
                }
            }
    }

    private suspend fun handleDisconnect(allowReconnect: Boolean) {
        webSocketSession = null
        pingJob?.cancel()
        pingJob = null
        cancelDriftCorrection()
        cancelRemotePlayback()
        _connectionState.value = ConnectionState.DISCONNECTED
        if (allowReconnect && (sessionToken != null || _isInRoom.value) && reconnectAttempts < MAX_RECONNECT_ATTEMPTS) {
            reconnectAttempts++
            delay((1000L * reconnectAttempts).coerceAtMost(10_000L).milliseconds)
            connect()
        }
    }

    private suspend fun handleBinaryMessage(data: ByteArray) {
        val (type, payloadBytes) = decode(data)
        if (type != MessageTypes.PONG) {
            Log.d(TAG, "received type=$type bytes=${data.size} payloadBytes=${payloadBytes.size}")
        }
        when (type) {
            MessageTypes.ROOM_CREATED -> {
                val payload = decodePayload(type, payloadBytes) as? RoomCreatedPayload ?: return
                sessionToken = payload.sessionToken
                _userId.value = payload.userId
                _role.value = RoomRole.HOST
                markRoomActive()
                lastPlaybackRevision = 0L
                _roomState.value =
                    RoomState(
                        payload.roomCode,
                        payload.userId,
                        listOf(UserInfo(payload.userId, _username.value, true)),
                        null,
                        false,
                        0L,
                        System.currentTimeMillis(),
                        playerConnection?.volume?.value ?: 1f,
                        emptyList(),
                    )
                log(LogLevel.INFO, applicationContext.getString(R.string.listen_together_log_room_created), payload.roomCode)
                _events.emit(Event.ToastMessage(applicationContext.getString(R.string.listen_together_room_created, payload.roomCode)))
            }

            MessageTypes.JOIN_REQUEST -> {
                val payload = decodePayload(type, payloadBytes) as? JoinRequestPayload ?: return
                if (_blockedUsernames.value.any { it.equals(payload.username, ignoreCase = true) }) {
                    rejectJoin(payload.userId, applicationContext.getString(R.string.listen_together_you_are_blocked))
                    log(
                        LogLevel.INFO,
                        applicationContext.getString(R.string.listen_together_log_rejected_blocked_join),
                        payload.username,
                    )
                    return
                }
                if (_autoApproveJoinRequests.value) {
                    approveJoin(payload.userId)
                    log(LogLevel.INFO, applicationContext.getString(R.string.listen_together_log_auto_approved_join), payload.username)
                } else {
                    _pendingJoinRequests.value =
                        (
                            _pendingJoinRequests.value.filterNot { it.userId == payload.userId } +
                                JoinRequest(payload.userId, payload.username)
                        )
                    log(LogLevel.INFO, applicationContext.getString(R.string.listen_together_log_join_request_received), payload.username)
                }
            }

            MessageTypes.JOIN_APPROVED -> {
                val payload = decodePayload(type, payloadBytes) as? JoinApprovedPayload ?: return
                sessionToken = payload.sessionToken
                _userId.value = payload.userId
                _role.value = RoomRole.GUEST
                markRoomActive()
                _roomState.value = payload.state
                lastPlaybackRevision = payload.state.revision
                log(LogLevel.INFO, applicationContext.getString(R.string.listen_together_log_joined_room), payload.roomCode)
                applyRoomState(payload.state)
            }

            MessageTypes.JOIN_REJECTED -> {
                val payload = decodePayload(type, payloadBytes) as? JoinRejectedPayload ?: return
                log(LogLevel.WARNING, applicationContext.getString(R.string.listen_together_log_join_rejected), payload.reason)
                _events.emit(Event.Error(payload.reason))
            }

            MessageTypes.USER_JOINED -> {
                val payload = decodePayload(type, payloadBytes) as? UserJoinedPayload ?: return
                val state = _roomState.value
                if (state != null) {
                    _roomState.value =
                        state.copy(
                            users =
                                state.users.filterNot { it.userId == payload.userId } + UserInfo(payload.userId, payload.username, false),
                        )
                    _pendingJoinRequests.value = _pendingJoinRequests.value.filterNot { it.userId == payload.userId }
                    log(LogLevel.INFO, applicationContext.getString(R.string.listen_together_log_user_joined), payload.username)
                }
            }

            MessageTypes.USER_LEFT -> {
                val payload = decodePayload(type, payloadBytes) as? UserLeftPayload ?: return
                val state = _roomState.value
                if (state != null) _roomState.value = state.copy(users = state.users.filterNot { it.userId == payload.userId })
                log(LogLevel.INFO, applicationContext.getString(R.string.listen_together_log_user_left), payload.username)
            }

            MessageTypes.HOST_CHANGED -> {
                val payload = decodePayload(type, payloadBytes) as? HostChangedPayload ?: return
                val state = _roomState.value
                if (state != null) {
                    _roomState.value =
                        state.copy(
                            hostId = payload.newHostId,
                            users = state.users.map { it.copy(isHost = it.userId == payload.newHostId) },
                        )
                }
                _role.value = if (_userId.value == payload.newHostId) RoomRole.HOST else RoomRole.GUEST
                if (_role.value == RoomRole.HOST) {
                    cancelDriftCorrection()
                    cancelRemotePlayback()
                    _roomState.value?.let { playbackState ->
                        val track = playbackState.currentTrack
                        if (track != null) {
                            startRemotePlayback(
                                track,
                                playbackState.queue,
                                playbackState.position,
                                playbackState.isPlaying,
                                playbackState.lastUpdate,
                                announceReady = false,
                            )
                        }
                    }
                    playerConnection?.let(::startPlayerSyncObserver)
                }
                log(LogLevel.INFO, applicationContext.getString(R.string.listen_together_log_host_changed), payload.newHostName)
            }

            MessageTypes.SYNC_PLAYBACK -> {
                val payload = decodePayload(type, payloadBytes) as? PlaybackActionPayload ?: return
                if (!acceptRevision(payload.revision)) return
                updateRoomState(payload)
                applyPlaybackAction(payload)
            }

            MessageTypes.SYNC_STATE -> {
                val payload = decodePayload(type, payloadBytes) as? SyncStatePayload ?: return
                if (!acceptRevision(payload.revision)) return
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
                applySyncState(payload)
            }

            MessageTypes.PONG -> {
                val payload = decodePayload(type, payloadBytes) as? PongPayload ?: return
                if (payload.sequence <= lastPongSequence) return
                lastPongSequence = payload.sequence
                val firstSample = serverClock.recordSample(payload.clientTime, payload.serverReceiveTime, payload.serverSendTime)
                if (firstSample && _isInRoom.value) requestSync()
            }

            MessageTypes.BUFFER_WAIT -> {
                val payload = decodePayload(type, payloadBytes) as? BufferWaitPayload ?: return
                log(
                    LogLevel.DEBUG,
                    applicationContext.getString(R.string.listen_together_log_waiting_for_buffers),
                    payload.waitingFor.joinToString(),
                )
            }

            MessageTypes.BUFFER_COMPLETE -> {
                if (decodePayload(type, payloadBytes) !is BufferCompletePayload) return
            }

            MessageTypes.RECONNECTED -> {
                val payload = decodePayload(type, payloadBytes) as? ReconnectedPayload ?: return
                _userId.value = payload.userId
                _role.value = if (payload.isHost) RoomRole.HOST else RoomRole.GUEST
                markRoomActive()
                _roomState.value = payload.state
                lastPlaybackRevision = payload.state.revision
                log(LogLevel.INFO, applicationContext.getString(R.string.listen_together_log_reconnected_to_room), payload.roomCode)
                if (!payload.isHost) applyRoomState(payload.state)
            }

            MessageTypes.USER_RECONNECTED -> {
                val payload = decodePayload(type, payloadBytes) as? UserReconnectedPayload ?: return
                _roomState.value =
                    _roomState.value?.let { state ->
                        state.copy(users = state.users.map { if (it.userId == payload.userId) it.copy(isConnected = true) else it })
                    }
                log(LogLevel.INFO, applicationContext.getString(R.string.listen_together_log_user_reconnected), payload.username)
            }

            MessageTypes.USER_DISCONNECTED -> {
                val payload = decodePayload(type, payloadBytes) as? UserDisconnectedPayload ?: return
                _roomState.value =
                    _roomState.value?.let { state ->
                        state.copy(users = state.users.map { if (it.userId == payload.userId) it.copy(isConnected = false) else it })
                    }
                log(LogLevel.WARNING, applicationContext.getString(R.string.listen_together_log_user_disconnected), payload.username)
            }

            MessageTypes.SUGGESTION_RECEIVED -> {
                val payload = decodePayload(type, payloadBytes) as? SuggestionReceivedPayload ?: return
                if (_autoApproveSongSuggestions.value && _role.value == RoomRole.HOST) {
                    approveSuggestion(payload.suggestionId)
                    log(
                        LogLevel.INFO,
                        applicationContext.getString(R.string.listen_together_log_auto_approved_suggestion),
                        payload.trackInfo.title,
                    )
                } else {
                    _pendingSuggestions.value = _pendingSuggestions.value.filterNot { it.id == payload.suggestionId } +
                        SongSuggestion(payload.suggestionId, payload.fromUserId, payload.fromUsername, payload.trackInfo)
                    log(
                        LogLevel.INFO,
                        applicationContext.getString(R.string.listen_together_log_suggestion_received),
                        "${payload.fromUsername}: ${payload.trackInfo.title}",
                    )
                }
            }

            MessageTypes.SUGGESTION_APPROVED -> {
                val payload = decodePayload(type, payloadBytes) as? SuggestionApprovedPayload ?: return
                _pendingSuggestions.value = _pendingSuggestions.value.filterNot { it.id == payload.suggestionId }
                log(LogLevel.INFO, applicationContext.getString(R.string.listen_together_log_suggestion_approved), payload.trackInfo.title)
            }

            MessageTypes.SUGGESTION_REJECTED -> {
                val payload = decodePayload(type, payloadBytes) as? SuggestionRejectedPayload ?: return
                _pendingSuggestions.value = _pendingSuggestions.value.filterNot { it.id == payload.suggestionId }
                log(LogLevel.INFO, applicationContext.getString(R.string.listen_together_log_suggestion_rejected), payload.reason)
            }

            MessageTypes.KICKED -> {
                val payload = decodePayload(type, payloadBytes) as? KickedPayload ?: return
                cleanupRoomState(true)
                log(LogLevel.WARNING, applicationContext.getString(R.string.listen_together_log_kicked_from_room), payload.reason)
                _events.emit(Event.Error(payload.reason))
            }

            MessageTypes.ERROR -> {
                val payload = decodePayload(type, payloadBytes) as? ErrorPayload ?: return
                log(
                    LogLevel.ERROR,
                    applicationContext.getString(R.string.listen_together_log_server_error),
                    "${payload.code}: ${payload.message}",
                )
                _events.emit(Event.Error(payload.message))
            }
        }
    }

    private fun updateRoomState(payload: PlaybackActionPayload) {
        _roomState.value =
            _roomState.value?.let { state ->
                val updateTime = payload.serverTime ?: state.lastUpdate
                val revision = maxOf(state.revision, payload.revision)
                when (payload.action) {
                    PlaybackActions.PLAY -> {
                        state.copy(
                            isPlaying = true,
                            position = payload.position ?: state.position,
                            lastUpdate = updateTime,
                            revision = revision,
                        )
                    }

                    PlaybackActions.PAUSE -> {
                        state.copy(
                            isPlaying = false,
                            position = payload.position ?: state.position,
                            lastUpdate = updateTime,
                            revision = revision,
                        )
                    }

                    PlaybackActions.SEEK -> {
                        state.copy(position = payload.position ?: state.position, lastUpdate = updateTime, revision = revision)
                    }

                    PlaybackActions.CHANGE_TRACK -> {
                        state.copy(
                            currentTrack = payload.trackInfo,
                            position = payload.position ?: 0L,
                            isPlaying = false,
                            lastUpdate = updateTime,
                            queue = if (payload.revision > 0L) payload.queue.orEmpty() else state.queue,
                            revision = revision,
                        )
                    }

                    PlaybackActions.SYNC_QUEUE -> {
                        state.copy(queue = payload.queue ?: emptyList(), lastUpdate = updateTime, revision = revision)
                    }

                    PlaybackActions.QUEUE_ADD -> {
                        val updatedQueue =
                            if (payload.revision > 0L) {
                                payload.queue.orEmpty()
                            } else {
                                payload.trackInfo?.let { track ->
                                    if (payload.insertNext == true) {
                                        listOf(track) + state.queue
                                    } else {
                                        state.queue + track
                                    }
                                } ?: state.queue
                            }
                        state.copy(queue = updatedQueue, revision = revision)
                    }

                    PlaybackActions.QUEUE_REMOVE -> {
                        state.copy(
                            queue =
                                if (payload.revision >
                                    0L
                                ) {
                                    payload.queue.orEmpty()
                                } else {
                                    state.queue.filterNot { it.id == payload.trackId }
                                },
                            revision = revision,
                        )
                    }

                    PlaybackActions.QUEUE_CLEAR -> {
                        state.copy(queue = emptyList(), revision = revision)
                    }

                    PlaybackActions.SET_VOLUME -> {
                        state.copy(volume = payload.volume ?: state.volume, lastUpdate = updateTime, revision = revision)
                    }

                    else -> {
                        state.copy(revision = revision)
                    }
                }
            }
    }

    private fun acceptRevision(revision: Long): Boolean {
        if (revision <= 0L) return true
        if (revision < lastPlaybackRevision) {
            log(
                LogLevel.DEBUG,
                applicationContext.getString(R.string.listen_together_log_ignored_stale_revision),
                "$revision < $lastPlaybackRevision",
            )
            return false
        }
        lastPlaybackRevision = maxOf(lastPlaybackRevision, revision)
        return true
    }

    private fun applyRoomState(state: RoomState) {
        if (_role.value != RoomRole.GUEST) return
        val track = state.currentTrack ?: return
        startRemotePlayback(track, state.queue, state.position, state.isPlaying, state.lastUpdate, announceReady = false)
        applyHostVolumeIfNeeded(state.volume)
    }

    private fun applySyncState(state: SyncStatePayload) {
        if (_role.value != RoomRole.GUEST) return
        val track = state.currentTrack ?: return
        val queue = state.queue
        if (remotePlaybackJob?.isActive == true && loadingTrackId == track.id) {
            if (queue != null && loadingQueueIds != queue.map { it.id }) {
                startRemotePlayback(
                    track,
                    queue,
                    state.position,
                    state.isPlaying,
                    state.lastUpdate,
                    announceReady = bufferingTrackId == track.id,
                )
            }
            applyHostVolumeIfNeeded(state.volume)
            return
        }
        val localQueue = playerConnection?.queueSongs?.value.orEmpty()
        val currentIndex = localQueue.indexOfFirst { it.id == track.id }
        val localQueueIds = if (currentIndex >= 0) localQueue.drop(currentIndex + 1).map { it.id } else emptyList()
        if (playerConnection?.currentSong?.value?.id == track.id && (queue == null || localQueueIds == queue.map { it.id })) {
            syncPlaybackPosition(state.position, state.lastUpdate, state.isPlaying)
            playerConnection?.setPlayingFromRemote(state.isPlaying)
        } else {
            startRemotePlayback(track, queue, state.position, state.isPlaying, state.lastUpdate, announceReady = false)
        }
        applyHostVolumeIfNeeded(state.volume)
    }

    private fun applyPlaybackAction(payload: PlaybackActionPayload) {
        if (_role.value != RoomRole.GUEST) return
        val player = playerConnection ?: return
        val actionTrackId = payload.trackId ?: _roomState.value?.currentTrack?.id
        val trackIsLoading = remotePlaybackJob?.isActive == true && loadingTrackId == actionTrackId
        when (payload.action) {
            PlaybackActions.PLAY -> {
                if (trackIsLoading) return
                player.setPlayingFromRemote(true)
                payload.position?.let { syncPlaybackPosition(it, payload.serverTime, true) }
            }

            PlaybackActions.PAUSE -> {
                if (trackIsLoading) return
                cancelDriftCorrection()
                payload.position?.let { player.seekToFromRemote(it) }
                player.setPlayingFromRemote(false)
            }

            PlaybackActions.SEEK -> {
                payload.position?.let {
                    if (trackIsLoading) return
                    syncPlaybackPosition(it, payload.serverTime, _roomState.value?.isPlaying == true)
                }
            }

            PlaybackActions.CHANGE_TRACK -> {
                cancelDriftCorrection()
                val track = payload.trackInfo
                if (track != null) {
                    bufferingTrackId = track.id
                    startRemotePlayback(
                        track,
                        payload.queue.takeIf { payload.revision > 0L },
                        payload.position ?: 0L,
                        shouldPlay = false,
                        effectiveAtServerTime = payload.serverTime,
                        announceReady = true,
                    )
                }
            }

            PlaybackActions.SKIP_NEXT -> {
                applyLegacyRemoteMutation { player.skipToNext() }
            }

            PlaybackActions.SKIP_PREV -> {
                applyLegacyRemoteMutation { player.skipToPrevious() }
            }

            PlaybackActions.QUEUE_ADD -> {
                applyCanonicalQueue(_roomState.value?.queue ?: payload.queue.orEmpty())
            }

            PlaybackActions.QUEUE_REMOVE -> {
                applyCanonicalQueue(_roomState.value?.queue ?: payload.queue.orEmpty())
            }

            PlaybackActions.QUEUE_CLEAR -> {
                applyCanonicalQueue(emptyList())
            }

            PlaybackActions.SYNC_QUEUE -> {
                applyCanonicalQueue(payload.queue.orEmpty())
            }

            PlaybackActions.SET_VOLUME -> {
                applyHostVolumeIfNeeded(payload.volume)
            }
        }
    }

    private fun applyHostVolumeIfNeeded(volume: Float?) {
        if (!_syncHostVolume.value || _role.value != RoomRole.GUEST || !_isInRoom.value) return
        val target = volume?.coerceIn(0f, 1f) ?: return
        playerConnection?.setVolume(target)
    }

    private suspend fun sendPlaybackAction(payload: PlaybackActionPayload) {
        sendMessage(
            MessageTypes.PLAYBACK_ACTION,
            payload.copy(capturedAtServerTime = serverClock.serverTimeNow()),
        )
    }

    private suspend fun sendQueueSnapshot() {
        val player = playerConnection ?: return
        val queue = player.queueSongs.value
        val currentIndex = queue.indexOfFirst { it.id == player.currentSong.value?.id }
        val trackInfos = queue.drop(if (currentIndex >= 0) currentIndex + 1 else 0).mapNotNull { it.toTrackInfo() }
        val signature = trackInfos.joinToString("|") { it.id }
        if (signature == lastSyncedQueueSignature) return
        lastSyncedQueueSignature = signature
        sendPlaybackAction(
            PlaybackActionPayload(action = PlaybackActions.SYNC_QUEUE, queue = trackInfos, trackId = player.currentSong.value?.id),
        )
    }

    private fun startRemotePlayback(
        track: TrackInfo,
        queue: List<TrackInfo>?,
        positionMs: Long,
        shouldPlay: Boolean,
        effectiveAtServerTime: Long?,
        announceReady: Boolean,
    ) {
        remotePlaybackJob?.cancel()
        val generation = ++remotePlaybackGeneration
        val reportReady = announceReady || bufferingTrackId == track.id
        if (reportReady) bufferingTrackId = track.id
        loadingTrackId = track.id
        loadingQueueIds = queue?.map { it.id }
        remotePlaybackJob =
            scope.launch {
                isApplyingRemoteState = true
                try {
                    val ready =
                        if (queue != null) {
                            playTrackQueue(queue, track, positionMs, false, effectiveAtServerTime)
                        } else {
                            playTrackInfo(track, positionMs, false, effectiveAtServerTime)
                        }
                    if (generation != remotePlaybackGeneration) return@launch
                    if (!ready) {
                        if (reportReady) scheduleBufferRecovery(track.id) else scheduleSyncRecovery()
                        return@launch
                    }

                    val player = playerConnection ?: return@launch
                    val latest = _roomState.value?.takeIf { it.currentTrack?.id == track.id }
                    val latestPosition = latest?.position ?: positionMs
                    val latestTime = latest?.lastUpdate ?: effectiveAtServerTime
                    val latestPlaying = latest?.isPlaying ?: shouldPlay
                    if (reportReady) {
                        cancelDriftCorrection()
                        player.seekToFromRemote(
                            serverClock.positionAt(latestPosition, latestTime, latestPlaying, player.duration.value),
                        )
                        player.setPlayingFromRemote(false)
                        loadingTrackId = null
                        loadingQueueIds = null
                        sendMessage(MessageTypes.BUFFER_READY, BufferReadyPayload(track.id))
                        if (generation == remotePlaybackGeneration) bufferingTrackId = null
                    } else {
                        syncPlaybackPosition(latestPosition, latestTime, latestPlaying)
                        player.setPlayingFromRemote(latestPlaying)
                    }
                } finally {
                    if (generation == remotePlaybackGeneration) {
                        isApplyingRemoteState = false
                        loadingTrackId = null
                        loadingQueueIds = null
                        remotePlaybackJob = null
                    }
                }
            }
    }

    private fun cancelRemotePlayback() {
        remotePlaybackJob?.cancel()
        remotePlaybackJob = null
        ++remotePlaybackGeneration
        loadingTrackId = null
        loadingQueueIds = null
        bufferingTrackId = null
        readinessRecoveryJob?.cancel()
        readinessRecoveryJob = null
        isApplyingRemoteState = false
    }

    private inline fun applyLegacyRemoteMutation(block: () -> Unit) {
        val wasApplyingRemoteState = isApplyingRemoteState
        isApplyingRemoteState = true
        try {
            block()
        } finally {
            isApplyingRemoteState = wasApplyingRemoteState
        }
    }

    private fun applyCanonicalQueue(queue: List<TrackInfo>) {
        val player = playerConnection ?: return
        val authoritativeTrack = _roomState.value?.currentTrack
        if (remotePlaybackJob?.isActive == true && loadingTrackId == authoritativeTrack?.id) {
            val queueIds = queue.map { it.id }
            if (loadingQueueIds != queueIds) {
                val state = _roomState.value ?: return
                val track = state.currentTrack ?: return
                startRemotePlayback(
                    track,
                    queue,
                    state.position,
                    state.isPlaying,
                    state.lastUpdate,
                    announceReady = bufferingTrackId == track.id,
                )
            }
            return
        }
        val currentId = player.currentSong.value?.id ?: return
        val localQueue = player.queueSongs.value
        val currentIndex = localQueue.indexOfFirst { it.id == currentId }
        if (currentIndex < 0) return
        val canonical = queue.filterNot { it.id == currentId }
        if (localQueue.drop(currentIndex + 1).map { it.id } == canonical.map { it.id }) return
        player.replaceUpcomingQueueFromRemote(canonical.map { it.toSongItem() })
    }

    private suspend fun playTrackQueue(
        queue: List<TrackInfo>,
        currentTrack: TrackInfo,
        positionMs: Long,
        shouldPlay: Boolean,
        effectiveAtServerTime: Long?,
    ): Boolean {
        val player = playerConnection ?: return false
        readinessRecoveryJob?.cancel()
        readinessRecoveryJob = null
        val playbackQueue = listOf(currentTrack) + queue.filterNot { it.id == currentTrack.id }
        val songs = playbackQueue.map { it.toSongItem() }
        player.playQueue(songs, startIndex = 0, queueTitle = applicationContext.getString(R.string.listen_together_title), finite = true)
        player.setPlayingFromRemote(false)
        if (!awaitPlayerReady(player, currentTrack.id)) return false
        player.seekToFromRemote(serverClock.positionAt(positionMs, effectiveAtServerTime, shouldPlay, player.duration.value))
        player.setPlayingFromRemote(shouldPlay)
        return true
    }

    private suspend fun playTrackInfo(
        trackInfo: TrackInfo,
        positionMs: Long,
        shouldPlay: Boolean,
        effectiveAtServerTime: Long?,
    ): Boolean {
        val player = playerConnection ?: return false
        readinessRecoveryJob?.cancel()
        readinessRecoveryJob = null
        val queue = player.queueSongs.value
        val existingIndex = queue.indexOfFirst { it.id == trackInfo.id }
        if (existingIndex >= 0) {
            player.setPlayingFromRemote(false)
            player.skipToQueueItem(existingIndex)
            player.setPlayingFromRemote(false)
            if (!awaitPlayerReady(player, trackInfo.id)) return false
            player.seekToFromRemote(serverClock.positionAt(positionMs, effectiveAtServerTime, shouldPlay, player.duration.value))
            player.setPlayingFromRemote(shouldPlay)
            return true
        }
        val radio = runCatching { GlobalYouTubeRepository.instance.startRadio(trackInfo.id) }.getOrNull().orEmpty()
        if (radio.isEmpty()) return false
        val targetIndex = radio.indexOfFirst { it.id == trackInfo.id }.let { if (it >= 0) it else 0 }
        player.playQueue(radio, startIndex = targetIndex, queueTitle = trackInfo.title, finite = true)
        player.setPlayingFromRemote(false)
        if (!awaitPlayerReady(player, trackInfo.id)) return false
        player.seekToFromRemote(serverClock.positionAt(positionMs, effectiveAtServerTime, shouldPlay, player.duration.value))
        player.setPlayingFromRemote(shouldPlay)
        return true
    }

    private suspend fun awaitPlayerReady(
        player: PlayerConnection,
        trackId: String,
    ): Boolean {
        delay(50L.milliseconds)
        return withTimeoutOrNull(5_000L.milliseconds) {
            while (
                player.currentSong.value?.id != trackId ||
                player.playbackState.value != PlayerConnection.PlaybackState.READY
            ) {
                delay(50L.milliseconds)
            }
            true
        } ?: false
    }

    private fun scheduleSyncRecovery() {
        readinessRecoveryJob?.cancel()
        readinessRecoveryJob =
            scope.launch {
                delay(1_000L.milliseconds)
                if (_role.value == RoomRole.GUEST && _isInRoom.value) requestSync()
            }
    }

    private fun scheduleBufferRecovery(trackId: String) {
        readinessRecoveryJob?.cancel()
        readinessRecoveryJob =
            scope.launch {
                val player = playerConnection ?: return@launch
                val ready =
                    withTimeoutOrNull(25_000L.milliseconds) {
                        while (
                            player.currentSong.value?.id != trackId ||
                            player.playbackState.value != PlayerConnection.PlaybackState.READY
                        ) {
                            delay(100L.milliseconds)
                        }
                        true
                    } == true
                if (_role.value != RoomRole.GUEST || !_isInRoom.value) return@launch
                if (ready) {
                    val state = _roomState.value?.takeIf { it.currentTrack?.id == trackId }
                    if (state != null) {
                        player.seekToFromRemote(
                            serverClock.positionAt(state.position, state.lastUpdate, state.isPlaying, player.duration.value),
                        )
                    }
                    player.setPlayingFromRemote(false)
                    sendMessage(MessageTypes.BUFFER_READY, BufferReadyPayload(trackId))
                    bufferingTrackId = null
                }
                requestSync()
            }
    }

    private fun syncPlaybackPosition(
        position: Long,
        effectiveAtServerTime: Long?,
        isPlaying: Boolean,
    ) {
        val player = playerConnection ?: return
        if (driftCorrectionJob?.isActive != true && kotlin.math.abs(player.playbackSpeed() - 1f) > 0.001f) {
            player.setPlaybackSpeedFromRemote(1f)
        }
        val target = serverClock.positionAt(position, effectiveAtServerTime, isPlaying, player.duration.value)
        val drift = target - player.currentPositionMs()
        when {
            kotlin.math.abs(drift) < MIN_DRIFT_MS -> {
                cancelDriftCorrection()
            }

            isPlaying && effectiveAtServerTime != null && serverClock.serverTimeNow() != null &&
                kotlin.math.abs(drift) <= SOFT_DRIFT_LIMIT_MS -> {
                startDriftCorrection(position, effectiveAtServerTime)
            }

            else -> {
                cancelDriftCorrection()
                Log.d(TAG, "hard drift correction driftMs=$drift")
                player.seekToFromRemote(target)
            }
        }
    }

    private fun startDriftCorrection(
        anchorPosition: Long,
        effectiveAtServerTime: Long,
    ) {
        val player = playerConnection ?: return
        val initialTarget = serverClock.positionAt(anchorPosition, effectiveAtServerTime, true, player.duration.value)
        val initialDrift = initialTarget - player.currentPositionMs()
        val activeSpeedDelta = player.playbackSpeed() - driftBaseSpeed
        if (
            driftCorrectionJob?.isActive == true &&
            driftCorrectedPlayer === player &&
            (initialDrift > 0L) == (activeSpeedDelta > 0f)
        ) {
            return
        }
        cancelDriftCorrection()
        val generation = ++driftCorrectionGeneration
        driftBaseSpeed = 1f
        driftCorrectedPlayer = player
        val speedDelta =
            (initialDrift / DRIFT_CORRECTION_WINDOW_MS.toFloat())
                .coerceIn(-MAX_DRIFT_SPEED_DELTA, MAX_DRIFT_SPEED_DELTA)
        val correctionSpeed = driftBaseSpeed + speedDelta
        val expectedDuration =
            (kotlin.math.abs(initialDrift) / kotlin.math.abs(speedDelta).coerceAtLeast(0.001f)).toLong()
        val correctionDuration = expectedDuration.coerceAtMost(MAX_DRIFT_CORRECTION_DURATION_MS)
        Log.d(TAG, "soft drift correction driftMs=$initialDrift speed=$correctionSpeed durationMs=$correctionDuration")
        driftCorrectionJob =
            scope.launch {
                val deadline = SystemClock.elapsedRealtime() + correctionDuration
                try {
                    player.setPlaybackSpeedFromRemote(correctionSpeed)
                    while (SystemClock.elapsedRealtime() < deadline) {
                        val target = serverClock.positionAt(anchorPosition, effectiveAtServerTime, true, player.duration.value)
                        val drift = target - player.currentPositionMs()
                        if (kotlin.math.abs(drift) < MIN_DRIFT_MS || (drift > 0L) != (initialDrift > 0L)) break
                        delay(100L.milliseconds)
                    }
                } finally {
                    if (driftCorrectedPlayer === player && driftCorrectionGeneration == generation) {
                        player.setPlaybackSpeedFromRemote(driftBaseSpeed)
                        driftCorrectedPlayer = null
                    }
                }
            }
    }

    private fun cancelDriftCorrection() {
        if (driftCorrectedPlayer == null) return
        driftCorrectionGeneration++
        driftCorrectionJob?.cancel()
        driftCorrectionJob = null
        driftCorrectedPlayer?.setPlaybackSpeedFromRemote(driftBaseSpeed)
        driftCorrectedPlayer = null
    }

    private suspend fun sendMessage(
        type: String,
        payload: Any? = null,
    ) {
        val session = webSocketSession
        if (session == null) {
            Log.w(TAG, "sendMessage skipped, no websocket session for type=$type")
            return
        }
        val bytes = codec.encode(type, payload)
        if (type != MessageTypes.PING) {
            Log.d(TAG, "sending type=$type bytes=${bytes.size} protobuf")
        }
        session.send(Frame.Binary(true, bytes))
    }

    private suspend fun sendMessageNoPayload(type: String) = sendMessage(type, null)

    private fun SongItem?.toTrackInfo(): TrackInfo? {
        val song = this ?: return null
        return TrackInfo(
            song.id,
            song.title,
            song.artists.joinToString(", ") {
                it.name
            },
            song.album?.name,
            (song.duration ?: 0L) * 1000L,
            song.thumbnail,
        )
    }

    private fun TrackInfo.toSongItem(): SongItem =
        SongItem(
            id = id,
            title = title,
            thumbnail = thumbnail,
            artists = listOf(ArtistTiny(id = null, name = artist.ifBlank { applicationContext.getString(R.string.unknown_artist) })),
            album = album?.let { AlbumTiny(id = null, name = it) },
            duration = (duration / 1000L).takeIf { it > 0 },
        )
}
