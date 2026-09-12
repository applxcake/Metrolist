package com.metrolist.shared.ui.components
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs

@Composable
fun SwipeGestureHandler(
    onSwipeLeft: () -> Unit,
    onSwipeRight: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val layoutDirection = LocalLayoutDirection.current
    var dragAmount by remember { mutableFloatStateOf(0f) }
    var thresholdReached by remember { mutableStateOf(false) }
    val autoSwipeThreshold = with(LocalDensity.current) { 64.dp.toPx() }
    val swipeOverlayColor = MaterialTheme.colorScheme.primary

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
                .clipToBounds()
                .drawWithContent {
                    drawContent()
                    if (dragAmount != 0f) {
                        val overlayWidth = abs(dragAmount).coerceAtMost(size.width)
                        drawRect(
                            color = swipeOverlayColor,
                            topLeft = Offset(if (dragAmount < 0f) size.width - overlayWidth else 0f, 0f),
                            size = size.copy(width = overlayWidth),
                            alpha = if (thresholdReached) 0.28f else 0.16f,
                        )
                    }
                }.pointerInput(enabled, autoSwipeThreshold) {
                    if (enabled) {
                        detectHorizontalDragGestures(
                            onDragStart = { _ ->
                                dragAmount = 0f
                                thresholdReached = false
                            },
                            onDragEnd = {
                                when {
                                    dragAmount >= autoSwipeThreshold -> {
                                        if (layoutDirection == LayoutDirection.Rtl) onSwipeLeft() else onSwipeRight()
                                    }

                                    dragAmount <= -autoSwipeThreshold -> {
                                        if (layoutDirection == LayoutDirection.Rtl) onSwipeRight() else onSwipeLeft()
                                    }
                                }
                                dragAmount = 0f
                                thresholdReached = false
                            },
                            onDragCancel = {
                                dragAmount = 0f
                                thresholdReached = false
                            },
                        ) { _, delta ->
                            val newAmount = dragAmount + delta
                            dragAmount = newAmount
                            thresholdReached = abs(newAmount) >= autoSwipeThreshold
                        }
                    }
                },
    ) {
        content()
    }
}
