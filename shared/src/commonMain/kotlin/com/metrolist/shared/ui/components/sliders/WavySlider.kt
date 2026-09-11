package com.metrolist.shared.ui.components.sliders

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun WavySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
    isPlaying: Boolean = true,
    enabled: Boolean = true,
    strokeWidth: Dp = 4.dp,
    thumbRadius: Dp = 8.dp,
    bufferedFraction: Float = 0f,
    wavelength: Dp = WavyProgressIndicatorDefaults.LinearDeterminateWavelength,
    waveSpeed: Dp = wavelength,
) {
    val hasValidRange =
        valueRange.start.isFinite() &&
            valueRange.endInclusive.isFinite() &&
            valueRange.endInclusive > valueRange.start
    val effectiveEnabled = enabled && hasValidRange
    val safeRange = if (hasValidRange) valueRange else 0f..1f
    val safeValue =
        if (hasValidRange && value.isFinite()) {
            value.coerceIn(valueRange.start, valueRange.endInclusive)
        } else {
            safeRange.start
        }
    val density = LocalDensity.current
    val strokeWidthPx = with(density) { strokeWidth.toPx() }
    val stroke =
        remember(strokeWidthPx) {
            Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
        }

    val interactionSource = remember { MutableInteractionSource() }

    Slider(
        value = safeValue,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        modifier = modifier.fillMaxWidth(),
        enabled = effectiveEnabled,
        valueRange = safeRange,
        colors = colors,
        interactionSource = interactionSource,
        thumb = {
            Box(
                Modifier
                    .size(thumbRadius * 2)
                    .background(
                        if (effectiveEnabled) colors.thumbColor else colors.disabledThumbColor,
                        CircleShape,
                    ),
            )
        },
        track = { state ->
            val playedProgress: () -> Float = {
                val duration = state.valueRange.endInclusive - state.valueRange.start
                if (duration > 0f) {
                    ((state.value - state.valueRange.start) / duration).coerceIn(0f, 1f)
                } else {
                    0f
                }
            }
            key(isPlaying) {
                if (bufferedFraction > 0f) {
                    Box(Modifier.fillMaxWidth()) {
                        LinearWavyProgressIndicator(
                            progress = { bufferedFraction.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                            color =
                                if (effectiveEnabled) {
                                    colors.activeTrackColor.copy(
                                        alpha = 0.38f,
                                    )
                                } else {
                                    colors.disabledActiveTrackColor.copy(alpha = 0.38f)
                                },
                            trackColor = if (effectiveEnabled) colors.inactiveTrackColor else colors.disabledInactiveTrackColor,
                            stroke = stroke,
                            trackStroke = stroke,
                            gapSize = thumbRadius + 4.dp,
                            stopSize = WavyProgressIndicatorDefaults.LinearTrackStopIndicatorSize,
                            amplitude = { if (isPlaying) 1f else 0f },
                            wavelength = wavelength,
                            waveSpeed = if (isPlaying) waveSpeed else 0.dp,
                        )
                        LinearWavyProgressIndicator(
                            progress = playedProgress,
                            modifier = Modifier.fillMaxWidth(),
                            color = if (effectiveEnabled) colors.activeTrackColor else colors.disabledActiveTrackColor,
                            trackColor = Color.Transparent,
                            stroke = stroke,
                            trackStroke = stroke,
                            gapSize = thumbRadius + 4.dp,
                            stopSize = WavyProgressIndicatorDefaults.LinearTrackStopIndicatorSize,
                            amplitude = { if (isPlaying) 1f else 0f },
                            wavelength = wavelength,
                            waveSpeed = if (isPlaying) waveSpeed else 0.dp,
                        )
                    }
                } else {
                    LinearWavyProgressIndicator(
                        progress = playedProgress,
                        modifier = Modifier.fillMaxWidth(),
                        color = if (effectiveEnabled) colors.activeTrackColor else colors.disabledActiveTrackColor,
                        trackColor = if (effectiveEnabled) colors.inactiveTrackColor else colors.disabledInactiveTrackColor,
                        stroke = stroke,
                        trackStroke = stroke,
                        gapSize = thumbRadius + 4.dp,
                        stopSize = WavyProgressIndicatorDefaults.LinearTrackStopIndicatorSize,
                        amplitude = { if (isPlaying) 1f else 0f },
                        wavelength = wavelength,
                        waveSpeed = if (isPlaying) waveSpeed else 0.dp,
                    )
                }
            }
        },
    )
}
