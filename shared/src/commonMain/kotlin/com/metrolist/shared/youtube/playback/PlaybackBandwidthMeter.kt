package com.metrolist.shared.youtube.playback

import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized

/**
 * Estimates real-time network throughput (in bits per second) using an Exponential Moving Average (EMA).
 */
object PlaybackBandwidthMeter : SynchronizedObject() {
    private const val DEFAULT_BROADBAND_BPS = 20 * 1_000_000L // 20 Mbps default initial estimate on broadband
    private const val DEFAULT_CELLULAR_BPS = 3 * 1_000_000L // 3 Mbps default initial estimate
    private const val MIN_SAMPLE_DURATION_MS = 20L
    private const val MIN_SAMPLE_BYTES = 8 * 1024L // 8 KB

    // EMA weight factor (0.25 = fast adaptation while smoothing momentary network spikes)
    private const val ALPHA = 0.25

    private var currentEstimateBps: Long = DEFAULT_BROADBAND_BPS
    private var sampleCount: Int = 0

    val estimatedBandwidthBps: Long
        get() =
            synchronized(this) {
                if (sampleCount == 0) {
                    val networkState = PlaybackNetworkStateStore.current
                    if (networkState.scope.contains("cell", ignoreCase = true) || !networkState.connected) {
                        DEFAULT_CELLULAR_BPS
                    } else {
                        DEFAULT_BROADBAND_BPS
                    }
                } else {
                    currentEstimateBps
                }
            }

    /**
     * Records a transferred byte payload and its duration in milliseconds.
     */
    fun recordSample(
        bytes: Long,
        durationMs: Long,
    ) {
        if (bytes < MIN_SAMPLE_BYTES || durationMs < MIN_SAMPLE_DURATION_MS) return

        val instantBps = ((bytes * 8.0 * 1000.0) / durationMs).toLong().coerceAtLeast(100_000L)

        synchronized(this) {
            if (sampleCount == 0) {
                currentEstimateBps = instantBps
            } else {
                currentEstimateBps = ((ALPHA * instantBps) + ((1.0 - ALPHA) * currentEstimateBps)).toLong()
            }
            sampleCount++
        }
    }

    /**
     * Overrides or resets the current bandwidth estimate (useful for tests and network resets).
     */
    fun reset(initialEstimateBps: Long? = null) {
        synchronized(this) {
            sampleCount = if (initialEstimateBps != null) 1 else 0
            currentEstimateBps = initialEstimateBps ?: DEFAULT_BROADBAND_BPS
        }
    }
}
