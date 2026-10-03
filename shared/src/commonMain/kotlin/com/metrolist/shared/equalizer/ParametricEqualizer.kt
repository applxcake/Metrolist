/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.equalizer

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Biquad chain from the RBJ Audio EQ Cookbook for interleaved PCM.
 * Not thread-safe: one instance per audio pipeline.
 */
class ParametricEqualizer(
    private val sampleRate: Int,
    private val channelCount: Int,
) {
    private var profile: EqualizerProfile? = null

    // Per filter: b0, b1, b2, a1, a2 (normalized by a0).
    private var coefficients = emptyArray<DoubleArray>()

    // Per filter: x1, x2, y1, y2 for each channel.
    private var state = emptyArray<DoubleArray>()
    private var preampGain = 1.0

    /** Rebuilds filters when [profile] changed; returns false when audio should pass through untouched. */
    fun update(profile: EqualizerProfile?): Boolean {
        if (profile !== this.profile) {
            this.profile = profile
            val bands = profile?.bands.orEmpty().filter { it.enabled && it.frequency < sampleRate / 2.0 }
            coefficients = bands.map(::coefficientsFor).toTypedArray()
            state = Array(bands.size) { DoubleArray(channelCount * 4) }
            preampGain = 10.0.pow((profile?.preamp ?: 0.0) / 20.0)
        }
        return profile != null
    }

    fun process(
        sample: Double,
        channel: Int,
    ): Double {
        var x = sample
        for (i in coefficients.indices) {
            val c = coefficients[i]
            val s = state[i]
            val o = channel * 4
            val y = c[0] * x + c[1] * s[o] + c[2] * s[o + 1] - c[3] * s[o + 2] - c[4] * s[o + 3]
            s[o + 1] = s[o]
            s[o] = x
            s[o + 3] = s[o + 2]
            s[o + 2] = y
            x = y
        }
        return x * preampGain
    }

    /** Processes interleaved 16-bit samples in place. */
    fun processPcm16(
        samples: ShortArray,
        count: Int = samples.size,
    ) {
        for (i in 0 until count) {
            val y = process(samples[i] / 32768.0, i % channelCount) * 32768.0
            samples[i] = y.coerceIn(-32768.0, 32767.0).roundToInt().toShort()
        }
    }

    fun reset() {
        state.forEach { it.fill(0.0) }
    }

    private fun coefficientsFor(band: ParametricEqBand): DoubleArray {
        val a = 10.0.pow(band.gain / 40.0)
        val w = 2.0 * PI * band.frequency / sampleRate
        val cosW = cos(w)
        val alpha = sin(w) / (2.0 * band.q)
        val shelf = 2.0 * sqrt(a) * alpha
        val (b, aCoeffs) =
            when (band.filterType) {
                FilterType.PK -> {
                    doubleArrayOf(1 + alpha * a, -2 * cosW, 1 - alpha * a) to
                        doubleArrayOf(1 + alpha / a, -2 * cosW, 1 - alpha / a)
                }

                FilterType.LSC -> {
                    doubleArrayOf(
                        a * ((a + 1) - (a - 1) * cosW + shelf),
                        2 * a * ((a - 1) - (a + 1) * cosW),
                        a * ((a + 1) - (a - 1) * cosW - shelf),
                    ) to doubleArrayOf((a + 1) + (a - 1) * cosW + shelf, -2 * ((a - 1) + (a + 1) * cosW), (a + 1) + (a - 1) * cosW - shelf)
                }

                FilterType.HSC -> {
                    doubleArrayOf(
                        a * ((a + 1) + (a - 1) * cosW + shelf),
                        -2 * a * ((a - 1) + (a + 1) * cosW),
                        a * ((a + 1) + (a - 1) * cosW - shelf),
                    ) to doubleArrayOf((a + 1) - (a - 1) * cosW + shelf, 2 * ((a - 1) - (a + 1) * cosW), (a + 1) - (a - 1) * cosW - shelf)
                }

                FilterType.LPQ -> {
                    doubleArrayOf((1 - cosW) / 2, 1 - cosW, (1 - cosW) / 2) to doubleArrayOf(1 + alpha, -2 * cosW, 1 - alpha)
                }

                FilterType.HPQ -> {
                    doubleArrayOf((1 + cosW) / 2, -(1 + cosW), (1 + cosW) / 2) to doubleArrayOf(1 + alpha, -2 * cosW, 1 - alpha)
                }
            }
        val a0 = aCoeffs[0]
        return doubleArrayOf(b[0] / a0, b[1] / a0, b[2] / a0, aCoeffs[1] / a0, aCoeffs[2] / a0)
    }
}
