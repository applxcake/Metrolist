package com.metrolist.shared.youtube.playback

import com.metrolist.shared.youtube.extraction.PlayabilityFailure
import com.metrolist.shared.youtube.extraction.classifyPlayabilityFailures
import kotlinx.coroutines.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlaybackReportingPolicyTest {
    @Test
    fun expectedAvailabilityFailuresAreNotReported() {
        assertFalse(streamFailure(StreamResolveException.Reason.UNAVAILABLE).shouldReportPlaybackFailure())
        assertFalse(streamFailure(StreamResolveException.Reason.AGE_RESTRICTED).shouldReportPlaybackFailure())
        assertFalse(streamFailure(StreamResolveException.Reason.NO_MUSIC_VIDEO).shouldReportPlaybackFailure())
        assertFalse(
            IllegalStateException("wrapper", streamFailure(StreamResolveException.Reason.UNAVAILABLE)).shouldReportPlaybackFailure(),
        )
    }

    @Test
    fun operationalAndCancellationFailuresAreClassified() {
        assertTrue(streamFailure(StreamResolveException.Reason.NO_PLAYABLE_STREAM).shouldReportPlaybackFailure())
        assertTrue(streamFailure(StreamResolveException.Reason.NETWORK).shouldReportPlaybackFailure())
        assertTrue(IllegalStateException("decoder failed").shouldReportPlaybackFailure())
        assertFalse(CancellationException("cancelled").shouldReportPlaybackFailure())
    }

    @Test
    fun transientConnectivityFailuresAreNotReported() {
        assertFalse(UnknownHostException().shouldReportPlaybackFailure())
        assertFalse(IllegalStateException("source error", SocketTimeoutException()).shouldReportPlaybackFailure())
        assertFalse(
            StreamResolveException(
                StreamResolveException.Reason.NETWORK,
                "Unable to fetch stream data from YouTube.",
                HttpRequestTimeoutException(),
            ).shouldReportPlaybackFailure(),
        )
    }

    @Test
    fun playabilityResponsesMapToExpectedAvailabilityReasons() {
        assertEquals(
            StreamResolveException.Reason.AGE_RESTRICTED,
            classifyPlayabilityFailures(listOf(PlayabilityFailure("LOGIN_REQUIRED", "Sign in to confirm your age"))),
        )
        assertEquals(
            StreamResolveException.Reason.UNAVAILABLE,
            classifyPlayabilityFailures(listOf(PlayabilityFailure("UNPLAYABLE", "Video unavailable"))),
        )
        assertNull(classifyPlayabilityFailures(listOf(PlayabilityFailure("LOGIN_REQUIRED", "Sign in to continue"))))
    }

    private fun streamFailure(reason: StreamResolveException.Reason) = StreamResolveException(reason, "playback failed")
}

private class UnknownHostException : Exception()

private class SocketTimeoutException : Exception()

private class HttpRequestTimeoutException : Exception()
