package com.metrolist.desktop.state.playback

import com.metrolist.desktop.state.PlayerState
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.playback.PlaybackUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class DesktopPlaybackController(
    scope: CoroutineScope,
) : PlaybackController {
    private val baseState =
        combine(
            PlayerState.player.currentSong,
            PlayerState.player.isPlaying,
            PlayerState.player.currentPosition,
            PlayerState.player.duration,
            PlayerState.queue.items,
        ) { song, isPlaying, position, duration, queue ->
            PlaybackUiState(song, isPlaying, position, duration, queue)
        }

    override val state: StateFlow<PlaybackUiState> =
        combine(baseState, PlayerState.queue.currentIndex) { state, index ->
            state.copy(currentQueueIndex = index)
        }.stateIn(scope, SharingStarted.Eagerly, PlaybackUiState())

    override fun play(
        song: SongItem,
        queue: List<SongItem>,
    ) = PlayerState.playTrack(song, queue.ifEmpty { listOf(song) })

    override fun togglePlayPause() = PlayerState.togglePlay()

    override fun seekTo(positionMs: Long) = PlayerState.seekToPosition(positionMs)

    override fun startRadio(song: SongItem) = PlayerState.startRadio(song)

    override fun playNext(songs: List<SongItem>) = PlayerState.playNext(songs)

    override fun addToQueue(songs: List<SongItem>) = PlayerState.addToQueue(songs)
}
