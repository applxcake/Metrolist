package com.metrolist.shared.ui.mobile

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.playback.PlaybackUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MobileMenuPlaybackTest {
    private val songs =
        listOf(
            SongItem("first", "First", null, emptyList(), null),
            SongItem("second", "Second", null, emptyList(), null),
        )

    @Test
    fun albumAndLocalAndRemotePlaylistPlayResolvedTracksInOrder() =
        runTest {
            val collections =
                listOf(
                    AlbumItem("album", "Album", null, emptyList()),
                    PlaylistItem("remote", "Remote", null),
                    PlaylistItem("local", "Local", null, isLocal = true),
                )
            for (item in collections) {
                val controller = MenuPlaybackController()
                controller.playMobileMenuCollection(item) { songs }
                assertEquals(songs.first(), controller.playedSong)
                assertEquals(songs, controller.queue)
                assertFalse(controller.songsOnly)
            }
        }

    @Test
    fun artistPlayUsesSongsOnlyAndClearsShuffle() =
        runTest {
            val controller = MenuPlaybackController()
            controller.state.value = PlaybackUiState(isShuffled = true)
            controller.playMobileMenuCollection(ArtistItem("artist", "Artist", null)) { songs }
            assertEquals(songs.first(), controller.playedSong)
            assertEquals(songs, controller.queue)
            assertTrue(controller.songsOnly)
            assertFalse(controller.state.value.isShuffled)
        }

    @Test
    fun emptyAndFailedLoadsLeavePlaybackAloneAndCancellationPropagates() =
        runTest {
            val controller = MenuPlaybackController()
            val item = PlaylistItem("playlist", "Playlist", null)
            controller.playMobileMenuCollection(item) { emptyList() }
            assertNull(controller.playedSong)
            controller.playMobileMenuCollection(item) { error("Load failed") }
            assertNull(controller.playedSong)
            assertFailsWith<CancellationException> {
                controller.playMobileMenuCollection(item) { throw CancellationException() }
            }
        }
}

private class MenuPlaybackController : PlaybackController {
    override val state = MutableStateFlow(PlaybackUiState())
    var playedSong: SongItem? = null
    var queue = emptyList<SongItem>()
    var songsOnly = false

    override fun play(
        song: SongItem,
        queue: List<SongItem>,
        songsOnly: Boolean,
    ) {
        playedSong = song
        this.queue = queue
        this.songsOnly = songsOnly
    }

    override fun toggleShuffle() {
        state.value = state.value.copy(isShuffled = !state.value.isShuffled)
    }

    override fun togglePlayPause() = Unit

    override fun seekTo(positionMs: Long) = Unit

    override fun skipToNext() = Unit

    override fun skipToPrevious() = Unit

    override fun setPlaybackSpeed(speed: Float) = Unit

    override fun startRadio(song: SongItem) = Unit

    override fun playNext(songs: List<SongItem>) = Unit

    override fun addToQueue(songs: List<SongItem>) = Unit
}
