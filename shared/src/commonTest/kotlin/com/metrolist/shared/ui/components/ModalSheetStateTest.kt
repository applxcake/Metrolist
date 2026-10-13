package com.metrolist.shared.ui.components

import androidx.compose.foundation.MutatePriority
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SheetValue
import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.CompletableDeferred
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalCoroutinesApi::class)
class ModalSheetStateTest {
    private val frameClock =
        object : MonotonicFrameClock {
            private var frame = 0L

            override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
                delay(16)
                frame += 16_000_000L
                return onFrame(frame)
            }
        }

    private fun state(
        initialValue: SheetValue = SheetValue.Hidden,
        confirm: (SheetValue) -> Boolean = { true },
    ) = ModalSheetState(initialValue, setOf(SheetValue.Hidden, SheetValue.PartiallyExpanded, SheetValue.Expanded), 1f, confirm)
        .apply { updateBounds(900f, 800f) }

    @Test
    fun resizingTallContentDuringDragDoesNotLeaveAnimationRunning() =
        runTest(frameClock) {
            val state = state(SheetValue.PartiallyExpanded)
            val release = CompletableDeferred<Unit>()
            val drag =
                launch {
                    state.drag(MutatePriority.UserInput) {
                        dragBy(-300f)
                        release.await()
                    }
                }
            runCurrent()
            val originalAnchors = state.anchorsState.anchors
            state.updateBounds(900f, 850f)
            state.updateBounds(900f, 900f)
            assertEquals(originalAnchors, state.anchorsState.anchors)
            assertEquals(150f, state.offset)
            release.complete(Unit)
            drag.join()
            assertEquals(0f, state.anchorsState.anchors.positionOf(SheetValue.Expanded))
            assertEquals(150f, state.offset)
            state.settle(-1000f)
            assertEquals(SheetValue.Expanded, state.anchorsState.settledValue)
            assertFalse(state.isAnimationRunning)
            state.hide()
            assertFalse(state.isVisible)
        }

    @Test
    fun firstDragInterruptsOpeningBeforeHiddenStateHasSettled() =
        runTest(frameClock) {
            val state = state()
            val opening = launch { state.show() }
            runCurrent()
            assertTrue(state.isAnimationRunning)
            assertEquals(SheetValue.Hidden, state.anchorsState.settledValue)
            state.drag(MutatePriority.UserInput) { dragBy(-700f) }
            state.settle(-1000f)
            opening.join()
            assertTrue(opening.isCancelled)
            assertEquals(SheetValue.Expanded, state.anchorsState.settledValue)
            assertFalse(state.isAnimationRunning)
        }

    @Test
    fun scrollingContentAlsoInterruptsOpening() =
        runTest(frameClock) {
            val state = state()
            val opening = launch { state.show() }
            runCurrent()
            assertEquals(-700f, state.scrollBy(-700f))
            state.updateBounds(850f, 850f)
            state.settle(-1000f)
            advanceUntilIdle()
            assertTrue(opening.isCancelled)
            assertEquals(SheetValue.Expanded, state.anchorsState.settledValue)
            assertEquals(0f, state.offset)
            assertFalse(state.isAnimationRunning)
        }

    @Test
    fun rawScrollWithoutAFlingDoesNotHoldFutureGeometryUpdates() =
        runTest {
            val state = state(SheetValue.PartiallyExpanded)
            state.scrollBy(-100f)
            state.updateBounds(900f, 900f)
            assertEquals(0f, state.anchorsState.anchors.positionOf(SheetValue.Expanded))
            assertFalse(state.isAnimationRunning)
        }

    @Test
    fun cancelledDragAppliesPendingGeometryAndRemainsInteractive() =
        runTest(frameClock) {
            val state = state(SheetValue.PartiallyExpanded)
            val drag =
                launch {
                    state.drag(MutatePriority.UserInput) {
                        dragBy(-100f)
                        CompletableDeferred<Unit>().await()
                    }
                }
            runCurrent()
            state.updateBounds(600f, 600f)
            drag.cancel()
            drag.join()
            assertEquals(600f, state.anchorsState.anchors.positionOf(SheetValue.Hidden))
            assertFalse(state.isAnimationRunning)
            state.expand()
            assertEquals(0f, state.offset)
            state.hide()
            assertFalse(state.isVisible)
        }

    @Test
    fun backDismissesExpandedSheetInOneTransitionAndRespectsBusyVeto() =
        runTest(frameClock) {
            var busy = false
            val state = state(SheetValue.Expanded) { !busy || it != SheetValue.Hidden }
            busy = true
            state.hide()
            assertEquals(SheetValue.Expanded, state.anchorsState.settledValue)
            busy = false
            state.hide()
            assertEquals(SheetValue.Hidden, state.anchorsState.settledValue)
            assertFalse(state.isAnimationRunning)
        }

    @Test
    fun openingWaitsForMeasurementAndCanRetargetWhenPartialAnchorDisappears() =
        runTest(frameClock) {
            val state =
                ModalSheetState(
                    SheetValue.Hidden,
                    setOf(SheetValue.Hidden, SheetValue.PartiallyExpanded, SheetValue.Expanded),
                    1f,
                )
            launch { state.show() }
            runCurrent()
            assertTrue(state.offset.isNaN())
            state.updateBounds(900f, 800f)
            runCurrent()
            state.updateBounds(900f, 300f)
            advanceUntilIdle()
            assertEquals(SheetValue.Expanded, state.anchorsState.settledValue)
            assertEquals(600f, state.offset)
            assertFalse(state.isAnimationRunning)
        }

    @Test
    fun dismissalVetoDuringOpeningDoesNotReportSuccessWhileStillHidden() =
        runTest(frameClock) {
            val state = state { it != SheetValue.Hidden }
            launch { state.show() }
            runCurrent()
            assertEquals(SheetValue.Hidden, state.anchorsState.settledValue)
            assertFalse(state.hide())
            advanceUntilIdle()
            assertTrue(state.isVisible)
        }

    @Test
    fun shortContentAndExpandedOnlySheetsDoNotGetAPartialAnchor() =
        runTest(frameClock) {
            val short = state().apply { updateBounds(900f, 300f) }
            short.show()
            assertEquals(SheetValue.Expanded, short.anchorsState.settledValue)
            assertEquals(600f, short.offset)
            val expandedOnly = ModalSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded), 1f)
            expandedOnly.updateBounds(900f, 800f)
            expandedOnly.show()
            assertEquals(SheetValue.Expanded, expandedOnly.anchorsState.settledValue)
            assertEquals(100f, expandedOnly.offset)
        }
}
