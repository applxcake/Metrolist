package com.metrolist.android.playback

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Intent
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.SystemClock
import androidx.compose.runtime.snapshotFlow
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaController
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.metrolist.android.MainActivity
import com.metrolist.android.R
import com.metrolist.android.constants.MediaSessionConstants
import com.metrolist.android.listentogether.AndroidListenTogetherManager
import com.metrolist.android.models.PersistPlayerState
import com.metrolist.android.widget.MetrolistWidgetManager
import com.metrolist.android.widget.MusicWidgetReceiver
import com.metrolist.android.playback.PlaybackSnackbarEvents
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.api.innertube.sabr.SabrFailureKind
import com.metrolist.shared.api.innertube.sabr.findSabrProtocolException
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.discord.DiscordActivityBuilder
import com.metrolist.shared.discord.DiscordDefaults
import com.metrolist.shared.discord.DiscordRpcManager
import com.metrolist.shared.discord.PresenceStatus
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.canSwitchToMusicVideo
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.playback.MusicPlayer
import com.metrolist.shared.playback.PlaybackFailure
import com.metrolist.shared.playback.QueuePlaybackRequest
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.utils.ScrobbleManager
import com.metrolist.shared.youtube.extraction.models.toContentHints
import com.metrolist.shared.youtube.playback.AudioQuality
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.metrolist.shared.youtube.playback.StreamResolver
import kotlinx.coroutines.CancellationException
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.future
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.koin.android.ext.android.inject
import org.koin.core.component.KoinComponent
import timber.log.Timber
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.milliseconds

@Serializable
private data class QueuedYouTubeHistoryRequest(
    val videoId: String,
    val playbackTrackingUrl: String? = null,
    val queuedAtMs: Long = System.currentTimeMillis(),
    val attempts: Int = 0,
)

@UnstableApi
class MusicService : MediaLibraryService(), KoinComponent {
    companion object {
        private const val TAG = "MusicService"
        const val ACTION_PLAY = "action_play"
        const val ACTION_PAUSE = "action_pause"
        const val ACTION_NEXT = "action_next"
        const val ACTION_PREVIOUS = "action_previous"
        const val ACTION_OPEN_PLAYER = "action_open_player"
        const val ACTION_REFRESH_AUTOMOTIVE_LIBRARY = "action_refresh_automotive_library"
        private const val MAX_STREAM_RECOVERY_ATTEMPTS = 2

        @Volatile
        var isRunning: Boolean = false
            private set
    }

    private val binder = MusicBinder()
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val streamResolver: StreamResolver by inject()
    private val database: MusicDatabase by inject()
    private val widgetManager: MetrolistWidgetManager by inject()
    private val audioManager by lazy { getSystemService(AudioManager::class.java) }

    lateinit var player: MusicPlayer
        private set
    var media3Player: FFmpegPlayer? = null
        private set
    private var mediaSession: MediaLibrarySession? = null
    private var mediaController: MediaController? = null
    private lateinit var automotiveLibrary: AutomotiveMediaLibrary
    private lateinit var scrobbleManager: ScrobbleManager
    lateinit var sleepTimerController: SleepTimerController
        private set

    private val _isQueueLoading = MutableStateFlow(false)
    val isQueueLoading: StateFlow<Boolean> = _isQueueLoading.asStateFlow()

    private val _queueTitle = MutableStateFlow<String?>(null)
    val queueTitle: StateFlow<String?> = _queueTitle.asStateFlow()

    private var recommendationSeedSongId: String? = null
    private var recommendationPool: List<SongItem> = emptyList()
    private var recommendationCursor = 0
    private val queuedSongIds = linkedSetOf<String>()
    private var isFiniteQueue = false

    @Volatile
    private var queueSessionId = 0L
    private var streamRecoveryVideoId: String? = null
    private var streamRecoveryAttempts = 0

    private val persistenceJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    inner class MusicBinder : Binder() {
        fun getService(): MusicService = this@MusicService
    }

    override fun onBind(intent: Intent?): IBinder? =
        if (intent?.getBooleanExtra("internal_bind", false) == true) binder else super.onBind(intent)

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaSession?.takeIf { controllerInfo.isTrusted }

    override fun onCreate() {
        super.onCreate()
        isRunning = true

        setupNotificationChannel()

        val defaultNotifProvider = DefaultMediaNotificationProvider(this)
        defaultNotifProvider.setSmallIcon(R.drawable.small_icon)
        setMediaNotificationProvider(defaultNotifProvider)

        player = MusicPlayer()
        media3Player = FFmpegPlayer(player)
        automotiveLibrary = AutomotiveMediaLibrary(this, database)
        scrobbleManager = ScrobbleManager(serviceScope)
        sleepTimerController = SleepTimerController(serviceScope, MusicSleepTimerPlayer(player))

        LastFM.initialize(BuildConfig.LASTFM_API_KEY, BuildConfig.LASTFM_SECRET)
        com.metrolist.shared.utils.ScrobbleSessions.restorePersistedAccounts()

        setupMediaSession()
        setupMediaController()
        observePlaybackEvents()
        
        restorePersistedPlayback()
        startPlaybackPersistence()
        startWidgetUpdates()
        observeSettingsChanges()
        startDiscordSync()

        Timber.tag(TAG).d("MusicService created with shared engine")
    }

    private fun observeSettingsChanges() {
        serviceScope.launch {
            snapshotFlow { Settings.shared.videoViewerVisible }
                .collectLatest { wantVideo ->
                    val currentSong = player.currentSong.value ?: return@collectLatest
                    val currentResource = player.currentPlaybackResource.value ?: return@collectLatest

                    if (currentSong.isVideoSong && (currentResource.videoUrl != null) != wantVideo) {
                        val position = player.currentPosition.value
                        val resumePlayback = player.isPlaying.value
                        val playbackInstanceId = player.currentPlaybackInstanceId
                        val queueRequestId = player.latestQueuePlaybackRequestId
                        val result = withQueueLoading { fetchPlaybackResource(currentSong, wantVideo) }
                        if (result.resource != null) {
                            player.prepareAndPlay(
                                song = currentSong,
                                resource = result.resource,
                                positionMs = position,
                                resumePlayback = resumePlayback,
                                shouldCommit = {
                                    player.currentPlaybackInstanceId == playbackInstanceId &&
                                        player.latestQueuePlaybackRequestId == queueRequestId &&
                                        player.currentSong.value?.id == currentSong.id
                                },
                            )
                        }
                    }
                }
        }
        serviceScope.launch {
            snapshotFlow { Settings.shared.enableDiscordIntegration }
                .collectLatest { enabled ->
                    if (enabled) {
                        syncDiscordState()
                    } else {
                        DiscordRpcManager.clear()
                    }
                }
        }
    }

    private fun setupNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(android.app.NotificationManager::class.java)
            notificationManager.createNotificationChannel(
                android.app.NotificationChannel(
                    "playback",
                    getString(R.string.playback_notification_channel_name),
                    android.app.NotificationManager.IMPORTANCE_LOW
                )
            )
        }
    }

    private fun setupMediaSession() {
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java).apply {
                action = ACTION_OPEN_PLAYER
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaLibrarySession.Builder(this, media3Player!!, AutomotiveSessionCallback())
            .setSessionActivity(sessionActivityPendingIntent)
            .setMediaButtonPreferences(ImmutableList.of(createLikeButton()))
            .build()
            
        serviceScope.launch {
            combine(player.currentSong, snapshotFlow { SongLikeState.likedSongs }) { song, _ ->
                song?.id
            }.distinctUntilChanged().collect {
                mediaSession?.setMediaButtonPreferences(ImmutableList.of(createLikeButton()))
            }
        }
    }

    private fun setupMediaController() {
        val sessionToken = SessionToken(this, ComponentName(this, MusicService::class.java))
        val controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture.addListener({
            mediaController = controllerFuture.get()
        }, MoreExecutors.directExecutor())
    }

    private var youtubeHistoryRegistrationJob: Job? = null
    private var youtubeHistorySessionId = 0L
    private var youtubeHistoryRegisteredSessionId = 0L
    private var youtubeHistoryMediaId: String? = null

    private fun observePlaybackEvents() {
        serviceScope.launch {
            player.isPlaying.collectLatest { isPlaying ->
                scrobbleManager.onPlayerStateChanged(isPlaying, player.currentSong.value)
                updateWidgetsSnapshot()
                if (isPlaying) scheduleYouTubeHistoryRegistration(player.currentSong.value)
                if (Settings.shared.enableDiscordIntegration) {
                    syncDiscordState()
                }
            }
        }

        serviceScope.launch {
            player.currentSong.collectLatest { song ->
                updateWidgetsSnapshot()
                if (song?.id != youtubeHistoryMediaId) {
                    youtubeHistoryMediaId = song?.id
                    youtubeHistorySessionId++
                }
                scheduleYouTubeHistoryRegistration(song)
                if (song != null && Settings.shared.enableDiscordIntegration) {
                    syncDiscordState()
                }
            }
        }

        serviceScope.launch {
            player.queuePlaybackRequests.collectLatest { request ->
                playQueueRequest(request)
            }
        }

        serviceScope.launch {
            player.streamFailure.collectLatest { failure ->
                handleStreamFailure(failure)
            }
        }

        serviceScope.launch {
            player.onEOF.collect {
                if (!isFiniteQueue) maybeLoadMore()
                player.skipToNext()
            }
        }
    }

    private fun scheduleYouTubeHistoryRegistration(song: SongItem?) {
        youtubeHistoryRegistrationJob?.cancel()
        val mediaId = song?.id ?: return
        if (!player.isPlaying.value) return
        if (!GlobalYouTubeRepository.instance.isHistorySyncEnabled()) return
        if (Settings.shared.pauseListenHistory) return
        if (youtubeHistoryRegisteredSessionId == youtubeHistorySessionId) return

        val sessionId = youtubeHistorySessionId
        val delayMs = (Settings.shared.historyDuration * 1000).toLong()
        
        youtubeHistoryRegistrationJob = serviceScope.launch {
            delay(delayMs.milliseconds)
            if (youtubeHistorySessionId != sessionId) return@launch
            if (player.currentSong.value?.id != mediaId || !player.isPlaying.value) return@launch

            withContext(Dispatchers.IO) {
                try {
                    val trackingUrl = GlobalYouTubeRepository.instance.getPlaybackTrackingUrl(mediaId)
                    if (trackingUrl != null) {
                        GlobalYouTubeRepository.instance.registerPlayback(trackingUrl)
                        youtubeHistoryRegisteredSessionId = sessionId
                    }
                } catch (e: Exception) {
                    Timber.tag(TAG).e(e, "Failed to register YouTube history")
                }
            }
        }
    }

    private suspend fun handleStreamFailure(failure: PlaybackFailure) {
        Timber.tag(TAG).e("Playback failure: ${failure.message} in stage ${failure.stage}")
        val song = player.currentSong.value ?: return
        val videoId = failure.videoId ?: song.id
        val failedPlaybackInstanceId = failure.playbackInstanceId ?: return
        val queueRequestId = player.latestQueuePlaybackRequestId
        if (
            videoId != song.id ||
            failedPlaybackInstanceId != player.currentPlaybackInstanceId
        ) {
            return
        }
        if (!failure.isMediaSourceFailure) return
        if (failure.sabrFailureKind == SabrFailureKind.ATTESTATION_REQUIRED) {
            streamResolver.invalidateAttestation()
        }

        if (streamRecoveryVideoId != videoId) {
            streamRecoveryVideoId = videoId
            streamRecoveryAttempts = 0
        }

        val hints = song.toContentHints().copy(wantVideo = Settings.shared.videoViewerVisible)
        var failedResource = player.currentPlaybackResource.value
        var lastFailure = failure.cause ?: IllegalStateException(failure.message)
        var shouldExcludeFailedResource = failure.shouldExcludePlaybackProfile

        while (
            streamRecoveryAttempts < MAX_STREAM_RECOVERY_ATTEMPTS &&
            player.currentPlaybackInstanceId == failedPlaybackInstanceId &&
            player.latestQueuePlaybackRequestId == queueRequestId &&
            player.currentSong.value?.id == videoId
        ) {
            streamRecoveryAttempts++
            if (lastFailure.findSabrProtocolException()?.kind == SabrFailureKind.ATTESTATION_REQUIRED) {
                streamResolver.invalidateAttestation()
            }
            failedResource?.takeIf { shouldExcludeFailedResource }?.let { resource ->
                streamResolver.reportPlaybackFailure(
                    videoId = videoId,
                    clientName = resource.clientName,
                    responseCode = lastFailure.findHttpStatusCode(),
                    profileId = resource.profileId,
                    hints = hints,
                )
            }

            val freshResource =
                try {
                    withContext(Dispatchers.IO) {
                        streamResolver.refresh(videoId, hints, AudioQuality.AUTO)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastFailure = e
                    Timber.tag(TAG).e(e, "Failed to refresh stream")
                    break
                }

            var prepareFailure: Throwable? = null
            val recovered =
                player.prepareAndPlay(
                    song = song,
                    resource = freshResource,
                    positionMs = failure.playbackPositionMs,
                    resumePlayback = failure.resumePlayback,
                    shouldCommit = {
                        player.currentPlaybackInstanceId == failedPlaybackInstanceId &&
                            player.latestQueuePlaybackRequestId == queueRequestId &&
                            player.currentSong.value?.id == videoId
                    },
                    onPrepareFailure = { prepareFailure = it },
                )
            if (recovered) return

            failedResource = freshResource
            lastFailure = prepareFailure ?: IllegalStateException("Refreshed stream could not be prepared")
            shouldExcludeFailedResource = prepareFailure?.isMediaTransportFailure() == true
        }

        if (
            player.currentPlaybackInstanceId == failedPlaybackInstanceId &&
            player.latestQueuePlaybackRequestId == queueRequestId &&
            player.currentSong.value?.id == videoId
        ) {
            Timber.tag(TAG).e(lastFailure, "Stream recovery exhausted")
            player.skipToNext()
        }
    }

    private suspend fun playQueueRequest(request: QueuePlaybackRequest) {
        val sessionId = queueSessionId
        val hints = request.song.toContentHints().copy(wantVideo = Settings.shared.videoViewerVisible)
        var errorReason: String? = null
        val started =
            withQueueLoading {
                val result = fetchPlaybackResource(request.song)
                errorReason = result.errorReason
                var resource = result.resource ?: return@withQueueLoading false

                repeat(MAX_STREAM_RECOVERY_ATTEMPTS) { attempt ->
                    if (!isCurrentQueueRequest(sessionId, request)) return@withQueueLoading false
                    var prepareFailure: Throwable? = null
                    if (
                        player.prepareAndPlay(
                            song = request.song,
                            resource = resource,
                            shouldCommit = { isCurrentQueueRequest(sessionId, request) },
                            onPrepareFailure = { prepareFailure = it },
                        )
                    ) {
                        return@withQueueLoading true
                    }
                    if (!isCurrentQueueRequest(sessionId, request)) return@withQueueLoading false

                    val transportFailure = prepareFailure
                    if (transportFailure?.isMediaTransportFailure() == true) {
                        if (
                            transportFailure.findSabrProtocolException()?.kind ==
                            SabrFailureKind.ATTESTATION_REQUIRED
                        ) {
                            streamResolver.invalidateAttestation()
                        }
                        streamResolver.reportPlaybackFailure(
                            videoId = request.song.id,
                            clientName = resource.clientName,
                            responseCode = transportFailure.findHttpStatusCode(),
                            profileId = resource.profileId,
                            hints = hints,
                        )
                    }
                    if (attempt + 1 < MAX_STREAM_RECOVERY_ATTEMPTS) {
                        resource =
                            try {
                                withContext(Dispatchers.IO) {
                                    streamResolver.refresh(request.song.id, hints, AudioQuality.AUTO)
                                }
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                errorReason = e.message
                                return@withQueueLoading false
                            }
                    }
                }
                false
            }

        if (!isCurrentQueueRequest(sessionId, request)) return
        if (!started) {
            showPlaybackErrorToast(
                errorReason ?: getString(R.string.playback_unable_to_play_queued_track),
            )
            return
        }

        streamRecoveryVideoId = null
        streamRecoveryAttempts = 0
        if (!isFiniteQueue && request.song.id == recommendationSeedSongId && recommendationPool.isEmpty()) {
            bootstrapRecommendations(request.song.id)
        }
    }

    private fun isCurrentQueueRequest(
        sessionId: Long,
        request: QueuePlaybackRequest,
    ): Boolean =
        sessionId == queueSessionId &&
            player.latestQueuePlaybackRequestId == request.requestId &&
            player.songQueue.value.getOrNull(player.currentMediaItemIndex.value) === request.song

    private fun Throwable.findHttpStatusCode(): Int? {
        val visited = mutableSetOf<Throwable>()
        var current: Throwable? = this
        while (current != null && visited.add(current)) {
            Regex("\\bHTTP (\\d{3})\\b")
                .find(current.message.orEmpty())
                ?.groupValues
                ?.getOrNull(1)
                ?.toIntOrNull()
                ?.let { return it }
            current = current.cause
        }
        return null
    }

    private fun Throwable.isMediaTransportFailure(): Boolean {
        if (findSabrProtocolException() != null) return true
        val visited = mutableSetOf<Throwable>()
        var current: Throwable? = this
        while (current != null && visited.add(current)) {
            if (current is IOException) return true
            current = current.cause
        }
        return false
    }

    private fun createLikeButton(): CommandButton {
        val song = player.currentSong.value
        val isLiked = song?.id?.let(SongLikeState::isLiked) == true
        return CommandButton.Builder(if (isLiked) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED)
            .setDisplayName(getString(if (isLiked) R.string.remove_from_favorites else R.string.add_to_favorites))
            .setSessionCommand(MediaSessionConstants.CommandToggleLike)
            .setEnabled(song != null)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_PLAY -> player.resume()
            ACTION_PAUSE -> player.pause()
            ACTION_NEXT -> player.skipToNext()
            ACTION_PREVIOUS -> player.skipToPrevious()
            MusicWidgetReceiver.ACTION_PLAY_PAUSE -> if (player.isPlaying.value) player.pause() else player.resume()
            MusicWidgetReceiver.ACTION_LIKE -> toggleFavorite()
        }
        return START_NOT_STICKY
    }

    private fun toggleFavorite() {
        val song = player.currentSong.value ?: return
        SongLikeState.toggleLike(song)
        updateWidgetsNow()
    }

    private fun startWidgetUpdates() {
        serviceScope.launch {
            combine(player.currentSong, player.isPlaying, player.duration) { _, _, _ -> }
                .collectLatest { updateWidgetsSnapshot() }
        }
    }

    private fun updateWidgetsNow() { serviceScope.launch { updateWidgetsSnapshot() } }

    private suspend fun updateWidgetsSnapshot() {
        val song = player.currentSong.value ?: return
        widgetManager.updateWidgets(
            title = song.title,
            artist = song.artists.joinToString { it.name },
            artworkUri = song.thumbnail,
            isPlaying = player.isPlaying.value,
            isLiked = SongLikeState.isLiked(song.id),
            duration = player.duration.value,
            currentPosition = player.currentPosition.value
        )
    }

    private fun startPlaybackPersistence() {
        serviceScope.launch {
            while (isActive) {
                delay(5000)
                savePlaybackState()
            }
        }
    }

    private fun savePlaybackState() {
        if (!Settings.shared.persistentQueue) return
        val queue = player.songQueue.value
        if (queue.isEmpty()) return
        
        val state = PersistPlayerState(
            playWhenReady = player.isPlaying.value,
            currentMediaItemIndex = player.currentMediaItemIndex.value.coerceIn(queue.indices),
            currentPosition = player.currentPosition.value,
            queueSongs = queue,
            playbackState = if (player.isPlaying.value) 3 else 1,
            repeatMode = 0,
            shuffleModeEnabled = false,
            volume = 1.0f
        )
        Settings.shared.persistentPlaybackState = persistenceJson.encodeToString(PersistPlayerState.serializer(), state)
    }

    private fun restorePersistedPlayback() {
        val raw = Settings.shared.persistentPlaybackState
        if (raw.isBlank()) return
        serviceScope.launch {
            try {
                val state = persistenceJson.decodeFromString(PersistPlayerState.serializer(), raw)
                player.setQueue(
                    songs = state.queueSongs,
                    startIndex = state.currentMediaItemIndex,
                    startPlaying = false,
                )
                player.seekTo(state.currentPosition)
            } catch (e: Exception) {
                Timber.e(e, "Failed to restore playback")
            }
        }
    }

    private fun resetQueueSession(
        seedSongId: String? = null,
        queueTitle: String? = null,
        finite: Boolean = false
    ) {
        queueSessionId++
        recommendationSeedSongId = seedSongId
        _queueTitle.value = queueTitle
        isFiniteQueue = finite
        recommendationPool = emptyList()
        recommendationCursor = 0
        queuedSongIds.clear()
        seedSongId?.let { queuedSongIds.add(it) }
        streamRecoveryVideoId = null
        streamRecoveryAttempts = 0
    }

    fun playQueue(
        songs: List<SongItem>,
        startIndex: Int = 0,
        queueTitle: String? = null,
        finite: Boolean? = null
    ) {
        val playableSongs = BlockedContent.filterSongs(songs)
        val adjustedStartIndex = startIndex.coerceIn(0, playableSongs.lastIndex.coerceAtLeast(0))
        val seed = playableSongs.getOrNull(adjustedStartIndex) ?: return

        Settings.shared.androidMiniPlayerVisible = true
        resetQueueSession(seed.id, queueTitle, finite ?: true)
        
        player.setQueue(
            songs = playableSongs,
            startIndex = adjustedStartIndex,
            startPlaying = true,
        )
    }

    private fun bootstrapRecommendations(seedSongId: String) {
        serviceScope.launch {
            try {
                val radioSongs = withContext(Dispatchers.IO) {
                    GlobalYouTubeRepository.instance.startRadio(seedSongId)
                }
                recommendationPool = radioSongs.filterNot { isSongBlocked(it.id) || it.id in queuedSongIds }
                recommendationCursor = 0
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Failed to load recommendations")
            }
        }
    }

    private fun maybeLoadMore() {
        if (recommendationPool.isEmpty() || recommendationCursor >= recommendationPool.size) return
        val next = recommendationPool[recommendationCursor++]
        queuedSongIds.add(next.id)
        player.addToQueue(next)
    }

    private fun isSongBlocked(id: String): Boolean = BlockedContent.isSongBlocked(id)

    private suspend fun <T> withQueueLoading(block: suspend () -> T): T {
        _isQueueLoading.value = true
        return try {
            block()
        } finally {
            _isQueueLoading.value = false
        }
    }

    private suspend fun fetchPlaybackResource(
        song: SongItem,
        wantVideo: Boolean = Settings.shared.videoViewerVisible,
    ): PlaybackFetchResult {
        return withContext(Dispatchers.IO) {
            try {
                val resource = streamResolver.resolve(
                    song.id,
                    song.toContentHints().copy(wantVideo = wantVideo),
                    AudioQuality.AUTO,
                )
                PlaybackFetchResult(resource = resource)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                PlaybackFetchResult(failure = e, errorReason = e.message)
            }
        }
    }

    private fun showPlaybackErrorToast(reason: String) {
        PlaybackSnackbarEvents.emit(getString(R.string.playback_error_message, reason))
    }

    override fun onDestroy() {
        isRunning = false
        if (Settings.shared.enableDiscordIntegration) {
            DiscordRpcManager.clear()
        }
        serviceScope.cancel()
        mediaController?.release()
        mediaSession?.release()
        player.release()
        super.onDestroy()
    }

    private data class PlaybackFetchResult(
        val resource: PlaybackResource? = null,
        val errorReason: String? = null,
        val failure: Throwable? = null,
    )

    private inner class AutomotiveSessionCallback : MediaLibrarySession.Callback {
        override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                    .add(MediaSessionConstants.CommandToggleLike).build())
                .build()
        }

        override fun onCustomCommand(session: MediaSession, controller: MediaSession.ControllerInfo, customCommand: SessionCommand, args: Bundle): ListenableFuture<SessionResult> {
            if (customCommand.customAction == MediaSessionConstants.ACTION_TOGGLE_LIKE) {
                toggleFavorite()
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            return super.onCustomCommand(session, controller, customCommand, args)
        }

        override fun onGetLibraryRoot(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, params: LibraryParams?): ListenableFuture<LibraryResult<MediaItem>> {
            return Futures.immediateFuture(LibraryResult.ofItem(automotiveLibrary.rootItem, params))
        }

        override fun onGetChildren(session: MediaLibrarySession, browser: MediaSession.ControllerInfo, parentId: String, page: Int, pageSize: Int, params: LibraryParams?): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
            serviceScope.future {
                LibraryResult.ofItemList(automotiveLibrary.children(parentId, page, pageSize), params)
            }

        override fun onSetMediaItems(session: MediaSession, controller: MediaSession.ControllerInfo, mediaItems: MutableList<MediaItem>, startIndex: Int, startPositionMs: Long): ListenableFuture<MediaSession.MediaItemsWithStartPosition> =
            serviceScope.future {
                val songs = mutableListOf<SongItem>()
                for (item in mediaItems) {
                    automotiveLibrary.resolveSong(item)?.let { songs.add(it) }
                }
                this@MusicService.playQueue(
                    songs = songs,
                    startIndex = startIndex,
                    finite = true,
                )
                MediaSession.MediaItemsWithStartPosition(mediaItems, startIndex, startPositionMs)
            }
    }

    private fun startDiscordSync() {
        serviceScope.launch {
            while (isActive) {
                if (Settings.shared.enableDiscordIntegration) syncDiscordState()
                delay(30_000)
            }
        }
    }

    private fun syncDiscordState() {
        if (!Settings.shared.enableDiscordIntegration) {
            DiscordRpcManager.clear()
            return
        }

        val song = player.currentSong.value ?: run {
            DiscordRpcManager.clear()
            return
        }
        val isPlaying = player.isPlaying.value

        val now = System.currentTimeMillis()
        val currentPosition = player.currentPosition.value
        val startTime = if (isPlaying) now - currentPosition else 0L
        val durationMs = player.duration.value
        val remainingMs = if (durationMs > 0) (durationMs - currentPosition).coerceAtLeast(0L) else null
        val endTime = if (isPlaying && remainingMs != null) now + remainingMs else null

        val artistName = song.artists.joinToString { it.name }.ifEmpty { DiscordDefaults.UNKNOWN_ARTIST }
        val songTitle = song.title

        val settings = Settings.shared
        val activity =
            DiscordActivityBuilder.build(
                song = song,
                artistName = artistName,
                albumName = song.album?.name,
                artistThumbnail = song.artists.firstOrNull()?.thumbnail,
                songTitle = songTitle,
                startTimestamp = startTime,
                endTimestamp = endTime,
                advancedMode = settings.discordAdvancedMode,
                activityType = settings.discordActivityType.toIntOrNull() ?: 2,
                activityName = settings.discordActivityName,
                stateTemplate = settings.discordStateTemplate,
                detailsTemplate = settings.discordDetailsTemplate,
                btn1Enabled = settings.discordButton1Enabled,
                btn1Label = settings.discordButton1Text,
                btn1Url = settings.discordButton1Url,
                btn2Enabled = settings.discordButton2Enabled,
                btn2Label = settings.discordButton2Text,
                btn2Url = settings.discordButton2Url,
            )

        DiscordRpcManager.setActivity(
            activity = activity,
            songId = song.id,
            isPlaying = isPlaying,
            status = PresenceStatus.Online,
        )
    }
}
