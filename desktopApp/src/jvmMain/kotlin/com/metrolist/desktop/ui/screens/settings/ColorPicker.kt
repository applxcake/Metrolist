/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.abs

private object ColorMath {
    fun colorToHsv(color: Color): FloatArray {
        val r = color.red
        val g = color.green
        val b = color.blue

        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min

        var hue = 0f
        if (delta != 0f) {
            hue =
                when (max) {
                    r -> (g - b) / delta % 6f
                    g -> (b - r) / delta + 2f
                    else -> (r - g) / delta + 4f
                }
            hue *= 60f
            if (hue < 0) hue += 360f
        }

        val saturation = if (max == 0f) 0f else delta / max
        return floatArrayOf(hue, saturation, max)
    }

    fun hsvToColor(
        hue: Float,
        saturation: Float,
        value: Float,
        alpha: Float = 1f,
    ): Color {
        val c = value * saturation
        val x = c * (1f - abs(hue / 60f % 2f - 1f))
        val m = value - c

        val (r, g, b) =
            when {
                hue < 60f -> Triple(c, x, 0f)
                hue < 120f -> Triple(x, c, 0f)
                hue < 180f -> Triple(0f, c, x)
                hue < 240f -> Triple(0f, x, c)
                hue < 300f -> Triple(x, 0f, c)
                else -> Triple(c, 0f, x)
            }
        return Color(r + m, g + m, b + m, alpha)
    }
}

/** HSV color picker: saturation/value square, hue slider, hex input, and reset/select actions. */
@Composable
fun HsvColorPicker(
    initialColor: Color,
    onColorSelected: (Color) -> Unit,
) {
    val hsv = remember(initialColor) { ColorMath.colorToHsv(initialColor) }
    var hue by remember { mutableStateOf(hsv[0]) }
    var saturation by remember { mutableStateOf(hsv[1]) }
    var value by remember { mutableStateOf(hsv[2]) }

    val currentColor = remember(hue, saturation, value) { ColorMath.hsvToColor(hue, saturation, value) }

    Column(
        modifier =
            Modifier
                .width(320.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().height(240.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Saturation/Value square
            Box(
                modifier =
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .pointerInput(hue) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    saturation = (offset.x / size.width).coerceIn(0f, 1f)
                                    value = (1f - (offset.y / size.height)).coerceIn(0f, 1f)
                                },
                            ) { change, _ ->
                                saturation = (change.position.x / size.width).coerceIn(0f, 1f)
                                value = (1f - (change.position.y / size.height)).coerceIn(0f, 1f)
                            }
                        },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawRect(
                        brush = Brush.horizontalGradient(colors = listOf(Color.White, ColorMath.hsvToColor(hue, 1f, 1f))),
                    )
                    drawRect(
                        brush = Brush.verticalGradient(colors = listOf(Color.Transparent, Color.Black)),
                    )

                    // Selector indicator
                    val selectorX = saturation * size.width
                    val selectorY = (1f - value) * size.height
                    drawCircle(
                        color = Color.White,
                        radius = 6.dp.toPx(),
                        center = Offset(selectorX, selectorY),
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    drawCircle(
                        color = Color.Black,
                        radius = 7.dp.toPx(),
                        center = Offset(selectorX, selectorY),
                        style = Stroke(width = 1.dp.toPx()),
                    )
                }
            }

            // Hue slider
            Box(
                modifier =
                    Modifier
                        .width(24.dp)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(4.dp))
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    hue = (1f - (offset.y / size.height)).coerceIn(0f, 1f) * 360f
                                },
                            ) { change, _ ->
                                hue = (1f - (change.position.y / size.height)).coerceIn(0f, 1f) * 360f
                            }
                        },
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val hueColors = listOf(Color.Red, Color.Magenta, Color.Blue, Color.Cyan, Color.Green, Color.Yellow, Color.Red)
                    drawRect(
                        brush = Brush.verticalGradient(colors = hueColors.reversed()),
                    )

                    // Hue indicator
                    val selectorY = (1f - (hue / 360f)) * size.height
                    val indicatorTopLeft = Offset(-2.dp.toPx(), selectorY - 1.dp.toPx())
                    val indicatorSize = Size(size.width + 4.dp.toPx(), 2.dp.toPx())
                    drawRect(
                        color = Color.White,
                        topLeft = indicatorTopLeft,
                        size = indicatorSize,
                        style = Stroke(width = 2.dp.toPx()),
                    )
                    drawRect(color = Color.Black, topLeft = indicatorTopLeft, size = indicatorSize)
                }
            }
        }

        // Preview circle and hex input
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(currentColor)
                        .border(2.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f), CircleShape),
            )

            val hexString =
                remember(currentColor) {
                    val r = (currentColor.red * 255).toInt().toString(16).padStart(2, '0')
                    val g = (currentColor.green * 255).toInt().toString(16).padStart(2, '0')
                    val b = (currentColor.blue * 255).toInt().toString(16).padStart(2, '0')
                    "#$r$g$b".uppercase()
                }

            Surface(
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    var localText by remember(hexString) { mutableStateOf(hexString) }
                    BasicTextField(
                        value = localText,
                        onValueChange = { input ->
                            localText = input
                            if (input.matches(Regex("^#[0-9a-fA-F]{6}$"))) {
                                val newColor = Color(input.removePrefix("#").toLong(16) or 0xFF000000)
                                val newHsv = ColorMath.colorToHsv(newColor)
                                hue = newHsv[0]
                                saturation = newHsv[1]
                                value = newHsv[2]
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        textStyle =
                            MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                            ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        singleLine = true,
                    )
                }
            }
        }

        // Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = {
                    val resetHsv = ColorMath.colorToHsv(initialColor)
                    hue = resetHsv[0]
                    saturation = resetHsv[1]
                    value = resetHsv[2]
                },
            ) {
                Text("Reset")
            }

            Button(
                onClick = { onColorSelected(currentColor) },
                shape = RoundedCornerShape(8.dp),
            ) {
                Text("Select")
            }
        }
    }
}
