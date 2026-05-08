package com.metrolist.music.playback

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import android.database.SQLException
import android.os.Binder
import android.os.IBinder
import android.os.SystemClock
import android.widget.Toast
import androidx.core.net.toUri
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.MoreExecutors
import com.metrolist.android.MainActivity
import com.metrolist.music.constants.AudioQualityKey
import com.metrolist.music.constants.AutoLoadMoreKey
import com.metrolist.music.constants.DisableLoadMoreWhenRepeatAllKey
import com.metrolist.music.constants.EnableDiscordRPCKey
import com.metrolist.music.constants.HistoryDuration
import com.metrolist.music.constants.PauseListenHistoryKey
import com.metrolist.music.constants.SimilarContent
import com.metrolist.music.constants.SyncHistoryToYouTubeKey
import com.metrolist.music.discord.DiscordGatewayClient
import com.metrolist.music.discord.DiscordPresenceMapper
import com.metrolist.music.discord.DiscordTokenManager
import com.metrolist.music.utils.dataStore
import com.metrolist.music.utils.get
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.youtube.extraction.models.toContentHints
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.metrolist.shared.youtube.playback.StreamResolveException
import com.metrolist.shared.youtube.playback.StreamResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import org.koin.android.ext.android.inject
import org.koin.core.component.KoinComponent
import timber.log.Timber
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import kotlin.time.Clock

@UnstableApi
class MusicService :
    MediaSessionService(),
    KoinComponent {
    companion object {
        private const val TAG = "MusicService"
        const val ACTION_PLAY = "action_play"
        const val ACTION_PAUSE = "action_pause"
        const val ACTION_NEXT = "action_next"
        const val ACTION_PREVIOUS = "action_previous"
    }

    private val binder = MusicBinder()
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val discordScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val streamResolver: StreamResolver by inject()
    private val database: MusicDatabase by inject()

    lateinit var player: ExoMusicPlayer
        private set
    private var mediaSession: MediaSession? = null
    private var mediaController: MediaController? = null

    private var discordClient: DiscordGatewayClient? = null
    private var discordTokenManager: DiscordTokenManager? = null
    private var pauseToleranceJob: Job? = null
    private var discordUpdateJob: Job? = null
    private var discordPreferenceJob: Job? = null
    private var discordPresenceObserverJob: Job? = null
    private var queuePopulationJob: Job? = null
    private var recommendationBootstrapJob: Job? = null
    private var recommendationPrefetchJob: Job? = null
    private val PAUSE_TOLERANCE_MS = 30_000L

    private val queuedSongIds = linkedSetOf<String>()
    private var recommendationPool: List<SongItem> = emptyList()
    private var recommendationCursor = 0
    private var recommendationSeedSongId: String? = null
    private var queueSessionId = 0L
    private var isPopulatingInitialQueue = false
    private var queueLoadingCount = 0
    private var playbackListenerAttached = false

    private var playbackHistoryJob: Job? = null

    private val _isQueueLoading = MutableStateFlow(false)
    val isQueueLoading: StateFlow<Boolean> = _isQueueLoading.asStateFlow()

    private val _queueTitle = MutableStateFlow<String?>(null)
    val queueTitle: StateFlow<String?> = _queueTitle.asStateFlow()

    // Playback event tracking
    private var currentPlaybackSongId: String? = null
    private var playbackStartTimeMs: Long = 0L
    private var accumulatedPlayTimeMs: Long = 0L
    private var isCurrentlyPlaying: Boolean = false
    private var hasRecordedPlaybackEvent: Boolean = false

    private val HISTORY_RECORD_INTERVAL_MS = 5_000L

    private data class PlaybackFetchResult(
        val resource: PlaybackResource? = null,
        val errorReason: String? = null,
    )

    private data class QueueSeedResult(
        val mediaItem: MediaItem,
        val song: SongItem,
        val originalIndex: Int,
    )

    inner class MusicBinder : Binder() {
        fun getService(): MusicService = this@MusicService
    }

    override fun onBind(intent: Intent): IBinder? =
        if (intent.getBooleanExtra("internal_bind", false)) {
            binder
        } else {
            super.onBind(intent)
        }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onCreate() {
        super.onCreate()
        Timber.tag(TAG).d("onCreate service init start")
        player = ExoMusicPlayer()
        player.initialize(this)
        player.onStreamExpired = { failure ->
            serviceScope.launch {
                try {
                    val song = player.currentSong.value ?: return@launch
                    val refreshStart = SystemClock.elapsedRealtime()
                    streamResolver.reportPlaybackFailure(
                        videoId = failure.videoId,
                        clientName = failure.clientName,
                        responseCode = failure.responseCode,
                    )
                    Timber.tag(TAG).w(
                        "stream expired, refreshing videoId=%s songId=%s client=%s profile=%s host=%s httpCode=%d",
                        failure.videoId,
                        song.id,
                        failure.clientName ?: "unknown",
                        failure.profileId ?: "unknown",
                        failure.urlHost ?: "unknown",
                        failure.responseCode,
                    )
                    val resource = streamResolver.refresh(failure.videoId, song.toContentHints(), resolveAudioQuality())
                    val currentPos = player.currentPosition.value
                    Timber.tag(TAG).d(
                        "refresh success videoId=%s elapsed=%dms resumePosition=%d nextClient=%s nextProfile=%s",
                        failure.videoId,
                        SystemClock.elapsedRealtime() - refreshStart,
                        currentPos,
                        resource.clientName,
                        resource.profileId,
                    )
                    player.play(song, resource, currentPos)
                } catch (e: Exception) {
                    Timber.tag(TAG).e(e, "refresh failed videoId=%s", failure.videoId)
                    Timber
                        .tag("MusicService")
                        .e(e, "Failed to refresh stream for ${failure.videoId}")
                    showPlaybackErrorToast(reasonFromThrowable(e))
                }
            }
        }
        attachPlaybackListener()
        setupMediaSession()

        val sessionToken = SessionToken(this, ComponentName(this, MusicService::class.java))
        val controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture.addListener(
            {
                mediaController = controllerFuture.get()
            },
            MoreExecutors.directExecutor(),
        )

        initializeDiscord()
        Timber.tag(TAG).d("onCreate service init complete")
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_PLAY -> player.resume()
            ACTION_PAUSE -> player.pause()
            ACTION_NEXT -> player.skipToNext()
            ACTION_PREVIOUS -> player.skipToPrevious()
        }
        return START_NOT_STICKY
    }

    private fun setupMediaSession() {
        val exoPlayer = player.exoPlayerInstance ?: return

        val sessionActivityPendingIntent =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        mediaSession =
            MediaSession
                .Builder(this, exoPlayer)
                .setSessionActivity(sessionActivityPendingIntent)
                .setCallback(
                    object : MediaSession.Callback {
                    },
                ).build()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!player.isPlaying.value) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun startDiscordPresenceObserver() {
        discordPresenceObserverJob?.cancel()
        discordPresenceObserverJob =
            discordScope.launch {
                combine(
                    player.currentSong.filterNotNull(),
                    player.isPlaying,
                    player.duration,
                ) { song, isPlaying, duration ->
                    Triple(song, isPlaying, duration)
                }.distinctUntilChanged().collectLatest { (song, isPlaying, duration) ->
                    if (!isPlaying) {
                        pauseToleranceJob?.cancel()
                        sendPresenceUpdate(song, duration, paused = true)
                        pauseToleranceJob =
                            discordScope.launch {
                                delay(PAUSE_TOLERANCE_MS)
                                discordClient?.clearPresence()
                            }
                    } else {
                        pauseToleranceJob?.cancel()
                        sendPresenceUpdate(song, duration, paused = false)
                    }
                }
            }
    }

    private fun sendPresenceUpdate(
        song: SongItem,
        duration: Long,
        paused: Boolean,
    ) {
        val client = discordClient ?: return

        discordUpdateJob?.cancel()
        discordUpdateJob =
            discordScope.launch {
                try {
                    val currentPosition = player.currentPosition.value
                    Timber
                        .tag("DiscordRPC")
                        .d(
                            "Updating presence: ${song.title} by ${song.artists.joinToString(
                                ", ",
                            ) { it.name }} (paused=$paused, pos=${currentPosition}ms, dur=${duration}ms)",
                        )

                    val activity =
                        DiscordPresenceMapper.mapToActivity(
                            song = song,
                            currentPositionMs = currentPosition,
                            durationMs = duration,
                            paused = paused,
                        )
                    client.updatePresence(activity)
                } catch (e: Exception) {
                    Timber.tag("DiscordRPC").e(e, "Failed to update presence")
                }
            }
    }

    private fun startDiscordPreferenceWatcher() {
        discordPreferenceJob?.cancel()
        discordPreferenceJob =
            discordScope.launch {
                dataStore.data
                    .filterNotNull()
                    .map { it[EnableDiscordRPCKey] ?: false }
                    .distinctUntilChanged()
                    .collectLatest { enabled ->
                        if (enabled && discordClient == null) {
                            waitForTokenAndConnect()
                        } else if (!enabled) {
                            disconnectDiscordClient()
                        }
                    }
            }
    }

    private suspend fun waitForTokenAndConnect() {
        val tokenManager = DiscordTokenManager(this@MusicService)
        var waitedMs = 0L
        val maxWaitMs = 5 * 60 * 1000L
        while (discordClient == null && waitedMs < maxWaitMs) {
            if (tokenManager.hasToken()) {
                connectDiscordClient()
                return
            }
            delay(2000)
            waitedMs += 2000
        }
    }

    private suspend fun connectDiscordClient() {
        if (discordClient != null) return

        try {
            val tokenManager = DiscordTokenManager(this@MusicService)
            if (!tokenManager.hasToken()) return

            val client = DiscordGatewayClient(this@MusicService, tokenManager)
            client.registerNetworkCallback()
            client.connect()
            Timber.tag("DiscordRPC").d("Discord client connected")

            discordTokenManager = tokenManager
            discordClient = client

            startDiscordPresenceObserver()

            player.currentSong.value?.let { song ->
                if (player.isPlaying.value) {
                    sendPresenceUpdate(song, player.duration.value, paused = false)
                }
            }
        } catch (e: Exception) {
            Timber.tag("DiscordRPC").e(e, "Failed to connect Discord client")
            discordClient = null
            discordTokenManager = null
            scheduleReconnect()
        }
    }

    private fun scheduleReconnect() {
        discordScope.launch {
            delay(10_000)
            if (discordClient == null && (dataStore[EnableDiscordRPCKey] ?: false)) {
                connectDiscordClient()
            }
        }
    }

    private fun disconnectDiscordClient() {
        pauseToleranceJob?.cancel()
        discordUpdateJob?.cancel()
        discordPresenceObserverJob?.cancel()
        val client = discordClient
        if (client != null) {
            client.clearPresence()
            client.disconnect()
            discordClient = null
        }
        discordTokenManager = null
        Timber.tag("DiscordRPC").d("Discord client disconnected")
    }

    private fun initializeDiscord() {
        discordScope.launch {
            try {
                val enabled = dataStore[EnableDiscordRPCKey] ?: false
                if (enabled) {
                    val tokenManager = DiscordTokenManager(this@MusicService)
                    if (tokenManager.hasToken()) {
                        discordTokenManager = tokenManager
                        val client = DiscordGatewayClient(this@MusicService, tokenManager)
                        client.registerNetworkCallback()
                        client.connect()
                        discordClient = client
                        Timber.tag("DiscordRPC").d("Discord client initialized and connected")
                        startDiscordPresenceObserver()
                    }
                }
            } catch (e: Exception) {
                Timber.tag("DiscordRPC").e(e, "Failed to initialize Discord")
            }
            startDiscordPreferenceWatcher()
        }
    }

    private fun cleanupDiscord() {
        pauseToleranceJob?.cancel()
        discordUpdateJob?.cancel()
        discordPreferenceJob?.cancel()
        discordPresenceObserverJob?.cancel()
        try {
            discordClient?.disconnect()
        } catch (_: Exception) {
        }
        discordClient = null
        discordTokenManager?.cleanup()
        discordTokenManager = null
    }

    override fun onDestroy() {
        super.onDestroy()
        recordPlaybackEvent()
        queuePopulationJob?.cancel()
        recommendationBootstrapJob?.cancel()
        recommendationPrefetchJob?.cancel()
        queuedSongIds.clear()
        recommendationPool = emptyList()
        recommendationCursor = 0
        recommendationSeedSongId = null
        playbackListenerAttached = false
        queueLoadingCount = 0
        _isQueueLoading.value = false
        _queueTitle.value = null
        cleanupDiscord()
        discordScope.cancel()
        serviceScope.cancel()
        mediaController?.release()
        mediaController = null
        mediaSession?.release()
        mediaSession = null
        player.release()
    }

    fun playSong(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        val sessionId = resetQueueSession(seedSongId = song.id, queueTitle = null)
        registerQueuedSong(song.id)
        Timber.tag(TAG).d(
            "playSong direct resource songId=%s title=%s hasHeaders=%s",
            song.id,
            song.title,
            resource.headers.isNotEmpty(),
        )
        player.play(song, resource)
        bootstrapRecommendationsForSession(
            sessionId = sessionId,
            seedSongId = song.id,
            reason = "playSong(resource)",
        )
    }

    fun playSong(
        song: SongItem,
        url: String,
    ) {
        val sessionId = resetQueueSession(seedSongId = song.id, queueTitle = null)
        if (url.isBlank()) {
            Timber.tag(TAG).d("playSong blank URL, resolving resource songId=%s", song.id)
            serviceScope.launch {
                val result = withQueueLoading { fetchPlaybackResource(song) }
                if (result.resource != null) {
                    if (sessionId != queueSessionId) return@launch
                    player.play(song, result.resource)
                    registerQueuedSong(song.id)
                    bootstrapRecommendationsForSession(
                        sessionId = sessionId,
                        seedSongId = song.id,
                        reason = "playSong(resolve)",
                    )
                } else {
                    Timber.tag(TAG).w("playSong resolve failed songId=%s", song.id)
                    showPlaybackErrorToast(result.errorReason ?: "Unable to play this track.")
                }
            }
        } else {
            // Legacy path: wrap plain URL into a minimal PlaybackResource
            Timber.tag(TAG).d("playSong legacy URL path songId=%s", song.id)
            player.play(
                song,
                PlaybackResource(
                    videoId = song.id,
                    url = url,
                    headers = emptyMap(),
                    loudnessDb = null,
                    expiresAt = null,
                ),
            )
            registerQueuedSong(song.id)
            bootstrapRecommendationsForSession(
                sessionId = sessionId,
                seedSongId = song.id,
                reason = "playSong(legacyUrl)",
            )
        }
    }

    fun playQueue(
        songs: List<SongItem>,
        startIndex: Int = 0,
        queueTitle: String? = null,
    ) {
        Timber.tag(TAG).d("playQueue start size=%d startIndex=%d", songs.size, startIndex)
        val sessionId = resetQueueSession(queueTitle = queueTitle)
        serviceScope.launch {
            val queueStart = SystemClock.elapsedRealtime()
            val seed = withQueueLoading { resolveQueueSeed(songs, startIndex) }

            if (seed == null) {
                Timber.tag(TAG).w("playQueue failed: no playable items")
                showPlaybackErrorToast("Unable to play this queue: no playable tracks were found.")
                return@launch
            }
            if (sessionId != queueSessionId) return@launch

            recommendationSeedSongId = seed.song.id
            registerQueuedSong(seed.song.id)
            player.playQueueItems(listOf(seed.mediaItem), listOf(seed.song), 0)

            val seedResolveElapsed = SystemClock.elapsedRealtime() - queueStart
            Timber.tag(TAG).d(
                "playQueue seededPlayback songId=%s originalIndex=%d seedResolveMs=%d totalQueue=%d",
                seed.song.id,
                seed.originalIndex,
                seedResolveElapsed,
                songs.size,
            )

            queuePopulationJob?.cancel()
            queuePopulationJob =
                serviceScope.launch {
                    withQueueLoading {
                        isPopulatingInitialQueue = true
                        try {
                            appendRemainingQueueItems(
                                songs = songs,
                                seedOriginalIndex = seed.originalIndex,
                                queueStartTimeMs = queueStart,
                                sessionId = sessionId,
                            )
                        } finally {
                            isPopulatingInitialQueue = false
                        }
                    }
                    maybeRequestQueuePrefetch(
                        sessionId = sessionId,
                        reason = "playQueue-initial-population",
                    )
                }

            bootstrapRecommendationsForSession(
                sessionId = sessionId,
                seedSongId = seed.song.id,
                reason = "playQueue",
            )
        }
    }

    private suspend fun fetchPlaybackResource(song: SongItem): PlaybackFetchResult = fetchPlaybackResource(song.id, song.toContentHints())

    private suspend fun resolveQueueSeed(
        songs: List<SongItem>,
        startIndex: Int,
    ): QueueSeedResult? {
        if (songs.isEmpty()) return null

        val boundedStartIndex = startIndex.coerceIn(0, songs.lastIndex)
        val probeOrder = mutableListOf<Int>()
        probeOrder.add(boundedStartIndex)
        for (offset in 1 until songs.size) {
            probeOrder.add((boundedStartIndex + offset) % songs.size)
        }

        for (index in probeOrder) {
            val song = songs[index]
            val result = fetchPlaybackResource(song)
            val resource = result.resource
            if (resource != null) {
                return QueueSeedResult(
                    mediaItem = buildStreamMediaItem(song, resource),
                    song = song,
                    originalIndex = index,
                )
            }
            Timber.tag(TAG).w(
                "playQueue seed skip songId=%s reason=%s",
                song.id,
                result.errorReason ?: "unknown",
            )
        }

        return null
    }

    private suspend fun appendRemainingQueueItems(
        songs: List<SongItem>,
        seedOriginalIndex: Int,
        queueStartTimeMs: Long,
        sessionId: Long,
    ) {
        if (sessionId != queueSessionId) return
        if (songs.size <= 1) {
            Timber.tag(TAG).d(
                "playQueue append complete appended=%d/%d elapsed=%dms",
                0,
                songs.size,
                SystemClock.elapsedRealtime() - queueStartTimeMs,
            )
            return
        }

        var appendedCount = 0
        for (offset in 1 until songs.size) {
            if (sessionId != queueSessionId) return
            val index = (seedOriginalIndex + offset) % songs.size
            val song = songs[index]
            val result = fetchPlaybackResource(song)
            val resource = result.resource
            if (resource != null) {
                player.addToQueue(
                    item = buildStreamMediaItem(song, resource),
                    song = song,
                )
                registerQueuedSong(song.id)
                appendedCount += 1
            } else {
                Timber.tag(TAG).w(
                    "playQueue append skip songId=%s reason=%s",
                    song.id,
                    result.errorReason ?: "unknown",
                )
            }
        }

        Timber.tag(TAG).d(
            "playQueue append complete appended=%d/%d elapsed=%dms",
            appendedCount,
            songs.size,
            SystemClock.elapsedRealtime() - queueStartTimeMs,
        )
    }

    private fun attachPlaybackListener() {
        if (playbackListenerAttached) return
        val exoPlayer = player.exoPlayerInstance ?: return

        playbackListenerAttached = true
        var lastReadyMediaId: String? = null

        exoPlayer.addListener(
            object : Player.Listener {
                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int,
                ) {
                    // Record playback for the previous song before switching
                    recordPlaybackEvent()
                    resetPlaybackTracking(mediaItem?.mediaId)
                    triggerQueuePrefetch(reason = "mediaTransition:$reason")
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState != Player.STATE_READY) return

                    val mediaId = exoPlayer.currentMediaItem?.mediaId ?: return
                    if (mediaId == lastReadyMediaId) return

                    lastReadyMediaId = mediaId
                    triggerQueuePrefetch(reason = "playbackReady")
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (isPlaying) {
                        // Playback resumed
                        if (!isCurrentlyPlaying) {
                            isCurrentlyPlaying = true
                            playbackStartTimeMs = SystemClock.elapsedRealtime()
                            startPlaybackHistoryMonitor()
                        }
                    } else {
                        // Playback paused or stopped
                        if (isCurrentlyPlaying) {
                            val elapsed = SystemClock.elapsedRealtime() - playbackStartTimeMs
                            accumulatedPlayTimeMs += elapsed.coerceAtLeast(0L)
                            isCurrentlyPlaying = false
                            stopPlaybackHistoryMonitor()
                        }
                    }
                }
            },
        )
    }

    private fun resetPlaybackTracking(songId: String?) {
        currentPlaybackSongId = songId
        playbackStartTimeMs = 0L
        accumulatedPlayTimeMs = 0L
        isCurrentlyPlaying = false
        hasRecordedPlaybackEvent = false
        stopPlaybackHistoryMonitor()
    }

    private fun recordPlaybackEvent() {
        val songId = currentPlaybackSongId ?: return

        // Add any ongoing playback time
        var totalPlayTime = accumulatedPlayTimeMs
        if (isCurrentlyPlaying) {
            val elapsed = SystemClock.elapsedRealtime() - playbackStartTimeMs
            totalPlayTime += elapsed.coerceAtLeast(0L)
        }

        if (totalPlayTime <= 0L) return

        val historyDurationMs = dataStore[HistoryDuration]?.times(1000f) ?: 30000f
        if (totalPlayTime < historyDurationMs) return

        val pauseHistory = dataStore[PauseListenHistoryKey] ?: false
        if (pauseHistory) return

        val syncToYouTube = dataStore[SyncHistoryToYouTubeKey] ?: false

        serviceScope.launch(Dispatchers.IO) {
            try {
                database.dao().incrementTotalPlayTime(songId, totalPlayTime)
                database.dao().insert(
                    Event(
                        songId = songId,
                        timestamp = Clock.System.now().toLocalDateTime(TimeZone.UTC),
                        playTime = totalPlayTime,
                    ),
                )
                Timber.tag(TAG).d("Recorded playback event songId=%s playTime=%dms", songId, totalPlayTime)
            } catch (_: SQLException) {
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to record local playback event for songId=%s", songId)
            }

            if (syncToYouTube) {
                try {
                    val trackingUrl =
                        player.currentPlaybackResource?.playbackTrackingUrl
                            ?: GlobalYouTubeRepository.instance.getPlaybackTrackingUrl(songId)
                    if (!trackingUrl.isNullOrBlank()) {
                        GlobalYouTubeRepository.instance.registerPlayback(trackingUrl)
                        Timber.tag(TAG).d("Synced playback to YouTube history songId=%s", songId)
                    } else {
                        Timber.tag(TAG).w("No playback tracking URL available for songId=%s", songId)
                    }
                } catch (e: Exception) {
                    Timber.tag(TAG).e(e, "Failed to sync playback to YouTube history songId=%s", songId)
                }
            }
        }
        hasRecordedPlaybackEvent = true
    }

    private fun startPlaybackHistoryMonitor() {
        if (playbackHistoryJob?.isActive == true) return
        playbackHistoryJob =
            serviceScope.launch {
                while (isActive) {
                    if (isCurrentlyPlaying && !hasRecordedPlaybackEvent) {
                        recordPlaybackEvent()
                    }
                    delay(HISTORY_RECORD_INTERVAL_MS)
                }
            }
    }

    private fun stopPlaybackHistoryMonitor() {
        playbackHistoryJob?.cancel()
        playbackHistoryJob = null
    }

    private suspend fun resolveAudioQuality(): com.metrolist.shared.youtube.playback.AudioQuality =
        try {
            com.metrolist.shared.youtube.playback.AudioQuality.valueOf(
                dataStore.data.first()[AudioQualityKey] ?: "AUTO",
            )
        } catch (_: Exception) {
            com.metrolist.shared.youtube.playback.AudioQuality.AUTO
        }

    private fun triggerQueuePrefetch(reason: String) {
        val sessionId = queueSessionId
        if (sessionId <= 0L) return
        if (recommendationPrefetchJob?.isActive == true) return

        recommendationPrefetchJob =
            serviceScope.launch {
                maybeRequestQueuePrefetch(
                    sessionId = sessionId,
                    reason = reason,
                )
            }
    }

    private fun resetQueueSession(
        seedSongId: String? = null,
        queueTitle: String? = null,
    ): Long {
        queuePopulationJob?.cancel()
        recommendationBootstrapJob?.cancel()
        recommendationPrefetchJob?.cancel()

        queueSessionId += 1
        recommendationSeedSongId = seedSongId
        recommendationPool = emptyList()
        recommendationCursor = 0
        isPopulatingInitialQueue = false
        queuedSongIds.clear()
        queueLoadingCount = 0
        _isQueueLoading.value = false
        _queueTitle.value = queueTitle

        return queueSessionId
    }

    private fun registerQueuedSong(songId: String?) {
        if (songId.isNullOrBlank()) return
        queuedSongIds.add(songId)
    }

    private suspend fun <T> withQueueLoading(block: suspend () -> T): T {
        queueLoadingCount += 1
        _isQueueLoading.value = true
        return try {
            block()
        } finally {
            queueLoadingCount = (queueLoadingCount - 1).coerceAtLeast(0)
            _isQueueLoading.value = queueLoadingCount > 0
        }
    }

    private fun bootstrapRecommendationsForSession(
        sessionId: Long,
        seedSongId: String,
        reason: String,
    ) {
        recommendationBootstrapJob?.cancel()
        recommendationBootstrapJob =
            serviceScope.launch {
                if (!isSimilarContentEnabled()) {
                    Timber.tag(TAG).d("recommendation bootstrap skipped: similar content disabled")
                    return@launch
                }

                val radioSongs =
                    withQueueLoading {
                        withContext(Dispatchers.IO) {
                            GlobalYouTubeRepository.instance.startRadio(seedSongId)
                        }
                    }
                if (sessionId != queueSessionId) return@launch

                recommendationSeedSongId = seedSongId
                recommendationPool =
                    radioSongs
                        .asSequence()
                        .filter { it.id.isNotBlank() }
                        .filterNot { queuedSongIds.contains(it.id) }
                        .distinctBy { it.id }
                        .toList()
                recommendationCursor = 0

                Timber.tag(TAG).d(
                    "recommendation bootstrap complete seedSongId=%s size=%d reason=%s",
                    seedSongId,
                    recommendationPool.size,
                    reason,
                )

                maybeRequestQueuePrefetch(
                    sessionId = sessionId,
                    reason = "bootstrap:$reason",
                )
            }
    }

    private suspend fun maybeRequestQueuePrefetch(
        sessionId: Long,
        reason: String,
    ) {
        if (sessionId != queueSessionId) return

        val exoPlayer = player.exoPlayerInstance ?: return
        if (!shouldAutoLoadMore(exoPlayer)) return
        if (isPopulatingInitialQueue) return
        if (exoPlayer.mediaItemCount <= 0) return

        val currentIndex = exoPlayer.currentMediaItemIndex.coerceAtLeast(0)
        val remainingItems = (exoPlayer.mediaItemCount - currentIndex - 1).coerceAtLeast(0)
        if (remainingItems > 1) return

        var candidates = takeRecommendationCandidates(limit = 4)
        if (candidates.isEmpty()) {
            val reloaded = reloadRecommendations(sessionId)
            if (!reloaded) return
            candidates = takeRecommendationCandidates(limit = 4)
        }
        if (candidates.isEmpty()) return

        appendRecommendedSongs(
            sessionId = sessionId,
            candidates = candidates,
            reason = reason,
        )
    }

    private fun takeRecommendationCandidates(limit: Int): List<SongItem> {
        if (limit <= 0) return emptyList()

        val result = mutableListOf<SongItem>()
        while (result.size < limit && recommendationCursor < recommendationPool.size) {
            val candidate = recommendationPool[recommendationCursor]
            recommendationCursor += 1

            if (candidate.id.isBlank() || queuedSongIds.contains(candidate.id)) continue
            result += candidate
        }
        return result
    }

    private suspend fun reloadRecommendations(sessionId: Long): Boolean {
        if (sessionId != queueSessionId) return false
        if (!isSimilarContentEnabled()) return false

        val seedSongId = player.currentSong.value?.id ?: recommendationSeedSongId ?: return false

        val radioSongs =
            withQueueLoading {
                withContext(Dispatchers.IO) {
                    GlobalYouTubeRepository.instance.startRadio(seedSongId)
                }
            }
        if (sessionId != queueSessionId) return false

        recommendationSeedSongId = seedSongId
        recommendationPool =
            radioSongs
                .asSequence()
                .filter { it.id.isNotBlank() }
                .filterNot { queuedSongIds.contains(it.id) }
                .distinctBy { it.id }
                .toList()
        recommendationCursor = 0

        Timber.tag(TAG).d(
            "recommendation reload seedSongId=%s size=%d",
            seedSongId,
            recommendationPool.size,
        )

        return recommendationPool.isNotEmpty()
    }

    private suspend fun appendRecommendedSongs(
        sessionId: Long,
        candidates: List<SongItem>,
        reason: String,
    ) {
        if (sessionId != queueSessionId || candidates.isEmpty()) return

        var appendedCount = 0
        withQueueLoading {
            for (song in candidates) {
                if (sessionId != queueSessionId) return@withQueueLoading
                if (queuedSongIds.contains(song.id)) continue

                val result = fetchPlaybackResource(song)
                val resource = result.resource
                if (resource == null) {
                    Timber.tag(TAG).w(
                        "recommendation append skip songId=%s reason=%s",
                        song.id,
                        result.errorReason ?: "unknown",
                    )
                    continue
                }

                player.addToQueue(
                    item = buildStreamMediaItem(song, resource),
                    song = song,
                )
                registerQueuedSong(song.id)
                appendedCount += 1
            }
        }

        if (appendedCount > 0) {
            Timber.tag(TAG).d(
                "recommendation append complete appended=%d reason=%s queueSize=%d",
                appendedCount,
                reason,
                player.mediaItemCount,
            )
        }
    }

    private suspend fun shouldAutoLoadMore(exoPlayer: Player): Boolean {
        val preferences = withContext(Dispatchers.IO) { dataStore.data.first() }
        val autoLoadMoreEnabled = preferences[AutoLoadMoreKey] ?: true
        if (!autoLoadMoreEnabled) return false

        val disableWhenRepeatAll = preferences[DisableLoadMoreWhenRepeatAllKey] ?: false
        if (disableWhenRepeatAll && exoPlayer.repeatMode == Player.REPEAT_MODE_ALL) {
            return false
        }

        return true
    }

    private suspend fun isSimilarContentEnabled(): Boolean {
        val preferences = withContext(Dispatchers.IO) { dataStore.data.first() }
        return preferences[SimilarContent] ?: true
    }

    private fun buildStreamMediaItem(
        song: SongItem,
        resource: PlaybackResource,
    ): MediaItem =
        MediaItem
            .Builder()
            .setMediaId(song.id)
            .setUri(resource.url)
            .setMediaMetadata(
                androidx.media3.common.MediaMetadata
                    .Builder()
                    .setTitle(song.title)
                    .setArtist(song.artists.joinToString(", ") { it.name })
                    .setAlbumTitle(song.album?.name)
                    .setArtworkUri(song.thumbnail?.toUri())
                    .build(),
            ).build()

    private suspend fun fetchPlaybackResource(videoId: String): PlaybackFetchResult {
        val currentSong = player.currentSong.value
        val hints =
            if (currentSong?.id ==
                videoId
            ) {
                currentSong.toContentHints()
            } else {
                com.metrolist.shared.youtube.extraction.models
                    .ContentHints()
            }
        return fetchPlaybackResource(videoId, hints)
    }

    private suspend fun fetchPlaybackResource(
        videoId: String,
        hints: com.metrolist.shared.youtube.extraction.models.ContentHints,
    ): PlaybackFetchResult =
        withContext(Dispatchers.IO) {
            val startTime = SystemClock.elapsedRealtime()
            try {
                val resolver = GlobalYouTubeRepository.streamResolver
                if (resolver != null) {
                    val resource = resolver.resolve(videoId, hints, resolveAudioQuality())
                    Timber.tag(TAG).d(
                        "fetchPlaybackResource resolved via resolver videoId=%s elapsed=%dms clientHeaders=%d",
                        videoId,
                        SystemClock.elapsedRealtime() - startTime,
                        resource.headers.size,
                    )
                    PlaybackFetchResult(resource = resource)
                } else {
                    val url = GlobalYouTubeRepository.instance.getStreamUrl(videoId)
                    val resource =
                        url?.let {
                            Timber.tag(TAG).d(
                                "fetchPlaybackResource resolved via legacy repository videoId=%s elapsed=%dms",
                                videoId,
                                SystemClock.elapsedRealtime() - startTime,
                            )
                            PlaybackResource(
                                videoId = videoId,
                                url = it,
                                headers = emptyMap(),
                                loudnessDb = null,
                                expiresAt = null,
                            )
                        }
                    if (resource !=
                        null
                    ) {
                        PlaybackFetchResult(resource = resource)
                    } else {
                        PlaybackFetchResult(errorReason = "No stream URL returned for this track.")
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val reason = reasonFromThrowable(e)
                Timber.tag(TAG).e(
                    e,
                    "fetchPlaybackResource failed videoId=%s elapsed=%dms",
                    videoId,
                    SystemClock.elapsedRealtime() - startTime,
                )
                Timber.tag("MusicService").e(e, "Failed to fetch playback resource for $videoId")
                PlaybackFetchResult(errorReason = reason)
            }
        }

    private fun showPlaybackErrorToast(reason: String) {
        Toast
            .makeText(
                applicationContext,
                "Playback error: $reason",
                Toast.LENGTH_LONG,
            ).show()
    }

    private fun reasonFromThrowable(error: Throwable): String =
        when (error) {
            is StreamResolveException -> {
                when (error.reason) {
                    StreamResolveException.Reason.EXPLICIT_UNSUPPORTED -> "Explicit content is not supported yet."
                    StreamResolveException.Reason.NO_PLAYABLE_STREAM -> "No playable audio stream was found."
                    StreamResolveException.Reason.NETWORK -> "Could not reach YouTube to fetch stream data."
                    StreamResolveException.Reason.UNKNOWN -> "Unknown stream resolution error."
                }
            }

            is UnknownHostException -> {
                "No internet connection."
            }

            is SocketTimeoutException -> {
                "Connection timed out while loading audio."
            }

            is IOException -> {
                "Network I/O error while loading audio."
            }

            else -> {
                error.message?.takeIf { it.isNotBlank() } ?: "Unknown playback error."
            }
        }
}
