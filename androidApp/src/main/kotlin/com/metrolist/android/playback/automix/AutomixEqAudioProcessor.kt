package com.metrolist.android.playback.automix

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real-time frequency-shaping and filter sweep audio processor for 16-bit PCM audio.
 *
 * Implements:
 * 1. 2nd-order Butterworth Low-Pass Filter (Robert Bristow-Johnson, Q = 0.7071)
 * 2. "Watery / Submerged" preset (fc = 300 Hz, volume = 0.7x)
 * 3. Dynamic LPF cutoff sweep with zero-click block interpolation
 * 4. Low-shelf bass kill at 250 Hz with -24.0 dB attenuation
 *
 * Pre-allocates all delay lines on configuration for zero GC allocations during playback.
 */
@OptIn(UnstableApi::class)
class AutomixEqAudioProcessor : BaseAudioProcessor() {
    var sampleRate: Int = 44100
        private set
    var channelCount: Int = 2
        private set

    // LPF state
    @Volatile
    var isFilterActive: Boolean = false
        private set

    @Volatile
    var currentCutoffHz: Float = 20000f
        private set

    @Volatile
    var currentGain: Float = 1.0f
        private set

    // Bass kill state
    @Volatile
    var bassKillEnabled: Boolean = false
        private set

    // Sweeper state
    @Volatile
    var sweepActive: Boolean = false
        private set

    private var sweepFromHz: Float = 20000f
    private var sweepToHz: Float = 300f
    private var sweepTargetGain: Float = 0.7f
    private var sweepDurationMs: Long = 1000L
    private var sweepElapsedSamples: Long = 0L

    // LPF Biquad Coefficients (normalized)
    private var nb0 = 1.0
    private var nb1 = 0.0
    private var nb2 = 0.0
    private var na1 = 0.0
    private var na2 = 0.0

    // Bass Kill Biquad Coefficients (normalized)
    private var nbb0 = 1.0
    private var nbb1 = 0.0
    private var nbb2 = 0.0
    private var nba1 = 0.0
    private var nba2 = 0.0

    // Delay lines for LPF (x1, x2, y1, y2 per channel)
    private var x1 = DoubleArray(0)
    private var x2 = DoubleArray(0)
    private var y1 = DoubleArray(0)
    private var y2 = DoubleArray(0)

    // Delay lines for Bass Kill
    private var bx1 = DoubleArray(0)
    private var bx2 = DoubleArray(0)
    private var by1 = DoubleArray(0)
    private var by2 = DoubleArray(0)

    /**
     * Applies the "Watery / Submerged" preset (fc = 300 Hz, volume = 0.7x).
     */
    fun applyWateryFilter(
        cutoffHz: Float = 300f,
        volume: Float = 0.7f,
    ) {
        synchronized(this) {
            sweepActive = false
            currentCutoffHz = cutoffHz
            currentGain = volume
            isFilterActive = true
            recomputeLpf(cutoffHz)
        }
    }

    /**
     * Starts an automated low-pass filter sweep with exponential frequency interpolation.
     */
    fun startLpfSweep(
        fromHz: Float = 20000f,
        toHz: Float = 300f,
        targetGain: Float = 0.7f,
        durationMs: Long = 2000L,
    ) {
        synchronized(this) {
            sweepFromHz = fromHz
            sweepToHz = toHz
            sweepTargetGain = targetGain
            sweepDurationMs = durationMs
            sweepElapsedSamples = 0L
            sweepActive = true
            isFilterActive = true
            currentCutoffHz = fromHz
            currentGain = 1.0f
            recomputeLpf(fromHz)
        }
    }

    /**
     * Toggles the 250 Hz -24 dB low-shelf bass kill filter.
     */
    fun setBassKill(enabled: Boolean) {
        synchronized(this) {
            bassKillEnabled = enabled
            if (enabled) {
                recomputeBassKill()
            }
        }
    }

    /**
     * Bypasses all active filters and resets internal delay lines.
     */
    fun setBypass() {
        synchronized(this) {
            isFilterActive = false
            sweepActive = false
            bassKillEnabled = false
            currentCutoffHz = 20000f
            currentGain = 1.0f
            resetFilterState()
        }
    }

    fun resetFilter() {
        setBypass()
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount

        synchronized(this) {
            x1 = DoubleArray(channelCount)
            x2 = DoubleArray(channelCount)
            y1 = DoubleArray(channelCount)
            y2 = DoubleArray(channelCount)

            bx1 = DoubleArray(channelCount)
            bx2 = DoubleArray(channelCount)
            by1 = DoubleArray(channelCount)
            by2 = DoubleArray(channelCount)

            recomputeLpf(currentCutoffHz)
            recomputeBassKill()
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining).order(ByteOrder.nativeOrder())
        val input = inputBuffer.order(ByteOrder.nativeOrder())

        val localFilterActive: Boolean
        val localBassKillActive: Boolean
        val localGain: Float

        synchronized(this) {
            val shortCount = remaining / 2
            val frames = shortCount / channelCount

            if (sweepActive && sampleRate > 0) {
                val elapsedMs = (sweepElapsedSamples * 1000.0) / sampleRate
                val progress =
                    if (sweepDurationMs > 0L) {
                        (elapsedMs / sweepDurationMs).coerceIn(0.0, 1.0)
                    } else {
                        1.0
                    }

                // Exponential interpolation for frequency
                val startF = sweepFromHz.toDouble().coerceAtLeast(20.0)
                val targetF = sweepToHz.toDouble().coerceAtLeast(20.0)
                val fRatio = targetF / startF
                val currentF = (startF * fRatio.pow(progress)).toFloat()
                currentCutoffHz = currentF

                // Linear interpolation for volume gain
                currentGain = (1.0 + progress * (sweepTargetGain - 1.0)).toFloat()
                recomputeLpf(currentF)

                sweepElapsedSamples += frames
                if (progress >= 1.0) {
                    sweepActive = false
                }
            }

            localFilterActive = isFilterActive && currentCutoffHz < (sampleRate * 0.49f)
            localBassKillActive = bassKillEnabled
            localGain = currentGain

            if (!localFilterActive && !localBassKillActive && localGain >= 0.999f) {
                outputBuffer.put(input)
                outputBuffer.flip()
                return
            }

            // In-place sample processing
            val b0 = nb0
            val b1 = nb1
            val b2 = nb2
            val a1 = na1
            val a2 = na2
            val bb0 = nbb0
            val bb1 = nbb1
            val bb2 = nbb2
            val ba1 = nba1
            val ba2 = nba2

            if (channelCount == 2) {
                for (i in 0 until frames) {
                    var left = input.short.toDouble()
                    var right = input.short.toDouble()

                    if (localFilterActive) {
                        val lOut = b0 * left + b1 * x1[0] + b2 * x2[0] - a1 * y1[0] - a2 * y2[0]
                        x2[0] = x1[0]
                        x1[0] = left
                        y2[0] = y1[0]
                        y1[0] = lOut
                        left = lOut * localGain

                        val rOut = b0 * right + b1 * x1[1] + b2 * x2[1] - a1 * y1[1] - a2 * y2[1]
                        x2[1] = x1[1]
                        x1[1] = right
                        y2[1] = y1[1]
                        y1[1] = rOut
                        right = rOut * localGain
                    } else if (localGain != 1.0f) {
                        left *= localGain
                        right *= localGain
                    }

                    if (localBassKillActive) {
                        val lOut = bb0 * left + bb1 * bx1[0] + bb2 * bx2[0] - ba1 * by1[0] - ba2 * by2[0]
                        bx2[0] = bx1[0]
                        bx1[0] = left
                        by2[0] = by1[0]
                        by1[0] = lOut
                        left = lOut

                        val rOut = bb0 * right + bb1 * bx1[1] + bb2 * bx2[1] - ba1 * by1[1] - ba2 * by2[1]
                        bx2[1] = bx1[1]
                        bx1[1] = right
                        by2[1] = by1[1]
                        by1[1] = rOut
                        right = rOut
                    }

                    outputBuffer.putShort(left.toInt().coerceIn(-32768, 32767).toShort())
                    outputBuffer.putShort(right.toInt().coerceIn(-32768, 32767).toShort())
                }
            } else {
                for (i in 0 until frames) {
                    for (c in 0 until channelCount) {
                        var s = input.short.toDouble()
                        if (localFilterActive) {
                            val out = b0 * s + b1 * x1[c] + b2 * x2[c] - a1 * y1[c] - a2 * y2[c]
                            x2[c] = x1[c]
                            x1[c] = s
                            y2[c] = y1[c]
                            y1[c] = out
                            s = out * localGain
                        } else if (localGain != 1.0f) {
                            s *= localGain
                        }

                        if (localBassKillActive) {
                            val out = bb0 * s + bb1 * bx1[c] + bb2 * bx2[c] - ba1 * by1[c] - ba2 * by2[c]
                            bx2[c] = bx1[c]
                            bx1[c] = s
                            by2[c] = by1[c]
                            by1[c] = out
                            s = out
                        }
                        outputBuffer.putShort(s.toInt().coerceIn(-32768, 32767).toShort())
                    }
                }
            }
        }
        outputBuffer.flip()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        synchronized(this) {
            resetFilterState()
        }
    }

    override fun onReset() {
        setBypass()
    }

    private fun resetFilterState() {
        x1.fill(0.0)
        x2.fill(0.0)
        y1.fill(0.0)
        y2.fill(0.0)
        bx1.fill(0.0)
        bx2.fill(0.0)
        by1.fill(0.0)
        by2.fill(0.0)
    }

    private fun recomputeLpf(cutoffHz: Float) {
        if (sampleRate <= 0) return
        val sr = sampleRate.toDouble()
        val nyquist = sr * 0.5
        val fc = cutoffHz.toDouble().coerceIn(20.0, nyquist * 0.95)

        // 2nd-order Butterworth LPF (Q = 1/sqrt(2) approx 0.70710678)
        val w0 = 2.0 * PI * fc / sr
        val cosw0 = cos(w0)
        val sinw0 = sin(w0)
        val alpha = sinw0 / (2.0 * 0.7071067811865475)

        val b0 = (1.0 - cosw0) / 2.0
        val b1 = 1.0 - cosw0
        val b2 = (1.0 - cosw0) / 2.0
        val a0 = 1.0 + alpha
        val a1 = -2.0 * cosw0
        val a2 = 1.0 - alpha

        nb0 = b0 / a0
        nb1 = b1 / a0
        nb2 = b2 / a0
        na1 = a1 / a0
        na2 = a2 / a0
    }

    private fun recomputeBassKill() {
        if (sampleRate <= 0) return
        val sr = sampleRate.toDouble()
        // Low-shelf at 250 Hz with -24.0 dB gain, S = 1.0
        val gainDb = -24.0
        val fc = 250.0
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * fc / sr
        val cosw0 = cos(w0)
        val sinw0 = sin(w0)
        val alpha = sinw0 / 2.0 * sqrt(2.0)
        val shelf = 2.0 * sqrt(a) * alpha

        val b0 = a * ((a + 1.0) - (a - 1.0) * cosw0 + shelf)
        val b1 = 2.0 * a * ((a - 1.0) - (a + 1.0) * cosw0)
        val b2 = a * ((a + 1.0) - (a - 1.0) * cosw0 - shelf)
        val a0 = (a + 1.0) + (a - 1.0) * cosw0 + shelf
        val a1 = -2.0 * ((a - 1.0) + (a + 1.0) * cosw0)
        val a2 = (a + 1.0) + (a - 1.0) * cosw0 - shelf

        nbb0 = b0 / a0
        nbb1 = b1 / a0
        nbb2 = b2 / a0
        nba1 = a1 / a0
        nba2 = a2 / a0
    }
}
