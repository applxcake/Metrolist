package com.metrolist.shared.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.metrolist.shared.utils.isDesktop
import kotlin.math.roundToInt

@Composable
fun LazyListScrollbar(
    state: LazyListState,
    modifier: Modifier = Modifier,
) {
    var isDragging by remember(state) { mutableStateOf(false) }
    val alpha by animateFloatAsState(
        targetValue = if (isDesktop || state.isScrollInProgress || isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = if (isDesktop) 0 else 400),
        label = "Scrollbar visibility",
    )
    val minThumbLength = with(LocalDensity.current) { 32.dp.toPx() }
    val trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    val thumbColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)

    Canvas(
        modifier =
            modifier
                .width(16.dp)
                .fillMaxHeight()
                .graphicsLayer { this.alpha = alpha }
                .then(
                    if (alpha > 0f) {
                        Modifier.pointerInput(state) {
                            var dragTargetIndex = state.firstVisibleItemIndex.toFloat()
                            detectDragGestures(
                                onDragStart = {
                                    dragTargetIndex = state.firstVisibleItemIndex.toFloat()
                                    isDragging = true
                                },
                                onDragEnd = { isDragging = false },
                                onDragCancel = { isDragging = false },
                            ) { change, dragAmount ->
                                change.consume()
                                scrollbarMetrics(state, size.height.toFloat(), minThumbLength)?.let { metrics ->
                                    val scrollTrackLength = metrics.trackLength - metrics.thumbLength
                                    if (scrollTrackLength > 0f) {
                                        dragTargetIndex =
                                            scrollbarDragTarget(
                                                dragTargetIndex,
                                                dragAmount.y,
                                                state.layoutInfo.totalItemsCount - state.layoutInfo.visibleItemsInfo.size,
                                                scrollTrackLength,
                                            )
                                        state.requestScrollToItem(dragTargetIndex.roundToInt())
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    },
                ),
    ) {
        scrollbarMetrics(state, size.height, minThumbLength)?.let { metrics ->
            val barWidth = 4.dp.toPx()
            val barX = (size.width - barWidth) / 2f
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(barX, 0f),
                size = Size(barWidth, size.height),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
            drawRoundRect(
                color = thumbColor,
                topLeft = Offset(barX, metrics.thumbOffset),
                size = Size(barWidth, metrics.thumbLength),
                cornerRadius = CornerRadius(barWidth / 2f),
            )
        }
    }
}

internal fun scrollbarDragTarget(
    currentIndex: Float,
    dragAmount: Float,
    maxIndex: Int,
    scrollTrackLength: Float,
): Float {
    if (maxIndex <= 0 || scrollTrackLength <= 0f) return 0f
    return (currentIndex + dragAmount * maxIndex / scrollTrackLength).coerceIn(0f, maxIndex.toFloat())
}

private data class ScrollbarMetrics(
    val thumbOffset: Float,
    val thumbLength: Float,
    val trackLength: Float,
    val maxScroll: Float,
)

private fun scrollbarMetrics(
    state: LazyListState,
    trackLength: Float,
    minThumbLength: Float,
): ScrollbarMetrics? {
    val indicator = state.scrollIndicatorState ?: return null
    if (indicator.contentSize <= indicator.viewportSize || trackLength <= 0f) return null

    val maxScroll = (indicator.contentSize - indicator.viewportSize).toFloat()
    val thumbLength =
        (trackLength * indicator.viewportSize / indicator.contentSize)
            .coerceIn(minThumbLength.coerceAtMost(trackLength), trackLength)
    val scrollTrackLength = trackLength - thumbLength

    return ScrollbarMetrics(
        thumbOffset = indicator.scrollOffset.coerceIn(0, maxScroll.toInt()) / maxScroll * scrollTrackLength,
        thumbLength = thumbLength,
        trackLength = trackLength,
        maxScroll = maxScroll,
    )
}
