package com.metrolist.shared.playback

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class YouTubePlaybackReporterTest {
    @Test
    fun detectsRecoveryJumpThatWouldFabricateWatchtime() {
        assertTrue(
            isPlaybackPositionDiscontinuity(
                previousPositionMs = 0L,
                positionMs = 60_000L,
                elapsedRealtimeMs = 50L,
                playbackSpeed = 1f,
            ),
        )
    }

    @Test
    fun acceptsNormalProgressAtPlaybackSpeed() {
        assertFalse(
            isPlaybackPositionDiscontinuity(
                previousPositionMs = 10_000L,
                positionMs = 12_000L,
                elapsedRealtimeMs = 1_000L,
                playbackSpeed = 2f,
            ),
        )
    }

    @Test
    fun detectsLargeBackwardJump() {
        assertTrue(
            isPlaybackPositionDiscontinuity(
                previousPositionMs = 60_000L,
                positionMs = 40_000L,
                elapsedRealtimeMs = 50L,
                playbackSpeed = 1f,
            ),
        )
    }
}
