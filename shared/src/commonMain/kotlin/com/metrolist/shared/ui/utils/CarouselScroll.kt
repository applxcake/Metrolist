package com.metrolist.shared.ui.utils

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

@Composable
fun Modifier.carouselScroll(state: ScrollableState): Modifier {
    val layoutDirection = LocalLayoutDirection.current

    return pointerInput(state, layoutDirection) {
        coroutineScope {
            val pointerScope: CoroutineScope = this
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (down.type != PointerType.Mouse || !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture

                val deltas = Channel<Float>(Channel.UNLIMITED)
                pointerScope.launch {
                    state.scroll(MutatePriority.UserInput) {
                        for (delta in deltas) scrollBy(if (layoutDirection == LayoutDirection.Rtl) delta else -delta)
                    }
                }
                try {
                    val drag =
                        awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                            change.consume()
                            deltas.trySend(overSlop)
                        }
                    if (drag != null) {
                        horizontalDrag(drag.id) { change ->
                            val delta = change.positionChange().x
                            if (delta != 0f) {
                                change.consume()
                                deltas.trySend(delta)
                            }
                        }
                    }
                } finally {
                    deltas.close()
                }
            }
        }
    }
}
