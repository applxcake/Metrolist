package com.metrolist.shared.playback

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.nextDown
import kotlin.math.pow
import kotlin.math.sin

fun playbackCrossfadeProgress(
    startPositionMs: Long,
    endPositionMs: Long,
    currentPositionMs: Long,
): Float {
    if (endPositionMs <= startPositionMs) return 1f
    return ((currentPositionMs - startPositionMs).toFloat() / (endPositionMs - startPositionMs)).coerceIn(0f, 1f)
}

fun playbackCrossfadeGains(progress: Float): Pair<Float, Float> {
    if (progress <= 0f) return 1f to 0f
    if (progress >= 1f) return 0f to 1f
    val angle = progress * (PI.toFloat() / 2f)
    return cos(angle).coerceAtLeast(0f) to sin(angle).coerceAtMost(1f.nextDown())
}

fun playbackNormalizationGain(
    loudnessDb: Double?,
    enabled: Boolean,
): Float =
    if (enabled && loudnessDb?.isFinite() == true) {
        10.0.pow(-loudnessDb / 20.0).toFloat()
    } else {
        1f
    }

fun playbackOutputGain(
    requestedVolume: Float,
    sleepTimerGain: Float,
    transitionGain: Float,
    normalizationGain: Float = 1f,
): Float =
    (requestedVolume.coerceIn(0f, 1f) * normalizationGain.coerceAtLeast(0f)).coerceAtMost(1f) *
        sleepTimerGain.coerceIn(0f, 1f) *
        transitionGain.coerceIn(0f, 1f)
