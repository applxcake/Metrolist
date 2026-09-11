package com.metrolist.shared.cast

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CastModelsTest {
    @Test
    fun explicitRemoteStopSuppressesReceiverEnd() {
        assertFalse(acceptedCastPlaybackEnd(receiverHasEnded = true, remoteStopRequested = true))
        assertTrue(acceptedCastPlaybackEnd(receiverHasEnded = true, remoteStopRequested = false))
    }

    @Test
    fun playbackEndsOnlyAfterPlayingStopsAtTrackEnd() {
        assertTrue(castPlaybackEndedNearDuration(wasPlaying = true, isStopped = true, positionMs = 9_000, durationMs = 10_000))
        assertFalse(castPlaybackEndedNearDuration(wasPlaying = true, isStopped = false, positionMs = 9_000, durationMs = 10_000))
        assertFalse(castPlaybackEndedNearDuration(wasPlaying = true, isStopped = true, positionMs = 5_000, durationMs = 10_000))
        assertFalse(castPlaybackEndedNearDuration(wasPlaying = false, isStopped = true, positionMs = 10_000, durationMs = 10_000))
    }
}
