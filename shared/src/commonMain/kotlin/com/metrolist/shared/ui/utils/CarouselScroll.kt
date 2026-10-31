package com.metrolist.shared.ui.utils

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlin.math.absoluteValue

@Composable
fun Modifier.carouselScroll(
    state: ScrollableState,
    flingBehavior: FlingBehavior? = null,
): Modifier {
    val layoutDirection = LocalLayoutDirection.current
    val wheelScope = rememberCoroutineScope()

    return mouseWheelScroll(horizontal = true) { delta ->
        if ((delta > 0f && state.canScrollForward) || (delta < 0f && state.canScrollBackward)) {
            wheelScope.launch { state.scroll(MutatePriority.UserInput) { scrollBy(delta) } }
            delta
        } else {
            0f
        }
    }.pointerInput(state, layoutDirection, flingBehavior) {
        coroutineScope {
            val pointerScope: CoroutineScope = this
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (down.type != PointerType.Mouse || !currentEvent.buttons.isPrimaryPressed) return@awaitEachGesture

                val deltas = Channel<Float>(Channel.UNLIMITED)
                pointerScope.launch {
                    state.scroll(MutatePriority.UserInput) {
                        var dragged = false
                        for (delta in deltas) {
                            dragged = true
                            scrollBy(if (layoutDirection == LayoutDirection.Rtl) delta else -delta)
                        }
                        if (dragged && flingBehavior != null) {
                            with(flingBehavior) { performFling(0f) }
                        }
                    }
                }
                try {
                    var accumulatedDelta = 0f
                    var dragging = false
                    while (true) {
                        val change =
                            awaitPointerEvent(PointerEventPass.Initial)
                                .changes
                                .firstOrNull { it.id == down.id }
                                ?: break
                        if (!change.pressed) break

                        val delta = change.positionChange().x
                        if (dragging) {
                            if (delta != 0f) {
                                change.consume()
                                deltas.trySend(delta)
                            }
                        } else {
                            accumulatedDelta += delta
                            if (accumulatedDelta.absoluteValue >= viewConfiguration.touchSlop) {
                                dragging = true
                                change.consume()
                                deltas.trySend(
                                    accumulatedDelta -
                                        if (accumulatedDelta > 0f) {
                                            viewConfiguration.touchSlop
                                        } else {
                                            -viewConfiguration.touchSlop
                                        },
                                )
                            }
                        }
                    }
                } finally {
                    deltas.close()
                }
            }
        }
    }.desktopArrowScroll(state, horizontal = true)
}
