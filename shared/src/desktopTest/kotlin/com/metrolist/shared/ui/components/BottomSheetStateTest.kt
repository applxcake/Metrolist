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
}
