package com.metrolist.android.playback

import androidx.media3.common.Player
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.QUEUE_SOURCE_AUTO_MIX
import com.metrolist.shared.playback.QUEUE_SOURCE_RECOMMENDED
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
                disableLoadMoreWhenRepeatAll = false,
            ),
        )

        // Before end of queue -> false
        assertFalse(
            shouldAutoLoadMore(
                currentIndex = 3,
                queue = standardQueue,
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_OFF,
                disableLoadMoreWhenRepeatAll = false,
            ),
        )

        // autoLoadMore is disabled in settings -> false
        assertFalse(
            shouldAutoLoadMore(
                currentIndex = 4,
                queue = standardQueue,
                autoLoadMore = false,
                repeatMode = Player.REPEAT_MODE_OFF,
                disableLoadMoreWhenRepeatAll = false,
            ),
        )

        // Repeat mode is ONE -> false (user wants current song on repeat)
        assertFalse(
            shouldAutoLoadMore(
                currentIndex = 4,
                queue = standardQueue,
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_ONE,
                disableLoadMoreWhenRepeatAll = false,
            ),
        )

        // Repeat mode is ALL with disableLoadMoreWhenRepeatAll = true -> false
        assertFalse(
            shouldAutoLoadMore(
                currentIndex = 4,
                queue = standardQueue,
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_ALL,
                disableLoadMoreWhenRepeatAll = true,
            ),
        )

        // Repeat mode is ALL with disableLoadMoreWhenRepeatAll = false -> true
        assertTrue(
            shouldAutoLoadMore(
                currentIndex = 4,
                queue = standardQueue,
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_ALL,
                disableLoadMoreWhenRepeatAll = false,
            ),
        )

        // Empty queue -> false
        assertFalse(
            shouldAutoLoadMore(
                currentIndex = 0,
                queue = emptyList(),
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_OFF,
                disableLoadMoreWhenRepeatAll = false,
            ),
        )

        // Invalid negative index -> false
        assertFalse(
            shouldAutoLoadMore(
                currentIndex = -1,
                queue = standardQueue,
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_OFF,
                disableLoadMoreWhenRepeatAll = false,
            ),
        )

        // Single-song queue at index 0 -> true
        assertTrue(
            shouldAutoLoadMore(
                currentIndex = 0,
                queue = listOf(createDummySong("song1")),
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_OFF,
                disableLoadMoreWhenRepeatAll = false,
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
                disableLoadMoreWhenRepeatAll = false,
            ),
        )

        // At index 1 (last queued song, upcoming are suggestions) -> true!
        assertTrue(
            shouldAutoLoadMore(
                currentIndex = 1,
                queue = queueWithSuggested,
                autoLoadMore = true,
                repeatMode = Player.REPEAT_MODE_OFF,
                disableLoadMoreWhenRepeatAll = false,
            ),
        )
    }

    @Test
    fun autoLoadMoreTriggerEqualityWorksCorrectlyForDistinctUntilChanged() {
        val trigger1 =
            AutoLoadMoreTrigger(
                sessionId = 1L,
                currentIndex = 4,
                queueSize = 5,
                currentSongId = "song5",
                shouldLoadMore = true,
            )
        val trigger2 =
            AutoLoadMoreTrigger(
                sessionId = 1L,
                currentIndex = 4,
                queueSize = 5,
                currentSongId = "song5",
                shouldLoadMore = true,
            )
        val trigger3 =
            AutoLoadMoreTrigger(
                sessionId = 2L,
                currentIndex = 4,
                queueSize = 5,
                currentSongId = "song5",
                shouldLoadMore = true,
            )

        assertEquals(trigger1, trigger2)
        assertFalse(trigger1 == trigger3)
    }

    @Test
    fun upcomingPreCacheTracksReturnsNextTracksUpToLimit() {
        val queue = (1..5).map { createDummySong("song$it") }
        val preCache = upcomingPreCacheTracks(queue, currentIndex = 0, limit = 2)
        assertEquals(2, preCache.size)
        assertEquals("song2", preCache[0].id)
        assertEquals("song3", preCache[1].id)
    }

    @Test
    fun upcomingPreCacheTracksReturnsRemainingTracksWhenFewerThanLimit() {
        val queue = (1..5).map { createDummySong("song$it") }
        val preCache = upcomingPreCacheTracks(queue, currentIndex = 3, limit = 2)
        assertEquals(1, preCache.size)
        assertEquals("song5", preCache[0].id)
    }

    @Test
    fun upcomingPreCacheTracksHandlesBoundariesAndEmptyQueues() {
        val queue = (1..5).map { createDummySong("song$it") }

        // At last index -> empty
        assertTrue(upcomingPreCacheTracks(queue, currentIndex = 4, limit = 2).isEmpty())

        // Out of bounds indices -> empty
        assertTrue(upcomingPreCacheTracks(queue, currentIndex = -1, limit = 2).isEmpty())
        assertTrue(upcomingPreCacheTracks(queue, currentIndex = 5, limit = 2).isEmpty())

        // Empty queue -> empty
        assertTrue(upcomingPreCacheTracks(emptyList(), currentIndex = 0, limit = 2).isEmpty())

        // Limit <= 0 -> empty
        assertTrue(upcomingPreCacheTracks(queue, currentIndex = 0, limit = 0).isEmpty())
        assertTrue(upcomingPreCacheTracks(queue, currentIndex = 0, limit = -1).isEmpty())
    }

    @Test
    fun queueAutoLoadLimitMatchesPreCacheLimit() {
        assertEquals(2, QUEUE_AUTO_LOAD_LIMIT)
        assertEquals(2, QUEUE_PRE_CACHE_LIMIT)
    }
}
