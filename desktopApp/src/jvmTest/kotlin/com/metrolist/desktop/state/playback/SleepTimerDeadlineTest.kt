package com.metrolist.desktop.state.playback

import kotlin.test.Test
import kotlin.test.assertEquals

class SleepTimerDeadlineTest {
    @Test
    fun schedulerStallsAndSuspendConsumeTheElapsedTime() {
        var now = 10_000L
        val timer = SleepTimerDeadline(60_000) { now }
        now += 825
        assertEquals(59_175L, timer.remainingMs())
        now += 600_000
        assertEquals(0L, timer.remainingMs())
    }

    @Test
    fun wallClockCorrectionsShiftTheRemainingTime() {
        var now = 100_000L
        val timer = SleepTimerDeadline(60_000) { now }
        now -= 10_000
        assertEquals(70_000L, timer.remainingMs())
        now += 80_000
        assertEquals(0L, timer.remainingMs())
    }
}
