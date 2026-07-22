/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Advanced Player UI with animations, gestures, and performance optimizations
 * Ported from stuff/app with complete feature parity
 */

package com.metrolist.android.ui.component

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableLongState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import com.metrolist.shared.ui.icons.MetrolistIcons
import timber.log.Timber
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * Advanced animated button component with weight animations and haptic feedback
 */
@Composable
fun AnimatedPlayerButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector,
    contentDescription: String? = null,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    size: Dp = 48.dp,
    pressScale: Float = 0.85f,
    enableHaptic: Boolean = true,
) {
    val hapticManager = rememberHapticManager()
    var isPressed by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressScale else 1f,
        animationSpec =
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessHigh,
            ),
        label = "button_scale",
    )

    val alpha by animateFloatAsState(
        targetValue = if (enabled) 1f else 0.5f,
        animationSpec = tween(200),
        label = "button_alpha",
    )

    Box(
        modifier =
            modifier
                .size(size)
                .scale(scale)
                .clip(CircleShape)
                .clickable(enabled = enabled) {
                    Timber.tag("Haptics").d("Trigger AnimatedPlayerButton click enableHaptic=%s", enableHaptic)
                    if (enableHaptic) {
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                    }
                    onClick()
                }.pointerInput(enabled) {
                    if (enabled) {
                        detectHorizontalDragGestures(
                            onDragStart = { isPressed = true },
                            onDragEnd = { isPressed = false },
                            onDragCancel = { isPressed = false },
                        ) { _, _ -> }
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint.copy(alpha = alpha),
            modifier = Modifier.size(size * 0.6f),
        )
    }
}

/**
 * Advanced play/pause button with circular background and scale animations
 */
@Composable
fun AnimatedPlayPauseButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    backgroundColor: Color = MaterialTheme.colorScheme.primary,
    iconColor: Color = MaterialTheme.colorScheme.onPrimary,
    size: Dp = 72.dp,
) {
    val hapticManager = rememberHapticManager()
    var isPressed by remember { mutableStateOf(false) }

    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.9f else 1f,
        animationSpec =
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessHigh,
            ),
        label = "play_button_scale",
    )

    val iconRotation by animateFloatAsState(
        targetValue = if (isPlaying) 0f else 360f,
        animationSpec =
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMedium,
            ),
        label = "icon_rotation",
    )

    Box(
        modifier =
            modifier
                .size(size)
                .scale(scale)
                .clip(CircleShape)
                .background(backgroundColor)
                .clickable(enabled = enabled) {
                    Timber.tag("Haptics").d("Trigger AnimatedPlayPauseButton click")
                    hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                    onClick()
                }.pointerInput(enabled) {
                    if (enabled) {
                        detectHorizontalDragGestures(
                            onDragStart = { isPressed = true },
                            onDragEnd = { isPressed = false },
                            onDragCancel = { isPressed = false },
                        ) { _, _ -> }
                    }
                },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector =
                if (isPlaying) {
                    MetrolistIcons.Default.Pause
                } else {
                    MetrolistIcons.Default.PlayArrow
                },
            contentDescription = stringResource(if (isPlaying) R.string.pause else R.string.play),
            tint = iconColor,
            modifier =
                Modifier
                    .size(size * 0.45f)
                    .graphicsLayer {
                        rotationZ = iconRotation
                    },
        )
    }
}

/**
 * Performance-optimized progress state to prevent recomposition
 */
@Stable
class ProgressState(
    private val positionState: MutableLongState,
    private val durationState: MutableLongState,
) {
    val position: Long
        get() = positionState.longValue

    val duration: Long
        get() = durationState.longValue

    val progress: Float
        get() = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f

    fun updatePosition(newPosition: Long) {
        positionState.longValue = newPosition
    }

    fun updateDuration(newDuration: Long) {
        durationState.longValue = newDuration
    }
}

@Composable
fun rememberProgressState(
    initialPosition: Long = 0L,
    initialDuration: Long = 0L,
): ProgressState =
    remember {
        ProgressState(
            mutableLongStateOf(initialPosition),
            mutableLongStateOf(initialDuration),
        )
    }

/**
 * Advanced gesture handler for swipe-to-skip functionality
 */
@Composable
fun SwipeGestureHandler(
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit,
    modifier: Modifier = Modifier,
    sensitivity: Float = 0.5f,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val hapticManager = rememberHapticManager()
    val layoutDirection = LocalLayoutDirection.current
    var dragAmount by remember { mutableFloatStateOf(0f) }

    // Calculate auto-swipe threshold using stuff/app algorithm
    val autoSwipeThreshold =
        remember(sensitivity) {
            (600 / (1f + exp(-(-11.44748 * sensitivity + 9.04945)))).roundToInt()
        }

    val animatedDragAmount by animateFloatAsState(
        targetValue = dragAmount,
        animationSpec =
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow,
            ),
        label = "swipe_drag",
    )

    Box(
        modifier =
            modifier
                .pointerInput(enabled, sensitivity) {
                    if (enabled) {
                        detectHorizontalDragGestures(
                            onDragStart = { _ ->
                                dragAmount = 0f
                            },
                            onDragEnd = {
                                when {
                                    dragAmount > autoSwipeThreshold -> {
                                        Timber.tag("Haptics").d(
                                            "Trigger SwipeGestureHandler positive swipe amount=%s threshold=%s",
                                            dragAmount,
                                            autoSwipeThreshold,
                                        )
                                        hapticManager.performHapticFeedback(HapticType.SELECTION)
                                        if (layoutDirection == LayoutDirection.Rtl) onSwipeLeft() else onSwipeRight()
                                    }

                                    dragAmount < -autoSwipeThreshold -> {
                                        Timber.tag("Haptics").d(
                                            "Trigger SwipeGestureHandler negative swipe amount=%s threshold=%s",
                                            dragAmount,
                                            autoSwipeThreshold,
                                        )
                                        hapticManager.performHapticFeedback(HapticType.SELECTION)
                                        if (layoutDirection == LayoutDirection.Rtl) onSwipeRight() else onSwipeLeft()
                                    }
                                }
                                dragAmount = 0f
                            },
                            onDragCancel = {
                                dragAmount = 0f
                            },
                        ) { _, delta ->
                            dragAmount += delta
                            dragAmount = dragAmount.coerceIn(-size.width.toFloat(), size.width.toFloat())
                        }
                    }
                }.graphicsLayer {
                    translationX = animatedDragAmount * 0.1f // Subtle visual feedback
                },
    ) {
        content()
    }
}

/**
 * Zero-recomposition progress indicator using drawWithContent
 */
@Composable
fun OptimizedProgressIndicator(
    progressState: ProgressState,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    backgroundColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f),
    strokeWidth: Dp = 4.dp,
) {
    Canvas(
        modifier =
            modifier
                .fillMaxWidth()
                .height(strokeWidth),
    ) {
        drawProgressIndicator(
            progress = progressState.progress,
            color = color,
            backgroundColor = backgroundColor,
            strokeWidth = strokeWidth.toPx(),
        )
    }
}

private fun DrawScope.drawProgressIndicator(
    progress: Float,
    color: Color,
    backgroundColor: Color,
    strokeWidth: Float,
) {
    val width = size.width
    val height = size.height
    val centerY = height / 2f

    // Background track
    drawLine(
        color = backgroundColor,
        start = Offset(0f, centerY),
        end = Offset(width, centerY),
        strokeWidth = strokeWidth,
        cap = androidx.compose.ui.graphics.StrokeCap.Round,
    )

    // Progress track
    val progressWidth = width * progress.coerceIn(0f, 1f)
    if (progressWidth > 0f) {
        drawLine(
            color = color,
            start = Offset(0f, centerY),
            end = Offset(progressWidth, centerY),
            strokeWidth = strokeWidth,
            cap = androidx.compose.ui.graphics.StrokeCap.Round,
        )
    }
}
