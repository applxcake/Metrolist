package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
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
    private val mpvPlayer = MpvPlayer()
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private val _currentSong = MutableStateFlow<SongItem?>(null)
    actual val currentSong: StateFlow<SongItem?> = _currentSong.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    actual val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    actual val duration: StateFlow<Long> = _duration.asStateFlow()

    actual val isPlaying: StateFlow<Boolean> = mpvPlayer.isPlaying

    private val _onEOF = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    actual val onEOF: SharedFlow<Unit> = _onEOF.asSharedFlow()

    actual val mpvLoadError: StateFlow<String?> = mpvPlayer.mpvLoadError

    var currentPlaybackResource: PlaybackResource? = null
        private set

    init {
        // Position and Duration Polling
        scope.launch {
            while (isActive) {
                // Update position even if paused to catch seek changes
                val pos = mpvPlayer.getPosition() // returns seconds as Double
                _currentPosition.value = (pos * 1000.0).toLong()

                val dur = mpvPlayer.getDuration() // returns seconds as Double
                if (dur > 0) {
                    _duration.value = (dur * 1000.0).toLong()
                }

                delay(50)
            }
        }

        scope.launch {
            mpvPlayer.onEOF.collect {
                _onEOF.emit(Unit)
            }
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
        mpvPlayer.play(url)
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
        mpvPlayer.play(resource)
    }

    actual fun pause() {
        println("[MusicPlayer] pause() called")
        mpvPlayer.pause()
    }

    actual fun resume() {
        println("[MusicPlayer] resume() called")
        mpvPlayer.resume()
    }

    actual fun stop() {
        println("[MusicPlayer] stop() called")
        mpvPlayer.stop()
    }

    actual fun seekTo(position: Long) {
        mpvPlayer.seekTo(position / 1000L)
    }

    actual fun setVolume(level: Int) {
        mpvPlayer.setVolume(level)
    }

    actual fun setQueue(
        songs: List<SongItem>,
        startPlaying: Boolean,
    ) {
        println("[MusicPlayer] setQueue called with ${songs.size} songs (handled by AppState.queue)")
    }

    actual fun release() {
        scope.cancel()
        mpvPlayer.release()
    }
}
