package com.metrolist.desktop.input

import androidx.compose.ui.input.key.Key
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.app.performNavigationBack
import com.metrolist.desktop.state.playback.PlayerState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopShortcutsTest {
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
