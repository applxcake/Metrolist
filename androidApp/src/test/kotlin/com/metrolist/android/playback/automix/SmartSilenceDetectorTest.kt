package com.metrolist.android.playback.automix

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow
import kotlin.math.roundToInt

class SmartSilenceDetectorTest {
    private val sampleRate = 44100
    private val channelCount = 2

    private fun generateConstantChunk(
        durationMs: Int,
        dbfs: Double,
    ): ShortArray {
        val totalFrames = (sampleRate * durationMs) / 1000
        val totalSamples = totalFrames * channelCount
        val linearRms = 10.0.pow(dbfs / 20.0)
        val sampleValue = (linearRms * 32768.0).roundToInt().coerceIn(-32768, 32767).toShort()
        return ShortArray(totalSamples) { sampleValue }
    }

    @Test
    fun doesNotTriggerWhenHoldWindowViolated() {
        val detector =
            SmartSilenceDetector(
                sampleRate = sampleRate,
                channelCount = channelCount,
                thresholdDbfs = -35.0f,
                holdDurationMs = 400L,
                outroWindowMs = 15_000L,
            )

        // 1.0 second of full-scale audio (0 dBFS)
        val fullScaleChunk = generateConstantChunk(1000, 0.0)
        detector.processChunk(fullScaleChunk, remainingTrackTimeMs = 5000L)
        assertFalse(detector.isDecayed)
        assertEquals(0L, detector.accumulatedHoldMs)

        // 300 ms of -40 dBFS noise (below threshold, but hold duration < 400ms)
        val quietChunk = generateConstantChunk(300, -40.0)
        detector.processChunk(quietChunk, remainingTrackTimeMs = 4000L)
        assertFalse(detector.isDecayed)
        assertEquals(300L, detector.accumulatedHoldMs)

        // 100 ms of -20 dBFS audio (peaks back above threshold -> resets hold timer)
        val peakChunk = generateConstantChunk(100, -20.0)
        detector.processChunk(peakChunk, remainingTrackTimeMs = 3900L)
        assertFalse(detector.isDecayed)
        assertEquals(0L, detector.accumulatedHoldMs)
    }

    @Test
    fun triggersDecayedAtExactly400Ms() {
        val detector =
            SmartSilenceDetector(
                sampleRate = sampleRate,
                channelCount = channelCount,
                thresholdDbfs = -35.0f,
                holdDurationMs = 400L,
                outroWindowMs = 15_000L,
            )

        // Feed 500 ms in 100 ms chunks of continuous -38 dBFS
        val chunk100ms = generateConstantChunk(100, -38.0)

        // 100 ms
        detector.processChunk(chunk100ms, remainingTrackTimeMs = 5000L)
        assertFalse("Should not be decayed at 100 ms", detector.isDecayed)
        assertEquals(100L, detector.accumulatedHoldMs)

        // 200 ms
        detector.processChunk(chunk100ms, remainingTrackTimeMs = 4900L)
        assertFalse("Should not be decayed at 200 ms", detector.isDecayed)
        assertEquals(200L, detector.accumulatedHoldMs)

        // 300 ms
        detector.processChunk(chunk100ms, remainingTrackTimeMs = 4800L)
        assertFalse("Should not be decayed at 300 ms", detector.isDecayed)
        assertEquals(300L, detector.accumulatedHoldMs)

        // 400 ms: Exactly reaches 400 ms hold threshold
        detector.processChunk(chunk100ms, remainingTrackTimeMs = 4700L)
        assertTrue("Must be decayed at exactly 400 ms", detector.isDecayed)
        assertEquals(400L, detector.accumulatedHoldMs)

        // 500 ms: Remains decayed
        detector.processChunk(chunk100ms, remainingTrackTimeMs = 4600L)
        assertTrue("Must remain decayed at 500 ms", detector.isDecayed)
        assertEquals(500L, detector.accumulatedHoldMs)
    }
}
