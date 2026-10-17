package com.metrolist.android.playback

import androidx.media3.common.Player
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.QUEUE_SOURCE_AUTO_MIX
import com.metrolist.shared.playback.QUEUE_SOURCE_RECOMMENDED
import com.metrolist.shared.youtube.playback.PlaybackResource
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

        assertEquals(queue.subList(1, 4), upcomingPreCacheTracks(queue, 1))
        assertEquals(queue.subList(4, 5), upcomingPreCacheTracks(queue, 4))
        assertTrue(upcomingPreCacheTracks(queue, -1).isEmpty())
        assertTrue(upcomingPreCacheTracks(queue, 1, limit = 0).isEmpty())
        assertEquals(listOf(queue[1]), upcomingPreCacheTracks(queue, 1, repeatMode = Player.REPEAT_MODE_ONE))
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
    fun automaticCacheOnlySelectsThePlayingTrackAfterThreshold() {
        val song = createDummySong("song1")
        val resource =
            PlaybackResource(
                videoId = song.id,
                url = "https://audio.example/song1",
                headers = emptyMap(),
                loudnessDb = null,
                expiresAt = null,
            )
        assertTrue(automaticCacheTracks(song, resource, 7_499L, 10_000L, true).isEmpty())
        assertEquals(listOf(song), automaticCacheTracks(song, resource, 7_500L, 10_000L, true))
        assertTrue(automaticCacheTracks(song, resource, 7_500L, 10_000L, false).isEmpty())
        assertTrue(automaticCacheTracks(song, resource, 7_500L, 0L, true).isEmpty())
        assertTrue(automaticCacheTracks(createDummySong("song2"), resource, 7_500L, 10_000L, true).isEmpty())
    }

    @Test
    fun queuePreCacheKeepsCurrentAndNextTracks() {
        val queue = (1..5).map { createDummySong("song$it") }
        assertEquals(queue.subList(1, 4), upcomingPreCacheTracks(queue, 1))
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
            cacheQueueSequentially(queue.take(3), { true }, { it == cachedId }, {
                cachedId = it.id
                completed += it.id
            }, { _, error -> throw error })
            assertEquals(listOf("song1", "song2", "song3"), completed)
            completed.clear()
            var current = true
            cacheQueueSequentially(queue.take(3), { current }, { it == "song1" }, {
                completed += it.id
                current = false
            }, { _, error -> throw error })
            assertEquals(listOf("song2"), completed)
        }
}
