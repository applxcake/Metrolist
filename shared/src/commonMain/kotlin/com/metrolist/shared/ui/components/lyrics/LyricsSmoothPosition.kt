package com.metrolist.shared.ui.components.lyrics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.withPlaybackAnimationFrame
import com.metrolist.shared.utils.MetrolistClock
import kotlin.math.abs
import kotlin.time.Duration

/**
 * A composable that provides a smooth, frame-synced lyrics position based on the
 * discrete playback samples from the media player.
 */
@Composable
fun rememberSmoothLyricsPosition(
    currentPosition: Long,
    isPlaying: Boolean,
    songId: String? = null,
): Long = rememberSmoothLyricsPositionState(currentPosition, isPlaying, songId).longValue

@Composable
fun rememberSmoothLyricsPositionState(
    currentPosition: Long,
    isPlaying: Boolean,
    songId: String? = null,
    frameInterval: Duration = Duration.ZERO,
): LongState {
    val smoothPosition = remember(songId) { mutableLongStateOf(currentPosition) }
    var lastSamplePosition by remember(songId) { mutableStateOf(currentPosition) }
    var lastSampleTimeMs by remember(songId) { mutableStateOf(MetrolistClock.nowMs()) }

    LaunchedEffect(currentPosition) {
        val prevSample = lastSamplePosition
        lastSamplePosition = currentPosition
        lastSampleTimeMs = MetrolistClock.nowMs()
        if (!isPlaying || abs(currentPosition - prevSample) > 1000L) {
            smoothPosition.longValue = currentPosition
        }
    }

    LaunchedEffect(isPlaying, songId, frameInterval) {
        if (!isPlaying) {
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
                val dtMs = (frameTime - lastFrameTime).coerceIn(0L, 100L)
                lastFrameTime = frameTime

                val speed = Settings.shared.playbackSpeed.coerceAtLeast(0.1f)
                estimate += dtMs * speed

                if (lastSampleTimeMs != lastCorrectedSampleTimeMs) {
                    lastCorrectedSampleTimeMs = lastSampleTimeMs
                    val error = lastSamplePosition.toDouble() - estimate
                    val absError = abs(error)
                    estimate +=
                        when {
                            absError > 500.0 -> error
                            absError > 100.0 -> error * 0.6
                            else -> error * 0.5
                        }
                }

                smoothPosition.longValue = estimate.toLong()
            }
        }
    }

    return smoothPosition
}
