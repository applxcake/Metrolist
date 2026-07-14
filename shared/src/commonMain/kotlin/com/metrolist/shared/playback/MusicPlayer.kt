package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow

expect class MusicPlayer() {
    fun play(
        song: SongItem,
        url: String,
    )

    fun play(
        song: SongItem,
        resource: PlaybackResource,
    )

    fun pause()

    fun resume()

    fun stop()

    fun seekTo(position: Long)

    fun setVolume(level: Int)

    fun playbackSpeed(): Float

    fun setPlaybackSpeed(speed: Float)

    fun setQueue(
        songs: List<SongItem>,
        startPlaying: Boolean = false,
    )

    fun release()

    val currentSong: StateFlow<SongItem?>
    val isPlaying: StateFlow<Boolean>
    val currentPosition: StateFlow<Long>
    val duration: StateFlow<Long>
    val onEOF: SharedFlow<Unit>
    val loadError: StateFlow<String?>
}
