package com.metrolist.android.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class MiniPlayerGestureTest {
    @Test
    fun verticalActionRequiresReleasePastThreshold() {
        val threshold = 64f

        assertEquals(MiniPlayerVerticalDragAction.RESET, resolveMiniPlayerVerticalDrag(63f, threshold, true))
        assertEquals(MiniPlayerVerticalDragAction.DISMISS, resolveMiniPlayerVerticalDrag(64f, threshold, true))
        assertEquals(MiniPlayerVerticalDragAction.RESET, resolveMiniPlayerVerticalDrag(80f, threshold, false))
        assertEquals(MiniPlayerVerticalDragAction.EXPAND, resolveMiniPlayerVerticalDrag(-64f, threshold, true))
    }
}
