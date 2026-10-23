package com.metrolist.android.ui

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.metrolist.android.LocalPlayerExpanded
import com.metrolist.shared.ui.LocalIsTv

internal val LocalTvAppHasFocus = staticCompositionLocalOf<() -> Boolean> { { false } }

@Composable
internal fun TvNavigationFocus(
    requestInitialFocus: Boolean,
    content: @Composable () -> Unit,
) {
    if (!LocalIsTv.current) {
        content()
        return
    }
    val focusRequester = remember { FocusRequester() }
    var initialFocusRequested by remember { mutableStateOf(false) }
    val appHasFocus = LocalTvAppHasFocus.current()
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val active = lifecycleState == Lifecycle.State.RESUMED && !LocalPlayerExpanded.current
    LaunchedEffect(active, requestInitialFocus, appHasFocus, windowFocused) {
        if (active && windowFocused && (!appHasFocus || (requestInitialFocus && !initialFocusRequested))) {
            // Loading and navigation transitions may not have placed a focus target yet.
            do {
                withFrameNanos { }
            } while (!focusRequester.requestFocus())
            initialFocusRequested = true
        }
    }
    Box(
        Modifier
            .fillMaxSize()
            .focusRequester(focusRequester)
            .focusGroup(),
    ) {
        content()
    }
}
