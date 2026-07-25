package com.metrolist.android.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueSourceTest {
    @Test
    fun autoMixItemsAreRecommendedButNotSuggested() {
        assertTrue(QUEUE_SOURCE_AUTO_MIX.isRecommendationGeneratedQueueSource())
        assertFalse(QUEUE_SOURCE_AUTO_MIX.isRecommendedQueueSource())
    }

    @Test
    fun playlistRecommendationsRemainSuggested() {
        assertTrue(QUEUE_SOURCE_RECOMMENDED.isRecommendationGeneratedQueueSource())
        assertTrue(QUEUE_SOURCE_RECOMMENDED.isRecommendedQueueSource())
    }
}
