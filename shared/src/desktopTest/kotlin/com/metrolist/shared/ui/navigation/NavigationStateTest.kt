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
import kotlin.test.assertTrue

class NavigationStateTest {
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
                Screen.Playlist("playlist", thumbnailHint = "thumbnail"),
            )

        val savedState = encodeToSavedState(serializer, backStack, navigationSavedStateConfiguration)
        val restored = decodeFromSavedState(serializer, savedState, navigationSavedStateConfiguration)

        assertEquals(backStack.toList(), restored.toList())
    }
}
