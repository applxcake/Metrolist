package com.metrolist.shared.ui.playback

import androidx.compose.runtime.staticCompositionLocalOf
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.flow.StateFlow

data class PlaybackUiState(
    val currentSong: SongItem? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
    val queue: List<SongItem> = emptyList(),
    val currentQueueIndex: Int = -1,
)

interface PlaybackController {
    val state: StateFlow<PlaybackUiState>

    fun play(
        song: SongItem,
        queue: List<SongItem> = listOf(song),
    )

    fun togglePlayPause()

    fun seekTo(positionMs: Long)

    fun startRadio(song: SongItem)

    fun playNext(songs: List<SongItem>)

    fun addToQueue(songs: List<SongItem>)
}

val LocalPlaybackController = staticCompositionLocalOf<PlaybackController> { error("No PlaybackController provided") }
