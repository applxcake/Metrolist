package com.metrolist.shared.ui.components

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AccountMenuDismissalTest {
    @Test
    fun navigationWaitsUntilTheReturnTransformFinishes() {
        val dismissal = AccountMenuDismissal()
        val events = mutableListOf<String>()
        dismissal.dismiss { events += "navigate" }
        assertFalse(dismissal.visible)
        assertTrue(events.isEmpty())
        dismissal.finish { events += "close" }
        assertEquals(listOf("close", "navigate"), events)
    }

    @Test
    fun repeatedDismissalCannotReplaceOrRepeatTheSelectedAction() {
        val dismissal = AccountMenuDismissal()
        val events = mutableListOf<String>()
        dismissal.dismiss { events += "selected" }
        dismissal.dismiss { events += "second tap" }
        dismissal.finish {}
        dismissal.finish {}
        assertEquals(listOf("selected"), events)
    }

    @Test
    fun outsideAndBackDismissalDoNotRunAnAction() {
        val dismissal = AccountMenuDismissal()
        var closed = false
        dismissal.dismiss()
        dismissal.finish { closed = true }
        assertFalse(dismissal.visible)
        assertTrue(closed)
    }

    @Test
    fun sourceAndMenuContentsFadeThroughWithoutOverlappingInEitherDirection() {
        assertEquals(1f, accountMenuContentAlpha(1f))
        assertEquals(0f, accountMenuContentAlpha(0f))
        assertEquals(0f, accountMenuContentAlpha(0.5f))
        for (step in 0..100) {
            val progress = step / 100f
            val source = accountMenuContentAlpha(1f - progress)
            val menu = accountMenuContentAlpha(progress)
            assertEquals(0f, source * menu)
            assertTrue(source in 0f..1f && menu in 0f..1f)
        }
    }
}
