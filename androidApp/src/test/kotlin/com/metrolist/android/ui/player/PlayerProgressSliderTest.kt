package com.metrolist.android.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerProgressSliderTest {
    @Test
    fun seekAnimationDurationIsBoundedAndScalesWithDelta() {
        assertEquals(140, seekAnimationDuration(0f))
        assertEquals(182, seekAnimationDuration(0.1f))
        assertEquals(340, seekAnimationDuration(1f))
    }

    @Test
    fun formatsElapsedTimeAsMinutesAndSeconds() {
        assertEquals("0:00", formatTime(0L))
        assertEquals("3:07", formatTime(187_000L))
        assertEquals("62:03", formatTime(3_723_000L))
    }
}
