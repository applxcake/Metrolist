package com.metrolist.desktop.input

import com.metrolist.desktop.state.performNavigationBack
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DesktopShortcutsTest {
    @Test
    fun escapePopsOnlyWhenNavigationCanGoBack() {
        var backCalls = 0

        assertFalse(performNavigationBack(canGoBack = false) { backCalls++ })
        assertTrue(performNavigationBack(canGoBack = true) { backCalls++ })
        assertTrue(backCalls == 1)
    }
}
