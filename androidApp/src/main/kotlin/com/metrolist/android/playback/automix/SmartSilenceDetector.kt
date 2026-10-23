package com.metrolist.android.playback.automix

import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Audio analysis utility to detect the musical decay/end of an outgoing track
 * and strip trailing room hiss, studio padding, or long fadeouts.
 *
 * Uses RMS energy calculation and dBFS thresholding with a hold timer:
 * - Silence threshold: -35.0 dBFS
 * - Hold duration: 400 ms
 * - Outro window: default 15 seconds remaining
 */
class SmartSilenceDetector(
    val sampleRate: Int = 44100,
    val channelCount: Int = 2,
    val thresholdDbfs: Float = DEFAULT_THRESHOLD_DBFS,
    val holdDurationMs: Long = DEFAULT_HOLD_DURATION_MS,
    val outroWindowMs: Long = DEFAULT_OUTRO_WINDOW_MS,
) {
    companion object {
        const val DEFAULT_THRESHOLD_DBFS = -35.0f
        const val DEFAULT_HOLD_DURATION_MS = 400L
        const val DEFAULT_OUTRO_WINDOW_MS = 15_000L
    }

    var isDecayed: Boolean = false
        private set

    var accumulatedHoldMs: Long = 0L
        private set

    /**
     * Processes an incoming chunk of 16-bit PCM samples.
     *
     * @param pcm Interleaved 16-bit PCM samples.
     * @param count Number of samples to read from the array.
     * @param remainingTrackTimeMs Estimated remaining track duration in milliseconds.
     * @return Current [isDecayed] state.
     */
    fun processChunk(
        pcm: ShortArray,
        count: Int = pcm.size,
        remainingTrackTimeMs: Long = 0L,
    ): Boolean {
        if (count <= 0) return isDecayed

        var sumSq = 0.0
        for (i in 0 until count) {
            val sample = pcm[i] / 32768.0
            sumSq += sample * sample
        }
        val rms = sqrt(sumSq / count)
        val dbfs = 20.0 * log10(max(rms, 1e-5))

        // Calculate the chunk's physical audio duration in milliseconds
        val frames = count.toLong() / channelCount
        val chunkDurationMs = (frames * 1000L) / sampleRate

        val inOutroWindow = remainingTrackTimeMs <= 0L || remainingTrackTimeMs <= outroWindowMs

        if (dbfs <= thresholdDbfs && inOutroWindow) {
            accumulatedHoldMs += chunkDurationMs
            if (accumulatedHoldMs >= holdDurationMs) {
                isDecayed = true
            }
        } else if (dbfs > thresholdDbfs) {
            accumulatedHoldMs = 0L
            isDecayed = false
        }

        return isDecayed
    }

    fun reset() {
        accumulatedHoldMs = 0L
        isDecayed = false
    }
}
