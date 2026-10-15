package com.metrolist.shared.api.artwork

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CanvasPlaybackWatchdogTest {
    @Test
    fun missingFirstFrameAndFrozenDecoderBothTimeOut() {
        val watchdog = CanvasPlaybackWatchdog()
        assertFalse(watchdog.isStalled(0, 0, true))
        assertFalse(watchdog.isStalled(14_999, 0, true))
        assertTrue(watchdog.isStalled(15_000, 0, true))
        assertFalse(watchdog.isStalled(16_000, 1, true))
        assertFalse(watchdog.isStalled(30_999, 1, true))
        assertTrue(watchdog.isStalled(31_000, 1, true))
    }

    @Test
    fun framesAcrossClipSeeksAndLoopsKeepTheCoverAlive() {
        val watchdog = CanvasPlaybackWatchdog()
        repeat(120) { frame ->
            assertFalse(watchdog.isStalled(frame * 1_000L, frame.toLong(), true))
        }
    }

    @Test
    fun lifecycleResetGrantsTimeForTheFirstFrameEvenWhenPollingWasSuspended() {
        val watchdog = CanvasPlaybackWatchdog()
        assertFalse(watchdog.isStalled(0, 1, true))
        watchdog.reset()
        assertFalse(watchdog.isStalled(60_000, 1, true))
        assertFalse(watchdog.isStalled(74_999, 1, true))
        assertTrue(watchdog.isStalled(75_000, 1, true))
    }

    @Test
    fun pauseOrDetachedSurfaceDoesNotConsumeTheResumeGracePeriod() {
        val watchdog = CanvasPlaybackWatchdog()
        assertFalse(watchdog.isStalled(0, 1, true))
        assertFalse(watchdog.isStalled(14_000, 1, false))
        assertFalse(watchdog.isStalled(60_000, 1, false))
        assertFalse(watchdog.isStalled(61_000, 1, true))
        assertFalse(watchdog.isStalled(75_999, 1, true))
        assertTrue(watchdog.isStalled(76_000, 1, true))
    }
}
