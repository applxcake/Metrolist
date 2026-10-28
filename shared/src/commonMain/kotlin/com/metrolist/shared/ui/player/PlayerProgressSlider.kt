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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cd_playback_position
import com.metrolist.shared.generated.resources.playback_position_time
import com.metrolist.shared.ui.components.sliders.PlaybackProgressSlider
import com.metrolist.shared.ui.components.sliders.collectPlaybackDisplayState
import com.metrolist.shared.ui.components.sliders.progressAtPixel
import com.metrolist.shared.ui.haptics.HapticType
import com.metrolist.shared.ui.haptics.rememberHapticManager
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.utils.formatDuration
import com.metrolist.shared.viewmodels.PlayerViewModel
import org.jetbrains.compose.resources.stringResource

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
    var trackWidthPx by remember { mutableIntStateOf(0) }
    val progressWidthPx = trackWidthPx
    val progress =
        key(songId) {
            viewModel.currentPosition.collectPlaybackDisplayState(positionActive) { position ->
                progressAtPixel(if (duration > 0L) position.toFloat() / duration else 0f, progressWidthPx)
            }
        }
    val currentSecond by key(songId) {
        viewModel.currentPosition.collectPlaybackDisplayState(positionActive) { it.coerceAtLeast(0L) / 1_000L }
    }
    val isPlaybackLoading by viewModel.isPlaybackLoading.collectWhilePlayerActive(positionActive)
    val bufferedProgress by viewModel.bufferedProgress.collectPlaybackDisplayState(positionActive) {
        progressAtPixel(it, progressWidthPx)
    }
    var sliderValue by remember(songId) { mutableFloatStateOf(0f) }
    var isDraggingSlider by remember(songId) { mutableStateOf(false) }
    val hapticManager = rememberHapticManager()
    val displayedSecond = if (isDraggingSlider) (sliderValue * duration).toLong() / 1_000L else currentSecond
    val elapsedText = remember(displayedSecond) { formatDuration(displayedSecond * 1_000L) }
    val durationText = remember(duration) { formatDuration(duration) }
    val positionLabel = stringResource(Res.string.cd_playback_position)
    val timeDescription = stringResource(Res.string.playback_position_time, elapsedText, durationText)

    key(songId) {
        PlaybackProgressSlider(
            modifier =
                Modifier
                    .onSizeChanged { trackWidthPx = it.width }
                    .semantics {
                        contentDescription = positionLabel
                        stateDescription = timeDescription
                    },
            // Only seed in composition; subsequent samples update SliderState through the provider.
            value = remember { progress.value },
            valueProvider = { if (isDraggingSlider) sliderValue else progress.value },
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
