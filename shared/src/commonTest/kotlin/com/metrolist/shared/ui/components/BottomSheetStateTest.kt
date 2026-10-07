package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BottomSheetStateTest {
    private val frameClock =
        object : MonotonicFrameClock {
            private var frame = 0L

            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                delay(16)
                frame += 16_000_000L
                return onFrame(frame)
            }
        }

    @Test
    fun expensiveContentIsActiveOnlyAfterExpansionFinishesAndWhileNotDragging() =
        runTest(frameClock) {
            val position = Animatable(100.dp, Dp.VectorConverter).apply { updateBounds(0.dp, 900.dp) }
            val state = BottomSheetState(DraggableState {}, this, position, {}, 100.dp)
            assertFalse(state.isSettledExpanded)
            state.expandSoft()
            runCurrent()
            assertFalse(state.isSettledExpanded)
            advanceUntilIdle()
            assertTrue(state.isSettledExpanded)

            state.isDragging = true
            assertFalse(state.isSettledExpanded)
            state.isDragging = false
            assertTrue(state.isSettledExpanded)

            state.collapseSoft()
            runCurrent()
            assertFalse(state.isSettledExpanded)
            advanceUntilIdle()
            assertTrue(state.isCollapsed)
            assertFalse(state.isSettledExpanded)
        }

    @Test
    fun nearlyExpandedSheetDoesNotOccludeTheContentBehindIt() =
        runTest {
            val position = Animatable(899.75.dp, Dp.VectorConverter).apply { updateBounds(0.dp, 900.dp) }
            val state = BottomSheetState(DraggableState {}, this, position, {}, 100.dp)
            assertTrue(state.isExpanded)
            assertFalse(state.isSettledExpanded)
            position.snapTo(900.dp)
            assertTrue(state.isSettledExpanded)
            state.isDragging = true
            assertFalse(state.isSettledExpanded)
        }

    @Test
    fun systemBarResizePreservesDragProgressInsteadOfReturningToExpandedAnchor() =
        runTest {
            val position = Animatable(500.dp, Dp.VectorConverter).apply { updateBounds(0.dp, 900.dp) }
            val state = BottomSheetState(DraggableState {}, this, position, {}, 100.dp)
            state.isDragging = true
            assertEquals(0.5f, state.progress)
            state.updateBounds(0.dp, 850.dp, 150.dp, EXPANDED_ANCHOR)
            assertEquals(0.5f, state.progress)
            assertEquals(500.dp, state.value)
            assertTrue(!state.isExpanded)
            state.isDragging = false
            position.snapTo(150.dp)
            state.updateBounds(0.dp, 900.dp, 180.dp, COLLAPSED_ANCHOR)
            assertTrue(state.isCollapsed)
            assertEquals(180.dp, state.value)
        }

    @Test
    fun collapseContinuesToItsNewAnchorWhenSystemBarsResizeTheWindow() =
        runTest(frameClock) {
            val position = Animatable(900.dp, Dp.VectorConverter).apply { updateBounds(0.dp, 900.dp) }
            var anchor = EXPANDED_ANCHOR
            val state = BottomSheetState(DraggableState {}, this, position, { anchor = it }, 100.dp)
            state.collapseSoft()
            runCurrent()
            launch { state.updateBounds(0.dp, 850.dp, 150.dp, anchor) }
            advanceUntilIdle()
            assertEquals(COLLAPSED_ANCHOR, anchor)
            assertTrue(state.isCollapsed)
            assertEquals(150.dp, state.value)
        }

    @Test
    fun resizingDuringDismissalStillCompletesItsPlaybackCleanupOnce() =
        runTest(frameClock) {
            val position = Animatable(100.dp, Dp.VectorConverter).apply { updateBounds(0.dp, 900.dp) }
            var anchor = COLLAPSED_ANCHOR
            var completions = 0
            val state = BottomSheetState(DraggableState {}, this, position, { anchor = it }, 100.dp)
            state.dismiss { completions++ }
            runCurrent()
            launch { state.updateBounds(0.dp, 850.dp, 150.dp, anchor) }
            advanceUntilIdle()
            assertTrue(state.isDismissed)
            assertEquals(1, completions)
        }

    @Test
    fun idleSheetBetweenAnchorsSettlesOnItsAnchorAfterRotation() =
        runTest {
            val position = Animatable(260.dp, Dp.VectorConverter).apply { updateBounds(0.dp, 400.dp) }
            val state = BottomSheetState(DraggableState {}, this, position, {}, 100.dp)
            state.updateBounds(0.dp, 900.dp, 80.dp, COLLAPSED_ANCHOR)
            assertTrue(state.isCollapsed)
            position.snapTo(300.dp)
            state.updateBounds(0.dp, 900.dp, 80.dp, COLLAPSED_ANCHOR)
            assertEquals(80.dp, state.value)
        }
}
