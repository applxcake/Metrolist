package com.metrolist.android.playback

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.database.SQLException
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.MediaCodecList
import android.media.MediaFormat
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Binder
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.compose.runtime.snapshotFlow
import androidx.core.net.toUri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlaybackStats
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
import com.metrolist.android.extensions.toPlatformMediaMetadata
import com.metrolist.android.listentogether.AndroidListenTogetherManager
import com.metrolist.android.models.PersistPlayerState
import com.metrolist.android.ui.utils.resize
import com.metrolist.android.widget.MetrolistWidgetManager
import com.metrolist.android.widget.MusicWidgetReceiver
import com.metrolist.android.widget.PlaylistWidgetReceiver
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.api.innertube.sabr.SabrFailureKind
import com.metrolist.shared.api.innertube.sabr.SabrRecoveryAction
import com.metrolist.shared.api.innertube.sabr.findSabrProtocolException
import com.metrolist.shared.api.innertube.sabr.sabrRecoveryAction
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.api.musicvideo.CounterpartPositionMap
import com.metrolist.shared.api.musicvideo.CounterpartResolution
import com.metrolist.shared.api.musicvideo.CounterpartResolutionSource
import com.metrolist.shared.api.musicvideo.MusicTrackResult
import com.metrolist.shared.api.musicvideo.MusicVideoResult
import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.ArtistEntity
import com.metrolist.shared.db.entities.Event
import com.metrolist.shared.db.entities.SongArtistMap
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.discord.DiscordActivity
import com.metrolist.shared.discord.DiscordActivityBuilder
import com.metrolist.shared.discord.DiscordDefaults
import com.metrolist.shared.discord.DiscordRpcManager
import com.metrolist.shared.discord.PresenceStatus
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.MUSIC_VIDEO_TYPE_OMV
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.canSwitchToMusicVideo
import com.metrolist.shared.model.isOfficialMusicVideo
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.getAutomotivePinnedPlaylists
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.PodcastLibrary
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.utils.ScrobbleManager
import com.metrolist.shared.viewmodels.toSongItem
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.extraction.models.toContentHints
import com.metrolist.shared.youtube.extraction.selectFallbackVideoQuality
import com.metrolist.shared.youtube.playback.AudioQuality
import com.metrolist.shared.youtube.playback.PlaybackErrorMessages
import com.metrolist.shared.youtube.playback.PlaybackEventKind
import com.metrolist.shared.youtube.playback.PlaybackEventLog
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.metrolist.shared.youtube.playback.StreamResolveException
import com.metrolist.shared.youtube.playback.StreamResolver
import com.metrolist.shared.youtube.playback.shouldReportPlaybackFailure
import com.metrolist.shared.youtube.playback.toPlaybackLogDetails
import com.metrolist.shared.youtube.strategy.PlaybackClientCatalog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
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
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.yield
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.koin.android.ext.android.inject
import org.koin.core.component.KoinComponent
import timber.log.Timber
import java.io.FileNotFoundException
import java.io.IOException
import java.net.MalformedURLException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

data class RemovedQueueItem(
    val index: Int,
    val song: SongItem,
)

@Serializable
private data class QueuedYouTubeHistoryRequest(
    val videoId: String,
    val playbackTrackingUrl: String? = null,
    val queuedAtMs: Long = System.currentTimeMillis(),
    val attempts: Int = 0,
)

internal fun isBlockedMediaButtonForegroundStart(
    action: String?,
    errorClassName: String,
    isSecurityException: Boolean,
    errorMessage: String?,
): Boolean =
    action == Intent.ACTION_MEDIA_BUTTON &&
        (
            errorClassName == "android.app.ForegroundServiceStartNotAllowedException" ||
                (isSecurityException && errorMessage?.contains("startForeground", ignoreCase = true) == true)
        )

@UnstableApi
class MusicService :
    MediaLibraryService(),
    KoinComponent {
    companion object {
        private const val TAG = "MusicService"
        private const val PLAYBACK_CLIENT_BENCHMARK_TAG = "PlaybackClientBenchmark"
        private const val NOTIFICATION_ID = 1
        private const val QUEUE_APPEND_BATCH_SIZE = 8
        private const val RESTORE_QUEUE_APPEND_BATCH_SIZE = 256
        private const val DISCORD_SYNC_POLL_INTERVAL_MS = 30_000L
        private const val DISCORD_ARTIST_THUMBNAIL_CACHE_SIZE = 128
        private const val YOUTUBE_HISTORY_REGISTRATION_THROTTLE_MS = 5 * 60 * 1000L
        private const val YOUTUBE_HISTORY_QUEUE_RETRY_INTERVAL_MS = 2 * 60 * 1000L
        private const val YOUTUBE_HISTORY_QUEUE_LIMIT = 100
        private const val PLAYBACK_PERSIST_INTERVAL_MS = 5_000L
        private const val PLAYBACK_CACHE_DELAY_MS = 10_000L
        const val ACTION_PLAY = "action_play"
        const val ACTION_PAUSE = "action_pause"
        const val ACTION_NEXT = "action_next"
        const val ACTION_PREVIOUS = "action_previous"
        const val ACTION_OPEN_PLAYER = "action_open_player"
        const val ACTION_REFRESH_AUTOMOTIVE_LIBRARY = "action_refresh_automotive_library"

        @Volatile
        var isRunning: Boolean = false
            private set
    }

    private val binder = MusicBinder()
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private val discordScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val streamResolver: StreamResolver by inject()
    private val playbackCache: SimpleCache by inject()
    private val playbackCacheLimitAtStartup = Settings.shared.maxSongCacheSize
    private val audioManager by lazy { getSystemService(AudioManager::class.java) }
    private val connectivityManager by lazy { getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager }
    private var resumePlaybackOnBluetoothConnect = false
    private val audioDeviceCallback =
        object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                if (Settings.shared.resumeOnBluetoothConnect &&
                    resumePlaybackOnBluetoothConnect &&
                    addedDevices.any { it.isBluetoothPlaybackDevice() }
                ) {
                    player.exoPlayerInstance?.play()
                    resumePlaybackOnBluetoothConnect = false
                }
            }
        }
    private val database: MusicDatabase by inject()
    private val audioCacheManager: AudioCacheManager by inject()
    private val widgetManager: MetrolistWidgetManager by inject()

    lateinit var player: ExoMusicPlayer
        private set
    private var mediaSession: MediaLibrarySession? = null
    private var mediaController: MediaController? = null
    private lateinit var automotiveLibrary: AutomotiveMediaLibrary
    private val automotiveRootBrowsableOnly = ConcurrentHashMap<String, Boolean>()
    private var automotiveObserversStarted = false

    private var discordRpcEnabled = Settings.shared.enableDiscordIntegration
    private var lastDiscordReconnectAttemptAtMs: Long = 0L
    private var lastPlaybackSpeed = 1.0f
    private var discordPreferenceJob: Job? = null
    private var discordPeriodicPollJob: Job? = null
    private var discordRuntimeInitialized = false
    private val discordCollectorJobs = mutableListOf<Job>()
    private var queuePopulationJob: Job? = null
    private var queueSeedJob: Job? = null
    private var recommendationBootstrapJob: Job? = null
    private var recommendationPrefetchJob: Job? = null
    private var endOfQueueRecoveryJob: Job? = null
    private var sessionSkipJob: Job? = null
    private var currentQueueResolutionJob: Job? = null
    private var playbackPersistenceJob: Job? = null
    private var playbackCacheJob: Job? = null
    private var youtubeHistoryRegistrationJob: Job? = null
    private var youtubeHistorySessionId = 0L
    private var youtubeHistoryRegisteredSessionId = 0L
    private var youtubeHistoryMediaId: String? = null
    private var lastReadyMediaId: String? = null
    private var queuedYouTubeHistoryRetryJob: Job? = null
    private lateinit var sleepTimerController: SleepTimerController
    private val youtubeHistoryRegisteredAtByVideoId = ConcurrentHashMap<String, Long>()

    private val queuedSongIds = linkedSetOf<String>()
    private val acceptedVideoFallbackSongIds = mutableSetOf<String>()
    private var recommendationPool: List<SongItem> = emptyList()
    private var recommendationCursor = 0
    private var recommendationSeedSongId: String? = null
    private var queueSessionId = 0L
    private var queuePlaceholderId = 0L
    private var mediaSessionQueueRequestId = 0L
    private var isPopulatingInitialQueue = false
    private var isFiniteQueue = false
    private var recommendationQueueSource = QUEUE_SOURCE_RECOMMENDED
    private var queueLoadingCount = 0
    private var queueLoadingGeneration = 0L
    private var playbackListenerAttached = false
    private var lastBlockedAutoSkipSongId: String? = null
    private var blockedAutoSkipRunning = false
    private var isRecommendationPrefetchRunning = false
    private var playbackClientBenchmarkActive = false
    private var playbackClientBenchmarkObserver: PlaybackClientBenchmarkObserver? = null
    private var playbackClientBenchmarkOverrideId: String? = null
    private var playbackClientBenchmarkHints: ContentHints? = null
    private val streamRecoveriesInFlight = mutableSetOf<String>()
    private val refreshedAttestationProfiles = mutableSetOf<String>()
    private var preBenchmarkPlaybackState: PersistPlayerState? = null
    private var preBenchmarkMiniPlayerVisible = false
    private var preBenchmarkPendingContinuePlayback = false
    private val discordArtistThumbnailCache = ConcurrentHashMap<String, ThumbnailResult>()
    private val discordArtistThumbnailMisses = ConcurrentHashMap.newKeySet<String>()
    private var isRestoringPlayback = false

    private val persistenceJson =
        Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

    private val _isQueueLoading = MutableStateFlow(false)
    val isQueueLoading: StateFlow<Boolean> = _isQueueLoading.asStateFlow()

    private val _queueTitle = MutableStateFlow<String?>(null)
    val queueTitle: StateFlow<String?> = _queueTitle.asStateFlow()

    val sleepTimerState: StateFlow<SleepTimerState>
        get() = sleepTimerController.state

    private val musicVideoResolver = CounterpartResolution

    private val _isVideoModeActive = MutableStateFlow(false)
    val isVideoModeActive: StateFlow<Boolean> = _isVideoModeActive.asStateFlow()

    private val _isVideoModeResolving = MutableStateFlow(false)
    val isVideoModeResolving: StateFlow<Boolean> = _isVideoModeResolving.asStateFlow()

    private var videoModeResolveJob: Job? = null

    // Incremented on every video-mode transition so a cancelled coroutine's finally clause
    // cannot clobber the state set by a newer transition.
    private var videoModeGeneration = 0

    private data class VideoModeContext(
        val originalSong: SongItem,
        val originalResource: PlaybackResource,
        val mvSongId: String,
        val trackToVideoPositionMap: CounterpartPositionMap?,
    )

    private sealed interface VideoModeState {
        data object Idle : VideoModeState

        // context is null while entering video mode, before the music video exists in the queue.
        data class Resolving(
            val context: VideoModeContext?,
        ) : VideoModeState

        data class Active(
            val context: VideoModeContext,
        ) : VideoModeState
    }

    private var videoModeState: VideoModeState = VideoModeState.Idle
        set(value) {
            field = value
            _isVideoModeActive.value = value is VideoModeState.Active
            _isVideoModeResolving.value = value is VideoModeState.Resolving
        }

    private lateinit var scrobbleManager: ScrobbleManager
    private lateinit var widgetPlaybackMapper: WidgetPlaybackMapper

    private data class PlaybackFetchResult(
        val resource: PlaybackResource? = null,
        val errorReason: String? = null,
        val failure: Throwable? = null,
    )

    private data class QueueSeedResult(
        val mediaItem: MediaItem,
        val song: SongItem,
        val resource: PlaybackResource,
        val originalIndex: Int,
    )

    inner class MusicBinder : Binder() {
        fun getService(): MusicService = this@MusicService
    }

    override fun onBind(intent: Intent?): IBinder? =
        if (intent?.getBooleanExtra("internal_bind", false) == true) {
            binder
        } else {
            super.onBind(intent)
        }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaSession?.takeIf { controllerInfo.isTrusted }

    override fun onCreate() {
        super.onCreate()
        isRunning = true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = getSystemService(android.app.NotificationManager::class.java)
            notificationManager.createNotificationChannel(
                android.app.NotificationChannel(
                    "playback",
                    getString(R.string.playback_notification_channel_name),
                    android.app.NotificationManager.IMPORTANCE_LOW,
                ),
            )
        }

        // Set up MediaSession notification provider with app icon
        val defaultNotifProvider = DefaultMediaNotificationProvider(this@MusicService)
        defaultNotifProvider.setSmallIcon(R.drawable.small_icon)
        setMediaNotificationProvider(defaultNotifProvider)

        val onCreateStart = SystemClock.elapsedRealtime()
        Timber.tag(TAG).d("onCreate service init start")

        val playerInitStart = SystemClock.elapsedRealtime()
        player = ExoMusicPlayer()
        player.initialize(this, playbackCache, playbackCacheLimitAtStartup)
        registerSmartNetworkCallback()
        sleepTimerController = SleepTimerController(serviceScope, ExoSleepTimerPlayer(player))
        player.shouldCrossfade = { !sleepTimerController.isStopAfterCurrentSong }
        audioManager.registerAudioDeviceCallback(audioDeviceCallback, null)
        automotiveLibrary = AutomotiveMediaLibrary(this, database)
        widgetPlaybackMapper =
            WidgetPlaybackMapper(
                notPlayingLabel = getString(R.string.not_playing),
                tapToPlayLabel = getString(R.string.tap_to_play),
            )
        Timber.tag(TAG).d("onCreate player init complete elapsed=%dms", SystemClock.elapsedRealtime() - playerInitStart)

        val lastFmStart = SystemClock.elapsedRealtime()
        LastFM.initialize(BuildConfig.LASTFM_API_KEY, BuildConfig.LASTFM_SECRET)
        LastFM.sessionKey = Settings.shared.lastFmSession.ifBlank { null }
        com.metrolist.shared.utils.ScrobbleSessions
            .restorePersistedAccounts()
        Timber.tag(TAG).d("onCreate LastFM init complete elapsed=%dms", SystemClock.elapsedRealtime() - lastFmStart)

        val scrobbleStart = SystemClock.elapsedRealtime()
        scrobbleManager = ScrobbleManager(serviceScope)
        Timber.tag(TAG).d("onCreate ScrobbleManager init complete elapsed=%dms", SystemClock.elapsedRealtime() - scrobbleStart)

        player.onPlaybackStatsReady = { eventTime, playbackStats ->
            handlePlaybackStatsReady(eventTime, playbackStats)
        }
        player.onObservedPlaybackError = { mediaId, error ->
            playbackClientBenchmarkObserver?.onPlayerError(mediaId, error)
        }
        player.onStreamExpired = streamExpired@{ failure ->
            val recoveryKey = "${failure.videoId}:${failure.playbackGeneration}"
            val resumePosition = player.currentPositionForRecovery()
            val resumePlayback = player.exoPlayerInstance?.playWhenReady == true
            if (!streamRecoveriesInFlight.add(recoveryKey)) return@streamExpired
            serviceScope.launch {
                try {
                    val song = player.currentSong.value ?: return@launch
                    val target = failure.playbackTarget ?: return@launch
                    if (song.id != failure.videoId || player.currentPlaybackTarget() != target) return@launch
                    val refreshStart = SystemClock.elapsedRealtime()
                    val baseHints =
                        song.playbackContentHints().let { currentHints ->
                            val stalledVideoHeight =
                                player.currentPlaybackResource.value
                                    ?.takeIf {
                                        failure.responseCode == -1 &&
                                            Settings.shared.musicVideoQuality == MusicVideoQuality.AUTO
                                    }?.videoHeight
                            stalledVideoHeight?.let { height ->
                                currentHints.copy(videoQuality = selectFallbackVideoQuality(height))
                            } ?: currentHints
                        }
                    val playerConfigRefreshEligible = failure.responseCode in setOf(403, 410, 416)
                    val playerConfigChanged =
                        if (playerConfigRefreshEligible) {
                            streamResolver.refreshPlayerConfigAfterStreamRejection()
                        } else {
                            false
                        }
                    val attestationKey = "$queueSessionId:${failure.videoId}:${failure.profileId}"
                    val refreshAttempted = attestationKey in refreshedAttestationProfiles
                    val refreshAttestation =
                        sabrRecoveryAction(failure.sabrFailureKind, refreshAttempted) ==
                            SabrRecoveryAction.REFRESH_ATTESTATION
                    val hints =
                        baseHints.copy(
                            playbackClientOverrideId =
                                if (refreshAttestation) {
                                    PlaybackClientCatalog.manifestIdFromProfileId(failure.profileId)
                                } else {
                                    null
                                },
                        )
                    if (refreshAttestation) {
                        refreshedAttestationProfiles += attestationKey
                        player.recordSabrTokenRefresh(failure.videoId)
                        streamResolver.invalidateAttestation()
                    } else {
                        streamResolver.reportPlaybackFailure(
                            videoId = failure.videoId,
                            clientName = failure.clientName,
                            responseCode = failure.responseCode,
                            profileId = failure.profileId,
                            hints = hints,
                        )
                    }
                    Timber.tag(TAG).w(
                        "stream failed, refreshing videoId=%s client=%s profile=%s kind=%s httpCode=%s attestationRefresh=%s playerConfigChanged=%s",
                        failure.videoId,
                        failure.clientName ?: "unknown",
                        failure.profileId ?: "unknown",
                        failure.sabrFailureKind?.name ?: "HTTP",
                        failure.responseCode?.toString() ?: "none",
                        refreshAttestation,
                        playerConfigChanged,
                    )
                    PlaybackEventLog.warn(
                        PlaybackEventKind.RECOVERY,
                        buildString {
                            append(
                                "Stream failed; refreshing ${failure.videoId} from ${failure.clientName ?: "unknown"}/${failure.profileId ?: "unknown"}.",
                            )
                            failure.responseCode?.let { append(" ").append(PlaybackErrorMessages.httpStatus(it)) }
                            failure.sabrFailureKind?.let { append(" ").append(PlaybackErrorMessages.sabrFailureKind(it)) }
                            if (refreshAttestation) append(" Retrying with a fresh SABR attestation token.")
                            if (playerConfigChanged) append(" Refreshed the remote player config after CDN rejection.")
                        },
                        videoId = failure.videoId,
                        clientName = failure.clientName,
                        profileId = failure.profileId,
                        details =
                            failure.toPlaybackLogDetails() +
                                mapOf(
                                    "attestationRefresh" to refreshAttestation.toString(),
                                    "playerConfigRefresh" to playerConfigChanged.toString(),
                                ) +
                                player.currentPlayerLogDetails(),
                        error = failure.error,
                    )
                    val resource =
                        try {
                            streamResolver.refresh(failure.videoId, hints, resolveAudioQuality())
                        } catch (error: kotlinx.coroutines.CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            if (!refreshAttestation) throw error
                            streamResolver.reportPlaybackFailure(
                                videoId = failure.videoId,
                                clientName = failure.clientName,
                                responseCode = failure.responseCode,
                                profileId = failure.profileId,
                                hints = hints,
                            )
                            streamResolver.refresh(failure.videoId, hints, resolveAudioQuality())
                        }
                    if (player.currentSong.value?.id != failure.videoId ||
                        player.currentPlaybackTarget() != target ||
                        player.currentPlaybackGeneration != failure.playbackGeneration
                    ) {
                        return@launch
                    }
                    Timber.tag(TAG).d(
                        "refresh success videoId=%s elapsed=%dms resumePosition=%d nextClient=%s nextProfile=%s",
                        failure.videoId,
                        SystemClock.elapsedRealtime() - refreshStart,
                        resumePosition,
                        resource.clientName,
                        resource.profileId,
                    )
                    PlaybackEventLog.info(
                        PlaybackEventKind.RECOVERY,
                        "Stream refresh succeeded via ${resource.clientName}/${resource.profileId}; resuming at ${resumePosition}ms.",
                        videoId = failure.videoId,
                        clientName = resource.clientName,
                        profileId = resource.profileId,
                        details = resource.toPlaybackLogDetails(),
                    )
                    if (!player.replaceCurrentResource(target, song, resource, resumePosition, resumePlayback)) return@launch
                    PlaybackErrorReporter.report(
                        error = failure.error ?: IOException("Playback stalled and was refreshed."),
                        context =
                            PlaybackErrorContext(
                                stage = "stream_refresh",
                                videoId = failure.videoId,
                                clientName = failure.clientName,
                                profileId = failure.profileId,
                                responseCode = failure.responseCode,
                                recovered = true,
                            ),
                    )
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(TAG).w(e, "refresh failed videoId=%s", failure.videoId)
                    PlaybackEventLog.error(
                        PlaybackEventKind.RECOVERY,
                        "Stream refresh failed for ${failure.videoId}. ${PlaybackErrorMessages.describe(e)}",
                        videoId = failure.videoId,
                        clientName = failure.clientName,
                        profileId = failure.profileId,
                        details = failure.toPlaybackLogDetails() + player.currentPlayerLogDetails(),
                        error = e,
                    )
                    PlaybackErrorReporter.report(
                        error = e,
                        context =
                            PlaybackErrorContext(
                                stage = "stream_refresh",
                                videoId = failure.videoId,
                                clientName = failure.clientName,
                                profileId = failure.profileId,
                                responseCode = failure.responseCode,
                                recovered = false,
                                song = player.currentSong.value,
                                resource = player.currentPlaybackResource.value,
                            ),
                    )
                    showPlaybackErrorToast(reasonFromThrowable(e))
                    skipCurrentAfterPlaybackError(failure.videoId)
                } finally {
                    streamRecoveriesInFlight.remove(recoveryKey)
                }
            }
        }
        player.onPlaybackError = playbackError@{ mediaId, error ->
            val failedIndex = player.currentMediaItemIndex
            val failedItem = player.getMediaItemAt(failedIndex)
            val unresolvedPlaceholder =
                failedItem?.localConfiguration?.uri?.scheme == "metrolist" &&
                    playbackResourceKey(failedItem.localConfiguration?.uri?.toString()) == null &&
                    generateSequence<Throwable>(error) { it.cause }.any { cause ->
                        cause is MalformedURLException &&
                            cause.message?.contains("unknown protocol: metrolist", ignoreCase = true) == true
                    }
            if (mediaId != null && failedIndex >= 0 && failedItem?.mediaId == mediaId && unresolvedPlaceholder) {
                val sessionId = queueSessionId
                val shouldResume = player.exoPlayerInstance?.playWhenReady == true
                serviceScope.launch {
                    val recovered = ensureQueueItemResolved(failedIndex, showError = false)
                    val exoPlayer = player.exoPlayerInstance
                    if (
                        recovered &&
                        sessionId == queueSessionId &&
                        exoPlayer != null &&
                        exoPlayer.currentMediaItemIndex == failedIndex &&
                        exoPlayer.currentMediaItem?.mediaId == mediaId
                    ) {
                        Timber.tag(TAG).w("recovered unresolved queue placeholder mediaId=%s index=%d", mediaId, failedIndex)
                        player.skipToQueueItem(failedIndex)
                        exoPlayer.prepare()
                        if (shouldResume) player.resume()
                    } else if (sessionId == queueSessionId && player.currentSong.value?.id == mediaId) {
                        handleTerminalPlaybackError(mediaId, error)
                    }
                }
                return@playbackError
            }
            handleTerminalPlaybackError(mediaId, error)
        }

        val listenerStart = SystemClock.elapsedRealtime()
        attachPlaybackListener()
        Timber.tag(TAG).d("onCreate playback listener attached elapsed=%dms", SystemClock.elapsedRealtime() - listenerStart)

        val mediaSessionStart = SystemClock.elapsedRealtime()
        setupMediaSession()
        Timber.tag(TAG).d("onCreate MediaSession setup complete elapsed=%dms", SystemClock.elapsedRealtime() - mediaSessionStart)

        val controllerStart = SystemClock.elapsedRealtime()
        val sessionToken = SessionToken(this, ComponentName(this, MusicService::class.java))
        val controllerFuture = MediaController.Builder(this, sessionToken).buildAsync()
        controllerFuture.addListener(
            {
                mediaController = controllerFuture.get()
                Timber.tag(TAG).d("onCreate MediaController built elapsed=%dms", SystemClock.elapsedRealtime() - controllerStart)
            },
            MoreExecutors.directExecutor(),
        )

        startDiscordPreferenceWatcher()
        if (discordRpcEnabled) {
            val discordStart = SystemClock.elapsedRealtime()
            initializeDiscord()
            Timber.tag(TAG).d("onCreate Discord init complete elapsed=%dms", SystemClock.elapsedRealtime() - discordStart)
        } else {
            Timber.tag(TAG).d("onCreate Discord init skipped; integration disabled")
        }

        restorePersistedPlayback()
        startPlaybackPersistence()
        startWidgetUpdates()
        startQueuedYouTubeHistoryRetry()

        Timber.tag(TAG).d("onCreate service init complete totalElapsed=%dms", SystemClock.elapsedRealtime() - onCreateStart)
    }

    private fun handleTerminalPlaybackError(
        mediaId: String?,
        error: PlaybackException,
    ) {
        if (mediaId != null) {
            val videoModeContext =
                when (val state = videoModeState) {
                    is VideoModeState.Active -> state.context
                    is VideoModeState.Resolving -> state.context
                    VideoModeState.Idle -> null
                }
            if (videoModeContext?.mvSongId == mediaId) {
                recoverVideoModeToOriginalTrack(videoModeContext, error)
                return
            }
            val resource = player.currentPlaybackResource.value
            val causes =
                generateSequence<Throwable>(error) { current ->
                    current.cause?.takeUnless { cause -> cause === current }
                }
            if (resource?.hasVideo == true) {
                recoverVideoFailureAudioOnly(mediaId, error, resource)
                return
            }
            if (resource?.profileId == "cached-audio" && causes.any { it is FileNotFoundException }) {
                recoverMissingCachedPlayback(mediaId, error)
                return
            }
            if (
                error.errorCode == PlaybackException.ERROR_CODE_DECODER_INIT_FAILED &&
                resource?.mimeType?.contains("webm", ignoreCase = true) == true
            ) {
                recoverWithCompatibleAudio(mediaId, error, resource)
                return
            }
        }
        finishTerminalPlaybackError(mediaId, error)
    }

    private fun recoverVideoModeToOriginalTrack(
        context: VideoModeContext,
        error: PlaybackException,
    ) {
        videoModeResolveJob?.cancel()
        val myGeneration = ++videoModeGeneration
        videoModeState = VideoModeState.Resolving(context)
        videoModeResolveJob =
            serviceScope.launch {
                try {
                    musicVideoResolver.evictMapping(context.originalSong)
                    val resource =
                        fetchPlaybackResource(context.originalSong).resource
                            ?: context.originalResource
                    if (replaceVideoModeQueueItem(context, context.originalSong, resource, player.currentPosition.value)) {
                        PlaybackErrorReporter.report(
                            error,
                            PlaybackErrorContext(
                                stage = "video_mode_recover_original",
                                videoId = context.mvSongId,
                                recovered = true,
                                song = context.originalSong,
                                resource = resource,
                            ),
                        )
                    } else {
                        reportVideoModeRecoveryFailure(context, error, "video_mode_recover_item_gone")
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(TAG).w(e, "music video recovery failed videoId=%s", context.mvSongId)
                    reportVideoModeRecoveryFailure(context, error, "video_mode_recover_fetch_failed")
                    finishTerminalPlaybackError(context.mvSongId, error)
                } finally {
                    if (myGeneration == videoModeGeneration && videoModeState is VideoModeState.Resolving) {
                        videoModeState = VideoModeState.Idle
                    }
                }
            }
    }

    private fun reportVideoModeRecoveryFailure(
        context: VideoModeContext,
        error: PlaybackException,
        stage: String,
    ) {
        PlaybackErrorReporter.report(
            error,
            PlaybackErrorContext(
                stage = stage,
                videoId = context.mvSongId,
                recovered = false,
                song = context.originalSong,
            ),
        )
    }

    /**
     * Last-resort recovery: the original track cannot be re-fetched, so keep the song playing
     * through the failed music video's audio-only stream instead of stranding the item.
     */
    private fun degradeVideoModeItemToAudio(
        context: VideoModeContext,
        error: PlaybackException,
    ): Boolean {
        val mvSong = player.currentSong.value?.takeIf { it.id == context.mvSongId } ?: return false
        val failedResource = player.currentPlaybackResource.value ?: return false
        if (failedResource.videoId != context.mvSongId) return false
        val audioOnlyResource =
            failedResource.copy(
                videoUrl = null,
                videoWidth = null,
                videoHeight = null,
                videoMimeType = null,
                videoCodecs = null,
                videoBitrate = null,
                videoItag = null,
                videoContentLengthBytes = null,
            )
        if (!replaceVideoModeQueueItem(context, mvSong, audioOnlyResource, player.currentPosition.value)) return false
        PlaybackErrorReporter.report(
            error,
            PlaybackErrorContext(
                stage = "video_mode_recover_audio_only",
                videoId = context.mvSongId,
                recovered = true,
                song = mvSong,
                resource = audioOnlyResource,
            ),
        )
        return true
    }

    private fun recoverVideoFailureAudioOnly(
        mediaId: String,
        originalError: PlaybackException,
        failedResource: PlaybackResource,
    ) {
        val song =
            player.currentSong.value?.takeIf { it.id == mediaId }
                ?: return finishTerminalPlaybackError(mediaId, originalError)
        val resumePosition = player.currentPosition.value
        val audioOnlyResource =
            failedResource.copy(
                videoUrl = null,
                videoWidth = null,
                videoHeight = null,
                videoMimeType = null,
                videoCodecs = null,
                videoBitrate = null,
                videoItag = null,
                videoContentLengthBytes = null,
            )
        reloadCurrentItemInPlace(song, audioOnlyResource, resumePosition)
        PlaybackErrorReporter.report(
            originalError,
            PlaybackErrorContext(
                stage = "video_fallback_audio_only",
                videoId = mediaId,
                recovered = true,
                song = song,
                resource = audioOnlyResource,
            ),
        )
    }

    private fun recoverMissingCachedPlayback(
        mediaId: String,
        originalError: PlaybackException,
    ) {
        val song =
            player.currentSong.value?.takeIf { it.id == mediaId }
                ?: return finishTerminalPlaybackError(mediaId, originalError)
        val playbackGeneration = player.currentPlaybackGeneration
        val resumePosition = player.currentPosition.value
        serviceScope.launch {
            val result = fetchPlaybackResource(mediaId, song.toContentHints())
            if (player.currentSong.value?.id != mediaId || player.currentPlaybackGeneration != playbackGeneration) return@launch
            val resource = result.resource
            if (resource != null) {
                player.play(song, resource, resumePosition)
                PlaybackErrorReporter.report(
                    originalError,
                    PlaybackErrorContext(stage = "cache_recovery", videoId = mediaId, recovered = true),
                )
            } else {
                result.failure?.let { Timber.tag(TAG).w(it, "Failed to recover missing cached audio") }
                finishTerminalPlaybackError(mediaId, originalError, result.failure)
            }
        }
    }

    private fun recoverWithCompatibleAudio(
        mediaId: String,
        originalError: PlaybackException,
        failedResource: PlaybackResource,
    ) {
        val song =
            player.currentSong.value?.takeIf { it.id == mediaId }
                ?: return finishTerminalPlaybackError(mediaId, originalError)
        val playbackGeneration = player.currentPlaybackGeneration
        val resumePosition = player.currentPosition.value
        serviceScope.launch {
            var fallbackResource: PlaybackResource? = null
            try {
                val hints = song.playbackContentHints()
                streamResolver.reportPlaybackFailure(
                    videoId = mediaId,
                    clientName = failedResource.clientName,
                    responseCode = null,
                    profileId = failedResource.profileId,
                    hints = hints,
                )
                val resource = streamResolver.refresh(mediaId, hints, AudioQuality.LOW)
                fallbackResource = resource
                check(
                    resource.mimeType?.contains("audio/mp4", ignoreCase = true) == true ||
                        resource.codecs?.contains("mp4a", ignoreCase = true) == true,
                ) { "No compatible AAC stream was available" }
                if (player.currentSong.value?.id != mediaId || player.currentPlaybackGeneration != playbackGeneration) return@launch
                player.play(song, resource, resumePosition)
                PlaybackErrorReporter.report(
                    originalError,
                    PlaybackErrorContext(
                        stage = "decoder_fallback",
                        videoId = mediaId,
                        clientName = failedResource.clientName,
                        profileId = failedResource.profileId,
                        playerErrorCode = originalError.errorCode,
                        recovered = true,
                    ),
                )
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.tag(TAG).w(error, "Compatible audio fallback failed videoId=%s", mediaId)
                if (player.currentSong.value?.id == mediaId && player.currentPlaybackGeneration == playbackGeneration) {
                    finishTerminalPlaybackError(mediaId, originalError, error, fallbackResource)
                }
            }
        }
    }

    private fun finishTerminalPlaybackError(
        mediaId: String?,
        error: PlaybackException,
        diagnosticError: Throwable? = null,
        diagnosticResource: PlaybackResource? = null,
    ) {
        Timber.tag(TAG).w(
            error,
            "playback error mediaId=%s index=%d queueSize=%d state=%d playWhenReady=%s",
            mediaId ?: "unknown",
            player.currentMediaItemIndex,
            player.mediaItemCount,
            player.exoPlayerInstance?.playbackState ?: Player.STATE_IDLE,
            player.exoPlayerInstance?.playWhenReady ?: false,
        )
        val resource = diagnosticResource ?: player.currentPlaybackResource.value
        PlaybackEventLog.error(
            PlaybackEventKind.PLAYER,
            buildString {
                append("Terminal playback error")
                mediaId?.let { append(" for $it") }
                append(". ${describePlaybackException(error, resource)}")
                diagnosticError?.let { append(" Recovery also failed: ${PlaybackErrorMessages.describe(it)}") }
            },
            videoId = mediaId,
            clientName = resource?.clientName,
            profileId = resource?.profileId,
            details = resource?.toPlaybackLogDetails().orEmpty() + player.currentPlayerLogDetails(),
            error = diagnosticError ?: error,
        )
        val reportError =
            diagnosticError?.let { diagnostic ->
                IllegalStateException("Playback recovery failed after the original player error", error).apply {
                    addSuppressed(diagnostic)
                }
            } ?: error
        PlaybackErrorReporter.report(
            error = reportError,
            context =
                PlaybackErrorContext(
                    stage = "player_runtime",
                    videoId = mediaId,
                    clientName = (diagnosticResource ?: player.currentPlaybackResource.value)?.clientName,
                    profileId = (diagnosticResource ?: player.currentPlaybackResource.value)?.profileId,
                    playerErrorCode = error.errorCode,
                    queueIndex = player.currentMediaItemIndex,
                    queueSize = player.mediaItemCount,
                    recovered = false,
                    song = player.currentSong.value,
                    resource = diagnosticResource ?: player.currentPlaybackResource.value,
                ),
        )
        mediaId?.let(::skipCurrentAfterPlaybackError)
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        try {
            super.onStartCommand(intent, flags, startId)
        } catch (error: RuntimeException) {
            if (
                !isBlockedMediaButtonForegroundStart(
                    action = intent?.action,
                    errorClassName = error.javaClass.name,
                    isSecurityException = error is SecurityException,
                    errorMessage = error.message,
                )
            ) {
                throw error
            }
            Timber.tag(TAG).w("Ignoring media control because playback notifications are blocked")
            stopSelf(startId)
            return START_NOT_STICKY
        }
        when (intent?.action) {
            ACTION_PLAY -> {
                player.resume()
            }

            ACTION_PAUSE -> {
                player.pause()
            }

            ACTION_NEXT -> {
                skipToNext()
            }

            ACTION_PREVIOUS -> {
                skipToPrevious()
            }

            ACTION_REFRESH_AUTOMOTIVE_LIBRARY -> {
                mediaSession?.notifyChildrenChanged(
                    AutomotiveMediaIds.ROOT,
                    automotiveLibrary.rootChildren().size,
                    null,
                )
                mediaSession?.notifyChildrenChanged(
                    AutomotiveMediaIds.PINNED_PLAYLISTS,
                    Settings.shared.getAutomotivePinnedPlaylists().size,
                    null,
                )
            }

            MusicWidgetReceiver.ACTION_PLAY_PAUSE -> {
                toggleWidgetPlayback()
            }

            MusicWidgetReceiver.ACTION_LIKE -> {
                toggleWidgetLike()
            }

            MusicWidgetReceiver.ACTION_NEXT -> {
                skipToNext()
                updateWidgetsNow()
            }

            MusicWidgetReceiver.ACTION_PREVIOUS -> {
                skipToPrevious()
                updateWidgetsNow()
            }

            MusicWidgetReceiver.ACTION_UPDATE_WIDGET -> {
                updateWidgetsNow()
            }

            PlaylistWidgetReceiver.ACTION_PLAY_TARGET -> {
                playWidgetTarget(intent)
            }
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
                    action = ACTION_OPEN_PLAYER
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        mediaSession =
            MediaLibrarySession
                .Builder(this, exoPlayer, AutomotiveSessionCallback())
                .setSessionActivity(sessionActivityPendingIntent)
                .setMediaButtonPreferences(ImmutableList.of(createLikeButton()))
                .build()

        serviceScope.launch {
            combine(
                player.currentSong,
                snapshotFlow { SongLikeState.likedSongs },
            ) { song, likedSongs ->
                song?.id to (song != null && likedSongs.any { it.id == song.id })
            }.distinctUntilChanged()
                .collect { mediaSession?.setMediaButtonPreferences(ImmutableList.of(createLikeButton())) }
        }
    }

    private fun createLikeButton(): CommandButton {
        val song = player.currentSong.value
        val isLiked = song?.id?.let(SongLikeState::isLiked) == true
        return CommandButton
            .Builder(if (isLiked) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED)
            .setDisplayName(getString(if (isLiked) R.string.remove_from_favorites else R.string.add_to_favorites))
            .setSessionCommand(MediaSessionConstants.CommandToggleLike)
            .setEnabled(song != null)
            .build()
    }

    private inner class AutomotiveSessionCallback : MediaLibrarySession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult =
            if (controller.isTrusted) {
                val resultBuilder =
                    MediaSession.ConnectionResult
                        .AcceptedResultBuilder(session)
                        .setAvailableSessionCommands(
                            MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                                .buildUpon()
                                .add(MediaSessionConstants.CommandToggleLike)
                                .build(),
                        )
                if (
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.CINNAMON_BUN &&
                    session.isMediaNotificationController(controller)
                ) {
                    resultBuilder.setAvailablePlayerCommands(
                        MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS
                            .buildUpon()
                            .remove(Player.COMMAND_GET_TIMELINE)
                            .build(),
                    )
                }
                resultBuilder.build()
            } else {
                Timber.tag(TAG).w("Rejected untrusted media controller package=%s", controller.packageName)
                MediaSession.ConnectionResult.reject()
            }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> =
            if (customCommand.customAction == MediaSessionConstants.ACTION_TOGGLE_LIKE) {
                toggleWidgetLike()
                Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            } else {
                super.onCustomCommand(session, controller, customCommand, args)
            }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<MediaItem>> {
            startAutomotiveLibraryObservers()
            automotiveRootBrowsableOnly[automotiveControllerKey(browser)] =
                params?.extras?.getBoolean(MediaConstants.EXTRA_KEY_ROOT_CHILDREN_BROWSABLE_ONLY, false) == true
            return Futures.immediateFuture(LibraryResult.ofItem(automotiveLibrary.rootItem, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
            serviceScope.future {
                if (page < 0 || pageSize <= 0) {
                    return@future LibraryResult.ofError(SessionError.ERROR_BAD_VALUE, params)
                }
                try {
                    LibraryResult.ofItemList(
                        automotiveLibrary.children(
                            parentId = parentId,
                            page = page,
                            pageSize = pageSize,
                            rootBrowsableOnly = automotiveRootBrowsableOnly[automotiveControllerKey(browser)] == true,
                        ),
                        params,
                    )
                } catch (error: Exception) {
                    Timber.tag(TAG).e(error, "Auto browse failed parentId=%s", parentId)
                    LibraryResult.ofError(SessionError.ERROR_IO, params)
                }
            }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String,
        ): ListenableFuture<LibraryResult<MediaItem>> =
            serviceScope.future {
                try {
                    automotiveLibrary.item(mediaId)?.let { LibraryResult.ofItem(it, null) }
                        ?: LibraryResult.ofError(SessionError.ERROR_BAD_VALUE)
                } catch (error: Exception) {
                    Timber.tag(TAG).e(error, "Auto item lookup failed mediaId=%s", mediaId)
                    LibraryResult.ofError(SessionError.ERROR_IO)
                }
            }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<Void>> =
            serviceScope.future {
                if (query.isBlank()) {
                    LibraryResult.ofError(SessionError.ERROR_BAD_VALUE, params)
                } else {
                    try {
                        val count = automotiveLibrary.searchSongs(query).size
                        session.notifySearchResultChanged(browser, query, count, params)
                        LibraryResult.ofVoid(params)
                    } catch (error: Exception) {
                        Timber.tag(TAG).e(error, "Auto search failed query=%s", query)
                        LibraryResult.ofError(SessionError.ERROR_IO, params)
                    }
                }
            }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?,
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> =
            serviceScope.future {
                if (query.isBlank() || page < 0 || pageSize <= 0) {
                    LibraryResult.ofError(SessionError.ERROR_BAD_VALUE, params)
                } else {
                    try {
                        LibraryResult.ofItemList(automotiveLibrary.search(query, page, pageSize), params)
                    } catch (error: Exception) {
                        Timber.tag(TAG).e(error, "Auto search results failed query=%s", query)
                        LibraryResult.ofError(SessionError.ERROR_IO, params)
                    }
                }
            }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
        ): ListenableFuture<List<MediaItem>> =
            serviceScope.future {
                if (AndroidListenTogetherManager.isGuestPlaybackLocked) {
                    throw SecurityException("Playback is controlled by the Listen Together host")
                }
                prepareAddedSessionItems(mediaItems)
            }

        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: List<MediaItem>,
            startIndex: Int,
            startPositionMs: Long,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> =
            serviceScope.future {
                if (AndroidListenTogetherManager.isGuestPlaybackLocked) {
                    throw SecurityException("Playback is controlled by the Listen Together host")
                }
                val requestId = ++mediaSessionQueueRequestId
                val originalQueueSessionId = queueSessionId
                val pinnedQueue = mediaItems.singleOrNull()?.let { automotiveLibrary.resolvePinnedPlaylist(it) }
                ensureMediaSessionQueueRequestCurrent(requestId, originalQueueSessionId)
                if (pinnedQueue != null) {
                    if (pinnedQueue.songs.isEmpty()) {
                        throw IOException("The pinned playlist is empty or unavailable")
                    }
                    val prepared =
                        prepareSessionQueue(
                            songs = pinnedQueue.songs,
                            requestedStartIndex = 0,
                            queueTitle = pinnedQueue.title,
                            requestId = requestId,
                            originalQueueSessionId = originalQueueSessionId,
                        )
                    player.setShuffleModeEnabled(pinnedQueue.shuffle)
                    if (pinnedQueue.hasMore) {
                        queuePopulationJob =
                            serviceScope.launch {
                                delay(100.milliseconds)
                                var hasMore = true
                                var retryDelayMs = 1_000L
                                while (hasMore && prepared.sessionId == queueSessionId) {
                                    val continuation =
                                        runCatching { automotiveLibrary.loadNextPinnedPlaylistBatch(pinnedQueue) }
                                            .getOrElse { error ->
                                                Timber.tag(TAG).w(error, "Failed to load pinned playlist continuation")
                                                delay(retryDelayMs.milliseconds)
                                                retryDelayMs = (retryDelayMs * 2).coerceAtMost(30_000L)
                                                continue
                                            }
                                    retryDelayMs = 1_000L
                                    appendAutomotiveQueueSongs(continuation.songs, prepared.sessionId)
                                    hasMore = continuation.hasMore
                                }
                            }
                    }
                    return@future MediaSession.MediaItemsWithStartPosition(
                        prepared.items,
                        prepared.startIndex,
                        C.TIME_UNSET,
                    )
                }
                val resolved = resolveRequestedSongs(mediaItems)
                ensureMediaSessionQueueRequestCurrent(requestId, originalQueueSessionId)
                val requestedOriginalIndex =
                    if (startIndex == C.INDEX_UNSET) {
                        0
                    } else {
                        startIndex.coerceIn(0, mediaItems.lastIndex.coerceAtLeast(0))
                    }
                val remappedStartIndex = resolved.indexOfFirst { it.originalIndex == requestedOriginalIndex }
                if (remappedStartIndex < 0) {
                    throw IOException("The requested media item is unavailable")
                }
                val prepared =
                    prepareSessionQueue(
                        songs = resolved.map { it.song },
                        requestedStartIndex = remappedStartIndex,
                        queueTitle = null,
                        requestId = requestId,
                        originalQueueSessionId = originalQueueSessionId,
                    )
                MediaSession.MediaItemsWithStartPosition(
                    prepared.items,
                    prepared.startIndex,
                    startPositionMs,
                )
            }

        override fun onPlaybackResumption(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            isForPlayback: Boolean,
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> =
            serviceScope.future {
                if (isForPlayback && AndroidListenTogetherManager.isGuestPlaybackLocked) {
                    throw SecurityException("Playback is controlled by the Listen Together host")
                }
                val state = persistedPlaybackState() ?: throw UnsupportedOperationException("No playback to resume")
                val resumePosition = restoredPlaybackPosition(state.currentPosition, state.playbackState)
                if (!isForPlayback) {
                    MediaSession.MediaItemsWithStartPosition(
                        state.queueSongs.map(automotiveLibrary::playableItem),
                        state.currentMediaItemIndex.coerceIn(0, state.queueSongs.lastIndex),
                        resumePosition,
                    )
                } else {
                    val requestId = ++mediaSessionQueueRequestId
                    val originalQueueSessionId = queueSessionId
                    val prepared =
                        prepareSessionQueue(
                            songs = state.queueSongs,
                            requestedStartIndex = state.currentMediaItemIndex,
                            queueTitle = state.queueTitle,
                            requestId = requestId,
                            originalQueueSessionId = originalQueueSessionId,
                        )
                    if (Settings.shared.rememberShuffleAndRepeat) {
                        player.setRepeatMode(state.repeatMode)
                        player.setShuffleModeEnabled(state.shuffleModeEnabled)
                    }
                    player.setVolume((state.volume.coerceIn(0f, 1f) * 100).toInt())
                    MediaSession.MediaItemsWithStartPosition(
                        prepared.items,
                        prepared.startIndex,
                        resumePosition,
                    )
                }
            }

        @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
        override fun onPlayerCommandRequest(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            playerCommand: Int,
        ): Int {
            if (AndroidListenTogetherManager.isGuestPlaybackLocked) {
                return SessionResult.RESULT_ERROR_PERMISSION_DENIED
            }

            val exoPlayer = player.exoPlayerInstance ?: return SessionResult.RESULT_ERROR_INVALID_STATE
            val targetIndex =
                when (playerCommand) {
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    -> exoPlayer.nextMediaItemIndex

                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    -> exoPlayer.previousMediaItemIndex

                    else -> return SessionResult.RESULT_SUCCESS
                }
            val targetSong = player.songQueue.value.getOrNull(targetIndex) ?: return SessionResult.RESULT_SUCCESS
            if (isQueueItemPlaybackReady(targetIndex, targetSong)) return SessionResult.RESULT_SUCCESS

            if (sessionSkipJob?.isActive != true) {
                val sessionId = queueSessionId
                val currentIndex = exoPlayer.currentMediaItemIndex
                sessionSkipJob =
                    serviceScope.launch {
                        if (
                            ensureQueueItemResolved(targetIndex, showError = false) &&
                            sessionId == queueSessionId &&
                            currentIndex == exoPlayer.currentMediaItemIndex
                        ) {
                            when (playerCommand) {
                                Player.COMMAND_SEEK_TO_NEXT,
                                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                                -> player.skipToNext()

                                Player.COMMAND_SEEK_TO_PREVIOUS,
                                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                                -> player.skipToPrevious()
                            }
                        }
                    }
            }
            return SessionResult.RESULT_ERROR_INVALID_STATE
        }
    }

    private fun startAutomotiveLibraryObservers() {
        if (automotiveObserversStarted) return
        automotiveObserversStarted = true
        val dao = database.dao()
        serviceScope.launch {
            dao.downloadedSongsByCreateDateAsc().collectLatest {
                notifyAutomotiveChildrenChanged(AutomotiveMediaIds.DOWNLOADS)
            }
        }
        serviceScope.launch {
            dao.cachedAudio().collectLatest {
                notifyAutomotiveChildrenChanged(AutomotiveMediaIds.DOWNLOADS)
                notifyAutomotiveChildrenChanged(AutomotiveMediaIds.CACHED)
            }
        }
        serviceScope.launch {
            dao.likedSongsByCreateDateAsc().collectLatest {
                notifyAutomotiveChildrenChanged(AutomotiveMediaIds.LIKED)
            }
        }
        serviceScope.launch {
            dao.songsByNameAsc().collectLatest {
                notifyAutomotiveChildrenChanged(AutomotiveMediaIds.SONGS)
            }
        }
        serviceScope.launch {
            dao.albumsByNameAsc().collectLatest {
                notifyAutomotiveChildrenChanged(AutomotiveMediaIds.ALBUMS)
            }
        }
        serviceScope.launch {
            dao.artistsByNameAsc().collectLatest {
                notifyAutomotiveChildrenChanged(AutomotiveMediaIds.ARTISTS)
            }
        }
        serviceScope.launch {
            dao.playlistsByNameAsc().collectLatest {
                notifyAutomotiveChildrenChanged(AutomotiveMediaIds.PLAYLISTS)
            }
        }
        serviceScope.launch {
            dao.events().collectLatest {
                notifyAutomotiveChildrenChanged(AutomotiveMediaIds.HISTORY)
                notifyAutomotiveChildrenChanged(AutomotiveMediaIds.TOP)
            }
        }
        serviceScope.launch {
            dao.uploadedSongsByNameAsc().collectLatest {
                notifyAutomotiveChildrenChanged(AutomotiveMediaIds.UPLOADED)
            }
        }
        serviceScope.launch {
            dao.savedPodcastEpisodesByCreateDateAsc().collectLatest {
                notifyAutomotiveChildrenChanged(AutomotiveMediaIds.PODCASTS)
            }
        }
    }

    private suspend fun notifyAutomotiveChildrenChanged(parentId: String) {
        val count = automotiveLibrary.children(parentId, page = 0, pageSize = Int.MAX_VALUE).size
        mediaSession?.notifyChildrenChanged(parentId, count, null)
    }

    private fun automotiveControllerKey(controller: MediaSession.ControllerInfo): String = "${controller.packageName}:${controller.uid}"

    private data class PreparedSessionQueue(
        val items: List<MediaItem>,
        val startIndex: Int,
        val sessionId: Long,
    )

    private data class ResolvedRequestedSong(
        val originalIndex: Int,
        val song: SongItem,
    )

    private suspend fun resolveRequestedSongs(mediaItems: List<MediaItem>): List<ResolvedRequestedSong> {
        val seen = mutableSetOf<String>()
        return mediaItems.mapIndexedNotNull { index, mediaItem ->
            val song = automotiveLibrary.resolveSong(mediaItem) ?: return@mapIndexedNotNull null
            if (BlockedContent.isBlocked(song) || !seen.add(song.id)) {
                null
            } else {
                ResolvedRequestedSong(index, song)
            }
        }
    }

    private suspend fun prepareSessionQueue(
        songs: List<SongItem>,
        requestedStartIndex: Int,
        queueTitle: String?,
        requestId: Long,
        originalQueueSessionId: Long,
    ): PreparedSessionQueue {
        if (songs.isEmpty()) throw IOException("No playable media items were found")
        val startIndex =
            if (requestedStartIndex == C.INDEX_UNSET) {
                0
            } else {
                requestedStartIndex.coerceIn(0, songs.lastIndex)
            }

        Settings.shared.androidMiniPlayerVisible = true

        val priorityIndexes = listOf(startIndex)
        val resources = mutableMapOf<String, PlaybackResource>()
        priorityIndexes.forEach { index ->
            val song = songs[index]
            val result = withQueueLoading { fetchPlaybackResource(song) }
            ensureMediaSessionQueueRequestCurrent(requestId, originalQueueSessionId)
            val resource = result.resource
            if (resource == null && index == startIndex) {
                throw IOException(result.errorReason ?: "Unable to resolve ${song.title}")
            }
            if (resource != null) {
                resources[song.id] = resource
            }
        }

        ensureMediaSessionQueueRequestCurrent(requestId, originalQueueSessionId)
        val sessionId = resetQueueSession(seedSongId = songs[startIndex].id, queueTitle = queueTitle, finite = true)
        songs.forEach { registerQueuedSong(it.id) }
        player.playSongs(songs, startIndex)

        val items =
            songs.map { song ->
                val resource = resources[song.id]
                if (resource != null) {
                    buildStreamMediaItem(song, resource)
                } else {
                    buildQueuePlaceholderMediaItem(song)
                }
            }
        return PreparedSessionQueue(items, startIndex, sessionId)
    }

    private fun appendAutomotiveQueueSongs(
        songs: List<SongItem>,
        sessionId: Long,
    ) {
        if (sessionId != queueSessionId) return
        val additions =
            songs
                .asSequence()
                .filterNot(::isSongBlocked)
                .filter { it.id !in queuedSongIds }
                .distinctBy { it.id }
                .toList()
        additions.chunked(QUEUE_APPEND_BATCH_SIZE).forEach { batch ->
            if (sessionId != queueSessionId) return
            player.addToQueue(
                items = batch.map(::buildQueuePlaceholderMediaItem),
                songs = batch,
            )
            batch.forEach { registerQueuedSong(it.id) }
        }
        if (additions.isNotEmpty()) {
            triggerQueuePrefetch(reason = "automotive-pinned-playlist-continuation")
        }
    }

    private fun ensureMediaSessionQueueRequestCurrent(
        requestId: Long,
        originalQueueSessionId: Long,
    ) {
        if (requestId != mediaSessionQueueRequestId || originalQueueSessionId != queueSessionId) {
            throw kotlinx.coroutines.CancellationException("Queue was replaced")
        }
    }

    private suspend fun prepareAddedSessionItems(mediaItems: List<MediaItem>): List<MediaItem> {
        val sessionId = queueSessionId
        val songs = resolveRequestedSongs(mediaItems).map { it.song }
        val prepared = mutableListOf<Pair<SongItem, MediaItem>>()
        songs.forEach { song ->
            val result = withQueueLoading { fetchPlaybackResource(song) }
            if (sessionId != queueSessionId) throw kotlinx.coroutines.CancellationException("Queue was replaced")
            result.resource?.let { resource ->
                prepared += song to buildStreamMediaItem(song, resource)
            }
        }
        player.rememberExternalQueueSongs(
            songs = prepared.map { it.first },
            items = prepared.map { it.second },
        )
        prepared.forEach { registerQueuedSong(it.first.id) }
        return prepared.map { it.second }
    }

    private fun persistedPlaybackState(): PersistPlayerState? {
        if (!Settings.shared.persistentQueue) return null
        val rawState = Settings.shared.persistentPlaybackState.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            persistenceJson.decodeFromString(PersistPlayerState.serializer(), rawState)
        }.getOrNull()?.takeIf { it.queueSongs.isNotEmpty() }
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        savePersistedPlaybackSnapshot()
        if (Settings.shared.stopMusicOnTaskClear) {
            stopPlayback()
            stopSelf()
        } else if (!player.isPlaying.value) {
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    private val screenStateReceiver =
        object : android.content.BroadcastReceiver() {
            override fun onReceive(
                context: android.content.Context,
                intent: Intent,
            ) {
                when (intent.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        Timber.tag("DiscordSvc").i("SCREEN_OFF")
                    }

                    Intent.ACTION_SCREEN_ON -> {
                        Timber.tag("DiscordSvc").i("SCREEN_ON")
                        syncDiscordState()
                    }
                }
            }
        }

    private fun syncDiscordState() {
        if (!discordRpcEnabled) return

        val songId = player.currentSong.value?.id
        if (songId == null) {
            Timber.tag("DiscordSvc").d("syncDiscordState: no song, clearing presence")
            DiscordRpcManager.clear()
            return
        }

        if (!DiscordRpcManager.isReady()) {
            val token = DiscordRpcManager.getAccessToken()
            val now = System.currentTimeMillis()
            if (token != null && (now - lastDiscordReconnectAttemptAtMs) > 30_000L) {
                lastDiscordReconnectAttemptAtMs = now
                Timber.tag("DiscordSvc").i("syncDiscordState: not ready, attempting reconnect")
                discordScope.launch {
                    if (!DiscordRpcManager.isInitialized()) {
                        DiscordRpcManager.init(GlobalYouTube.client)
                    }
                    DiscordRpcManager.reconnectWithToken(token)
                }
            }
            return
        }

        val isPlaying = player.isPlaying.value
        if (DiscordRpcManager.isShowingSong(songId, isPlaying)) {
            Timber.tag("DiscordSvc").d("syncDiscordState: dedup, already showing songId=%s isPlaying=%s", songId, isPlaying)
            return
        }

        discordScope.launch {
            val song = player.currentSong.value ?: return@launch
            val freshIsPlaying = player.isPlaying.value
            updateDiscordRPC(song, freshIsPlaying)
        }
    }

    private suspend fun updateDiscordRPC(
        song: SongItem,
        isPlaying: Boolean,
    ) {
        if (!DiscordRpcManager.isReady()) {
            Timber.tag("DiscordSvc").w("updateDiscordRPC: skipping — not ready")
            return
        }
        if (!discordRpcEnabled) {
            Timber.tag("DiscordSvc").w("updateDiscordRPC: skipping — RPC disabled")
            return
        }

        Timber.tag("DiscordSvc").i("updateDiscordRPC: songId=%s, isPlaying=%s", song.id, isPlaying)

        val (currentPosition, speed) =
            withContext(Dispatchers.Main) {
                player.currentPosition.value to (player.exoPlayerInstance?.playbackParameters?.speed ?: 1.0f)
            }
        val adjustedTime = (currentPosition / speed).toLong()
        val now = System.currentTimeMillis()
        val startTime = if (isPlaying) now - adjustedTime else 0L
        val durationMs = song.duration?.times(1000L)
        val remainingMs = durationMs?.minus(currentPosition)?.coerceAtLeast(0L)
        val adjustedRemainingMs = remainingMs?.let { (it / speed).toLong() }
        val endTime = if (isPlaying && adjustedRemainingMs != null) now + adjustedRemainingMs else null

        val artistName = song.artists.joinToString { it.name }.ifEmpty { DiscordDefaults.UNKNOWN_ARTIST }
        val albumName = song.album?.name
        val songTitle =
            if (speed != 1.0f) {
                "${song.title} [${String.format(Locale.ROOT, "%.2fx", speed)}]"
            } else {
                song.title
            }
        val artistThumbnail = song.artists.firstOrNull()?.thumbnail

        Timber.tag("DiscordSvc").d(
            "updateDiscordRPC: hasArtistThumbnail=%s, artistCount=%d",
            artistThumbnail != null,
            song.artists.size,
        )

        val settings = Settings.shared
        val advancedMode = settings.discordAdvancedMode
        val activityType = settings.discordActivityType.toIntOrNull() ?: DiscordActivity.TYPE_LISTENING
        val activityName = settings.discordActivityName
        val stateTemplate = settings.discordStateTemplate
        val detailsTemplate = settings.discordDetailsTemplate
        val btn1Enabled = settings.discordButton1Enabled
        val btn1Label = settings.discordButton1Text
        val btn1Url = settings.discordButton1Url
        val btn2Enabled = settings.discordButton2Enabled
        val btn2Label = settings.discordButton2Text
        val btn2Url = settings.discordButton2Url

        val activity =
            DiscordActivityBuilder.build(
                song = song,
                artistName = artistName,
                albumName = albumName,
                artistThumbnail = artistThumbnail,
                songTitle = songTitle,
                startTimestamp = startTime,
                endTimestamp = endTime,
                advancedMode = advancedMode,
                activityType = activityType,
                activityName = activityName,
                stateTemplate = stateTemplate,
                detailsTemplate = detailsTemplate,
                btn1Enabled = btn1Enabled,
                btn1Label = btn1Label,
                btn1Url = btn1Url,
                btn2Enabled = btn2Enabled,
                btn2Label = btn2Label,
                btn2Url = btn2Url,
            )

        val presenceStatus = PresenceStatus.Online

        DiscordRpcManager.setActivity(
            activity,
            songId = song.id,
            isPlaying = isPlaying,
            status = presenceStatus,
        )

        val thumbnailResult = fetchArtistThumbnail(song)
        if (thumbnailResult != null && DiscordRpcManager.isReady() && discordRpcEnabled) {
            Timber.tag("DiscordSvc").i("updateDiscordRPC: updating with fetched thumbnail")

            val (freshPosition, freshSpeed, freshIsPlaying) =
                withContext(Dispatchers.Main.immediate) {
                    Triple(
                        player.currentPosition.value,
                        player.exoPlayerInstance?.playbackParameters?.speed ?: 1.0f,
                        player.isPlaying.value,
                    )
                }
            val freshAdjustedTime = (freshPosition / freshSpeed).toLong()
            val freshNow = System.currentTimeMillis()
            val freshStartTime = if (freshIsPlaying) freshNow - freshAdjustedTime else 0L
            val freshDurationMs = song.duration?.times(1000L)
            val freshRemainingMs = freshDurationMs?.minus(freshPosition)?.coerceAtLeast(0L)
            val freshAdjustedRemainingMs = freshRemainingMs?.let { (it / freshSpeed).toLong() }
            val freshEndTime = if (freshIsPlaying && freshAdjustedRemainingMs != null) freshNow + freshAdjustedRemainingMs else null

            val fetchedActivity =
                DiscordActivityBuilder.build(
                    song = song,
                    artistName = thumbnailResult.artistName,
                    albumName = albumName,
                    artistThumbnail = thumbnailResult.thumbnailUrl,
                    songTitle = songTitle,
                    startTimestamp = freshStartTime,
                    endTimestamp = freshEndTime,
                    advancedMode = advancedMode,
                    activityType = activityType,
                    activityName = activityName,
                    stateTemplate = stateTemplate,
                    detailsTemplate = detailsTemplate,
                    btn1Enabled = btn1Enabled,
                    btn1Label = btn1Label,
                    btn1Url = btn1Url,
                    btn2Enabled = btn2Enabled,
                    btn2Label = btn2Label,
                    btn2Url = btn2Url,
                )

            DiscordRpcManager.setActivity(
                fetchedActivity,
                songId = song.id,
                isPlaying = freshIsPlaying,
                status = presenceStatus,
            )
        }
    }

    private data class ThumbnailResult(
        val thumbnailUrl: String,
        val artistName: String,
    )

    private suspend fun fetchArtistThumbnail(song: SongItem): ThumbnailResult? {
        val artist = song.artists.firstOrNull()
        if (artist == null) {
            Timber.tag("DiscordSvc").d("fetchArtistThumbnail: no artists")
            return null
        }
        if (artist.thumbnail != null) {
            Timber.tag("DiscordSvc").d("fetchArtistThumbnail: inline thumbnail available")
            return null
        }

        val artistId = artist.id
        if (artistId == null) {
            Timber.tag("DiscordSvc").d("fetchArtistThumbnail: no artist id")
            return null
        }
        val browseId =
            when {
                !artistId.startsWith("LA") && !artistId.startsWith("FEmusic_library_privately_owned") -> {
                    artistId
                }

                else -> {
                    Timber.tag("DiscordSvc").d("fetchArtistThumbnail: local artist id, skipping")
                    null
                }
            } ?: return null

        discordArtistThumbnailCache[browseId]?.let {
            Timber.tag("DiscordSvc").d("fetchArtistThumbnail: cache hit")
            return it
        }
        if (discordArtistThumbnailMisses.contains(browseId)) {
            Timber.tag("DiscordSvc").d("fetchArtistThumbnail: cached miss")
            return null
        }

        Timber.tag("DiscordSvc").d("fetchArtistThumbnail: fetching")

        return try {
            val storedThumbnail =
                withContext(Dispatchers.IO) {
                    database.dao().getArtistById(artistId)?.thumbnailUrl
                        ?: database.dao().artistByName(artist.name)?.thumbnailUrl
                }
            if (!storedThumbnail.isNullOrEmpty()) {
                val result = ThumbnailResult(storedThumbnail, artist.name)
                cacheDiscordArtistThumbnail(browseId, result)
                Timber.tag("DiscordSvc").d("fetchArtistThumbnail: using stored thumbnail")
                return result
            }

            Timber.tag("DiscordSvc").d("fetchArtistThumbnail: calling artist endpoint")
            val artistPage =
                withContext(Dispatchers.IO) {
                    GlobalYouTubeRepository.instance.getArtist(browseId)
                }
            val header = artistPage.sections["header"]?.firstOrNull()
            val artistItem = header as? ArtistItem
            val thumbnail = artistItem?.thumbnail?.resize()
            if (thumbnail != null) {
                val result = ThumbnailResult(thumbnail, artist.name)
                cacheDiscordArtistThumbnail(browseId, result)
                Timber.tag("DiscordSvc").i("fetchArtistThumbnail: got thumbnail")
                result
            } else {
                Timber.tag("DiscordSvc").d(
                    "fetchArtistThumbnail: no thumbnail in artist page header (header=%s, item=%s)",
                    header?.javaClass?.simpleName,
                    artistItem?.javaClass?.simpleName,
                )
                cacheDiscordArtistThumbnailMiss(browseId)
                null
            }
        } catch (_: Exception) {
            Timber.tag("DiscordSvc").w("fetchArtistThumbnail: failed")
            null
        }
    }

    private fun cacheDiscordArtistThumbnail(
        browseId: String,
        result: ThumbnailResult,
    ) {
        discordArtistThumbnailMisses.remove(browseId)
        discordArtistThumbnailCache[browseId] = result
        trimDiscordArtistThumbnailCache()
    }

    private fun cacheDiscordArtistThumbnailMiss(browseId: String) {
        discordArtistThumbnailMisses.add(browseId)
        trimDiscordArtistThumbnailCache()
    }

    private fun trimDiscordArtistThumbnailCache() {
        while (discordArtistThumbnailCache.size > DISCORD_ARTIST_THUMBNAIL_CACHE_SIZE) {
            discordArtistThumbnailCache.keys.firstOrNull()?.let(discordArtistThumbnailCache::remove) ?: break
        }
        var retainedMisses = 0
        for (browseId in discordArtistThumbnailMisses) {
            if (retainedMisses < DISCORD_ARTIST_THUMBNAIL_CACHE_SIZE) {
                retainedMisses++
            } else {
                discordArtistThumbnailMisses.remove(browseId)
            }
        }
    }

    private fun initializeDiscord() {
        if (discordRuntimeInitialized) return
        discordRuntimeInitialized = true

        if (!DiscordRpcManager.isInitialized()) {
            DiscordRpcManager.init(GlobalYouTube.client)
        }

        val intentFilter =
            android.content.IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
        registerReceiver(screenStateReceiver, intentFilter)

        startDiscordCollectors()
        startDiscordPeriodicPoll()
    }

    private fun startDiscordPreferenceWatcher() {
        discordPreferenceJob?.cancel()
        discordPreferenceJob =
            discordScope.launch {
                var lastEnabled = Settings.shared.enableDiscordIntegration
                while (isActive) {
                    delay(1000.milliseconds)
                    val enabled = Settings.shared.enableDiscordIntegration
                    if (enabled != lastEnabled) {
                        lastEnabled = enabled
                        Timber.tag("DiscordSvc").i(
                            "RPC toggle: enabled=%s, isReady=%s, hasToken=%s",
                            enabled,
                            DiscordRpcManager.isReady(),
                            DiscordRpcManager.getAccessToken() != null,
                        )
                        discordRpcEnabled = enabled
                        if (enabled) {
                            withContext(Dispatchers.Main.immediate) { initializeDiscord() }
                            if (DiscordRpcManager.isReady()) {
                                syncDiscordState()
                            } else if (DiscordRpcManager.getAccessToken() != null) {
                                discordScope.launch {
                                    DiscordRpcManager.reconnectWithToken(DiscordRpcManager.getAccessToken()!!)
                                }
                            }
                        } else {
                            withContext(Dispatchers.Main.immediate) { stopDiscordRuntime() }
                        }
                    }
                }
            }
    }

    private fun startDiscordCollectors() {
        discordCollectorJobs.forEach { it.cancel() }
        discordCollectorJobs.clear()

        discordCollectorJobs +=
            discordScope.launch {
                DiscordRpcManager.accessTokenFlow.collectLatest { token ->
                    Timber.tag("DiscordSvc").i(
                        "Token change: hasToken=%s, initialized=%s, authorized=%s, enabled=%s",
                        token != null,
                        DiscordRpcManager.isInitialized(),
                        DiscordRpcManager.isAuthorized(),
                        discordRpcEnabled,
                    )
                    if (token == null) {
                        if (DiscordRpcManager.isReady()) {
                            DiscordRpcManager.disconnect()
                        }
                        return@collectLatest
                    }
                    if (!discordRpcEnabled) return@collectLatest
                    if (!DiscordRpcManager.isInitialized()) {
                        DiscordRpcManager.init(GlobalYouTube.client)
                    }
                    if (!DiscordRpcManager.isAuthorized()) {
                        DiscordRpcManager.reconnectWithToken(token)
                    }
                }
            }

        discordCollectorJobs +=
            discordScope.launch {
                DiscordRpcManager.connectionStatus.collect { status ->
                    Timber.tag("DiscordSvc").i(
                        "Status change: %s (discordRpcEnabled=%s, playing=%s)",
                        status,
                        discordRpcEnabled,
                        player.isPlaying.value,
                    )
                    if (status == DiscordRpcManager.Status.Connected && discordRpcEnabled) {
                        syncDiscordState()
                    }
                }
            }

        discordCollectorJobs +=
            discordScope.launch {
                DiscordRpcManager.settingsChanged.collect {
                    if (discordRpcEnabled && DiscordRpcManager.isReady()) {
                        syncDiscordState()
                    }
                }
            }
    }

    private fun startDiscordPeriodicPoll() {
        discordPeriodicPollJob?.cancel()
        discordPeriodicPollJob =
            discordScope.launch {
                while (isActive) {
                    delay(DISCORD_SYNC_POLL_INTERVAL_MS.milliseconds)
                    syncDiscordState()
                }
            }
    }

    private fun stopDiscordRuntime() {
        if (!discordRuntimeInitialized) return
        discordPeriodicPollJob?.cancel()
        discordPeriodicPollJob = null
        discordCollectorJobs.forEach { it.cancel() }
        discordCollectorJobs.clear()
        try {
            unregisterReceiver(screenStateReceiver)
        } catch (_: Exception) {
        }
        if (DiscordRpcManager.isReady()) {
            DiscordRpcManager.disconnect()
        }
        DiscordRpcManager.destroy()
        discordRuntimeInitialized = false
    }

    private fun cleanupDiscord() {
        discordPreferenceJob?.cancel()
        stopDiscordRuntime()
    }

    override fun onDestroy() {
        isRunning = false
        super.onDestroy()
        savePersistedPlaybackSnapshot()
        playbackPersistenceJob?.cancel()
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
        sleepTimerController.onDestroy()
        audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
        unregisterSmartNetworkCallback()
        discordScope.cancel()
        serviceScope.cancel()
        mediaController?.release()
        mediaController = null
        mediaSession?.release()
        mediaSession = null
        player.release()
    }

    fun stopPlayback() {
        resetQueueSession(queueTitle = null, finite = false)
        Settings.shared.androidMiniPlayerVisible = false
        player.stop()
        Settings.shared.persistentPlaybackState = ""
        updateWidgetsNow()
    }

    suspend fun startPlaybackClientBenchmarkCase(
        probe: PlaybackClientBenchmarkProbe,
        clientId: String,
        observer: PlaybackClientBenchmarkObserver,
    ): PlaybackClientBenchmarkResolved {
        val option = requireNotNull(PlaybackClientCatalog.find(clientId)) { "Unknown playback client" }
        check(playbackClientBenchmarkActive) { "Playback benchmark was not started" }
        playbackClientBenchmarkObserver = observer
        playbackClientBenchmarkOverrideId = option.id
        Settings.shared.androidMiniPlayerVisible = true
        resetQueueSession(queueTitle = null, finite = true)
        player.stop()
        player.clearSabrTelemetry(probe.song.id)
        player.showPendingPlayback(listOf(probe.song))

        val hints =
            probe.song
                .toContentHints()
                .copy(
                    isKidsContent = probe.isKidsContent,
                    isAgeRestricted = probe.isAgeRestricted,
                    playbackClientOverrideId = option.id,
                )
        playbackClientBenchmarkHints = hints
        streamResolver.clearPlaybackFailures(probe.song.id)
        val resource = streamResolver.refresh(probe.song.id, hints, resolveAudioQuality())
        check(playbackClientBenchmarkActive && playbackClientBenchmarkObserver === observer) {
            "Playback benchmark was cancelled"
        }
        player.play(probe.song, resource)
        Timber.tag(PLAYBACK_CLIENT_BENCHMARK_TAG).i(
            "case resolved requested=%s videoId=%s actualClient=%s actualProfile=%s transport=%s",
            option.id,
            probe.song.id,
            resource.clientName,
            resource.profileId,
            if (resource.isSabr) "SABR" else "DIRECT",
        )
        return PlaybackClientBenchmarkResolved(
            requestedClientId = option.id,
            actualClientName = resource.clientName,
            actualProfileId = resource.profileId,
            isSabr = resource.isSabr,
        )
    }

    fun beginPlaybackClientBenchmark() {
        if (playbackClientBenchmarkActive) return
        preBenchmarkPlaybackState = currentPlaybackSnapshot()
        preBenchmarkMiniPlayerVisible = Settings.shared.androidMiniPlayerVisible
        preBenchmarkPendingContinuePlayback = Settings.shared.pendingContinuePlayback
        scrobbleManager.onPlayerStateChanged(false, null)
        playbackClientBenchmarkActive = true
        playbackClientBenchmarkObserver = null
        playbackClientBenchmarkOverrideId = null
        playbackClientBenchmarkHints = null
    }

    fun finishPlaybackClientBenchmarkCase() {
        playbackClientBenchmarkObserver = null
        playbackClientBenchmarkOverrideId = null
        playbackClientBenchmarkHints = null
        resetQueueSession(queueTitle = null, finite = true)
        player.stop()
        player.clearSabrSeekState()
    }

    suspend fun finishPlaybackClientBenchmark() {
        if (!playbackClientBenchmarkActive) return
        val previousState = preBenchmarkPlaybackState
        val previousMiniPlayerVisible = preBenchmarkMiniPlayerVisible
        val previousPendingContinuePlayback = preBenchmarkPendingContinuePlayback
        var restored = false
        try {
            finishPlaybackClientBenchmarkCase()
            kotlinx.coroutines.yield()
            scrobbleManager.onPlayerStateChanged(false, null)
            Settings.shared.androidMiniPlayerVisible = previousMiniPlayerVisible && previousState != null
            if (previousState != null) {
                restorePlaybackState(
                    state = previousState,
                    allowResumePrompt = previousPendingContinuePlayback,
                    awaitQueuePopulation = true,
                )
            } else {
                updateWidgetsNow()
            }
            restored = true
        } finally {
            playbackClientBenchmarkActive = false
            preBenchmarkPlaybackState = null
            preBenchmarkMiniPlayerVisible = false
            preBenchmarkPendingContinuePlayback = false
            scrobbleManager.onPlayerStateChanged(player.isPlaying.value, player.currentSong.value)
            if (restored) savePersistedPlaybackSnapshot()
            updateWidgetsNow()
        }
    }

    fun startSleepTimer(
        durationMs: Long,
        fadeOut: Boolean,
    ) {
        sleepTimerController.start(durationMs, fadeOut)
    }

    fun stopAfterCurrentSong(fadeOut: Boolean) {
        sleepTimerController.stopAfterCurrentSong(fadeOut)
    }

    fun cancelSleepTimer() {
        sleepTimerController.cancel()
    }

    fun applyAudioPreferences() {
        player.applyAudioPreferences()
    }

    private fun toggleWidgetPlayback() {
        if (player.isPlaying.value) {
            player.pause()
        } else {
            player.resume()
        }
        updateWidgetsNow()
    }

    private fun toggleWidgetLike() {
        val song = player.currentSong.value ?: return
        SongLikeState.toggleLike(song)
        serviceScope.launch {
            updateWidgetsSnapshot()
        }
    }

    private fun playWidgetTarget(intent: Intent?) {
        val targetType = intent?.getStringExtra(PlaylistWidgetReceiver.EXTRA_TARGET_TYPE)
        val targetId = intent?.getStringExtra(PlaylistWidgetReceiver.EXTRA_TARGET_ID)
        val targetTitle = intent?.getStringExtra(PlaylistWidgetReceiver.EXTRA_TARGET_TITLE)
        serviceScope.launch {
            val songs = withContext(Dispatchers.IO) { loadWidgetTargetSongs(targetType, targetId) }
            if (songs.isEmpty()) {
                showPlaybackErrorToast(getString(R.string.playback_no_playable_songs))
            } else {
                playQueue(songs, queueTitle = targetTitle, finite = true)
            }
        }
    }

    private suspend fun loadWidgetTargetSongs(
        targetType: String?,
        targetId: String?,
    ): List<SongItem> {
        val dao = database.dao()
        return when (targetType) {
            PlaylistWidgetReceiver.TARGET_TYPE_LOCAL -> {
                targetId
                    ?.let { dao.playlistSongs(it).first().map { playlistSong -> playlistSong.song.toSongItem() } }
                    .orEmpty()
            }

            PlaylistWidgetReceiver.TARGET_TYPE_ONLINE -> {
                targetId
                    ?.let { GlobalYouTubeRepository.instance.getPlaylist(it).playlistSongs() }
                    .orEmpty()
            }

            PlaylistWidgetReceiver.TARGET_TYPE_LIKED -> {
                SongLikeState.likedSongs.ifEmpty {
                    dao.likedSongsByCreateDateAsc().first().map { it.toSongItem() }
                }
            }

            PlaylistWidgetReceiver.TARGET_TYPE_DOWNLOADED -> {
                dao.downloadedSongsByCreateDateAsc().first().map { it.toSongItem() }
            }

            PlaylistWidgetReceiver.TARGET_TYPE_TOP -> {
                dao
                    .mostPlayedSongs(
                        fromTimeStamp = 0L,
                        limit =
                            targetId?.toIntOrNull() ?: Settings.shared.topListLength
                                .toInt()
                                .coerceAtLeast(1),
                        offset = 0,
                        toTimeStamp = Clock.System.now().toEpochMilliseconds(),
                    ).first()
                    .map { it.toSongItem() }
            }

            else -> {
                emptyList()
            }
        }
    }

    private fun startWidgetUpdates() {
        serviceScope.launch {
            combine(player.currentSong, player.isPlaying, player.duration) { song, isPlaying, duration ->
                Triple(song, isPlaying, duration)
            }.distinctUntilChanged()
                .collectLatest { updateWidgetsSnapshot() }
        }
        serviceScope.launch {
            while (isActive) {
                delay(15_000.milliseconds)
                if (player.currentSong.value != null && player.isPlaying.value) {
                    updateWidgetsSnapshot()
                }
            }
        }
    }

    private fun updateWidgetsNow() {
        serviceScope.launch { updateWidgetsSnapshot() }
    }

    private suspend fun updateWidgetsSnapshot() {
        val song = player.currentSong.value
        val presentation =
            widgetPlaybackMapper.map(
                WidgetPlaybackSnapshot(
                    song = song,
                    isPlaying = player.isPlaying.value,
                    duration = player.duration.value,
                    currentPosition = player.currentPosition.value,
                    artworkUrl = player.effectiveArtworkUrl.value,
                    isLiked = song?.id?.let { SongLikeState.isLiked(it) } == true,
                ),
            )
        widgetManager.updateWidgets(
            title = presentation.title,
            artist = presentation.artist,
            artworkUri = presentation.artworkUri,
            isPlaying = presentation.isPlaying,
            isLiked = presentation.isLiked,
            duration = presentation.duration,
            currentPosition = presentation.currentPosition,
        )
    }

    private fun startPlaybackPersistence() {
        playbackPersistenceJob?.cancel()
        playbackPersistenceJob =
            serviceScope.launch {
                while (isActive) {
                    delay(PLAYBACK_PERSIST_INTERVAL_MS.milliseconds)
                    savePersistedPlaybackSnapshot()
                }
            }
    }

    private fun savePersistedPlaybackSnapshot() {
        if (isRestoringPlayback) return
        if (playbackClientBenchmarkActive) return

        if (!Settings.shared.persistentQueue) {
            Settings.shared.persistentPlaybackState = ""
            return
        }

        val state = currentPlaybackSnapshot()
        if (state == null) {
            Settings.shared.persistentPlaybackState = ""
            return
        }
        Settings.shared.persistentPlaybackState = persistenceJson.encodeToString(PersistPlayerState.serializer(), state)
    }

    private fun currentPlaybackSnapshot(): PersistPlayerState? {
        val songs = persistedSnapshotSongs()
        val exoPlayer = player.exoPlayerInstance
        if (songs.isEmpty() || exoPlayer == null || exoPlayer.mediaItemCount == 0) return null
        val currentIndex = exoPlayer.currentMediaItemIndex.coerceAtLeast(0)
        return PersistPlayerState(
            playWhenReady = exoPlayer.playWhenReady,
            repeatMode = exoPlayer.repeatMode,
            shuffleModeEnabled = exoPlayer.shuffleModeEnabled,
            volume = exoPlayer.volume,
            currentPosition = snapshotPersistedPosition(),
            currentMediaItemIndex = currentIndex.coerceAtMost(songs.lastIndex),
            playbackState = exoPlayer.playbackState,
            queueTitle = _queueTitle.value,
            queueSongs = songs,
        )
    }

    private fun restorePersistedPlayback() {
        if (!Settings.shared.persistentQueue) {
            Settings.shared.pendingContinuePlayback = false
            return
        }

        val rawState =
            Settings.shared.persistentPlaybackState.takeIf { it.isNotBlank() } ?: run {
                Settings.shared.pendingContinuePlayback = false
                return
            }
        val state =
            runCatching {
                persistenceJson.decodeFromString(PersistPlayerState.serializer(), rawState)
            }.getOrElse { error ->
                Timber.tag(TAG).w(error, "Failed to decode persisted playback state")
                Settings.shared.pendingContinuePlayback = false
                Settings.shared.persistentPlaybackState = ""
                return
            }

        if (state.queueSongs.isEmpty()) {
            Settings.shared.pendingContinuePlayback = false
            Settings.shared.persistentPlaybackState = ""
            return
        }
        serviceScope.launch {
            restorePlaybackState(state, allowResumePrompt = true)
        }
    }

    private suspend fun restorePlaybackState(
        state: PersistPlayerState,
        allowResumePrompt: Boolean,
        awaitQueuePopulation: Boolean = false,
    ) {
        val shouldResumePlayback = shouldResumePersistedPlayback(state.playWhenReady, state.playbackState)
        val shouldPromptBeforeResume = allowResumePrompt && Settings.shared.promptContinuePlayback && shouldResumePlayback
        Settings.shared.pendingContinuePlayback = shouldPromptBeforeResume

        isRestoringPlayback = true
        try {
            val sessionId = resetQueueSession(queueTitle = state.queueTitle, finite = true)
            val queueStart = SystemClock.elapsedRealtime()
            val seed = withQueueLoading { resolveQueueSeed(state.queueSongs, state.currentMediaItemIndex) }

            if (seed == null || sessionId != queueSessionId) {
                Settings.shared.pendingContinuePlayback = false
                Settings.shared.persistentPlaybackState = ""
                return
            }

            recommendationSeedSongId = seed.song.id
            registerQueuedSong(seed.song.id)
            player.playQueueItems(
                items = listOf(seed.mediaItem),
                songs = listOf(seed.song),
                startIndex = 0,
                startPositionMs =
                    if (seed.originalIndex == state.currentMediaItemIndex) {
                        restoredPlaybackPosition(state.currentPosition, state.playbackState)
                    } else {
                        0L
                    },
                playWhenReady = shouldResumePlayback && !shouldPromptBeforeResume,
            )

            player.setVolume((state.volume.coerceIn(0f, 1f) * 100).toInt())
            if (Settings.shared.rememberShuffleAndRepeat) {
                player.setRepeatMode(state.repeatMode)
                player.setShuffleModeEnabled(state.shuffleModeEnabled)
            }

            queuePopulationJob?.cancel()
            queuePopulationJob =
                serviceScope.launch {
                    withQueueLoading {
                        isPopulatingInitialQueue = true
                        try {
                            appendRemainingQueueItems(
                                songs = state.queueSongs,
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
                        reason = "restore-initial-population",
                    )
                }
            if (awaitQueuePopulation) queuePopulationJob?.join()
        } finally {
            isRestoringPlayback = false
        }
    }

    fun playSong(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        if (isSongBlocked(song)) {
            Timber.tag(TAG).d("playSong ignored blocked songId=%s", song.id)
            return
        }
        Settings.shared.androidMiniPlayerVisible = true
        resetShuffleForNewQueue()
        val sessionId =
            resetQueueSession(
                seedSongId = song.id,
                queueTitle = getString(R.string.song_mix_title, song.title),
                recommendationSource = QUEUE_SOURCE_AUTO_MIX,
            )
        registerQueuedSong(song.id)
        player.play(song, resource)
        scheduleSmartVideoUpgrade(song, resource)
        bootstrapRecommendationsForSession(
            sessionId = sessionId,
            seedSongId = song.id,
            reason = "playSong(resource)",
            initializeFullMix = true,
        )
    }

    fun playSong(
        song: SongItem,
        url: String,
    ) {
        if (isSongBlocked(song)) {
            Timber.tag(TAG).d("playSong ignored blocked songId=%s", song.id)
            return
        }
        Settings.shared.androidMiniPlayerVisible = true
        resetShuffleForNewQueue()
        val sessionId =
            resetQueueSession(
                seedSongId = song.id,
                queueTitle = getString(R.string.song_mix_title, song.title),
                recommendationSource = QUEUE_SOURCE_AUTO_MIX,
            )
        if (url.isBlank()) {
            player.stop()
            player.showPendingPlayback(listOf(song))
            serviceScope.launch {
                val result = withQueueLoading { fetchPlaybackResource(song) }
                if (sessionId != queueSessionId) return@launch
                if (result.resource != null) {
                    player.play(song, result.resource)
                    scheduleSmartVideoUpgrade(song, result.resource)
                    registerQueuedSong(song.id)
                    bootstrapRecommendationsForSession(
                        sessionId = sessionId,
                        seedSongId = song.id,
                        reason = "playSong(resolve)",
                        initializeFullMix = true,
                    )
                } else {
                    stopPlayback()
                    Timber.tag(TAG).w("playSong resolve failed songId=%s", song.id)
                    result.failure?.let { failure ->
                        PlaybackErrorReporter.report(
                            error = failure,
                            context =
                                PlaybackErrorContext(
                                    stage = "stream_resolve_direct",
                                    videoId = song.id,
                                    recovered = false,
                                    song = song,
                                ),
                        )
                    }
                    showPlaybackErrorToast(result.errorReason ?: getString(R.string.playback_unable_to_play_track))
                }
            }
        } else {
            val resource =
                PlaybackResource(
                    videoId = song.id,
                    url = url,
                    headers = emptyMap(),
                    loudnessDb = null,
                    expiresAt = null,
                )
            // Legacy path: wrap plain URL into a minimal PlaybackResource
            player.play(song, resource)
            registerQueuedSong(song.id)
            bootstrapRecommendationsForSession(
                sessionId = sessionId,
                seedSongId = song.id,
                reason = "playSong(legacyUrl)",
                initializeFullMix = true,
            )
        }
    }

    fun changeMusicVideoResolution(quality: MusicVideoQuality) {
        val song = player.currentSong.value ?: return
        if (!song.isVideoSong) return
        smartVideoUpgradeJob?.cancel()
        manualVideoResolutionJob?.cancel()
        val generation = player.currentPlaybackGeneration
        val target = player.currentPlaybackTarget() ?: return
        manualVideoResolutionJob =
            serviceScope.launch {
                try {
                    val resource =
                        withContext(Dispatchers.IO) {
                            streamResolver.resolve(
                                song.id,
                                song.toContentHints().copy(videoQuality = quality),
                                resolveAudioQuality(),
                            )
                        }
                    if (player.currentSong.value?.id != song.id || player.currentPlaybackGeneration != generation) return@launch
                    if (!resource.hasVideo) {
                        Timber.tag(TAG).w(
                            "manual music-video resolution unavailable songId=%s quality=%s",
                            song.id,
                            quality,
                        )
                        return@launch
                    }
                    if (player.replaceCurrentResource(target, song, resource)) {
                        Settings.shared.musicVideoQuality = quality
                        if (quality == MusicVideoQuality.SMART) scheduleSmartVideoUpgrade(song, resource)
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(TAG).w(e, "manual music-video resolution change failed songId=%s quality=%s", song.id, quality)
                }
            }
    }

    fun toggleVideoMode() {
        when (videoModeState) {
            is VideoModeState.Active -> {
                startRestoreOriginalTrack()
            }

            is VideoModeState.Resolving -> {
                return
            }

            VideoModeState.Idle -> {
                if (player.currentSong.value?.isOfficialMusicVideo == true) startSwitchMusicVideoToTrack() else startEnterVideoMode()
            }
        }
    }

    private fun startSwitchMusicVideoToTrack() {
        val video = player.currentSong.value ?: return
        if (!video.isOfficialMusicVideo) return
        val index = player.currentMediaItemIndex
        if (index < 0) return
        videoModeResolveJob?.cancel()
        val myGeneration = ++videoModeGeneration
        videoModeState = VideoModeState.Resolving(null)
        videoModeResolveJob =
            serviceScope.launch {
                try {
                    val trackResult = musicVideoResolver.resolveMusicTrack(video)
                    val track =
                        when (trackResult) {
                            is MusicTrackResult.Found -> {
                                trackResult.song
                            }

                            MusicTrackResult.NotFound -> {
                                showPlaybackErrorToast(getString(R.string.music_track_not_found))
                                return@launch
                            }

                            MusicTrackResult.Error -> {
                                showPlaybackErrorToast(getString(R.string.music_track_lookup_failed))
                                return@launch
                            }
                        }
                    if (!isCurrentVideoModeTarget(video, index)) return@launch
                    val resource = fetchPlaybackResource(track).resource
                    if (resource == null) {
                        showPlaybackErrorToast(getString(R.string.playback_unable_to_play_track))
                        return@launch
                    }
                    if (!isCurrentVideoModeTarget(video, index)) return@launch
                    val sourcePositionMs = player.currentPosition.value
                    val mappedPositionMs = trackResult.positionMap?.mappedPosition(sourcePositionMs)
                    val positionMs =
                        mappedPositionMs ?: sourcePositionMs
                    logCounterpartPositionMapping(
                        direction = "video_to_track",
                        source = trackResult.source,
                        sourceVideoId = video.id,
                        targetVideoId = track.id,
                        sourcePositionMs = sourcePositionMs,
                        targetPositionMs = positionMs,
                        mapped = mappedPositionMs != null,
                        segmentCount = trackResult.positionMap?.segments?.size ?: 0,
                    )
                    player.replaceQueueItem(index, buildStreamMediaItem(track, resource), track)
                    reloadCurrentItemAt(index, clampToDuration(track, positionMs))
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(TAG).w(e, "switch music video to track failed videoId=%s", video.id)
                    showPlaybackErrorToast(getString(R.string.playback_unable_to_play_track))
                } finally {
                    if (myGeneration == videoModeGeneration && videoModeState is VideoModeState.Resolving) {
                        videoModeState = VideoModeState.Idle
                    }
                }
            }
    }

    private fun clampToDuration(
        song: SongItem,
        positionMs: Long,
    ): Long {
        val durationMs = song.duration?.times(1000L)?.takeIf { it > 0 } ?: return positionMs
        return if (positionMs < durationMs) positionMs else 0L
    }

    private fun startEnterVideoMode() {
        val song = player.currentSong.value ?: return
        if (!song.canSwitchToMusicVideo) return
        val index = player.currentMediaItemIndex
        if (index < 0) return
        val originalResource = player.currentPlaybackResource.value ?: return

        videoModeResolveJob?.cancel()
        val myGeneration = ++videoModeGeneration
        videoModeState = VideoModeState.Resolving(null)
        videoModeResolveJob =
            serviceScope.launch {
                try {
                    val videoResult = resolveMusicVideoOrNull(song) ?: return@launch
                    val videoId = videoResult.videoId
                    if (!isCurrentVideoModeTarget(song, index)) return@launch
                    val mvSong = song.copy(id = videoId, musicVideoType = MUSIC_VIDEO_TYPE_OMV, playlistSetVideoId = null)
                    val resource = fetchPlaybackResource(mvSong).resource
                    if (resource == null || resource.hasVideo != true) {
                        showPlaybackErrorToast(getString(R.string.music_video_unavailable))
                        return@launch
                    }
                    if (!isCurrentVideoModeTarget(song, index)) return@launch
                    val sourcePositionMs = player.currentPosition.value
                    val mappedPositionMs = videoResult.positionMap?.mappedPosition(sourcePositionMs)
                    val positionMs = mappedPositionMs ?: sourcePositionMs
                    logCounterpartPositionMapping(
                        direction = "track_to_video",
                        source = videoResult.source,
                        sourceVideoId = song.id,
                        targetVideoId = videoId,
                        sourcePositionMs = sourcePositionMs,
                        targetPositionMs = positionMs,
                        mapped = mappedPositionMs != null,
                        segmentCount = videoResult.positionMap?.segments?.size ?: 0,
                    )
                    player.replaceQueueItem(index, buildStreamMediaItem(mvSong, resource), mvSong)
                    reloadCurrentItemAt(index, positionMs)
                    videoModeState =
                        VideoModeState.Active(
                            context =
                                VideoModeContext(
                                    originalSong = song,
                                    originalResource = originalResource,
                                    mvSongId = videoId,
                                    trackToVideoPositionMap = videoResult.positionMap,
                                ),
                        )
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(TAG).w(e, "enter video mode failed songId=%s", song.id)
                    showPlaybackErrorToast(getString(R.string.music_video_unavailable))
                } finally {
                    if (myGeneration == videoModeGeneration && videoModeState is VideoModeState.Resolving) {
                        videoModeState = VideoModeState.Idle
                    }
                }
            }
    }

    private suspend fun resolveMusicVideoOrNull(song: SongItem): MusicVideoResult.Found? =
        when (val result = musicVideoResolver.resolveMusicVideo(song)) {
            is MusicVideoResult.Found -> {
                result
            }

            MusicVideoResult.NotFound -> {
                showPlaybackErrorToast(getString(R.string.music_video_not_found))
                null
            }

            MusicVideoResult.Error -> {
                showPlaybackErrorToast(getString(R.string.music_video_lookup_failed))
                null
            }
        }

    private fun isCurrentVideoModeTarget(
        song: SongItem,
        index: Int,
    ): Boolean = player.currentSong.value?.id == song.id && player.currentMediaItemIndex == index

    private fun logCounterpartPositionMapping(
        direction: String,
        source: CounterpartResolutionSource,
        sourceVideoId: String,
        targetVideoId: String,
        sourcePositionMs: Long,
        targetPositionMs: Long,
        mapped: Boolean,
        segmentCount: Int,
    ) {
        Timber.tag(TAG).i(
            "counterpart switch direction=%s source=%s from=%s to=%s sourcePositionMs=%d targetPositionMs=%d mapped=%s segments=%d",
            direction,
            source,
            sourceVideoId,
            targetVideoId,
            sourcePositionMs,
            targetPositionMs,
            mapped,
            segmentCount,
        )
    }

    private fun startRestoreOriginalTrack(showFailureToast: Boolean = true) {
        val active = videoModeState as? VideoModeState.Active ?: return
        if (player.songQueue.value.none { it.id == active.context.mvSongId }) {
            videoModeState = VideoModeState.Idle
            return
        }
        videoModeResolveJob?.cancel()
        val myGeneration = ++videoModeGeneration
        videoModeState = VideoModeState.Resolving(active.context)
        videoModeResolveJob =
            serviceScope.launch {
                try {
                    val resource =
                        fetchPlaybackResource(active.context.originalSong).resource
                            ?: active.context.originalResource
                    if (
                        !replaceVideoModeQueueItem(
                            active.context,
                            active.context.originalSong,
                            resource,
                            player.currentPosition.value,
                        )
                    ) {
                        return@launch
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(TAG).w(e, "restore original track failed videoId=%s", active.context.mvSongId)
                    if (showFailureToast) {
                        showPlaybackErrorToast(getString(R.string.playback_unable_to_play_track))
                    }
                } finally {
                    if (myGeneration == videoModeGeneration && videoModeState is VideoModeState.Resolving) {
                        videoModeState = VideoModeState.Idle
                    }
                }
            }
    }

    private fun replaceVideoModeQueueItem(
        context: VideoModeContext,
        song: SongItem,
        resource: PlaybackResource,
        positionMs: Long,
    ): Boolean {
        val index = player.songQueue.value.indexOfFirst { it.id == context.mvSongId }
        if (index < 0) return false
        player.replaceQueueItem(index, buildStreamMediaItem(song, resource), song)
        val mappedPosition = context.trackToVideoPositionMap?.reversed()?.mapPosition(positionMs) ?: positionMs
        reloadCurrentItemAt(index, clampToOriginalTrack(context, mappedPosition))
        scheduleSmartVideoUpgrade(song, resource)
        return true
    }

    private fun clampToOriginalTrack(
        context: VideoModeContext,
        positionMs: Long,
    ): Long {
        val durationMs =
            context.originalSong.duration
                ?.times(1000L)
                ?.takeIf { it > 0 }
        if (durationMs == null || positionMs < durationMs) return positionMs
        // The music video ran past the end of the audio track, so restart the track instead
        // of seeking beyond its duration, which would end the item immediately.
        return 0L
    }

    private fun reloadCurrentItemAt(
        index: Int,
        positionMs: Long,
    ) {
        if (player.currentMediaItemIndex != index) return
        player.skipToQueueItem(index)
        player.exoPlayerInstance?.prepare()
        player.seekTo(positionMs.coerceAtLeast(0L))
        if (player.exoPlayerInstance?.playWhenReady == true) player.resume()
    }

    /**
     * Reloads the current queue item with a replacement stream while preserving the rest of the
     * queue. Falls back to [ExoMusicPlayer.play] for single-item queues; if the queue is out of
     * sync with the player, aborts so the failed item can follow the normal error path.
     */
    private fun reloadCurrentItemInPlace(
        song: SongItem,
        resource: PlaybackResource,
        positionMs: Long,
    ) {
        val index = player.currentMediaItemIndex
        if (player.songQueue.value.size <= 1) {
            val shouldResume = player.exoPlayerInstance?.playWhenReady == true
            player.play(song, resource, positionMs)
            if (!shouldResume) player.pause()
            return
        }
        if (player.songQueue.value
                .getOrNull(index)
                ?.id != song.id
        ) {
            return
        }
        player.replaceQueueItem(index, buildStreamMediaItem(song, resource), song)
        reloadCurrentItemAt(index, positionMs)
    }

    private fun handleVideoModeMediaTransition(mediaId: String?) {
        val active = videoModeState as? VideoModeState.Active ?: return
        if (mediaId == active.context.mvSongId) return
        serviceScope.launch { startRestoreOriginalTrack(showFailureToast = false) }
    }

    private fun clearVideoMode() {
        videoModeResolveJob?.cancel()
        videoModeResolveJob = null
        videoModeState = VideoModeState.Idle
    }

    private fun persistedSnapshotSongs(): List<SongItem> = player.songQueue.value

    private fun snapshotPersistedPosition(): Long = player.currentPosition.value

    fun playQueue(
        songs: List<SongItem>,
        startIndex: Int = 0,
        queueTitle: String? = null,
        finite: Boolean? = null,
        transientMix: Boolean = false,
    ) {
        val startSongId = songs.getOrNull(startIndex)?.id
        val initialQueueSource =
            queueTitle?.takeIf { it.isNotBlank() }
                ?: songs
                    .getOrNull(startIndex)
                    ?.title
                    ?.takeIf { it.isNotBlank() }
                    ?.let(::queueSourceStartedFrom)
        val playableSongs =
            BlockedContent.filterSongs(songs).map { song ->
                if (song.queueSourceTitle == null && initialQueueSource != null) {
                    song.copy(queueSourceTitle = initialQueueSource)
                } else {
                    song
                }
            }
        val adjustedStartIndex =
            startSongId
                ?.let { id -> playableSongs.indexOfFirst { it.id == id } }
                ?.takeIf { it >= 0 }
                ?: startIndex.coerceAtMost((playableSongs.size - 1).coerceAtLeast(0))
        Timber.tag(TAG).d("playQueue start size=%d playable=%d startIndex=%d", songs.size, playableSongs.size, startIndex)
        Settings.shared.androidMiniPlayerVisible = true
        resetShuffleForNewQueue()
        val expandable =
            shouldExpandQueue(
                finite = finite,
                transientMix = transientMix,
                hasRecommendationSource = playableSongs.any { it.queueSourceTitle.isRecommendationGeneratedQueueSource() },
            )
        val sessionId =
            resetQueueSession(
                queueTitle = queueTitle,
                finite = !expandable,
                recommendationSource = if (transientMix) QUEUE_SOURCE_AUTO_MIX else QUEUE_SOURCE_RECOMMENDED,
            )
        val showPendingPlayback = player.currentSong.value == null || player.currentPlaybackResource.value == null
        if (showPendingPlayback) {
            player.showPendingPlayback(playableSongs, adjustedStartIndex)
        }
        queueSeedJob =
            serviceScope.launch {
                val queueStart = SystemClock.elapsedRealtime()
                val seed = withQueueLoading { resolveQueueSeed(playableSongs, adjustedStartIndex) }

                if (seed == null) {
                    if (showPendingPlayback && sessionId == queueSessionId) {
                        stopPlayback()
                    }
                    Timber.tag(TAG).w("playQueue failed: no playable items")
                    showPlaybackErrorToast(getString(R.string.playback_queue_no_playable_tracks))
                    return@launch
                }
                if (sessionId != queueSessionId) return@launch

                recommendationSeedSongId = seed.song.id
                val queueItems =
                    buildQueueInSourceOrder(
                        sourceItems = playableSongs,
                        resolvedIndex = seed.originalIndex,
                        resolvedItem = checkNotNull(seed.mediaItem),
                        placeholder = ::buildQueuePlaceholderMediaItem,
                    )
                playableSongs.forEach { registerQueuedSong(it.id) }
                player.playQueueItems(queueItems, playableSongs, seed.originalIndex)

                val seedResolveElapsed = SystemClock.elapsedRealtime() - queueStart
                Timber.tag(TAG).d(
                    "playQueue seededPlayback songId=%s originalIndex=%d seedResolveMs=%d totalQueue=%d",
                    seed.song.id,
                    seed.originalIndex,
                    seedResolveElapsed,
                    songs.size,
                )

                queuePopulationJob?.cancel()
                queuePopulationJob = null

                if (expandable) {
                    bootstrapRecommendationsForSession(
                        sessionId = sessionId,
                        seedSongId = seed.song.id,
                        reason = "playQueue",
                    )
                }
            }
    }

    fun addToQueue(
        song: SongItem,
        playNext: Boolean = false,
    ) {
        if (isSongBlocked(song)) {
            Timber.tag(TAG).d("addToQueue ignored blocked songId=%s", song.id)
            return
        }
        if (Settings.shared.preventDuplicateTracksInQueue && queuedSongIds.contains(song.id)) {
            val matchingIndices =
                player.songQueue.value.indices
                    .filter { player.songQueue.value[it].id == song.id }
            if (player.currentMediaItemIndex in matchingIndices) return
            removeQueueItems(matchingIndices.toSet())
        }

        val insertIndex =
            if (playNext) {
                (player.currentMediaItemIndex + 1).coerceIn(0, player.mediaItemCount)
            } else {
                null
            }
        val sourcedSong =
            if (song.queueSourceTitle == null) {
                song.copy(queueSourceTitle = QUEUE_SOURCE_ADDED_MANUALLY)
            } else {
                song
            }
        player.addToQueue(
            item = buildQueuePlaceholderMediaItem(sourcedSong),
            song = sourcedSong,
            index = insertIndex,
        )
        registerQueuedSong(song.id)
        triggerQueuePrefetch(reason = "addToQueue")
    }

    private fun resetShuffleForNewQueue() {
        if (!Settings.shared.persistentShuffleAcrossQueues) {
            player.setShuffleModeEnabled(false)
        }
    }

    fun replaceUpcomingQueueFromRemote(songs: List<SongItem>) {
        val currentQueue = player.songQueue.value
        val currentIndex = player.currentMediaItemIndex
        if (currentIndex !in currentQueue.indices) return

        currentQueue.indices.reversed().forEach { index ->
            if (index > currentIndex) {
                queuedSongIds.remove(currentQueue[index].id)
                player.removeQueueItem(index)
            }
        }
        BlockedContent
            .filterSongs(songs)
            .forEach { song ->
                player.addToQueue(buildQueuePlaceholderMediaItem(song), song)
                registerQueuedSong(song.id)
            }
        triggerQueuePrefetch(reason = "replaceUpcomingQueueFromRemote")
    }

    fun skipToNext() {
        val exoPlayer = player.exoPlayerInstance ?: return
        if (sessionSkipJob?.isActive == true) return
        val sessionId = queueSessionId
        val currentIndex = exoPlayer.currentMediaItemIndex
        val targetIndex = exoPlayer.nextMediaItemIndex
        sessionSkipJob =
            serviceScope.launch {
                if (
                    (targetIndex < 0 || ensureQueueItemResolved(targetIndex, showError = true)) &&
                    sessionId == queueSessionId &&
                    currentIndex == exoPlayer.currentMediaItemIndex
                ) {
                    player.skipToNext()
                }
            }
    }

    fun skipToPrevious() {
        val exoPlayer = player.exoPlayerInstance ?: return
        if (sessionSkipJob?.isActive == true) return
        val sessionId = queueSessionId
        val currentIndex = exoPlayer.currentMediaItemIndex
        val targetIndex = exoPlayer.previousMediaItemIndex
        sessionSkipJob =
            serviceScope.launch {
                if (
                    (targetIndex < 0 || ensureQueueItemResolved(targetIndex, showError = true)) &&
                    sessionId == queueSessionId &&
                    currentIndex == exoPlayer.currentMediaItemIndex
                ) {
                    player.skipToPrevious()
                }
            }
    }

    fun skipToQueueItem(index: Int) {
        val exoPlayer = player.exoPlayerInstance ?: return
        if (sessionSkipJob?.isActive == true) return
        val sessionId = queueSessionId
        val currentIndex = exoPlayer.currentMediaItemIndex
        sessionSkipJob =
            serviceScope.launch {
                if (
                    ensureQueueItemResolved(index, showError = true) &&
                    sessionId == queueSessionId &&
                    currentIndex == exoPlayer.currentMediaItemIndex
                ) {
                    player.skipToQueueItem(index)
                }
            }
    }

    fun playNext(index: Int) {
        player.playNext(index)
        triggerQueuePrefetch(reason = "playNext")
    }

    fun removeQueueItems(indices: Set<Int>): List<RemovedQueueItem> {
        val removed =
            indices
                .filter { it in player.songQueue.value.indices && it != player.currentMediaItemIndex }
                .sorted()
                .map { RemovedQueueItem(it, player.songQueue.value[it]) }
        removed.asReversed().forEach { player.removeQueueItem(it.index) }
        removed.map { it.song.id }.distinct().forEach { id ->
            if (player.songQueue.value.none { it.id == id }) queuedSongIds.remove(id)
        }
        return removed
    }

    fun restoreQueueItems(items: List<RemovedQueueItem>) {
        items.sortedBy { it.index }.forEach { removed ->
            player.insertQueueItem(
                index = removed.index,
                item = buildQueuePlaceholderMediaItem(removed.song),
                song = removed.song,
            )
            registerQueuedSong(removed.song.id)
        }
    }

    fun onSongDisliked(songId: String) {
        if (songId.isBlank()) return

        recommendationPool = recommendationPool.filterNot { it.id == songId }
        queuedSongIds.remove(songId)
        removeQueuedSongReferences(songId)

        if (player.currentSong.value?.id == songId) {
            autoSkipBlockedCurrentSong(songId)
        }
    }

    fun blockArtist(artistId: String) {
        if (artistId.isBlank()) return
        recommendationPool = recommendationPool.filterNot { song -> song.artists.any { it.id == artistId } }
        removeQueuedArtistReferences(artistId)
        player.currentSong.value?.takeIf { song -> song.artists.any { it.id == artistId } }?.let { song ->
            autoSkipBlockedCurrentSong(song.id)
        }
    }

    private suspend fun fetchPlaybackResource(song: SongItem): PlaybackFetchResult = fetchPlaybackResource(song.id, song.toContentHints())

    private suspend fun resolveQueueSeed(
        songs: List<SongItem>,
        startIndex: Int,
    ): QueueSeedResult? {
        if (songs.isEmpty()) return null
        var lastReportableFailure: Pair<SongItem, Throwable>? = null

        val boundedStartIndex = startIndex.coerceIn(0, songs.lastIndex)
        val probeOrder = mutableListOf<Int>()
        probeOrder.add(boundedStartIndex)
        for (offset in 1 until songs.size) {
            probeOrder.add((boundedStartIndex + offset) % songs.size)
        }

        for (index in probeOrder) {
            val song = songs[index]
            if (isSongBlocked(song)) {
                Timber.tag(TAG).d("playQueue seed skip songId=%s reason=blocked", song.id)
                continue
            }
            val result = fetchPlaybackResource(song)
            val resource = result.resource
            if (resource != null) {
                return QueueSeedResult(
                    mediaItem = buildStreamMediaItem(song, resource),
                    song = song,
                    resource = resource,
                    originalIndex = index,
                )
            }
            result.failure?.takeIf { it.shouldReportPlaybackFailure() }?.let { failure ->
                lastReportableFailure = song to failure
            }
            Timber.tag(TAG).w(
                "playQueue seed skip songId=%s reason=%s",
                song.id,
                result.errorReason ?: "unknown",
            )
        }

        lastReportableFailure?.let { (song, failure) ->
            PlaybackErrorReporter.report(
                error = failure,
                context =
                    PlaybackErrorContext(
                        stage = "stream_resolve_queue",
                        videoId = song.id,
                        queueSize = songs.size,
                        recovered = false,
                        song = song,
                    ),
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

        val blockSnapshot = BlockedContent.snapshot()
        var appendedCount = 0
        var batch = ArrayList<SongItem>(RESTORE_QUEUE_APPEND_BATCH_SIZE)
        for (offset in 1 until songs.size) {
            if (sessionId != queueSessionId) return
            val song = songs[(seedOriginalIndex + offset) % songs.size]
            if (blockSnapshot.isBlocked(song)) {
                Timber.tag(TAG).d("playQueue append skip songId=%s reason=blocked", song.id)
                continue
            }
            batch += song
            if (batch.size < RESTORE_QUEUE_APPEND_BATCH_SIZE) continue
            player.addToQueue(
                items = batch.map(::buildQueuePlaceholderMediaItem),
                songs = batch,
            )
            batch.forEach { registerQueuedSong(it.id) }
            appendedCount += batch.size
            batch = ArrayList(RESTORE_QUEUE_APPEND_BATCH_SIZE)
            yield()
        }
        if (batch.isNotEmpty() && sessionId == queueSessionId) {
            player.addToQueue(
                items = batch.map(::buildQueuePlaceholderMediaItem),
                songs = batch,
            )
            batch.forEach { registerQueuedSong(it.id) }
            appendedCount += batch.size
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

        serviceScope.launch {
            player.isPlaying.collect { isPlaying ->
                if (isPlaying) {
                    Settings.shared.pendingContinuePlayback = false
                }
                if (!playbackClientBenchmarkActive) {
                    scrobbleManager.onPlayerStateChanged(isPlaying, player.currentSong.value)
                    scheduleYouTubeHistoryRegistration(player.currentSong.value)
                }
                if (!isPlaying) persistCurrentEpisodePosition()
                if (!playbackClientBenchmarkActive && discordRpcEnabled && DiscordRpcManager.isReady()) {
                    syncDiscordState()
                }
            }
        }

        serviceScope.launch {
            while (isActive) {
                delay(5_000L.milliseconds)
                if (player.isPlaying.value) persistCurrentEpisodePosition()
            }
        }

        serviceScope.launch {
            var previousSong: SongItem? = null
            var previousSongStartMs: Long = System.currentTimeMillis()

            player.currentSong.collect { song ->
                val now = System.currentTimeMillis()

                val finishedSong = previousSong
                if (!playbackClientBenchmarkActive && finishedSong != null && finishedSong != song) {
                    val playTimeMs = now - previousSongStartMs
                    recordPlayHistory(finishedSong, playTimeMs)
                }

                if (song == null) {
                    lastBlockedAutoSkipSongId = null
                } else {
                    autoSkipBlockedCurrentSong(song.id)
                }
                if (song?.id != youtubeHistoryMediaId) {
                    youtubeHistoryMediaId = song?.id
                    youtubeHistorySessionId += 1
                }
                if (!playbackClientBenchmarkActive) {
                    scheduleYouTubeHistoryRegistration(song)
                    scrobbleManager.onPlayerStateChanged(player.isPlaying.value, song)
                }

                previousSong = song
                previousSongStartMs = now
            }
        }

        serviceScope.launch {
            player.effectiveArtworkUrl.collect { url ->
                val currentIndex = exoPlayer.currentMediaItemIndex
                if (currentIndex < 0 || currentIndex >= exoPlayer.mediaItemCount) return@collect
                val currentSongId = player.currentSong.value?.id
                val artworkSongId = player.effectiveArtworkSongId
                if (url != null && (currentSongId == null || artworkSongId != currentSongId)) return@collect
                val artworkUri = (url ?: player.currentSong.value?.thumbnail)?.toUri()
                val currentItem = exoPlayer.getMediaItemAt(currentIndex)
                // Skip redundant replacement when the artwork URI hasn't changed.
                // The initial media item already carries the YouTube thumbnail from
                // toPlatformMediaMetadata(), so replacing it with the same value
                // would just cause a notification flicker.
                if (currentItem.mediaMetadata.artworkUri == artworkUri) return@collect
                val updatedMetadata =
                    currentItem.mediaMetadata
                        .buildUpon()
                        .setArtworkUri(artworkUri)
                        .build()
                val updatedItem =
                    currentItem
                        .buildUpon()
                        .setMediaMetadata(updatedMetadata)
                        .build()
                exoPlayer.replaceMediaItem(currentIndex, updatedItem)
            }
        }

        exoPlayer.addListener(
            object : Player.Listener {
                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int,
                ) {
                    Timber.tag(TAG).d(
                        "media transition reason=%d mediaId=%s index=%d queueSize=%d",
                        reason,
                        mediaItem?.mediaId ?: "none",
                        exoPlayer.currentMediaItemIndex,
                        exoPlayer.mediaItemCount,
                    )
                    PlaybackEventLog.info(
                        PlaybackEventKind.QUEUE,
                        "Queue advanced to ${mediaItem?.mediaId ?: "none"} (${mediaTransitionReasonName(
                            reason,
                        )}) at index ${exoPlayer.currentMediaItemIndex}/${exoPlayer.mediaItemCount}.",
                        videoId = mediaItem?.mediaId,
                        details =
                            mapOf(
                                "reason" to mediaTransitionReasonName(reason),
                                "queueIndex" to exoPlayer.currentMediaItemIndex.toString(),
                                "queueSize" to exoPlayer.mediaItemCount.toString(),
                            ),
                    )
                    handleVideoModeMediaTransition(mediaItem?.mediaId)
                    resolveCurrentQueuePlaceholder(mediaItem)
                    if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) {
                        player.currentSong.value?.let(scrobbleManager::onPlaybackInstanceStart)
                    }
                    playbackCacheJob?.cancel()
                    val mediaId = mediaItem?.mediaId ?: return
                    manualVideoResolutionJob?.cancel()
                    smartVideoUpgradeJob?.cancel()
                    val sessionId = queueSessionId
                    serviceScope.launch {
                        delay(100.milliseconds)
                        if (
                            sessionId == queueSessionId &&
                            exoPlayer.currentMediaItem?.mediaId == mediaId &&
                            exoPlayer.playbackState == Player.STATE_READY
                        ) {
                            handleCurrentMediaReady(mediaId, reason = "mediaTransition:$reason")
                        }
                    }
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    Timber.tag(TAG).d(
                        "playback state=%d mediaId=%s index=%d queueSize=%d playWhenReady=%s",
                        playbackState,
                        exoPlayer.currentMediaItem?.mediaId ?: "none",
                        exoPlayer.currentMediaItemIndex,
                        exoPlayer.mediaItemCount,
                        exoPlayer.playWhenReady,
                    )
                    if (playbackState == Player.STATE_ENDED) {
                        manualVideoResolutionJob?.cancel()
                        smartVideoUpgradeJob?.cancel()
                        serviceScope.launch {
                            player.currentSong.value?.takeIf { it.isPodcastEpisode() }?.let {
                                PodcastLibrary.updatePlaybackPosition(database, it, null)
                            }
                        }
                        recoverEndedQueue()
                        return
                    }
                    if (playbackState != Player.STATE_READY) return

                    val mediaId = exoPlayer.currentMediaItem?.mediaId ?: return
                    handleCurrentMediaReady(mediaId, reason = "playbackReady")
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (!isPlaying) {
                        playbackCacheJob?.cancel()
                        return
                    }
                    exoPlayer.currentMediaItem?.mediaId?.let(::scheduleCurrentSongCache)
                }

                override fun onPlayWhenReadyChanged(
                    playWhenReady: Boolean,
                    reason: Int,
                ) {
                    resumePlaybackOnBluetoothConnect =
                        !playWhenReady &&
                        reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY
                    if (!playWhenReady &&
                        reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM &&
                        sleepTimerController.isStopAfterCurrentSong
                    ) {
                        sleepTimerController.onEndOfMediaItem()
                    }
                    savePersistedPlaybackSnapshot()
                }
            },
        )
    }

    private fun handleCurrentMediaReady(
        mediaId: String,
        reason: String,
    ) {
        if (mediaId == lastReadyMediaId) return

        lastReadyMediaId = mediaId
        scheduleCurrentSongCache(mediaId)
        serviceScope.launch {
            val song = player.currentSong.value?.takeIf { it.id == mediaId && it.isPodcastEpisode() } ?: return@launch
            val resumePosition = database.dao().getPlaybackPosition(mediaId) ?: return@launch
            val durationMs = song.duration?.times(1_000L)
            if (durationMs == null || resumePosition < durationMs - 30_000L) {
                val exoPlayer = player.exoPlayerInstance
                if (player.currentSong.value?.id == mediaId && exoPlayer?.currentPosition?.let { it < 1_000L } == true) {
                    exoPlayer.seekTo(resumePosition)
                }
            }
        }
        triggerQueuePrefetch(reason)
    }

    private fun resolveCurrentQueuePlaceholder(mediaItem: MediaItem?) {
        val currentItem = mediaItem ?: return
        if (!isUnresolvedPlaybackUri(currentItem.localConfiguration?.uri?.toString())) return
        val placeholderUri = currentItem.localConfiguration?.uri ?: return
        val exoPlayer = player.exoPlayerInstance ?: return
        val index = exoPlayer.currentMediaItemIndex
        val mediaId = currentItem.mediaId
        if (index !in 0 until exoPlayer.mediaItemCount) return

        currentQueueResolutionJob?.cancel()
        val sessionId = queueSessionId
        val shouldResume = exoPlayer.playWhenReady
        currentQueueResolutionJob =
            serviceScope.launch {
                val resolved = ensureQueueItemResolved(index, showError = true)
                val activePlayer = player.exoPlayerInstance ?: return@launch
                if (
                    sessionId != queueSessionId ||
                    activePlayer.currentMediaItemIndex != index ||
                    activePlayer.currentMediaItem?.mediaId != mediaId ||
                    (!resolved && activePlayer.currentMediaItem?.localConfiguration?.uri != placeholderUri)
                ) {
                    return@launch
                }
                if (resolved) {
                    player.skipToQueueItem(index)
                    activePlayer.prepare()
                    if (shouldResume) player.resume()
                } else if (Settings.shared.autoSkipNextOnError) {
                    player.removeQueueItem(index)
                    queuedSongIds.remove(mediaId)
                    playFirstResolvableQueueItemFrom(index)
                } else {
                    player.pause()
                }
            }
    }

    private suspend fun persistCurrentEpisodePosition() {
        val song = player.currentSong.value?.takeIf { it.isPodcastEpisode() } ?: return
        val positionMs = player.currentPosition.value.coerceAtLeast(0L)
        val durationMs = song.duration?.times(1_000L) ?: player.duration.value.takeIf { it > 0L }
        val completed = durationMs != null && (durationMs - positionMs <= 30_000L || positionMs >= durationMs * 95 / 100)
        PodcastLibrary.updatePlaybackPosition(database, song, positionMs.takeUnless { completed || it < 5_000L })
    }

    private fun SongItem.isPodcastEpisode(): Boolean = musicVideoType == "MUSIC_VIDEO_TYPE_PODCAST_EPISODE"

    @SuppressLint("InlinedApi")
    private fun AudioDeviceInfo.isBluetoothPlaybackDevice(): Boolean =
        isSink &&
            type in
            setOf(
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_BLE_HEADSET,
                AudioDeviceInfo.TYPE_BLE_SPEAKER,
                AudioDeviceInfo.TYPE_HEARING_AID,
            )

    private fun handlePlaybackStatsReady(
        eventTime: AnalyticsListener.EventTime,
        playbackStats: PlaybackStats,
    ) {
        if (playbackClientBenchmarkActive) return
        val mediaItem = eventTime.timeline.getWindow(eventTime.windowIndex, Timeline.Window()).mediaItem
        val historyDurationMs = Settings.shared.historyDuration.times(1000f)

        if (playbackStats.totalPlayTimeMs >= historyDurationMs) {
            serviceScope.launch(Dispatchers.IO) {
                registerPlaybackToYouTube(mediaItem.mediaId)
            }
        }
    }

    private fun scheduleYouTubeHistoryRegistration(song: SongItem?) {
        youtubeHistoryRegistrationJob?.cancel()
        if (playbackClientBenchmarkActive) return

        val mediaId = song?.id ?: return
        if (!player.isPlaying.value) return
        if (!GlobalYouTubeRepository.instance.isHistorySyncEnabled()) return
        if (Settings.shared.pauseListenHistory) return
        if (youtubeHistoryRegisteredSessionId == youtubeHistorySessionId) return

        val sessionId = youtubeHistorySessionId
        val delayMs =
            Settings.shared.historyDuration
                .times(1000f)
                .toLong()
                .coerceAtLeast(0L)
        youtubeHistoryRegistrationJob =
            serviceScope.launch {
                delay(delayMs.milliseconds)
                if (youtubeHistorySessionId != sessionId) return@launch
                if (player.currentSong.value?.id != mediaId || !player.isPlaying.value) return@launch

                val registered =
                    withContext(Dispatchers.IO) {
                        registerPlaybackToYouTube(mediaId)
                    }
                if (registered && youtubeHistorySessionId == sessionId) {
                    youtubeHistoryRegisteredSessionId = sessionId
                }
            }
    }

    private suspend fun registerPlaybackToYouTube(mediaId: String): Boolean {
        if (!GlobalYouTubeRepository.instance.isHistorySyncEnabled()) return false
        val registeredAt = markYouTubeHistoryRegistration(mediaId) ?: return false
        var playbackUrl: String? = null
        try {
            playbackUrl =
                player.currentPlaybackResource.value
                    ?.takeIf { it.videoId == mediaId }
                    ?.playbackTrackingUrl
                    ?: GlobalYouTubeRepository.instance.getPlaybackTrackingUrl(mediaId)

            if (playbackUrl == null) {
                youtubeHistoryRegisteredAtByVideoId.remove(mediaId, registeredAt)
                if (queueYouTubeHistoryRegistration(mediaId, null)) return true
                Timber.tag(TAG).w("No playback tracking URL for songId=%s", mediaId)
                return false
            }
            GlobalYouTubeRepository.instance.registerPlayback(playbackUrl)
            flushQueuedYouTubeHistoryRegistrations()
            return true
        } catch (e: Exception) {
            if (queueYouTubeHistoryRegistration(mediaId, playbackUrl)) return true
            youtubeHistoryRegisteredAtByVideoId.remove(mediaId, registeredAt)
            Timber.tag(TAG).e(e, "Failed to register playback to YouTube for songId=%s", mediaId)
            return false
        }
    }

    private fun startQueuedYouTubeHistoryRetry() {
        queuedYouTubeHistoryRetryJob?.cancel()
        queuedYouTubeHistoryRetryJob =
            serviceScope.launch(Dispatchers.IO) {
                while (isActive) {
                    flushQueuedYouTubeHistoryRegistrations()
                    delay(YOUTUBE_HISTORY_QUEUE_RETRY_INTERVAL_MS.milliseconds)
                }
            }
    }

    private fun queueYouTubeHistoryRegistration(
        mediaId: String,
        playbackTrackingUrl: String?,
    ): Boolean {
        if (!Settings.shared.queueYouTubeHistoryWhenOffline) return false
        if (Settings.shared.pauseListenHistory) return false
        val existing = loadQueuedYouTubeHistoryRegistrations().filterNot { it.videoId == mediaId }
        val queued =
            (listOf(QueuedYouTubeHistoryRequest(mediaId, playbackTrackingUrl)) + existing)
                .take(YOUTUBE_HISTORY_QUEUE_LIMIT)
        saveQueuedYouTubeHistoryRegistrations(queued)
        Timber.tag(TAG).i("Queued YouTube history registration for songId=%s", mediaId)
        return true
    }

    private suspend fun flushQueuedYouTubeHistoryRegistrations() {
        if (!Settings.shared.queueYouTubeHistoryWhenOffline) return
        if (!GlobalYouTubeRepository.instance.isHistorySyncEnabled()) return

        val queued = loadQueuedYouTubeHistoryRegistrations()
        if (queued.isEmpty()) return

        val remaining = mutableListOf<QueuedYouTubeHistoryRequest>()
        for (request in queued) {
            try {
                val playbackUrl = request.playbackTrackingUrl ?: GlobalYouTubeRepository.instance.getPlaybackTrackingUrl(request.videoId)
                if (playbackUrl == null) {
                    remaining += request.copy(attempts = request.attempts + 1)
                    continue
                }
                GlobalYouTubeRepository.instance.registerPlayback(playbackUrl)
                Timber.tag(TAG).i("Flushed queued YouTube history registration for songId=%s", request.videoId)
            } catch (e: Exception) {
                remaining += request.copy(attempts = request.attempts + 1)
                remaining += queued.dropWhile { it != request }.drop(1)
                Timber.tag(TAG).w(e, "Failed to flush queued YouTube history registration for songId=%s", request.videoId)
                break
            }
        }
        saveQueuedYouTubeHistoryRegistrations(remaining.take(YOUTUBE_HISTORY_QUEUE_LIMIT))
    }

    private fun loadQueuedYouTubeHistoryRegistrations(): List<QueuedYouTubeHistoryRequest> =
        runCatching {
            Settings.shared.queuedYouTubeHistoryJson
                .takeIf { it.isNotBlank() }
                ?.let { persistenceJson.decodeFromString<List<QueuedYouTubeHistoryRequest>>(it) }
                .orEmpty()
                .filter { it.videoId.isNotBlank() }
        }.getOrDefault(emptyList())

    private fun saveQueuedYouTubeHistoryRegistrations(requests: List<QueuedYouTubeHistoryRequest>) {
        Settings.shared.queuedYouTubeHistoryJson =
            if (requests.isEmpty()) "" else persistenceJson.encodeToString(requests)
    }

    private fun markYouTubeHistoryRegistration(mediaId: String): Long? {
        val now = System.currentTimeMillis()
        val previous = youtubeHistoryRegisteredAtByVideoId[mediaId]
        if (previous != null && now - previous < YOUTUBE_HISTORY_REGISTRATION_THROTTLE_MS) return null
        youtubeHistoryRegisteredAtByVideoId[mediaId] = now
        return now
    }

    private var smartVideoUpgradeJob: Job? = null
    private var manualVideoResolutionJob: Job? = null
    private var smartNetworkCallbackRegistered = false
    private val smartNetworkCallback =
        object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: android.net.Network) = requestSmartVideoReevaluation()

            override fun onCapabilitiesChanged(
                network: android.net.Network,
                networkCapabilities: NetworkCapabilities,
            ) = requestSmartVideoReevaluation()

            override fun onLost(network: android.net.Network) = requestSmartVideoReevaluation()
        }

    private fun registerSmartNetworkCallback() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return
        runCatching {
            connectivityManager.registerDefaultNetworkCallback(smartNetworkCallback)
            smartNetworkCallbackRegistered = true
        }.onFailure { error ->
            Timber.tag(TAG).d(error, "Smart music-video network monitoring unavailable")
        }
    }

    private fun unregisterSmartNetworkCallback() {
        if (!smartNetworkCallbackRegistered) return
        runCatching { connectivityManager.unregisterNetworkCallback(smartNetworkCallback) }
        smartNetworkCallbackRegistered = false
    }

    private fun requestSmartVideoReevaluation() {
        serviceScope.launch {
            if (!::player.isInitialized) return@launch
            if (!isSmartVideoUpgradeAllowed()) {
                smartVideoUpgradeJob?.cancel()
                return@launch
            }
            if (smartVideoUpgradeJob?.isActive == true) return@launch
            val song = player.currentSong.value ?: return@launch
            val resource = player.currentPlaybackResource.value ?: return@launch
            scheduleSmartVideoUpgrade(song, resource)
        }
    }

    private fun isCurrentVideoTarget(songId: String): Boolean =
        player.currentSong.value?.id == songId ||
            (videoModeState as? VideoModeState.Active)?.context?.mvSongId == songId

    private fun scheduleSmartVideoUpgrade(
        song: SongItem,
        initial: PlaybackResource,
    ) {
        smartVideoUpgradeJob?.cancel()
        if (!isCurrentVideoTarget(song.id)) return
        if (Settings.shared.musicVideoQuality != MusicVideoQuality.SMART || !initial.hasVideo) return
        if (!isSmartVideoUpgradeAllowed()) return
        val generation = player.currentPlaybackGeneration
        val target = player.currentPlaybackTarget() ?: return
        smartVideoUpgradeJob =
            serviceScope.launch(Dispatchers.IO) {
                try {
                    val hints = song.toContentHints().copy(videoQuality = MusicVideoQuality.AUTO)
                    val upgraded = streamResolver.resolve(song.id, hints, resolveAudioQuality())
                    if (!upgraded.hasVideo || (upgraded.videoHeight ?: 0) <= (initial.videoHeight ?: 0)) return@launch
                    if (upgraded.videoContentLengthBytes?.takeIf { it > 0L } == null) return@launch
                    if (!canRetainSmartUpgrade(upgraded)) return@launch
                    if (!canDecodeSmartUpgrade(upgraded)) return@launch
                    player.prebufferVideo(upgraded) {
                        Settings.shared.musicVideoQuality == MusicVideoQuality.SMART &&
                            isCurrentVideoTarget(song.id) &&
                            player.currentPlaybackGeneration == generation &&
                            player.videoViewerActive &&
                            isSmartVideoUpgradeAllowed()
                    }
                    withContext(Dispatchers.Main) {
                        if (Settings.shared.musicVideoQuality != MusicVideoQuality.SMART) return@withContext
                        if (!isCurrentVideoTarget(song.id) || player.currentPlaybackGeneration != generation) return@withContext
                        if (!player.videoViewerActive || !isSmartVideoUpgradeAllowed()) return@withContext
                        player.replaceCurrentResource(target, song, upgraded)
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(TAG).d(e, "Smart music-video upgrade unavailable songId=%s", song.id)
                }
            }
    }

    fun setVideoViewerActive(active: Boolean) {
        player.setVideoViewerActive(active)
        if (!active) {
            smartVideoUpgradeJob?.cancel()
            return
        }
        val song = player.currentSong.value ?: return
        val resource = player.currentPlaybackResource.value ?: return
        scheduleSmartVideoUpgrade(song, resource)
    }

    private fun isSmartVideoUpgradeAllowed(): Boolean {
        if (!player.videoViewerActive) return false
        if (Settings.shared.maxSongCacheSize == 0) return false
        val power = getSystemService(PowerManager::class.java)
        if (power?.isPowerSaveMode == true) return false
        val activityManager = getSystemService(ActivityManager::class.java)
        if (activityManager?.isLowRamDevice == true) return false
        val capabilities = connectivityManager.getNetworkCapabilities(connectivityManager.activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private fun canRetainSmartUpgrade(resource: PlaybackResource): Boolean {
        val contentLength = resource.videoContentLengthBytes?.takeIf { it > 0L } ?: return false
        val configuredLimitMb = Settings.shared.maxSongCacheSize
        if (configuredLimitMb == 0) return false
        val configuredLimitBytes =
            if (configuredLimitMb == -1) Long.MAX_VALUE else configuredLimitMb * 1024L * 1024L
        val startupLimitBytes =
            if (playbackCacheLimitAtStartup > 0) {
                playbackCacheLimitAtStartup * 1024L * 1024L
            } else {
                Long.MAX_VALUE
            }
        return contentLength <= minOf(configuredLimitBytes, startupLimitBytes)
    }

    private fun canDecodeSmartUpgrade(resource: PlaybackResource): Boolean {
        val mimeType = resource.videoMimeType ?: return false
        val width = resource.videoWidth ?: return false
        val height = resource.videoHeight ?: return false
        val mediaFormat =
            MediaFormat.createVideoFormat(mimeType, width, height).apply {
                resource.videoBitrate?.takeIf { it > 0 }?.let { setInteger(MediaFormat.KEY_BIT_RATE, it) }
            }
        return MediaCodecList(MediaCodecList.ALL_CODECS).codecInfos.any { codecInfo ->
            if (codecInfo.isEncoder || mimeType !in codecInfo.supportedTypes) return@any false
            if (height > 720 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !codecInfo.isHardwareAccelerated) return@any false
            runCatching { codecInfo.getCapabilitiesForType(mimeType).isFormatSupported(mediaFormat) }.getOrDefault(false)
        }
    }

    private fun resolveAudioQuality(): com.metrolist.shared.youtube.playback.AudioQuality =
        try {
            com.metrolist.shared.youtube.playback.AudioQuality.valueOf(
                Settings.shared.audioQuality,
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
        finite: Boolean = false,
        recommendationSource: String = QUEUE_SOURCE_RECOMMENDED,
    ): Long {
        queuePopulationJob?.cancel()
        queueSeedJob?.cancel()
        recommendationBootstrapJob?.cancel()
        recommendationPrefetchJob?.cancel()
        endOfQueueRecoveryJob?.cancel()
        sessionSkipJob?.cancel()
        currentQueueResolutionJob?.cancel()
        playbackCacheJob?.cancel()
        manualVideoResolutionJob?.cancel()
        smartVideoUpgradeJob?.cancel()

        queueSessionId += 1
        streamRecoveriesInFlight.clear()
        refreshedAttestationProfiles.clear()
        lastReadyMediaId = null
        clearVideoMode()
        recommendationSeedSongId = seedSongId
        recommendationPool = emptyList()
        recommendationCursor = 0
        isPopulatingInitialQueue = false
        isRecommendationPrefetchRunning = false
        isFiniteQueue = finite
        recommendationQueueSource = recommendationSource
        queuedSongIds.clear()
        acceptedVideoFallbackSongIds.clear()
        queueLoadingGeneration += 1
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
        val loadingGeneration = queueLoadingGeneration
        queueLoadingCount += 1
        _isQueueLoading.value = true
        return try {
            block()
        } finally {
            if (loadingGeneration == queueLoadingGeneration) {
                queueLoadingCount = (queueLoadingCount - 1).coerceAtLeast(0)
                _isQueueLoading.value = queueLoadingCount > 0
            }
        }
    }

    private fun bootstrapRecommendationsForSession(
        sessionId: Long,
        seedSongId: String,
        reason: String,
        initializeFullMix: Boolean = false,
    ) {
        recommendationBootstrapJob?.cancel()
        recommendationBootstrapJob =
            serviceScope.launch {
                val playbackReady =
                    withTimeoutOrNull(15_000.milliseconds) {
                        while (
                            sessionId == queueSessionId &&
                            player.currentSong.value?.id == seedSongId &&
                            player.exoPlayerInstance?.playbackState != Player.STATE_READY
                        ) {
                            delay(50.milliseconds)
                        }
                        sessionId == queueSessionId &&
                            player.currentSong.value?.id == seedSongId &&
                            player.exoPlayerInstance?.playbackState == Player.STATE_READY
                    } == true
                if (!playbackReady) return@launch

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
                        .filterNot { isSongBlocked(it) }
                        .filterNot { queuedSongIds.contains(it.id) }
                        .distinctBy { it.id }
                        .toList()
                recommendationCursor = 0

                if (initializeFullMix) {
                    val exoPlayer = player.exoPlayerInstance
                    if (exoPlayer != null && shouldAutoLoadMore(exoPlayer)) {
                        appendRecommendedSongs(
                            sessionId = sessionId,
                            candidates =
                                takeRecommendationCandidates(
                                    recommendationPrefetchCount(
                                        initializeFullMix = true,
                                        availableRecommendations = recommendationPool.size,
                                    ),
                                ),
                            reason = "bootstrap:$reason",
                        )
                    }
                } else {
                    maybeRequestQueuePrefetch(
                        sessionId = sessionId,
                        reason = "bootstrap:$reason",
                    )
                }
            }
    }

    private suspend fun maybeRequestQueuePrefetch(
        sessionId: Long,
        reason: String,
    ) {
        if (sessionId != queueSessionId) return

        val exoPlayer = player.exoPlayerInstance ?: return
        if (exoPlayer.playbackState != Player.STATE_READY) return

        val nextIndex = exoPlayer.nextMediaItemIndex
        if (nextIndex >= 0) {
            ensureQueueItemResolved(nextIndex, showError = false)
        }

        if (!shouldAutoLoadMore(exoPlayer)) return
        if (isPopulatingInitialQueue) return
        if (isRecommendationPrefetchRunning) return
        if (isFiniteQueue) return
        if (exoPlayer.mediaItemCount <= 0) return

        val currentIndex = exoPlayer.currentMediaItemIndex.coerceAtLeast(0)
        val remainingItems = (exoPlayer.mediaItemCount - currentIndex - 1).coerceAtLeast(0)
        if (remainingItems > 1) return

        isRecommendationPrefetchRunning = true
        try {
            var candidates = takeRecommendationCandidates(limit = 1)
            if (
                shouldReloadRecommendations(
                    hasRecommendations = candidates.isNotEmpty(),
                    isBootstrapActive = recommendationBootstrapJob?.isActive == true,
                )
            ) {
                val reloaded = reloadRecommendations(sessionId)
                if (!reloaded) return
                candidates = takeRecommendationCandidates(limit = 1)
            }
            if (candidates.isEmpty()) return

            appendRecommendedSongs(
                sessionId = sessionId,
                candidates = candidates,
                reason = reason,
            )
        } finally {
            isRecommendationPrefetchRunning = false
        }
    }

    private fun recoverEndedQueue() {
        if (isFiniteQueue || endOfQueueRecoveryJob?.isActive == true) return
        val exoPlayer = player.exoPlayerInstance ?: return
        if (!shouldAutoLoadMore(exoPlayer)) return
        val sessionId = queueSessionId

        endOfQueueRecoveryJob =
            serviceScope.launch {
                Timber.tag(TAG).d(
                    "recover ended queue session=%d index=%d queueSize=%d bootstrapActive=%s",
                    sessionId,
                    exoPlayer.currentMediaItemIndex,
                    exoPlayer.mediaItemCount,
                    recommendationBootstrapJob?.isActive == true,
                )
                val bootstrapJob = recommendationBootstrapJob
                val bootstrapFinished =
                    withTimeoutOrNull(15_000L.milliseconds) {
                        bootstrapJob?.join()
                        true
                    } == true
                if (!bootstrapFinished && bootstrapJob?.isActive == true) bootstrapJob.cancelAndJoin()
                if (!isCurrentQueueSession(sessionId, queueSessionId) || exoPlayer.playbackState != Player.STATE_ENDED) return@launch

                var candidates = takeRecommendationCandidates(limit = 1)
                if (candidates.isEmpty()) {
                    if (!reloadRecommendations(sessionId)) return@launch
                    candidates = takeRecommendationCandidates(limit = 1)
                }
                if (candidates.isEmpty() || !isCurrentQueueSession(sessionId, queueSessionId)) return@launch
                val recommendationAppended = appendRecommendedSongs(sessionId, candidates, reason = "state-ended")
                val nextIndex = exoPlayer.nextMediaItemIndex
                if (!shouldResumeEndedQueue(
                        isCurrentQueueSession(sessionId, queueSessionId),
                        recommendationAppended,
                        nextIndex,
                    )
                ) {
                    return@launch
                }
                val resolved = ensureQueueItemResolved(nextIndex, showError = false)
                if (!canCommitEndedQueueRecovery(
                        sessionIsCurrent = isCurrentQueueSession(sessionId, queueSessionId),
                        playerIsCurrent = player.exoPlayerInstance === exoPlayer,
                        nextIndex = nextIndex,
                        mediaItemCount = exoPlayer.mediaItemCount,
                    )
                ) {
                    return@launch
                }
                if (resolved) {
                    Timber.tag(TAG).d("resuming ended queue at index=%d", nextIndex)
                    player.skipToQueueItem(nextIndex)
                    player.resume()
                } else {
                    Timber.tag(TAG).i("queue ended: no continuation available")
                }
            }
    }

    private fun takeRecommendationCandidates(limit: Int): List<SongItem> {
        if (limit <= 0) return emptyList()

        val result = mutableListOf<SongItem>()
        while (result.size < limit && recommendationCursor < recommendationPool.size) {
            val candidate = recommendationPool[recommendationCursor]
            recommendationCursor += 1

            if (candidate.id.isBlank() || queuedSongIds.contains(candidate.id) || isSongBlocked(candidate)) continue
            result += candidate
        }
        return result
    }

    private suspend fun reloadRecommendations(sessionId: Long): Boolean {
        if (sessionId != queueSessionId) return false
        if (isFiniteQueue) return false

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
                .filterNot { isSongBlocked(it) }
                .filterNot { queuedSongIds.contains(it.id) }
                .distinctBy { it.id }
                .toList()
        recommendationCursor = 0

        return recommendationPool.isNotEmpty()
    }

    private suspend fun appendRecommendedSongs(
        sessionId: Long,
        candidates: List<SongItem>,
        reason: String,
    ): Boolean {
        if (sessionId != queueSessionId || candidates.isEmpty()) return false

        return withQueueLoading {
            val additions =
                candidates
                    .asSequence()
                    .map { candidate ->
                        if (candidate.queueSourceTitle == null) {
                            candidate.copy(queueSourceTitle = recommendationQueueSource)
                        } else {
                            candidate
                        }
                    }.filterNot { queuedSongIds.contains(it.id) || isSongBlocked(it) }
                    .distinctBy { it.id }
                    .toList()
            if (sessionId != queueSessionId || additions.isEmpty()) return@withQueueLoading false

            player.addToQueue(
                items = additions.map(::buildQueuePlaceholderMediaItem),
                songs = additions,
            )
            additions.forEach { registerQueuedSong(it.id) }
            val exoPlayer = player.exoPlayerInstance
            if (exoPlayer?.playbackState == Player.STATE_READY) {
                exoPlayer.nextMediaItemIndex.takeIf { it >= 0 }?.let { nextIndex ->
                    ensureQueueItemResolved(nextIndex, showError = false)
                }
            }
            true
        }
    }

    private fun shouldAutoLoadMore(exoPlayer: Player): Boolean {
        val autoLoadMoreEnabled = Settings.shared.autoLoadMore
        if (!autoLoadMoreEnabled) return false

        val disableWhenRepeatAll = Settings.shared.disableLoadMoreWhenRepeatAll
        return !(disableWhenRepeatAll && exoPlayer.repeatMode == Player.REPEAT_MODE_ALL)
    }

    private fun isSongBlocked(songId: String?): Boolean {
        if (songId.isNullOrBlank()) return false
        return BlockedContent.isSongBlocked(songId)
    }

    private fun isSongBlocked(song: SongItem): Boolean = BlockedContent.isBlocked(song)

    private fun removeQueuedSongReferences(songId: String) {
        val currentIndex = player.currentMediaItemIndex
        player.songQueue.value
            .mapIndexedNotNull { index, song -> index.takeIf { song.id == songId && index != currentIndex } }
            .asReversed()
            .forEach { index -> player.removeQueueItem(index) }
    }

    private fun removeQueuedArtistReferences(artistId: String) {
        val currentIndex = player.currentMediaItemIndex
        player.songQueue.value
            .mapIndexedNotNull { index, song ->
                index.takeIf { index != currentIndex && song.artists.any { it.id == artistId } }
            }.asReversed()
            .forEach { index ->
                player.songQueue.value
                    .getOrNull(index)
                    ?.id
                    ?.let(queuedSongIds::remove)
                player.removeQueueItem(index)
            }
    }

    private fun autoSkipBlockedCurrentSong(songId: String) {
        val currentSong = player.currentSong.value
        val currentIsBlocked = currentSong?.id == songId && isSongBlocked(currentSong)
        if (!currentIsBlocked && !isSongBlocked(songId)) {
            if (lastBlockedAutoSkipSongId == songId) {
                lastBlockedAutoSkipSongId = null
            }
            return
        }
        if (lastBlockedAutoSkipSongId == songId) return
        if (blockedAutoSkipRunning) return
        lastBlockedAutoSkipSongId = songId

        serviceScope.launch {
            blockedAutoSkipRunning = true
            try {
                autoSkipBlockedCurrentSongNow(songId)
            } finally {
                blockedAutoSkipRunning = false
                lastBlockedAutoSkipSongId = null
            }
        }
    }

    private suspend fun autoSkipBlockedCurrentSongNow(songId: String) {
        val exoPlayer = player.exoPlayerInstance ?: return
        val currentSong = player.currentSong.value ?: return
        if (currentSong.id != songId || !isSongBlocked(currentSong)) return
        val currentIndex = exoPlayer.currentMediaItemIndex
        if (currentIndex !in 0 until exoPlayer.mediaItemCount) return

        Timber.tag(TAG).d("auto-skipping blocked songId=%s", songId)
        player.pause()
        player.removeQueueItem(currentIndex)
        queuedSongIds.remove(songId)

        playFirstResolvableQueueItemFrom(currentIndex)
    }

    private fun skipCurrentAfterPlaybackError(songId: String) {
        serviceScope.launch {
            val currentSong = player.currentSong.value ?: return@launch
            if (currentSong.id != songId) return@launch
            val currentIndex = player.currentMediaItemIndex
            if (currentIndex !in 0 until player.mediaItemCount) return@launch

            if (!Settings.shared.autoSkipNextOnError) {
                PlaybackEventLog.warn(
                    PlaybackEventKind.QUEUE,
                    "Playback failed for $songId; auto-skip is disabled so playback was paused.",
                    videoId = songId,
                    details =
                        mapOf(
                            "autoSkipNextOnError" to "false",
                            "queueIndex" to currentIndex.toString(),
                            "queueSize" to player.mediaItemCount.toString(),
                        ) + (player.currentSong.value?.toPlaybackLogDetails() ?: emptyMap()),
                )
                player.pause()
                return@launch
            }

            PlaybackEventLog.warn(
                PlaybackEventKind.QUEUE,
                "Skipping $songId after a terminal playback error and trying the next playable queue item.",
                videoId = songId,
                details =
                    mapOf(
                        "autoSkipNextOnError" to "true",
                        "queueIndex" to currentIndex.toString(),
                        "queueSize" to player.mediaItemCount.toString(),
                    ) + (currentSong.toPlaybackLogDetails()),
            )

            player.removeQueueItem(currentIndex)
            queuedSongIds.remove(songId)
            playFirstResolvableQueueItemFrom(currentIndex)
        }
    }

    private suspend fun playFirstResolvableQueueItemFrom(startIndex: Int) {
        val remaining = player.mediaItemCount
        if (remaining <= 0) {
            player.pause()
            return
        }

        var index = startIndex.coerceAtMost(remaining - 1)
        while (player.mediaItemCount > 0) {
            index = index.coerceAtMost(player.mediaItemCount - 1)
            val song = player.songQueue.value.getOrNull(index) ?: break
            if (isSongBlocked(song)) {
                Timber.tag(TAG).d("auto-skip removing queued blocked songId=%s", song.id)
                player.removeQueueItem(index)
                queuedSongIds.remove(song.id)
                continue
            }

            if (ensureQueueItemResolved(index, showError = false)) {
                player.skipToQueueItem(index)
                player.resume()
                return
            }

            Timber.tag(TAG).w("auto-skip removing unresolvable queued songId=%s", song.id)
            player.removeQueueItem(index)
            queuedSongIds.remove(song.id)
        }

        player.pause()
    }

    private fun buildStreamMediaItem(
        song: SongItem,
        resource: PlaybackResource,
    ): MediaItem = player.buildMediaItem(song, resource, player.effectiveArtworkUrl.value ?: song.thumbnail)

    private fun buildQueuePlaceholderMediaItem(song: SongItem): MediaItem =
        MediaItem
            .Builder()
            .setMediaId(song.id)
            .setUri("metrolist://${song.id}/${++queuePlaceholderId}")
            .setMediaMetadata(song.toPlatformMediaMetadata())
            .build()

    private suspend fun ensureQueueItemResolved(
        index: Int,
        showError: Boolean,
    ): Boolean {
        val song = player.songQueue.value.getOrNull(index) ?: return false
        val expectedMediaUri = player.getMediaItemAt(index)?.localConfiguration?.uri ?: return false
        if (isSongBlocked(song)) {
            Timber.tag(TAG).d("queue item resolve skip index=%d songId=%s reason=blocked", index, song.id)
            player.removeQueueItem(index)
            queuedSongIds.remove(song.id)
            return false
        }
        val existingResource = player.playbackResourceAt(index)
        if (existingResource != null && isPlaybackResourceAccepted(song, existingResource)) {
            if (!isQueueItemPlaybackReady(index, song)) {
                player.replaceQueueItem(index, buildStreamMediaItem(song, existingResource), song)
            }
            return true
        }

        val result = withQueueLoading { fetchPlaybackResource(song) }
        val resource = result.resource
        if (resource == null) {
            Timber.tag(TAG).w(
                "queue item resolve skip index=%d songId=%s reason=%s",
                index,
                song.id,
                result.errorReason ?: "unknown",
            )
            if (showError) {
                result.failure?.let { failure ->
                    PlaybackErrorReporter.report(
                        error = failure,
                        context =
                            PlaybackErrorContext(
                                stage = "stream_resolve_queue_item",
                                videoId = song.id,
                                queueIndex = index,
                                queueSize = player.mediaItemCount,
                                recovered = false,
                                song = song,
                            ),
                    )
                }
                showPlaybackErrorToast(result.errorReason ?: getString(R.string.playback_unable_to_play_queued_track))
            }
            return false
        }

        if (player.songQueue.value
                .getOrNull(index)
                ?.id != song.id ||
            player.getMediaItemAt(index)?.mediaId != song.id ||
            player.getMediaItemAt(index)?.localConfiguration?.uri != expectedMediaUri
        ) {
            Timber.tag(TAG).d("discarding resolved resource after queue changed songId=%s index=%d", song.id, index)
            return false
        }

        if (song.isVideoSong) {
            if (resource.hasVideo == true) {
                acceptedVideoFallbackSongIds.remove(song.id)
            } else {
                acceptedVideoFallbackSongIds.add(song.id)
            }
        }
        player.replaceQueueItem(index, buildStreamMediaItem(song, resource), song)
        if (index == player.currentMediaItemIndex) scheduleSmartVideoUpgrade(song, resource)
        return true
    }

    private fun isPlaybackResourceAccepted(
        song: SongItem,
        resource: PlaybackResource,
    ): Boolean =
        !song.isVideoSong ||
            resource.hasVideo == true ||
            song.id in acceptedVideoFallbackSongIds

    private fun isQueueItemPlaybackReady(
        index: Int,
        song: SongItem,
    ): Boolean {
        val resource = player.playbackResourceAt(index) ?: return false
        val resourceKey =
            playbackResourceKey(
                player
                    .getMediaItemAt(index)
                    ?.localConfiguration
                    ?.uri
                    ?.toString(),
            ) ?: return false
        return playbackMediaItemIsReady(
            currentUri =
                player
                    .getMediaItemAt(index)
                    ?.localConfiguration
                    ?.uri
                    ?.toString(),
            resourceKey = resourceKey,
            resourceHasVideo = resource.hasVideo == true,
            videoItag = resource.videoItag,
            songRequiresVideo = song.isVideoSong,
            videoFallbackAccepted = song.id in acceptedVideoFallbackSongIds,
        )
    }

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
                if (videoId.startsWith("local_")) {
                    val uri =
                        hints.endpointParams
                            ?: return@withContext PlaybackFetchResult(errorReason = getString(R.string.playback_no_local_uri))
                    return@withContext PlaybackFetchResult(
                        resource =
                            PlaybackResource(
                                videoId = videoId,
                                url = uri,
                                headers = emptyMap(),
                                loudnessDb = null,
                                expiresAt = null,
                                clientName = "local",
                                profileId = "device-file",
                            ),
                    )
                }

                val playbackClientOverrideId =
                    Settings.shared.devtoolsPlaybackClient.takeIf { PlaybackClientCatalog.find(it) != null }
                if (playbackClientOverrideId == null && !hints.wantVideo) {
                    audioCacheManager.getCachedPlaybackResource(videoId)?.let { cachedResource ->
                        return@withContext PlaybackFetchResult(resource = cachedResource)
                    }
                }

                val resolver = GlobalYouTubeRepository.streamResolver
                if (resolver != null) {
                    val resource =
                        resolver.resolve(
                            videoId,
                            hints.copy(playbackClientOverrideId = playbackClientOverrideId),
                            resolveAudioQuality(),
                        )
                    PlaybackFetchResult(resource = resource)
                } else {
                    val url = GlobalYouTubeRepository.instance.getStreamUrl(videoId)
                    val resource =
                        url?.let {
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
                        PlaybackFetchResult(errorReason = getString(R.string.playback_no_stream_url))
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (hints.wantVideo) {
                    audioCacheManager.getCachedPlaybackResource(videoId)?.let { cachedResource ->
                        return@withContext PlaybackFetchResult(resource = cachedResource)
                    }
                }
                val reason = reasonFromThrowable(e)
                Timber.tag(TAG).w(
                    e,
                    "fetchPlaybackResource failed videoId=%s elapsed=%dms",
                    videoId,
                    SystemClock.elapsedRealtime() - startTime,
                )
                PlaybackEventLog.error(
                    PlaybackEventKind.RESOLVE,
                    "Failed to fetch a playback resource for $videoId. ${PlaybackErrorMessages.describe(e)}",
                    videoId = videoId,
                    details =
                        hints.toPlaybackLogDetails() +
                            mapOf("elapsedMs" to (SystemClock.elapsedRealtime() - startTime).toString()),
                    error = e,
                )
                PlaybackFetchResult(errorReason = reason, failure = e)
            }
        }

    private fun SongItem.playbackContentHints() =
        (playbackClientBenchmarkHints ?: toContentHints()).copy(
            playbackClientOverrideId =
                playbackClientBenchmarkOverrideId
                    ?: Settings.shared.devtoolsPlaybackClient.takeIf { PlaybackClientCatalog.find(it) != null },
        )

    private fun maybeCachePlaybackResource(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        if (
            resource.profileId == "cached-audio" ||
            resource.isSabr ||
            resource.hasVideo ||
            PlaybackClientCatalog.find(Settings.shared.devtoolsPlaybackClient) != null
        ) {
            return
        }
        audioCacheManager.cacheInBackground(song, resource)
    }

    private fun scheduleCurrentSongCache(mediaId: String) {
        if (playbackClientBenchmarkActive) return
        playbackCacheJob?.cancel()
        val song = player.currentSong.value?.takeIf { it.id == mediaId } ?: return
        val resource = player.playbackResourceAt(player.currentMediaItemIndex) ?: return
        playbackCacheJob =
            serviceScope.launch {
                delay(PLAYBACK_CACHE_DELAY_MS.milliseconds)
                val exoPlayer = player.exoPlayerInstance
                if (
                    player.currentSong.value?.id == mediaId &&
                    exoPlayer?.playbackState == Player.STATE_READY &&
                    exoPlayer.isPlaying
                ) {
                    val cacheResource =
                        resource.takeIf { candidate ->
                            candidate.expiresAt?.let { it > Clock.System.now() + 60.seconds } != false
                        }
                            ?: fetchPlaybackResource(song).resource
                            ?: return@launch
                    maybeCachePlaybackResource(song, cacheResource)
                }
            }
    }

    private fun showPlaybackErrorToast(reason: String) {
        PlaybackSnackbarEvents.emit(getString(R.string.playback_error_message, reason))
    }

    private fun reasonFromThrowable(error: Throwable): String =
        if (error.findSabrProtocolException()?.kind == SabrFailureKind.ATTESTATION_REQUIRED) {
            getString(R.string.playback_sabr_attestation_required)
        } else {
            when (error) {
                is StreamResolveException -> {
                    when (error.reason) {
                        StreamResolveException.Reason.EXPLICIT_UNSUPPORTED -> {
                            getString(R.string.playback_explicit_not_supported)
                        }

                        StreamResolveException.Reason.NO_PLAYABLE_STREAM -> {
                            getString(R.string.playback_no_playable_stream)
                        }

                        StreamResolveException.Reason.UNAVAILABLE -> {
                            getString(R.string.playback_track_unavailable)
                        }

                        StreamResolveException.Reason.AGE_RESTRICTED -> {
                            getString(R.string.playback_track_age_restricted)
                        }

                        StreamResolveException.Reason.NETWORK -> {
                            getString(R.string.playback_youtube_unreachable)
                        }

                        StreamResolveException.Reason.UNKNOWN -> {
                            getString(R.string.playback_unknown_stream_error)
                        }
                    }
                }

                is UnknownHostException -> {
                    getString(R.string.error_no_internet)
                }

                is SocketTimeoutException -> {
                    getString(R.string.playback_audio_timeout)
                }

                is IOException -> {
                    getString(R.string.playback_audio_network_error)
                }

                else -> {
                    error.message?.takeIf { it.isNotBlank() } ?: getString(R.string.playback_unknown_error)
                }
            }
        }

    private fun recordPlayHistory(
        song: SongItem,
        playTimeMs: Long,
    ) {
        val historyDurationMs = Settings.shared.historyDuration.times(1000f)
        if (playTimeMs < historyDurationMs || Settings.shared.pauseListenHistory) return

        serviceScope.launch(Dispatchers.IO) {
            try {
                database.dao().upsert(
                    SongEntity(
                        id = song.id,
                        title = song.title,
                        duration = song.duration?.toInt() ?: -1,
                        thumbnailUrl = song.thumbnail,
                        albumName = song.album?.name,
                        albumId = song.album?.id,
                    ),
                )

                song.artists.forEachIndexed { index, artist ->
                    database.dao().upsert(
                        ArtistEntity(
                            id = artist.id ?: "unknown",
                            name = artist.name,
                            thumbnailUrl = artist.thumbnail,
                        ),
                    )
                    database.dao().upsert(
                        SongArtistMap(
                            songId = song.id,
                            artistId = artist.id ?: "unknown",
                            position = index,
                        ),
                    )
                }

                database.dao().insert(
                    Event(
                        songId = song.id,
                        timestamp = Clock.System.now().toLocalDateTime(TimeZone.UTC),
                        playTime = playTimeMs,
                    ),
                )
            } catch (_: SQLException) {
            }
        }
    }
}
