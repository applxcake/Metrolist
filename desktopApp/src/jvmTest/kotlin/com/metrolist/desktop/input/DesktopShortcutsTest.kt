package com.metrolist.desktop.input

import androidx.compose.ui.input.key.Key
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.app.performNavigationBack
import com.metrolist.desktop.state.playback.PlayerState
import java.awt.event.KeyEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopShortcutsTest {
    @Test
    fun escapeCancelsLyricsSelectionBeforeWindowNavigation() {
        for (key in listOf(Key.Escape, KeyEvent.VK_ESCAPE)) {
            var cancellations = 0
            var windowNavigation = false
            assertTrue(
                handleShortcut(
                    false,
                    false,
                    false,
                    key,
                    false,
                    {},
                    toggleWindowFullscreen = { windowNavigation = true },
                    cancelLyricsSelection = { cancellations++ },
                ),
            )
            assertEquals(1, cancellations)
            assertFalse(windowNavigation)
        }
    }

    @Test
    fun focusedControlsKeepVolumeArrowsIncludingAtNavigationBoundaries() {
        val volume = PlayerState.volume
        for (key in listOf(Key.DirectionUp, Key.DirectionDown, KeyEvent.VK_UP, KeyEvent.VK_DOWN)) {
            assertFalse(handleShortcut(false, false, false, key, false, {}, {}))
            assertEquals(volume, PlayerState.volume)
        }
    }

    @Test
    fun returningToBackgroundFocusRestoresVolumeArrowsWithoutTakingThemFromControls() {
        val volume = PlayerState.volume
        try {
            for ((up, down) in listOf(Key.DirectionUp to Key.DirectionDown, KeyEvent.VK_UP to KeyEvent.VK_DOWN)) {
                PlayerState.setVolumeLevel(0.5f)
                assertFalse(handleShortcut(false, false, false, up, false, {}, {}))
                assertEquals(0.5f, PlayerState.volume, 0.001f)
                // Restoring background focus must still respect an active text/modal guard.
                assertFalse(handleShortcut(false, false, false, up, true, {}, {}, allowVolumeArrowShortcuts = true))
                assertEquals(0.5f, PlayerState.volume, 0.001f)
                assertTrue(handleShortcut(false, false, false, up, false, {}, {}, allowVolumeArrowShortcuts = true))
                assertEquals(0.6f, PlayerState.volume, 0.001f)
                assertTrue(handleShortcut(false, false, false, down, false, {}, {}, allowVolumeArrowShortcuts = true))
                assertEquals(0.5f, PlayerState.volume, 0.001f)
                assertFalse(handleShortcut(false, false, false, down, false, {}, {}))
                assertEquals(0.5f, PlayerState.volume, 0.001f)
            }
            assertTrue(handleShortcut(false, false, false, Key.Equals, false, {}, {}))
            assertEquals(0.6f, PlayerState.volume, 0.001f)
            assertTrue(handleShortcut(false, false, false, Key.Minus, false, {}, {}))
            assertEquals(0.5f, PlayerState.volume, 0.001f)
        } finally {
            PlayerState.setVolumeLevel(volume)
        }
    }

    @Test
    fun textInputModalsAndModifiedArrowsDoNotChangeVolumeEvenWithRootFocus() {
        val volume = PlayerState.volume
        for (key in listOf(Key.DirectionUp, Key.DirectionDown, KeyEvent.VK_UP, KeyEvent.VK_DOWN)) {
            for (modifier in 0..3) {
                assertFalse(
                    handleShortcut(
                        ctrl = modifier == 0,
                        meta = modifier == 1,
                        shift = modifier == 2,
                        keyCode = key,
                        suppressUnmodified = false,
                        onRefresh = {},
                        toggleWindowFullscreen = {},
                        allowVolumeArrowShortcuts = true,
                        alt = modifier == 3,
                    ),
                )
            }
        }
        for (key in listOf(Key.DirectionUp, Key.DirectionDown, Key.Plus, Key.Equals, Key.Minus)) {
            assertFalse(handleShortcut(false, false, false, key, true, {}, {}, allowVolumeArrowShortcuts = true))
        }
        assertEquals(volume, PlayerState.volume)
    }

    @Test
    fun deviceConnectPairingApprovalKeepsGlobalShortcutsOutOfTheDialog() {
        UiState.showDeviceConnectPanel = true

        try {
            assertFalse(
                handleShortcut(
                    false,
                    false,
                    false,
                    Key.Escape,
                    false,
                    {},
                    {},
                    pairingApprovalPending = true,
                ),
            )
            assertTrue(UiState.showDeviceConnectPanel)
            assertFalse(
                handleShortcut(
                    false,
                    false,
                    false,
                    Key.D,
                    false,
                    {},
                    {},
                    pairingApprovalPending = true,
                ),
            )
            assertTrue(UiState.showDeviceConnectPanel)
        } finally {
            UiState.showDeviceConnectPanel = false
        }
    }

    @Test
    fun deviceConnectShortcutTogglesPanelAndEscapeClosesIt() {
        UiState.showDeviceConnectPanel = false
        UiState.showPersistentPlayerDrawer = true
        UiState.showLyricsDrawer = true
        PlayerState.enterExpanded()

        try {
            assertTrue(handleShortcut(false, false, false, Key.D, false, {}, {}))
            assertTrue(UiState.showDeviceConnectPanel)
            assertFalse(UiState.showPersistentPlayerDrawer)
            assertFalse(UiState.showLyricsDrawer)
            assertFalse(PlayerState.isExpanded)

            assertTrue(handleShortcut(false, false, false, Key.Q, false, {}, {}))
            assertFalse(UiState.showDeviceConnectPanel)
            assertTrue(UiState.showPersistentPlayerDrawer)

            assertTrue(handleShortcut(false, false, false, Key.D, false, {}, {}))
            assertTrue(handleShortcut(false, false, false, Key.Escape, false, {}, {}))
            assertFalse(UiState.showDeviceConnectPanel)

            assertTrue(handleShortcut(false, false, false, Key.D, false, {}, {}))
            assertTrue(handleShortcut(false, false, false, Key.D, false, {}, {}))
            assertFalse(UiState.showDeviceConnectPanel)
        } finally {
            UiState.showDeviceConnectPanel = false
            UiState.showPersistentPlayerDrawer = false
            UiState.showLyricsDrawer = false
            PlayerState.exitExpanded()
        }
    }

    @Test
    fun escapePopsOnlyWhenNavigationCanGoBack() {
        var backCalls = 0

        assertFalse(performNavigationBack(canGoBack = false) { backCalls++ })
        assertTrue(performNavigationBack(canGoBack = true) { backCalls++ })
        assertEquals(backCalls, 1)
    }
}
