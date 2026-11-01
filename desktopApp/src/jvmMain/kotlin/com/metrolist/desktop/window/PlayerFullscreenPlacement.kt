package com.metrolist.desktop.window

import androidx.compose.ui.window.WindowPlacement

internal class PlayerFullscreenPlacement {
    private var previous: WindowPlacement? = null

    fun toggle(
        from: WindowPlacement,
        playerFullscreen: Boolean,
        hasTrack: Boolean,
        fallback: WindowPlacement,
    ): WindowPlacement {
        if (playerFullscreen || from == WindowPlacement.Fullscreen) {
            val restore = if (from == WindowPlacement.Fullscreen) previous ?: fallback else from
            cancel()
            return restore.takeUnless { it == WindowPlacement.Fullscreen } ?: WindowPlacement.Floating
        }
        if (!hasTrack) return from
        previous = from
        return WindowPlacement.Fullscreen
    }

    fun cancel() {
        previous = null
    }
}
