package com.metrolist.android.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QueuePlaybackPlanTest {
    @Test
    fun resolvedSeedDoesNotRotateLargeSourceQueue() {
        val source = (0 until 600).map { "song-$it" }

        val queue =
            buildQueueInSourceOrder(
                sourceItems = source,
                resolvedIndex = 317,
                resolvedItem = "resolved-song-317",
                placeholder = { "placeholder-$it" },
            )

        assertEquals(600, queue.size)
        assertEquals("placeholder-song-0", queue.first())
        assertEquals("resolved-song-317", queue[317])
        assertEquals("placeholder-song-599", queue.last())
    }

    @Test
    fun normalSongPlaybackQueuesTheCompleteReturnedMix() {
        assertEquals(68, recommendationPrefetchCount(initializeFullMix = true, availableRecommendations = 68))
        assertEquals(0, recommendationPrefetchCount(initializeFullMix = true, availableRecommendations = 0))
    }

    @Test
    fun steadyStatePrefetchStillAddsOneRecommendation() {
        assertEquals(1, recommendationPrefetchCount(initializeFullMix = false, availableRecommendations = 68))
    }

    @Test
    fun activeBootstrapSuppressesACompetingRadioReload() {
        assertFalse(shouldReloadRecommendations(hasRecommendations = false, isBootstrapActive = true))
        assertTrue(shouldReloadRecommendations(hasRecommendations = false, isBootstrapActive = false))
        assertFalse(shouldReloadRecommendations(hasRecommendations = true, isBootstrapActive = false))
    }
}
