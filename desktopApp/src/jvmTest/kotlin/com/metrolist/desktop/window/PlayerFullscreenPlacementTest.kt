package com.metrolist.desktop.window

import androidx.compose.ui.window.WindowPlacement
import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerFullscreenPlacementTest {
    @Test
    fun exitingPlayerFullscreenRestoresThePreviousWindowPlacement() {
        val placement = PlayerFullscreenPlacement()

        for (before in listOf(WindowPlacement.Floating, WindowPlacement.Maximized)) {
            assertEquals(WindowPlacement.Fullscreen, placement.toggle(before, false, true, WindowPlacement.Floating))
            assertEquals(before, placement.toggle(WindowPlacement.Fullscreen, true, true, WindowPlacement.Floating))
        }
        assertEquals(
            WindowPlacement.Floating,
            placement.toggle(WindowPlacement.Fullscreen, false, true, WindowPlacement.Floating),
        )
    }

    @Test
    fun restoredNativeFullscreenExitsWithOrWithoutALoadedTrack() {
        for (hasTrack in listOf(true, false)) {
            for (fallback in listOf(WindowPlacement.Floating, WindowPlacement.Maximized)) {
                val placement = PlayerFullscreenPlacement()
                val restored = placement.toggle(WindowPlacement.Fullscreen, false, hasTrack, fallback)
                assertEquals(fallback, restored)
                assertEquals(WindowPlacement.Fullscreen, placement.toggle(restored, false, true, fallback))
                assertEquals(fallback, placement.toggle(WindowPlacement.Fullscreen, true, true, fallback))
            }
        }
    }

    @Test
    fun fullscreenCannotBeAnExitDestination() {
        val placement = PlayerFullscreenPlacement()
        assertEquals(
            WindowPlacement.Floating,
            placement.toggle(WindowPlacement.Fullscreen, false, true, WindowPlacement.Fullscreen),
        )
    }

    @Test
    fun nativeFullscreenExitCancelsPlayerFullscreenRestoration() {
        val placement = PlayerFullscreenPlacement()
        placement.toggle(WindowPlacement.Maximized, false, true, WindowPlacement.Floating)
        placement.cancel()
        assertEquals(
            WindowPlacement.Floating,
            placement.toggle(WindowPlacement.Fullscreen, false, true, WindowPlacement.Floating),
        )
    }

    @Test
    fun toggleAfterNativeExitClearsPlayerFullscreenWithoutReopeningIt() {
        val placement = PlayerFullscreenPlacement()
        placement.toggle(WindowPlacement.Maximized, false, true, WindowPlacement.Floating)
        assertEquals(
            WindowPlacement.Floating,
            placement.toggle(WindowPlacement.Floating, true, true, WindowPlacement.Maximized),
        )
        assertEquals(
            WindowPlacement.Floating,
            placement.toggle(WindowPlacement.Fullscreen, false, true, WindowPlacement.Floating),
        )
    }

    @Test
    fun windowedToggleWithoutATrackKeepsTheCurrentPlacement() {
        val placement = PlayerFullscreenPlacement()
        for (before in listOf(WindowPlacement.Floating, WindowPlacement.Maximized)) {
            assertEquals(before, placement.toggle(before, false, false, WindowPlacement.Floating))
        }
    }
}
