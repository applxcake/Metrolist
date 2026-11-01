package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BottomSheetStateTest {
    @Test
    fun openingSheetRetainsItsTargetWhileBetweenAnchorsAndAfterResizing() =
        runTest {
            val clock = BroadcastFrameClock()
            val animation = Animatable(64.dp, Dp.VectorConverter).apply { updateBounds(0.dp, 800.dp) }
            val state =
                BottomSheetState(
                    draggableState = DraggableState {},
                    coroutineScope = CoroutineScope(backgroundScope.coroutineContext + clock),
                    animatable = animation,
                    onAnchorChanged = {},
                    initialCollapsedBound = 64.dp,
                    initialAnchor = COLLAPSED_ANCHOR,
                )
            state.expand(tween(1000))
            runCurrent()
            clock.sendFrame(0)
            runCurrent()
            clock.sendFrame(500_000_000)
            runCurrent()
            assertTrue(state.value > state.collapsedBound)
            assertFalse(state.isExpanded)
            assertEquals(EXPANDED_ANCHOR, state.targetAnchor)
            state.updateBounds(0.dp, 1000.dp, 80.dp, state.targetAnchor)
            assertEquals(EXPANDED_ANCHOR, state.targetAnchor)
            assertTrue(state.value > state.collapsedBound)
            assertFalse(state.isExpanded)
            state.collapse(tween(1000))
            assertEquals(COLLAPSED_ANCHOR, state.targetAnchor)
        }

    @Test
    fun settledPlayerAndQueueFollowRepeatedRotations() =
        runTest {
            for (anchor in listOf(EXPANDED_ANCHOR, COLLAPSED_ANCHOR, DISMISSED_ANCHOR)) {
                val animation = Animatable(0.dp, Dp.VectorConverter).apply { updateBounds(0.dp, 800.dp) }
                val state =
                    BottomSheetState(
                        draggableState = DraggableState {},
                        coroutineScope = backgroundScope,
                        animatable = animation,
                        onAnchorChanged = {},
                        initialCollapsedBound = 104.dp,
                        initialAnchor = anchor,
                    )
                repeat(3) {
                    state.updateBounds(0.dp, 360.dp, 0.dp, anchor)
                    assertEquals(if (anchor == EXPANDED_ANCHOR) 360.dp else 0.dp, state.value)
                    state.updateBounds(0.dp, 800.dp, 104.dp, anchor)
                    assertEquals(
                        when (anchor) {
                            EXPANDED_ANCHOR -> 800.dp
                            COLLAPSED_ANCHOR -> 104.dp
                            else -> 0.dp
                        },
                        state.value,
                    )
                    assertEquals(anchor, state.targetAnchor)
                }
            }
        }

    @Test
    fun cancelledDragResumesAtCurrentAnchorAfterRotation() =
        runTest {
            for (anchor in listOf(EXPANDED_ANCHOR, COLLAPSED_ANCHOR)) {
                val clock = BroadcastFrameClock()
                val initialValue = if (anchor == EXPANDED_ANCHOR) 360.dp else 64.dp
                val animation = Animatable(initialValue, Dp.VectorConverter).apply { updateBounds(0.dp, 360.dp) }
                val state =
                    BottomSheetState(
                        draggableState = DraggableState {},
                        coroutineScope = CoroutineScope(backgroundScope.coroutineContext + clock),
                        animatable = animation,
                        onAnchorChanged = {},
                        initialCollapsedBound = 64.dp,
                        initialAnchor = anchor,
                    )
                state.isDragging = true
                animation.snapTo(initialValue - 20.dp)
                state.updateBounds(0.dp, 800.dp, 104.dp, anchor)
                state.isDragging = false
                state.resumeAnimation()
                runCurrent()
                repeat(120) { frame ->
                    clock.sendFrame(frame * 16_666_667L)
                    runCurrent()
                }
                assertEquals(if (anchor == EXPANDED_ANCHOR) 800.dp else 104.dp, state.value)
                assertEquals(anchor, state.targetAnchor)
                assertEquals(anchor == EXPANDED_ANCHOR, state.isSettledExpanded)
                assertEquals(anchor == COLLAPSED_ANCHOR, state.isCollapsed)
            }
        }
}
