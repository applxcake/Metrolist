package com.metrolist.shared.playback

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaybackProgressWatchdogTest {
    @Test
    fun reportsPlaybackThatStopsAdvancing() {
        val watchdog = PlaybackProgressWatchdog(timeoutMs = 12_000L)

        assertFalse(watchdog.observe(1L, 10_000L, 180_000L, isPlaying = true, nowMs = 1_000L))
        assertFalse(watchdog.observe(1L, 10_000L, 180_000L, isPlaying = true, nowMs = 12_999L))
        assertTrue(watchdog.observe(1L, 10_000L, 180_000L, isPlaying = true, nowMs = 13_000L))
        assertFalse(watchdog.observe(1L, 10_000L, 180_000L, isPlaying = true, nowMs = 30_000L))
    }

    @Test
    fun resetsForProgressPauseTrackChangeAndNaturalEnd() {
        val watchdog = PlaybackProgressWatchdog(timeoutMs = 12_000L)

        assertFalse(watchdog.observe(1L, 10_000L, 180_000L, isPlaying = true, nowMs = 1_000L))
        assertFalse(watchdog.observe(1L, 11_000L, 180_000L, isPlaying = true, nowMs = 13_000L))
        assertFalse(watchdog.observe(1L, 11_000L, 180_000L, isPlaying = false, nowMs = 30_000L))
        assertFalse(watchdog.observe(2L, 11_000L, 180_000L, isPlaying = true, nowMs = 50_000L))
        assertFalse(watchdog.observe(2L, 179_000L, 180_000L, isPlaying = true, nowMs = 70_000L))
        assertFalse(watchdog.observe(2L, 179_000L, 180_000L, isPlaying = true, nowMs = 100_000L))
    }
}
