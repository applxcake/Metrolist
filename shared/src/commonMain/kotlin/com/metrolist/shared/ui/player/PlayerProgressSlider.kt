/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.player

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.ui.components.lyrics.rememberSmoothLyricsPosition
import com.metrolist.shared.ui.components.sliders.PlayerSliderTrack
import com.metrolist.shared.ui.components.sliders.SquigglySlider
import com.metrolist.shared.ui.components.sliders.WavySlider
import com.metrolist.shared.ui.haptics.HapticType
import com.metrolist.shared.ui.haptics.rememberHapticManager
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.utils.formatDuration
import com.metrolist.shared.viewmodels.PlayerViewModel
import kotlin.math.max

private val M3EmphasizedEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

@Composable
internal fun PlayerProgressSlider(
    viewModel: PlayerViewModel,
    duration: Long,
    isPlaying: Boolean,
    textBackgroundColor: Color,
    reduceVisualEffects: Boolean,
    canSeek: Boolean,
    isCasting: Boolean,
    songId: String? = null,
    showTimers: Boolean = true,
) {
    val currentPosition by viewModel.currentPosition.collectAsState()
    val playbackSpeed by viewModel.playbackSpeed.collectAsState()
    val isPlaybackLoading by viewModel.isPlaybackLoading.collectAsState()
    val isProgressAnimating = isPlaying && !isPlaybackLoading && !reduceVisualEffects
    val progress =
        if (duration > 0L) {
            (
                rememberSmoothLyricsPosition(
                    currentPosition = currentPosition,
                    isPlaying = isProgressAnimating,
                    songId = songId,
                    playbackSpeed = playbackSpeed,
                    maxPosition = duration,
                    isCasting = isCasting,
                ).toFloat() / duration
            ).coerceIn(0f, 1f)
        } else {
            0f
        }
    val bufferedProgress by viewModel.bufferedProgress.collectAsState()
    var sliderValue by remember { mutableFloatStateOf(0f) }
    var isDraggingSlider by remember { mutableStateOf(false) }
    val hapticManager = rememberHapticManager()

    var lastSongId by remember { mutableStateOf(songId) }
    var previousSongProgress by remember { mutableFloatStateOf(0f) }
    val rewindAnimatable = remember { Animatable(0f) }
    var isRewinding by remember { mutableStateOf(false) }

    LaunchedEffect(songId) {
        if (songId != lastSongId) {
            if (lastSongId != null && previousSongProgress > 0.03f && !reduceVisualEffects) {
                isRewinding = true
                rewindAnimatable.snapTo(previousSongProgress)
                rewindAnimatable.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(durationMillis = 480, easing = M3EmphasizedEasing),
                )
                isRewinding = false
            }
            lastSongId = songId
        }
    }

    LaunchedEffect(progress) {
        if (songId == lastSongId && progress < 0.05f && previousSongProgress > 0.85f && !reduceVisualEffects) {
            isRewinding = true
            rewindAnimatable.snapTo(previousSongProgress)
            rewindAnimatable.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 480, easing = M3EmphasizedEasing),
            )
            isRewinding = false
        }
    }

    if (songId == lastSongId && progress > 0.01f) {
        previousSongProgress = progress
    }

    val effectiveProgress =
        if (isRewinding) {
            max(rewindAnimatable.value, progress)
        } else {
            progress
        }

    val sliderDisplayValue = if (isDraggingSlider) sliderValue else effectiveProgress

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
            Logger.d("Haptics", "Trigger PlayerScreen slider release value=$sliderValue")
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
                isPlaying = isProgressAnimating,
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
                isPlaying = isProgressAnimating,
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
            val displayPositionMs =
                if (isDraggingSlider) {
                    (sliderDisplayValue * duration).toLong().coerceAtLeast(0L)
                } else if (isRewinding) {
                    currentPosition.coerceAtLeast(0L)
                } else {
                    (progress * duration).toLong().coerceAtLeast(0L)
                }
            Text(
                text = formatDuration(displayPositionMs),
                style = MaterialTheme.typography.labelMedium,
                color = textBackgroundColor,
            )
            Text(
                text = formatDuration(duration),
                style = MaterialTheme.typography.labelMedium,
                color = textBackgroundColor,
            )
        }
    }
}
