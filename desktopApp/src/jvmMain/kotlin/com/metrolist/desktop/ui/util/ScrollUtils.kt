/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalFoundationApi::class)

package com.metrolist.desktop.ui.util

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput

internal fun Modifier.horizontalWheelScroll(state: ScrollableState): Modifier =
    pointerInput(state) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull() ?: continue
                val delta = change.scrollDelta

                if (delta.x == 0f && delta.y == 0f) continue
                // if shift is pressed, it will scroll horizontally as it should be.
                if (event.keyboardModifiers.isShiftPressed) {
                    val horizontalDelta = if (delta.x != 0f) delta.x else delta.y
                    if (horizontalDelta != 0f) {
                        val consumed = state.dispatchRawDelta(horizontalDelta * 48f)
                        if (consumed != 0f) change.consume()
                    }
                }
            }
        }
    }
