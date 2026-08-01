package com.metrolist.shared.ui.components.lyrics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.MetrolistClock
import kotlin.math.abs

/**
 * A composable that provides a smooth, frame-synced lyrics position based on the
 * discrete playback samples from the media player.
 */
@Composable
fun rememberSmoothLyricsPosition(
    currentPosition: Long,
    isPlaying: Boolean,
    songId: String? = null,
): Long {
    var smoothPosition by remember { mutableStateOf(currentPosition) }
    var lastSamplePosition by remember { mutableStateOf(currentPosition) }
    var lastSampleTimeMs by remember { mutableStateOf(MetrolistClock.nowMs()) }

    LaunchedEffect(songId) {
        lastSamplePosition = currentPosition
        lastSampleTimeMs = MetrolistClock.nowMs()
        smoothPosition = currentPosition
    }

    LaunchedEffect(currentPosition) {
        val prevSample = lastSamplePosition
        lastSamplePosition = currentPosition
        lastSampleTimeMs = MetrolistClock.nowMs()
        if (!isPlaying || abs(currentPosition - prevSample) > 1000L) {
            smoothPosition = currentPosition
        }
    }

    LaunchedEffect(isPlaying) {
        if (!isPlaying) {
            smoothPosition = lastSamplePosition
            return@LaunchedEffect
        }
        lastSamplePosition = currentPosition
        lastSampleTimeMs = MetrolistClock.nowMs()
        smoothPosition = currentPosition

        var lastFrameTime = -1L
        var estimate = currentPosition.toDouble()
        while (true) {
            withFrameMillis { frameTime ->
                if (lastFrameTime == -1L) lastFrameTime = frameTime
                val dtMs = (frameTime - lastFrameTime).coerceIn(0L, 100L)
                lastFrameTime = frameTime

                estimate += dtMs

                val now = MetrolistClock.nowMs()
                val elapsedSinceSample = (now - lastSampleTimeMs).coerceIn(0L, 2000L)
                val speed = Settings.shared.playbackSpeed.coerceAtLeast(0.1f)
                val extrapolatedReal = (lastSamplePosition + (elapsedSinceSample * speed)).toDouble()

                val error = extrapolatedReal - estimate
                val absError = abs(error)
                estimate +=
                    when {
                        absError > 500.0 -> error
                        absError > 100.0 -> error * 0.4
                        else -> error * 0.15
                    }

                smoothPosition = estimate.toLong()
            }
        }
    }

    return smoothPosition
}
