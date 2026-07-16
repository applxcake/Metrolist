package com.metrolist.android.ui.component

import org.junit.Assert.assertEquals
import org.junit.Test

class SleepTimerDialogTest {
    @Test
    fun formatsCountdownWithStableWidthBelowOneHour() {
        assertEquals("00:09", formatSleepTimerRemaining(9_999L))
        assertEquals("07:05", formatSleepTimerRemaining(425_000L))
        assertEquals("59:59", formatSleepTimerRemaining(3_599_999L))
    }

    @Test
    fun formatsCountdownWithHours() {
        assertEquals("1:00:00", formatSleepTimerRemaining(3_600_000L))
        assertEquals("12:34:56", formatSleepTimerRemaining(45_296_000L))
    }
}
