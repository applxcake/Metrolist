package com.metrolist.desktop.ui.layouts

import com.metrolist.shared.settings.NavItem
import kotlin.test.Test
import kotlin.test.assertEquals

class SidebarNavOrderTest {
    @Test
    fun reorderPreservesVisibilityAndEntriesUnknownToTheUi() {
        val items =
            listOf(
                NavItem("home"),
                NavItem("future", visible = false),
                NavItem("library", visible = false),
                NavItem("history"),
            )

        assertEquals(
            listOf(items[2], items[1], items[0], items[3]),
            reorderSidebarNavItems(items, listOf("library", "home", "history")),
        )
    }
}
