package com.metrolist.desktop.window

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WindowVisibilityTest {
    @Test
    fun restoringOneVisibilitySourceCannotWakeAnOtherwiseHiddenWindowOrStopAnotherWindow() {
        val main = WindowVisibilityState()
        val mini = WindowVisibilityState()
        main.updateWindow(shown = true, minimized = false)
        mini.updateWindow(shown = true, minimized = false)
        main.updateWindow(shown = true, minimized = true)
        assertFalse(main.visible.value)
        assertTrue(mini.visible.value)

        main.updateWorkspace(false)
        main.updateWindow(shown = true, minimized = false)
        assertFalse(main.visible.value)
        main.updateWindow(shown = false, minimized = false)
        main.updateWorkspace(true)
        assertFalse(main.visible.value)
        assertTrue(mini.visible.value)

        main.updateWindow(shown = true, minimized = false)
        assertTrue(main.visible.value)
        mini.updateWorkspace(false)
        assertFalse(mini.visible.value)
        assertTrue(main.visible.value)
    }
}
