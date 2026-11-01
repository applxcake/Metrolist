package com.metrolist.desktop.input

import androidx.compose.ui.input.key.Key
import com.metrolist.desktop.state.app.UiState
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
    fun searchDoesNotOpenOverSettings() {
        UiState.showSettings = true
        UiState.showFloatingSearch = false
        try {
            for (key in listOf(Key.K, Key.F)) {
                assertFalse(handleShortcut(true, true, false, key, false, {}, {}, modalActive = true))
                assertFalse(UiState.showFloatingSearch)
            }
        } finally {
            UiState.showSettings = false
        }
    }

    @Test
    fun settingsTypingBypassesGlobalShortcutsRegardlessOfBackgroundFocus() {
        UiState.showSettings = true
        try {
            for (backgroundFocused in listOf(false, true)) {
                for (key in listOf(
                    Key.Spacebar,
                    Key.DirectionLeft,
                    Key.DirectionRight,
                    Key.DirectionUp,
                    Key.DirectionDown,
                    Key.Slash,
                    Key.M,
                    Key.T,
                    KeyEvent.VK_SPACE,
                    KeyEvent.VK_LEFT,
                    KeyEvent.VK_RIGHT,
                    KeyEvent.VK_UP,
                    KeyEvent.VK_DOWN,
                    KeyEvent.VK_SLASH,
                    KeyEvent.VK_M,
                    KeyEvent.VK_T,
                )) {
                    assertFalse(
                        handleShortcut(false, false, false, key, false, {}, {}, isPlaybackBackgroundFocused = backgroundFocused),
                    )
                    assertTrue(UiState.showSettings)
                }
            }
        } finally {
            UiState.showSettings = false
        }
    }

    @Test
    fun textInputKeepsPressTypedAndReleaseEventsForShortcutCharacters() {
        val tracker = ShortcutPressTracker()
        val owner = object : Component() {}
        for ((key, character) in listOf(
            KeyEvent.VK_SPACE to ' ',
            KeyEvent.VK_SLASH to '/',
            KeyEvent.VK_M to 'm',
            KeyEvent.VK_T to 't',
            KeyEvent.VK_1 to '1',
            KeyEvent.VK_EQUALS to '=',
        )) {
            for (id in listOf(KeyEvent.KEY_PRESSED, KeyEvent.KEY_TYPED, KeyEvent.KEY_RELEASED)) {
                val event = KeyEvent(owner, id, 123L, 0, if (id == KeyEvent.KEY_TYPED) KeyEvent.VK_UNDEFINED else key, character)
                assertFalse(
                    tracker.dispatch(event) {
                        handleShortcut(
                            false,
                            false,
                            false,
                            event.keyCode,
                            true,
                            {},
                            {},
                            isPlaybackBackgroundFocused = true,
                            modalActive = false,
                        )
                    },
                )
            }
        }
    }

    @Test
    fun overlayShortcutsCanStillCloseTheirOwnOverlay() {
        try {
            UiState.showFloatingSearch = true
            assertTrue(handleShortcut(false, true, false, Key.K, false, {}, {}))
            assertFalse(UiState.showFloatingSearch)
            UiState.showShortcutsDialog = true
            assertTrue(handleShortcut(false, true, false, Key.Grave, false, {}, {}))
            assertFalse(UiState.showShortcutsDialog)
        } finally {
            UiState.showFloatingSearch = false
            UiState.showShortcutsDialog = false
        }
    }

    @Test
    fun modifiedLettersAreLeftToMenus() {
        val volume = PlayerState.volume
        for (key in listOf(Key.N, Key.M, Key.R, Key.S, Key.Spacebar)) {
            assertFalse(handleShortcut(true, false, false, key, false, {}, {}))
            assertFalse(handleShortcut(false, true, false, key, false, {}, {}))
            assertFalse(handleShortcut(false, false, false, key, false, {}, {}, alt = true))
        }
        assertEquals(volume, PlayerState.volume)
    }

    @Test
    fun heldToggleActsOnceButVolumeCanRepeatAndFocusLossResets() {
        val tracker = ShortcutPressTracker()
        val owner = object : Component() {}

        fun event(
            id: Int,
            key: Int,
        ) = KeyEvent(owner, id, 123L, 0, key, KeyEvent.CHAR_UNDEFINED)
        var toggles = 0
        repeat(3) {
            assertTrue(
                tracker.dispatch(event(KeyEvent.KEY_PRESSED, KeyEvent.VK_SPACE)) {
                    toggles++
                    true
                },
            )
        }
        assertEquals(1, toggles)
        assertTrue(tracker.dispatch(event(KeyEvent.KEY_RELEASED, KeyEvent.VK_SPACE)) { error("release") })
        assertFalse(tracker.dispatch(event(KeyEvent.KEY_RELEASED, KeyEvent.VK_SPACE)) { error("release") })
        tracker.dispatch(event(KeyEvent.KEY_PRESSED, KeyEvent.VK_SPACE)) {
            toggles++
            true
        }
        assertEquals(2, toggles)
        tracker.clear()
        tracker.dispatch(event(KeyEvent.KEY_PRESSED, KeyEvent.VK_SPACE)) {
            toggles++
            true
        }
        assertEquals(3, toggles)
        var volumeSteps = 0
        repeat(3) {
            tracker.dispatch(event(KeyEvent.KEY_PRESSED, KeyEvent.VK_UP)) {
                volumeSteps++
                true
            }
        }
        assertEquals(3, volumeSteps)
    }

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
    fun nativeForwardButtonNavigatesOncePerPressWithoutTakingScrollingOrBackButtons() {
        val focusOwner = object : Component() {}
        for ((toolkit, expectedForward) in listOf(
            "sun.awt.X11.XToolkit" to 7,
            "sun.awt.wl.WLToolkit" to 5,
            "sun.awt.windows.WToolkit" to 5,
            "sun.lwawt.macosx.LWCToolkit" to 5,
        )) {
            val forwardButton = forwardMouseButton(toolkit)
            var navigations = 0
            for (button in 1..8) {
                for (id in listOf(MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED)) {
                    val event = mouseEvent(button, id)
                    assertEquals(
                        button == expectedForward,
                        handleForwardMouseEvent(event, focusOwner, forwardButton) { navigations++ },
                    )
                    assertEquals(button == expectedForward, event.isConsumed)
                }
            }
            assertEquals(1, navigations)
            assertTrue(
                handleForwardMouseEvent(mouseEvent(expectedForward, MouseEvent.MOUSE_PRESSED), focusOwner, forwardButton) { navigations++ },
            )
            assertEquals(2, navigations)
        }
    }

    @Test
    fun mouseForwardIgnoresConsumedEventsMissingFocusAndNonClickEvents() {
        val focusOwner = object : Component() {}
        for (button in listOf(5, 7)) {
            val consumed = mouseEvent(button, MouseEvent.MOUSE_PRESSED).apply { consume() }
            assertFalse(handleForwardMouseEvent(consumed, focusOwner, button) { error("consumed") })
            val unfocused = mouseEvent(button, MouseEvent.MOUSE_PRESSED)
            assertFalse(handleForwardMouseEvent(unfocused, null, button) { error("unfocused") })
            assertFalse(unfocused.isConsumed)
            for (id in listOf(MouseEvent.MOUSE_MOVED, MouseEvent.MOUSE_DRAGGED, MouseEvent.MOUSE_WHEEL)) {
                val event = mouseEvent(button, id)
                assertFalse(handleForwardMouseEvent(event, focusOwner, button) { error("not a click") })
                assertFalse(event.isConsumed)
            }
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
    fun seekArrowsOnlyWorkWithBackgroundFocus() {
        for (key in listOf(Key.DirectionLeft, Key.DirectionRight, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT)) {
            assertFalse(handleShortcut(false, false, false, key, false, {}, {}))
            assertTrue(handleShortcut(false, false, false, key, false, {}, {}, isPlaybackBackgroundFocused = true))
            assertFalse(handleShortcut(false, false, false, key, false, {}, {}))
        }
    }

    @Test
    fun modifiedTrackSkipArrowsRemainAvailableWithControlOrBackgroundFocus() {
        for (key in listOf(Key.DirectionLeft, Key.DirectionRight, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT)) {
            for (backgroundFocused in listOf(false, true)) {
                assertTrue(handleShortcut(false, true, false, key, false, {}, {}, isPlaybackBackgroundFocused = backgroundFocused))
            }
        }
    }

    @Test
    fun spaceOnlyWorksWithBackgroundFocus() {
        try {
            for (key in listOf(Key.Spacebar, KeyEvent.VK_SPACE)) {
                for (backgroundFocused in listOf(false, true, false)) {
                    assertEquals(
                        backgroundFocused,
                        handleShortcut(false, false, false, key, false, {}, {}, isPlaybackBackgroundFocused = backgroundFocused),
                    )
                }
            }
        } finally {
            PlayerState.pause()
        }
    }

    @Test
    fun textInputModalsAndSelectionModifiersKeepPlaybackKeys() {
        for (key in listOf(Key.Spacebar, Key.DirectionLeft, Key.DirectionRight, KeyEvent.VK_SPACE, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT)) {
            assertFalse(handleShortcut(false, false, false, key, true, {}, {}, isPlaybackBackgroundFocused = true))
            assertFalse(
                handleShortcut(false, false, false, key, false, {}, {}, isPlaybackBackgroundFocused = true, modalActive = true),
            )
            assertFalse(handleShortcut(false, false, true, key, false, {}, {}, isPlaybackBackgroundFocused = true))
            assertFalse(handleShortcut(false, false, false, key, false, {}, {}, isPlaybackBackgroundFocused = true, alt = true))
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
                assertFalse(handleShortcut(false, false, false, up, true, {}, {}, isPlaybackBackgroundFocused = true))
                assertEquals(0.5f, PlayerState.volume, 0.001f)
                assertTrue(handleShortcut(false, false, false, up, false, {}, {}, isPlaybackBackgroundFocused = true))
                assertEquals(0.6f, PlayerState.volume, 0.001f)
                assertTrue(handleShortcut(false, false, false, down, false, {}, {}, isPlaybackBackgroundFocused = true))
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
                        isPlaybackBackgroundFocused = true,
                        alt = modifier == 3,
                    ),
                )
            }
        }
        for (key in listOf(Key.DirectionUp, Key.DirectionDown, Key.Plus, Key.Equals, Key.Minus)) {
            assertFalse(handleShortcut(false, false, false, key, true, {}, {}, isPlaybackBackgroundFocused = true))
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

    private fun mouseEvent(
        button: Int,
        id: Int,
    ): MouseEvent =
        // Avoid requiring physical extra mouse buttons on the test host.
        object : MouseEvent(object : Component() {}, id, 123L, 0, 0, 0, 1, false, MouseEvent.NOBUTTON) {
            override fun getButton(): Int = button
        }
}
