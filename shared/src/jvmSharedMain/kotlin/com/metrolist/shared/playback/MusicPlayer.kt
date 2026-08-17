package com.metrolist.shared.playback

import com.metrolist.shared.api.innertube.sabr.ExperimentalSabrApi
import com.metrolist.shared.api.innertube.sabr.SabrAudioStream
import com.metrolist.shared.api.innertube.sabr.findSabrProtocolException
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.ffmpeg.AudioPlayer
import com.metrolist.shared.playback.ffmpeg.AudioPlayerFailureSource
import com.metrolist.shared.playback.ffmpeg.Frame
import com.metrolist.shared.playback.ffmpeg.HttpRangeInputStream
import com.metrolist.shared.playback.ffmpeg.SabrInputStream
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.youtube.extraction.models.toContentHints
import com.metrolist.shared.youtube.playback.PlaybackErrorMessages
import com.metrolist.shared.youtube.playback.PlaybackEventKind
import com.metrolist.shared.youtube.playback.PlaybackEventLog
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.metrolist.shared.youtube.playback.toPlaybackLogDetails
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong

@OptIn(ExperimentalSabrApi::class)
actual class MusicPlayer actual constructor() {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    @Volatile
    var isCrossfading = false

    private val playerLock = Any()
    private var audioPlayer: AudioPlayer
    private var nextPlayer: AudioPlayer? = null
    private var primaryVideoId: String? = null
    private var nextVideoId: String? = null
    private val playbackInstanceCounter = AtomicLong(0L)
    private val queuePlaybackRequestCounter = AtomicLong(0L)

    @Volatile
    var currentPlaybackInstanceId = 0L
        private set

    private var nextPlaybackInstanceId = 0L
    private var currentVolume = 1f

    actual var videoFrameListener: ((Any) -> Unit)? = null
        @Suppress("UNCHECKED_CAST")
        set(value) {
            field = value
            val listener = value as? ((Frame) -> Unit)
            audioPlayer.videoFrameListener = listener
            nextPlayer?.videoFrameListener = listener
        }

    actual var videoEnabled = false
        set(value) {
            field = value
            audioPlayer.videoEnabled = value
            nextPlayer?.videoEnabled = value
        }

    @Volatile
    private var reportedNextPlayerFailure = false

    val nextPlayerFailed: Boolean
        get() = reportedNextPlayerFailure || nextPlayer?.hasFailed == true

    private val _currentSong = MutableStateFlow<SongItem?>(null)
    actual val currentSong: StateFlow<SongItem?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    actual val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _volume = MutableStateFlow(1f)
    actual val volume: StateFlow<Float> = _volume.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1f)
    actual val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    actual val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    actual val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _onEOF = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    actual val onEOF: SharedFlow<Unit> = _onEOF.asSharedFlow()

    private val _onEOFPlaybackInstance = MutableSharedFlow<Long>(extraBufferCapacity = 1)
    val onEOFPlaybackInstance: SharedFlow<Long> = _onEOFPlaybackInstance.asSharedFlow()

    private val _loadError = MutableStateFlow<String?>(null)
    actual val loadError: StateFlow<String?> = _loadError.asStateFlow()

    private val _loadFailure = MutableStateFlow<PlaybackFailure?>(null)
    val loadFailure: StateFlow<PlaybackFailure?> = _loadFailure.asStateFlow()

    private val _streamError = MutableSharedFlow<String>()
    val streamError: SharedFlow<String> = _streamError.asSharedFlow()

    private val _streamFailure = MutableSharedFlow<PlaybackFailure>()
    val streamFailure: SharedFlow<PlaybackFailure> = _streamFailure.asSharedFlow()

    private val _currentPlaybackResource = MutableStateFlow<PlaybackResource?>(null)
    actual val currentPlaybackResource: StateFlow<PlaybackResource?> = _currentPlaybackResource.asStateFlow()

    private val _queuePlaybackRequests =
        MutableSharedFlow<QueuePlaybackRequest>(
            replay = 1,
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    actual val queuePlaybackRequests: SharedFlow<QueuePlaybackRequest> = _queuePlaybackRequests.asSharedFlow()
    actual val latestQueuePlaybackRequestId: Long
        get() = queuePlaybackRequestCounter.get()

    private val queue = MusicQueue()
    actual val songQueue: StateFlow<List<SongItem>> = queue.songs
    actual val currentMediaItemIndex: StateFlow<Int> = queue.currentIndex

    init {
        audioPlayer = createAudioPlayer()

        scope.launch {
            var lastPlaying = false
            while (isActive) {
                val playing = audioPlayer.isPlaying()
                if (playing != lastPlaying) {
                    lastPlaying = playing
                    val resource = currentPlaybackResource.value
                    PlaybackEventLog.info(
                        PlaybackEventKind.PLAYER,
                        if (playing) "Audio is actually playing." else "Audio is not rendering (paused or stalled).",
                        videoId = resource?.videoId ?: _currentSong.value?.id,
                        clientName = resource?.clientName,
                        profileId = resource?.profileId,
                    )
                }
                _isPlaying.value = playing
                _currentPosition.value = audioPlayer.getCurrentPosition()
                _duration.value = audioPlayer.getDuration()
                delay(50)
            }
        }
    }

    actual fun play(
        song: SongItem,
        url: String,
    ) {
        cancelNext()
        val (playbackPlayer, playbackInstanceId) = replacePrimaryPlayer(song.id)
        _loadError.value = null
        _loadFailure.value = null
        _currentPlaybackResource.value = null
        _currentSong.value = song
        val prepared = playbackPlayer.loadFile(url)
        if (!isCurrentPlayback(playbackPlayer, playbackInstanceId)) {
            playbackPlayer.close()
        } else if (!prepared) {
            reportPrepareFailure(song.id, playbackInstanceId, playbackPlayer.prepareFailure)
        }
    }

    actual fun play(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        cancelNext()
        val (playbackPlayer, playbackInstanceId) = replacePrimaryPlayer(resource.videoId)
        _loadError.value = null
        _loadFailure.value = null
        _currentPosition.value = 0L
        _duration.value = 0L
        _currentPlaybackResource.value = resource
        _currentSong.value = song
        PlaybackEventLog.info(
            PlaybackEventKind.PLAYER,
            "Preparing ${if (resource.isSabr) "SABR" else "direct"} playback via ${resource.clientName}/${resource.profileId}.",
            videoId = resource.videoId,
            clientName = resource.clientName,
            profileId = resource.profileId,
            details = song.toPlaybackLogDetails() + resource.toPlaybackLogDetails(),
        )
        val prepared = playbackPlayer.loadResource(resource)
        if (!isCurrentPlayback(playbackPlayer, playbackInstanceId)) {
            playbackPlayer.close()
        } else if (!prepared) {
            reportPrepareFailure(resource.videoId, playbackInstanceId, playbackPlayer.prepareFailure)
        }
    }

    /** Loads a track without starting decoder or renderer worker threads. */
    fun playPaused(
        song: SongItem,
        resource: PlaybackResource,
    ): Boolean {
        cancelNext()
        val (playbackPlayer, playbackInstanceId) = replacePrimaryPlayer(resource.videoId)
        _loadError.value = null
        _loadFailure.value = null
        _currentPosition.value = 0L
        _duration.value = 0L
        _currentPlaybackResource.value = resource
        _currentSong.value = song
        val prepared = playbackPlayer.prepareResource(resource, startPaused = true)
        if (!isCurrentPlayback(playbackPlayer, playbackInstanceId)) {
            playbackPlayer.close()
            return false
        }
        return if (prepared) {
            true
        } else {
            reportPrepareFailure(resource.videoId, playbackInstanceId, playbackPlayer.prepareFailure)
            false
        }
    }

    fun playRecovered(
        song: SongItem,
        resource: PlaybackResource,
        positionMs: Long,
        resumePlayback: Boolean,
        shouldCommit: () -> Boolean = { true },
        onPrepareFailure: (Throwable?) -> Unit = {},
    ): Boolean {
        val candidate =
            createAudioPlayer().also {
                it.setVolume(currentVolume)
                it.videoEnabled = videoEnabled
                it.videoFrameListener = audioPlayer.videoFrameListener
            }
        if (!candidate.prepareResource(resource, startPaused = true)) {
            onPrepareFailure(candidate.prepareFailure)
            candidate.close()
            return false
        }
        if (positionMs > 0L) candidate.seekTo(positionMs)
        if (!shouldCommit()) {
            candidate.close()
            return false
        }
        cancelNext()
        var committed = false
        val previous =
            synchronized(playerLock) {
                if (!shouldCommit()) return@synchronized null
                val old = audioPlayer
                audioPlayer = candidate
                currentPlaybackInstanceId = playbackInstanceCounter.incrementAndGet()
                primaryVideoId = resource.videoId
                committed = true
                old
            }
        if (!committed) {
            candidate.close()
            return false
        }
        previous?.close()
        _loadError.value = null
        _loadFailure.value = null
        _currentPosition.value = positionMs.coerceAtLeast(0L)
        _duration.value = candidate.getDuration()
        _currentPlaybackResource.value = resource
        _currentSong.value = song
        if (resumePlayback) candidate.resume()
        return true
    }

    suspend fun prepareAndPlay(
        song: SongItem,
        resource: PlaybackResource,
        positionMs: Long = 0L,
        resumePlayback: Boolean = true,
        shouldCommit: () -> Boolean = { true },
        onPrepareFailure: (Throwable?) -> Unit = {},
    ): Boolean =
        withContext(Dispatchers.IO) {
            playRecovered(song, resource, positionMs, resumePlayback, shouldCommit, onPrepareFailure)
        }

    actual fun pause() {
        PlaybackEventLog.info(
            PlaybackEventKind.PLAYER,
            "Pause requested.",
            videoId = _currentSong.value?.id,
            clientName = currentPlaybackResource.value?.clientName,
            profileId = currentPlaybackResource.value?.profileId,
        )
        audioPlayer.pause()
    }

    actual fun resume() {
        PlaybackEventLog.info(
            PlaybackEventKind.PLAYER,
            "Resume requested.",
            videoId = _currentSong.value?.id,
            clientName = currentPlaybackResource.value?.clientName,
            profileId = currentPlaybackResource.value?.profileId,
        )
        audioPlayer.resume()
    }

    actual fun stop() {
        cancelNext()
        synchronized(playerLock) {
            primaryVideoId = null
            currentPlaybackInstanceId = 0L
            audioPlayer.close()
            _currentPlaybackResource.value = null
        }
        _currentSong.value = null
        _isPlaying.value = false
    }

    actual fun seekTo(position: Long) {
        PlaybackEventLog.info(
            PlaybackEventKind.PLAYER,
            "Seek requested to ${position}ms.",
            videoId = _currentSong.value?.id,
            clientName = currentPlaybackResource.value?.clientName,
            profileId = currentPlaybackResource.value?.profileId,
        )
        audioPlayer.seekTo(position)
    }

    actual fun setVolume(level: Int) {
        currentVolume = level / 100f
        _volume.value = currentVolume
        audioPlayer.setVolume(currentVolume)
    }

    actual fun playbackSpeed(): Float = _playbackSpeed.value

    actual fun setPlaybackSpeed(speed: Float) {
        _playbackSpeed.value = speed
    }

    actual fun setQueue(
        songs: List<SongItem>,
        startIndex: Int,
        startPlaying: Boolean,
    ) {
        queue.setQueue(songs, startIndex)
        if (startPlaying) queue.currentSong()?.let(::requestQueuePlayback)
    }

    actual fun addToQueue(song: SongItem, playNext: Boolean) {
        if (playNext) queue.playNext(song) else queue.addToQueue(song)
    }

    actual fun removeQueueItem(index: Int) {
        val removal = queue.removeAt(setOf(index)) ?: return
        val current = queue.currentSong()
        if (current == null) {
            if (removal.items.any { it.index == removal.previousCurrentIndex }) stop()
            return
        }

        val pending = _queuePlaybackRequests.replayCache.lastOrNull()
        val requestAlreadyMatches = pending?.song === current
        if (_currentSong.value !== current && !requestAlreadyMatches) {
            requestQueuePlayback(current)
        }
    }

    actual fun skipToNext() {
        queue.next()?.let(::requestQueuePlayback)
    }

    actual fun skipToPrevious() {
        queue.previous()?.let(::requestQueuePlayback)
    }

    actual fun skipToQueueItem(index: Int) {
        queue.skipTo(index)?.let(::requestQueuePlayback)
    }

    private fun requestQueuePlayback(song: SongItem) {
        val request =
            QueuePlaybackRequest(
                requestId = queuePlaybackRequestCounter.incrementAndGet(),
                song = song,
            )
        stop()
        _queuePlaybackRequests.tryEmit(
            request,
        )
    }

    actual fun setPreferredDevice(device: Any?) {
        audioPlayer.setPreferredDevice(device)
        nextPlayer?.setPreferredDevice(device)
    }

    actual fun getAudioSessionId(): Int = audioPlayer.getAudioSessionId()

    actual fun release() {
        scope.cancel()
        cancelNext()
        synchronized(playerLock) { audioPlayer.close() }
    }

    fun prepareNextTrack(resource: PlaybackResource): Boolean {
        cancelNext()
        return try {
            val player =
                createAudioPlayer().also {
                    it.videoEnabled = videoEnabled
                    it.videoFrameListener = videoFrameListener
                }
            synchronized(playerLock) {
                nextPlayer = player
                nextVideoId = resource.videoId
                nextPlaybackInstanceId = playbackInstanceCounter.incrementAndGet()
                reportedNextPlayerFailure = false
            }
            if (!player.loadResource(resource)) {
                cancelNext()
                return false
            }
            player.setVolume(0f)
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun setNextVolume(level: Int) {
        nextPlayer?.setVolume(level / 100f)
    }

    val nextPlayerPosition: Long
        get() = nextPlayer?.getCurrentPosition() ?: 0L

    fun swapToNext(resource: PlaybackResource? = null): Boolean {
        synchronized(playerLock) {
            val next = nextPlayer ?: return false
            if (next.hasFailed) return false
            audioPlayer.close()
            audioPlayer = next
            nextPlayer = null
            primaryVideoId = nextVideoId
            nextVideoId = null
            currentPlaybackInstanceId = nextPlaybackInstanceId
            nextPlaybackInstanceId = 0L
            reportedNextPlayerFailure = false
        }
        isCrossfading = false
        if (resource != null) {
            _currentPlaybackResource.value = resource
        }
        return true
    }

    fun cancelNext() {
        synchronized(playerLock) {
            nextPlayer?.close()
            nextPlayer = null
            nextVideoId = null
            nextPlaybackInstanceId = 0L
            reportedNextPlayerFailure = false
        }
    }

    fun setCurrentSong(
        song: SongItem,
        resource: PlaybackResource? = null,
    ) {
        _currentSong.value = song
        if (resource != null) {
            _currentPlaybackResource.value = resource
        }
    }

    fun attachPlaybackResource(resource: PlaybackResource) {
        _currentPlaybackResource.value = resource
    }

    suspend fun refreshPlaybackResource(wantVideo: Boolean): Boolean {
        val song = _currentSong.value ?: return false
        val resource = _currentPlaybackResource.value ?: return false
        val resolver = GlobalYouTubeRepository.streamResolver ?: return false
        
        return try {
            val hints = song.toContentHints().copy(wantVideo = wantVideo)
            val refreshed = resolver.refresh(resource.videoId, hints)
            _currentPlaybackResource.value = refreshed
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun reportPrepareFailure(
        videoId: String,
        playbackInstanceId: Long,
        cause: Throwable?,
    ) {
        scope.launch {
            _streamFailure.emit(
                PlaybackFailure(
                    stage = "audio_prepare",
                    message = "Unable to prepare audio",
                    cause = cause,
                    videoId = videoId,
                    playbackInstanceId = playbackInstanceId,
                    shouldExcludePlaybackProfile = cause?.isMediaTransportFailure() == true,
                ),
            )
            PlaybackEventLog.error(
                PlaybackEventKind.PLAYER,
                "Unable to prepare audio for $videoId. ${PlaybackErrorMessages.describe(cause)}",
                videoId = videoId,
                clientName = currentPlaybackResource.value?.clientName,
                profileId = currentPlaybackResource.value?.profileId,
                details = playerLogDetails(),
                error = cause,
            )
        }
    }

    private fun playerLogDetails(extra: Map<String, String> = emptyMap()): Map<String, String> =
        buildMap {
            putAll(extra)
            _currentSong.value?.let { putAll(it.toPlaybackLogDetails()) }
            currentPlaybackResource.value?.let { putAll(it.toPlaybackLogDetails()) }
            put("positionMs", audioPlayer.getCurrentPosition().toString())
            put("durationMs", audioPlayer.getDuration().toString())
            put("isPlaying", audioPlayer.isPlaying().toString())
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

    private fun createAudioPlayer(): AudioPlayer =
        AudioPlayer(
            onPlaybackCompleted = { completedPlayer ->
                scope.launch {
                    val completedPlaybackInstanceId =
                        synchronized(playerLock) {
                            currentPlaybackInstanceId.takeIf {
                                audioPlayer === completedPlayer && primaryVideoId != null
                            }
                        }
                    if (completedPlaybackInstanceId != null) {
                        _onEOFPlaybackInstance.emit(completedPlaybackInstanceId)
                        _onEOF.emit(Unit)
                    }
                }
            },
            onPlaybackFailed = { failedPlayer, error ->
                scope.launch {
                    val failedPositionMs = failedPlayer.getCurrentPosition()
                    val resumePlayback = failedPlayer.shouldResumeAfterFailure
                    val failedPlayback: Pair<String, Long>? =
                        synchronized(playerLock) {
                            when (failedPlayer) {
                                audioPlayer -> {
                                    failedPlayer.close()
                                    primaryVideoId?.let { it to currentPlaybackInstanceId }
                                }

                                nextPlayer -> {
                                    failedPlayer.close()
                                    nextPlayer = null
                                    nextVideoId = null
                                    reportedNextPlayerFailure = true
                                    null
                                }

                                else -> {
                                    failedPlayer.close()
                                    null
                                }
                            }
                        }
                    if (failedPlayback != null) {
                        _streamError.emit("Audio stream failed")
                        _streamFailure.emit(
                            PlaybackFailure(
                                stage = "audio_stream",
                                message = "Audio stream failed",
                                cause = error,
                                sourceName = failedPlayer.failureSource?.name,
                                videoId = failedPlayback.first,
                                playbackInstanceId = failedPlayback.second,
                                sabrFailureKind = error.findSabrProtocolException()?.kind,
                                playbackPositionMs = failedPositionMs,
                                resumePlayback = resumePlayback,
                                isMediaSourceFailure = failedPlayer.failureSource != AudioPlayerFailureSource.RENDERER,
                                shouldExcludePlaybackProfile = failedPlayer.failureSource == AudioPlayerFailureSource.STREAM,
                            ),
                        )
                        val resource = currentPlaybackResource.value
                        PlaybackEventLog.error(
                            PlaybackEventKind.STREAM,
                            "Audio stream failed for ${failedPlayback.first} at ${failedPositionMs}ms. ${PlaybackErrorMessages.describe(
                                error,
                            )}",
                            videoId = failedPlayback.first,
                            clientName = resource?.clientName,
                            profileId = resource?.profileId,
                            details =
                                playerLogDetails(
                                    mapOf(
                                        "failedPositionMs" to failedPositionMs.toString(),
                                        "resumePlayback" to resumePlayback.toString(),
                                    ),
                                ),
                            error = error,
                        )
                    }
                }
            },
        )

    private fun replacePrimaryPlayer(videoId: String): Pair<AudioPlayer, Long> =
        synchronized(playerLock) {
            audioPlayer.close()
            audioPlayer = createAudioPlayer().also {
                it.setVolume(currentVolume)
                it.videoEnabled = videoEnabled
                it.videoFrameListener = videoFrameListener
            }
            currentPlaybackInstanceId = playbackInstanceCounter.incrementAndGet()
            primaryVideoId = videoId
            audioPlayer to currentPlaybackInstanceId
        }

    private fun isCurrentPlayback(
        player: AudioPlayer,
        playbackInstanceId: Long,
    ): Boolean =
        synchronized(playerLock) {
            audioPlayer === player && currentPlaybackInstanceId == playbackInstanceId
        }

    private fun AudioPlayer.loadResource(resource: PlaybackResource): Boolean =
        resource.sabrInputStream()?.let { input ->
            loadStream(input, resource.maximumSabrInputSize())
        } ?: resource.httpRangeInputStream()?.let { input ->
            loadStream(input, resource.maximumDirectInputSize())
        } ?: loadFile(resource.url, resource.headers)

    private fun AudioPlayer.prepareResource(
        resource: PlaybackResource,
        startPaused: Boolean,
    ): Boolean =
        resource.sabrInputStream()?.let { input ->
            prepareStream(input, resource.maximumSabrInputSize(), startPaused)
        } ?: resource.httpRangeInputStream()?.let { input ->
            prepareStream(input, resource.maximumDirectInputSize(), startPaused)
        } ?: prepareFile(resource.url, resource.headers, startPaused)

    private fun PlaybackResource.httpRangeInputStream(): HttpRangeInputStream? {
        if (!useRangeChunks) return null
        val mediaSize = contentLengthBytes?.takeIf { it > 0L } ?: return null
        return HttpRangeInputStream(
            httpClient = GlobalYouTube.client,
            url = url,
            requestHeaders = headers,
            mediaSize = mediaSize,
            chunkSize =
                rangeChunkSizeBytes
                    .coerceIn(1L, Int.MAX_VALUE.toLong())
                    .toInt(),
        )
    }

    private fun PlaybackResource.sabrInputStream(): SabrInputStream? {
        val bootstrap = sabrBootstrap ?: return null
        return SabrInputStream(
            mediaSize = bootstrap.contentLengthBytes ?: contentLengthBytes,
            streamFactory = { initialPlayerTimeMs, playbackPositionMs ->
                SabrAudioStream(
                    httpClient = GlobalYouTube.client,
                    bootstrap = bootstrap,
                    playbackPositionMs = playbackPositionMs,
                    initialPlayerTimeMs = initialPlayerTimeMs,
                ).chunks()
            },
        )
    }

    private fun PlaybackResource.maximumSabrInputSize(): Int =
        (sabrBootstrap?.contentLengthBytes ?: contentLengthBytes)
            ?.coerceIn(1L, Int.MAX_VALUE.toLong() - 8L)
            ?.toInt()
            ?: 1

    private fun PlaybackResource.maximumDirectInputSize(): Int =
        contentLengthBytes
            ?.coerceIn(1L, Int.MAX_VALUE.toLong() - 8L)
            ?.toInt()
            ?: 1
}
