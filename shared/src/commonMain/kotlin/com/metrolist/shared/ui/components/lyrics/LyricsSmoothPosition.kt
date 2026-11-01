/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.lyrics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.LocalVisualWorkActive
import com.metrolist.shared.ui.components.playbackAnimationDelayMillis
import com.metrolist.shared.ui.components.playbackAnimationOrigin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * A composable that provides a smooth lyrics position based on the
 * discrete playback samples from the media player.
 */
@Composable
fun rememberSmoothLyricsPosition(
    currentPosition: Long,
    isPlaying: Boolean,
    songId: String? = null,
    playbackSpeed: Float = Settings.shared.playbackSpeed,
    maxPosition: Long = Long.MAX_VALUE,
    isCasting: Boolean = false,
): Long =
    rememberSmoothLyricsPositionState(
        currentPosition,
        isPlaying,
        songId,
        playbackSpeed = playbackSpeed,
        maxPosition = maxPosition,
        isCasting = isCasting,
    ).longValue

@Composable
fun rememberSmoothLyricsPosition(
    positionFlow: StateFlow<Long>,
    isPlaying: Boolean,
    songId: String? = null,
    playbackSpeed: Float = Settings.shared.playbackSpeed,
    maxPosition: Long = Long.MAX_VALUE,
    isCasting: Boolean = false,
): Long =
    rememberSmoothLyricsPositionState(
        positionFlow = positionFlow,
        isPlaying = isPlaying,
        songId = songId,
        playbackSpeed = playbackSpeed,
        maxPosition = maxPosition,
        isCasting = isCasting,
    ).longValue

@Composable
fun rememberSmoothLyricsPositionState(
    positionFlow: StateFlow<Long>,
    isPlaying: Boolean,
    songId: String? = null,
    frameInterval: Duration = 16.milliseconds,
    playbackSpeed: Float = Settings.shared.playbackSpeed,
    maxPosition: Long = Long.MAX_VALUE,
    isCasting: Boolean = false,
    enabled: Boolean = true,
): LongState {
    val boundedMaxPosition = maxPosition.coerceAtLeast(0L)
    val smoothPosition =
        remember(songId) {
            mutableLongStateOf(positionFlow.value.coerceIn(0L, boundedMaxPosition))
        }
    val currentPlaybackSpeed by rememberUpdatedState(playbackSpeed)

    val visibility = LocalVisualWorkActive.current
    LaunchedEffect(positionFlow, enabled, isPlaying, isCasting, songId, frameInterval, boundedMaxPosition, visibility) {
        smoothPosition.longValue = positionFlow.value.coerceIn(0L, boundedMaxPosition)
        if (!enabled) {
            positionFlow.collect { sample ->
                smoothPosition.longValue = sample.coerceIn(0L, boundedMaxPosition)
            }
            return@LaunchedEffect
        }
        visibility.collectLatest { shown ->
            val initialPosition = positionFlow.value.coerceIn(0L, boundedMaxPosition)
            smoothPosition.longValue = initialPosition
            if (!shown || !isPlaying || isCasting) {
                positionFlow.collect { sample ->
                    smoothPosition.longValue = sample.coerceIn(0L, boundedMaxPosition)
                }
                return@collectLatest
            }

            var lastSamplePosition = initialPosition
            var lastSampleMark = TimeSource.Monotonic.markNow()
            var sampleUpdated = false
            var estimate = lastSamplePosition.toDouble()
            var lastFrameTime = -1L

            coroutineScope {
                launch {
                    positionFlow.collect { sample ->
                        val bounded = sample.coerceIn(0L, boundedMaxPosition)
                        val prevSample = lastSamplePosition
                        val sampleElapsedMs = lastSampleMark.elapsedNow().inWholeMilliseconds
                        lastSamplePosition = bounded
                        lastSampleMark = TimeSource.Monotonic.markNow()
                        sampleUpdated = true
                        if (isPlaybackPositionDiscontinuity(prevSample, bounded, sampleElapsedMs, currentPlaybackSpeed)) {
                            smoothPosition.longValue = bounded
                            estimate = bounded.toDouble()
                            lastFrameTime = -1L
                        }
                    }
                }
                launch {
                    lyricsPositionTicks(frameInterval).collect { frameTime ->
                        if (lastFrameTime == -1L) lastFrameTime = frameTime
                        val elapsed = frameTime - lastFrameTime
                        lastFrameTime = frameTime

                        val sampleAgeMs = lastSampleMark.elapsedNow().inWholeMilliseconds
                        val sampleNow =
                            advanceSmoothPlaybackPosition(
                                lastSamplePosition.toDouble(),
                                sampleAgeMs,
                                currentPlaybackSpeed,
                                boundedMaxPosition,
                            )
                        // Slow down slightly if the interpolated clock drifted ahead of the player sample
                        // so smoothPosition never jumps backwards during normal forward playback.
                        val speedScale =
                            when {
                                estimate - sampleNow > 80.0 -> 0.25f
                                estimate - sampleNow > 25.0 -> 0.65f
                                else -> 1.0f
                            }

                        val prevEstimate = estimate
                        estimate =
                            advanceSmoothPlaybackPosition(
                                estimate,
                                elapsed,
                                currentPlaybackSpeed * speedScale,
                                boundedMaxPosition,
                            )

                        if (sampleUpdated) {
                            sampleUpdated = false
                            val corrected =
                                correctSmoothEstimate(
                                    estimate,
                                    lastSamplePosition,
                                    boundedMaxPosition,
                                    sampleAgeMs,
                                    currentPlaybackSpeed,
                                )
                            // Keep position monotonic during normal playback unless a real discontinuity occurred.
                            estimate =
                                if (prevEstimate - corrected in 0.0..300.0) {
                                    prevEstimate
                                } else {
                                    corrected
                                }
                        }

                        smoothPosition.longValue = estimate.toLong()
                    }
                }
            }
        }
    }

    return smoothPosition
}

@Composable
fun rememberSmoothLyricsPositionState(
    currentPosition: Long,
    isPlaying: Boolean,
    songId: String? = null,
    frameInterval: Duration = 16.milliseconds,
    playbackSpeed: Float = Settings.shared.playbackSpeed,
    maxPosition: Long = Long.MAX_VALUE,
    isCasting: Boolean = false,
    enabled: Boolean = true,
): LongState {
    val positionFlow = remember(songId) { MutableStateFlow(currentPosition) }
    positionFlow.value = currentPosition
    LaunchedEffect(currentPosition) {
        positionFlow.value = currentPosition
    }
    return rememberSmoothLyricsPositionState(
        positionFlow = positionFlow,
        isPlaying = isPlaying,
        songId = songId,
        frameInterval = frameInterval,
        playbackSpeed = playbackSpeed,
        maxPosition = maxPosition,
        isCasting = isCasting,
        enabled = enabled,
    )
}

// Position sampling must not request display frames when all of its consumers are unchanged.
internal fun lyricsPositionTicks(
    interval: Duration,
    origin: TimeMark = playbackAnimationOrigin,
): Flow<Long> =
    flow {
        val intervalMillis = interval.inWholeMilliseconds.coerceAtLeast(1L)
        while (true) {
            delay(playbackAnimationDelayMillis(origin.elapsedNow().inWholeMilliseconds, intervalMillis))
            emit(origin.elapsedNow().inWholeMilliseconds)
        }
    }

internal fun advanceSmoothPlaybackPosition(
    position: Double,
    elapsedMillis: Long,
    playbackSpeed: Float,
    maxPosition: Long,
): Double =
    (position + elapsedMillis.coerceAtLeast(0L) * playbackSpeed.coerceAtLeast(0.02f))
        .coerceIn(0.0, maxPosition.coerceAtLeast(0L).toDouble())

internal fun correctSmoothEstimate(
    estimate: Double,
    samplePosition: Long,
    maxPosition: Long,
    sampleAgeMillis: Long,
    playbackSpeed: Float,
): Double {
    // Compare both positions at this frame, not the estimate now against the sample's past time.
    val sampleNow = advanceSmoothPlaybackPosition(samplePosition.toDouble(), sampleAgeMillis, playbackSpeed, Long.MAX_VALUE)
    val error = sampleNow - estimate
    val absError = abs(error)
    val corrected =
        estimate +
            when {
                absError > 300.0 -> error
                error < 0.0 -> 0.0
                absError > 150.0 -> error
                absError > 30.0 -> error * 0.85
                else -> error * 0.5
            }
    return corrected.coerceIn(0.0, maxPosition.coerceAtLeast(0L).toDouble())
}

internal fun isPlaybackPositionDiscontinuity(
    previousPositionMs: Long,
    samplePositionMs: Long,
    elapsedSincePreviousSampleMs: Long,
    playbackSpeed: Float,
): Boolean {
    val expectedDeltaMs = elapsedSincePreviousSampleMs.coerceAtLeast(0L).toDouble() * playbackSpeed.coerceAtLeast(0.1f)
    val observedDeltaMs = (samplePositionMs - previousPositionMs).toDouble()
    return samplePositionMs < previousPositionMs || abs(observedDeltaMs - expectedDeltaMs) > 300.0
}
