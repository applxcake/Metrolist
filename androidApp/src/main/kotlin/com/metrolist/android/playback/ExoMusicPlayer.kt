package com.metrolist.android.playback

import android.content.Context
import android.os.SystemClock
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.TrackSelectionParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheKeyFactory
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlaybackStats
import androidx.media3.exoplayer.analytics.PlaybackStatsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaLoadData
import com.metrolist.android.extensions.toPlatformMediaMetadata
import com.metrolist.android.playback.sabr.PlaybackDataSource
import com.metrolist.android.playback.sabr.SabrDataSource
import com.metrolist.android.playback.sabr.SabrLoadErrorHandlingPolicy
import com.metrolist.android.playback.sabr.SabrPlaybackDiagnostics
import com.metrolist.android.playback.sabr.SabrPlaybackTelemetry
import com.metrolist.android.playback.sabr.SabrSeekCoordinator
import com.metrolist.shared.api.innertube.sabr.ExperimentalSabrApi
import com.metrolist.shared.api.innertube.sabr.SabrAudioStream
import com.metrolist.shared.api.innertube.sabr.SabrFailureKind
import com.metrolist.shared.api.innertube.sabr.findSabrProtocolException
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.youtube.playback.PlaybackErrorMessages
import com.metrolist.shared.youtube.playback.PlaybackEventKind
import com.metrolist.shared.youtube.playback.PlaybackEventLog
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.metrolist.shared.youtube.playback.toPlaybackLogDetails
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.time.Duration.Companion.milliseconds

internal fun calculateCrossfadeVolume(
    requestedVolume: Float,
    normalizationGain: Float,
    sleepTimerGain: Float,
    crossfadeFactor: Float,
): Float =
    (
        (requestedVolume * normalizationGain).coerceIn(0f, 1f) *
            sleepTimerGain.coerceIn(0f, 1f) *
            crossfadeFactor.coerceIn(0f, 1f)
    ).coerceIn(0f, 1f)

internal fun isCrossfadeIncomingReady(
    playbackState: Int,
    isPlaying: Boolean,
    currentIndex: Int,
    expectedIndex: Int,
): Boolean = playbackState == Player.STATE_READY && isPlaying && currentIndex == expectedIndex

internal fun crossfadeQueueMutationTouchesActivePair(
    mutationIndex: Int,
    incomingIndex: Int,
): Boolean = incomingIndex >= 0 && mutationIndex in 0..incomingIndex

internal fun equalPowerOutgoingGain(progress: Float): Float = cos(progress.coerceIn(0f, 1f) * PI.toFloat() / 2f).coerceIn(0f, 1f)

internal fun equalPowerIncomingGain(progress: Float): Float = sin(progress.coerceIn(0f, 1f) * PI.toFloat() / 2f).coerceIn(0f, 1f)

internal fun crossfadeMediaDurationMs(
    wallClockDurationMs: Long,
    playbackSpeed: Float,
): Long = (wallClockDurationMs * playbackSpeed.coerceAtLeast(0.1f)).toLong().coerceAtLeast(1L)

internal fun crossfadeProgress(
    wallClockProgress: Float,
    outgoingMediaProgress: Float,
): Float = maxOf(wallClockProgress, outgoingMediaProgress).coerceIn(0f, 1f)

internal fun shouldCacheVideoRequest(
    uriScheme: String?,
    configuredCacheLimitMb: Int,
    currentCacheLimitMb: Int,
): Boolean =
    uriScheme == "metrolistvideo" &&
        configuredCacheLimitMb != 0 &&
        currentCacheLimitMb == configuredCacheLimitMb

internal fun playbackTargetMatches(
    expected: ExoMusicPlayer.PlaybackTarget,
    actualIndex: Int,
    actualResourceKey: String?,
    songIdAtIndex: String?,
    expectedSongId: String,
): Boolean =
    actualIndex == expected.index &&
        actualResourceKey == expected.resourceKey &&
        songIdAtIndex == expectedSongId

internal fun isUnresolvedPlaybackUri(uri: String?): Boolean = uri?.startsWith("metrolist://") == true && playbackResourceKey(uri) == null

internal data class QueueTimelineItem(
    val mediaId: String,
    val resourceKey: String?,
)

internal fun synchronizeQueueSongsById(
    currentSongs: List<SongItem>,
    externalSongsByResourceKey: Map<String, SongItem>,
    timelineItems: List<QueueTimelineItem>,
): List<SongItem>? {
    val currentSongsById = currentSongs.groupByTo(HashMap(), SongItem::id).mapValues { (_, songs) -> ArrayDeque(songs) }
    return timelineItems.map { item ->
        item.resourceKey?.let(externalSongsByResourceKey::get)
            ?: currentSongsById[item.mediaId]?.removeFirstOrNull()
            ?: return null
    }
}

@OptIn(ExperimentalSabrApi::class)
@UnstableApi
class ExoMusicPlayer {
    companion object {
        private const val TAG = "ExoMusicPlayer"
        private const val MIN_RANGE_CHUNK_SIZE_BYTES = 256L * 1024L
        private const val CROSSFADE_PREPARATION_LEAD_MS = 3_000L
        private const val CROSSFADE_SYNC_TOLERANCE_MS = 40L
        private const val INITIAL_STALL_TIMEOUT_MS = 15_000L
        private const val VIDEO_STALL_TIMEOUT_MS = 12_000L

        internal fun videoCacheKey(
            videoId: String,
            itag: Int?,
        ): String = "music-video:$videoId:${itag ?: "unknown"}"
    }

    data class StreamFailure(
        val videoId: String,
        val clientName: String?,
        val profileId: String?,
        val responseCode: Int?,
        val urlHost: String?,
        val rangeHeader: String?,
        val playbackGeneration: Long,
        val playbackTarget: PlaybackTarget?,
        val sabrFailureKind: SabrFailureKind? = null,
        val error: PlaybackException? = null,
    )

    data class PlaybackTarget(
        val index: Int,
        val resourceKey: String,
    )

    private var exoPlayer: ExoPlayer? = null
    private var cacheDataSourceFactory: CacheDataSource.Factory? = null
    private var playbackCache: SimpleCache? = null
    private var smartVideoCacheKey: String? = null
    private val smartPrebufferMutex = Mutex()
    private var outgoingCrossfadePlayer: ExoPlayer? = null
    private val scope = CoroutineScope(Dispatchers.Main + SupervisorJob())

    private val _currentSong = MutableStateFlow<SongItem?>(null)
    val currentSong: StateFlow<SongItem?> = _currentSong.asStateFlow()

    private val _effectiveArtworkUrl = MutableStateFlow<String?>(null)
    val effectiveArtworkUrl: StateFlow<String?> = _effectiveArtworkUrl.asStateFlow()

    @Volatile
    private var _effectiveArtworkSongId: String? = null
    val effectiveArtworkSongId: String? get() = _effectiveArtworkSongId

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isPlaybackRequested = MutableStateFlow(false)
    val isPlaybackRequested: StateFlow<Boolean> = _isPlaybackRequested.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _audioSessionId = MutableStateFlow(0)
    val audioSessionId: StateFlow<Int> = _audioSessionId.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _onEOF = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val onEOF: SharedFlow<Unit> = _onEOF.asSharedFlow()

    private val _currentPlaybackResource = MutableStateFlow<PlaybackResource?>(null)
    val currentPlaybackResource: StateFlow<PlaybackResource?> = _currentPlaybackResource.asStateFlow()
    private val resourcesByKey = ConcurrentHashMap<String, PlaybackResource>()
    private val nextResourceKey = AtomicLong()
    private val pendingExternalQueueSongsByResourceKey = ConcurrentHashMap<String, SongItem>()
    private var lastResolvedRangeHeader: String? = null
    private var lastRangeRecoveryKey: String? = null
    private var queueListenerAdded = false
    private var requestedVolume = 1f
    private var normalizationGain = 1f
    private var crossfadeFactor = 1f
    private var sleepTimerGain = 1f
    private var playbackGeneration = 0L
    private var isVideoViewerActive = false
    val videoViewerActive: Boolean get() = isVideoViewerActive
    val currentPlaybackGeneration: Long get() = playbackGeneration
    private var bufferRecoveryJob: Job? = null
    private var crossfadeJob: Job? = null
    private var crossfadeStartedForResourceKey: String? = null
    private var crossfadeGeneration = 0L
    private var activeCrossfadeGeneration = 0L
    private var activeCrossfadeIncomingIndex = -1
    private var outgoingCrossfadeFactor = 0f
    private var outgoingNormalizationGain = 1f
    private val attemptedStallRecoveries = mutableSetOf<String>()
    private val sabrSeekCoordinator = SabrSeekCoordinator()
    private val sabrPlaybackDiagnostics = SabrPlaybackDiagnostics()

    // Store song mapping for queue playback
    private val _songQueue = MutableStateFlow<List<SongItem>>(emptyList())
    val songQueue: StateFlow<List<SongItem>> = _songQueue.asStateFlow()

    var onStreamExpired: ((failure: StreamFailure) -> Unit)? = null
    var onPlaybackError: ((mediaId: String?, error: PlaybackException) -> Unit)? = null
    var onObservedPlaybackError: ((mediaId: String?, error: PlaybackException) -> Unit)? = null
    var shouldCrossfade: (() -> Boolean)? = null
    var onPlaybackStatsReady: ((eventTime: AnalyticsListener.EventTime, playbackStats: PlaybackStats) -> Unit)? = null
    private var playbackStatsListener: PlaybackStatsListener? = null

    fun initialize(
        context: Context,
        cache: SimpleCache,
        configuredCacheLimitMb: Int,
    ) {
        if (exoPlayer != null) return

        val defaultHttpDataSourceFactory =
            DefaultHttpDataSource
                .Factory()
                .setConnectTimeoutMs(30_000)
                .setReadTimeoutMs(30_000)

        val httpDataSourceFactory =
            DataSource.Factory {
                val httpDataSource = defaultHttpDataSourceFactory.createDataSource()
                object : DataSource by httpDataSource {
                    override fun open(dataSpec: DataSpec): Long {
                        if (isUnresolvedPlaybackUri(dataSpec.uri.toString())) {
                            throw IOException("Unresolved playback queue item reached the HTTP data source")
                        }
                        return httpDataSource.open(dataSpec)
                    }
                }
            }

        val resourceProvider: (android.net.Uri) -> PlaybackResource? = { uri ->
            val resourceKey = uri.pathSegments.firstOrNull()
            if ((uri.scheme == "metrolist" || uri.scheme == "metrolistvideo") && uri.host == "resource" && !resourceKey.isNullOrBlank()) {
                resourcesByKey[resourceKey]
            } else {
                null
            }
        }

        val resolvingDataSourceFactory =
            ResolvingDataSource.Factory(
                DefaultDataSource.Factory(context, httpDataSourceFactory),
            ) { dataSpec ->
                val isVideoRequest = dataSpec.uri.scheme == "metrolistvideo"
                val res = resourceProvider(dataSpec.uri)
                if (res != null) {
                    val requestHeaders = linkedMapOf<String, String>()
                    requestHeaders.putAll(dataSpec.httpRequestHeaders)
                    requestHeaders.putAll(res.headers)

                    val start = dataSpec.position.coerceAtLeast(0L)
                    val chunkSize =
                        res.rangeChunkSizeBytes
                            .coerceAtLeast(MIN_RANGE_CHUNK_SIZE_BYTES)
                    val shouldUseBoundedRange = res.requireBoundedRange
                    val contentLength =
                        if (isVideoRequest) res.videoContentLengthBytes else res.contentLengthBytes
                    if (shouldUseBoundedRange) {
                        val boundedEnd =
                            resolveBoundedRangeEnd(
                                start = start,
                                requestedLength =
                                    dataSpec.length.takeIf {
                                        it != C.LENGTH_UNSET.toLong() && it > 0L
                                    },
                                contentLength = contentLength,
                                chunkSize = chunkSize,
                                useRangeChunks = res.useRangeChunks,
                            )
                        if (boundedEnd != null) {
                            requestHeaders["Range"] = "bytes=$start-$boundedEnd"
                            lastResolvedRangeHeader = requestHeaders["Range"]
                        }
                    }

                    val resolvedDataSpec =
                        dataSpec
                            .buildUpon()
                            .setUri(if (isVideoRequest) res.videoUrl.orEmpty() else res.url)
                            .setHttpRequestHeaders(requestHeaders)
                    if (shouldUseBoundedRange) {
                        resolveBoundedRangeEnd(
                            start = start,
                            requestedLength =
                                dataSpec.length.takeIf {
                                    it != C.LENGTH_UNSET.toLong() && it > 0L
                                },
                            contentLength = contentLength,
                            chunkSize = chunkSize,
                            useRangeChunks = res.useRangeChunks,
                        )?.let { boundedEnd -> resolvedDataSpec.setLength(boundedEnd - start + 1L) }
                    }
                    resolvedDataSpec.build()
                } else {
                    dataSpec
                }
            }
        val rangeAwareDataSourceFactory =
            DataSource.Factory {
                RangeAwareDataSource(
                    fallbackDataSource = resolvingDataSourceFactory.createDataSource(),
                    chunkDataSourceFactory = httpDataSourceFactory,
                    resourceProvider = resourceProvider,
                )
            }

        val cacheKeyFactory =
            CacheKeyFactory { dataSpec ->
                if (dataSpec.uri.scheme == "metrolistvideo") {
                    resourceProvider(dataSpec.uri)?.let { resource ->
                        videoCacheKey(resource.videoId, resource.videoItag)
                    } ?: dataSpec.uri.toString()
                } else {
                    dataSpec.key ?: dataSpec.uri.toString()
                }
            }
        val directPlaybackDataSourceFactory =
            CacheDataSource
                .Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(rangeAwareDataSourceFactory)
                .setCacheKeyFactory(cacheKeyFactory)
                .setCacheWriteDataSinkFactory(null)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        cacheDataSourceFactory =
            CacheDataSource
                .Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(rangeAwareDataSourceFactory)
                .setCacheKeyFactory(cacheKeyFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        playbackCache = cache
        val playbackDataSourceFactory =
            PlaybackDataSource.Factory(
                directFactory = directPlaybackDataSourceFactory,
                cachedVideoFactory = requireNotNull(cacheDataSourceFactory),
                sabrFactory =
                    SabrDataSource.Factory(
                        resourceProvider = resourceProvider,
                        streamProvider = { bootstrap, initialPlayerTimeMs ->
                            SabrAudioStream(
                                httpClient = GlobalYouTube.client,
                                bootstrap = bootstrap,
                                playbackPositionMs = { playbackPositionFor(bootstrap.videoId) },
                                initialPlayerTimeMs = initialPlayerTimeMs,
                                onResponse = { diagnostics ->
                                    sabrPlaybackDiagnostics.recordResponse(bootstrap.videoId, diagnostics)
                                },
                            ).chunks()
                        },
                        initialPlayerTimeMs = { bootstrap, bytePosition ->
                            sabrSeekCoordinator.initialPlayerTimeMs(bootstrap.videoId, bytePosition, bootstrap.durationMs)
                        },
                        onChunk = { bootstrap, chunk -> sabrSeekCoordinator.recordChunk(bootstrap.videoId, chunk) },
                        onBytesTransferred = { bootstrap, count ->
                            sabrPlaybackDiagnostics.recordBytes(bootstrap.videoId, count)
                        },
                    ),
                shouldUseSabr = { uri -> resourceProvider(uri)?.isSabr == true },
                shouldCacheVideo = { uri ->
                    shouldCacheVideoRequest(
                        uriScheme = uri.scheme,
                        configuredCacheLimitMb = configuredCacheLimitMb,
                        currentCacheLimitMb = Settings.shared.maxSongCacheSize,
                    )
                },
            )

        val mediaSourceFactory =
            DefaultMediaSourceFactory(playbackDataSourceFactory)
                .setLoadErrorHandlingPolicy(SabrLoadErrorHandlingPolicy())
        val videoAwareMediaSourceFactory =
            VideoAwareMediaSourceFactory(mediaSourceFactory, resourcesByKey::get)
        val audioAttributes =
            AudioAttributes
                .Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .setUsage(C.USAGE_MEDIA)
                .build()
        val loadControl =
            DefaultLoadControl
                .Builder()
                .setBufferDurationsMs(60_000, 180_000, 3_000, 8_000)
                .build()

        exoPlayer =
            ExoPlayer
                .Builder(
                    context,
                    StableAudioRenderersFactory(context).apply {
                        setEnableDecoderFallback(true)
                    },
                ).setAudioAttributes(audioAttributes, true)
                .setMediaSourceFactory(videoAwareMediaSourceFactory)
                .setLoadControl(loadControl)
                .build()
                .apply {
                    setHandleAudioBecomingNoisy(true)
                    applyAudioPreferences(this)
                    playbackParameters = PlaybackParameters(Settings.shared.playbackSpeed.coerceIn(0.5f, 2f))
                    addListener(
                        object : Player.Listener {
                            override fun onIsPlayingChanged(isPlaying: Boolean) {
                                _isPlaying.value = isPlaying
                                val resource = _currentPlaybackResource.value
                                PlaybackEventLog.info(
                                    PlaybackEventKind.PLAYER,
                                    if (isPlaying) {
                                        "Audio is actually playing."
                                    } else {
                                        "Audio is not rendering (paused, buffering, or stalled)."
                                    },
                                    videoId = resource?.videoId ?: _currentSong.value?.id,
                                    clientName = resource?.clientName,
                                    profileId = resource?.profileId,
                                )
                            }

                            override fun onPlaybackStateChanged(playbackState: Int) {
                                _isPlaybackRequested.value = shouldPresentPlaying(playWhenReady, playbackState)
                                updateBufferRecovery(playbackState)
                                val resource = _currentPlaybackResource.value
                                val stateMessage = "Player state is now ${playbackStateName(playbackState)}."
                                val videoId = resource?.videoId ?: _currentSong.value?.id
                                if (playbackState == Player.STATE_BUFFERING && currentPosition > 5_000L && playWhenReady) {
                                    PlaybackEventLog.warn(
                                        PlaybackEventKind.PLAYER,
                                        "Playback stalled. $stateMessage",
                                        videoId = videoId,
                                        clientName = resource?.clientName,
                                        profileId = resource?.profileId,
                                        details = currentPlayerLogDetails(),
                                    )
                                } else {
                                    PlaybackEventLog.info(
                                        PlaybackEventKind.PLAYER,
                                        stateMessage,
                                        videoId = videoId,
                                        clientName = resource?.clientName,
                                        profileId = resource?.profileId,
                                    )
                                }
                                when (playbackState) {
                                    Player.STATE_ENDED -> {
                                        _onEOF.tryEmit(Unit)
                                    }

                                    Player.STATE_READY -> {
                                        updateResolvedDuration(duration)
                                    }

                                    else -> {}
                                }
                            }

                            override fun onPlayWhenReadyChanged(
                                playWhenReady: Boolean,
                                reason: Int,
                            ) {
                                _isPlaybackRequested.value = shouldPresentPlaying(playWhenReady, playbackState)
                                updateBufferRecovery(playbackState)
                                val resource = _currentPlaybackResource.value
                                PlaybackEventLog.info(
                                    PlaybackEventKind.PLAYER,
                                    if (playWhenReady) {
                                        "Play requested (${playWhenReadyReasonName(reason)})."
                                    } else {
                                        "Pause requested (${playWhenReadyReasonName(reason)})."
                                    },
                                    videoId = resource?.videoId ?: _currentSong.value?.id,
                                    clientName = resource?.clientName,
                                    profileId = resource?.profileId,
                                )
                            }

                            override fun onPositionDiscontinuity(
                                oldPosition: Player.PositionInfo,
                                newPosition: Player.PositionInfo,
                                reason: Int,
                            ) {
                                _currentPosition.value = newPosition.positionMs.coerceAtLeast(0L)
                                val resource = _currentPlaybackResource.value
                                PlaybackEventLog.info(
                                    PlaybackEventKind.PLAYER,
                                    buildString {
                                        append("Position jumped from ${oldPosition.positionMs}ms ")
                                        append("to ${newPosition.positionMs}ms ")
                                        append("(${discontinuityReasonName(reason)}).")
                                    },
                                    videoId = resource?.videoId ?: _currentSong.value?.id,
                                    clientName = resource?.clientName,
                                    profileId = resource?.profileId,
                                )
                                if (reason == Player.DISCONTINUITY_REASON_SEEK) {
                                    exoPlayer
                                        ?.currentMediaItem
                                        ?.let(::resourceForMediaItem)
                                        ?.takeIf { it.isSabr }
                                        ?.let { sabrSeekCoordinator.requestSeek(it.videoId, newPosition.positionMs) }
                                }
                            }

                            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                                _audioSessionId.value = audioSessionId
                            }

                            override fun onPlayerError(error: PlaybackException) {
                                Timber.tag(TAG).w(error, "player error code=%d message=%s", error.errorCode, error.message)
                                val resource = exoPlayer?.currentMediaItem?.let(::resourceForMediaItem) ?: _currentPlaybackResource.value
                                PlaybackEventLog.error(
                                    PlaybackEventKind.PLAYER,
                                    describePlaybackException(error, resource),
                                    videoId = resource?.videoId ?: exoPlayer?.currentMediaItem?.mediaId,
                                    clientName = resource?.clientName,
                                    profileId = resource?.profileId,
                                    details =
                                        currentPlayerLogDetails() +
                                            playbackExceptionLogDetails(error, resource),
                                    error = error,
                                )
                                onObservedPlaybackError?.invoke(exoPlayer?.currentMediaItem?.mediaId, error)
                                var handledByStreamRefresh = false
                                val sabrFailure = error.findSabrProtocolException()
                                if (sabrFailure != null) {
                                    val mediaId = exoPlayer?.currentMediaItem?.mediaId
                                    val resource = exoPlayer?.currentMediaItem?.let(::resourceForMediaItem)
                                    if (resource?.isSabr == true && resource.videoId == mediaId) {
                                        handledByStreamRefresh = true
                                        onStreamExpired?.invoke(
                                            StreamFailure(
                                                videoId = resource.videoId,
                                                clientName = resource.clientName,
                                                profileId = resource.profileId,
                                                responseCode = null,
                                                urlHost = null,
                                                rangeHeader = null,
                                                playbackGeneration = playbackGeneration,
                                                playbackTarget = currentPlaybackTarget(),
                                                sabrFailureKind = sabrFailure.kind,
                                                error = error,
                                            ),
                                        )
                                    }
                                }
                                if (!handledByStreamRefresh && error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS) {
                                    val cause =
                                        generateSequence<Throwable>(error) { current ->
                                            current.cause?.takeUnless { it === current }
                                        }.filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                                            .firstOrNull()
                                    if (cause != null &&
                                        (cause.responseCode == 403 || cause.responseCode == 410 || cause.responseCode == 416)
                                    ) {
                                        val mediaId = exoPlayer?.currentMediaItem?.mediaId
                                        val activeResource =
                                            exoPlayer?.currentMediaItem?.let(::resourceForMediaItem)
                                                ?: _currentPlaybackResource.value
                                        activeResource?.let { resource ->
                                            if (cause.responseCode == 416 && resource.requireBoundedRange) {
                                                val recoveryKey = "${resource.videoId}:${resource.profileId}:${_currentPosition.value}"
                                                if (lastRangeRecoveryKey != recoveryKey) {
                                                    lastRangeRecoveryKey = recoveryKey
                                                    val currentSong = _currentSong.value
                                                    if (currentSong != null) {
                                                        Timber.tag(TAG).w(
                                                            "range strategy 416 detected, retrying once unbounded videoId=%s client=%s profile=%s position=%d prevRange=%s",
                                                            resource.videoId,
                                                            resource.clientName,
                                                            resource.profileId,
                                                            _currentPosition.value,
                                                            lastResolvedRangeHeader ?: "unknown",
                                                        )
                                                        retryCurrentItemUnbounded(currentSong, resource.copy(requireBoundedRange = false))
                                                        return
                                                    }
                                                }
                                            }
                                            val failure =
                                                StreamFailure(
                                                    videoId = resource.videoId,
                                                    clientName = resource.clientName,
                                                    profileId = resource.profileId,
                                                    responseCode = cause.responseCode,
                                                    urlHost = kotlin.runCatching { resource.url.toUri().host }.getOrNull(),
                                                    rangeHeader =
                                                        cause.headerFields["content-range"]?.firstOrNull() ?: lastResolvedRangeHeader,
                                                    playbackGeneration = playbackGeneration,
                                                    playbackTarget = currentPlaybackTarget(),
                                                    error = error,
                                                )
                                            Timber.tag(TAG).w(
                                                "stream profile failed videoId=%s client=%s profile=%s host=%s httpCode=%d range=%s",
                                                failure.videoId,
                                                failure.clientName ?: "unknown",
                                                failure.profileId ?: "unknown",
                                                failure.urlHost ?: "unknown",
                                                failure.responseCode ?: -1,
                                                failure.rangeHeader ?: "unknown",
                                            )
                                            handledByStreamRefresh = true
                                            onStreamExpired?.invoke(failure)
                                        }
                                    }
                                }
                                if (!handledByStreamRefresh) {
                                    onPlaybackError?.invoke(exoPlayer?.currentMediaItem?.mediaId, error)
                                }
                            }
                        },
                    )

                    // Add AnalyticsListener for playback stats
                    playbackStatsListener =
                        PlaybackStatsListener(false) { eventTime, playbackStats ->
                            onPlaybackStatsReady?.invoke(eventTime, playbackStats)
                        }
                    playbackStatsListener?.let { addAnalyticsListener(it) }
                    addAnalyticsListener(
                        object : AnalyticsListener {
                            override fun onAudioDecoderInitialized(
                                eventTime: AnalyticsListener.EventTime,
                                decoderName: String,
                                initializedTimestampMs: Long,
                                initializationDurationMs: Long,
                            ) {
                                val resource = _currentPlaybackResource.value
                                PlaybackEventLog.info(
                                    PlaybackEventKind.PLAYER,
                                    "Audio decoder initialized: $decoderName (${initializationDurationMs}ms).",
                                    videoId = resource?.videoId ?: _currentSong.value?.id,
                                    clientName = resource?.clientName,
                                    profileId = resource?.profileId,
                                    details =
                                        mapOf(
                                            "decoder" to decoderName,
                                            "decoderInitMs" to initializationDurationMs.toString(),
                                        ) + currentPlayerLogDetails(),
                                )
                            }

                            override fun onAudioCodecError(
                                eventTime: AnalyticsListener.EventTime,
                                audioCodecError: Exception,
                            ) {
                                val resource = _currentPlaybackResource.value
                                PlaybackEventLog.error(
                                    PlaybackEventKind.PLAYER,
                                    "Audio codec error. ${PlaybackErrorMessages.describe(audioCodecError)}",
                                    videoId = resource?.videoId ?: _currentSong.value?.id,
                                    clientName = resource?.clientName,
                                    profileId = resource?.profileId,
                                    details = currentPlayerLogDetails(),
                                    error = audioCodecError,
                                )
                            }

                            override fun onDownstreamFormatChanged(
                                eventTime: AnalyticsListener.EventTime,
                                mediaLoadData: MediaLoadData,
                            ) {
                                val format = mediaLoadData.trackFormat ?: return
                                val resource = _currentPlaybackResource.value
                                val track =
                                    when (mediaLoadData.trackType) {
                                        C.TRACK_TYPE_AUDIO -> "audio"
                                        C.TRACK_TYPE_VIDEO -> "video"
                                        else -> "track${mediaLoadData.trackType}"
                                    }
                                PlaybackEventLog.info(
                                    PlaybackEventKind.PLAYER,
                                    "Selected $track format ${format.sampleMimeType ?: format.containerMimeType ?: "unknown"}.",
                                    videoId = resource?.videoId ?: _currentSong.value?.id,
                                    clientName = resource?.clientName,
                                    profileId = resource?.profileId,
                                    details =
                                        buildMap {
                                            put("trackType", track)
                                            format.id?.let { put("formatId", it) }
                                            format.sampleMimeType?.let { put("mime", it) }
                                            format.codecs?.let { put("codecs", it) }
                                            if (format.bitrate != Format.NO_VALUE) put("bitrate", format.bitrate.toString())
                                            if (format.sampleRate != Format.NO_VALUE) put("sampleRate", format.sampleRate.toString())
                                            if (format.channelCount != Format.NO_VALUE) {
                                                put("channels", format.channelCount.toString())
                                            }
                                            if (format.width != Format.NO_VALUE) put("width", format.width.toString())
                                            if (format.height != Format.NO_VALUE) put("height", format.height.toString())
                                        },
                                )
                            }
                        },
                    )
                }

        outgoingCrossfadePlayer =
            ExoPlayer
                .Builder(
                    context,
                    StableAudioRenderersFactory(context).apply {
                        setEnableDecoderFallback(true)
                    },
                ).setAudioAttributes(audioAttributes, false)
                .setMediaSourceFactory(mediaSourceFactory)
                .build()
                .apply {
                    applyAudioPreferences(this)
                    trackSelectionParameters =
                        trackSelectionParameters
                            .buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                            .build()
                }

        // Start position polling
        scope.launch {
            while (isActive) {
                exoPlayer?.let { player ->
                    if (player.duration > 0) {
                        updateResolvedDuration(player.duration)
                    }
                    _currentPosition.value = player.currentPosition.coerceAtLeast(0L)
                    updateCrossfade(player)
                }
                delay(50.milliseconds)
            }
        }
    }

    fun play(
        song: SongItem,
        resource: PlaybackResource,
        startPositionMs: Long = 0,
        playWhenReady: Boolean = true,
    ) {
        cancelCrossfade()
        playbackGeneration++
        _currentPlaybackResource.value = resource
        if (resource.isSabr) {
            sabrSeekCoordinator.clear(resource.videoId)
            sabrPlaybackDiagnostics.begin(resource.videoId, resource.profileId)
            if (startPositionMs > 0L) sabrSeekCoordinator.requestSeek(resource.videoId, startPositionMs)
        } else {
            sabrPlaybackDiagnostics.clear(resource.videoId)
            sabrSeekCoordinator.clear(resource.videoId)
        }
        PlaybackErrorReporter.setActivePlayback(song, resource)
        PlaybackEventLog.info(
            PlaybackEventKind.PLAYER,
            buildString {
                append("Preparing ${if (resource.isSabr) "SABR" else "direct"} playback")
                append(" via ${resource.clientName}/${resource.profileId}")
                if (startPositionMs > 0L) append(" starting at ${startPositionMs}ms")
                append(if (playWhenReady) "." else " paused.")
            },
            videoId = resource.videoId,
            clientName = resource.clientName,
            profileId = resource.profileId,
            details = song.toPlaybackLogDetails() + resource.toPlaybackLogDetails(),
        )
        lastResolvedRangeHeader = null
        if (resource.requireBoundedRange) {
            lastRangeRecoveryKey = null
        }
        _effectiveArtworkUrl.value = null
        _effectiveArtworkSongId = null
        _currentSong.value = song
        _songQueue.value = listOf(song)
        exoPlayer?.let(::ensureQueueListener)

        exoPlayer?.let { player ->
            player.setMediaItem(buildMediaItem(song, resource), startPositionMs)
            player.prepare()
            if (playWhenReady) player.play() else player.pause()

            updateNormalizationGain(resource)
        }
    }

    fun buildMediaItem(
        song: SongItem,
        resource: PlaybackResource,
        artworkUrl: String? = null,
    ): MediaItem {
        val resourceKey = bindPlaybackResource(resource)
        return MediaItem
            .Builder()
            .setMediaId(song.id)
            .setUri(playbackMediaUri(resourceKey, resource.hasVideo, resource.videoItag))
            .setMimeType(resource.mimeType)
            .setMediaMetadata(song.toPlatformMediaMetadata(artworkUrl ?: song.thumbnail))
            .build()
    }

    private fun bindPlaybackResource(resource: PlaybackResource): String =
        "resource-${nextResourceKey.incrementAndGet()}".also { resourcesByKey[it] = resource }

    private fun resourceForMediaItem(mediaItem: MediaItem?): PlaybackResource? =
        playbackResourceKey(mediaItem?.localConfiguration?.uri?.toString())?.let(resourcesByKey::get)

    fun clearSabrSeekState() {
        sabrSeekCoordinator.clear()
    }

    fun playSongs(
        songs: List<SongItem>,
        startIndex: Int = 0,
    ) {
        if (songs.isEmpty()) return
        _songQueue.value = songs
        _effectiveArtworkUrl.value = null
        _effectiveArtworkSongId = null
        _currentSong.value = songs.getOrNull(startIndex)
        exoPlayer?.let(::ensureQueueListener)
    }

    fun rememberExternalQueueSongs(
        songs: List<SongItem>,
        items: List<MediaItem>,
    ) {
        songs.zip(items).forEach { (song, item) ->
            playbackResourceKey(item.localConfiguration?.uri?.toString())?.let { resourceKey ->
                pendingExternalQueueSongsByResourceKey[resourceKey] = song
            }
        }
    }

    fun showPendingPlayback(
        songs: List<SongItem>,
        startIndex: Int = 0,
    ) {
        if (songs.isEmpty()) return
        _songQueue.value = songs
        _effectiveArtworkUrl.value = null
        _effectiveArtworkSongId = null
        _currentSong.value = songs.getOrNull(startIndex.coerceIn(0, songs.lastIndex))
        _currentPosition.value = 0L
        _duration.value = songs.getOrNull(startIndex.coerceIn(0, songs.lastIndex))?.duration?.times(1000L) ?: 0L
    }

    private fun updateResolvedDuration(durationMs: Long) {
        val resolvedDurationMs = durationMs.coerceAtLeast(0L)
        _duration.value = resolvedDurationMs
        if (resolvedDurationMs <= 0L) return

        val index = currentMediaItemIndex
        val current = _songQueue.value.getOrNull(index) ?: return
        val knownDuration = current.duration
        if (knownDuration != null && knownDuration > 0L) return

        val updated = current.copy(duration = (resolvedDurationMs + 500L) / 1_000L)
        val songs = _songQueue.value.toMutableList()
        songs[index] = updated
        _songQueue.value = songs
        if (_currentSong.value?.id == updated.id) _currentSong.value = updated
    }

    fun pause() {
        cancelCrossfade()
        PlaybackEventLog.info(
            PlaybackEventKind.PLAYER,
            "Pause requested.",
            videoId = _currentSong.value?.id,
            clientName = _currentPlaybackResource.value?.clientName,
            profileId = _currentPlaybackResource.value?.profileId,
        )
        exoPlayer?.pause()
    }

    fun resume() {
        PlaybackEventLog.info(
            PlaybackEventKind.PLAYER,
            "Resume requested.",
            videoId = _currentSong.value?.id,
            clientName = _currentPlaybackResource.value?.clientName,
            profileId = _currentPlaybackResource.value?.profileId,
        )
        exoPlayer?.let { player ->
            when (player.playbackState) {
                Player.STATE_IDLE -> if (player.mediaItemCount > 0) player.prepare()
                Player.STATE_ENDED -> player.seekToDefaultPosition()
            }
            player.play()
        }
    }

    fun stop() {
        cancelCrossfade()
        playbackGeneration++
        exoPlayer?.apply {
            stop()
            clearMediaItems()
        }
        _songQueue.value = emptyList()
        _effectiveArtworkUrl.value = null
        _effectiveArtworkSongId = null
        _currentSong.value = null
        _isPlaying.value = false
        _isPlaybackRequested.value = false
        _currentPosition.value = 0L
        _duration.value = 0L
        _currentPlaybackResource.value = null
        PlaybackErrorReporter.clearActivePlayback()
        pendingExternalQueueSongsByResourceKey.clear()
        lastResolvedRangeHeader = null
        lastRangeRecoveryKey = null
    }

    suspend fun prebufferVideo(
        resource: PlaybackResource,
        shouldContinue: () -> Boolean = { true },
    ) = smartPrebufferMutex.withLock {
        val videoUrl = resource.videoUrl?.takeIf { it.isNotBlank() } ?: return@withLock
        val dataSourceFactory = cacheDataSourceFactory ?: return@withLock
        val cache = playbackCache ?: return@withLock
        val cacheKey = videoCacheKey(resource.videoId, resource.videoItag)
        smartVideoCacheKey?.takeIf { it != cacheKey }?.let(cache::removeResource)
        smartVideoCacheKey = cacheKey
        val dataSpec =
            DataSpec
                .Builder()
                .setUri(videoUrl)
                .setKey(cacheKey)
                .setHttpRequestHeaders(resource.headers)
                .apply {
                    resource.videoContentLengthBytes?.takeIf { it > 0L }?.let(::setLength)
                }.build()
        lateinit var writer: CacheWriter
        writer =
            CacheWriter(dataSourceFactory.createDataSourceForDownloading(), dataSpec, null) { _, _, _ ->
                if (!shouldContinue()) writer.cancel()
            }
        suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { writer.cancel() }
            try {
                writer.cache()
                if (continuation.isActive) continuation.resume(Unit)
            } catch (error: Exception) {
                if (continuation.isActive) continuation.resumeWithException(error)
            }
        }
    }

    fun playbackResourceAt(index: Int): PlaybackResource? = resourceForMediaItem(getMediaItemAt(index))

    fun currentPlaybackTarget(): PlaybackTarget? {
        val player = exoPlayer ?: return null
        val index = player.currentMediaItemIndex
        val resourceKey =
            playbackResourceKey(
                player.currentMediaItem
                    ?.localConfiguration
                    ?.uri
                    ?.toString(),
            ) ?: return null
        if (resourcesByKey[resourceKey] == null) return null
        return PlaybackTarget(index, resourceKey)
    }

    fun seekTo(position: Long) {
        cancelCrossfade()
        PlaybackEventLog.info(
            PlaybackEventKind.PLAYER,
            "Seek requested to ${position.coerceAtLeast(0L)}ms.",
            videoId = _currentSong.value?.id,
            clientName = _currentPlaybackResource.value?.clientName,
            profileId = _currentPlaybackResource.value?.profileId,
        )
        exoPlayer?.seekTo(position.coerceAtLeast(0L))
        _currentPosition.value = position.coerceAtLeast(0L)
    }

    fun currentPositionForRecovery(): Long = exoPlayer?.currentPosition?.coerceAtLeast(0L) ?: _currentPosition.value

    fun sabrTelemetry(videoId: String): SabrPlaybackTelemetry? = sabrPlaybackDiagnostics.snapshot(videoId)

    internal fun currentPlayerLogDetails(extra: Map<String, String> = emptyMap()): Map<String, String> {
        val resource = _currentPlaybackResource.value
        return playerRuntimeLogDetails(
            player = exoPlayer,
            resource = resource,
            song = _currentSong.value,
            sabrTelemetry = resource?.takeIf { it.isSabr }?.let { sabrPlaybackDiagnostics.snapshot(it.videoId) },
            extra =
                buildMap {
                    lastResolvedRangeHeader?.let { put("lastRangeHeader", it) }
                    putAll(extra)
                },
        )
    }

    fun clearSabrTelemetry(videoId: String) {
        sabrPlaybackDiagnostics.clear(videoId)
    }

    fun recordSabrTokenRefresh(videoId: String) {
        sabrPlaybackDiagnostics.recordTokenRefresh(videoId)
    }

    fun setVolume(level: Int) {
        requestedVolume = (level / 100f).coerceIn(0f, 1f)
        applyEffectiveVolume()
        applyOutgoingCrossfadeVolume()
    }

    fun setPlaybackSpeed(speed: Float) {
        val parameters = PlaybackParameters(speed.coerceIn(0.5f, 2f))
        exoPlayer?.playbackParameters = parameters
    }

    fun replaceCurrentResource(
        expectedTarget: PlaybackTarget,
        song: SongItem,
        resource: PlaybackResource,
        startPositionMs: Long? = null,
        playWhenReady: Boolean? = null,
    ): Boolean {
        val player = exoPlayer ?: return false
        val actualResourceKey =
            playbackResourceKey(
                player.currentMediaItem
                    ?.localConfiguration
                    ?.uri
                    ?.toString(),
            )
        if (!playbackTargetMatches(
                expected = expectedTarget,
                actualIndex = player.currentMediaItemIndex,
                actualResourceKey = actualResourceKey,
                songIdAtIndex = _songQueue.value.getOrNull(expectedTarget.index)?.id,
                expectedSongId = song.id,
            )
        ) {
            return false
        }

        cancelCrossfade("current resource replacement")
        val positionMs = startPositionMs?.coerceAtLeast(0L) ?: player.currentPosition.coerceAtLeast(0L)
        val shouldPlay = playWhenReady ?: player.playWhenReady
        val previousResource = resourceForMediaItem(player.currentMediaItem)
        playbackGeneration++
        _currentPlaybackResource.value = resource
        if (resource.isSabr) {
            if (previousResource?.profileId != resource.profileId) sabrSeekCoordinator.clear(resource.videoId)
            sabrPlaybackDiagnostics.begin(resource.videoId, resource.profileId, preserveExisting = true)
            if (positionMs > 0L) sabrSeekCoordinator.requestSeek(resource.videoId, positionMs)
        } else {
            sabrSeekCoordinator.clear(resource.videoId)
        }
        PlaybackErrorReporter.setActivePlayback(song, resource)
        player.replaceMediaItem(expectedTarget.index, buildMediaItem(song, resource))
        player.prepare()
        player.seekTo(expectedTarget.index, positionMs)
        player.playWhenReady = shouldPlay
        updateNormalizationGain(resource)
        return true
    }

    fun setVideoViewerActive(active: Boolean) {
        isVideoViewerActive = active
    }

    fun setSleepTimerGain(gain: Float) {
        sleepTimerGain = gain.coerceIn(0f, 1f)
        applyEffectiveVolume()
        applyOutgoingCrossfadeVolume()
    }

    fun applyAudioPreferences() {
        exoPlayer?.let(::applyAudioPreferences)
        outgoingCrossfadePlayer?.let(::applyAudioPreferences)
        if (!Settings.shared.crossfadeEnabled) cancelCrossfade("crossfade disabled")
        updateNormalizationGain(_currentPlaybackResource.value)
    }

    fun setQueue(
        songs: List<SongItem>,
        startPlaying: Boolean,
    ) {
        // Queue management is handled by MusicQueue class
    }

    fun release() {
        Timber.tag(TAG).d("release player")
        PlaybackErrorReporter.clearActivePlayback()
        bufferRecoveryJob?.cancel()
        activeCrossfadeGeneration = 0L
        crossfadeGeneration++
        crossfadeJob?.cancel()
        crossfadeJob = null
        scope.cancel()
        val outgoing = outgoingCrossfadePlayer
        outgoingCrossfadePlayer = null
        val primary = exoPlayer
        exoPlayer = null
        outgoing?.release()
        primary?.release()
        resourcesByKey.clear()
        pendingExternalQueueSongsByResourceKey.clear()
        queueListenerAdded = false
    }

    // Additional methods for queue support
    fun playQueueItems(
        items: List<MediaItem>,
        songs: List<SongItem>,
        startIndex: Int = 0,
        startPositionMs: Long = 0,
        playWhenReady: Boolean = true,
    ) {
        cancelCrossfade()
        val queuePairs = items.zip(songs)
        val queueItems = queuePairs.map { it.first }
        val queueSongs = queuePairs.map { it.second }
        val adjustedStart = startIndex.coerceAtMost(queueSongs.lastIndex)

        _songQueue.value = queueSongs
        _effectiveArtworkUrl.value = null
        _effectiveArtworkSongId = null
        _currentSong.value = queueSongs.getOrNull(adjustedStart)
        exoPlayer?.let { player ->
            ensureQueueListener(player)
            player.setMediaItems(queueItems, adjustedStart, startPositionMs)
            player.prepare()
            if (playWhenReady) {
                player.play()
            } else {
                player.pause()
            }
        }
    }

    fun addToQueue(
        item: MediaItem,
        song: SongItem,
        index: Int? = null,
    ) {
        val currentSongs = _songQueue.value
        if (index != null && crossfadeQueueMutationTouchesActivePair(index, activeCrossfadeIncomingIndex)) {
            cancelCrossfade("queue insertion at active pair index=$index")
        }
        val mutableSongs = currentSongs.toMutableList()
        if (index != null && index in 0..mutableSongs.size) {
            exoPlayer?.addMediaItem(index, item)
            mutableSongs.add(index, song)
        } else {
            exoPlayer?.addMediaItem(item)
            mutableSongs.add(song)
        }
        _songQueue.value = mutableSongs
    }

    fun addToQueue(
        items: List<MediaItem>,
        songs: List<SongItem>,
        index: Int? = null,
    ) {
        if (items.isEmpty() || songs.isEmpty()) return
        val currentSongs = _songQueue.value
        val pairs = items.zip(songs)
        if (pairs.isEmpty()) return
        if (index != null && crossfadeQueueMutationTouchesActivePair(index, activeCrossfadeIncomingIndex)) {
            cancelCrossfade("queue insertion at active pair index=$index")
        }
        val cappedSongs = pairs.map { it.second }
        val cappedItems = pairs.map { it.first }
        val mutableSongs = currentSongs.toMutableList()
        if (index != null && index in 0..mutableSongs.size) {
            exoPlayer?.addMediaItems(index, cappedItems)
            mutableSongs.addAll(index, cappedSongs)
        } else {
            exoPlayer?.addMediaItems(cappedItems)
            mutableSongs.addAll(cappedSongs)
        }
        _songQueue.value = mutableSongs
    }

    fun playNext(index: Int) {
        val currentIndex = currentMediaItemIndex
        if (index == currentIndex) return
        val targetIndex = if (index < currentIndex) currentIndex else currentIndex + 1
        moveQueueItem(index, targetIndex.coerceAtMost(_songQueue.value.size - 1))
    }

    private fun ensureQueueListener(player: ExoPlayer) {
        if (queueListenerAdded) return
        queueListenerAdded = true
        player.addListener(
            object : Player.Listener {
                override fun onMediaItemTransition(
                    mediaItem: MediaItem?,
                    reason: Int,
                ) {
                    val index = player.currentMediaItemIndex
                    val mediaId = mediaItem?.mediaId
                    playbackGeneration++
                    _currentPlaybackResource.value = resourceForMediaItem(mediaItem)
                    if (crossfadeJob?.isActive != true) crossfadeFactor = 1f
                    updateNormalizationGain(_currentPlaybackResource.value)
                    _effectiveArtworkUrl.value = null
                    _effectiveArtworkSongId = null
                    _currentSong.value = _songQueue.value.getOrNull(index)
                    updatePlaybackTelemetry()
                }

                override fun onTimelineChanged(
                    timeline: Timeline,
                    reason: Int,
                ) {
                    if (pendingExternalQueueSongsByResourceKey.isEmpty()) return
                    val externalSongsByResourceKey = pendingExternalQueueSongsByResourceKey.toMap()
                    val timelineItems =
                        List(timeline.windowCount) { index ->
                            val item = player.getMediaItemAt(index)
                            QueueTimelineItem(
                                mediaId = item.mediaId,
                                resourceKey = playbackResourceKey(item.localConfiguration?.uri?.toString()),
                            )
                        }
                    val synchronizedSongs =
                        synchronizeQueueSongsById(
                            currentSongs = _songQueue.value,
                            externalSongsByResourceKey = externalSongsByResourceKey,
                            timelineItems = timelineItems,
                        ) ?: return
                    _songQueue.value = synchronizedSongs
                    externalSongsByResourceKey.forEach { (resourceKey, song) ->
                        pendingExternalQueueSongsByResourceKey.remove(resourceKey, song)
                    }
                    syncCurrentSongFromPlayer()
                }
            },
        )
    }

    fun clearQueue() {
        cancelCrossfade()
        playbackGeneration++
        exoPlayer?.clearMediaItems()
        _songQueue.value = emptyList()
        pendingExternalQueueSongsByResourceKey.clear()
        _currentPlaybackResource.value = null
        PlaybackErrorReporter.clearActivePlayback()
    }

    fun skipToNext() {
        cancelCrossfade()
        PlaybackEventLog.info(
            PlaybackEventKind.QUEUE,
            "Skip to next requested.",
            videoId = _currentSong.value?.id,
        )
        exoPlayer?.seekToNext()
    }

    fun skipToPrevious() {
        cancelCrossfade()
        PlaybackEventLog.info(
            PlaybackEventKind.QUEUE,
            "Skip to previous requested.",
            videoId = _currentSong.value?.id,
        )
        exoPlayer?.seekToPrevious()
    }

    fun skipToQueueItem(index: Int) {
        cancelCrossfade()
        PlaybackEventLog.info(
            PlaybackEventKind.QUEUE,
            "Skip to queue index $index requested.",
            videoId = _songQueue.value.getOrNull(index)?.id,
        )
        exoPlayer?.seekToDefaultPosition(index)
    }

    val currentMediaItemIndex: Int
        get() = exoPlayer?.currentMediaItemIndex ?: -1

    val mediaItemCount: Int
        get() = exoPlayer?.mediaItemCount ?: 0

    fun getMediaItemAt(index: Int): MediaItem? =
        try {
            exoPlayer?.getMediaItemAt(index)
        } catch (_: Exception) {
            null
        }

    fun replaceQueueItem(
        index: Int,
        item: MediaItem,
        song: SongItem,
    ) {
        if (index !in _songQueue.value.indices) return
        if (crossfadeQueueMutationTouchesActivePair(index, activeCrossfadeIncomingIndex)) {
            cancelCrossfade("queue replacement at active pair index=$index")
        }
        exoPlayer?.replaceMediaItem(index, item)
        if (index == exoPlayer?.currentMediaItemIndex) {
            _currentPlaybackResource.value = resourceForMediaItem(item)
        }
    }

    /**
     * Retries the current item with the unbounded-range variant of its stream, preserving the
     * rest of the queue. Falls back to [play] only for single-item queues.
     */
    private fun retryCurrentItemUnbounded(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        cancelCrossfade()
        val index = exoPlayer?.currentMediaItemIndex ?: -1
        if (_songQueue.value.size <= 1) {
            play(song, resource, _currentPosition.value)
            return
        }
        if (_songQueue.value.getOrNull(index)?.id != song.id) return
        replaceQueueItem(index, buildMediaItem(song, resource), song)
        lastResolvedRangeHeader = null
        exoPlayer?.prepare()
        exoPlayer?.seekTo(_currentPosition.value.coerceAtLeast(0L))
        if (exoPlayer?.playWhenReady == true) exoPlayer?.play()
    }

    fun setRepeatMode(repeatMode: Int) {
        exoPlayer?.repeatMode = repeatMode
        if (repeatMode == Player.REPEAT_MODE_ONE) cancelCrossfade("repeat one enabled")
    }

    fun setShuffleModeEnabled(enabled: Boolean) {
        exoPlayer?.shuffleModeEnabled = enabled
    }

    fun removeQueueItem(index: Int) {
        cancelCrossfade()
        val mutableSongs = _songQueue.value.toMutableList()
        if (index in mutableSongs.indices) {
            exoPlayer?.removeMediaItem(index)
            mutableSongs.removeAt(index)
            _songQueue.value = mutableSongs
            syncCurrentSongFromPlayer()
        }
    }

    fun insertQueueItem(
        index: Int,
        item: MediaItem,
        song: SongItem,
    ) {
        addToQueue(item, song, index.coerceIn(0, _songQueue.value.size))
        syncCurrentSongFromPlayer()
    }

    fun moveQueueItem(
        fromIndex: Int,
        toIndex: Int,
    ) {
        cancelCrossfade()
        val mutableSongs = _songQueue.value.toMutableList()
        if (fromIndex in mutableSongs.indices && toIndex in mutableSongs.indices) {
            exoPlayer?.moveMediaItem(fromIndex, toIndex)
            val item = mutableSongs.removeAt(fromIndex)
            mutableSongs.add(toIndex, item)
            _songQueue.value = mutableSongs
            syncCurrentSongFromPlayer()
        }
    }

    private fun syncCurrentSongFromPlayer() {
        val index = currentMediaItemIndex
        val mediaId = exoPlayer?.currentMediaItem?.mediaId
        if (_currentSong.value?.id != mediaId) playbackGeneration++
        _currentPlaybackResource.value = resourceForMediaItem(exoPlayer?.currentMediaItem)
        _currentSong.value = _songQueue.value.getOrNull(index)
        updatePlaybackTelemetry()
        if (crossfadeJob?.isActive != true) crossfadeFactor = 1f
        updateNormalizationGain(_currentPlaybackResource.value)
    }

    private fun updatePlaybackTelemetry() {
        val song = _currentSong.value
        val resource = _currentPlaybackResource.value
        if (song != null && resource != null) {
            PlaybackErrorReporter.setActivePlayback(song, resource)
        } else {
            PlaybackErrorReporter.clearActivePlayback()
        }
    }

    private fun applyAudioPreferences(player: ExoPlayer) {
        player.skipSilenceEnabled = Settings.shared.skipSilence
        player.trackSelectionParameters =
            player.trackSelectionParameters
                .buildUpon()
                .setAudioOffloadPreferences(
                    TrackSelectionParameters.AudioOffloadPreferences
                        .Builder()
                        .setAudioOffloadMode(
                            TrackSelectionParameters.AudioOffloadPreferences.AUDIO_OFFLOAD_MODE_DISABLED,
                        ).build(),
                ).build()
    }

    private fun updateCrossfade(player: ExoPlayer) {
        val durationMs = (Settings.shared.crossfadeDuration * 1000f).toLong().coerceAtLeast(1L)
        val remainingMs = player.duration - player.currentPosition
        val preparationWindowMs =
            crossfadeMediaDurationMs(
                wallClockDurationMs = durationMs + CROSSFADE_PREPARATION_LEAD_MS,
                playbackSpeed = player.playbackParameters.speed,
            )
        val mediaId = player.currentMediaItem?.mediaId ?: return
        val resourceKey =
            playbackResourceKey(
                player.currentMediaItem
                    ?.localConfiguration
                    ?.uri
                    ?.toString(),
            ) ?: return
        val resource = resourceForMediaItem(player.currentMediaItem)
        if (resource?.isSabr == true || resource?.hasVideo == true) return
        if (crossfadeJob?.isActive == true) {
            if (!Settings.shared.crossfadeEnabled || shouldCrossfade?.invoke() == false) {
                cancelCrossfade("crossfade no longer allowed")
            } else if (outgoingCrossfadePlayer?.playbackParameters != player.playbackParameters) {
                outgoingCrossfadePlayer?.playbackParameters = player.playbackParameters
            }
            return
        }
        if (crossfadeStartedForResourceKey != null && crossfadeStartedForResourceKey != resourceKey && crossfadeJob?.isActive != true) {
            crossfadeStartedForResourceKey = null
        }
        if (!Settings.shared.crossfadeEnabled ||
            shouldCrossfade?.invoke() == false ||
            !player.isPlaying ||
            !player.hasNextMediaItem() ||
            player.repeatMode == Player.REPEAT_MODE_ONE ||
            player.duration <= 0L ||
            remainingMs !in 1L..preparationWindowMs ||
            crossfadeStartedForResourceKey == resourceKey ||
            crossfadeJob?.isActive == true
        ) {
            return
        }

        val nextIndex = player.nextMediaItemIndex
        val nextMediaId = getMediaItemAt(nextIndex)?.mediaId ?: return
        val nextResourceKey = playbackResourceKey(getMediaItemAt(nextIndex)?.localConfiguration?.uri?.toString()) ?: return
        val nextResource = playbackResourceAt(nextIndex) ?: return
        if (nextResource.hasVideo) return
        crossfadeStartedForResourceKey = resourceKey
        startCrossfade(player, nextIndex, nextMediaId, resourceKey, nextResourceKey, durationMs)
    }

    private fun startCrossfade(
        player: ExoPlayer,
        nextIndex: Int,
        nextMediaId: String,
        outgoingResourceKey: String,
        nextResourceKey: String,
        durationMs: Long,
    ) {
        val outgoing = outgoingCrossfadePlayer ?: return
        val outgoingItem = player.currentMediaItem ?: return
        val outgoingMediaId = outgoingItem.mediaId
        outgoingNormalizationGain = normalizationGain
        outgoingCrossfadeFactor = 0f
        val generation = ++crossfadeGeneration
        activeCrossfadeGeneration = generation
        activeCrossfadeIncomingIndex = nextIndex
        Timber.tag(TAG).d(
            "crossfade preparing generation=%d outgoing=%s incoming=%s durationMs=%d",
            generation,
            outgoingMediaId,
            nextMediaId,
            durationMs,
        )

        crossfadeJob =
            scope.launch {
                try {
                    outgoing.stop()
                    outgoing.clearMediaItems()
                    applyOutgoingCrossfadeVolume()
                    outgoing.playbackParameters = player.playbackParameters
                    outgoing.setMediaItem(outgoingItem, player.currentPosition.coerceAtLeast(0L))
                    outgoing.prepare()
                    val ready =
                        withTimeoutOrNull(2_500L.milliseconds) {
                            while (outgoing.playbackState != Player.STATE_READY) {
                                if (outgoing.playerError != null ||
                                    outgoing.playbackState == Player.STATE_ENDED
                                ) {
                                    return@withTimeoutOrNull false
                                }
                                delay(25L.milliseconds)
                            }
                            true
                        } == true
                    if (!ready ||
                        playbackResourceKey(
                            player.currentMediaItem
                                ?.localConfiguration
                                ?.uri
                                ?.toString(),
                        ) != outgoingResourceKey ||
                        player.nextMediaItemIndex != nextIndex ||
                        playbackResourceKey(
                            player
                                .getMediaItemAt(nextIndex)
                                .localConfiguration
                                ?.uri
                                ?.toString(),
                        ) != nextResourceKey
                    ) {
                        return@launch
                    }

                    outgoing.seekTo(player.currentPosition.coerceAtLeast(0L))
                    outgoing.play()
                    val started = awaitReadyAndPlaying(outgoing, 1_000L)
                    if (!started ||
                        playbackResourceKey(
                            player.currentMediaItem
                                ?.localConfiguration
                                ?.uri
                                ?.toString(),
                        ) != outgoingResourceKey ||
                        player.nextMediaItemIndex != nextIndex ||
                        playbackResourceKey(
                            player
                                .getMediaItemAt(nextIndex)
                                .localConfiguration
                                ?.uri
                                ?.toString(),
                        ) != nextResourceKey
                    ) {
                        return@launch
                    }

                    if (!synchronizeOutgoingPlayer(player, outgoing)) return@launch

                    while (
                        player.duration - player.currentPosition >
                        crossfadeMediaDurationMs(durationMs, player.playbackParameters.speed)
                    ) {
                        if (playbackResourceKey(
                                player.currentMediaItem
                                    ?.localConfiguration
                                    ?.uri
                                    ?.toString(),
                            ) != outgoingResourceKey ||
                            !player.isPlaying
                        ) {
                            return@launch
                        }
                        delay(25L.milliseconds)
                    }

                    if (!synchronizeOutgoingPlayer(player, outgoing) ||
                        playbackResourceKey(
                            player.currentMediaItem
                                ?.localConfiguration
                                ?.uri
                                ?.toString(),
                        ) != outgoingResourceKey ||
                        player.nextMediaItemIndex != nextIndex ||
                        playbackResourceKey(
                            player
                                .getMediaItemAt(nextIndex)
                                .localConfiguration
                                ?.uri
                                ?.toString(),
                        ) != nextResourceKey
                    ) {
                        return@launch
                    }
                    val handoffDriftMs = player.currentPosition - outgoing.currentPosition

                    crossfadeFactor = 0f
                    applyEffectiveVolume()
                    outgoingCrossfadeFactor = 1f
                    applyOutgoingCrossfadeVolume()
                    player.seekToDefaultPosition(nextIndex)
                    player.play()

                    var readySinceMs: Long? = null
                    val incomingStarted =
                        withTimeoutOrNull(durationMs.coerceAtLeast(1_000L).milliseconds) {
                            while (player.currentMediaItemIndex == nextIndex) {
                                if (player.playerError != null || player.playbackState == Player.STATE_ENDED) return@withTimeoutOrNull false
                                if (
                                    isCrossfadeIncomingReady(
                                        playbackState = player.playbackState,
                                        isPlaying = player.isPlaying,
                                        currentIndex = player.currentMediaItemIndex,
                                        expectedIndex = nextIndex,
                                    )
                                ) {
                                    val now = SystemClock.elapsedRealtime()
                                    val readySince = readySinceMs ?: now.also { readySinceMs = it }
                                    if (now - readySince >= 32L) return@withTimeoutOrNull true
                                } else {
                                    readySinceMs = null
                                }
                                delay(10L.milliseconds)
                            }
                            false
                        } == true
                    if (!incomingStarted) {
                        Timber.tag(TAG).w(
                            "crossfade aborted waiting for incoming state=%d isPlaying=%s index=%d expectedIndex=%d",
                            player.playbackState,
                            player.isPlaying,
                            player.currentMediaItemIndex,
                            nextIndex,
                        )
                        return@launch
                    }

                    val playbackSpeed = outgoing.playbackParameters.speed.coerceAtLeast(0.1f)
                    val outgoingRemainingMs =
                        if (outgoing.duration > outgoing.currentPosition) {
                            ((outgoing.duration - outgoing.currentPosition) / playbackSpeed).toLong()
                        } else {
                            durationMs
                        }
                    val effectiveDurationMs = minOf(durationMs, outgoingRemainingMs).coerceAtLeast(1L)
                    val outgoingStartPositionMs = outgoing.currentPosition
                    val outgoingMediaSpanMs =
                        (outgoing.duration - outgoingStartPositionMs)
                            .takeIf { it > 0L }
                            ?: crossfadeMediaDurationMs(effectiveDurationMs, playbackSpeed)
                    val fadeStart = SystemClock.elapsedRealtime()
                    var midpointLogged = false
                    Timber.tag(TAG).d(
                        "crossfade started durationMs=%d configuredDurationMs=%d driftMs=%d outgoingVolume=%.3f incomingVolume=%.3f",
                        effectiveDurationMs,
                        durationMs,
                        handoffDriftMs,
                        outgoing.volume,
                        player.volume,
                    )
                    while (
                        player.currentMediaItemIndex == nextIndex &&
                        playbackResourceKey(
                            player.currentMediaItem
                                ?.localConfiguration
                                ?.uri
                                ?.toString(),
                        ) == nextResourceKey
                    ) {
                        val wallClockProgress =
                            (SystemClock.elapsedRealtime() - fadeStart).toFloat() / effectiveDurationMs
                        val outgoingMediaProgress =
                            (outgoing.currentPosition - outgoingStartPositionMs).coerceAtLeast(0L).toFloat() /
                                outgoingMediaSpanMs
                        val progress = crossfadeProgress(wallClockProgress, outgoingMediaProgress)
                        outgoingCrossfadeFactor = equalPowerOutgoingGain(progress)
                        applyOutgoingCrossfadeVolume()
                        crossfadeFactor = equalPowerIncomingGain(progress)
                        applyEffectiveVolume()
                        if (!midpointLogged && progress >= 0.5f) {
                            midpointLogged = true
                            Timber.tag(TAG).d(
                                "crossfade midpoint outgoingVolume=%.3f incomingVolume=%.3f",
                                outgoing.volume,
                                player.volume,
                            )
                        }
                        if (progress >= 1f) break
                        delay(16L.milliseconds)
                    }
                    Timber.tag(TAG).d(
                        "crossfade completed outgoingVolume=%.3f incomingVolume=%.3f",
                        outgoing.volume,
                        player.volume,
                    )
                } finally {
                    if (activeCrossfadeGeneration == generation) {
                        if (outgoingCrossfadePlayer === outgoing) {
                            outgoing.stop()
                            outgoing.clearMediaItems()
                        }
                        activeCrossfadeGeneration = 0L
                        activeCrossfadeIncomingIndex = -1
                        crossfadeJob = null
                        outgoingCrossfadeFactor = 0f
                        crossfadeFactor = 1f
                        if (exoPlayer === player) {
                            applyEffectiveVolume()
                        }
                    }
                }
            }
    }

    private suspend fun synchronizeOutgoingPlayer(
        primary: ExoPlayer,
        outgoing: ExoPlayer,
    ): Boolean {
        if (abs(primary.currentPosition - outgoing.currentPosition) <= CROSSFADE_SYNC_TOLERANCE_MS) return true
        outgoing.seekTo(primary.currentPosition.coerceAtLeast(0L))
        return awaitReadyAndPlaying(outgoing, 1_000L)
    }

    private suspend fun awaitReadyAndPlaying(
        player: ExoPlayer,
        timeoutMs: Long,
    ): Boolean =
        withTimeoutOrNull(timeoutMs.milliseconds) {
            while (player.playbackState != Player.STATE_READY || !player.isPlaying) {
                if (player.playerError != null || player.playbackState == Player.STATE_ENDED) return@withTimeoutOrNull false
                delay(10L.milliseconds)
            }
            true
        } == true

    fun cancelCrossfadeTransition() {
        cancelCrossfade("queue session reset")
    }

    private fun cancelCrossfade(reason: String = "player operation") {
        if (activeCrossfadeGeneration != 0L || crossfadeJob?.isActive == true) {
            Timber.tag(TAG).d(
                "crossfade cancelled generation=%d reason=%s incomingIndex=%d",
                activeCrossfadeGeneration,
                reason,
                activeCrossfadeIncomingIndex,
            )
        }
        activeCrossfadeGeneration = 0L
        activeCrossfadeIncomingIndex = -1
        crossfadeGeneration++
        crossfadeJob?.cancel()
        crossfadeJob = null
        outgoingCrossfadePlayer?.stop()
        outgoingCrossfadePlayer?.clearMediaItems()
        outgoingCrossfadeFactor = 0f
        crossfadeStartedForResourceKey = null
        crossfadeFactor = 1f
        applyEffectiveVolume()
    }

    private fun applyOutgoingCrossfadeVolume() {
        outgoingCrossfadePlayer?.volume =
            calculateCrossfadeVolume(requestedVolume, outgoingNormalizationGain, sleepTimerGain, outgoingCrossfadeFactor)
    }

    private fun updateNormalizationGain(resource: PlaybackResource?) {
        normalizationGain =
            if (Settings.shared.audioNormalization) {
                resource?.loudnessDb?.let { 10f.pow(-it.toFloat() / 20f) } ?: 1f
            } else {
                1f
            }
        if (resource?.loudnessDb != null) {
            Timber.tag("AudioQuality").d(
                "normalization loudnessDb=%.1f gain=%.3f videoId=%s",
                resource.loudnessDb,
                normalizationGain,
                resource.videoId,
            )
        }
        applyEffectiveVolume()
    }

    private fun applyEffectiveVolume() {
        exoPlayer?.volume = calculateCrossfadeVolume(requestedVolume, normalizationGain, sleepTimerGain, crossfadeFactor)
    }

    private fun playbackPositionFor(videoId: String): Long = if (_currentSong.value?.id == videoId) _currentPosition.value else 0L

    private fun updateBufferRecovery(playbackState: Int) {
        val player = exoPlayer ?: return
        val resource = _currentPlaybackResource.value
        val isInitialBuffer = player.currentPosition < 5_000L
        val shouldWatch =
            playbackState == Player.STATE_BUFFERING &&
                player.playWhenReady &&
                resource != null &&
                (isInitialBuffer || resource.hasVideo)
        if (!shouldWatch) {
            bufferRecoveryJob?.cancel()
            bufferRecoveryJob = null
            return
        }

        val recoveryGeneration = playbackGeneration
        val recoveryKey = "$recoveryGeneration:${resource.videoId}:${resource.profileId}:${resource.videoHeight}"
        if (recoveryKey in attemptedStallRecoveries || bufferRecoveryJob?.isActive == true) return
        val stallTimeoutMs = if (resource.hasVideo) VIDEO_STALL_TIMEOUT_MS else INITIAL_STALL_TIMEOUT_MS
        bufferRecoveryJob =
            scope.launch {
                delay(stallTimeoutMs.milliseconds)
                val activePlayer = exoPlayer ?: return@launch
                val activeResource = _currentPlaybackResource.value ?: return@launch
                if (activePlayer.playbackState != Player.STATE_BUFFERING ||
                    !activePlayer.playWhenReady ||
                    activeResource.videoId != resource.videoId ||
                    activeResource.profileId != resource.profileId ||
                    playbackGeneration != recoveryGeneration ||
                    (!activeResource.hasVideo && activePlayer.currentPosition >= 5_000L)
                ) {
                    return@launch
                }
                attemptedStallRecoveries += recoveryKey
                Timber.tag(TAG).w(
                    "stream stalled, requesting alternate profile videoId=%s client=%s profile=%s position=%d video=%s",
                    resource.videoId,
                    resource.clientName,
                    resource.profileId,
                    activePlayer.currentPosition,
                    resource.hasVideo,
                )
                PlaybackEventLog.warn(
                    PlaybackEventKind.RECOVERY,
                    "Playback stalled for ${stallTimeoutMs}ms while buffering. Requesting a stream refresh for ${resource.clientName}/${resource.profileId} at ${activePlayer.currentPosition}ms.",
                    videoId = resource.videoId,
                    clientName = resource.clientName,
                    profileId = resource.profileId,
                    details = currentPlayerLogDetails(mapOf("stallTimeoutMs" to stallTimeoutMs.toString())),
                )
                onStreamExpired?.invoke(
                    StreamFailure(
                        videoId = resource.videoId,
                        clientName = resource.clientName,
                        profileId = resource.profileId,
                        responseCode = -1,
                        urlHost = runCatching { resource.url.toUri().host }.getOrNull(),
                        rangeHeader = lastResolvedRangeHeader,
                        playbackGeneration = recoveryGeneration,
                        playbackTarget = currentPlaybackTarget(),
                    ),
                )
            }
    }

    val exoPlayerInstance: ExoPlayer?
        get() = exoPlayer

    fun setEffectiveArtworkUrl(
        songId: String,
        url: String,
    ) {
        _effectiveArtworkSongId = songId
        _effectiveArtworkUrl.value = url
    }

    fun clearEffectiveArtworkUrl() {
        _effectiveArtworkSongId = null
        _effectiveArtworkUrl.value = null
    }
}

internal fun resolveBoundedRangeEnd(
    start: Long,
    requestedLength: Long?,
    contentLength: Long?,
    chunkSize: Long,
    useRangeChunks: Boolean,
): Long? {
    if (contentLength != null && start >= contentLength) return null
    val span =
        when {
            useRangeChunks -> chunkSize
            contentLength != null -> contentLength - start
            requestedLength != null -> requestedLength
            else -> chunkSize
        }.coerceAtLeast(1L)
    val requestedEnd = if (span - 1L > Long.MAX_VALUE - start) Long.MAX_VALUE else start + span - 1L
    return contentLength?.let { minOf(requestedEnd, it - 1L) } ?: requestedEnd
}
