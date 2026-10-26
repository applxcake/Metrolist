/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.metrolist.shared.playback.interpolatePlaybackPosition
import com.metrolist.shared.ui.components.sliders.PlaybackProgressSlider
import com.metrolist.shared.ui.haptics.HapticType
import com.metrolist.shared.ui.haptics.rememberHapticManager
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.utils.formatDuration
import com.metrolist.shared.viewmodels.PlayerViewModel

@Composable
internal fun PlayerProgressSlider(
    viewModel: PlayerViewModel,
    duration: Long,
    isPlaying: Boolean,
    textBackgroundColor: Color,
    canSeek: Boolean,
    isCasting: Boolean,
    songId: String? = null,
    showTimers: Boolean = true,
    progressColor: Color? = null,
) {
    val active = LocalPlayerContentActive.current
    val positionActive = LocalPlayerPositionActive.current
    val currentPosition by key(songId) { viewModel.currentPosition.collectWhilePlayerActive(positionActive) }
    val playbackSpeed by viewModel.playbackSpeed.collectWhilePlayerActive(positionActive)
    val interpolationSpeed = if (isCasting) 1f else playbackSpeed
    val isPlaybackLoading by viewModel.isPlaybackLoading.collectWhilePlayerActive(positionActive)
    val isProgressAnimating = active && isPlaying && !isPlaybackLoading
    val latestPosition by rememberUpdatedState(currentPosition)
    val latestSpeed by rememberUpdatedState(interpolationSpeed)
    val latestDuration by rememberUpdatedState(duration)
    val displayedPosition by
        produceState(
            currentPosition,
            songId,
            duration,
            interpolationSpeed,
            isProgressAnimating,
            currentPosition.takeUnless { isProgressAnimating },
        ) {
            value = currentPosition
            if (isProgressAnimating) {
                var sampledPosition = currentPosition
                var sampleFrameNanos = 0L
                while (true) {
                    withFrameNanos { frameNanos ->
                        val newSample = latestPosition
                        if (newSample != sampledPosition || sampleFrameNanos == 0L) {
                            sampledPosition = newSample
                            sampleFrameNanos = frameNanos
                        }
                        value =
                            interpolatePlaybackPosition(
                                sampledPositionMs = sampledPosition,
                                elapsedRealtimeMs = (frameNanos - sampleFrameNanos) / 1_000_000L,
                                playbackSpeed = latestSpeed,
                                durationMs = latestDuration,
                            )
                    }
                }
            }
        }
    val progress =
        if (duration > 0L) {
            (displayedPosition.toFloat() / duration).coerceIn(0f, 1f)
        } else {
            0f
        }
    val bufferedProgress by viewModel.bufferedProgress.collectWhilePlayerActive(positionActive)
    var sliderValue by remember(songId) { mutableFloatStateOf(0f) }
    var isDraggingSlider by remember(songId) { mutableStateOf(false) }
    val hapticManager = rememberHapticManager()
    val sliderDisplayValue = if (isDraggingSlider) sliderValue else progress

    key(songId) {
        PlaybackProgressSlider(
            value = sliderDisplayValue,
            onValueChange = { newValue ->
                if (canSeek) {
                    isDraggingSlider = true
                    sliderValue = newValue
                }
            },
            onValueChangeFinished = {
                if (canSeek) {
                    Logger.d("Haptics", "Trigger PlayerScreen slider release value=$sliderValue")
                    hapticManager.performHapticFeedback(HapticType.SELECTION)
                    viewModel.seekTo(sliderValue)
                    isDraggingSlider = false
                }
            },
            enabled = canSeek,
            isPlaying = isPlaying && !isPlaybackLoading,
            bufferedFraction = bufferedProgress,
            animate = active,
            colors =
                progressColor?.let { color ->
                    val inactive = color.copy(alpha = color.alpha * (77f / 255f))
                    SliderDefaults.colors(
                        thumbColor = color,
                        activeTrackColor = color,
                        inactiveTrackColor = inactive,
                        disabledThumbColor = color,
                        disabledActiveTrackColor = color,
                        disabledInactiveTrackColor = inactive,
                    )
                } ?: SliderDefaults.colors(),
        )
    }

    if (showTimers) {
        val displayedSecond = (sliderDisplayValue * duration).toLong() / 1_000L
        val elapsedText = remember(displayedSecond) { formatDuration(displayedSecond * 1_000L) }
        val durationText = remember(duration) { formatDuration(duration) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = elapsedText,
                style = MaterialTheme.typography.labelMedium,
                color = textBackgroundColor,
            )
            Text(
                text = durationText,
                style = MaterialTheme.typography.labelMedium,
                color = textBackgroundColor,
            )
        }
    }
}
