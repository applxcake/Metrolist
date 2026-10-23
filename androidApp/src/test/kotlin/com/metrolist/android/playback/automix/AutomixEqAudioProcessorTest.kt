package com.metrolist.android.playback.automix

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

class AutomixEqAudioProcessorTest {
    private val sampleRate = 44100
    private val channelCount = 2

    @Test
    fun wateryFilterAttenuatesTrebleAndPreservesBass() {
        val processor = AutomixEqAudioProcessor()
        val format = AudioProcessor.AudioFormat(sampleRate, channelCount, C.ENCODING_PCM_16BIT)
        processor.configure(format)
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        processor.applyWateryFilter(cutoffHz = 300f, volume = 0.7f)

        // 1 second of audio (44100 frames, 88200 samples)
        val durationFrames = 44100
        val inputBuffer = ByteBuffer.allocateDirect(durationFrames * channelCount * 2).order(ByteOrder.nativeOrder())

        val amp100 = 12000.0
        val amp2000 = 12000.0

        for (i in 0 until durationFrames) {
            val t = i.toDouble() / sampleRate
            val s100 = amp100 * sin(2.0 * PI * 100.0 * t)
            val s2000 = amp2000 * sin(2.0 * PI * 2000.0 * t)
            val sample = (s100 + s2000).toInt().coerceIn(-32768, 32767).toShort()
            inputBuffer.putShort(sample) // Left
            inputBuffer.putShort(sample) // Right
        }
        inputBuffer.flip()

        processor.queueInput(inputBuffer)
        val output = processor.output
        assertEquals(durationFrames * channelCount * 2, output.remaining())

        // Read output left channel
        val outSamples = DoubleArray(durationFrames)
        for (i in 0 until durationFrames) {
            val left = output.short.toDouble()
            output.short // skip right
            outSamples[i] = left
        }

        // Measure frequency components over steady state (skip first 100ms settling time)
        val startFrame = 4410
        val endFrame = durationFrames
        val nFrames = endFrame - startFrame

        var c100 = 0.0
        var s100 = 0.0
        var c2000 = 0.0
        var s2000 = 0.0

        for (i in startFrame until endFrame) {
            val t = i.toDouble() / sampleRate
            val y = outSamples[i]
            c100 += y * cos(2.0 * PI * 100.0 * t)
            s100 += y * sin(2.0 * PI * 100.0 * t)
            c2000 += y * cos(2.0 * PI * 2000.0 * t)
            s2000 += y * sin(2.0 * PI * 2000.0 * t)
        }

        val outAmp100 = (2.0 / nFrames) * sqrt(c100 * c100 + s100 * s100)
        val outAmp2000 = (2.0 / nFrames) * sqrt(c2000 * c2000 + s2000 * s2000)

        // Attenuation for 2000 Hz: 20 * log10(outAmp2000 / amp2000)
        val atten2000Db = 20.0 * log10(outAmp2000 / amp2000)
        assertTrue(
            "Expected 2000 Hz component attenuated by >= 21 dBFS (attenDb = $atten2000Db)",
            atten2000Db <= -21.0,
        )

        // 100 Hz component passes through within 3.5 dB of unity
        val diff100Db = abs(20.0 * log10(outAmp100 / amp100))
        assertTrue(
            "Expected 100 Hz fundamental within 3.5 dB of unity (diff100Db = $diff100Db dB)",
            diff100Db <= 3.5,
        )
    }

    @Test
    fun sweepAcross1000MsHasZeroDiscontinuities() {
        val processor = AutomixEqAudioProcessor()
        val format = AudioProcessor.AudioFormat(sampleRate, channelCount, C.ENCODING_PCM_16BIT)
        processor.configure(format)
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)

        processor.startLpfSweep(fromHz = 20000f, toHz = 300f, targetGain = 0.7f, durationMs = 1000L)

        // Feed 1000 ms in 20 ms blocks (50 blocks)
        val blockMs = 20
        val blockFrames = (sampleRate * blockMs) / 1000
        val numBlocks = 50

        // Discontinuity threshold: > 30 dBFS jump relative to full scale (32768 * 10^(-30/20) ≈ 1036)
        val maxAllowedSampleJump = (32768.0 * 10.0.pow(-30.0 / 20.0)).toInt()

        var previousSample = 0
        var isFirstSample = true

        // Feed a smooth 100 Hz sine wave through the sweep
        var frameIndex = 0
        for (b in 0 until numBlocks) {
            val buf = ByteBuffer.allocateDirect(blockFrames * channelCount * 2).order(ByteOrder.nativeOrder())
            for (f in 0 until blockFrames) {
                val t = frameIndex.toDouble() / sampleRate
                val s = (15000.0 * sin(2.0 * PI * 100.0 * t)).toInt().toShort()
                buf.putShort(s)
                buf.putShort(s)
                frameIndex++
            }
            buf.flip()

            processor.queueInput(buf)
            val out = processor.output
            while (out.remaining() >= 4) {
                val left = out.short.toInt()
                out.short // skip right
                if (!isFirstSample) {
                    val jump = abs(left - previousSample)
                    assertTrue(
                        "Observed discontinuity jump of $jump > $maxAllowedSampleJump (-30 dBFS threshold)",
                        jump <= maxAllowedSampleJump,
                    )
                } else {
                    isFirstSample = false
                }
                previousSample = left
            }
        }
    }
}
