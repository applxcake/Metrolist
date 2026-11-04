package com.metrolist.shared.ui.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigationPatternTest {
    @Test
    fun navigationInterruptionsClearCancelledBackInput() {
        val stack = NavBackStack<NavKey>(Screen.Library)
        val state = NavigationState(Screen.Library, mutableStateOf(Screen.Library), mapOf(Screen.Library to stack))
        val navigator = Navigator(state)
        val album = Screen.Album("album")
        navigator.navigate(album)
        val input = state.containers.input
        input.cancelBack(album)
        assertTrue(input.acceptsInput(album, transitionSettled = false))

        navigator.navigate(Screen.Artist("artist"))
        assertFalse(input.acceptsInput(album, transitionSettled = false))
        input.cancelBack(state.currentRoute)
        assertTrue(navigator.goBack())
        assertFalse(input.acceptsInput(Screen.Artist("artist"), transitionSettled = false))
        assertTrue(input.acceptsInput(album, transitionSettled = true))
    }

    @Test
    fun poppedArtistCannotOpenAnAlbumDuringItsReturnAnimation() {
        val stack = NavBackStack<NavKey>(Screen.Library)
        val state = NavigationState(Screen.Library, mutableStateOf(Screen.Library), mapOf(Screen.Library to stack))
        val navigator = Navigator(state)
        val artist = Screen.Artist("artist")
        navigator.navigate(artist)
        val albumTap = { navigator.navigateFrom(artist, Screen.Album("last-album")) }

        assertTrue(navigator.goBack())
        albumTap()
        assertEquals(Screen.Library, state.currentRoute)
        assertTrue(navigator.canGoForward)

        navigator.navigate(artist)
        assertEquals(artist, state.currentRoute)
        albumTap()
        assertEquals(Screen.Album("last-album"), state.currentRoute)
    }

    @Test
    fun anotherLibraryVisitClearsThePoppedForwardRoute() {
        val stack = NavBackStack<NavKey>(Screen.Library)
        val state = NavigationState(Screen.Library, mutableStateOf(Screen.Library), mapOf(Screen.Library to stack))
        val navigator = Navigator(state)
        navigator.navigate(Screen.Artist("artist"))
        assertTrue(navigator.goBack())

        navigator.navigate(Screen.Album("album"))
        assertEquals(Screen.Album("album"), state.currentRoute)
        assertFalse(navigator.canGoForward)
        assertTrue(navigator.goBack())
        assertEquals(Screen.Library, state.currentRoute)
    }

    @Test
    fun libraryAutoPlaylistsRetainBackAndForwardHistory() {
        val stack = NavBackStack<NavKey>(Screen.Library)
        val state = NavigationState(Screen.Library, mutableStateOf(Screen.Library), mapOf(Screen.Library to stack))
        val navigator = Navigator(state)
        for (type in listOf("liked", "downloaded", "uploaded", "cached", "top100")) {
            val route = Screen.AutoPlaylist(type)
            navigator.navigate(route)
            navigator.navigate(route)
            assertEquals(listOf(Screen.Library, route), stack.toList())
            assertTrue(navigator.goBack())
            assertEquals(Screen.Library, state.currentRoute)
            assertTrue(navigator.goForward())
            assertEquals(route, state.currentRoute)
            assertTrue(navigator.goBack())
        }
    }

    @Test
    fun switchingTabsRestoresTheirDetailStacks() {
        val home = NavBackStack<NavKey>(Screen.Home)
        val library = NavBackStack<NavKey>(Screen.Library)
        val state = NavigationState(Screen.Home, mutableStateOf(Screen.Home), mapOf(Screen.Home to home, Screen.Library to library))
        val navigator = Navigator(state)
        navigator.navigate(Screen.Artist("artist"))
        navigator.navigate(Screen.Library)
        navigator.navigate(Screen.AutoPlaylist("liked"))
        navigator.navigate(Screen.Home)
        assertEquals(Screen.Artist("artist"), state.currentRoute)
        navigator.navigate(Screen.Library)
        assertEquals(Screen.AutoPlaylist("liked"), state.currentRoute)
        assertTrue(navigator.goBack())
        assertEquals(Screen.Library, state.currentRoute)
    }
}
