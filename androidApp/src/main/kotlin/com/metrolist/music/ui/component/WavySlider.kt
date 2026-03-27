/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.sin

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
) {
    val density = LocalDensity.current
    val strokeWidthPx = with(density) { strokeWidth.toPx() }
    val thumbRadiusPx = with(density) { thumbRadius.toPx() }
    val stroke =
        remember(strokeWidthPx) {
            Stroke(width = strokeWidthPx, cap = StrokeCap.Round)
        }

    val normalizedValue =
        ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start))
            .coerceIn(0f, 1f)

    var isDragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(normalizedValue) }
    var wavePhase by remember { mutableFloatStateOf(0f) }

    val displayValue = if (isDragging) dragValue else normalizedValue

    // Animate wave when playing
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            while (true) {
                wavePhase += 0.15f
                delay(16) // ~60fps
            }
        }
    }

    val activeColor = colors.activeTrackColor
    val inactiveColor = colors.inactiveTrackColor
    val thumbColor = colors.thumbColor

    val containerHeight = thumbRadius * 3

    val baseModifier =
        modifier
            .fillMaxWidth()
            .height(containerHeight)

    val interactiveModifier =
        if (enabled) {
            baseModifier
                .pointerInput(valueRange) {
                    detectTapGestures { offset ->
                        val newValue = (offset.x / size.width).coerceIn(0f, 1f)
                        val mappedValue = valueRange.start + newValue * (valueRange.endInclusive - valueRange.start)
                        onValueChange(mappedValue)
                        onValueChangeFinished?.invoke()
                    }
                }.pointerInput(valueRange) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            dragValue = (offset.x / size.width).coerceIn(0f, 1f)
                            val mappedValue = valueRange.start + dragValue * (valueRange.endInclusive - valueRange.start)
                            onValueChange(mappedValue)
                        },
                        onDragEnd = {
                            isDragging = false
                            onValueChangeFinished?.invoke()
                        },
                        onDragCancel = {
                            isDragging = false
                        },
                        onHorizontalDrag = { _, dragAmount ->
                            dragValue = (dragValue + dragAmount / size.width).coerceIn(0f, 1f)
                            val mappedValue = valueRange.start + dragValue * (valueRange.endInclusive - valueRange.start)
                            onValueChange(mappedValue)
                        },
                    )
                }
        } else {
            baseModifier
        }

    Box(
        modifier = interactiveModifier,
        contentAlignment = Alignment.Center,
    ) {
        // Custom wave progress indicator
        Canvas(modifier = Modifier.fillMaxSize()) {
            val width = size.width
            val height = size.height
            val centerY = height / 2
            val progressWidth = width * displayValue

            // Draw background track
            drawLine(
                color = inactiveColor,
                start = Offset(0f, centerY),
                end = Offset(width, centerY),
                strokeWidth = strokeWidthPx,
                cap = StrokeCap.Round,
            )

            // Draw active track with wave
            if (progressWidth > 0) {
                val path =
                    androidx.compose.ui.graphics
                        .Path()
                path.moveTo(0f, centerY)

                for (x in 0..progressWidth.toInt() step 4) {
                    val waveY =
                        if (isPlaying) {
                            centerY + sin((x * 0.05f) + wavePhase) * 4f
                        } else {
                            centerY
                        }
                    path.lineTo(x.toFloat(), waveY)
                }
                path.lineTo(progressWidth, centerY)

                drawPath(
                    path = path,
                    color = activeColor,
                    style = stroke,
                )

                // Draw progress head/thumb
                drawCircle(
                    color = thumbColor,
                    radius = thumbRadiusPx,
                    center = Offset(progressWidth, centerY),
                )
            }
        }
    }
}
