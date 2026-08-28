package com.metrolist.android.playback

import android.content.Context
import android.media.AudioDeviceInfo
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.TextureView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.metrolist.innertubex.sabr.ExperimentalSabrApi
import com.metrolist.innertubex.sabr.SabrAudioStream
import com.metrolist.innertubex.sabr.SabrVideoStream
import com.metrolist.innertubex.sabr.findSabrProtocolException
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.playback.PlaybackFailure
import com.metrolist.shared.playback.PlaybackFailureCategory
import com.metrolist.shared.playback.PlaybackFailureClassifier
import com.metrolist.shared.playback.QueuePlaybackRequest
import com.metrolist.shared.playback.SeekableMediaSource
import com.metrolist.shared.playback.YouTubePlaybackReporter
import com.metrolist.shared.playback.ffmpeg.SabrInputStream
import com.metrolist.shared.playback.playbackFailureCategoryFromSabr
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.youtube.benchmark.PlaybackBenchmarkPlayer
import com.metrolist.shared.youtube.extraction.models.toContentHints
import com.metrolist.shared.youtube.logging.MetrolistInnerTubeLogger
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.metrolist.shared.youtube.playback.withClientPlaybackNonce
import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume

private const val PREPARATION_TIMEOUT_MS = 15_000L
private const val RELEASE_STATS_TIMEOUT_MS = 2_000L

/** Media3 audio backend for Android. */
@OptIn(ExperimentalSabrApi::class)
class ExoPlaybackPlayer(
    context: Context,
) : AndroidPlaybackPlayer {
    private val context = context.applicationContext
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val playbackReporter = YouTubePlaybackReporter.create(scope, GlobalYouTubeRepository.instance)
    private val queue = MusicQueue()
    private val exo =
        ExoPlayer
            .Builder(this.context)
            .setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true,
            ).build()
            .apply { setHandleAudioBecomingNoisy(true) }
    private val instanceCounter = AtomicLong()
    private var eofInstance = 0L
    private var lastEofInstance = 0L
    private var currentResource: PlaybackResource? = null
    private var currentInstance = 0L
    private var recoveryReportingFloor: RecoveryReportingFloor? = null
    private var currentSongValue: SongItem? = null
    private var activeAudioSource: SeekableMediaSource? = null
    private var activeVideoSource: SeekableMediaSource? = null
    private var requestCounter = 0L
    private var progressJob: Job? = null
    private val _currentSong = MutableStateFlow<SongItem?>(null)
    private val _isPlaying = MutableStateFlow(false)
    private val _volume = MutableStateFlow(1f)
    private val _playbackSpeed = MutableStateFlow(1f)
    private val _currentPosition = MutableStateFlow(0L)
    private val _duration = MutableStateFlow(0L)
    private val _currentPlaybackResource = MutableStateFlow<PlaybackResource?>(null)
    private val _loadError = MutableStateFlow<String?>(null)
    private val queuePlaybackRequestsState = MutableSharedFlow<QueuePlaybackRequest>(replay = 1, extraBufferCapacity = 1)
    private val onEOFPlaybackInstanceState = MutableSharedFlow<Long>(extraBufferCapacity = 1)
    private val streamFailureState = MutableSharedFlow<PlaybackFailure>(extraBufferCapacity = 1)
    override val currentSong: StateFlow<SongItem?> = _currentSong.asStateFlow()
    override val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()
    override val volume: StateFlow<Float> = _volume.asStateFlow()
    override val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()
    override val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()
    override val duration: StateFlow<Long> = _duration.asStateFlow()
    override val currentPlaybackResource: StateFlow<PlaybackResource?> = _currentPlaybackResource.asStateFlow()
    override val songQueue: StateFlow<List<SongItem>> = queue.songs
    override val currentMediaItemIndex: StateFlow<Int> = queue.currentIndex
    override val queuePlaybackRequests: SharedFlow<QueuePlaybackRequest> = queuePlaybackRequestsState
    override val latestQueuePlaybackRequestId: Long get() = requestCounter
    override val onEOFPlaybackInstance: SharedFlow<Long> = onEOFPlaybackInstanceState
    override val streamFailure: SharedFlow<PlaybackFailure> = streamFailureState
    override val isShuffleEnabled: Boolean get() = queue.isShuffled
    override val currentPlaybackInstanceId: Long get() = currentInstance
    override val loadError: StateFlow<String?> = _loadError.asStateFlow()
    override var videoEnabled = false
    override var videoFrameListener: ((Any) -> Unit)? = null

    init {
        exo.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    _isPlaying.value = isPlaying
                }

                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_ENDED && eofInstance == currentInstance && lastEofInstance != currentInstance) {
                        lastEofInstance = currentInstance
                        playbackReporter.onPlaybackEnded(currentInstance, exo.currentPosition.coerceAtLeast(0L))
                        onEOFPlaybackInstanceState.tryEmit(currentInstance)
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    playbackReporter.onPlaybackInterrupted(currentInstance, exo.currentPosition.coerceAtLeast(0L))
                    reportPlaybackFailure(error)
                }
            },
        )
        progressJob =
            scope.launch {
                while (isActive) {
                    val position = exo.currentPosition.coerceAtLeast(0L)
                    _currentPosition.value = position
                    _duration.value = exo.duration.takeIf { it >= 0L } ?: 0L
                    reportingPositionForSample(currentInstance, position)?.let { reportingPosition ->
                        playbackReporter.onPlaybackSample(
                            playbackInstanceId = currentInstance,
                            resource = currentResource,
                            positionMs = reportingPosition,
                            isRendering = exo.isPlaying,
                            wantsPlayback = exo.playWhenReady,
                            playbackSpeed = _playbackSpeed.value,
                        )
                    }
                    updateSourcePosition()
                    kotlinx.coroutines.delay(100L)
                }
            }
    }

    override fun play(
        song: SongItem,
        url: String,
    ) = play(song, resourceFor(song, url))

    override fun play(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        scope.launch {
            prepareAndPlay(
                song = song,
                resource = resource,
                onPrepareFailure = { error -> reportPlaybackFailure(error ?: IOException("Media3 audio preparation failed")) },
            )
        }
    }

    override fun pause() {
        exo.pause()
    }

    override fun resume() {
        exo.play()
    }

    override fun stop() {
        val stoppedInstance = currentInstance
        val stoppedPosition = exo.currentPosition.coerceAtLeast(0L)
        exo.stop()
        activeAudioSource?.close()
        activeAudioSource = null
        activeVideoSource?.close()
        activeVideoSource = null
        currentResource = null
        currentSongValue = null
        currentInstance = 0L
        recoveryReportingFloor = null
        eofInstance = 0L
        _currentSong.value = null
        _isPlaying.value = false
        _currentPosition.value = 0L
        _duration.value = 0L
        _currentPlaybackResource.value = null
        _loadError.value = null
        if (stoppedInstance > 0L) playbackReporter.onPlaybackStopped(stoppedInstance, stoppedPosition)
    }

    override fun seekTo(position: Long) {
        val target = position.coerceAtLeast(0L)
        playbackReporter.onSeek(
            playbackInstanceId = currentInstance,
            fromPositionMs = exo.currentPosition.coerceAtLeast(0L),
            toPositionMs = target,
            continuePlaying = exo.playWhenReady,
        )
        recoveryReportingFloor = null
        activeAudioSource?.updatePlaybackPosition(target)
        exo.seekTo(target)
    }

    override fun setVolume(level: Int) {
        _volume.value = (level / 100f).coerceIn(0f, 1f)
        exo.volume = _volume.value
    }

    override fun playbackSpeed() = _playbackSpeed.value

    override fun setPlaybackSpeed(speed: Float) {
        _playbackSpeed.value = speed.coerceAtLeast(0.1f)
        exo.setPlaybackSpeed(_playbackSpeed.value)
    }

    override fun setQueue(
        songs: List<SongItem>,
        startIndex: Int,
        startPlaying: Boolean,
    ) {
        queue.setQueue(songs, startIndex)
        if (startPlaying) request(queue.currentSong())
    }

    override fun addToQueue(
        song: SongItem,
        playNext: Boolean,
    ) {
        if (playNext) queue.playNext(song) else queue.addToQueue(song)
    }

    override fun removeQueueItem(index: Int) {
        val removal = queue.removeAt(setOf(index)) ?: return
        val current = queue.currentSong()
        if (current == null) {
            if (removal.items.any { it.index == removal.previousCurrentIndex }) stop()
            return
        }
        val pending = queuePlaybackRequestsState.replayCache.lastOrNull()
        if (_currentSong.value !== current && pending?.song !== current) request(current)
    }

    override fun skipToNext() {
        request(queue.next())
    }

    override fun skipToPrevious() {
        request(queue.previous())
    }

    override fun skipToQueueItem(index: Int) {
        request(queue.skipTo(index))
    }

    override fun toggleShuffle(): Boolean {
        queue.toggleShuffle()
        return queue.isShuffled
    }

    override fun restoreShuffleMode(enabled: Boolean) {
        queue.restoreShuffleMode(enabled)
    }

    override fun setPreferredDevice(device: Any?) {
        exo.setPreferredAudioDevice(device as? AudioDeviceInfo)
    }

    override fun getAudioSessionId() = exo.audioSessionId

    override fun getRealtimePositionMs(): Long = exo.currentPosition.coerceAtLeast(0L)

    override fun release() {
        progressJob?.cancel()
        val stoppedInstance = currentInstance
        val stoppedPosition = exo.currentPosition.coerceAtLeast(0L)
        currentInstance = 0L
        recoveryReportingFloor = null
        activeAudioSource?.close()
        activeAudioSource = null
        activeVideoSource?.close()
        activeVideoSource = null
        exo.release()
        if (stoppedInstance > 0L) playbackReporter.onPlaybackStopped(stoppedInstance, stoppedPosition)
        runBlocking {
            withTimeoutOrNull(RELEASE_STATS_TIMEOUT_MS) {
                playbackReporter.awaitPendingPings()
            }
        }
        scope.cancel()
    }

    private var activeVideoSurface: Any? = null

    override fun setVideoSurface(surface: Any?) {
        activeVideoSurface = surface
        when (surface) {
            is Surface -> exo.setVideoSurface(surface)
            is SurfaceHolder -> exo.setVideoSurfaceHolder(surface)
            is SurfaceView -> exo.setVideoSurfaceView(surface)
            is TextureView -> exo.setVideoTextureView(surface)
            else -> exo.clearVideoSurface()
        }
    }

    override fun clearVideoSurface(surface: Any?) {
        if (surface == null || activeVideoSurface === surface) {
            activeVideoSurface = null
            when (surface) {
                is Surface -> exo.clearVideoSurface(surface)
                is SurfaceHolder -> exo.clearVideoSurfaceHolder(surface)
                is SurfaceView -> exo.clearVideoSurfaceView(surface)
                is TextureView -> exo.clearVideoTextureView(surface)
                else -> exo.clearVideoSurface()
            }
        }
    }

    override fun getVideoSize(): VideoSize = exo.videoSize

    override fun addPlayerListener(listener: Player.Listener) {
        exo.addListener(listener)
    }

    override fun removePlayerListener(listener: Player.Listener) {
        exo.removeListener(listener)
    }

    override fun retryPendingQueuePlayback(): Boolean {
        if (currentInstance != 0L || currentResource != null) return false
        val song = currentSongValue ?: return false
        request(song)
        return true
    }

    override fun finishInterruptedPlayback(
        playbackInstanceId: Long,
        positionMs: Long,
    ) {
        if (currentInstance == playbackInstanceId) {
            playbackReporter.onPlaybackStopped(playbackInstanceId, positionMs)
        }
    }

    override fun prepareNextTrack(
        resource: PlaybackResource,
        expectedCurrentPlaybackInstanceId: Long,
        expectedCurrentVideoId: String?,
        startPaused: Boolean,
    ) = null

    override fun swapToPreloadedQueueNext(
        token: AndroidPlaybackPlayer.PlaybackPreloadToken,
        resource: PlaybackResource,
    ) = false

    override fun cancelNext() { }

    override fun invalidateActiveStreamForNetworkChange() {
        scope.launch {
            val song = currentSongValue ?: return@launch
            val resource = currentResource?.takeIf { it.videoId == song.id } ?: return@launch
            streamFailureState.tryEmit(
                PlaybackFailure(
                    stage = "network_change",
                    message = "Playback network changed",
                    videoId = resource.videoId,
                    playbackInstanceId = currentInstance,
                    playbackPositionMs = _currentPosition.value,
                    resumePlayback = exo.playWhenReady,
                    category = PlaybackFailureCategory.NETWORK,
                ),
            )
        }
    }

    override suspend fun refreshPlaybackResource(wantVideo: Boolean): Boolean {
        val song = currentSongValue ?: return false
        val resource = currentResource ?: return false
        val instance = currentInstance
        val resolver = GlobalYouTubeRepository.streamResolver ?: return false
        return try {
            val refreshed =
                resolver.refresh(
                    resource.videoId,
                    song.toContentHints().copy(wantVideo = wantVideo),
                    sourceSong = song,
                )
            if (currentInstance != instance || currentSongValue?.id != song.id || currentResource !== resource) {
                false
            } else {
                closeActiveVideoSource()
                currentResource = refreshed
                _currentPlaybackResource.value = refreshed
                true
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            false
        }
    }

    override fun createSabrVideoSource(resource: PlaybackResource): SeekableMediaSource? {
        closeActiveVideoSource()
        return resource.sabrVideoBootstrap?.let { bootstrap ->
            SabrInputStream(
                mediaSize = bootstrap.selectedVideoContentLengthBytes ?: resource.videoContentLengthBytes,
                streamFactory = { initial, position ->
                    SabrVideoStream(
                        httpClient = GlobalYouTube.client,
                        bootstrap = bootstrap,
                        playbackPositionMs = position,
                        initialPlayerTimeMs = initial,
                        logger = MetrolistInnerTubeLogger,
                    ).chunks()
                },
            ).also { activeVideoSource = it }
        }
    }

    override suspend fun prepareAndPlay(
        song: SongItem,
        resource: PlaybackResource,
        positionMs: Long,
        resumePlayback: Boolean,
        shouldCommit: () -> Boolean,
        onPrepareFailure: (Throwable?) -> Unit,
        recoveryPlaybackInstanceId: Long?,
        replaceCurrentQueueItem: Boolean,
    ): Boolean =
        withContext(Dispatchers.Main.immediate) {
            val preparedResource =
                if (recoveryPlaybackInstanceId == null) {
                    resource
                } else {
                    if (
                        recoveryPlaybackInstanceId != currentInstance ||
                        currentResource?.videoId != resource.videoId
                    ) {
                        return@withContext false
                    }
                    currentResource
                        ?.playbackTracking
                        ?.clientPlaybackNonce
                        ?.let(resource::withClientPlaybackNonce)
                        ?: resource
                }
            val candidate = buildSource(preparedResource)
            val preparation =
                withTimeoutOrNull(PREPARATION_TIMEOUT_MS) { awaitReady(candidate) }
                    ?: MediaPreparationResult.Failed(IOException("Media3 audio preparation timed out"))
            if (preparation is MediaPreparationResult.Failed) {
                onPrepareFailure(preparation.error)
                return@withContext false
            }
            if (
                !shouldCommit() ||
                (
                    recoveryPlaybackInstanceId != null &&
                        (
                            recoveryPlaybackInstanceId != currentInstance ||
                                currentResource?.videoId != preparedResource.videoId
                        )
                )
            ) {
                return@withContext false
            }
            closeActiveVideoSource()
            val previousAudioSource = activeAudioSource
            val previousVideoSource = activeVideoSource
            val previousInstance = currentInstance
            val previousPosition = exo.currentPosition.coerceAtLeast(0L)
            activeAudioSource = null
            activeVideoSource = null
            exo.setMediaSource(
                buildSource(
                    resource = preparedResource,
                    onSabrSourceOpened = { source -> activeAudioSource = source },
                    onSabrVideoSourceOpened = { source -> activeVideoSource = source },
                ),
            )
            previousAudioSource?.close()
            previousVideoSource?.close()
            exo.prepare()
            val targetPosition = positionMs.coerceAtLeast(0L)
            exo.seekTo(targetPosition)
            exo.playWhenReady = resumePlayback
            currentSongValue = song
            _currentSong.value = song
            currentResource = preparedResource
            _currentPlaybackResource.value = preparedResource
            _loadError.value = null
            currentInstance = instanceCounter.incrementAndGet()
            if (recoveryPlaybackInstanceId != null) {
                recoveryReportingFloor = RecoveryReportingFloor(currentInstance, targetPosition)
                playbackReporter.onPlaybackRecovered(
                    previousPlaybackInstanceId = recoveryPlaybackInstanceId,
                    playbackInstanceId = currentInstance,
                    positionMs = targetPosition,
                    format = preparedResource.itag,
                )
            } else {
                recoveryReportingFloor = null
                if (previousInstance > 0L) playbackReporter.onPlaybackStopped(previousInstance, previousPosition)
            }
            eofInstance = currentInstance
            lastEofInstance = 0L
            if (replaceCurrentQueueItem) queue.replaceCurrent(song)
            true
        }

    private suspend fun awaitReady(source: MediaSource): MediaPreparationResult {
        val candidate = ExoPlayer.Builder(context).build()
        return try {
            awaitPlayerReady(candidate) {
                candidate.setMediaSource(source)
                candidate.prepare()
            }
        } finally {
            candidate.release()
        }
    }

    private fun buildSource(
        resource: PlaybackResource,
        onSabrSourceOpened: (SeekableMediaSource) -> Unit = {},
        onSabrVideoSourceOpened: (SeekableMediaSource) -> Unit = {},
    ) = buildMediaSource(
        context = context,
        resource = resource,
        httpClient = GlobalYouTube.client,
        onSabrSourceOpened = onSabrSourceOpened,
        onSabrVideoSourceOpened = onSabrVideoSourceOpened,
    )

    private fun request(song: SongItem?) {
        song ?: return
        requestCounter++
        val stoppedInstance = currentInstance
        val stoppedPosition = exo.currentPosition.coerceAtLeast(0L)
        exo.stop()
        closeActiveVideoSource()
        activeAudioSource?.close()
        activeAudioSource = null
        currentResource = null
        currentInstance = 0L
        recoveryReportingFloor = null
        currentSongValue = song
        _currentSong.value = song
        _currentPlaybackResource.value = null
        _currentPosition.value = 0L
        _duration.value = song.duration?.times(1000L) ?: 0L
        _isPlaying.value = false
        _loadError.value = null
        if (stoppedInstance > 0L) playbackReporter.onPlaybackStopped(stoppedInstance, stoppedPosition)
        queuePlaybackRequestsState.tryEmit(QueuePlaybackRequest(requestCounter, song))
    }

    private fun resourceFor(
        song: SongItem,
        url: String,
    ) = PlaybackResource(song.id, url, emptyMap(), null, null)

    private fun reportingPositionForSample(
        playbackInstanceId: Long,
        positionMs: Long,
    ): Long? {
        if (playbackInstanceId <= 0L) return null
        val floor = recoveryReportingFloor ?: return positionMs
        if (floor.playbackInstanceId != playbackInstanceId) {
            recoveryReportingFloor = null
            return positionMs
        }
        if (positionMs < floor.resumePositionMs) return null
        recoveryReportingFloor = null
        return positionMs
    }

    private fun updateSourcePosition() {
        activeAudioSource?.updatePlaybackPosition(_currentPosition.value)
        activeVideoSource?.updatePlaybackPosition(_currentPosition.value)
    }

    private fun closeActiveVideoSource() {
        activeVideoSource?.close()
        activeVideoSource = null
    }

    private fun reportPlaybackFailure(error: Throwable) {
        val category =
            error.findSabrProtocolException()?.kind?.let(::playbackFailureCategoryFromSabr)
                ?: when ((error as? PlaybackException)?.errorCode) {
                    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
                    PlaybackException.ERROR_CODE_DECODING_FAILED,
                    PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
                    PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                    -> PlaybackFailureCategory.DECODER

                    PlaybackException.ERROR_CODE_AUDIO_TRACK_INIT_FAILED,
                    PlaybackException.ERROR_CODE_AUDIO_TRACK_WRITE_FAILED,
                    -> PlaybackFailureCategory.RENDERER

                    else -> PlaybackFailureClassifier.fromThrowable(error)
                }
        val mediaSourceFailure =
            (error as? PlaybackException)?.errorCode?.let { it in 2000..2999 }
                ?: (category != PlaybackFailureCategory.DECODER && category != PlaybackFailureCategory.RENDERER)
        _loadError.value = "Media3 playback failed"
        streamFailureState.tryEmit(
            PlaybackFailure(
                stage = "audio_stream",
                message = "Media3 playback failed",
                cause = error,
                videoId = currentResource?.videoId,
                playbackInstanceId = currentInstance,
                playbackPositionMs = _currentPosition.value,
                resumePlayback = exo.playWhenReady,
                isMediaSourceFailure = mediaSourceFailure,
                shouldExcludePlaybackProfile = mediaSourceFailure,
                category = category,
            ),
        )
    }
}

internal class ExoPlaybackBenchmarkPlayer(
    context: Context,
) : PlaybackBenchmarkPlayer {
    private val context = context.applicationContext
    private val exo = ExoPlayer.Builder(this.context).build()

    @Volatile
    private var playbackFailure: Throwable? = null

    override val failure: Throwable?
        get() = playbackFailure

    init {
        exo.addListener(
            object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) {
                    playbackFailure = error
                }
            },
        )
    }

    override suspend fun prepare(
        resource: PlaybackResource,
        httpClient: HttpClient,
        onResponseStatus: (Int) -> Unit,
    ): Boolean =
        withContext(Dispatchers.Main.immediate) {
            playbackFailure = null
            exo.stop()
            val result =
                withTimeoutOrNull(PREPARATION_TIMEOUT_MS) {
                    awaitPlayerReady(exo) {
                        exo.setMediaSource(
                            buildMediaSource(
                                context = context,
                                resource = resource,
                                httpClient = httpClient,
                                onResponseStatus = onResponseStatus,
                            ),
                        )
                        exo.prepare()
                    }
                }
            result == MediaPreparationResult.Ready
        }

    override suspend fun play() =
        withContext(Dispatchers.Main.immediate) {
            exo.play()
        }

    override suspend fun seekTo(positionMs: Long) =
        withContext(Dispatchers.Main.immediate) {
            exo.seekTo(positionMs.coerceAtLeast(0L))
        }

    override suspend fun currentPosition(): Long =
        withContext(Dispatchers.Main.immediate) {
            exo.currentPosition.coerceAtLeast(0L)
        }

    override suspend fun duration(): Long =
        withContext(Dispatchers.Main.immediate) {
            exo.duration.takeIf { it >= 0L } ?: 0L
        }

    override suspend fun isPlaying(): Boolean =
        withContext(Dispatchers.Main.immediate) {
            exo.isPlaying
        }

    override suspend fun wantsPlayback(): Boolean =
        withContext(Dispatchers.Main.immediate) {
            exo.playWhenReady
        }

    override suspend fun close() =
        withContext(Dispatchers.Main.immediate) {
            exo.release()
        }
}

private suspend fun awaitPlayerReady(
    player: ExoPlayer,
    prepare: () -> Unit,
): MediaPreparationResult =
    suspendCancellableCoroutine { continuation ->
        val listener =
            object : Player.Listener {
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY && continuation.isActive) {
                        player.removeListener(this)
                        continuation.resume(MediaPreparationResult.Ready)
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (continuation.isActive) {
                        player.removeListener(this)
                        continuation.resume(MediaPreparationResult.Failed(error))
                    }
                }
            }
        player.addListener(listener)
        continuation.invokeOnCancellation {
            player.removeListener(listener)
            player.stop()
        }
        prepare()
    }

private fun buildAudioMediaSource(
    context: Context,
    resource: PlaybackResource,
    httpClient: HttpClient,
    onResponseStatus: (Int) -> Unit = {},
    onSabrSourceOpened: (SeekableMediaSource) -> Unit = {},
): MediaSource {
    val factory: DataSource.Factory =
        if (resource.isSabr) {
            SabrDataSourceFactory(resource, httpClient, onResponseStatus, onSabrSourceOpened)
        } else {
            DefaultDataSource.Factory(
                context,
                StatusReportingHttpDataSourceFactory(
                    DefaultHttpDataSource.Factory().setDefaultRequestProperties(resource.headers),
                    onResponseStatus,
                ),
            )
        }
    return ProgressiveMediaSource
        .Factory(factory)
        .createMediaSource(
            MediaItem
                .Builder()
                .setUri(if (resource.isSabr) "metrolist://sabr/${resource.videoId}" else resource.url)
                .setMimeType(resource.mimeType)
                .build(),
        )
}

private fun buildVideoMediaSource(
    context: Context,
    resource: PlaybackResource,
    httpClient: HttpClient,
    onResponseStatus: (Int) -> Unit = {},
    onSabrVideoSourceOpened: (SeekableMediaSource) -> Unit = {},
): MediaSource? {
    if (!resource.hasVideo) return null

    val factory: DataSource.Factory =
        if (resource.hasSabrVideo) {
            SabrVideoDataSourceFactory(resource, httpClient, onResponseStatus, onSabrVideoSourceOpened)
        } else if (resource.hasDirectVideo) {
            DefaultDataSource.Factory(
                context,
                StatusReportingHttpDataSourceFactory(
                    DefaultHttpDataSource.Factory().setDefaultRequestProperties(resource.headers),
                    onResponseStatus,
                ),
            )
        } else {
            return null
        }

    val videoUri = if (resource.hasSabrVideo) "metrolist://sabr-video/${resource.videoId}" else resource.videoUrl ?: return null
    return ProgressiveMediaSource
        .Factory(factory)
        .createMediaSource(
            MediaItem
                .Builder()
                .setUri(videoUri)
                .setMimeType(resource.videoMimeType)
                .build(),
        )
}

private fun buildMediaSource(
    context: Context,
    resource: PlaybackResource,
    httpClient: HttpClient,
    onResponseStatus: (Int) -> Unit = {},
    onSabrSourceOpened: (SeekableMediaSource) -> Unit = {},
    onSabrVideoSourceOpened: (SeekableMediaSource) -> Unit = {},
): MediaSource {
    val audioSource = buildAudioMediaSource(context, resource, httpClient, onResponseStatus, onSabrSourceOpened)
    val videoSource = buildVideoMediaSource(context, resource, httpClient, onResponseStatus, onSabrVideoSourceOpened)

    return if (videoSource != null) {
        MergingMediaSource(false, audioSource, videoSource)
    } else {
        audioSource
    }
}

private class StatusReportingHttpDataSourceFactory(
    private val delegate: DefaultHttpDataSource.Factory,
    private val onResponseStatus: (Int) -> Unit,
) : DataSource.Factory {
    override fun createDataSource(): DataSource {
        val dataSource = delegate.createDataSource()
        return object : DataSource by dataSource {
            override fun open(dataSpec: DataSpec): Long =
                try {
                    dataSource.open(dataSpec)
                } finally {
                    dataSource.responseCode.takeIf { it > 0 }?.let(onResponseStatus)
                }
        }
    }
}

private data class RecoveryReportingFloor(
    val playbackInstanceId: Long,
    val resumePositionMs: Long,
)

private sealed interface MediaPreparationResult {
    data object Ready : MediaPreparationResult

    data class Failed(
        val error: Throwable,
    ) : MediaPreparationResult
}

@OptIn(ExperimentalSabrApi::class)
private class SabrDataSourceFactory(
    private val resource: PlaybackResource,
    private val httpClient: HttpClient,
    private val onResponseStatus: (Int) -> Unit,
    private val onSourceOpened: (SeekableMediaSource) -> Unit,
) : DataSource.Factory {
    override fun createDataSource(): DataSource =
        object : BaseDataSource(true) {
            private var input: SabrInputStream? = null
            private var uri = android.net.Uri.EMPTY
            private var opened = false
            private var bytesRemaining = C.LENGTH_UNSET.toLong()

            override fun open(dataSpec: DataSpec): Long {
                uri = dataSpec.uri
                transferInitializing(dataSpec)
                input =
                    SabrInputStream(mediaSize = resource.sabrBootstrap?.contentLengthBytes ?: resource.contentLengthBytes, streamFactory = {
                        initial,
                        position,
                        ->
                        SabrAudioStream(
                            httpClient = httpClient,
                            bootstrap = resource.sabrBootstrap!!,
                            playbackPositionMs = position,
                            initialPlayerTimeMs = initial,
                            onResponse = { diagnostics -> diagnostics.httpStatus?.let(onResponseStatus) },
                            logger = MetrolistInnerTubeLogger,
                        ).chunks()
                    })
                val source = checkNotNull(input)
                source.seekToMediaPosition(dataSpec.position)
                onSourceOpened(source)
                val available = source.mediaSize?.minus(dataSpec.position)?.coerceAtLeast(0L)
                bytesRemaining =
                    when {
                        dataSpec.length != C.LENGTH_UNSET.toLong() -> available?.let { minOf(it, dataSpec.length) } ?: dataSpec.length
                        available != null -> available
                        else -> C.LENGTH_UNSET.toLong()
                    }
                opened = true
                transferStarted(dataSpec)
                return bytesRemaining
            }

            override fun read(
                buffer: ByteArray,
                offset: Int,
                length: Int,
            ): Int {
                if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
                val requested =
                    if (bytesRemaining == C.LENGTH_UNSET.toLong()) length else minOf(length.toLong(), bytesRemaining).toInt()
                val count = input?.read(buffer, offset, requested) ?: C.RESULT_END_OF_INPUT
                if (count <= 0) return C.RESULT_END_OF_INPUT
                if (bytesRemaining != C.LENGTH_UNSET.toLong()) bytesRemaining -= count
                bytesTransferred(count)
                return count
            }

            override fun close() {
                input?.close()
                input = null
                if (opened) {
                    opened = false
                    transferEnded()
                }
            }

            override fun getUri() = uri
        }
}

@OptIn(ExperimentalSabrApi::class)
private class SabrVideoDataSourceFactory(
    private val resource: PlaybackResource,
    private val httpClient: HttpClient,
    private val onResponseStatus: (Int) -> Unit,
    private val onSourceOpened: (SeekableMediaSource) -> Unit,
) : DataSource.Factory {
    override fun createDataSource(): DataSource =
        object : BaseDataSource(true) {
            private var input: SabrInputStream? = null
            private var uri = android.net.Uri.EMPTY
            private var opened = false
            private var bytesRemaining = C.LENGTH_UNSET.toLong()

            override fun open(dataSpec: DataSpec): Long {
                uri = dataSpec.uri
                transferInitializing(dataSpec)
                val bootstrap = resource.sabrVideoBootstrap ?: return 0L
                input =
                    SabrInputStream(
                        mediaSize = bootstrap.selectedVideoContentLengthBytes ?: resource.videoContentLengthBytes,
                        streamFactory = { initial, position ->
                            SabrVideoStream(
                                httpClient = httpClient,
                                bootstrap = bootstrap,
                                playbackPositionMs = position,
                                initialPlayerTimeMs = initial,
                                logger = MetrolistInnerTubeLogger,
                            ).chunks()
                        },
                    ).also(onSourceOpened)
                val source = checkNotNull(input)
                source.seekToMediaPosition(dataSpec.position)
                val available = source.mediaSize?.minus(dataSpec.position)?.coerceAtLeast(0L)
                bytesRemaining =
                    when {
                        dataSpec.length != C.LENGTH_UNSET.toLong() -> available?.let { minOf(it, dataSpec.length) } ?: dataSpec.length
                        available != null -> available
                        else -> C.LENGTH_UNSET.toLong()
                    }
                opened = true
                transferStarted(dataSpec)
                return bytesRemaining
            }

            override fun read(
                buffer: ByteArray,
                offset: Int,
                length: Int,
            ): Int {
                if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT
                val requested =
                    if (bytesRemaining == C.LENGTH_UNSET.toLong()) length else minOf(length.toLong(), bytesRemaining).toInt()
                val count = input?.read(buffer, offset, requested) ?: C.RESULT_END_OF_INPUT
                if (count <= 0) return C.RESULT_END_OF_INPUT
                if (bytesRemaining != C.LENGTH_UNSET.toLong()) bytesRemaining -= count
                bytesTransferred(count)
                return count
            }

            override fun close() {
                input?.close()
                input = null
                if (opened) {
                    opened = false
                    transferEnded()
                }
            }

            override fun getUri() = uri
        }
}
