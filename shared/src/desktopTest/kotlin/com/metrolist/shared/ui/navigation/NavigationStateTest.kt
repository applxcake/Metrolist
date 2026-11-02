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
    fun forwardRebuildsLibraryStackAcrossTabsAndNewNavigationClearsIt() {
        val detail = Screen.Artist("artist")
        val home = NavBackStack<NavKey>(Screen.Home)
        val library = NavBackStack<NavKey>(Screen.Library, detail)
        val state = NavigationState(Screen.Home, mutableStateOf(Screen.Library), mapOf(Screen.Home to home, Screen.Library to library))
        val navigator = Navigator(state)

        assertTrue(navigator.goBack())
        assertEquals(Screen.Library, state.currentRoute)
        assertTrue(navigator.goBack())
        assertEquals(Screen.Home, state.currentRoute)
        assertTrue(navigator.canGoForward)
        assertTrue(navigator.goForward())
        assertEquals(Screen.Library, state.topLevelRoute)
        assertEquals(Screen.Library, state.currentRoute)
        assertTrue(navigator.goForward())
        assertEquals(detail, state.currentRoute)
        assertEquals(listOf(Screen.Library, detail), library.toList())
        assertEquals(listOf(Screen.Home), home.toList())
        assertEquals(NavigationDirection.FORWARD, state.lastDirection)
        assertFalse(navigator.canGoForward)
        assertFalse(navigator.goForward())

        assertTrue(navigator.goBack())
        assertTrue(navigator.canGoForward)
        val replacement = Screen.Playlist("replacement")
        navigator.navigate(replacement)
        assertFalse(navigator.canGoForward)
        assertFalse(navigator.goForward())
        assertEquals(replacement, state.currentRoute)
        assertEquals(listOf(Screen.Library, replacement), library.toList())
    }

    @Test
    fun incomingTabSelectionRevealsItsRootEvenWhenSwitchingFromAnotherTab() {
        val home = NavBackStack<NavKey>(Screen.Home, Screen.Playlist("playlist"))
        val library = NavBackStack<NavKey>(Screen.Library, Screen.Artist("artist"))
        val state = NavigationState(Screen.Home, mutableStateOf(Screen.Library), mapOf(Screen.Home to home, Screen.Library to library))
        val navigator = Navigator(state)
        navigator.navigateToRoot(Screen.Home)
        assertEquals(Screen.Home, state.currentRoute)
        assertEquals(listOf(Screen.Home), home.toList())
        assertEquals(2, library.size)
        navigator.navigate(Screen.Playlist("another"))
        navigator.navigateToRoot(Screen.Home)
        assertEquals(Screen.Home, state.currentRoute)
    }

    @Test
    fun restoredTabStacksKeepDeepLinkedDetailsAndBackDestinations() {
        val serializer = NavBackStackSerializer(PolymorphicSerializer(NavKey::class))
        val stacks =
            mapOf(
                Screen.Home to NavBackStack<NavKey>(Screen.Home, Screen.Playlist("deep-link", thumbnailHint = "image")),
                Screen.Library to NavBackStack<NavKey>(Screen.Library, Screen.Artist("artist")),
            )
        val restored =
            stacks.mapValues { (_, stack) ->
                decodeFromSavedState(
                    serializer,
                    encodeToSavedState(serializer, stack, navigationSavedStateConfiguration),
                    navigationSavedStateConfiguration,
                )
            }
        val state = NavigationState(Screen.Home, mutableStateOf(Screen.Library), restored)
        val navigator = Navigator(state)
        assertTrue(navigator.goBack())
        assertEquals(Screen.Library, state.currentRoute)
        assertTrue(navigator.goBack())
        assertEquals(Screen.Playlist("deep-link", thumbnailHint = "image"), state.currentRoute)
        assertTrue(navigator.goBack())
        assertEquals(Screen.Home, state.currentRoute)
    }

    @Test
    fun screenRoutesRoundTripThroughTheNavKeyBackStackSerializer() {
        val serializer = NavBackStackSerializer(PolymorphicSerializer(NavKey::class))
        val backStack =
            NavBackStack<NavKey>(
                Screen.Home,
                Screen.Artist("artist"),
                Screen.AboutArtist("artist", "Artist"),
                Screen.Playlist("playlist", thumbnailHint = "thumbnail"),
            )

        val savedState = encodeToSavedState(serializer, backStack, navigationSavedStateConfiguration)
        val restored = decodeFromSavedState(serializer, savedState, navigationSavedStateConfiguration)

        assertEquals(backStack.toList(), restored.toList())
    }
}
