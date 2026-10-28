package com.metrolist.desktop.state.playback

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class SleepTimerDeadlineTest {
    @Test
    fun endOfSongFadeTracksDurationDiscoverySeeksAndPlaybackSpeed() =
        runTest {
            val position = MutableStateFlow(0L)
            val duration = MutableStateFlow(0L)
            val speed = MutableStateFlow(1f)
            var latest: Pair<Long?, Float>? = null
            backgroundScope.launch {
                endOfSongSleepTimerProgress(position, duration, speed).collect { latest = it }
            }
            runCurrent()
            assertEquals(null to 1f, latest)
            duration.value = 120_000L
            runCurrent()
            assertEquals(120_000L to 1f, latest)
            position.value = 90_000L
            runCurrent()
            assertEquals(30_000L to 0.5f, latest)
            speed.value = 2f
            runCurrent()
            assertEquals(15_000L to 0.25f, latest)
            position.value = 0L
            runCurrent()
            assertEquals(60_000L to 1f, latest)
            position.value = 120_000L
            runCurrent()
            assertEquals(0L to 0f, latest)
        }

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
