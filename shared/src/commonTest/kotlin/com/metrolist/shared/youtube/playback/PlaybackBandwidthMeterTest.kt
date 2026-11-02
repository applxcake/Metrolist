package com.metrolist.shared.youtube.playback

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

class PlaybackBandwidthMeterTest {
    @BeforeTest
    fun setUp() {
        PlaybackBandwidthMeter.reset()
    }

    @AfterTest
    fun tearDown() {
        PlaybackBandwidthMeter.reset()
    }

    @Test
    fun recordSampleUpdatesEstimateCorrectly() {
        PlaybackBandwidthMeter.reset()

        // Transfer 1 MB in 500 ms = 2 MB/s = 16 Mbps = 16_000_000 bps
        PlaybackBandwidthMeter.recordSample(1_000_000L, 500L)
        assertEquals(16_000_000L, PlaybackBandwidthMeter.estimatedBandwidthBps)

        // Transfer 500 KB in 1000 ms = 500 KB/s = 4 Mbps = 4_000_000 bps
        // EMA: 0.25 * 4M + 0.75 * 16M = 1M + 12M = 13_000_000 bps
        PlaybackBandwidthMeter.recordSample(500_000L, 1000L)
        val estimated = PlaybackBandwidthMeter.estimatedBandwidthBps
        assertTrue(estimated in 12_900_000L..13_100_000L)
    }

    @Test
    fun recentBandwidthWeightsBytesByTransferTime() {
        PlaybackBandwidthMeter.recordSample(50_000L, 400L)
        assertEquals(null, PlaybackBandwidthMeter.recentBandwidthBps(window = Duration.INFINITE))

        // 10 MB in 1 s, then 50 KB in 1 s: the window averages bytes over transfer time, not per sample.
        PlaybackBandwidthMeter.recordSample(10_000_000L, 1_000L)
        PlaybackBandwidthMeter.recordSample(50_000L, 1_000L)
        assertEquals(10_100_000L * 8_000L / 2_400L, PlaybackBandwidthMeter.recentBandwidthBps(window = Duration.INFINITE))
        assertEquals(null, PlaybackBandwidthMeter.recentBandwidthBps(window = (-1).seconds))
    }

    @Test
    fun smallSamplesAreIgnoredToPreventNoise() {
        PlaybackBandwidthMeter.reset(10_000_000L)

        // Very small sample (< 8KB)
        PlaybackBandwidthMeter.recordSample(1024L, 100L)
        assertEquals(10_000_000L, PlaybackBandwidthMeter.estimatedBandwidthBps)

        // Very short duration (< 20ms)
        PlaybackBandwidthMeter.recordSample(50_000L, 5L)
        assertEquals(10_000_000L, PlaybackBandwidthMeter.estimatedBandwidthBps)
    }
}
