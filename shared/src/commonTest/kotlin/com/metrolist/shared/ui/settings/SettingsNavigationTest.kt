package com.metrolist.shared.ui.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsNavigationTest {
    @Test
    fun settingsDestinationsStayInTheShellUnlessTheHostExplicitlyOpensThemExternally() {
        val externalPages = setOf(SettingsPageId.SUPPORTED_LINKS)
        val currentStack = listOf(SettingsPageId.APPEARANCE.name, SettingsPageId.FONTS.name)

        SettingsPageId.entries.filterNot { it in externalPages }.forEach { page ->
            assertEquals(
                listOf(page.name),
                settingsPageStackOnNavigate(currentStack, page, externalPages = externalPages),
                "Selecting $page from the list or search must replace the detail stack",
            )
        }
        assertNull(settingsPageStackOnNavigate(currentStack, SettingsPageId.SUPPORTED_LINKS, externalPages = externalPages))
        assertNull(
            settingsPageStackOnNavigate(
                currentStack,
                SettingsPageId.LISTEN_TOGETHER,
                externalPages = setOf(SettingsPageId.LISTEN_TOGETHER),
            ),
        )
    }

    @Test
    fun nestedPagesKeepTheirParentAndReturnToItWithoutClosingExpandedSettings() {
        val destinations =
            listOf(
                SettingsPageId.APPEARANCE to SettingsPageId.FONTS,
                SettingsPageId.APPEARANCE to SettingsPageId.PLAYER_STYLE,
                SettingsPageId.PLAYER to SettingsPageId.EQUALIZER,
                SettingsPageId.PRIVACY to SettingsPageId.BLOCKED_ARTISTS,
                SettingsPageId.UPDATES to SettingsPageId.UPDATE_DETAILS,
                SettingsPageId.DEVTOOLS to SettingsPageId.PLAYBACK_BENCHMARK,
            )
        destinations.forEach { (parent, child) ->
            val rootStack = listOf(parent.name)
            val nested = settingsPageStackOnNavigate(rootStack, child, parent)!!
            assertEquals(rootStack + child.name, nested)
            assertTrue(canNavigateBackFromSettings(nested, expanded = true))
            assertEquals(rootStack, nested.dropLast(1))
            assertFalse(canNavigateBackFromSettings(nested.dropLast(1), expanded = true))
            assertTrue(canNavigateBackFromSettings(nested.dropLast(1), expanded = false))
        }
    }

    @Test
    fun openingFontsFromTheDefaultExpandedPageRetainsAppearanceAsItsParent() {
        assertEquals(
            listOf(SettingsPageId.APPEARANCE.name, SettingsPageId.FONTS.name),
            settingsPageStackOnNavigate(emptyList(), SettingsPageId.FONTS, SettingsPageId.APPEARANCE),
        )
    }

    @Test
    fun switchingCategoriesClearsNestedHistoryAndResizingPreservesTheBackDestination() {
        val stack = listOf(SettingsPageId.ABOUT.name, SettingsPageId.DEVTOOLS.name, SettingsPageId.PLAYBACK_BENCHMARK.name)
        assertTrue(canNavigateBackFromSettings(stack, expanded = true))
        assertTrue(canNavigateBackFromSettings(stack, expanded = false))
        assertEquals(listOf(SettingsPageId.STORAGE.name), settingsPageStackOnNavigate(stack, SettingsPageId.STORAGE))
        assertFalse(canNavigateBackFromSettings(emptyList(), expanded = false))
        assertFalse(canNavigateBackFromSettings(emptyList(), expanded = true))
    }
}
