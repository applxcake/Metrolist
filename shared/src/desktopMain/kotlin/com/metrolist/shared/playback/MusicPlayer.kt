package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.metrolist.shared.utils.OsUtil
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

    var currentPlaybackResource: PlaybackResource? = null
        private set

    val streamError: SharedFlow<String> = gstPlayer.streamError

    init {
        // Position and Duration Polling
        scope.launch {
            while (isActive) {
                _currentPosition.value = gstPlayer.currentPosition.value
                _duration.value = gstPlayer.duration.value
                delay(50)
            }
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
        _currentSong.value = song
        _duration.value = (song.duration ?: 0L) * 1000L
        _currentPosition.value = 0L
        currentPlaybackResource = null
        gstPlayer.play(url, song.id)
    }

    actual fun play(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        println("[MusicPlayer] play() called for song: ${song.title}, resource: ${resource.url}")
        _currentSong.value = song
        _duration.value = (song.duration ?: 0L) * 1000L
        _currentPosition.value = 0L
        currentPlaybackResource = resource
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
    }

    actual fun seekTo(position: Long) {
        gstPlayer.seekTo(position)
    }

    actual fun setVolume(level: Int) {
        gstPlayer.setVolume(level)
    }

    actual fun setQueue(
        songs: List<SongItem>,
        startPlaying: Boolean,
    ) {
        println("[MusicPlayer] setQueue called with ${songs.size} songs (handled by AppState.queue)")
    }

    actual fun release() {
        scope.cancel()
        gstPlayer.release()
    }
}
