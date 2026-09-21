package com.metrolist.shared.ui.components

import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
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
    val currentOnSwipeLeft by rememberUpdatedState(onSwipeLeft)
    val currentOnSwipeRight by rememberUpdatedState(onSwipeRight)
    var dragAmount by remember { mutableFloatStateOf(0f) }
    val autoSwipeThreshold = with(LocalDensity.current) { 64.dp.toPx() }
    val swipeOverlayColor = MaterialTheme.colorScheme.primary
    val draggableState = rememberDraggableState { dragAmount += it }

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
                            alpha = if (abs(dragAmount) >= autoSwipeThreshold) 0.28f else 0.16f,
                        )
                    }
                }.draggable(
                    state = draggableState,
                    orientation = Orientation.Horizontal,
                    enabled = enabled,
                    onDragStarted = { dragAmount = 0f },
                    onDragStopped = {
                        when {
                            dragAmount >= autoSwipeThreshold -> {
                                if (layoutDirection == LayoutDirection.Rtl) currentOnSwipeLeft() else currentOnSwipeRight()
                            }

                            dragAmount <= -autoSwipeThreshold -> {
                                if (layoutDirection == LayoutDirection.Rtl) currentOnSwipeRight() else currentOnSwipeLeft()
                            }
                        }
                        dragAmount = 0f
                    },
                ),
    ) {
        content()
    }
}
