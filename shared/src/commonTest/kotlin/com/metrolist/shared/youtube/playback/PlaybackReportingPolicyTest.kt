package com.metrolist.shared.youtube.playback

import com.metrolist.innertubex.extraction.StreamResolveException
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.request.HttpRequestBuilder
import kotlinx.coroutines.CancellationException
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaybackReportingPolicyTest {
    @Test
    fun expectedAvailabilityFailuresAreNotReported() {
        assertFalse(streamFailure(StreamResolveException.Reason.UNAVAILABLE).shouldReportPlaybackFailure())
        assertFalse(streamFailure(StreamResolveException.Reason.EXPLICIT_UNSUPPORTED).shouldReportPlaybackFailure())
        assertFalse(streamFailure(StreamResolveException.Reason.AGE_RESTRICTED).shouldReportPlaybackFailure())
        assertFalse(streamFailure(StreamResolveException.Reason.NO_MUSIC_VIDEO).shouldReportPlaybackFailure())
        assertFalse(
            IllegalStateException("wrapper", streamFailure(StreamResolveException.Reason.UNAVAILABLE)).shouldReportPlaybackFailure(),
        )
        assertFalse(
            IllegalStateException(
                "wrapper",
                streamFailure(StreamResolveException.Reason.EXPLICIT_UNSUPPORTED),
            ).shouldReportPlaybackFailure(),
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
        assertFalse(IllegalStateException("source error", SocketTimeoutException("socket timeout")).shouldReportPlaybackFailure())
        assertFalse(IllegalStateException("source error", ConnectTimeoutException("connect timeout")).shouldReportPlaybackFailure())
        assertFalse(
            StreamResolveException(
                StreamResolveException.Reason.NETWORK,
                "Unable to fetch stream data from YouTube.",
                HttpRequestTimeoutException(HttpRequestBuilder()),
            ).shouldReportPlaybackFailure(),
        )
    }

    private fun streamFailure(reason: StreamResolveException.Reason) = StreamResolveException(reason, "playback failed")
}

private class UnknownHostException : Exception()
