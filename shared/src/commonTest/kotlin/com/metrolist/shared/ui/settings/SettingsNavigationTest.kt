package com.metrolist.shared.ui.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SettingsNavigationTest {
    @Test
    fun expandedSubmenuReturnsToItsTabBeforeDismissing() {
        val root = settingsPageStackOnNavigate(emptyList(), SettingsPageId.LYRICS)
        val submenu = settingsPageStackOnNavigate(root, SettingsPageId.LYRICS_SOURCES, SettingsPageId.LYRICS)

        assertTrue(canNavigateBackFromSettings(submenu, expanded = true))
        assertEquals(root, submenu.dropLast(1))
        assertFalse(canNavigateBackFromSettings(submenu.dropLast(1), expanded = true))
    }

    @Test
    fun defaultExpandedTabIsRetainedWithoutAnExplicitSelection() {
        val submenu = settingsPageStackOnNavigate(emptyList(), SettingsPageId.FONTS, SettingsPageId.APPEARANCE)

        assertTrue(canNavigateBackFromSettings(submenu, expanded = true))
        assertEquals(listOf(SettingsPageId.APPEARANCE.name), submenu.dropLast(1))
        assertFalse(canNavigateBackFromSettings(emptyList(), expanded = true))
    }

    @Test
    fun selectingAnotherTabDiscardsThePreviousSubmenu() {
        val submenu = settingsPageStackOnNavigate(emptyList(), SettingsPageId.FONTS, SettingsPageId.APPEARANCE)
        val root = settingsPageStackOnNavigate(submenu, SettingsPageId.PLAYER)

        assertEquals(listOf(SettingsPageId.PLAYER.name), root)
        assertFalse(canNavigateBackFromSettings(root, expanded = true))
    }

    @Test
    fun compactLayoutStillReturnsThroughTheTabToSettingsHome() {
        val root = settingsPageStackOnNavigate(emptyList(), SettingsPageId.APPEARANCE)
        val submenu = settingsPageStackOnNavigate(root, SettingsPageId.FONTS, SettingsPageId.APPEARANCE)

        assertTrue(canNavigateBackFromSettings(submenu, expanded = false))
        assertEquals(root, submenu.dropLast(1))
        assertTrue(canNavigateBackFromSettings(root, expanded = false))
        assertFalse(canNavigateBackFromSettings(root.dropLast(1), expanded = false))
    }
}
