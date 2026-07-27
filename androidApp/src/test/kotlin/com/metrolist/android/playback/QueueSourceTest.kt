package com.metrolist.android.playback

import org.junit.Assert.assertTrue
import org.junit.Test

class QueueSourceTest {
    @Test
    fun autoMixItemsAreRecommendationGenerated() {
        assertTrue(QUEUE_SOURCE_AUTO_MIX.isRecommendationGeneratedQueueSource())
    }

    @Test
    fun playlistRecommendationsRemainSuggested() {
        assertTrue(QUEUE_SOURCE_RECOMMENDED.isRecommendationGeneratedQueueSource())
        assertTrue(QUEUE_SOURCE_RECOMMENDED.isRecommendedQueueSource())
    }
}
