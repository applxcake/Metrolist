package com.metrolist.desktop.window

import androidx.compose.ui.window.WindowPlacement

internal class PlayerFullscreenPlacement {
    private var previous: WindowPlacement? = null

    fun enter(from: WindowPlacement) {
        previous = from
    }

    fun exit(fallback: WindowPlacement): WindowPlacement = (previous ?: fallback).also { previous = null }

    fun cancel() {
        previous = null
    }
}
