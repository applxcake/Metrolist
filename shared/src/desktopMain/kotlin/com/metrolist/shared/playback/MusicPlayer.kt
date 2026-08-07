package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.ffmpeg.AudioPlayer
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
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

actual class MusicPlayer actual constructor() {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    @Volatile
    var isCrossfading = false

    private var audioPlayer: AudioPlayer
    private var nextPlayer: AudioPlayer? = null

    private val _currentSong = MutableStateFlow<SongItem?>(null)
    actual val currentSong: StateFlow<SongItem?> = _currentSong.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    actual val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    actual val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    actual val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _onEOF = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    actual val onEOF: SharedFlow<Unit> = _onEOF.asSharedFlow()

    private val _loadError = MutableStateFlow<String?>(null)
    actual val loadError: StateFlow<String?> = _loadError.asStateFlow()

    private val _loadFailure = MutableStateFlow<DesktopPlaybackFailure?>(null)
    val loadFailure: StateFlow<DesktopPlaybackFailure?> = _loadFailure.asStateFlow()

    private val _streamError = MutableSharedFlow<String>()
    val streamError: SharedFlow<String> = _streamError.asSharedFlow()

    private val _streamFailure = MutableSharedFlow<DesktopPlaybackFailure>()
    val streamFailure: SharedFlow<DesktopPlaybackFailure> = _streamFailure.asSharedFlow()

    var currentPlaybackResource: PlaybackResource? = null
        private set

    private var lastPlaybackSpeed = 1f

    init {
        audioPlayer =
            AudioPlayer {
                scope.launch {
                    _onEOF.emit(Unit)
                }
            }

        scope.launch {
            while (isActive) {
                _isPlaying.value = audioPlayer.isPlaying()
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
        _loadError.value = null
        _loadFailure.value = null
        currentPlaybackResource = null
        _currentSong.value = song
        if (!audioPlayer.loadFile(url)) {
            reportPrepareFailure()
        }
    }

    actual fun play(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        cancelNext()
        _loadError.value = null
        _loadFailure.value = null
        _currentPosition.value = 0L
        _duration.value = 0L
        currentPlaybackResource = resource
        _currentSong.value = song
        if (!audioPlayer.loadFile(resource.url, resource.headers)) {
            reportPrepareFailure()
        }
    }

    /** Loads a track without starting decoder or renderer worker threads. */
    fun playPaused(
        song: SongItem,
        resource: PlaybackResource,
    ): Boolean {
        cancelNext()
        _loadError.value = null
        _loadFailure.value = null
        _currentPosition.value = 0L
        _duration.value = 0L
        currentPlaybackResource = resource
        _currentSong.value = song
        return if (audioPlayer.prepareFile(resource.url, resource.headers, startPaused = true)) {
            true
        } else {
            reportPrepareFailure()
            false
        }
    }

    actual fun pause() {
        audioPlayer.pause()
    }

    actual fun resume() {
        audioPlayer.resume()
    }

    actual fun stop() {
        cancelNext()
        audioPlayer.close()
        currentPlaybackResource = null
        _currentSong.value = null
        _isPlaying.value = false
    }

    actual fun seekTo(position: Long) {
        audioPlayer.seekTo(position)
    }

    actual fun setVolume(level: Int) {
        audioPlayer.setVolume(level / 100f)
    }

    actual fun playbackSpeed(): Float = lastPlaybackSpeed

    actual fun setPlaybackSpeed(speed: Float) {
        lastPlaybackSpeed = speed
    }

    actual fun setQueue(
        songs: List<SongItem>,
        startPlaying: Boolean,
    ) {
    }

    actual fun release() {
        scope.cancel()
        cancelNext()
        audioPlayer.close()
    }

    fun prepareNextTrack(resource: PlaybackResource): Boolean {
        cancelNext()
        return try {
            val player =
                AudioPlayer {
                    // Secondary player EOF is ignored during crossfade.
                    // It will become the primary after swapToNext().
                }
            if (!player.loadFile(resource.url, resource.headers)) {
                player.close()
                return false
            }
            player.setVolume(0f)
            nextPlayer = player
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

    fun swapToNext(resource: PlaybackResource? = null) {
        val next = nextPlayer ?: return
        audioPlayer.close()
        audioPlayer = next
        nextPlayer = null
        isCrossfading = false
        if (resource != null) {
            currentPlaybackResource = resource
        }
    }

    fun cancelNext() {
        nextPlayer?.close()
        nextPlayer = null
    }

    fun setCurrentSong(
        song: SongItem,
        resource: PlaybackResource? = null,
    ) {
        _currentSong.value = song
        if (resource != null) {
            currentPlaybackResource = resource
        }
    }

    fun attachPlaybackResource(resource: PlaybackResource) {
        currentPlaybackResource = resource
    }

    private fun reportPrepareFailure() {
        scope.launch {
            _streamFailure.emit(
                DesktopPlaybackFailure(
                    stage = "audio_prepare",
                    message = "Unable to prepare audio",
                )
            )
        }
    }
}
