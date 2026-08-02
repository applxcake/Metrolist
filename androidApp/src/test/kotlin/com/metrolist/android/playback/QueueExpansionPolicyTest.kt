package com.metrolist.android.playback

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueExpansionPolicyTest {
    @Test
    fun ordinaryQueuesStayFinite() {
        assertFalse(shouldExpandQueue(finite = null, transientMix = false, hasRecommendationSource = false))
        assertFalse(shouldExpandQueue(finite = true, transientMix = true, hasRecommendationSource = true))
    }

    @Test
    fun mixesAndExplicitRecommendationsCanExpand() {
        assertTrue(shouldExpandQueue(finite = false, transientMix = true, hasRecommendationSource = false))
        assertTrue(shouldExpandQueue(finite = null, transientMix = false, hasRecommendationSource = true))
        assertFalse(shouldExpandQueue(finite = false, transientMix = false, hasRecommendationSource = false))
    }

    @Test
    fun staleSessionsCannotResumeAnEndedQueue() {
        assertFalse(shouldResumeEndedQueue(sessionIsCurrent = false, recommendationAppended = true, nextIndex = 1))
        assertFalse(shouldResumeEndedQueue(sessionIsCurrent = true, recommendationAppended = false, nextIndex = 1))
        assertTrue(shouldResumeEndedQueue(sessionIsCurrent = true, recommendationAppended = true, nextIndex = 1))
        assertFalse(canCommitEndedQueueRecovery(sessionIsCurrent = false, playerIsCurrent = true, nextIndex = 1, mediaItemCount = 2))
        assertFalse(canCommitEndedQueueRecovery(sessionIsCurrent = true, playerIsCurrent = false, nextIndex = 1, mediaItemCount = 2))
        assertTrue(canCommitEndedQueueRecovery(sessionIsCurrent = true, playerIsCurrent = true, nextIndex = 1, mediaItemCount = 2))
    }
}
