package com.metrolist.shared.playback.automix

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Result of beat and tempo analysis on a PCM audio segment.
 *
 * @property bpm The estimated tempo in beats per minute (parabolic-interpolated & folded into 70-165 BPM).
 * @property confidence Confidence score in range [0.0, 1.0].
 * @property firstDownbeatOffsetMs Millisecond offset from start of buffer to the first detected downbeat kick.
 */
data class BeatAnalysis(
    val bpm: Float,
    val confidence: Float,
    val firstDownbeatOffsetMs: Long,
)

/**
 * Pure Kotlin beat and tempo tracker with zero native dependencies.
 *
 * Employs:
 * 1. RBJ 2nd-order biquad bandpass filter (60–120 Hz) to isolate kick transients.
 * 2. Energy flux Onset Detection Function (ODF) with half-wave rectification.
 * 3. Lag-normalized autocorrelation across the 60–180 BPM search window.
 * 4. Sub-bin parabolic peak interpolation for sub-BPM resolution.
 * 5. Harmonic tempo folding into canonical DJ tempo window (70.0 - 165.0 BPM).
 * 6. First transient onset peak detection for downbeat alignment.
 */
object PureKotlinBeatTracker {
    const val MIN_BPM = 60f
    const val MAX_BPM = 180f
    const val FOLD_MIN_BPM = 70f
    const val FOLD_MAX_BPM = 165f

    private const val WINDOW_MS = 20
    private const val HOP_MS = 10

    /**
     * Folds BPM into the standard DJ range [70.0, 165.0] handling half-time/double-time.
     */
    fun foldBpm(
        rawBpm: Float,
        minBpm: Float = FOLD_MIN_BPM,
        maxBpm: Float = FOLD_MAX_BPM,
    ): Float {
        if (rawBpm <= 0f) return 0f
        var bpm = rawBpm
        while (bpm > maxBpm) {
            bpm /= 2f
        }
        while (bpm < minBpm) {
            bpm *= 2f
        }
        return (kotlin.math.round(bpm * 10f) / 10f)
    }

    fun analyze(
        pcmMono: ShortArray,
        sampleRate: Int = 11025,
    ): BeatAnalysis {
        // Require at least 2.5 seconds of audio for meaningful autocorrelation.
        if (pcmMono.size < sampleRate * 2.5f) {
            return BeatAnalysis(bpm = 0f, confidence = 0f, firstDownbeatOffsetMs = 0L)
        }

        // 1. Isolate kick/bass transients using a 2nd-order bandpass filter (60-120 Hz).
        val filtered = applyBandpassFilter(pcmMono, sampleRate, fLow = 60.0, fHigh = 120.0)

        // 2. Compute Onset Detection Function (energy flux over sliding frames).
        val windowSize = (sampleRate * WINDOW_MS) / 1000
        val hopSize = (sampleRate * HOP_MS) / 1000
        val numFrames = (filtered.size - windowSize) / hopSize
        if (numFrames <= 0) return BeatAnalysis(0f, 0f, 0L)

        val odf = FloatArray(numFrames)
        var previousEnergy = 0f

        for (i in 0 until numFrames) {
            val start = i * hopSize
            var currentEnergy = 0f
            for (j in 0 until windowSize) {
                val s = filtered[start + j] / 32768.0f
                currentEnergy += s * s
            }
            // Half-wave rectified flux
            val diff = currentEnergy - previousEnergy
            odf[i] = if (diff > 0f) diff else 0f
            previousEnergy = currentEnergy
        }

        // 3. Normalized autocorrelation over BPM range (60 to 180 BPM).
        val odfSampleRate = 1000.0f / HOP_MS
        val minLag = (odfSampleRate * 60f / MAX_BPM).toInt()
        val maxLag = (odfSampleRate * 60f / MIN_BPM).toInt()

        val maxAllowedLag = min(maxLag, odf.size / 2)
        if (minLag >= maxAllowedLag) {
            return BeatAnalysis(0f, 0f, 0L)
        }

        val corrValues = FloatArray(maxAllowedLag - minLag + 1)
        var bestIdx = 0
        var maxCorr = 0f
        var sumCorr = 0f

        for (lag in minLag..maxAllowedLag) {
            var corr = 0.0
            val count = odf.size - lag
            for (n in 0 until count) {
                corr += odf[n] * odf[n + lag]
            }
            val normalizedCorr = (corr / count).toFloat()
            val idx = lag - minLag
            corrValues[idx] = normalizedCorr
            sumCorr += normalizedCorr
            if (normalizedCorr > maxCorr) {
                maxCorr = normalizedCorr
                bestIdx = idx
            }
        }

        val lagCount = corrValues.size
        val avgNoise = if (lagCount > 0) sumCorr / lagCount else 1f
        val peakToAverageRatio = if (avgNoise > 0f) maxCorr / avgNoise else 0f
        val confidence = ((peakToAverageRatio - 1.15f) / 1.0f).coerceIn(0f, 1f)

        // Sub-sample parabolic interpolation around the peak lag
        val bestLagInt = minLag + bestIdx
        var refinedLag = bestLagInt.toDouble()
        if (bestIdx > 0 && bestIdx < corrValues.size - 1) {
            val alpha = corrValues[bestIdx - 1].toDouble()
            val beta = corrValues[bestIdx].toDouble()
            val gamma = corrValues[bestIdx + 1].toDouble()
            val denom = alpha - 2.0 * beta + gamma
            if (denom != 0.0) {
                val delta = (alpha - gamma) / (2.0 * denom)
                if (delta in -0.5..0.5) {
                    refinedLag += delta
                }
            }
        }

        val rawBpm = ((odfSampleRate * 60.0) / refinedLag).toFloat()
        val foldedBpm = foldBpm(rawBpm)

        // 4. Locate first sharp downbeat transient.
        var maxOdf = 0f
        for (v in odf) {
            if (v > maxOdf) maxOdf = v
        }
        val threshold = maxOdf * 0.5f
        var firstBeatIndex = 0
        for (i in odf.indices) {
            if (odf[i] >= threshold && threshold > 0f) {
                firstBeatIndex = i
                break
            }
        }
        val firstDownbeatOffsetMs = (firstBeatIndex * HOP_MS).toLong()

        return BeatAnalysis(
            bpm = foldedBpm,
            confidence = confidence,
            firstDownbeatOffsetMs = firstDownbeatOffsetMs,
        )
    }

    private fun applyBandpassFilter(
        input: ShortArray,
        sampleRate: Int,
        fLow: Double,
        fHigh: Double,
    ): ShortArray {
        // RBJ Biquad Bandpass Filter (constant skirt gain, peak gain = Q)
        val centerFreq = (fLow + fHigh) / 2.0
        val bandwidth = fHigh - fLow
        val q = centerFreq / bandwidth
        val omega = 2.0 * PI * centerFreq / sampleRate
        val alpha = sin(omega) / (2.0 * q)

        val b0 = alpha
        val b1 = 0.0
        val b2 = -alpha
        val a0 = 1.0 + alpha
        val a1 = -2.0 * cos(omega)
        val a2 = 1.0 - alpha

        // Normalize coefficients by a0
        val nb0 = b0 / a0
        val nb1 = b1 / a0
        val nb2 = b2 / a0
        val na1 = a1 / a0
        val na2 = a2 / a0

        val output = ShortArray(input.size)
        var x1 = 0.0
        var x2 = 0.0
        var y1 = 0.0
        var y2 = 0.0

        for (i in input.indices) {
            val x0 = input[i].toDouble()
            val y0 = nb0 * x0 + nb1 * x1 + nb2 * x2 - na1 * y1 - na2 * y2
            output[i] = y0.toInt().coerceIn(-32768, 32767).toShort()
            x2 = x1
            x1 = x0
            y2 = y1
            y1 = y0
        }
        return output
    }
}
