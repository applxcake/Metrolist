package com.metrolist.shared.settings

import com.russhwolf.settings.MapSettings
import kotlin.test.Test
import kotlin.test.assertEquals

class NavigationTabPreferencesTest {
    @Test
    fun desktopChoicesUseSidebarVisibilityInsteadOfMobilePreferences() {
        val settings = Settings(MapSettings())
        settings.showBottomNavHome = false
        settings.showBottomNavSearch = false
        settings.showBottomNavLibrary = false
        assertEquals(listOf("HOME", "SEARCH", "SONGS", "ARTISTS", "ALBUMS", "PLAYLISTS"), settings.desktopDefaultOpenTabs())

        settings.sidebarNavItems = "library:true,home:false,history:true,stats:false,together:true"
        settings.updateDefaultOpenTab("PLAYLISTS")
        assertEquals(listOf("SEARCH", "SONGS", "ARTISTS", "ALBUMS", "PLAYLISTS"), settings.desktopDefaultOpenTabs())
        assertEquals("PLAYLISTS", settings.desktopDefaultOpenTab())
        assertEquals("LIBRARY", defaultOpenTabRoot(settings.desktopDefaultOpenTab()))

        settings.sidebarNavItems = "library:false,home:false,history:true"
        assertEquals(listOf("SEARCH"), settings.desktopDefaultOpenTabs())
        assertEquals("SEARCH", settings.desktopDefaultOpenTab())
        assertEquals("SEARCH", defaultOpenTabRoot(settings.desktopDefaultOpenTab()))
    }

    @Test
    fun hiddenOrUnknownStartupTabFallsBackToAnAvailableDestination() {
        val settings = Settings(MapSettings())
        settings.sidebarNavItems = "home:true,library:false"
        for (tab in listOf("PLAYLISTS", "SONGS", "ARTISTS", "ALBUMS", "LIBRARY", "MYSTERIOUS", "unknown")) {
            settings.defaultOpenTab = tab
            assertEquals("HOME", settings.desktopDefaultOpenTab())
        }
        settings.sidebarNavItems = "home:false,library:false"
        settings.defaultOpenTab = "HOME"
        assertEquals("SEARCH", settings.desktopDefaultOpenTab())
    }

    @Test
    fun malformedSidebarUsesTheSameDefaultsForNavigationAndStartup() {
        val settings = Settings(MapSettings())
        settings.sidebarNavItems = "malformed"
        assertEquals(
            listOf(NavigationId.HOME, NavigationId.LIBRARY, NavigationId.HISTORY, NavigationId.STATISTICS, NavigationId.LISTEN_TOGETHER),
            settings.desktopSidebarNavItems().map { it.id },
        )
        settings.defaultOpenTab = "LIBRARY"
        assertEquals("SONGS", settings.desktopDefaultOpenTab())
        settings.defaultOpenTab = "PLAYLISTS"
        assertEquals("PLAYLISTS", settings.desktopDefaultOpenTab())
    }

    @Test
    fun selectingLibraryStartupCategoryResetsSavedFilterAndSurvivesRestart() {
        val backing = MapSettings()
        val settings = Settings(backing)
        val categories =
            mapOf(
                "PLAYLISTS" to LibraryFilterType.PLAYLISTS,
                "ARTISTS" to LibraryFilterType.ARTISTS,
                "ALBUMS" to LibraryFilterType.ALBUMS,
                "SONGS" to LibraryFilterType.ALL,
            )
        for ((tab, filter) in categories) {
            settings.libraryFilter = LibraryFilterType.OWNED
            settings.updateDefaultOpenTab(tab)
            val restarted = Settings(backing)
            assertEquals(tab, restarted.desktopDefaultOpenTab())
            assertEquals("LIBRARY", defaultOpenTabRoot(restarted.desktopDefaultOpenTab()))
            assertEquals(filter, restarted.initialLibraryFilter())
        }
    }

    @Test
    fun explicitLibraryFiltersTakePrecedenceUntilStartupChoiceChanges() {
        val settings = Settings(MapSettings())
        settings.updateDefaultOpenTab("PLAYLISTS")
        for (filter in LibraryFilterType.entries.filterNot { it == LibraryFilterType.DEFAULT }) {
            settings.libraryFilter = filter
            settings.updateDefaultOpenTab("PLAYLISTS")
            assertEquals(filter, settings.initialLibraryFilter())
        }
        settings.updateDefaultOpenTab("HOME")
        assertEquals(LibraryFilterType.ALL, settings.initialLibraryFilter())
    }
}
