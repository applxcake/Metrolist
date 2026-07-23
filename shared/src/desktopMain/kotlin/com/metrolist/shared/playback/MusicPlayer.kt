package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

actual class MusicPlayer actual constructor() {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private val gstPlayer = GStreamerPlayer()

    private val _currentSong = MutableStateFlow<SongItem?>(null)
    actual val currentSong: StateFlow<SongItem?> = _currentSong.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    actual val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    actual val duration: StateFlow<Long> = _duration.asStateFlow()

    actual val isPlaying: StateFlow<Boolean> = gstPlayer.isPlaying

    private val _onEOF = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    actual val onEOF: SharedFlow<Unit> = _onEOF.asSharedFlow()

    actual val loadError: StateFlow<String?> = gstPlayer.loadError
    val loadFailure: StateFlow<DesktopPlaybackFailure?> = gstPlayer.loadFailure

    var currentPlaybackResource: PlaybackResource? = null
        private set

    val streamError: SharedFlow<String> = gstPlayer.streamError
    val streamFailure: SharedFlow<DesktopPlaybackFailure> = gstPlayer.streamFailure

    init {
        scope.launch {
            gstPlayer.currentPosition.collect { _currentPosition.value = it }
        }
        scope.launch {
            gstPlayer.duration.collect { _duration.value = it }
        }
        scope.launch {
            gstPlayer.onEOF.collect { _onEOF.emit(Unit) }
        }
    }

    actual fun play(
        song: SongItem,
        url: String,
    ) {
        println("[MusicPlayer] play() called for song: ${song.title}, url: $url")
        currentPlaybackResource = null
        _currentSong.value = song
        _duration.value = (song.duration ?: 0L) * 1000L
        _currentPosition.value = 0L
        gstPlayer.play(url, song.id)
    }

    actual fun play(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        println("[MusicPlayer] play() called for song: ${song.title}, resource: ${resource.url}")
        currentPlaybackResource = resource
        _currentSong.value = song
        _duration.value = (song.duration ?: 0L) * 1000L
        _currentPosition.value = 0L
        gstPlayer.play(resource)
    }

    actual fun pause() {
        println("[MusicPlayer] pause() called")
        gstPlayer.pause()
    }

    actual fun resume() {
        println("[MusicPlayer] resume() called")
        gstPlayer.resume()
    }

    actual fun stop() {
        println("[MusicPlayer] stop() called")
        gstPlayer.stop()
        currentPlaybackResource = null
        _currentSong.value = null
    }

    actual fun seekTo(position: Long) {
        gstPlayer.seekTo(position)
    }

    actual fun setVolume(level: Int) {
        gstPlayer.setVolume(level)
    }

    actual fun playbackSpeed(): Float = gstPlayer.playbackSpeed()

    actual fun setPlaybackSpeed(speed: Float) {
        gstPlayer.setPlaybackSpeed(speed)
    }

    actual fun setQueue(
        songs: List<SongItem>,
        startPlaying: Boolean,
    ) {
        println("[MusicPlayer] setQueue called with ${songs.size} songs (handled by AppState.queue)")
    }

    actual fun release() {
        currentPlaybackResource = null
        _currentSong.value = null
        scope.cancel()
        gstPlayer.release()
    }
}
