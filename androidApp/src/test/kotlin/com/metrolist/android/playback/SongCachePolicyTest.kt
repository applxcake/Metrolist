package com.metrolist.android.playback

import androidx.media3.common.Player
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.QUEUE_SOURCE_AUTO_MIX
import com.metrolist.shared.playback.QUEUE_SOURCE_RECOMMENDED
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SongCachePolicyTest {
    private fun createDummySong(
        id: String,
        queueSourceTitle: String? = null,
    ): SongItem =
        SongItem(
            id = id,
            title = "Title $id",
            artists = emptyList(),
            album = null,
            duration = 180L,
            thumbnail = null,
            queueSourceTitle = queueSourceTitle,
        )

    @Test
    fun shouldAutoLoadMoreOnlyWhenAtEndOfQueueAndSettingsPermit() {
        val standardQueue = (1..5).map { createDummySong("song$it") }

        // At end of queue with autoLoadMore enabled and repeat off -> true
        assertTrue(
            shouldAutoLoadMore(
                currentIndex = 4,
                queue = standardQueue,
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_OFF,
            ),
        )

        // Before end of queue -> false
        assertFalse(
            shouldAutoLoadMore(
                currentIndex = 3,
                queue = standardQueue,
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_OFF,
            ),
        )

        // autoLoadMore is disabled in settings -> false
        assertFalse(
            shouldAutoLoadMore(
                currentIndex = 4,
                queue = standardQueue,
                autoLoadMore = false,
                repeatMode = Player.REPEAT_MODE_OFF,
            ),
        )

        // Repeat mode is ONE -> false (user wants current song on repeat)
        assertFalse(
            shouldAutoLoadMore(
                currentIndex = 4,
                queue = standardQueue,
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_ONE,
            ),
        )

        // Repeat all always preserves the queue, including older preferences.
        assertFalse(
            shouldAutoLoadMore(
                currentIndex = 4,
                queue = standardQueue,
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_ALL,
            ),
        )

        // Empty queue -> false
        assertFalse(
            shouldAutoLoadMore(
                currentIndex = 0,
                queue = emptyList(),
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_OFF,
            ),
        )

        // Invalid negative index -> false
        assertFalse(
            shouldAutoLoadMore(
                currentIndex = -1,
                queue = standardQueue,
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_OFF,
            ),
        )

        // Single-song queue at index 0 -> true
        assertTrue(
            shouldAutoLoadMore(
                currentIndex = 0,
                queue = listOf(createDummySong("song1")),
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_OFF,
            ),
        )
    }

    @Test
    fun hasUpcomingQueuedTracksDifferentiatesQueuedAndSuggested() {
        val queueWithSuggested =
            listOf(
                createDummySong("song1"),
                createDummySong("song2"),
                createDummySong("song3", queueSourceTitle = QUEUE_SOURCE_RECOMMENDED),
                createDummySong("song4", queueSourceTitle = QUEUE_SOURCE_RECOMMENDED),
            )

        // At index 0, song2 is queued -> true
        assertTrue(hasUpcomingQueuedTracks(queueWithSuggested, currentIndex = 0))

        // At index 1, song2 is the last manually queued song, remaining songs are suggestions -> false
        assertFalse(hasUpcomingQueuedTracks(queueWithSuggested, currentIndex = 1))

        // At index 2 (already into suggestions), remaining songs are suggestions -> false
        assertFalse(hasUpcomingQueuedTracks(queueWithSuggested, currentIndex = 2))

        // At index 3 (last song) -> false
        assertFalse(hasUpcomingQueuedTracks(queueWithSuggested, currentIndex = 3))

        val queueWithAutoMix =
            listOf(
                createDummySong("song1"),
                createDummySong("song2", queueSourceTitle = QUEUE_SOURCE_AUTO_MIX),
            )
        assertTrue(hasUpcomingQueuedTracks(queueWithAutoMix, currentIndex = 0))

        // Empty queue or out-of-bounds -> false
        assertFalse(hasUpcomingQueuedTracks(emptyList(), currentIndex = 0))
        assertFalse(hasUpcomingQueuedTracks(queueWithSuggested, currentIndex = -1))
        assertFalse(hasUpcomingQueuedTracks(queueWithSuggested, currentIndex = 10))
    }

    @Test
    fun shouldAutoLoadMoreTriggersWhenOnLastQueuedSongEvenIfSuggestionsExist() {
        val queueWithSuggested =
            listOf(
                createDummySong("song1"),
                createDummySong("song2"),
                createDummySong("song3", queueSourceTitle = QUEUE_SOURCE_RECOMMENDED),
                createDummySong("song4", queueSourceTitle = QUEUE_SOURCE_RECOMMENDED),
            )

        // At index 0 (not last queued song) -> false
        assertFalse(
            shouldAutoLoadMore(
                currentIndex = 0,
                queue = queueWithSuggested,
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_OFF,
            ),
        )

        // At index 1 (last queued song, upcoming are suggestions) -> true!
        assertTrue(
            shouldAutoLoadMore(
                currentIndex = 1,
                queue = queueWithSuggested,
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_OFF,
            ),
        )
    }

    @Test
    fun preCacheWindowIncludesCurrentAndOnlyTwoSuccessors() {
        val queue = (1..5).map { createDummySong("song$it") }
        assertEquals(listOf("song1", "song2", "song3"), upcomingPreCacheTracks(queue, 0).map { it.id })
        assertEquals(listOf("song4", "song5"), upcomingPreCacheTracks(queue, 3).map { it.id })
        assertEquals(listOf("song5"), upcomingPreCacheTracks(queue, 4).map { it.id })
        assertTrue(upcomingPreCacheTracks(queue, -1).isEmpty())
        assertTrue(upcomingPreCacheTracks(queue, 5).isEmpty())
        assertTrue(upcomingPreCacheTracks(emptyList(), 0).isEmpty())
        assertTrue(upcomingPreCacheTracks(queue, 0, 0).isEmpty())
    }

    @Test
    fun repeatingDownloadedSongDoesNotCacheOrRedownloadQueuedSuccessors() =
        runBlocking {
            val queue = (1..5).map { createDummySong("song$it") }
            val fetched = mutableListOf<String>()
            repeat(10) {
                cacheQueueSequentially(
                    upcomingPreCacheTracks(queue, 0, repeatMode = Player.REPEAT_MODE_ONE),
                    { true },
                    { it == "song1" },
                    { fetched += it.id },
                    { _, error -> throw error },
                )
            }
            assertTrue(fetched.isEmpty())
            cacheQueueSequentially(
                upcomingPreCacheTracks(queue, 0, repeatMode = Player.REPEAT_MODE_OFF),
                { true },
                { it == "song1" },
                { fetched += it.id },
                { _, error -> throw error },
            )
            assertEquals(listOf("song2", "song3"), fetched)
        }

    @Test
    fun cacheWindowRunsInOrderOnceEvenIfEarlierSongsAreEvicted() =
        runBlocking {
            val queue = (1..5).map { createDummySong("song$it") }
            val completed = mutableListOf<String>()
            var cachedId: String? = null
            cacheQueueSequentially(upcomingPreCacheTracks(queue, 0), { true }, { it == cachedId }, {
                cachedId = it.id
                completed += it.id
            }, { _, error -> throw error })
            assertEquals(listOf("song1", "song2", "song3"), completed)
            completed.clear()
            var current = true
            cacheQueueSequentially(upcomingPreCacheTracks(queue, 0), { current }, { it == "song1" }, {
                completed += it.id
                current = false
            }, { _, error -> throw error })
            assertEquals(listOf("song2"), completed)
        }
}
