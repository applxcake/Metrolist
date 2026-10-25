package com.metrolist.desktop.window

import androidx.compose.ui.window.WindowPlacement
import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerFullscreenPlacementTest {
    @Test
    fun exitingPlayerFullscreenRestoresThePreviousWindowPlacement() {
        val placement = PlayerFullscreenPlacement()

        for (before in WindowPlacement.entries) {
            placement.enter(before)
            assertEquals(before, placement.exit(WindowPlacement.Floating))
        }
        assertEquals(WindowPlacement.Maximized, placement.exit(WindowPlacement.Maximized))
    }

    @Test
    fun nativeFullscreenExitCancelsPlayerFullscreenRestoration() {
        val placement = PlayerFullscreenPlacement()
        placement.enter(WindowPlacement.Fullscreen)
        placement.cancel()
        assertEquals(WindowPlacement.Floating, placement.exit(WindowPlacement.Floating))
    }
}
