package com.metrolist.shared.ui.playback

import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackControllerTest {
    private val song =
        SongItem(
            id = "song",
            title = "Song",
            thumbnail = null,
            artists = emptyList(),
            album = null,
        )

    @Test
    fun controllerCarriesSharedPlaybackActions() {
        val controller = RecordingPlaybackController()
        val queue = listOf(song)

        controller.play(song, queue)
        controller.startRadio(song)
        controller.playNext(queue)
        controller.addToQueue(queue)

        assertEquals(song, controller.playedSong)
        assertEquals(queue, controller.playedQueue)
        assertEquals(song, controller.radioSong)
        assertEquals(queue, controller.nextSongs)
        assertEquals(queue, controller.queuedSongs)
    }

    @Test
    fun uiStateDefaultsAreSafeWithoutAPlayer() {
        val state = PlaybackUiState()

        assertNull(state.currentSong)
        assertFalse(state.isPlaying)
        assertEquals(0L, state.positionMs)
        assertEquals(0L, state.durationMs)
        assertTrue(state.queue.isEmpty())
        assertEquals(-1, state.currentQueueIndex)
    }
}

private class RecordingPlaybackController : PlaybackController {
    override val state = MutableStateFlow(PlaybackUiState())
    var playedSong: SongItem? = null
    var playedQueue = emptyList<SongItem>()
    var radioSong: SongItem? = null
    var nextSongs = emptyList<SongItem>()
    var queuedSongs = emptyList<SongItem>()

    override fun play(
        song: SongItem,
        queue: List<SongItem>,
    ) {
        playedSong = song
        playedQueue = queue
    }

    override fun togglePlayPause() = Unit

    override fun seekTo(positionMs: Long) = Unit

    override fun startRadio(song: SongItem) {
        radioSong = song
    }

    override fun playNext(songs: List<SongItem>) {
        nextSongs = songs
    }

    override fun addToQueue(songs: List<SongItem>) {
        queuedSongs = songs
    }
}
