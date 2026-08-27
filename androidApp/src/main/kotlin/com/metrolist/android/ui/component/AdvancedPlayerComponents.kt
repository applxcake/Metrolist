/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.component

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import timber.log.Timber
import kotlin.math.exp
import kotlin.math.roundToInt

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
