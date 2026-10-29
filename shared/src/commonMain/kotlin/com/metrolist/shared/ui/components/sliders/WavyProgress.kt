/*
 * Copyright (C) 2024 The Android Open Source Project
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
 * Determinate drawing adapted from Material 3's LinearWavyProgressIndicator.
 */

package com.metrolist.shared.ui.components.sliders

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.LocalVisualWorkActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlin.math.max
import kotlin.math.min

// A per-frame wave redraws the whole window at the display rate; 30 fps keeps the motion smooth at a fraction of the cost.
private const val WAVE_FRAME_INTERVAL_MS = 30L
private const val WAVE_IDLE_DELAY_MS = 18L

/** Looping wave phase in 0..1, advanced at about 30 fps while [running]. */
@Composable
fun rememberWavePhase(
    running: Boolean,
    cycleMillis: Long,
): State<Float> {
    val phase = remember { mutableFloatStateOf(0f) }
    val visibility = LocalVisualWorkActive.current
    LaunchedEffect(running, cycleMillis, visibility) {
        if (!running) return@LaunchedEffect
        visibility.collectLatest { shown ->
            if (!shown) return@collectLatest
            var previousFrame = withFrameMillis { it }
            while (isActive) {
                delay(WAVE_IDLE_DELAY_MS)
                var stepped = false
                while (!stepped) {
                    withFrameMillis { time ->
                        // Just under 1/30 s, so 60, 90 and 120 Hz vsync all land on 30 fps.
                        if (time - previousFrame >= WAVE_FRAME_INTERVAL_MS) {
                            phase.floatValue = (phase.floatValue + (time - previousFrame).toFloat() / cycleMillis) % 1f
                            previousFrame = time
                            stepped = true
                        }
                    }
                }
            }
        }
    }
    return phase
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun WavyProgress(
    progress: () -> Float,
    amplitude: Float,
    color: Color,
    trackColor: Color,
    stroke: Stroke,
    gapSize: Dp,
    moving: Boolean,
    bufferedFraction: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val wavelength = WavyProgressIndicatorDefaults.LinearDeterminateWavelength
    // One wavelength per second, matching Material's default wave speed.
    val phase by rememberWavePhase(moving, cycleMillis = 1_000L)
    val fullPath = remember { Path() }
    val progressPath = remember { Path() }
    val pathMeasure = remember { PathMeasure() }
    Spacer(
        modifier.fillMaxWidth().height(WavyProgressIndicatorDefaults.LinearContainerHeight).drawWithCache {
            val width = size.width
            val centerY = size.height / 2f
            val wavelengthPx = wavelength.toPx()
            val waveAmplitude = (size.height - stroke.width) * amplitude.coerceIn(0f, 1f)
            fullPath.rewind()
            fullPath.moveTo(0f, centerY)
            if (waveAmplitude == 0f) {
                fullPath.lineTo(width, centerY)
            } else {
                val halfWavelength = wavelengthPx / 2f
                var anchorX = halfWavelength
                var controlY = waveAmplitude
                while (anchorX <= width + wavelengthPx * 2) {
                    fullPath.quadraticTo(anchorX - halfWavelength / 2f, centerY + controlY, anchorX, centerY)
                    anchorX += halfWavelength
                    controlY = -controlY
                }
            }
            pathMeasure.setPath(fullPath, false)
            val lengthScale = pathMeasure.length / (fullPath.getBounds().width + 0.00000001f)

            onDrawBehind {
                val width = size.width
                val centerY = size.height / 2f
                val wavelengthPx = wavelength.toPx()
                val capWidth = stroke.width / 2f
                val played = progress().coerceIn(0f, 1f)
                val head = played * width
                val headX = head.coerceIn(capWidth, width - capWidth)
                val activeVisible = head >= capWidth
                val gap = if (activeVisible) min(head - capWidth, gapSize.toPx()) else 0f

                scale(scaleX = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, scaleY = 1f) {
                    if (played > 0f) {
                        val shift = if (waveAmplitude > 0f) phase * wavelengthPx else 0f
                        progressPath.rewind()
                        pathMeasure.getSegment((capWidth + shift) * lengthScale, (headX + shift) * lengthScale, progressPath, true)
                        translate(left = -shift) { drawPath(progressPath, color, style = stroke) }
                    }

                    val trackStart = max(capWidth, headX + if (activeVisible) gap + capWidth * 2 else gap)
                    if (width - capWidth > trackStart) {
                        drawLine(trackColor, Offset(trackStart, centerY), Offset(width - capWidth, centerY), stroke.width, StrokeCap.Round)
                        val bufferedX = if (bufferedFraction.isFinite()) bufferedFraction.coerceIn(played, 1f) * width else head
                        if (bufferedX > head) {
                            clipRect(left = head, right = bufferedX) {
                                drawLine(
                                    color.copy(alpha = color.alpha * 0.38f),
                                    Offset(trackStart, centerY),
                                    Offset(width - capWidth, centerY),
                                    stroke.width,
                                    StrokeCap.Round,
                                )
                            }
                        }
                    }

                    var stopSize = min(stroke.width, WavyProgressIndicatorDefaults.LinearTrackStopIndicatorSize.toPx())
                    var stopX = width - stopSize - if (stopSize == stroke.width) 0f else stroke.width / 4f
                    val progressX = head + capWidth
                    if (stopX <= progressX) {
                        stopSize = max(0f, stopSize - (progressX - stopX))
                        stopX = progressX
                    }
                    if (stopSize > 0f) drawCircle(color, stopSize / 2f, Offset(stopX + stopSize / 2f, centerY))
                }
            }
        },
    )
}
