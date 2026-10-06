package com.metrolist.desktop.input

import androidx.compose.ui.input.key.Key
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.app.performNavigationBack
import com.metrolist.desktop.state.playback.PlayerState
import java.awt.Component
import java.awt.event.KeyEvent
import java.awt.event.MouseEvent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class DesktopShortcutsTest {
    @Test
    fun nativeBackButtonMappingDistinguishesX11HorizontalScrollingFromBack() {
        for ((toolkit, expectedBack) in listOf(
            "sun.awt.X11.XToolkit" to 6,
            "sun.awt.wl.WLToolkit" to 4,
            "sun.awt.windows.WToolkit" to 4,
            "sun.lwawt.macosx.LWCToolkit" to 4,
        )) {
            val focusOwner = object : Component() {}
            val events = mutableListOf<KeyEvent>()
            val backButton = backMouseButton(toolkit)
            assertEquals(expectedBack, backButton)
            for (button in 1..8) {
                val press = mouseEvent(button, MouseEvent.MOUSE_PRESSED)
                assertEquals(button == expectedBack, handleBackMouseEvent(press, focusOwner, backButton) { events.add(it) })
                assertEquals(button == expectedBack, press.isConsumed)
            }
            assertEquals(listOf(KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED), events.map { it.id })
            assertTrue(events.all { it.keyCode == KeyEvent.VK_ESCAPE })
        }
    }

    @Test
    fun mouseBackDispatchesOneEscapePressAndReleaseToTheFocusedComponent() {
        val focusOwner = object : Component() {}
        val events = mutableListOf<KeyEvent>()
        val press = mouseEvent(4, MouseEvent.MOUSE_PRESSED)
        assertTrue(handleBackMouseEvent(press, focusOwner) { events.add(it) })
        for (id in listOf(MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED)) {
            val event = mouseEvent(4, id)
            assertTrue(handleBackMouseEvent(event, focusOwner) { events.add(it) })
            assertTrue(event.isConsumed)
        }
        assertTrue(press.isConsumed)
        assertEquals(listOf(KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED), events.map { it.id })
        events.forEach {
            assertSame(focusOwner, it.component)
            assertEquals(KeyEvent.VK_ESCAPE, it.keyCode)
            assertEquals(press.`when`, it.`when`)
            assertEquals(0, it.modifiersEx)
        }
    }

    @Test
    fun mouseBackIgnoresOtherButtonsConsumedEventsAndMissingFocus() {
        val focusOwner = object : Component() {}
        val events = mutableListOf<KeyEvent>()
        for (button in listOf(1, 2, 3, 5)) {
            val event = mouseEvent(button, MouseEvent.MOUSE_PRESSED)
            assertFalse(handleBackMouseEvent(event, focusOwner) { events.add(it) })
            assertFalse(event.isConsumed)
        }
        assertFalse(handleBackMouseEvent(mouseEvent(4, MouseEvent.MOUSE_PRESSED).apply { consume() }, focusOwner) { events.add(it) })
        val unfocusedEvent = mouseEvent(4, MouseEvent.MOUSE_PRESSED)
        assertFalse(handleBackMouseEvent(unfocusedEvent, null) { events.add(it) })
        assertFalse(unfocusedEvent.isConsumed)
        assertTrue(events.isEmpty())
    }

    @Test
    fun realAndMouseGeneratedEscapeBypassGlobalShortcutsForComposeDismissal() {
        val focusOwner = object : Component() {}
        val events = mutableListOf<KeyEvent>()
        handleBackMouseEvent(mouseEvent(6, MouseEvent.MOUSE_PRESSED), focusOwner, 6) { events.add(it) }
        events += KeyEvent(focusOwner, KeyEvent.KEY_PRESSED, 123L, 0, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED)
        events += KeyEvent(focusOwner, KeyEvent.KEY_RELEASED, 123L, 0, KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED)
        events.forEach { assertFalse(shouldDispatchGlobalShortcut(it)) }

        val refresh = KeyEvent(focusOwner, KeyEvent.KEY_PRESSED, 123L, 0, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED)
        assertTrue(shouldDispatchGlobalShortcut(refresh))
        refresh.consume()
        assertFalse(shouldDispatchGlobalShortcut(refresh))
        assertFalse(
            shouldDispatchGlobalShortcut(
                KeyEvent(focusOwner, KeyEvent.KEY_RELEASED, 123L, 0, KeyEvent.VK_F5, KeyEvent.CHAR_UNDEFINED),
            ),
        )
    }

    @Test
    fun mouseBackUsesEscapeDismissalPriorityAndPairingGuard() {
        val focusOwner = object : Component() {}
        UiState.showFloatingSearch = true
        UiState.showDeviceConnectPanel = true
        var pairingApprovalPending = true
        var cancellations = 0
        var cancelSelection: (() -> Unit)? = { cancellations++ }

        fun pressBack() {
            handleBackMouseEvent(mouseEvent(4, MouseEvent.MOUSE_PRESSED), focusOwner) { event ->
                event.id == KeyEvent.KEY_PRESSED &&
                    handleShortcut(
                        false,
                        false,
                        false,
                        event.keyCode,
                        false,
                        {},
                        {},
                        pairingApprovalPending = pairingApprovalPending,
                        cancelLyricsSelection = cancelSelection,
                    )
            }
        }
        try {
            pressBack()
            assertEquals(0, cancellations)
            assertTrue(UiState.showFloatingSearch)
            assertTrue(UiState.showDeviceConnectPanel)
            pairingApprovalPending = false
            pressBack()
            assertEquals(1, cancellations)
            assertTrue(UiState.showFloatingSearch)
            cancelSelection = null
            pressBack()
            assertFalse(UiState.showFloatingSearch)
            assertTrue(UiState.showDeviceConnectPanel)
            pressBack()
            assertFalse(UiState.showDeviceConnectPanel)
        } finally {
            UiState.showFloatingSearch = false
            UiState.showDeviceConnectPanel = false
        }
    }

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

    private fun mouseEvent(
        button: Int,
        id: Int,
    ): MouseEvent =
        // Avoid requiring physical extra mouse buttons on the test host.
        object : MouseEvent(object : Component() {}, id, 123L, 0, 0, 0, 1, false, MouseEvent.NOBUTTON) {
            override fun getButton(): Int = button
        }
}
