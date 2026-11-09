package com.metrolist.desktop.window

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlayerFullscreenPlacementTest {
    @Test
    fun restoresPlacementAndBoundsAcrossRepeatedFullscreenSessions() {
        val fullscreen = PlayerFullscreenPlacement()
        for (placement in listOf(WindowPlacement.Floating, WindowPlacement.Maximized)) {
            val state =
                WindowState(
                    placement = placement,
                    size = DpSize(1100.dp, 720.dp),
                    position = WindowPosition((-1400).dp, 120.dp),
                )
            val entered = fullscreen.toggle(state, false, true, WindowPlacement.Floating)
            assertEquals(WindowPlacement.Fullscreen, entered.windowState.placement)
            assertTrue(entered.playerFullscreen)

            // Native resize events mutate WindowState while fullscreen is active.
            state.placement = WindowPlacement.Fullscreen
            state.size = DpSize(1920.dp, 1080.dp)
            state.position = WindowPosition(0.dp, 0.dp)

            val exited = fullscreen.toggle(state, true, true, WindowPlacement.Floating)
            assertFalse(exited.playerFullscreen)
            val restored = exited.windowState
            assertEquals(placement, restored.placement)
            assertEquals(DpSize(1100.dp, 720.dp), restored.size)
            assertEquals(WindowPosition((-1400).dp, 120.dp), restored.position)
        }
    }

    @Test
    fun nativeFullscreenExitsWithOrWithoutATrack() {
        for (hasTrack in listOf(false, true)) {
            val fullscreen = PlayerFullscreenPlacement()
            val state =
                WindowState(
                    placement = WindowPlacement.Fullscreen,
                    size = DpSize(1100.dp, 720.dp),
                    position = WindowPosition((-1400).dp, 120.dp),
                )
            val transition = fullscreen.toggle(state, false, hasTrack, WindowPlacement.Maximized)
            assertFalse(transition.playerFullscreen)
            assertEquals(WindowPlacement.Maximized, transition.windowState.placement)
            assertEquals(state.size, transition.windowState.size)
            assertEquals(state.position, transition.windowState.position)
        }
    }

    @Test
    fun losingTheTrackDoesNotLoseTheSavedWindowState() {
        val fullscreen = PlayerFullscreenPlacement()
        fullscreen.toggle(WindowState(placement = WindowPlacement.Maximized), false, true, WindowPlacement.Floating)
        val restored =
            fullscreen
                .toggle(
                    WindowState(placement = WindowPlacement.Fullscreen),
                    true,
                    false,
                    WindowPlacement.Floating,
                ).windowState
        assertEquals(WindowPlacement.Maximized, restored.placement)
    }

    @Test
    fun nativeExitKeepsTheNewBoundsAndDiscardsTheOldSnapshot() {
        val fullscreen = PlayerFullscreenPlacement()
        fullscreen.toggle(WindowState(placement = WindowPlacement.Maximized), false, true, WindowPlacement.Floating)
        val nativeExit = WindowState(size = DpSize(900.dp, 600.dp), position = WindowPosition(40.dp, 50.dp))
        val restored = fullscreen.toggle(nativeExit, true, true, WindowPlacement.Maximized).windowState
        assertEquals(nativeExit, restored)

        fullscreen.toggle(nativeExit, false, true, WindowPlacement.Maximized)
        fullscreen.cancel()
        val afterCancel =
            fullscreen
                .toggle(
                    WindowState(placement = WindowPlacement.Fullscreen),
                    true,
                    true,
                    WindowPlacement.Maximized,
                ).windowState
        assertEquals(WindowPlacement.Maximized, afterCancel.placement)
    }

    @Test
    fun withoutATrackOnlyNativeFullscreenIsExited() {
        val fullscreen = PlayerFullscreenPlacement()
        for (placement in WindowPlacement.entries) {
            val state = WindowState(placement = placement, size = DpSize(900.dp, 600.dp), position = WindowPosition(40.dp, 50.dp))
            val transition = fullscreen.toggle(state, false, false, WindowPlacement.Maximized)
            assertFalse(transition.playerFullscreen)
            val restored = transition.windowState
            assertEquals(if (placement == WindowPlacement.Fullscreen) WindowPlacement.Maximized else placement, restored.placement)
            assertEquals(state.size, restored.size)
            assertEquals(state.position, restored.position)
        }
        assertEquals(
            WindowPlacement.Floating,
            fullscreen
                .toggle(
                    WindowState(placement = WindowPlacement.Fullscreen),
                    false,
                    false,
                    WindowPlacement.Fullscreen,
                ).windowState.placement,
        )
    }
}
