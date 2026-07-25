/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.listentogether

import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.shared.listentogether.network.*
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.XdgUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Properties
import kotlin.time.Duration.Companion.milliseconds

/**
 * Data class representing a join request
 */
data class JoinRequest(
    val userId: String,
    val username: String,
)

/**
 * Data class representing a track suggestion
 */
data class Suggestion(
    val id: String,
    val fromUserId: String,
    val fromUsername: String,
    val trackInfo: TrackInfo,
)

/**
 * Manager that bridges the Listen Together WebSocket client with the desktop music player.
 * Handles syncing playback actions between connected users.
 */
class ListenTogetherManager(
    private val client: ListenTogetherClient,
) {
    companion object {
        private const val TAG = "ListenTogetherManager"
        private const val MIN_DRIFT_MS = 50L
        private const val SOFT_DRIFT_LIMIT_MS = 750L
        private const val DRIFT_CORRECTION_DURATION_MS = 4_000L
        private const val PREFS_LISTEN_TOGETHER = "listen_together"
        private const val KEY_USERNAME = "username"
        private const val KEY_AUTO_APPROVE_JOINS = "auto_approve_joins"
        private const val KEY_AUTO_APPROVE_SUGGESTIONS = "auto_approve_suggestions"
        private const val KEY_SYNC_VOLUME = "sync_volume"
        private const val KEY_SERVER_URL = "server_url"
        private const val KEY_CUSTOM_SERVERS = "custom_servers"
        private const val KEY_BLOCKED_USERS = "blocked_users"
        private const val KEY_PAIRED_ROOM_CODE = "paired_room_code"
        private const val KEY_AUTO_JOIN_PAIRED_ROOM = "auto_join_paired_room"
        private const val LIST_SEPARATOR = "\n"

        private const val BUFFER_TIMEOUT_MS = 15_000L
    }

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val prefsFile: File =
        File(XdgUtils.getXdgConfigHome(), "metrolist/listen_together.properties").apply {
            parentFile?.mkdirs()
            if (!exists()) createNewFile()
        }
    private val prefs =
        Properties().apply {
            prefsFile.inputStream().use { load(it) }
        }

    private var eventCollectorJob: Job? = null
    private var heartbeatJob: Job? = null
    private var playerObserverJob: Job? = null
    private var bufferTimeoutJob: Job? = null
    private var initialized = false
    private var closed = false

    private var lastSyncedVolume: Float? = null

    private var lastRole: RoomRole = RoomRole.NONE

    @Volatile
    var isSyncing = false
        private set

    private var lastSyncedIsPlaying: Boolean? = null
    private var lastSyncedTrackId: String? = null
    private var lastSyncActionTime: Long = 0L
    private var bufferingTrackId: String? = null
    private var activeSyncJob: Job? = null
    private var currentTrackGeneration: Int = 0
    private var pendingSyncState: SyncStatePayload? = null
    private var bufferCompleteReceivedForTrack: String? = null
    private var driftCorrectionJob: Job? = null
    private var driftBaseSpeed = 1f
    private var driftCorrectionActive = false
    private var driftCorrectionGeneration = 0

    // Expose client state with proper types
    val connectionState: StateFlow<ConnectionState> = client.connectionState
    val roomState: StateFlow<RoomState?> = client.roomState
    val role: StateFlow<RoomRole> = client.role
    val userId: StateFlow<String?> = client.userId

    // Transform pending join requests to proper type
    val pendingJoinRequests: StateFlow<List<JoinRequest>> = MutableStateFlow(emptyList())

    val logs: StateFlow<List<LogEntry>> = client.logs
    val events = client.events
    val blockedUsernames: StateFlow<Set<String>> = client.blockedUsernames

    // Transform pending suggestions to proper type
    val pendingSuggestions: StateFlow<List<Suggestion>> = MutableStateFlow(emptyList())

    val isInRoom: StateFlow<Boolean> = client.roomState.map { it != null }.stateIn(scope, SharingStarted.Eagerly, false)
    val isHost: StateFlow<Boolean> =
        client.role.map { it == RoomRole.HOST }.stateIn(scope, SharingStarted.Eagerly, false)
    val hasPersistedSession: Boolean get() = client.hasPersistedSession

    // Settings
    val username = MutableStateFlow(prefs.getProperty(KEY_USERNAME, ""))
    val autoApproveJoins = MutableStateFlow(prefs.getProperty(KEY_AUTO_APPROVE_JOINS, false.toString()).toBoolean())
    val autoApproveSuggestions = MutableStateFlow(prefs.getProperty(KEY_AUTO_APPROVE_SUGGESTIONS, false.toString()).toBoolean())
    val syncHostVolumeEnabled = MutableStateFlow(prefs.getProperty(KEY_SYNC_VOLUME, true.toString()).toBoolean())
    val serverUrl =
        MutableStateFlow(
            prefs
                .getProperty(KEY_SERVER_URL, ListenTogetherServers.defaultServerUrl)
                .takeIf(::isAllowedListenTogetherServerUrl)
                ?: ListenTogetherServers.defaultServerUrl,
        )
    val customServerUrls = MutableStateFlow(loadCustomServerUrls())
    val servers: StateFlow<List<ListenTogetherServer>> =
        customServerUrls
            .map { customServers ->
                ListenTogetherServers.servers +
                    customServers.map { url ->
                        ListenTogetherServer(
                            name = "Custom server",
                            url = url,
                            location = "Custom",
                            operator = "User",
                            isCustom = true,
                        )
                    }
            }.stateIn(scope, SharingStarted.Eagerly, ListenTogetherServers.servers)
    val pairedRoomCode = MutableStateFlow(prefs.getProperty(KEY_PAIRED_ROOM_CODE, ""))
    val autoJoinPairedRoom = MutableStateFlow(prefs.getProperty(KEY_AUTO_JOIN_PAIRED_ROOM, false.toString()).toBoolean())

    init {
        // Transform client flows to manager types
        scope.launch {
            client.pendingJoinRequests.collectLatest { requests ->
                (pendingJoinRequests as MutableStateFlow).value =
                    requests.map {
                        JoinRequest(userId = it.userId, username = it.username)
                    }
            }
        }

        scope.launch {
            client.pendingSuggestions.collectLatest { suggestions ->
                (pendingSuggestions as MutableStateFlow).value =
                    suggestions.map {
                        Suggestion(
                            id = it.suggestionId,
                            fromUserId = it.fromUserId,
                            fromUsername = it.fromUsername,
                            trackInfo = it.trackInfo,
                        )
                    }
            }
        }

        loadBlockedUsers()
        client.setServerUrl(serverUrl.value.ifBlank { ListenTogetherServers.defaultServerUrl })
    }

    private fun loadCustomServerUrls(): List<String> =
        prefs
            .getProperty(KEY_CUSTOM_SERVERS, "")
            .split(LIST_SEPARATOR)
            .map { it.trim() }
            .filter(::isAllowedListenTogetherServerUrl)
            .distinct()

    private fun saveCustomServers() {
        prefs.setProperty(KEY_CUSTOM_SERVERS, customServerUrls.value.joinToString(LIST_SEPARATOR))
        flushPrefs()
    }

    private fun loadBlockedUsers() {
        val blocked = prefs.getProperty(KEY_BLOCKED_USERS, "")
        if (blocked.isNotEmpty()) {
            blocked.split(",").forEach { username ->
                if (username.isNotBlank()) {
                    client.blockUser(username.trim())
                }
            }
        }
    }

    private fun saveBlockedUsers() {
        val blocked = blockedUsernames.value.joinToString(",")
        prefs.setProperty(KEY_BLOCKED_USERS, blocked)
        flushPrefs()
    }

    /**
     * Initialize event collection. Should be called once at app start.
     */
    fun initialize() {
        if (initialized || closed) return
        initialized = true
        println("[$TAG] Initializing ListenTogetherManager")
        eventCollectorJob?.cancel()
        eventCollectorJob =
            scope.launch {
                client.events.collect { event ->
                    try {
                        println("[$TAG] Received event: ${event.javaClass.simpleName}")
                        handleEvent(event)
                    } catch (e: Exception) {
                        println("[$TAG] Error handling ${event.javaClass.simpleName} (${e::class.simpleName})")
                    }
                }
            }

        scope.launch {
            var wasInRoom = false
            isInRoom.collectLatest { active ->
                if (active && !wasInRoom) {
                    PlayerState.player.setPlaybackSpeed(1f)
                } else if (!active && wasInRoom) {
                    PlayerState.player.setPlaybackSpeed(Settings.shared.playbackSpeed.coerceIn(0.5f, 2f))
                }
                wasInRoom = active
            }
        }

        // Auto-approve settings listeners
        scope.launch {
            username.collectLatest { name ->
                prefs.setProperty(KEY_USERNAME, name)
                flushPrefs()
            }
        }

        scope.launch {
            autoApproveJoins.collectLatest { enabled ->
                prefs.setProperty(KEY_AUTO_APPROVE_JOINS, enabled.toString())
                flushPrefs()
            }
        }

        scope.launch {
            autoApproveSuggestions.collectLatest { enabled ->
                prefs.setProperty(KEY_AUTO_APPROVE_SUGGESTIONS, enabled.toString())
                flushPrefs()
            }
        }

        scope.launch {
            syncHostVolumeEnabled.collectLatest { enabled ->
                prefs.setProperty(KEY_SYNC_VOLUME, enabled.toString())
                flushPrefs()
            }
        }

        scope.launch {
            serverUrl.collectLatest { url ->
                prefs.setProperty(KEY_SERVER_URL, url)
                flushPrefs()
            }
        }

        scope.launch {
            pairedRoomCode.collectLatest { roomCode ->
                prefs.setProperty(KEY_PAIRED_ROOM_CODE, roomCode.uppercase())
                flushPrefs()
            }
        }

        scope.launch {
            autoJoinPairedRoom.collectLatest { enabled ->
                prefs.setProperty(KEY_AUTO_JOIN_PAIRED_ROOM, enabled.toString())
                flushPrefs()
            }
        }

        scope.launch {
            if (autoJoinPairedRoom.value && pairedRoomCode.value.isNotBlank() && username.value.isNotBlank() && !isInRoom.value) {
                delay(500.milliseconds)
                joinRoom(pairedRoomCode.value)
            } else if (hasPersistedSession) {
                client.tryResumeSession()
            }
        }
    }

    private fun flushPrefs() {
        prefsFile.outputStream().use { prefs.store(it, "Metrolist Listen Together settings") }
    }

    /**
     * Called when player state changes (track, play/pause, position)
     * This should be called from the player/UI when state changes
     */
    fun onPlayerStateChanged() {
        if (isSyncing) return
        if (!isHost.value || !isInRoom.value) return

        val currentTrack = PlayerState.currentTrack
        val currentTrackId = currentTrack?.id
        val isPlaying = PlayerState.isPlaying

        if (currentTrackId != null && currentTrackId != lastSyncedTrackId) {
            sendTrackChangeInternal(currentTrack)
            lastSyncedTrackId = currentTrackId
            lastSyncedIsPlaying = false
            if (isPlaying) {
                val position = PlayerState.player.currentPosition.value
                client.sendPlaybackAction(PlaybackActions.PLAY, trackId = currentTrackId, position = position)
                lastSyncedIsPlaying = true
            }
            return
        }

        sendPlayState(isPlaying)
    }

    private fun sendPlayState(isPlaying: Boolean) {
        val position = PlayerState.player.currentPosition.value
        val now = System.currentTimeMillis()
        val trackId = PlayerState.currentTrack?.id

        if (isPlaying) {
            client.sendPlaybackAction(PlaybackActions.PLAY, trackId = trackId, position = position)
            lastSyncedIsPlaying = true
        } else if (!isPlaying && (lastSyncedIsPlaying == true)) {
            client.sendPlaybackAction(PlaybackActions.PAUSE, trackId = trackId, position = position)
            lastSyncedIsPlaying = false
        }
        lastSyncActionTime = now
    }

    private fun handleEvent(event: ListenTogetherEvent) {
        when (event) {
            is ListenTogetherEvent.Connected -> {
                println("[$TAG] Connected to server")
            }

            is ListenTogetherEvent.RoomCreated -> {
                println("[$TAG] Room created")
                lastSyncedIsPlaying = null
                lastSyncedTrackId = null

                PlayerState.currentTrack?.let { track ->
                    sendTrackChangeInternal(track)
                    lastSyncedTrackId = track.id
                    if (PlayerState.isPlaying) {
                        val position = PlayerState.player.currentPosition.value
                        client.sendPlaybackAction(PlaybackActions.PLAY, trackId = track.id, position = position)
                        lastSyncedIsPlaying = true
                    }
                }
                startHeartbeat()
            }

            is ListenTogetherEvent.JoinApproved -> {
                println("[$TAG] Join approved")
                applyPlaybackState(
                    currentTrack = event.state.currentTrack,
                    isPlaying = event.state.isPlaying,
                    position = event.state.position,
                    queue = event.state.queue,
                    effectiveAtServerTime = event.state.lastUpdate,
                )
                applyHostVolumeIfNeeded(event.state.volume)
            }

            is ListenTogetherEvent.PlaybackSync -> {
                println("[$TAG] PlaybackSync received: ${event.action.action}")
                val actionType = event.action.action
                val isQueueOp =
                    actionType == PlaybackActions.QUEUE_ADD ||
                        actionType == PlaybackActions.QUEUE_REMOVE ||
                        actionType == PlaybackActions.QUEUE_CLEAR
                if (!isHost.value || isQueueOp) {
                    handlePlaybackSync(event.action)
                }
            }

            is ListenTogetherEvent.UserJoined -> {
                println("[$TAG] User joined")
            }

            is ListenTogetherEvent.BufferWait -> {
                println("[$TAG] BufferWait: waiting for ${event.waitingFor.size} users")
            }

            is ListenTogetherEvent.BufferComplete -> {
                println("[$TAG] Buffer complete")
                if (!isHost.value && bufferingTrackId == event.trackId) {
                    bufferTimeoutJob?.cancel()
                    bufferTimeoutJob = null
                    bufferCompleteReceivedForTrack = event.trackId
                    applyPendingSyncIfReady()
                }
            }

            is ListenTogetherEvent.SyncStateReceived -> {
                println("[$TAG] SyncStateReceived: playing=${event.state.isPlaying}, pos=${event.state.position}")
                if (!isHost.value) {
                    handleSyncState(event.state)
                }
            }

            is ListenTogetherEvent.Kicked -> {
                println("[$TAG] Removed from room")
                cleanup()
            }

            is ListenTogetherEvent.Disconnected -> {
                println("[$TAG] Disconnected from server")
            }

            is ListenTogetherEvent.Reconnecting -> {
                println("[$TAG] Reconnecting: attempt ${event.attempt}/${event.maxAttempts}")
            }

            is ListenTogetherEvent.Reconnected -> {
                println("[$TAG] Reconnected to room; host=${event.isHost}")
                if (event.isHost) {
                    startHeartbeat()
                    lastSyncedIsPlaying = PlayerState.isPlaying
                    lastSyncedTrackId = PlayerState.currentTrack?.id

                    val currentTrack = PlayerState.currentTrack
                    if (currentTrack != null) {
                        val serverTrackId = event.state.currentTrack?.id
                        if (serverTrackId != currentTrack.id) {
                            sendTrackChangeInternal(currentTrack)
                        }

                        if (PlayerState.isPlaying) {
                            val pos = PlayerState.player.currentPosition.value
                            client.sendPlaybackAction(
                                PlaybackActions.PLAY,
                                trackId = currentTrack.id,
                                position = pos,
                            )
                        }
                    }
                } else {
                    applyPlaybackState(
                        currentTrack = event.state.currentTrack,
                        isPlaying = event.state.isPlaying,
                        position = event.state.position,
                        queue = event.state.queue,
                        bypassBuffer = true,
                        effectiveAtServerTime = event.state.lastUpdate,
                    )
                    applyHostVolumeIfNeeded(event.state.volume)
                }
            }

            is ListenTogetherEvent.UserReconnected -> {
                println("[$TAG] User reconnected")
            }

            is ListenTogetherEvent.UserDisconnected -> {
                println("[$TAG] User temporarily disconnected")
            }

            is ListenTogetherEvent.HostChanged -> {
                println("[$TAG] Host changed")

                if (event.wasHost && !event.isHost) {
                    stopHeartbeat()
                } else if (!event.wasHost && event.isHost) {
                    cancelDriftCorrection()
                    cancelGuestPlaybackSync()
                    roomState.value?.let { state ->
                        applyPlaybackState(
                            currentTrack = state.currentTrack,
                            isPlaying = state.isPlaying,
                            position = state.position,
                            queue = state.queue,
                            bypassBuffer = true,
                            effectiveAtServerTime = state.lastUpdate,
                        )
                    }
                    startHeartbeat()
                }
            }

            is ListenTogetherEvent.ConnectionError -> {
                println("[$TAG] Connection error")
                cleanup()
            }

            is ListenTogetherEvent.JoinRequestReceived -> {
                // Auto-approve if setting is enabled
                if (autoApproveJoins.value) {
                    approveJoin(event.userId)
                }
            }

            is ListenTogetherEvent.SuggestionReceived -> {
                // Auto-approve if setting is enabled
                if (autoApproveSuggestions.value && isHost.value) {
                    approveSuggestion(event.suggestionId)
                }
            }

            else -> {
                // Other events handled by UI
            }
        }
    }

    private fun handlePlaybackSync(action: PlaybackActionPayload) {
        val now = System.currentTimeMillis()
        isSyncing = true

        try {
            when (action.action) {
                PlaybackActions.PLAY -> {
                    val basePos = action.position ?: 0L
                    if (bufferingTrackId != null) {
                        pendingSyncState =
                            (
                                pendingSyncState ?: SyncStatePayload(
                                    currentTrack = roomState.value?.currentTrack,
                                    isPlaying = true,
                                    position = basePos,
                                    lastUpdate = action.serverTime ?: now,
                                )
                            ).copy(
                                isPlaying = true,
                                position = basePos,
                                lastUpdate = action.serverTime ?: now,
                            )
                        applyPendingSyncIfReady()
                        return
                    }
                    if (!PlayerState.isPlaying) {
                        PlayerState.togglePlayInternal()
                    }
                    syncPlaybackPosition(basePos, action.serverTime, true)
                    lastSyncActionTime = now
                }

                PlaybackActions.PAUSE -> {
                    val pos = action.position ?: 0L
                    if (bufferingTrackId != null) {
                        pendingSyncState =
                            (
                                pendingSyncState ?: SyncStatePayload(
                                    currentTrack = roomState.value?.currentTrack,
                                    isPlaying = false,
                                    position = pos,
                                    lastUpdate = action.serverTime ?: now,
                                )
                            ).copy(
                                isPlaying = false,
                                position = pos,
                                lastUpdate = action.serverTime ?: now,
                            )
                        applyPendingSyncIfReady()
                        return
                    }

                    cancelDriftCorrection()
                    if (PlayerState.isPlaying) {
                        PlayerState.togglePlayInternal()
                    }
                    if (kotlin.math.abs(PlayerState.player.currentPosition.value - pos) >= MIN_DRIFT_MS) {
                        seekToPosition(pos)
                    }
                    lastSyncActionTime = now
                }

                PlaybackActions.SEEK -> {
                    val pos = action.position ?: 0L
                    syncPlaybackPosition(pos, action.serverTime, roomState.value?.isPlaying == true)
                    lastSyncActionTime = now
                }

                PlaybackActions.CHANGE_TRACK -> {
                    cancelDriftCorrection()
                    action.trackInfo?.let { track ->
                        lastSyncActionTime = 0L
                        val position = action.position ?: 0L

                        val queue = action.queue
                        if (action.revision > 0L && queue != null) {
                            applyPlaybackState(
                                currentTrack = track,
                                isPlaying = false,
                                position = position,
                                queue = action.queue,
                                queueTitle = action.queueTitle,
                                effectiveAtServerTime = action.serverTime,
                            )
                        } else {
                            bufferingTrackId = track.id
                            syncToTrack(track, false, position, action.serverTime)
                        }
                    }
                }

                PlaybackActions.SKIP_NEXT -> {
                    PlayerState.skipNextFromListenTogether()
                }

                PlaybackActions.SKIP_PREV -> {
                    PlayerState.skipPreviousFromListenTogether()
                }

                PlaybackActions.QUEUE_ADD -> {
                    applyCanonicalRoomQueue()
                }

                PlaybackActions.QUEUE_REMOVE -> {
                    applyCanonicalRoomQueue()
                }

                PlaybackActions.QUEUE_CLEAR -> {
                    applyCanonicalRoomQueue()
                }

                PlaybackActions.SET_VOLUME -> {
                    applyHostVolumeIfNeeded(action.volume)
                }

                PlaybackActions.SYNC_QUEUE -> {
                    applyCanonicalRoomQueue()
                }
            }
        } finally {
            if (activeSyncJob?.isActive != true) isSyncing = false
        }
    }

    private fun handleSyncState(state: SyncStatePayload) {
        val track = state.currentTrack
        if (track != null && bufferingTrackId == track.id) {
            pendingSyncState = state
            applyPendingSyncIfReady()
            applyHostVolumeIfNeeded(state.volume)
            return
        }
        val localQueue = PlayerState.queue.items.value
        val currentIndex = localQueue.indexOfFirst { it.id == track?.id }
        val localQueueIds = if (currentIndex >= 0) localQueue.drop(currentIndex + 1).map { it.id } else emptyList()
        val snapshotQueue = state.queue
        if (track != null && PlayerState.currentTrack?.id == track.id &&
            (snapshotQueue == null || localQueueIds == snapshotQueue.map { it.id })
        ) {
            if (state.isPlaying && !PlayerState.isPlaying) PlayerState.togglePlayInternal()
            if (!state.isPlaying && PlayerState.isPlaying) PlayerState.togglePlayInternal()
            syncPlaybackPosition(state.position, state.lastUpdate, state.isPlaying)
            applyHostVolumeIfNeeded(state.volume)
            return
        }
        applyPlaybackState(
            currentTrack = state.currentTrack,
            isPlaying = state.isPlaying,
            position = state.position,
            queue = state.queue,
            bypassBuffer = true,
            effectiveAtServerTime = state.lastUpdate,
        )
        applyHostVolumeIfNeeded(state.volume)
    }

    private fun applyPlaybackState(
        currentTrack: TrackInfo?,
        isPlaying: Boolean,
        position: Long,
        queue: List<TrackInfo>?,
        queueTitle: String? = null,
        bypassBuffer: Boolean = false,
        effectiveAtServerTime: Long? = null,
    ) {
        if (currentTrack == null) {
            return
        }

        activeSyncJob?.cancel()
        bufferingTrackId = currentTrack.id
        val generation = ++currentTrackGeneration
        isSyncing = true

        activeSyncJob =
            scope.launch {
                if (currentTrackGeneration != generation) return@launch

                val song = currentTrack.toSongItem()
                val queueSongs =
                    queue?.let { upcoming ->
                        listOf(song) + upcoming.filterNot { it.id == currentTrack.id }.map { it.toSongItem() }
                    }

                try {
                    // Set the queue first if provided, so the player knows about all tracks
                    if (!queueSongs.isNullOrEmpty()) {
                        // Find the index of the current track in the queue
                        val currentIndex = queueSongs.indexOfFirst { it.id == currentTrack.id }
                        val indexToUse = if (currentIndex >= 0) currentIndex else 0
                        PlayerState.replaceQueue(queueSongs, indexToUse)
                    }

                    // Then play the current track
                    val loaded = PlayerState.playTrackInternalSuspend(song, queueSongs)
                    if (currentTrackGeneration != generation) return@launch
                    if (!loaded) {
                        recoverFromBufferFailure(currentTrack.id)
                        return@launch
                    }

                    if (bypassBuffer) {
                        val target = client.adjustedPosition(position, effectiveAtServerTime, isPlaying, PlayerState.player.duration.value)
                        seekToPosition(target)
                        if (isPlaying && !PlayerState.isPlaying) {
                            PlayerState.togglePlayInternal()
                        } else if (!isPlaying && PlayerState.isPlaying) {
                            PlayerState.togglePlayInternal()
                        }
                        pendingSyncState = null
                        bufferingTrackId = null
                        bufferCompleteReceivedForTrack = null
                        bufferTimeoutJob?.cancel()
                        bufferTimeoutJob = null
                    } else {
                        PlayerState.player.pause()
                        pendingSyncState =
                            SyncStatePayload(
                                currentTrack = currentTrack,
                                isPlaying = isPlaying,
                                position = position,
                                lastUpdate = effectiveAtServerTime ?: client.serverTimeNow() ?: System.currentTimeMillis(),
                            )
                        applyPendingSyncIfReady()
                        client.sendBufferReady(currentTrack.id)
                        startBufferTimeout(currentTrack.id)
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    println("[$TAG] Error applying playback state (${e::class.simpleName})")
                } finally {
                    if (currentTrackGeneration == generation) isSyncing = false
                }
            }
    }

    private fun syncToTrack(
        track: TrackInfo,
        shouldPlay: Boolean,
        position: Long,
        effectiveAtServerTime: Long?,
    ) {
        bufferingTrackId = track.id
        isSyncing = true
        val generation = ++currentTrackGeneration

        activeSyncJob?.cancel()
        activeSyncJob =
            scope.launch(Dispatchers.IO) {
                if (currentTrackGeneration != generation) return@launch

                val song = track.toSongItem()

                withContext(Dispatchers.Main) {
                    if (currentTrackGeneration != generation) return@withContext

                    try {
                        val loaded = PlayerState.playTrackInternalSuspend(song)
                        if (currentTrackGeneration != generation) return@withContext
                        if (!loaded) {
                            recoverFromBufferFailure(track.id)
                            return@withContext
                        }
                        PlayerState.player.pause()

                        pendingSyncState =
                            SyncStatePayload(
                                currentTrack = track,
                                isPlaying = shouldPlay,
                                position = position,
                                lastUpdate = effectiveAtServerTime ?: client.serverTimeNow() ?: System.currentTimeMillis(),
                            )
                        applyPendingSyncIfReady()
                        client.sendBufferReady(track.id)
                        startBufferTimeout(track.id)
                    } catch (e: Exception) {
                        if (e is CancellationException) throw e
                        println("[$TAG] Error syncing playback (${e::class.simpleName})")
                    } finally {
                        if (currentTrackGeneration == generation) isSyncing = false
                    }
                }
            }
    }

    private fun applyPendingSyncIfReady() {
        val pending = pendingSyncState ?: return
        val pendingTrackId = pending.currentTrack?.id ?: bufferingTrackId ?: return
        val completeForTrack = bufferCompleteReceivedForTrack

        if (completeForTrack != pendingTrackId) return

        println("[$TAG] Applying pending playback sync")
        isSyncing = true

        val targetPos =
            client.adjustedPosition(
                pending.position,
                pending.lastUpdate,
                pending.isPlaying,
                PlayerState.player.duration.value,
            )
        val currentPos = PlayerState.player.currentPosition.value
        val posDiff = kotlin.math.abs(currentPos - targetPos)
        val willPlay = pending.isPlaying

        if (willPlay && !PlayerState.isPlaying) {
            PlayerState.togglePlayInternal()
        } else if (!willPlay && PlayerState.isPlaying) {
            PlayerState.togglePlayInternal()
        }
        if (willPlay) {
            syncPlaybackPosition(pending.position, pending.lastUpdate, true)
        } else if (posDiff >= MIN_DRIFT_MS) {
            cancelDriftCorrection()
            seekToPosition(targetPos)
        }
        isSyncing = false

        bufferingTrackId = null
        pendingSyncState = null
        bufferCompleteReceivedForTrack = null
        bufferTimeoutJob?.cancel()
        bufferTimeoutJob = null
    }

    private fun startBufferTimeout(trackId: String) {
        bufferTimeoutJob?.cancel()
        bufferTimeoutJob =
            scope.launch {
                delay(BUFFER_TIMEOUT_MS.milliseconds)
                if (bufferingTrackId == trackId) {
                    println("[$TAG] Buffering timed out; requesting recovery sync")
                    recoverFromBufferFailure(trackId)
                }
            }
    }

    private fun recoverFromBufferFailure(trackId: String) {
        if (bufferingTrackId != trackId) return
        bufferingTrackId = null
        pendingSyncState = null
        bufferCompleteReceivedForTrack = null
        bufferTimeoutJob?.cancel()
        bufferTimeoutJob = null
        isSyncing = false
        if (isInRoom.value && !isHost.value) client.requestSync()
    }

    private fun syncPlaybackPosition(
        position: Long,
        effectiveAtServerTime: Long?,
        isPlaying: Boolean,
    ) {
        val target = client.adjustedPosition(position, effectiveAtServerTime, isPlaying, PlayerState.player.duration.value)
        val drift = target - PlayerState.player.currentPosition.value
        when {
            kotlin.math.abs(drift) < MIN_DRIFT_MS -> {
                cancelDriftCorrection()
            }

            isPlaying && effectiveAtServerTime != null && client.serverTimeNow() != null &&
                kotlin.math.abs(drift) <= SOFT_DRIFT_LIMIT_MS -> {
                startDriftCorrection(position, effectiveAtServerTime)
            }

            else -> {
                cancelDriftCorrection()
                seekToPosition(target)
            }
        }
    }

    private fun startDriftCorrection(
        anchorPosition: Long,
        effectiveAtServerTime: Long,
    ) {
        cancelDriftCorrection()
        val generation = ++driftCorrectionGeneration
        driftBaseSpeed = PlayerState.player.playbackSpeed()
        driftCorrectionActive = true
        driftCorrectionJob =
            scope.launch {
                val deadline = System.nanoTime() / 1_000_000L + DRIFT_CORRECTION_DURATION_MS
                try {
                    val initialTarget =
                        client.adjustedPosition(
                            anchorPosition,
                            effectiveAtServerTime,
                            true,
                            PlayerState.player.duration.value,
                        )
                    val initialDrift = initialTarget - PlayerState.player.currentPosition.value
                    val correctionSpeed =
                        (driftBaseSpeed + initialDrift / DRIFT_CORRECTION_DURATION_MS.toFloat()).coerceIn(0.97f, 1.03f)
                    PlayerState.player.setPlaybackSpeed(correctionSpeed)
                    while (System.nanoTime() / 1_000_000L < deadline) {
                        val target = client.adjustedPosition(anchorPosition, effectiveAtServerTime, true, PlayerState.player.duration.value)
                        val drift = target - PlayerState.player.currentPosition.value
                        if (kotlin.math.abs(drift) < MIN_DRIFT_MS) break
                        delay(250L.milliseconds)
                    }
                    val finalTarget =
                        client.adjustedPosition(
                            anchorPosition,
                            effectiveAtServerTime,
                            true,
                            PlayerState.player.duration.value,
                        )
                    if (kotlin.math.abs(finalTarget - PlayerState.player.currentPosition.value) >= MIN_DRIFT_MS) {
                        seekToPosition(finalTarget)
                    }
                } finally {
                    if (driftCorrectionActive && driftCorrectionGeneration == generation) {
                        PlayerState.player.setPlaybackSpeed(driftBaseSpeed)
                        driftCorrectionActive = false
                    }
                }
            }
    }

    private fun cancelDriftCorrection() {
        if (!driftCorrectionActive) return
        driftCorrectionGeneration++
        driftCorrectionJob?.cancel()
        driftCorrectionJob = null
        PlayerState.player.setPlaybackSpeed(driftBaseSpeed)
        driftCorrectionActive = false
    }

    private fun seekToPosition(position: Long) {
        val duration =
            PlayerState.player.duration.value
                .coerceAtLeast(1L)
        PlayerState.seekToInternal((position.toFloat() / duration).coerceIn(0f, 1f))
    }

    private fun applyHostVolumeIfNeeded(volume: Float?) {
        if (!syncHostVolumeEnabled.value || isHost.value || !isInRoom.value) return
        val target = volume?.coerceIn(0f, 1f) ?: return
        PlayerState.player.setVolume((target * 100).toInt())
    }

    private fun applyCanonicalRoomQueue() {
        val state = roomState.value ?: return
        val currentTrackInfo = state.currentTrack ?: return
        val upcoming = state.queue
        if (activeSyncJob?.isActive == true && bufferingTrackId == currentTrackInfo.id) {
            applyPlaybackState(
                currentTrack = currentTrackInfo,
                isPlaying = state.isPlaying,
                position = state.position,
                queue = upcoming,
                bypassBuffer = isHost.value,
                effectiveAtServerTime = state.lastUpdate,
            )
            return
        }
        val currentTrack = PlayerState.currentTrack?.takeIf { it.id == currentTrackInfo.id } ?: currentTrackInfo.toSongItem()
        val localQueue = PlayerState.queue.items.value
        val currentIndex = localQueue.indexOfFirst { it.id == currentTrack.id }
        if (currentIndex >= 0 && localQueue.drop(currentIndex + 1).map { it.id } == upcoming.map { it.id }) return
        PlayerState.replaceQueue(
            listOf(currentTrack) + upcoming.filterNot { it.id == currentTrack.id }.map { it.toSongItem() },
            0,
        )
    }

    private fun cancelGuestPlaybackSync() {
        activeSyncJob?.cancel()
        activeSyncJob = null
        bufferTimeoutJob?.cancel()
        bufferTimeoutJob = null
        bufferingTrackId = null
        pendingSyncState = null
        bufferCompleteReceivedForTrack = null
        isSyncing = false
        ++currentTrackGeneration
    }

    private fun cleanup() {
        stopHeartbeat()
        cancelDriftCorrection()
        PlayerState.player.setPlaybackSpeed(Settings.shared.playbackSpeed.coerceIn(0.5f, 2f))
        lastSyncedIsPlaying = null
        lastSyncedTrackId = null
        cancelGuestPlaybackSync()
        lastRole = RoomRole.NONE
        lastSyncActionTime = 0L
    }

    private fun startHeartbeat() {
        if (heartbeatJob?.isActive == true) return
        heartbeatJob =
            scope.launch {
                while (heartbeatJob?.isActive == true && isInRoom.value && isHost.value) {
                    delay(8_000L.milliseconds)
                    if (PlayerState.isPlaying) {
                        val pos = PlayerState.player.currentPosition.value
                        val trackId = PlayerState.currentTrack?.id
                        client.sendPlaybackAction(PlaybackActions.PLAY, trackId = trackId, position = pos)
                    }
                }
            }
        println("[$TAG] Host heartbeat started (8s interval)")
    }

    private fun stopHeartbeat() {
        heartbeatJob?.cancel()
        heartbeatJob = null
        println("[$TAG] Host heartbeat stopped")
    }

    // Public API

    fun connect() = client.connect()

    fun disconnect() {
        cleanup()
        client.disconnect()
    }

    fun createRoom(overrideUsername: String? = null) {
        val name = overrideUsername ?: this.username.value
        if (name.isBlank()) return
        client.createRoom(name)
    }

    fun joinRoom(
        roomCode: String,
        overrideUsername: String? = null,
    ) {
        val name = overrideUsername ?: this.username.value
        if (name.isBlank()) return
        client.joinRoom(roomCode, name)
    }

    fun leaveRoom() {
        cleanup()
        client.leaveRoom()
    }

    fun approveJoin(userId: String) = client.approveJoin(userId)

    fun rejectJoin(
        userId: String,
        reason: String? = null,
    ) = client.rejectJoin(userId, reason)

    fun kickUser(
        userId: String,
        reason: String? = null,
    ) = client.kickUser(userId, reason)

    fun blockUser(username: String) {
        client.blockUser(username)
        saveBlockedUsers()
    }

    fun unblockUser(username: String) {
        client.unblockUser(username)
        saveBlockedUsers()
    }

    fun getBlockedUsernames(): Set<String> = blockedUsernames.value

    fun transferHost(newHostId: String) = client.transferHost(newHostId)

    fun requestSync() = client.requestSync()

    fun clearLogs() = client.clearLogs()

    fun suggestTrack(track: TrackInfo) = client.suggestTrack(track)

    fun approveSuggestion(suggestionId: String) = client.approveSuggestion(suggestionId)

    fun rejectSuggestion(
        suggestionId: String,
        reason: String? = null,
    ) = client.rejectSuggestion(suggestionId, reason)

    fun forceReconnect() = client.forceReconnect()

    fun close() {
        if (closed) return
        closed = true
        cleanup()
        eventCollectorJob?.cancel()
        eventCollectorJob = null
        playerObserverJob?.cancel()
        playerObserverJob = null
        client.close()
        scope.cancel()
    }

    fun getPersistedRoomCode(): String? = client.getPersistedRoomCode()

    fun getSessionAge(): Long = client.getSessionAge()

    fun sendTrackChange(track: SongItem) {
        if (!isHost.value || isSyncing) return
        sendTrackChangeInternal(track)
    }

    private fun sendTrackChangeInternal(track: SongItem) {
        if (!isHost.value) return

        val durationMs = track.duration?.times(1000) ?: 180000L

        val trackInfo =
            TrackInfo(
                id = track.id,
                title = track.title,
                artist = track.artists.joinToString(", ") { it.name },
                album = track.album?.name,
                duration = durationMs,
                thumbnail = track.thumbnail,
            )

        println("[$TAG] Sending track change")
        val playerQueue = PlayerState.queue.items.value
        val currentIndex = playerQueue.indexOfFirst { it.id == track.id }
        val upcomingQueue =
            playerQueue.drop(if (currentIndex >= 0) currentIndex + 1 else 0).map { song ->
                TrackInfo(
                    id = song.id,
                    title = song.title,
                    artist = song.artists.joinToString(", ") { it.name },
                    album = song.album?.name,
                    duration = song.duration?.times(1000) ?: 180000L,
                    thumbnail = song.thumbnail,
                )
            }
        client.sendPlaybackAction(
            PlaybackActions.CHANGE_TRACK,
            trackId = track.id,
            trackInfo = trackInfo,
            queue = upcomingQueue,
        )
    }

    /**
     * Send SEEK action to guests
     */
    fun sendSeek(positionMs: Long) {
        if (!isHost.value || !isInRoom.value || isSyncing) return
        val trackId = PlayerState.currentTrack?.id ?: return

        println("[$TAG] Sending seek")
        client.sendPlaybackAction(
            PlaybackActions.SEEK,
            trackId = trackId,
            position = positionMs,
        )
    }

    /**
     * Send queue synchronization to guests
     */
    fun sendQueueSync(
        queue: List<SongItem>,
        queueTitle: String? = null,
    ) {
        if (!isHost.value || !isInRoom.value) return

        val currentIndex = queue.indexOfFirst { it.id == PlayerState.currentTrack?.id }
        val upcomingQueue = if (currentIndex >= 0) queue.drop(currentIndex + 1) else queue
        val trackInfoList =
            upcomingQueue.map { song ->
                TrackInfo(
                    id = song.id,
                    title = song.title,
                    artist = song.artists.joinToString(", ") { it.name },
                    album = song.album?.name,
                    duration = song.duration?.times(1000) ?: 180000L,
                    thumbnail = song.thumbnail,
                )
            }

        println("[$TAG] Sending queue sync: ${trackInfoList.size} tracks")
        client.sendPlaybackAction(
            PlaybackActions.SYNC_QUEUE,
            queue = trackInfoList,
            queueTitle = queueTitle,
        )
    }

    // Settings helpers
    fun setAutoApproveJoins(enabled: Boolean) {
        autoApproveJoins.value = enabled
    }

    fun setAutoApproveSuggestions(enabled: Boolean) {
        autoApproveSuggestions.value = enabled
    }

    fun setSyncVolume(enabled: Boolean) {
        syncHostVolumeEnabled.value = enabled
    }

    fun setServerUrl(url: String) {
        val normalizedUrl =
            url
                .trim()
                .ifBlank { ListenTogetherServers.defaultServerUrl }
                .takeIf(::isAllowedListenTogetherServerUrl)
                ?: ListenTogetherServers.defaultServerUrl
        serverUrl.value = normalizedUrl
        client.setServerUrl(normalizedUrl)
    }

    fun addCustomServer(url: String) {
        val normalizedUrl = url.trim()
        if (!isValidServerUrl(normalizedUrl)) return
        if (customServerUrls.value.none { it == normalizedUrl } && ListenTogetherServers.findByUrl(normalizedUrl) == null) {
            customServerUrls.value += normalizedUrl
            saveCustomServers()
        }
        setServerUrl(normalizedUrl)
    }

    fun removeCustomServer(url: String) {
        customServerUrls.value = customServerUrls.value.filterNot { it == url }
        saveCustomServers()
        if (serverUrl.value == url) {
            setServerUrl(ListenTogetherServers.defaultServerUrl)
        }
    }

    fun isValidServerUrl(url: String): Boolean = isAllowedListenTogetherServerUrl(url.trim())

    fun setUsername(name: String) {
        username.value = name
    }

    fun setPairedRoomCode(roomCode: String) {
        pairedRoomCode.value = roomCode.filter { it.isLetterOrDigit() }.take(8).uppercase()
    }

    fun setAutoJoinPairedRoom(enabled: Boolean) {
        autoJoinPairedRoom.value = enabled
    }

    fun copyRoomCode(roomCode: String) {
        if (roomCode.isBlank()) return
        AppState.copyToClipboard(roomCode)
        println("[$TAG] Room code copied")
    }

    // Extension to convert TrackInfo to SongItem
    private fun TrackInfo.toSongItem(): SongItem =
        SongItem(
            id = id,
            title = title,
            artists = listOf(ArtistTiny(id = null, name = artist)),
            album = album?.let { AlbumTiny(id = null, name = it) },
            duration = (duration / 1000).toInt().toLong(),
            thumbnail = thumbnail,
        )
}
