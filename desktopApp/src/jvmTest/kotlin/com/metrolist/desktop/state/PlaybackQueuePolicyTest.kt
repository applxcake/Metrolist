package com.metrolist.desktop.state

import com.metrolist.desktop.state.playback.PlaybackQueueAction
import com.metrolist.desktop.state.playback.decidePlaybackQueueTransition
import com.metrolist.desktop.state.playback.replacesCastMedia
import com.metrolist.desktop.state.playback.selectFreshRecommendations
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaybackQueuePolicyTest {
    private fun createSong(id: String) =
        SongItem(
            id = id,
            title = "Title $id",
            artists = listOf(ArtistTiny("art1", "Artist 1")),
            album = AlbumTiny("alb1", "Album 1"),
            duration = 180,
            thumbnail = "https://example.com/thumb.jpg",
        )

    @Test
    fun recommendationsPreferSongsOutsideThePreviousBatch() {
        val songs = listOf(createSong("1"), createSong("2"), createSong("3"))

        val selected =
            selectFreshRecommendations(
                songs = songs,
                excludedIds = emptySet(),
                previousIds = setOf("1", "2"),
                limit = 2,
                isBlocked = { false },
            )

        assertEquals(listOf("3", "1"), selected.map(SongItem::id))
    }

    @Test
    fun repeatOneReplaysCurrentSongOnEof() {
        val song1 = createSong("1")
        val song2 = createSong("2")
        val queue = listOf(song1, song2)

        val decision =
            decidePlaybackQueueTransition(
                repeatMode = RepeatMode.ONE,
                fromEof = true,
                currentTrack = song1,
                queueItems = queue,
                currentIndex = 0,
            )

        assertEquals(PlaybackQueueAction.REPLAY_CURRENT, decision.action)
        assertEquals(song1, decision.song)
    }

    @Test
    fun repeatOneAdvancesToNextSongOnManualSkip() {
        val song1 = createSong("1")
        val song2 = createSong("2")
        val queue = listOf(song1, song2)

        val decision =
            decidePlaybackQueueTransition(
                repeatMode = RepeatMode.ONE,
                fromEof = false,
                currentTrack = song1,
                queueItems = queue,
                currentIndex = 0,
            )

        assertEquals(PlaybackQueueAction.PLAY_NEXT, decision.action)
        assertEquals(song2, decision.song)
    }

    @Test
    fun repeatAllPlaysNextSongWhenNotAtEndOfQueue() {
        val song1 = createSong("1")
        val song2 = createSong("2")
        val song3 = createSong("3")
        val queue = listOf(song1, song2, song3)

        val decision =
            decidePlaybackQueueTransition(
                repeatMode = RepeatMode.ALL,
                fromEof = true,
                currentTrack = song1,
                queueItems = queue,
                currentIndex = 0,
            )

        assertEquals(PlaybackQueueAction.PLAY_NEXT, decision.action)
        assertEquals(song2, decision.song)
    }

    @Test
    fun repeatAllRestartsQueueAtEndOfQueue() {
        val song1 = createSong("1")
        val song2 = createSong("2")
        val queue = listOf(song1, song2)

        val decision =
            decidePlaybackQueueTransition(
                repeatMode = RepeatMode.ALL,
                fromEof = true,
                currentTrack = song2,
                queueItems = queue,
                currentIndex = 1,
            )

        assertEquals(PlaybackQueueAction.RESTART_QUEUE, decision.action)
        assertEquals(song1, decision.song)
    }

    @Test
    fun repeatOffAutoplaysAtEndOfQueueOnEof() {
        val song1 = createSong("1")
        val queue = listOf(song1)

        val decision =
            decidePlaybackQueueTransition(
                repeatMode = RepeatMode.OFF,
                fromEof = true,
                currentTrack = song1,
                queueItems = queue,
                currentIndex = 0,
            )

        assertEquals(PlaybackQueueAction.AUTOPLAY, decision.action)
    }

    @Test
    fun castMediaTransitionsIncludeQueueRestart() {
        assertTrue(PlaybackQueueAction.REPLAY_CURRENT.replacesCastMedia())
        assertTrue(PlaybackQueueAction.PLAY_NEXT.replacesCastMedia())
        assertTrue(PlaybackQueueAction.RESTART_QUEUE.replacesCastMedia())
        assertFalse(PlaybackQueueAction.AUTOPLAY.replacesCastMedia())
        assertFalse(PlaybackQueueAction.STOP.replacesCastMedia())
    }

    @Test
    fun repeatOffLoadsRecommendationsAtEndOfQueueOnManualSkip() {
        val song1 = createSong("1")
        val queue = listOf(song1)

        val decision =
            decidePlaybackQueueTransition(
                repeatMode = RepeatMode.OFF,
                fromEof = false,
                currentTrack = song1,
                queueItems = queue,
                currentIndex = 0,
            )

        assertEquals(PlaybackQueueAction.AUTOPLAY, decision.action)
    }

    @Test
    fun disabledAutoLoadStopsAtTheEndButStillPlaysExistingQueueItems() {
        val first = createSong("first")
        val last = createSong("last")
        for (fromEof in listOf(false, true)) {
            val queue = listOf(first, last)
            assertEquals(
                PlaybackQueueAction.STOP,
                decidePlaybackQueueTransition(RepeatMode.OFF, fromEof, last, queue, 1, autoLoadMore = false).action,
            )
            val next = decidePlaybackQueueTransition(RepeatMode.OFF, fromEof, first, queue, 0, autoLoadMore = false)
            assertEquals(PlaybackQueueAction.PLAY_NEXT, next.action)
            assertEquals(last, next.song)
        }
    }
}
