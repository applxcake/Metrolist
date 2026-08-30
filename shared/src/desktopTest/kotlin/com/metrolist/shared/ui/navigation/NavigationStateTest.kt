package com.metrolist.shared.ui.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.serialization.NavBackStackSerializer
import androidx.savedstate.serialization.decodeFromSavedState
import androidx.savedstate.serialization.encodeToSavedState
import kotlinx.serialization.PolymorphicSerializer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NavigationStateTest {
    @Test
    fun screenRoutesRoundTripThroughTheNavKeyBackStackSerializer() {
        val serializer = NavBackStackSerializer(PolymorphicSerializer(NavKey::class))
        val backStack =
            NavBackStack<NavKey>(
                Screen.Home,
                Screen.AboutArtist("artist", "Artist"),
                Screen.Playlist("playlist", thumbnailHint = "thumbnail"),
            )

        val savedState = encodeToSavedState(serializer, backStack, navigationSavedStateConfiguration)
        val restored = decodeFromSavedState(serializer, savedState, navigationSavedStateConfiguration)

        assertEquals(backStack.toList(), restored.toList())
    }

    @Test
    fun backAndForwardUseTheTypedRouteStack() {
        val state = navigationState(Screen.Home)
        val navigator = Navigator(state)
        val album = Screen.Album("album")
        val artist = Screen.Artist("artist")

        navigator.navigate(album)
        navigator.navigate(artist)

        assertTrue(navigator.goBack())
        assertEquals(album, state.currentRoute)
        assertTrue(navigator.canGoForward)
        assertTrue(navigator.goForward())
        assertEquals(artist, state.currentRoute)
    }

    @Test
    fun backReturnsToThePreviousTopLevelStack() {
        val homeStack = NavBackStack<NavKey>(Screen.Home, Screen.Album("album"))
        val libraryStack = NavBackStack<NavKey>(Screen.Library)
        val state =
            NavigationState(
                startRoute = Screen.Home,
                topLevelRoute = mutableStateOf(Screen.Home),
                backStacks = mapOf(Screen.Home to homeStack, Screen.Library to libraryStack),
            )
        val navigator = Navigator(state)

        navigator.navigate(Screen.Library)
        assertEquals(Screen.Library, state.currentRoute)
        assertTrue(navigator.goBack())
        assertEquals(Screen.Album("album"), state.currentRoute)
    }

    @Test
    fun selectingTheCurrentTopLevelRouteClearsItsDetailStack() {
        val state = navigationState(Screen.Home)
        val navigator = Navigator(state)

        navigator.navigate(Screen.Album("album"))
        navigator.navigate(Screen.Home)

        assertEquals(Screen.Home, state.currentRoute)
        assertFalse(navigator.canGoBack)
    }

    @Test
    fun navigatingAfterBackClearsForwardHistory() {
        val state = navigationState(Screen.Home)
        val navigator = Navigator(state)

        navigator.navigate(Screen.Album("album"))
        navigator.navigate(Screen.Artist("artist"))
        navigator.goBack()
        navigator.navigate(Screen.Playlist("playlist"))

        assertFalse(navigator.canGoForward)
        assertEquals(Screen.Playlist("playlist"), state.currentRoute)
    }

    private fun navigationState(startRoute: Screen): NavigationState =
        NavigationState(
            startRoute = startRoute,
            topLevelRoute = mutableStateOf(startRoute),
            backStacks = mapOf(startRoute to NavBackStack<NavKey>(startRoute)),
        )
}
