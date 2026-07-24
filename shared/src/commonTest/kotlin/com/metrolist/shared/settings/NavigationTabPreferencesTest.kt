package com.metrolist.shared.settings

import kotlin.test.Test
import kotlin.test.assertEquals

class NavigationTabPreferencesTest {
    @Test
    fun keepsVisibleCurrentStartupTab() {
        assertEquals("ARTISTS", normalizeDefaultOpenTab("ARTISTS", showHome = false, showSearch = false, showLibrary = true))
    }

    @Test
    fun rotatesToNextVisibleStartupTab() {
        assertEquals("SEARCH", normalizeDefaultOpenTab("HOME", showHome = false, showSearch = true, showLibrary = true))
        assertEquals("SONGS", normalizeDefaultOpenTab("SEARCH", showHome = true, showSearch = false, showLibrary = true))
        assertEquals("HOME", normalizeDefaultOpenTab("PLAYLISTS", showHome = true, showSearch = false, showLibrary = false))
    }

    @Test
    fun usesMysteriousTabWhenEverythingIsHidden() {
        assertEquals("MYSTERIOUS", normalizeDefaultOpenTab("HOME", showHome = false, showSearch = false, showLibrary = false))
        assertEquals("SEARCH", normalizeDefaultOpenTab("MYSTERIOUS", showHome = false, showSearch = true, showLibrary = false))
    }
}
