package com.metrolist.shared.ui.components.lyrics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.withPlaybackAnimationFrame
import com.metrolist.shared.utils.MetrolistClock
import kotlin.math.abs
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * A composable that provides a smooth, frame-synced lyrics position based on the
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
fun rememberSmoothLyricsPositionState(
    currentPosition: Long,
    isPlaying: Boolean,
    songId: String? = null,
    frameInterval: Duration = 16.milliseconds,
    playbackSpeed: Float = Settings.shared.playbackSpeed,
    maxPosition: Long = Long.MAX_VALUE,
    isCasting: Boolean = false,
): LongState {
    val boundedMaxPosition = maxPosition.coerceAtLeast(0L)
    val boundedCurrentPosition = currentPosition.coerceIn(0L, boundedMaxPosition)
    val smoothPosition = remember(songId) { mutableLongStateOf(boundedCurrentPosition) }
    var lastSamplePosition by remember(songId) { mutableStateOf(boundedCurrentPosition) }
    var lastSampleTimeMs by remember(songId) { mutableStateOf(MetrolistClock.nowMs()) }
    val currentPlaybackSpeed by rememberUpdatedState(playbackSpeed)

    LaunchedEffect(boundedCurrentPosition, isCasting) {
        val prevSample = lastSamplePosition
        lastSamplePosition = boundedCurrentPosition
        lastSampleTimeMs = MetrolistClock.nowMs()
        if (!isPlaying || isCasting || abs(boundedCurrentPosition - prevSample) > 1000L) {
            smoothPosition.longValue = boundedCurrentPosition
        }
    }

    LaunchedEffect(isPlaying, isCasting, songId, frameInterval, boundedMaxPosition) {
        // Cast samples are authoritative; receivers do not expose their playback rate.
        if (!isPlaying || isCasting) {
            smoothPosition.longValue = lastSamplePosition
            return@LaunchedEffect
        }
        smoothPosition.longValue = lastSamplePosition

        var lastFrameTime = -1L
        var estimate = lastSamplePosition.toDouble()
        var lastCorrectedSampleTimeMs = lastSampleTimeMs
        while (true) {
            withPlaybackAnimationFrame(frameInterval) { frameTime ->
                if (lastFrameTime == -1L) lastFrameTime = frameTime
                estimate = advanceSmoothPlaybackPosition(estimate, frameTime - lastFrameTime, currentPlaybackSpeed, boundedMaxPosition)
                lastFrameTime = frameTime

                if (lastSampleTimeMs != lastCorrectedSampleTimeMs) {
                    lastCorrectedSampleTimeMs = lastSampleTimeMs
                    estimate = correctSmoothEstimate(estimate, lastSamplePosition, boundedMaxPosition)
                }

                smoothPosition.longValue = estimate.toLong()
            }
        }
    }

    return smoothPosition
}

internal fun advanceSmoothPlaybackPosition(
    position: Double,
    elapsedMillis: Long,
    playbackSpeed: Float,
    maxPosition: Long,
): Double =
    (position + elapsedMillis.coerceIn(0L, 500L) * playbackSpeed.coerceAtLeast(0.1f))
        .coerceIn(0.0, maxPosition.coerceAtLeast(0L).toDouble())

internal fun correctSmoothEstimate(
    estimate: Double,
    samplePosition: Long,
    maxPosition: Long,
): Double {
    val error = samplePosition.toDouble() - estimate
    val absError = abs(error)
    val corrected =
        estimate +
            when {
                absError > 150.0 -> error
                absError > 30.0 -> error * 0.85
                else -> error * 0.5
            }
    return corrected.coerceIn(0.0, maxPosition.coerceAtLeast(0L).toDouble())
}
