package com.metrolist.shared.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class NavigationTabPreferencesTest {
    @Test
    fun mapsLibraryFiltersToLibraryStartupRoot() {
        listOf("SONGS", "ARTISTS", "ALBUMS", "PLAYLISTS").forEach {
            assertEquals("LIBRARY", defaultOpenTabRoot(it))
        }
    }

    @Test
    fun mapsTopLevelStartupTabs() {
        assertEquals("HOME", defaultOpenTabRoot("HOME"))
        assertEquals("SEARCH", defaultOpenTabRoot("SEARCH"))
        assertEquals("LIBRARY", defaultOpenTabRoot("LIBRARY"))
        assertEquals("HOME", defaultOpenTabRoot("MYSTERIOUS"))
    }
}
