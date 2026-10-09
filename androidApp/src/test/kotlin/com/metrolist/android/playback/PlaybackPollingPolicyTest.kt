package com.metrolist.android.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackPollingPolicyTest {
    @Test
    fun foregroundMiniPlayerAndExpandedPlayerPollFinelyWhileBackgroundStaysCoarse() {
        assertEquals(1_000L, interval(position = 20_000))
        assertEquals(1_000L, interval(position = 59_900, enabled = false))
        assertEquals(1_000L, interval(position = 20_000, duration = -1))
        for (position in listOf(20_000L, 59_900L)) {
            assertEquals(100L, interval(position = position, fineProgressActive = true, enabled = false))
        }
        assertEquals(100L, interval(position = 58_500, speed = 2f))
        assertEquals(1_000L, interval(position = 56_000, speed = 2f))
    }

    @Test
    fun backgroundSamplesEnterShortCrossfadeWindowAtDifferentSpeedsAndTickOffsets() {
        for (speed in listOf(0.5f, 1f, 2f, 3f)) {
            for (offset in 0L until 1_000L step 100L) {
                var position = 54_000L + offset
                var enteredWindow = false
                while (position < 60_000L) {
                    if (position >= 59_000L) enteredWindow = true
                    position += (interval(position, speed) * speed).toLong()
                }
                assertTrue("Missed transition at speed=$speed offset=$offset", enteredWindow)
            }
        }
    }

    @Test
    fun longCrossfadesWakeBeforeTheirOwnBoundary() {
        assertEquals(100L, playbackPollIntervalMs(false, 49_000, 60_000, 2f, true, 10_000))
        assertEquals(1_000L, playbackPollIntervalMs(false, 45_000, 60_000, 2f, true, 10_000))
    }

    private fun interval(
        position: Long,
        speed: Float = 1f,
        duration: Long = 60_000L,
        fineProgressActive: Boolean = false,
        enabled: Boolean = true,
    ) = playbackPollIntervalMs(fineProgressActive, position, duration, speed, enabled, 1_000L)
}
