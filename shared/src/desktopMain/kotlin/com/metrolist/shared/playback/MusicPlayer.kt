package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.ffmpeg.AudioPlayer
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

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
        audioPlayer = AudioPlayer {
            scope.launch {
                _onEOF.emit(Unit)
            }
        }

        scope.launch {
            while (isActive) {
                _isPlaying.value = audioPlayer.isPlaying()
                _currentPosition.value = audioPlayer.getCurrentPosition()
                _duration.value = audioPlayer.getDuration()
                delay(100)
            }
        }
    }

    actual fun play(song: SongItem, url: String) {
        cancelNext()
        _loadError.value = null
        _loadFailure.value = null
        currentPlaybackResource = null
        _currentSong.value = song
        audioPlayer.loadFile(url)
    }

    actual fun play(song: SongItem, resource: PlaybackResource) {
        cancelNext()
        _loadError.value = null
        _loadFailure.value = null
        currentPlaybackResource = resource
        _currentSong.value = song
        audioPlayer.loadFile(resource.url, resource.headers)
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

    actual fun setQueue(songs: List<SongItem>, startPlaying: Boolean) {
    }

    actual fun release() {
        scope.cancel()
        cancelNext()
        audioPlayer.close()
    }

    fun prepareNextTrack(resource: PlaybackResource): Boolean {
        cancelNext()
        return try {
            val player = AudioPlayer {
                // Secondary player EOF is ignored during crossfade.
                // It will become the primary after swapToNext().
            }
            player.loadFile(resource.url, resource.headers)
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

    fun setCurrentSong(song: SongItem, resource: PlaybackResource? = null) {
        _currentSong.value = song
        if (resource != null) {
            currentPlaybackResource = resource
        }
    }
}
