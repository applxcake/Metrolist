package com.metrolist.shared.ui.components

import androidx.compose.foundation.MutatePriority
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.BroadcastFrameClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalMaterial3Api::class, ExperimentalCoroutinesApi::class)
class ModalSheetStateTest {
    @Test
    fun dragCancelsAnimationAndDefersResizeUntilRelease() =
        runTest {
            val clock = BroadcastFrameClock()
            val state = state(SheetValue.Hidden)
            val opening = backgroundScope.launch(clock) { state.show() }
            frames(clock, 5)
            assertTrue(state.offset > 500f)
            val release = CompletableDeferred<Unit>()
            val dragging =
                backgroundScope.launch(clock) {
                    state.drag(MutatePriority.UserInput) {
                        dragBy(550f - state.offset)
                        state.updateBounds(800f, 300f)
                        assertTrue(state.anchorsState.anchors.hasPositionFor(SheetValue.PartiallyExpanded))
                        release.await()
                    }
                    state.settle(0f)
                }
            runCurrent()
            assertTrue(opening.isCancelled)
            val draggedOffset = state.offset
            release.complete(Unit)
            runCurrent()
            assertFalse(state.anchorsState.anchors.hasPositionFor(SheetValue.PartiallyExpanded))
            assertEquals(draggedOffset, state.offset)
            frames(clock)
            assertTrue(dragging.isCompleted)
            assertEquals(SheetValue.Expanded, state.anchorsState.settledValue)
            assertEquals(500f, state.offset)
        }

    @Test
    fun resizeRemovingPartialAnchorWaitsForOpeningAnimation() =
        runTest {
            val clock = BroadcastFrameClock()
            val state = state(SheetValue.Hidden)
            val opening = backgroundScope.launch(clock) { state.show() }
            frames(clock, 5)
            state.updateBounds(800f, 300f)
            assertTrue(state.anchorsState.anchors.hasPositionFor(SheetValue.PartiallyExpanded))
            frames(clock)
            assertTrue(opening.isCompleted)
            assertFalse(state.anchorsState.anchors.hasPositionFor(SheetValue.PartiallyExpanded))
            assertEquals(SheetValue.Expanded, state.anchorsState.settledValue)
            assertEquals(500f, state.offset)
        }

    @Test
    fun replacingAnimationKeepsOwnershipOfDeferredBounds() =
        runTest {
            val clock = BroadcastFrameClock()
            val state = state(SheetValue.Hidden)
            val opening = backgroundScope.launch(clock) { state.show() }
            frames(clock, 5)
            val expanding = backgroundScope.launch(clock) { state.expand() }
            runCurrent()
            assertTrue(opening.isCancelled)
            state.updateBounds(1200f, 1100f)
            assertEquals(200f, state.anchorsState.anchors.positionOf(SheetValue.Expanded))
            frames(clock)
            assertTrue(expanding.isCompleted)
            assertEquals(SheetValue.Expanded, state.anchorsState.settledValue)
            assertEquals(100f, state.offset)
        }

    @Test
    fun rejectedDismissalReturnsToVisibleAnchorAndHideReturnsFalse() =
        runTest {
            val clock = BroadcastFrameClock()
            val state = state(SheetValue.PartiallyExpanded) { it != SheetValue.Hidden }
            assertFalse(state.hide())
            assertEquals(500f, state.offset)
            state.scrollBy(500f)
            val settling = backgroundScope.launch(clock) { state.settle(0f) }
            frames(clock)
            assertTrue(settling.isCompleted)
            assertEquals(SheetValue.PartiallyExpanded, state.anchorsState.settledValue)
            assertEquals(500f, state.offset)
            assertTrue(state.isVisible)
        }

    @Test
    fun wheelBurstSettlesAndDismissesOnlyAfterItsLastEvent() =
        runTest {
            val clock = BroadcastFrameClock()
            val scope = CoroutineScope(backgroundScope.coroutineContext + clock)
            val state = state(SheetValue.PartiallyExpanded)
            var dismissals = 0
            state.scrollWheelBy(400f, scope) { dismissals++ }
            advanceTimeBy(100)
            state.scrollWheelBy(100f, scope) { dismissals++ }
            advanceTimeBy(100)
            runCurrent()
            assertEquals(0, dismissals)
            // Even a final event clamped at the hidden anchor must still settle and dismiss.
            state.scrollWheelBy(100f, scope) { dismissals++ }
            frames(clock)
            assertEquals(1, dismissals)
            assertEquals(SheetValue.Hidden, state.anchorsState.settledValue)
            assertFalse(state.isVisible)
        }

    @Test
    fun rejectedWheelDismissalSettlesBackWithoutDismissCallback() =
        runTest {
            val clock = BroadcastFrameClock()
            val state = state(SheetValue.PartiallyExpanded) { it != SheetValue.Hidden }
            var dismissals = 0
            state.scrollWheelBy(500f, CoroutineScope(backgroundScope.coroutineContext + clock)) { dismissals++ }
            frames(clock)
            assertEquals(0, dismissals)
            assertEquals(SheetValue.PartiallyExpanded, state.anchorsState.settledValue)
            assertEquals(500f, state.offset)
        }

    @Test
    fun dragCancelsPendingWheelSettling() =
        runTest {
            val clock = BroadcastFrameClock()
            val state = state(SheetValue.PartiallyExpanded)
            var dismissals = 0
            state.scrollWheelBy(400f, CoroutineScope(backgroundScope.coroutineContext + clock)) { dismissals++ }
            val release = CompletableDeferred<Unit>()
            val dragging =
                backgroundScope.launch(clock) {
                    state.drag(MutatePriority.UserInput) {
                        dragBy(-300f)
                        release.await()
                    }
                    state.settle(0f)
                }
            runCurrent()
            frames(clock)
            assertTrue(dragging.isActive)
            assertEquals(600f, state.offset)
            assertEquals(0, dismissals)
            release.complete(Unit)
            frames(clock)
            assertTrue(dragging.isCompleted)
        }

    private fun state(
        initial: SheetValue,
        confirm: (SheetValue) -> Boolean = { true },
    ) = ModalSheetState(initial, SheetValue.entries.toSet(), density = 1f, confirmValueChange = confirm)
        .apply { updateBounds(1000f, 800f) }

    private suspend fun TestScope.frames(
        clock: BroadcastFrameClock,
        count: Int = 180,
    ) {
        repeat(count) {
            runCurrent()
            clock.sendFrame(currentTime * 1_000_000)
            runCurrent()
            advanceTimeBy(16)
        }
        runCurrent()
    }
}
