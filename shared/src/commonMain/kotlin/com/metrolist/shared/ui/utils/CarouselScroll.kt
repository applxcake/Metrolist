package com.metrolist.shared.ui.utils

import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import kotlinx.coroutines.launch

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
    }.mouseDragScroll(
        state = state,
        horizontal = true,
        reverseDirection = layoutDirection == LayoutDirection.Rtl,
        flingBehavior = flingBehavior,
    ).desktopArrowScroll(state, horizontal = true)
}
