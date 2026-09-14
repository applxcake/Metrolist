package com.metrolist.shared.playback

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.nextDown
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

fun playbackOutputGain(
    requestedVolume: Float,
    sleepTimerGain: Float,
    transitionGain: Float,
): Float = requestedVolume.coerceIn(0f, 1f) * sleepTimerGain.coerceIn(0f, 1f) * transitionGain.coerceIn(0f, 1f)
