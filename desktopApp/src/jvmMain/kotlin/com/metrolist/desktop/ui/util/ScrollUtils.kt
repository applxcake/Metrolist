/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalFoundationApi::class)

package com.metrolist.desktop.ui.util

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.launch

@Composable
internal fun Modifier.bringIntoViewOnFocus(): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    return bringIntoViewRequester(requester).onFocusChanged {
        if (it.isFocused) scope.launch { requester.bringIntoView() }
    }
}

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
