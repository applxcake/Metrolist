package com.metrolist.shared.playback.automix

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PureKotlinBeatTrackerTest {
    @Test
    fun shortAudioReturnsZeroBpmAndConfidence() {
        val shortPcm = ShortArray(11025 * 2) // 2 seconds
        val analysis = PureKotlinBeatTracker.analyze(shortPcm, sampleRate = 11025)
        assertEquals(0f, analysis.bpm)
        assertEquals(0f, analysis.confidence)
        assertEquals(0L, analysis.firstDownbeatOffsetMs)
    }

    @Test
    fun silentAudioReturnsLowConfidence() {
        val silence = ShortArray(11025 * 5)
        val analysis = PureKotlinBeatTracker.analyze(silence, sampleRate = 11025)
        assertTrue(analysis.confidence < 0.2f)
    }

    @Test
    fun detects120BpmRhythmAccurately() {
        val sampleRate = 11025
        val durationSeconds = 6
        val totalSamples = sampleRate * durationSeconds
        val pcm = ShortArray(totalSamples)

        val targetBpm = 120f
        val beatIntervalSamples = (sampleRate * 60f / targetBpm).roundToInt()

        var beatSample = 0
        while (beatSample < totalSamples) {
            val kickDuration = (sampleRate * 0.1).toInt()
            for (i in 0 until kickDuration) {
                val idx = beatSample + i
                if (idx >= totalSamples) break
                val t = i.toDouble() / sampleRate
                val decay = exp(-35.0 * t)
                val freq = 80.0
                val amp = 28000.0 * decay * sin(2.0 * PI * freq * t)
                pcm[idx] = amp.toInt().coerceIn(-32768, 32767).toShort()
            }
            beatSample += beatIntervalSamples
        }

        val analysis = PureKotlinBeatTracker.analyze(pcm, sampleRate = sampleRate)

        assertTrue(
            analysis.bpm in 117f..123f,
            "Expected BPM near 120, but got ${analysis.bpm}",
        )
        assertTrue(
            analysis.confidence > 0.5f,
            "Expected high confidence, but got ${analysis.confidence}",
        )
        assertEquals(0L, analysis.firstDownbeatOffsetMs)
    }

    @Test
    fun detectsFirstDownbeatOffset() {
        val sampleRate = 11025
        val durationSeconds = 5
        val totalSamples = sampleRate * durationSeconds
        val pcm = ShortArray(totalSamples)

        val targetBpm = 100f
        val beatIntervalSamples = (sampleRate * 60f / targetBpm).roundToInt()
        val initialDelaySamples = (sampleRate * 0.5).roundToInt()

        var beatSample = initialDelaySamples
        while (beatSample < totalSamples) {
            val kickDuration = (sampleRate * 0.08).toInt()
            for (i in 0 until kickDuration) {
                val idx = beatSample + i
                if (idx >= totalSamples) break
                val t = i.toDouble() / sampleRate
                val decay = exp(-30.0 * t)
                val amp = 26000.0 * decay * sin(2.0 * PI * 85.0 * t)
                pcm[idx] = amp.toInt().coerceIn(-32768, 32767).toShort()
            }
            beatSample += beatIntervalSamples
        }

        val analysis = PureKotlinBeatTracker.analyze(pcm, sampleRate = sampleRate)

        assertTrue(
            analysis.bpm in 97f..103f,
            "Expected BPM near 100, but got ${analysis.bpm}",
        )
        assertTrue(
            analysis.firstDownbeatOffsetMs in 480L..520L,
            "Expected first downbeat around 500ms, got ${analysis.firstDownbeatOffsetMs}ms",
        )
    }
}
