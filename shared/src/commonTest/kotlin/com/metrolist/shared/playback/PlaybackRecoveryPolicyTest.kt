package com.metrolist.shared.playback

import com.metrolist.innertubex.sabr.SabrFailureKind
import com.metrolist.innertubex.sabr.SabrProtocolException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackRecoveryPolicyTest {
    @Test
    fun categoriesChooseSpecificRecoveryActions() {
        val budget = PlaybackRecoveryBudget.starting(1_000L)

        assertEquals(
            PlaybackRecoveryAction.REFRESH_URL,
            PlaybackRecoveryPolicy.decide(PlaybackFailureCategory.CDN_FORBIDDEN, budget, 1_000L).action,
        )
        assertEquals(
            PlaybackRecoveryAction.REFRESH_TOKEN,
            PlaybackRecoveryPolicy.decide(PlaybackFailureCategory.SABR_ATTESTATION, budget, 1_000L).action,
        )
        assertEquals(
            PlaybackRecoveryAction.REBUILD_RENDERER,
            PlaybackRecoveryPolicy.decide(PlaybackFailureCategory.DECODER, budget, 1_000L).action,
        )
        assertEquals(
            PlaybackRecoveryAction.INVALIDATE_NETWORK,
            PlaybackRecoveryPolicy.decide(PlaybackFailureCategory.NETWORK, budget, 1_000L).action,
        )
        assertEquals(
            PlaybackRecoveryAction.RETRY_SAME_URL,
            PlaybackRecoveryPolicy.decide(PlaybackFailureCategory.TIMEOUT, budget, 1_000L).action,
        )
        assertEquals(
            PlaybackRecoveryAction.NONE,
            PlaybackRecoveryPolicy.decide(PlaybackFailureCategory.UNAVAILABLE, budget, 1_000L).action,
        )
        assertEquals(
            PlaybackRecoveryAction.NONE,
            PlaybackRecoveryPolicy.decide(PlaybackFailureCategory.RATE_LIMIT, budget, 1_000L).action,
        )
    }

    @Test
    fun timeoutRecoveryIsBoundedByTheAttemptBudget() {
        var budget = PlaybackRecoveryBudget.starting(1_000L)

        repeat(3) {
            val decision = PlaybackRecoveryPolicy.decide(PlaybackFailureCategory.TIMEOUT, budget, 1_000L)
            assertEquals(PlaybackRecoveryAction.RETRY_SAME_URL, decision.action)
            budget = decision.budget
        }

        assertEquals(
            PlaybackRecoveryAction.NONE,
            PlaybackRecoveryPolicy.decide(PlaybackFailureCategory.TIMEOUT, budget, 1_000L).action,
        )
    }

    @Test
    fun failedNetworkRefreshRetainsCurrentStreamForBoundedRetry() {
        assertEquals(
            "current",
            PlaybackRecoveryPolicy.retainCurrentResourceAfterFailedRefresh(
                PlaybackRecoveryAction.INVALIDATE_NETWORK,
                "current",
            ),
        )
        assertNull(
            PlaybackRecoveryPolicy.retainCurrentResourceAfterFailedRefresh(
                PlaybackRecoveryAction.REFRESH_URL,
                "current",
            ),
        )
    }

    @Test
    fun boundedBudgetStopsAfterAttemptsOrDeadline() {
        val initial = PlaybackRecoveryBudget.starting(1_000L)
        val exhausted = initial.consumeAttempt().consumeAttempt().consumeAttempt()

        assertFalse(exhausted.canStart(1_100L))
        assertFalse(initial.canStart(31_000L))
        assertTrue(initial.canStart(30_999L))
    }

    @Test
    fun structuredHttpStatusClassifiesWithoutParsingMessages() {
        val error = TestHttpStatusException(403)

        assertEquals(403, error.findPlaybackHttpStatusCode())
        assertEquals(PlaybackFailureCategory.CDN_FORBIDDEN, PlaybackFailureClassifier.fromThrowable(error))
    }

    @Test
    fun sabrAttestationExceptionKeepsItsSpecificRecoveryCategory() {
        val error = SabrProtocolException("attestation rejected", SabrFailureKind.ATTESTATION_REQUIRED)

        assertEquals(PlaybackFailureCategory.SABR_ATTESTATION, PlaybackFailureClassifier.fromThrowable(error))
    }

    @Test
    fun authenticationAndRateLimitStatusesDoNotTriggerClientFanOut() {
        assertEquals(PlaybackFailureCategory.TOKEN, PlaybackFailureClassifier.fromHttpStatus(401))
        assertEquals(PlaybackFailureCategory.RATE_LIMIT, PlaybackFailureClassifier.fromHttpStatus(429))
    }

    private class TestHttpStatusException(
        override val playbackHttpStatusCode: Int,
    ) : IllegalStateException(),
        PlaybackHttpStatusCarrier
}
