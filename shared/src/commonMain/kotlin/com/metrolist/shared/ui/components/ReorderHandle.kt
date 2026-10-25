package com.metrolist.shared.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Marks every touch that starts on a reorder drag handle as handled. The row that contains the handle then does not
 * see it as a tap or a long press, so holding the handle drags the row instead of playing it or opening select mode.
 * Add it after the drag handle modifier; scrolling that starts on the handle still works.
 */
fun Modifier.consumeReorderHandleTouches(): Modifier =
    pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false).consume()
            waitForUpOrCancellation()
        }
    }
