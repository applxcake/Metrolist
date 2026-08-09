package com.metrolist.android.playback

import android.content.Context
import android.os.SystemClock
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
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
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.exoplayer.analytics.PlaybackStats
import androidx.media3.exoplayer.analytics.PlaybackStatsListener
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.metrolist.android.extensions.toPlatformMediaMetadata
import com.metrolist.android.playback.sabr.PlaybackDataSource
import com.metrolist.android.playback.sabr.SabrDataSource
import com.metrolist.shared.api.innertube.sabr.ExperimentalSabrApi
import com.metrolist.shared.api.innertube.sabr.SabrAudioStream
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.youtube.playback.PlaybackResource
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
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap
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

@OptIn(ExperimentalSabrApi::class)
@UnstableApi
class ExoMusicPlayer {
    companion object {
        private const val TAG = "ExoMusicPlayer"
        private const val MIN_RANGE_CHUNK_SIZE_BYTES = 256L * 1024L
        private const val CROSSFADE_PREPARATION_LEAD_MS = 3_000L
        private const val CROSSFADE_SYNC_TOLERANCE_MS = 40L
    }

    data class StreamFailure(
        val videoId: String,
        val clientName: String?,
        val profileId: String?,
        val responseCode: Int,
        val urlHost: String?,
        val rangeHeader: String?,
        val playbackGeneration: Long,
        val error: PlaybackException? = null,
    )

    private var exoPlayer: ExoPlayer? = null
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

    private var currentResource: PlaybackResource? = null
    val currentPlaybackResource: PlaybackResource? get() = currentResource
    private val resourcesByVideoId = ConcurrentHashMap<String, PlaybackResource>()
    private val knownSongsByVideoId = ConcurrentHashMap<String, SongItem>()
    private var lastResolvedRangeHeader: String? = null
    private var lastRangeRecoveryKey: String? = null
    private var queueListenerAdded = false
    private var requestedVolume = 1f
    private var normalizationGain = 1f
    private var crossfadeFactor = 1f
    private var sleepTimerGain = 1f
    private var playbackGeneration = 0L
    private var isVideoViewerActive = false
    val currentPlaybackGeneration: Long get() = playbackGeneration
    private var initialBufferRecoveryJob: Job? = null
    private var crossfadeJob: Job? = null
    private var crossfadeStartedForMediaId: String? = null
    private var crossfadeGeneration = 0L
    private var activeCrossfadeGeneration = 0L
    private var activeCrossfadeIncomingIndex = -1
    private var outgoingCrossfadeFactor = 0f
    private var outgoingNormalizationGain = 1f
    private val attemptedStallRecoveries = mutableSetOf<String>()

    // Store song mapping for queue playback
    private val _songQueue = MutableStateFlow<List<SongItem>>(emptyList())
    val songQueue: StateFlow<List<SongItem>> = _songQueue.asStateFlow()

    var onStreamExpired: ((failure: StreamFailure) -> Unit)? = null
    var onPlaybackError: ((mediaId: String?, error: PlaybackException) -> Unit)? = null
    var shouldCrossfade: (() -> Boolean)? = null
    var onPlaybackStatsReady: ((eventTime: AnalyticsListener.EventTime, playbackStats: PlaybackStats) -> Unit)? = null
    private var playbackStatsListener: PlaybackStatsListener? = null

    fun initialize(context: Context) {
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
                    override fun open(dataSpec: DataSpec): Long = httpDataSource.open(dataSpec)
                }
            }

        val resourceProvider: (android.net.Uri) -> PlaybackResource? = { uri ->
            val videoId = uri.host
            if (uri.scheme == "metrolist" && !videoId.isNullOrBlank()) {
                resourcesByVideoId[videoId] ?: currentResource?.takeIf { it.videoId == videoId }
            } else {
                null
            }
        }

        val resolvingDataSourceFactory =
            ResolvingDataSource.Factory(
                DefaultDataSource.Factory(context, httpDataSourceFactory),
            ) { dataSpec ->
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
                    val contentLength = res.contentLengthBytes
                    if (shouldUseBoundedRange) {
                        val requestedEnd =
                            if (contentLength != null && contentLength > 0L) {
                                // When content length is known, request the full remaining span in one shot.
                                // This avoids mid-track rollover to a new bounded chunk that some GVS URLs reject.
                                contentLength - 1L
                            } else if (dataSpec.length != C.LENGTH_UNSET.toLong() && dataSpec.length > 0L) {
                                start + dataSpec.length - 1L
                            } else {
                                // googlevideo often rejects open-ended ranges such as bytes=0-
                                start + chunkSize - 1L
                            }
                        val boundedEnd =
                            contentLength?.let { length ->
                                if (start >= length) -1L else minOf(requestedEnd, length - 1L)
                            } ?: requestedEnd
                        if (boundedEnd >= start) {
                            requestHeaders["Range"] = "bytes=$start-$boundedEnd"
                            lastResolvedRangeHeader = requestHeaders["Range"]
                        }
                    }

                    dataSpec
                        .buildUpon()
                        .setUri(res.url)
                        .setHttpRequestHeaders(requestHeaders)
                        .build()
                } else {
                    dataSpec
                }
            }

        val playbackDataSourceFactory =
            PlaybackDataSource.Factory(
                directFactory = resolvingDataSourceFactory,
                sabrFactory =
                    SabrDataSource.Factory(
                        resourceProvider = resourceProvider,
                        streamProvider = { bootstrap ->
                            SabrAudioStream(
                                httpClient = GlobalYouTube.client,
                                bootstrap = bootstrap,
                                playbackPositionMs = { playbackPositionFor(bootstrap.videoId) },
                            ).bytes()
                        },
                    ),
                shouldUseSabr = { uri -> resourceProvider(uri)?.isSabr == true },
            )

        val audioAttributes =
            AudioAttributes
                .Builder()
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .setUsage(C.USAGE_MEDIA)
                .build()
        val mediaSourceFactory = DefaultMediaSourceFactory(playbackDataSourceFactory)
        val loadControl =
            DefaultLoadControl
                .Builder()
                .setBufferDurationsMs(60_000, 180_000, 1_500, 5_000)
                .build()

        exoPlayer =
            ExoPlayer
                .Builder(
                    context,
                    StableAudioRenderersFactory(context).apply {
                        setEnableDecoderFallback(true)
                    },
                ).setAudioAttributes(audioAttributes, true)
                .setMediaSourceFactory(mediaSourceFactory)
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
                            }

                            override fun onPlaybackStateChanged(playbackState: Int) {
                                _isPlaybackRequested.value = shouldPresentPlaying(playWhenReady, playbackState)
                                updateInitialBufferRecovery(playbackState)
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
                                updateInitialBufferRecovery(playbackState)
                            }

                            override fun onPositionDiscontinuity(
                                oldPosition: Player.PositionInfo,
                                newPosition: Player.PositionInfo,
                                reason: Int,
                            ) {
                                _currentPosition.value = newPosition.positionMs.coerceAtLeast(0L)
                            }

                            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                                _audioSessionId.value = audioSessionId
                            }

                            override fun onPlayerError(error: PlaybackException) {
                                Timber.tag(TAG).w(error, "player error code=%d message=%s", error.errorCode, error.message)
                                var handledByStreamRefresh = false
                                if (error.errorCode == PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS) {
                                    val cause = error.cause as? HttpDataSource.InvalidResponseCodeException
                                    if (cause != null &&
                                        (cause.responseCode == 403 || cause.responseCode == 410 || cause.responseCode == 416)
                                    ) {
                                        val mediaId = exoPlayer?.currentMediaItem?.mediaId
                                        val activeResource =
                                            mediaId?.let { resourcesByVideoId[it] }
                                                ?: currentResource?.takeIf { it.videoId == mediaId }
                                                ?: currentResource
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
                                                        play(
                                                            song = currentSong,
                                                            resource = resource.copy(requireBoundedRange = false),
                                                            startPositionMs = _currentPosition.value,
                                                        )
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
                                                    error = error,
                                                )
                                            Timber.tag(TAG).w(
                                                "stream profile failed videoId=%s client=%s profile=%s host=%s httpCode=%d range=%s",
                                                failure.videoId,
                                                failure.clientName ?: "unknown",
                                                failure.profileId ?: "unknown",
                                                failure.urlHost ?: "unknown",
                                                failure.responseCode,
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
                .apply { applyAudioPreferences(this) }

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
    ) {
        cancelCrossfade()
        playbackGeneration++
        rememberPlaybackResource(resource)
        currentResource = resource
        PlaybackErrorReporter.setActivePlayback(song, resource)
        lastResolvedRangeHeader = null
        if (resource.requireBoundedRange) {
            lastRangeRecoveryKey = null
        }
        _effectiveArtworkUrl.value = null
        _effectiveArtworkSongId = null
        _currentSong.value = song
        _songQueue.value = listOf(song)
        knownSongsByVideoId[song.id] = song
        exoPlayer?.let(::ensureQueueListener)

        exoPlayer?.let { player ->
            val mediaItem =
                MediaItem
                    .Builder()
                    .setMediaId(song.id)
                    .setUri(
                        if (resource.url.startsWith("file:")) {
                            resource.url
                        } else {
                            "metrolist://${resource.videoId}"
                        },
                    ).setMediaMetadata(song.toPlatformMediaMetadata())
                    .build()

            player.setMediaItem(mediaItem, startPositionMs)
            player.prepare()
            player.play()

            updateNormalizationGain(resource)
        }
    }

    fun playSongs(
        songs: List<SongItem>,
        startIndex: Int = 0,
    ) {
        if (songs.isEmpty()) return
        _songQueue.value = songs
        songs.forEach { knownSongsByVideoId[it.id] = it }
        _effectiveArtworkUrl.value = null
        _effectiveArtworkSongId = null
        _currentSong.value = songs.getOrNull(startIndex)
        exoPlayer?.let(::ensureQueueListener)
    }

    fun rememberExternalQueueSongs(songs: List<SongItem>) {
        songs.forEach { knownSongsByVideoId[it.id] = it }
    }

    fun showPendingPlayback(
        songs: List<SongItem>,
        startIndex: Int = 0,
    ) {
        if (songs.isEmpty()) return
        _songQueue.value = songs
        songs.forEach { knownSongsByVideoId[it.id] = it }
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
        knownSongsByVideoId[updated.id] = updated
        _songQueue.value = songs
        if (_currentSong.value?.id == updated.id) _currentSong.value = updated
    }

    fun pause() {
        cancelCrossfade()
        exoPlayer?.pause()
    }

    fun resume() {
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
        currentResource = null
        PlaybackErrorReporter.clearActivePlayback()
        resourcesByVideoId.clear()
        knownSongsByVideoId.clear()
        lastResolvedRangeHeader = null
        lastRangeRecoveryKey = null
    }

    fun rememberPlaybackResource(resource: PlaybackResource) {
        resourcesByVideoId[resource.videoId] = resource
    }

    fun hasPlaybackResource(videoId: String): Boolean = currentResource?.videoId == videoId || resourcesByVideoId.containsKey(videoId)

    fun playbackResource(videoId: String): PlaybackResource? =
        resourcesByVideoId[videoId] ?: currentResource?.takeIf { it.videoId == videoId }

    fun seekTo(position: Long) {
        cancelCrossfade()
        exoPlayer?.seekTo(position.coerceAtLeast(0L))
        _currentPosition.value = position.coerceAtLeast(0L)
    }

    fun setVolume(level: Int) {
        requestedVolume = (level / 100f).coerceIn(0f, 1f)
        applyEffectiveVolume()
        applyOutgoingCrossfadeVolume()
    }

    fun setVideoViewerActive(active: Boolean) {
        isVideoViewerActive = active
        if (active) {
            exoPlayer?.volume = 0f
        } else {
            applyEffectiveVolume()
        }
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
        updateNormalizationGain(currentResource)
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
        initialBufferRecoveryJob?.cancel()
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
        queueSongs.forEach { knownSongsByVideoId[it.id] = it }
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
        knownSongsByVideoId[song.id] = song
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
        cappedSongs.forEach { knownSongsByVideoId[it.id] = it }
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
                    if (_currentSong.value?.id != mediaId) playbackGeneration++
                    currentResource =
                        mediaId?.let { resourcesByVideoId[it] }
                            ?: currentResource?.takeIf { it.videoId == mediaId }
                    if (crossfadeJob?.isActive != true) crossfadeFactor = 1f
                    updateNormalizationGain(currentResource)
                    _effectiveArtworkUrl.value = null
                    _effectiveArtworkSongId = null
                    _currentSong.value = _songQueue.value.getOrNull(index)
                    updatePlaybackTelemetry()
                }

                override fun onTimelineChanged(
                    timeline: Timeline,
                    reason: Int,
                ) {
                    val synchronizedSongs =
                        (0 until timeline.windowCount).mapNotNull { index ->
                            val mediaId = player.getMediaItemAt(index).mediaId
                            knownSongsByVideoId[mediaId] ?: _songQueue.value.firstOrNull { it.id == mediaId }
                        }
                    if (synchronizedSongs.size == timeline.windowCount) {
                        _songQueue.value = synchronizedSongs
                        syncCurrentSongFromPlayer()
                    }
                }
            },
        )
    }

    fun clearQueue() {
        cancelCrossfade()
        playbackGeneration++
        exoPlayer?.clearMediaItems()
        _songQueue.value = emptyList()
        resourcesByVideoId.clear()
        knownSongsByVideoId.clear()
        currentResource = null
        PlaybackErrorReporter.clearActivePlayback()
    }

    fun skipToNext() {
        cancelCrossfade()
        exoPlayer?.seekToNext()
    }

    fun skipToPrevious() {
        cancelCrossfade()
        exoPlayer?.seekToPrevious()
    }

    fun skipToQueueItem(index: Int) {
        cancelCrossfade()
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
        knownSongsByVideoId[song.id] = song
        exoPlayer?.replaceMediaItem(index, item)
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
        currentResource =
            mediaId?.let { resourcesByVideoId[it] }
                ?: currentResource?.takeIf { it.videoId == mediaId }
        _currentSong.value = _songQueue.value.getOrNull(index)
        updatePlaybackTelemetry()
        if (crossfadeJob?.isActive != true) crossfadeFactor = 1f
        updateNormalizationGain(currentResource)
    }

    private fun updatePlaybackTelemetry() {
        val song = _currentSong.value
        val resource = currentResource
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
        if (resourcesByVideoId[mediaId]?.isSabr == true) return
        if (crossfadeJob?.isActive == true) {
            if (!Settings.shared.crossfadeEnabled || shouldCrossfade?.invoke() == false) {
                cancelCrossfade("crossfade no longer allowed")
            } else if (outgoingCrossfadePlayer?.playbackParameters != player.playbackParameters) {
                outgoingCrossfadePlayer?.playbackParameters = player.playbackParameters
            }
            return
        }
        if (crossfadeStartedForMediaId != null && crossfadeStartedForMediaId != mediaId && crossfadeJob?.isActive != true) {
            crossfadeStartedForMediaId = null
        }
        if (!Settings.shared.crossfadeEnabled ||
            shouldCrossfade?.invoke() == false ||
            !player.isPlaying ||
            !player.hasNextMediaItem() ||
            player.repeatMode == Player.REPEAT_MODE_ONE ||
            player.duration <= 0L ||
            remainingMs !in 1L..preparationWindowMs ||
            crossfadeStartedForMediaId == mediaId ||
            crossfadeJob?.isActive == true
        ) {
            return
        }

        val nextIndex = player.nextMediaItemIndex
        val nextMediaId = getMediaItemAt(nextIndex)?.mediaId ?: return
        if (resourcesByVideoId[nextMediaId] == null) return
        crossfadeStartedForMediaId = mediaId
        startCrossfade(player, nextIndex, nextMediaId, durationMs)
    }

    private fun startCrossfade(
        player: ExoPlayer,
        nextIndex: Int,
        nextMediaId: String,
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
                        player.currentMediaItem?.mediaId != outgoingMediaId ||
                        player.nextMediaItemIndex != nextIndex ||
                        player.getMediaItemAt(nextIndex).mediaId != nextMediaId
                    ) {
                        return@launch
                    }

                    outgoing.seekTo(player.currentPosition.coerceAtLeast(0L))
                    outgoing.play()
                    val started = awaitReadyAndPlaying(outgoing, 1_000L)
                    if (!started ||
                        player.currentMediaItem?.mediaId != outgoingMediaId ||
                        player.nextMediaItemIndex != nextIndex ||
                        player.getMediaItemAt(nextIndex).mediaId != nextMediaId
                    ) {
                        return@launch
                    }

                    if (!synchronizeOutgoingPlayer(player, outgoing)) return@launch

                    while (
                        player.duration - player.currentPosition >
                        crossfadeMediaDurationMs(durationMs, player.playbackParameters.speed)
                    ) {
                        if (player.currentMediaItem?.mediaId != outgoingMediaId || !player.isPlaying) return@launch
                        delay(25L.milliseconds)
                    }

                    if (!synchronizeOutgoingPlayer(player, outgoing) ||
                        player.currentMediaItem?.mediaId != outgoingMediaId ||
                        player.nextMediaItemIndex != nextIndex ||
                        player.getMediaItemAt(nextIndex).mediaId != nextMediaId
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
                    while (player.currentMediaItemIndex == nextIndex && player.currentMediaItem?.mediaId == nextMediaId) {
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
        crossfadeStartedForMediaId = null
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

    private fun updateInitialBufferRecovery(playbackState: Int) {
        val player = exoPlayer ?: return
        val resource = currentResource
        val shouldWatch =
            playbackState == Player.STATE_BUFFERING &&
                player.playWhenReady &&
                player.currentPosition < 5_000L &&
                resource != null
        if (!shouldWatch) {
            initialBufferRecoveryJob?.cancel()
            initialBufferRecoveryJob = null
            return
        }

        val recoveryGeneration = playbackGeneration
        val recoveryKey = "$recoveryGeneration:${resource.videoId}:${resource.profileId}"
        if (recoveryKey in attemptedStallRecoveries || initialBufferRecoveryJob?.isActive == true) return
        initialBufferRecoveryJob =
            scope.launch {
                delay(15_000L.milliseconds)
                val activePlayer = exoPlayer ?: return@launch
                val activeResource = currentResource ?: return@launch
                if (activePlayer.playbackState != Player.STATE_BUFFERING ||
                    !activePlayer.playWhenReady ||
                    activePlayer.currentPosition >= 5_000L ||
                    activeResource.videoId != resource.videoId ||
                    activeResource.profileId != resource.profileId ||
                    playbackGeneration != recoveryGeneration
                ) {
                    return@launch
                }
                attemptedStallRecoveries += recoveryKey
                Timber.tag(TAG).w(
                    "initial stream stalled, requesting alternate profile videoId=%s client=%s profile=%s",
                    resource.videoId,
                    resource.clientName,
                    resource.profileId,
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
