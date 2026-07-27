package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.ffmpeg.AudioPlayer
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

actual class MusicPlayer actual constructor() {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private val audioPlayer = AudioPlayer()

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
        scope.launch {
            while (isActive) {
                _isPlaying.value = audioPlayer.isPlaying()
                _currentPosition.value = audioPlayer.getCurrentPosition()
                _duration.value = audioPlayer.getDuration()
                
                if (audioPlayer.isRunning() && !audioPlayer.isPlaying() && audioPlayer.getCurrentPosition() >= audioPlayer.getDuration() && audioPlayer.getDuration() > 0) {
                     _onEOF.emit(Unit)
                     audioPlayer.close()
                }
                delay(20)
            }
        }
    }

    actual fun play(song: SongItem, url: String) {
        _loadError.value = null
        _loadFailure.value = null
        currentPlaybackResource = null
        _currentSong.value = song
        audioPlayer.loadFile(url, true)
    }

    actual fun play(song: SongItem, resource: PlaybackResource) {
        _loadError.value = null
        _loadFailure.value = null
        currentPlaybackResource = resource
        _currentSong.value = song
        audioPlayer.loadFile(resource.url, resource.url.startsWith("http"))
    }

    actual fun pause() {
        audioPlayer.pause()
    }

    actual fun resume() {
        audioPlayer.resume()
    }

    actual fun stop() {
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

    actual fun setQueue(songs: List<SongItem>, startPlaying: Boolean) {
    }

    actual fun release() {
        scope.cancel()
        audioPlayer.close()
    }
}
