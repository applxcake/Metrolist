/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.listentogether

import com.metrolist.desktop.state.PlayerState

import com.metrolist.desktop.state.AppState
import com.metrolist.shared.listentogether.network.*
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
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
import com.metrolist.shared.utils.XdgUtils
import java.io.File
import java.util.Properties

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
        private const val SYNC_DEBOUNCE_THRESHOLD_MS = 1000L
        private const val POSITION_TOLERANCE_MS = 2000L
        private const val PLAYBACK_POSITION_TOLERANCE_MS = 3000L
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

        // Latency tracking constants
        private const val LATENCY_WINDOW_SIZE = 10
        private const val MAX_LATENCY_MS = 500L
        private const val JITTER_FACTOR = 1.5 // Add 50% extra for jitter
        private const val BUFFER_TIMEOUT_MS = 15_000L
    }

    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val prefsFile: File = File(XdgUtils.getXdgConfigHome(), "metrolist/listen_together.properties").apply {
        parentFile?.mkdirs()
        if (!exists()) createNewFile()
    }
    private val prefs = Properties().apply {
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

    // Latency tracking for sync compensation
    private val latencyMeasurements = mutableListOf<Long>()
    private var estimatedLatency: Long = 100L // Default 100ms
    private var estimatedJitter: Long = 50L // Default 50ms jitter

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
    val serverUrl = MutableStateFlow(prefs.getProperty(KEY_SERVER_URL, ListenTogetherServers.defaultServerUrl))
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
        prefs.getProperty(KEY_CUSTOM_SERVERS, "")
            .split(LIST_SEPARATOR)
            .map { it.trim() }
            .filter { it.startsWith("ws://") || it.startsWith("wss://") }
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
                        println("[$TAG] Received event: $event")
                        handleEvent(event)
                    } catch (e: Exception) {
                        println("[$TAG] Error handling event: $event, error: ${e.message}")
                        e.printStackTrace()
                    }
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
                delay(500)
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
                scope.launch {
                    delay(300)
                    val position = PlayerState.player.currentPosition.value
                    client.sendPlaybackAction(PlaybackActions.PLAY, trackId = currentTrackId, position = position)
                    lastSyncedIsPlaying = true
                }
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
                println("[$TAG] Connected to server with userId: ${event.userId}")
            }

            is ListenTogetherEvent.RoomCreated -> {
                println("[$TAG] Room created: ${event.roomCode}")
                lastSyncedIsPlaying = null
                lastSyncedTrackId = null

                PlayerState.currentTrack?.let { track ->
                    sendTrackChangeInternal(track)
                    lastSyncedTrackId = track.id
                    if (PlayerState.isPlaying) {
                        scope.launch {
                            delay(300)
                            val position = PlayerState.player.currentPosition.value
                            client.sendPlaybackAction(PlaybackActions.PLAY, trackId = track.id, position = position)
                            lastSyncedIsPlaying = true
                        }
                    }
                }
                startHeartbeat()
            }

            is ListenTogetherEvent.JoinApproved -> {
                println("[$TAG] Join approved for room: ${event.roomCode}")
                applyPlaybackState(
                    currentTrack = event.state.currentTrack,
                    isPlaying = event.state.isPlaying,
                    position = event.state.position,
                    queue = event.state.queue,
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
                println("[$TAG] User joined: ${event.username}")
                if (isHost.value) {
                    PlayerState.currentTrack?.let { track ->
                        sendTrackChangeInternal(track)
                        lastSyncedTrackId = track.id
                        if (PlayerState.isPlaying) {
                            scope.launch {
                                delay(300)
                                val pos = PlayerState.player.currentPosition.value
                                client.sendPlaybackAction(PlaybackActions.PLAY, trackId = track.id, position = pos)
                            }
                        }
                    }
                    // Also sync the queue to the new user
                    val queueItems = PlayerState.queue.items.value
                    if (queueItems.isNotEmpty()) {
                        scope.launch {
                            delay(500)
                            sendQueueSync(queueItems)
                        }
                    }
                }
            }

            is ListenTogetherEvent.BufferWait -> {
                println("[$TAG] BufferWait: waiting for ${event.waitingFor.size} users")
            }

            is ListenTogetherEvent.BufferComplete -> {
                println("[$TAG] BufferComplete for track: ${event.trackId}")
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
                println("[$TAG] Kicked from room: ${event.reason}")
                cleanup()
            }

            is ListenTogetherEvent.Disconnected -> {
                println("[$TAG] Disconnected from server")
            }

            is ListenTogetherEvent.Reconnecting -> {
                println("[$TAG] Reconnecting: attempt ${event.attempt}/${event.maxAttempts}")
            }

            is ListenTogetherEvent.Reconnected -> {
                println("[$TAG] Reconnected to room: ${event.roomCode}, isHost: ${event.isHost}")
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

                        scope.launch {
                            delay(500)
                            if (PlayerState.isPlaying) {
                                val pos = PlayerState.player.currentPosition.value
                                client.sendPlaybackAction(
                                    PlaybackActions.PLAY,
                                    trackId = currentTrack.id,
                                    position = pos,
                                )
                            }
                        }
                    }
                } else {
                    applyPlaybackState(
                        currentTrack = event.state.currentTrack,
                        isPlaying = event.state.isPlaying,
                        position = event.state.position,
                        queue = event.state.queue,
                        bypassBuffer = true,
                    )
                    applyHostVolumeIfNeeded(event.state.volume)

                    scope.launch {
                        delay(1000)
                        if (isInRoom.value && !isHost.value) {
                            requestSync()
                        }
                    }
                }
            }

            is ListenTogetherEvent.UserReconnected -> {
                println("[$TAG] User reconnected: ${event.username}")
            }

            is ListenTogetherEvent.UserDisconnected -> {
                println("[$TAG] User temporarily disconnected: ${event.username}")
            }

            is ListenTogetherEvent.HostChanged -> {
                println("[$TAG] Host changed: new host is ${event.newHostName}")

                if (event.wasHost && !event.isHost) {
                    stopHeartbeat()
                } else if (!event.wasHost && event.isHost) {
                    startHeartbeat()
                    PlayerState.currentTrack?.let { track ->
                        sendTrackChangeInternal(track)
                        if (PlayerState.isPlaying) {
                            val position = PlayerState.player.currentPosition.value
                            client.sendPlaybackAction(PlaybackActions.PLAY, trackId = track.id, position = position)
                        }
                    }
                }
            }

            is ListenTogetherEvent.ConnectionError -> {
                println("[$TAG] Connection error: ${event.error}")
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

    /**
     * Calculate adjusted position with latency and jitter compensation.
     * Accounts for network delay and adds buffer for jitter.
     */
    private fun calculateAdjustedPosition(
        basePosition: Long,
        serverTime: Long?,
        receiveTime: Long = System.currentTimeMillis(),
    ): Long {
        if (serverTime == null) return basePosition

        // Calculate elapsed time since server sent the message
        val elapsed = kotlin.math.max(0L, receiveTime - serverTime)

        // Add estimated one-way latency (half of RTT) plus jitter buffer
        val latencyBuffer = (estimatedLatency / 2) + (estimatedJitter * JITTER_FACTOR).toLong()

        // Total adjustment: elapsed time + latency compensation
        return basePosition + elapsed + latencyBuffer
    }

    /**
     * Update latency estimate from a ping measurement.
     * Uses a moving average to smooth out network variations.
     */
    fun updateLatencyEstimate(rttMs: Long) {
        // Cap at max to avoid outliers skewing the average
        val cappedRtt = rttMs.coerceAtMost(MAX_LATENCY_MS * 2)

        latencyMeasurements.add(cappedRtt)

        // Keep only recent measurements
        if (latencyMeasurements.size > LATENCY_WINDOW_SIZE) {
            latencyMeasurements.removeAt(0)
        }

        // Calculate average and jitter
        if (latencyMeasurements.size >= 3) {
            val sorted = latencyMeasurements.sorted()
            // Use median for latency (more robust to outliers)
            estimatedLatency = sorted[sorted.size / 2]

            // Calculate jitter as standard deviation
            val mean = sorted.average()
            val variance = sorted.map { (it - mean) * (it - mean) }.average()
            estimatedJitter =
                kotlin.math
                    .sqrt(variance)
                    .toLong()
                    .coerceAtLeast(10L)
        }
    }

    private fun handlePlaybackSync(action: PlaybackActionPayload) {
        val now = System.currentTimeMillis()

        isSyncing = true

        try {
            when (action.action) {
                PlaybackActions.PLAY -> {
                    val basePos = action.position ?: 0L
                    val adjustedPos = calculateAdjustedPosition(basePos, action.serverTime, now)

                    if (bufferingTrackId != null) {
                        pendingSyncState =
                            (
                                pendingSyncState ?: SyncStatePayload(
                                    currentTrack = roomState.value?.currentTrack,
                                    isPlaying = true,
                                    position = adjustedPos,
                                    lastUpdate = now,
                                )
                            ).copy(
                                isPlaying = true,
                                position = adjustedPos,
                                lastUpdate = now,
                            )
                        applyPendingSyncIfReady()
                        return
                    }

                    val currentPos = PlayerState.player.currentPosition.value
                    val posDiff = kotlin.math.abs(currentPos - adjustedPos)
                    val alreadyPlaying = PlayerState.isPlaying

                    if (alreadyPlaying && posDiff < POSITION_TOLERANCE_MS && (now - lastSyncActionTime) < SYNC_DEBOUNCE_THRESHOLD_MS) {
                        return
                    }

                    if (alreadyPlaying) {
                        if (posDiff > PLAYBACK_POSITION_TOLERANCE_MS) {
                            val duration =
                                PlayerState.player.duration.value
                                    .coerceAtLeast(1)
                            PlayerState.seekToInternal(adjustedPos.toFloat() / duration)
                        }
                    } else {
                        if (posDiff > POSITION_TOLERANCE_MS) {
                            val duration =
                                PlayerState.player.duration.value
                                    .coerceAtLeast(1)
                            PlayerState.seekToInternal(adjustedPos.toFloat() / duration)
                        }
                        PlayerState.togglePlayInternal()
                    }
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
                                    lastUpdate = now,
                                )
                            ).copy(
                                isPlaying = false,
                                position = pos,
                                lastUpdate = now,
                            )
                        applyPendingSyncIfReady()
                        return
                    }

                    val currentPos = PlayerState.player.currentPosition.value
                    val posDiff = kotlin.math.abs(currentPos - pos)

                    if (PlayerState.isPlaying) {
                        PlayerState.togglePlayInternal()
                    }

                    if (posDiff > POSITION_TOLERANCE_MS) {
                        val duration =
                            PlayerState.player.duration.value
                                .coerceAtLeast(1)
                        PlayerState.seekToInternal(pos.toFloat() / duration)
                    }
                    lastSyncActionTime = now
                }

                PlaybackActions.SEEK -> {
                    val pos = action.position ?: 0L

                    // Use shorter debounce for seeks to be more responsive
                    if (now - lastSyncActionTime < 200) {
                        return
                    }

                    val currentPos = PlayerState.player.currentPosition.value
                    val posDiff = kotlin.math.abs(currentPos - pos)

                    // Always apply seek if difference is significant
                    if (posDiff > 500) { // Lower tolerance for seeks
                        val duration =
                            PlayerState.player.duration.value
                                .coerceAtLeast(1)
                        val fraction = pos.toFloat() / duration
                        PlayerState.seekToInternal(fraction)
                        lastSyncActionTime = now
                    }
                }

                PlaybackActions.CHANGE_TRACK -> {
                    action.trackInfo?.let { track ->
                        lastSyncActionTime = 0L
                        val position = action.position ?: 0L

                        val queue = action.queue
                        if (!queue.isNullOrEmpty()) {
                            applyPlaybackState(
                                currentTrack = track,
                                isPlaying = false,
                                position = position,
                                queue = action.queue,
                                queueTitle = action.queueTitle,
                            )
                        } else {
                            bufferingTrackId = track.id
                            syncToTrack(track, false, position)
                        }
                    }
                }

                PlaybackActions.SKIP_NEXT -> {
                    PlayerState.skipNext()
                }

                PlaybackActions.SKIP_PREV -> {
                    PlayerState.skipPrevious()
                }

                PlaybackActions.QUEUE_ADD -> {
                    action.trackInfo?.let { track ->
                        scope.launch(Dispatchers.IO) {
                            val song = track.toSongItem()
                            withContext(Dispatchers.Main) {
                                PlayerState.playNext(song)
                            }
                        }
                    }
                }

                PlaybackActions.QUEUE_REMOVE -> {
                    // Queue management not fully implemented in desktop app yet
                }

                PlaybackActions.QUEUE_CLEAR -> {
                    // Queue management not fully implemented in desktop app yet
                }

                PlaybackActions.SET_VOLUME -> {
                    applyHostVolumeIfNeeded(action.volume)
                }

                PlaybackActions.SYNC_QUEUE -> {
                    action.queue?.let { queueList ->
                        if (queueList.isNotEmpty()) {
                            // Just update the queue without changing playback state
                            scope.launch(Dispatchers.IO) {
                                val queueSongs = queueList.map { it.toSongItem() }
                                withContext(Dispatchers.Main) {
                                    // Find current track index in the new queue
                                    val currentTrackId = PlayerState.currentTrack?.id
                                    val currentIndex =
                                        if (currentTrackId != null) {
                                            queueList.indexOfFirst { it.id == currentTrackId }
                                        } else {
                                            0
                                        }
                                    val indexToUse = if (currentIndex >= 0) currentIndex else 0
                                    PlayerState.replaceQueue(queueSongs, indexToUse)
                                }
                            }
                        }
                    }
                }
            }
        } finally {
            scope.launch {
                delay(200)
                isSyncing = false
            }
        }
    }

    private fun handleSyncState(state: SyncStatePayload) {
        applyPlaybackState(
            currentTrack = state.currentTrack,
            isPlaying = state.isPlaying,
            position = state.position,
            queue = state.queue,
            bypassBuffer = true,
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
    ) {
        if (currentTrack == null) {
            return
        }

        activeSyncJob?.cancel()
        bufferingTrackId = currentTrack.id
        val generation = ++currentTrackGeneration
        isSyncing = true

        activeSyncJob = scope.launch {
            if (currentTrackGeneration != generation) return@launch

            val song = currentTrack.toSongItem()
            val queueSongs = queue?.map { it.toSongItem() }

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
                if (!loaded || currentTrackGeneration != generation) {
                    recoverFromBufferFailure(currentTrack.id)
                    return@launch
                }

                if (bypassBuffer) {
                    delay(500)
                    val duration =
                        PlayerState.player.duration.value
                            .coerceAtLeast(1)
                    PlayerState.seekToInternal(position.toFloat() / duration)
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
                            lastUpdate = System.currentTimeMillis(),
                        )
                    applyPendingSyncIfReady()
                    client.sendBufferReady(currentTrack.id)
                    startBufferTimeout(currentTrack.id)
                }
            } catch (e: Exception) {
                println("[$TAG] Error applying playback state: ${e.message}")
                e.printStackTrace()
            } finally {
                delay(200)
                isSyncing = false
            }
        }
    }

    private fun syncToTrack(
        track: TrackInfo,
        shouldPlay: Boolean,
        position: Long,
    ) {
        bufferingTrackId = track.id
        isSyncing = true
        val generation = currentTrackGeneration

        activeSyncJob?.cancel()
        activeSyncJob =
            scope.launch(Dispatchers.IO) {
                if (currentTrackGeneration != generation) return@launch

                val song = track.toSongItem()

                withContext(Dispatchers.Main) {
                    if (currentTrackGeneration != generation) return@withContext

                    try {
                        val loaded = PlayerState.playTrackInternalSuspend(song)
                        if (!loaded || currentTrackGeneration != generation) {
                            recoverFromBufferFailure(track.id)
                            return@withContext
                        }
                        PlayerState.player.pause()

                        pendingSyncState =
                            SyncStatePayload(
                                currentTrack = track,
                                isPlaying = shouldPlay,
                                position = position,
                                lastUpdate = System.currentTimeMillis(),
                            )
                        applyPendingSyncIfReady()
                        client.sendBufferReady(track.id)
                        startBufferTimeout(track.id)

                        delay(100)
                        isSyncing = false
                    } catch (e: Exception) {
                        println("[$TAG] Error syncing to track: ${e.message}")
                        e.printStackTrace()
                        isSyncing = false
                    }
                }
            }
    }

    private fun applyPendingSyncIfReady() {
        val pending = pendingSyncState ?: return
        val pendingTrackId = pending.currentTrack?.id ?: bufferingTrackId ?: return
        val completeForTrack = bufferCompleteReceivedForTrack

        if (completeForTrack != pendingTrackId) return

        println(
            "[$TAG] Applying pending sync: track=$pendingTrackId, pos=${pending.position}, play=${pending.isPlaying}",
        )
        isSyncing = true

        val targetPos = pending.position
        val currentPos = PlayerState.player.currentPosition.value
        val posDiff = kotlin.math.abs(currentPos - targetPos)
        val willPlay = pending.isPlaying

        val tolerance = if (willPlay && PlayerState.isPlaying) PLAYBACK_POSITION_TOLERANCE_MS else POSITION_TOLERANCE_MS

        if (posDiff > tolerance) {
            val duration =
                PlayerState.player.duration.value
                    .coerceAtLeast(1)
            PlayerState.seekToInternal(targetPos.toFloat() / duration)
        }

        if (willPlay && !PlayerState.isPlaying) {
            PlayerState.togglePlayInternal()
        } else if (!willPlay && PlayerState.isPlaying) {
            PlayerState.togglePlayInternal()
        }

        scope.launch {
            delay(200)
            isSyncing = false
        }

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
                delay(BUFFER_TIMEOUT_MS)
                if (bufferingTrackId == trackId) {
                    println("[$TAG] Buffering timed out for track: $trackId; requesting recovery sync")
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

    private fun applyHostVolumeIfNeeded(volume: Float?) {
        if (!syncHostVolumeEnabled.value || isHost.value || !isInRoom.value) return
        val target = volume?.coerceIn(0f, 1f) ?: return
        PlayerState.player.setVolume((target * 100).toInt())
    }

    private fun cleanup() {
        stopHeartbeat()
        lastSyncedIsPlaying = null
        lastSyncedTrackId = null
        bufferingTrackId = null
        pendingSyncState = null
        activeSyncJob?.cancel()
        activeSyncJob = null
        bufferTimeoutJob?.cancel()
        bufferTimeoutJob = null
        isSyncing = false
        bufferCompleteReceivedForTrack = null
        lastRole = RoomRole.NONE
        lastSyncActionTime = 0L
        ++currentTrackGeneration
    }

    private fun startHeartbeat() {
        if (heartbeatJob?.isActive == true) return
        heartbeatJob =
            scope.launch {
                while (heartbeatJob?.isActive == true && isInRoom.value && isHost.value) {
                    delay(15000L)
                    if (PlayerState.isPlaying) {
                        val pos = PlayerState.player.currentPosition.value
                        val trackId = PlayerState.currentTrack?.id
                        client.sendPlaybackAction(PlaybackActions.PLAY, trackId = trackId, position = pos)
                    }
                }
            }
        println("[$TAG] Host heartbeat started (15s interval)")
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

        println("[$TAG] Sending track change: ${trackInfo.title}")
        client.sendPlaybackAction(
            PlaybackActions.CHANGE_TRACK,
            trackId = track.id,
            trackInfo = trackInfo,
        )
    }

    /**
     * Send SEEK action to guests
     */
    fun sendSeek(positionMs: Long) {
        if (!isHost.value || !isInRoom.value || isSyncing) return
        val trackId = PlayerState.currentTrack?.id ?: return

        println("[$TAG] Sending seek: $positionMs")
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

        val trackInfoList =
            queue.map { song ->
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
        val normalizedUrl = url.trim().ifBlank { ListenTogetherServers.defaultServerUrl }
        serverUrl.value = normalizedUrl
        client.setServerUrl(normalizedUrl)
    }

    fun addCustomServer(url: String) {
        val normalizedUrl = url.trim()
        if (!isValidServerUrl(normalizedUrl)) return
        if (customServerUrls.value.none { it == normalizedUrl } && ListenTogetherServers.findByUrl(normalizedUrl) == null) {
            customServerUrls.value = customServerUrls.value + normalizedUrl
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

    fun isValidServerUrl(url: String): Boolean {
        val normalizedUrl = url.trim()
        return normalizedUrl.startsWith("ws://") || normalizedUrl.startsWith("wss://")
    }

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
        println("[$TAG] Room code copied: $roomCode")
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
