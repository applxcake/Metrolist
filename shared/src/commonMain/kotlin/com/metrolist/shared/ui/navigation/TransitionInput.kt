package com.metrolist.shared.ui.navigation

import androidx.compose.animation.core.Transition
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics

internal fun <T> transitionAcceptsInput(
    current: T,
    target: T,
    visible: T,
    running: Boolean,
): Boolean = current == visible && target == visible && !running

fun <T> Transition<T>.acceptsInput(visible: T): Boolean = transitionAcceptsInput(currentState, targetState, visible, isRunning)

/** Consume input before children see it, including gestures already held when a transition starts. */
fun Modifier.blockInput(blocked: Boolean): Modifier =
    then(if (blocked) Modifier.clearAndSetSemantics {} else Modifier)
        .onPreviewKeyEvent { blocked }
        .pointerInput(blocked) {
            if (blocked) {
                awaitPointerEventScope {
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        }
