/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components.sliders

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
fun LinearSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    enabled: Boolean = true,
    background: Color = Color.White.copy(alpha = 0.13f),
    color: Color = Color.White,
    bufferedFraction: Float = 0f,
    bufferedColor: Color = Color.White.copy(alpha = 0.25f),
    trackHeight: Dp = 12.dp,
) {
    var isDragging by remember { mutableStateOf(false) }
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(trackHeight)
                    .then(
                        if (enabled) {
                            Modifier
                                .pointerInput(Unit) {
                                    detectTapGestures { offset ->
                                        currentOnValueChange((offset.x / size.width).coerceIn(0f, 1f))
                                        currentOnValueChangeFinished?.invoke()
                                    }
                                }.pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { isDragging = true },
                                        onDragEnd = {
                                            isDragging = false
                                            currentOnValueChangeFinished?.invoke()
                                        },
                                        onDragCancel = { isDragging = false },
                                        onDrag = { change, _ ->
                                            currentOnValueChange((change.position.x / size.width).coerceIn(0f, 1f))
                                        },
                                    )
                                }
                        } else {
                            Modifier
                        },
                    ),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val barHeight = size.height
                val barWidth = size.width
                val radius = CornerRadius(barHeight / 2f, barHeight / 2f)

                // 1. Background
                drawRoundRect(
                    color = background,
                    size = Size(barWidth, barHeight),
                    cornerRadius = radius,
                )

                // 2. Buffered
                if (bufferedFraction > 0f) {
                    val bWidth = (barWidth * bufferedFraction.coerceIn(0f, 1f)).coerceAtLeast(barHeight)
                    drawRoundRect(
                        color = bufferedColor,
                        size = Size(bWidth, barHeight),
                        cornerRadius = radius,
                    )
                }

                // 3. Progress
                // Coerce width to at least barHeight if value > 0 so both ends are rounded correctly
                val pWidth = (barWidth * value.coerceIn(0f, 1f)).coerceAtLeast(if (value > 0.001f) barHeight else 0f)
                if (pWidth > 0f) {
                    drawRoundRect(
                        color = if (enabled) color else color.copy(alpha = 0.38f),
                        size = Size(pWidth, barHeight),
                        cornerRadius = radius,
                    )
                }
            }
        }
    }
}
