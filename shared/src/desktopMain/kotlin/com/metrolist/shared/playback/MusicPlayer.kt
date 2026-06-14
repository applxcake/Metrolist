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
    
    // Use MPV on Windows, GStreamer on Linux/Mac
    private val useMpv = OsUtil.isWindows
    private val mpvPlayer = if (useMpv) MpvPlayer() else null
    private val gstPlayer = if (!useMpv) GStreamerPlayer() else null

    private val _currentSong = MutableStateFlow<SongItem?>(null)
    actual val currentSong: StateFlow<SongItem?> = _currentSong.asStateFlow()

    private val _currentPosition = MutableStateFlow(0L)
    actual val currentPosition: StateFlow<Long> = _currentPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)
    actual val duration: StateFlow<Long> = _duration.asStateFlow()

    actual val isPlaying: StateFlow<Boolean> = mpvPlayer?.isPlaying 
        ?: gstPlayer?.isPlaying 
        ?: MutableStateFlow(false).asStateFlow()

    private val _onEOF = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    actual val onEOF: SharedFlow<Unit> = _onEOF.asSharedFlow()

    actual val mpvLoadError: StateFlow<String?> = mpvPlayer?.mpvLoadError 
        ?: gstPlayer?.loadError 
        ?: MutableStateFlow<String?>(null).asStateFlow()

    var currentPlaybackResource: PlaybackResource? = null
        private set

    init {
        // Position and Duration Polling
        scope.launch {
            while (isActive) {
                mpvPlayer?.let {
                    val pos = it.getPosition()
                    _currentPosition.value = (pos * 1000.0).toLong()
                    val dur = it.getDuration()
                    if (dur > 0) _duration.value = (dur * 1000.0).toLong()
                }
                gstPlayer?.let {
                    _currentPosition.value = it.currentPosition.value
                    _duration.value = it.duration.value
                }
                delay(50)
            }
        }

        scope.launch {
            mpvPlayer?.onEOF?.collect { _onEOF.emit(Unit) }
            gstPlayer?.onEOF?.collect { _onEOF.emit(Unit) }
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
        mpvPlayer?.play(url)
        gstPlayer?.play(url, song.id)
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
        mpvPlayer?.play(resource)
        gstPlayer?.play(resource)
    }

    actual fun pause() {
        println("[MusicPlayer] pause() called")
        mpvPlayer?.pause()
        gstPlayer?.pause()
    }

    actual fun resume() {
        println("[MusicPlayer] resume() called")
        mpvPlayer?.resume()
        gstPlayer?.resume()
    }

    actual fun stop() {
        println("[MusicPlayer] stop() called")
        mpvPlayer?.stop()
        gstPlayer?.stop()
    }

    actual fun seekTo(position: Long) {
        mpvPlayer?.seekTo(position / 1000L)
        gstPlayer?.seekTo(position)
    }

    actual fun setVolume(level: Int) {
        mpvPlayer?.setVolume(level)
        gstPlayer?.setVolume(level)
    }

    actual fun setQueue(
        songs: List<SongItem>,
        startPlaying: Boolean,
    ) {
        println("[MusicPlayer] setQueue called with ${songs.size} songs (handled by AppState.queue)")
    }

    actual fun release() {
        scope.cancel()
        mpvPlayer?.release()
        gstPlayer?.release()
    }
}
