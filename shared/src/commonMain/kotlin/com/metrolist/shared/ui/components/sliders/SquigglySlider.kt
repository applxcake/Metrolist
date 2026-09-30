/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Squiggly Slider - ported from mpvEx project
 * https://github.com/marlboro-advance/mpvEx
 */

package com.metrolist.shared.ui.components.sliders

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.SliderColors
import androidx.compose.material3.SliderDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.withPlaybackAnimationFrame
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun SquigglySlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
    colors: SliderColors = SliderDefaults.colors(),
    isPlaying: Boolean = true,
    strokeWidth: Dp = 5.dp,
    bufferedFraction: Float = 0f,
    valueProvider: () -> Float = { value },
    frameInterval: Duration = 16.milliseconds,
) {
    val hasValidRange =
        valueRange.start.isFinite() &&
            valueRange.endInclusive.isFinite() &&
            valueRange.endInclusive > valueRange.start
    val effectiveEnabled = enabled && hasValidRange
    val primaryColor = if (effectiveEnabled) colors.activeTrackColor else colors.disabledActiveTrackColor
    val inactiveColor = if (effectiveEnabled) colors.inactiveTrackColor else colors.disabledInactiveTrackColor
    val layoutDirection = LocalLayoutDirection.current

    var isDragging by remember { mutableStateOf(false) }
    var dragPosition by remember { mutableFloatStateOf(value) }

    val currentValueProvider by rememberUpdatedState(valueProvider)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentOnValueChangeFinished by rememberUpdatedState(onValueChangeFinished)

    val duration = if (hasValidRange) valueRange.endInclusive - valueRange.start else 0f
    val safeValue =
        if (hasValidRange && value.isFinite()) {
            value.coerceIn(valueRange.start, valueRange.endInclusive)
        } else {
            valueRange.start.takeIf { it.isFinite() } ?: 0f
        }

    fun valueForX(
        x: Float,
        width: Int,
    ): Float {
        if (!hasValidRange || width <= 0) return safeValue
        val visualFraction = (x / width).coerceIn(0f, 1f)
        val fraction = if (layoutDirection == LayoutDirection.Rtl) 1f - visualFraction else visualFraction
        return valueRange.start + fraction * duration
    }

    fun updateValue(
        newValue: Float,
        finished: Boolean = false,
    ) {
        if (!effectiveEnabled) return
        currentOnValueChange(newValue.coerceIn(valueRange.start, valueRange.endInclusive))
        if (finished) currentOnValueChangeFinished?.invoke()
    }

    // Animation state
    var phaseOffset by remember { mutableFloatStateOf(0f) }
    var heightFraction by remember { mutableFloatStateOf(if (isPlaying) 1f else 0f) }

    // Wave parameters - converted to Dp for consistent scaling across platforms
    val waveLengthDp = 36.dp
    val lineAmplitudeDp = 3.dp
    val waveLength = with(androidx.compose.ui.platform.LocalDensity.current) { waveLengthDp.toPx() }
    val lineAmplitude = with(androidx.compose.ui.platform.LocalDensity.current) { lineAmplitudeDp.toPx() }
    val phaseSpeed = waveLength * 0.25f // Slightly slower proportional speed for a smoother look
    val transitionPeriods = 2.0f // Longer transition for a smoother flattening near the thumb
    val minWaveEndpoint = 0f
    val matchedWaveEndpoint = 1f
    val transitionEnabled = true

    // Animate height fraction based on playing state and dragging state
    LaunchedEffect(isPlaying, isDragging) {
        val shouldFlatten = !isPlaying || isDragging
        val targetHeight = if (shouldFlatten) 0f else 1f
        val animDuration = if (shouldFlatten) 150 else 200 // Faster appear/disappear
        val startDelay = if (shouldFlatten) 0L else 30L

        delay(startDelay.milliseconds)

        val animator = Animatable(heightFraction)
        animator.animateTo(
            targetValue = targetHeight,
            animationSpec =
                tween(
                    durationMillis = animDuration,
                    easing = LinearEasing,
                ),
        ) {
            heightFraction = this.value
        }
    }

    // Animate wave movement only while it is visible.
    LaunchedEffect(isPlaying, isDragging, frameInterval) {
        if (!isPlaying || isDragging) return@LaunchedEffect

        var lastFrameTime = withFrameMillis { it }
        while (isActive) {
            withPlaybackAnimationFrame(frameInterval) { frameTimeMillis ->
                val deltaTime = (frameTimeMillis - lastFrameTime) / 1000f
                phaseOffset += deltaTime * phaseSpeed
                phaseOffset %= waveLength
                lastFrameTime = frameTimeMillis
            }
        }
    }

    Box(
        modifier =
            modifier
                .fillMaxWidth()
                .height(48.dp)
                .semantics {
                    progressBarRangeInfo =
                        if (hasValidRange) {
                            ProgressBarRangeInfo(safeValue, valueRange)
                        } else {
                            ProgressBarRangeInfo(0f, 0f..1f)
                        }
                    if (effectiveEnabled) {
                        setProgress { targetValue ->
                            updateValue(targetValue, finished = true)
                            true
                        }
                    } else {
                        disabled()
                    }
                }.onKeyEvent { event ->
                    if (!effectiveEnabled || event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    val direction =
                        when (event.key) {
                            Key.DirectionLeft -> if (layoutDirection == LayoutDirection.Rtl) 1f else -1f
                            Key.DirectionRight -> if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
                            Key.DirectionDown -> -1f
                            Key.DirectionUp -> 1f
                            else -> return@onKeyEvent false
                        }
                    updateValue(safeValue + direction * duration / 100f, finished = true)
                    true
                }.focusable(effectiveEnabled)
                .then(
                    if (effectiveEnabled) {
                        Modifier
                            .pointerInput(valueRange, layoutDirection) {
                                detectTapGestures { offset ->
                                    updateValue(valueForX(offset.x, size.width), finished = true)
                                }
                            }.pointerInput(valueRange, layoutDirection) {
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        isDragging = true
                                        dragPosition = valueForX(offset.x, size.width)
                                        currentOnValueChange(dragPosition)
                                    },
                                    onDragEnd = {
                                        isDragging = false
                                        currentOnValueChangeFinished?.invoke()
                                    },
                                    onDragCancel = {
                                        isDragging = false
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        dragPosition = valueForX(change.position.x, size.width)
                                        currentOnValueChange(dragPosition)
                                    },
                                )
                            }
                    } else {
                        Modifier
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .graphicsLayer {
                        scaleX = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
                    },
        ) {
            val strokeWidth = strokeWidth.toPx()
            val currentValue = if (isDragging) dragPosition else currentValueProvider().takeIf { it.isFinite() } ?: safeValue
            val position = currentValue - valueRange.start
            val progress = if (duration > 0f) (position / duration).coerceIn(0f, 1f) else 0f
            val totalWidth = size.width
            val totalProgressPx = totalWidth * progress
            val centerY = size.height / 2f

            // Calculate wave progress
            val waveProgressPx =
                if (!transitionEnabled || progress > matchedWaveEndpoint) {
                    totalWidth * progress
                } else {
                    val t = (progress / matchedWaveEndpoint).coerceIn(0f, 1f)
                    totalWidth * (minWaveEndpoint + (matchedWaveEndpoint - minWaveEndpoint) * t)
                }

            // Helper function to compute amplitude
            fun computeAmplitude(
                x: Float,
                sign: Float,
            ): Float =
                if (transitionEnabled) {
                    val length = transitionPeriods * waveLength
                    val coeff = ((waveProgressPx + length / 2f - x) / length).coerceIn(0f, 1f)
                    sign * heightFraction * lineAmplitude * coeff
                } else {
                    sign * heightFraction * lineAmplitude
                }

            // Build wavy path for played portion
            val path = Path()
            val waveStart = -phaseOffset - waveLength / 2f
            val waveEnd = if (transitionEnabled) totalWidth else waveProgressPx

            path.moveTo(waveStart, centerY)

            var currentX = waveStart
            var waveSign = 1f
            var currentAmp = computeAmplitude(currentX, waveSign)
            val dist = waveLength / 2f

            while (currentX < waveEnd) {
                waveSign = -waveSign
                val nextX = currentX + dist
                val midX = currentX + dist / 2f
                val nextAmp = computeAmplitude(nextX, waveSign)

                path.cubicTo(
                    midX,
                    centerY + currentAmp,
                    midX,
                    centerY + nextAmp,
                    nextX,
                    centerY + nextAmp,
                )

                currentAmp = nextAmp
                currentX = nextX
            }

            // Draw path up to progress position using clipping
            val clipTop = lineAmplitude + strokeWidth

            val capRadius = strokeWidth / 2f

            fun drawPathSegment(
                startX: Float,
                endX: Float,
                color: Color,
            ) {
                if (endX <= startX) return
                clipRect(
                    left = startX,
                    top = centerY - clipTop,
                    right = endX,
                    bottom = centerY + clipTop,
                ) {
                    drawPath(
                        path = path,
                        color = color,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                    )
                }
            }

            val bufferedPx = (bufferedFraction.coerceIn(0f, 1f) * totalWidth).coerceAtLeast(totalProgressPx)
            val bufferedTrackColor = primaryColor.copy(alpha = 0.38f)
            val barWidth = 5.dp.toPx()
            val trackBeforeThumb = (totalProgressPx - barWidth / 2f).coerceAtLeast(0f)
            val trackAfterThumb = (totalProgressPx + barWidth / 2f).coerceAtMost(totalWidth)

            // Played segment
            drawPathSegment(0f, trackBeforeThumb, primaryColor)

            // Buffered segment
            if (bufferedPx > trackAfterThumb) {
                drawPathSegment(trackAfterThumb, bufferedPx, bufferedTrackColor)
            }

            // Unplayed segment
            drawPathSegment(maxOf(trackAfterThumb, bufferedPx), totalWidth, inactiveColor)

            // Helper function to get wave Y position at any X
            fun getWaveY(x: Float): Float {
                val phase = (x - waveStart) / waveLength
                val waveCycle = phase - kotlin.math.floor(phase)
                val waveValue = kotlin.math.cos(waveCycle * 2f * kotlin.math.PI.toFloat())

                // Calculate amplitude coefficient at this x position
                val ampCoeff =
                    if (transitionEnabled) {
                        val length = transitionPeriods * waveLength
                        ((waveProgressPx + length / 2f - x) / length).coerceIn(0f, 1f)
                    } else {
                        1f
                    }

                return centerY + waveValue * lineAmplitude * heightFraction * ampCoeff
            }

            // Draw round cap at start (synced with wave)
            drawCircle(
                color = primaryColor,
                radius = capRadius,
                center = Offset(0f, getWaveY(0f)),
            )

            // Draw round cap at end (only right half, synced with wave movement)
            val endWaveY = getWaveY(totalWidth)
            clipRect(
                left = totalWidth,
                top = centerY - clipTop,
                right = totalWidth + capRadius,
                bottom = centerY + clipTop,
            ) {
                drawCircle(
                    color = inactiveColor,
                    radius = capRadius,
                    center = Offset(totalWidth, endWaveY),
                )
            }

            // Vertical Bar Thumb
            val barHalfHeight = (lineAmplitude + strokeWidth)

            if (barHalfHeight > 0.5f) {
                drawLine(
                    color = primaryColor,
                    start = Offset(totalProgressPx, centerY - barHalfHeight),
                    end = Offset(totalProgressPx, centerY + barHalfHeight),
                    strokeWidth = barWidth,
                    cap = StrokeCap.Round,
                )
            }
        }
    }
}
