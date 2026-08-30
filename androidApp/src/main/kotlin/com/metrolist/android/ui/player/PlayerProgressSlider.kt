/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.player

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import com.metrolist.android.viewmodels.PlayerViewModel
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.ui.components.sliders.PlayerSliderTrack
import com.metrolist.shared.ui.components.sliders.SquigglySlider
import com.metrolist.shared.ui.components.sliders.WavySlider
import timber.log.Timber

@Composable
internal fun PlayerProgressSlider(
    viewModel: PlayerViewModel,
    duration: Long,
    isPlaying: Boolean,
    textBackgroundColor: Color,
    reduceVisualEffects: Boolean,
    canSeek: Boolean,
    showTimers: Boolean = true,
) {
    val progress by viewModel.progress.collectAsState()
    val bufferedProgress by viewModel.bufferedProgress.collectAsState()
    var sliderValue by remember { mutableFloatStateOf(0f) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    val hapticManager = rememberHapticManager()
    val sliderDisplayValue = if (isDraggingSlider) sliderValue else progress

    val requestedSliderStyle = Settings.shared.sliderStyle
    val sliderStyle =
        if (reduceVisualEffects) {
            when (requestedSliderStyle) {
                SliderStyle.WAVY, SliderStyle.LINEAR_WAVY, SliderStyle.SQUIGGLY -> SliderStyle.SLIM
                else -> requestedSliderStyle
            }
        } else {
            requestedSliderStyle
        }
    val sliderColors =
        SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f),
        )
    val trackThickness =
        Settings.shared.sliderTrackThicknessDp
            .coerceIn(2f, 10f)
            .dp
    val onValueChange: (Float) -> Unit = { newValue ->
        if (canSeek) {
            if (!isDraggingSlider) isDraggingSlider = true
            sliderValue = newValue
        }
    }
    val onValueChangeFinished = {
        if (canSeek) {
            Timber.tag("Haptics").d("Trigger PlayerScreen slider release value=%s", sliderValue)
            hapticManager.performHapticFeedback(HapticType.SELECTION)
            viewModel.seekTo(sliderValue)
            isDraggingSlider = false
        }
    }

    when (sliderStyle) {
        SliderStyle.LINEAR, SliderStyle.SLIM -> {
            Slider(
                value = sliderDisplayValue,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                enabled = canSeek,
                modifier = Modifier.fillMaxWidth(),
                colors = sliderColors,
                thumb = { Spacer(modifier = Modifier.size(0.dp)) },
                track = { sliderState ->
                    PlayerSliderTrack(
                        sliderState = sliderState,
                        colors = sliderColors,
                        trackHeight = trackThickness,
                        bufferedFraction = bufferedProgress,
                    )
                },
            )
        }

        SliderStyle.WAVY, SliderStyle.LINEAR_WAVY -> {
            WavySlider(
                value = sliderDisplayValue,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                enabled = canSeek,
                colors = sliderColors,
                modifier = Modifier.fillMaxWidth(),
                isPlaying = isPlaying,
                strokeWidth = trackThickness,
                bufferedFraction = bufferedProgress,
            )
        }

        SliderStyle.SQUIGGLY -> {
            SquigglySlider(
                value = sliderDisplayValue,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                enabled = canSeek,
                isPlaying = isPlaying,
                strokeWidth = trackThickness,
                colors = sliderColors,
                bufferedFraction = bufferedProgress,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        SliderStyle.DEFAULT -> {
            val defaultSliderColors =
                SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = MaterialTheme.colorScheme.primary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            Slider(
                value = sliderDisplayValue,
                onValueChange = onValueChange,
                onValueChangeFinished = onValueChangeFinished,
                enabled = canSeek,
                modifier = Modifier.fillMaxWidth(),
                colors = defaultSliderColors,
                track = { sliderState ->
                    PlayerSliderTrack(
                        sliderState = sliderState,
                        colors = defaultSliderColors,
                        trackHeight = trackThickness,
                        bufferedFraction = bufferedProgress,
                    )
                },
            )
        }
    }

    if (showTimers) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = formatTime((sliderDisplayValue * duration).toLong()),
                style = MaterialTheme.typography.labelMedium,
                color = textBackgroundColor,
            )
            Text(
                text = formatTime(duration),
                style = MaterialTheme.typography.labelMedium,
                color = textBackgroundColor,
            )
        }
    }
}

internal fun formatTime(timeMs: Long): String {
    val totalSeconds = (timeMs / 1000).toInt()
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
