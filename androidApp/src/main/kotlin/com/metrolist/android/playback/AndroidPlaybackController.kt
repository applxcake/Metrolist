package com.metrolist.android.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.playback.PlaybackUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class AndroidPlaybackController(
    private val connection: PlayerConnection,
    scope: CoroutineScope,
) : PlaybackController {
    private val baseState =
        combine(
            connection.currentSong,
            connection.isPlaying,
            connection.currentPosition,
            connection.duration,
            connection.queueSongs,
        ) { song, isPlaying, position, duration, queue ->
            PlaybackUiState(song, isPlaying, position, duration, queue)
        }

    override val state: StateFlow<PlaybackUiState> =
        combine(baseState, connection.currentMediaItemIndex) { state, index ->
            state.copy(currentQueueIndex = index)
        }.stateIn(scope, SharingStarted.Eagerly, PlaybackUiState())

    override fun play(
        song: SongItem,
        queue: List<SongItem>,
    ) {
        val songs = queue.ifEmpty { listOf(song) }
        connection.playQueue(songs, songs.indexOfFirst { it.id == song.id }.coerceAtLeast(0))
    }

    override fun togglePlayPause() = connection.togglePlayPause()

    override fun seekTo(positionMs: Long) = connection.seekTo(positionMs)

    override fun startRadio(song: SongItem) = connection.startRadio(song)

    override fun playNext(songs: List<SongItem>) {
        songs.asReversed().forEach(connection::playNext)
    }

    override fun addToQueue(songs: List<SongItem>) {
        songs.forEach(connection::addToQueue)
    }
}
