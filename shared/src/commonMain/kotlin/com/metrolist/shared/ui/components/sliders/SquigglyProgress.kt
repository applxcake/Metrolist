/*
 * Copyright (C) 2022 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Adapted from Metrolist's SquigglySlider, ported from mpvEx:
 * https://github.com/marlboro-advance/mpvEx
 */

package com.metrolist.shared.ui.components.sliders

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor

@Composable
internal fun SquigglyProgress(
    progress: () -> Float,
    bufferedFraction: Float,
    color: Color,
    isPlaying: Boolean,
    isDragging: Boolean,
    animate: Boolean,
    thickness: Dp,
) {
    var phase by remember { mutableFloatStateOf(0f) }
    val flatten = !isPlaying || isDragging
    // Match the original timings, but retarget one animation so rapid toggles cannot race.
    val heightFraction by animateFloatAsState(
        targetValue = if (flatten) 0f else 1f,
        animationSpec =
            if (!animate) {
                snap()
            } else {
                tween(
                    durationMillis = if (flatten) 150 else 200,
                    delayMillis = if (flatten) 0 else 30,
                    easing = LinearEasing,
                )
            },
        label = "heightFraction",
    )
    val wavelength = 80f
    val lineAmplitude = 6f
    val transitionLength = 1.5f * wavelength
    val path = remember { Path() }
    LaunchedEffect(isPlaying, animate, isDragging) {
        if (!isPlaying || !animate || isDragging) return@LaunchedEffect
        var previousFrame = withFrameMillis { it }
        while (isActive) {
            withFrameMillis { time ->
                phase = (phase + (time - previousFrame) / 1000f * 24f) % wavelength
                previousFrame = time
            }
        }
    }
    Canvas(Modifier.fillMaxWidth().height(48.dp)) {
        val strokeWidth = thickness.toPx()
        val played = progress().coerceIn(0f, 1f)
        val playedX = size.width * played
        val bufferedX = size.width * (bufferedFraction.takeIf { it.isFinite() } ?: played).coerceIn(played, 1f)
        val waveStart = -phase - wavelength / 2f
        val inactiveColor = color.copy(alpha = color.alpha * (77f / 255f))
        val clipHeight = lineAmplitude + strokeWidth

        fun amplitudeAt(x: Float) =
            heightFraction * lineAmplitude * ((playedX + transitionLength / 2f - x) / transitionLength).coerceIn(0f, 1f)

        path.rewind()
        path.moveTo(waveStart, center.y)
        var x = waveStart
        var sign = 1f
        var currentAmplitude = amplitudeAt(x)
        while (x < size.width) {
            sign = -sign
            val nextX = x + wavelength / 2f
            val midX = x + wavelength / 4f
            val nextAmplitude = sign * amplitudeAt(nextX)
            path.cubicTo(midX, center.y + currentAmplitude, midX, center.y + nextAmplitude, nextX, center.y + nextAmplitude)
            currentAmplitude = nextAmplitude
            x = nextX
        }

        fun waveY(x: Float): Float {
            val cycle = (x - waveStart) / wavelength
            return center.y + cos((cycle - floor(cycle)) * 2f * PI.toFloat()) * amplitudeAt(x)
        }

        scale(scaleX = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, scaleY = 1f) {
            fun drawSegment(
                start: Float,
                end: Float,
                segmentColor: Color,
            ) {
                if (end <= start) return
                clipRect(left = start, top = center.y - clipHeight, right = end, bottom = center.y + clipHeight) {
                    drawPath(path, segmentColor, style = Stroke(width = strokeWidth, cap = StrokeCap.Round))
                }
            }
            drawSegment(0f, playedX, color)
            drawSegment(playedX, size.width, inactiveColor)
            if (bufferedX > playedX) {
                drawSegment(playedX, bufferedX, color.copy(alpha = color.alpha * 0.38f))
            }
            drawCircle(color, strokeWidth / 2f, Offset(0f, waveY(0f)))
            clipRect(
                left = size.width,
                top = center.y - clipHeight,
                right = size.width + strokeWidth / 2f,
                bottom = center.y + clipHeight,
            ) {
                drawCircle(inactiveColor, strokeWidth / 2f, Offset(size.width, waveY(size.width)))
            }
            drawLine(
                color,
                Offset(playedX, center.y - clipHeight),
                Offset(playedX, center.y + clipHeight),
                strokeWidth,
                StrokeCap.Round,
            )
        }
    }
}
