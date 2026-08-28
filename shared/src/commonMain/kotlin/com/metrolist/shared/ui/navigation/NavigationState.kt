package com.metrolist.shared.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.savedstate.compose.serialization.serializers.MutableStateSerializer
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.KSerializer
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass

internal val navigationSavedStateConfiguration =
    SavedStateConfiguration {
        val screenSerializer = Screen.serializer()
        val screenAsNavKeySerializer =
            object : KSerializer<NavKey> {
                override val descriptor = screenSerializer.descriptor

                override fun serialize(
                    encoder: Encoder,
                    value: NavKey,
                ) = screenSerializer.serialize(encoder, value as Screen)

                override fun deserialize(decoder: Decoder): NavKey = screenSerializer.deserialize(decoder)
            }
        serializersModule =
            SerializersModule {
                polymorphic(NavKey::class) {
                    subclass(Screen::class, screenSerializer)
                }
                polymorphicDefaultSerializer(NavKey::class) { route ->
                    if (route is Screen) screenAsNavKeySerializer else null
                }
            }
    }

@Composable
fun rememberNavigationState(
    startRoute: Screen,
    topLevelRoutes: Set<Screen>,
): NavigationState {
    val topLevelRoute =
        rememberSerializable(
            startRoute,
            topLevelRoutes,
            serializer = MutableStateSerializer(Screen.serializer()),
        ) {
            mutableStateOf(startRoute)
        }
    val backStacks =
        topLevelRoutes.associateWith { key ->
            rememberNavBackStack(navigationSavedStateConfiguration, key)
        }

    return remember(startRoute, topLevelRoutes) {
        NavigationState(
            startRoute = startRoute,
            topLevelRoute = topLevelRoute,
            backStacks = backStacks,
        )
    }
}

enum class NavigationDirection {
    FORWARD,
    BACK,
}

class NavigationState(
    startRoute: Screen,
    topLevelRoute: MutableState<Screen>,
    val backStacks: Map<Screen, NavBackStack<NavKey>>,
) {
    var startRoute: Screen by mutableStateOf(startRoute)
    var topLevelRoute: Screen by topLevelRoute
    var lastDirection by mutableStateOf(NavigationDirection.FORWARD)
        internal set

    val currentRoute: Screen
        get() = backStacks.getValue(topLevelRoute).last() as Screen

    val stacksInUse: List<Screen>
        get() = if (topLevelRoute == startRoute) listOf(startRoute) else listOf(startRoute, topLevelRoute)
}

class Navigator(
    val state: NavigationState,
) {
    private val forwardRoutes = mutableStateListOf<Screen>()

    val canGoBack: Boolean
        get() = state.currentRoute != state.topLevelRoute || state.topLevelRoute != state.startRoute

    val canGoForward: Boolean
        get() = forwardRoutes.isNotEmpty()

    fun navigate(route: Screen) {
        navigate(route, clearForwardRoutes = true)
    }

    fun goBack(): Boolean {
        if (!canGoBack) return false
        val currentStack = state.backStacks.getValue(state.topLevelRoute)
        forwardRoutes.add(state.currentRoute)
        state.lastDirection = NavigationDirection.BACK

        if (currentStack.last() == state.topLevelRoute) {
            state.topLevelRoute = state.startRoute
        } else {
            currentStack.removeLastOrNull()
        }
        return true
    }

    fun goForward(): Boolean {
        val route = forwardRoutes.removeLastOrNull() ?: return false
        state.lastDirection = NavigationDirection.FORWARD
        navigate(route, clearForwardRoutes = false)
        return true
    }

    private fun navigate(
        route: Screen,
        clearForwardRoutes: Boolean,
    ) {
        if (clearForwardRoutes) forwardRoutes.clear()
        state.lastDirection = NavigationDirection.FORWARD
        if (route in state.backStacks) {
            if (route == state.topLevelRoute) {
                val stack = state.backStacks.getValue(route)
                while (stack.size > 1) stack.removeLastOrNull()
            }
            state.topLevelRoute = route
        } else {
            val stack = state.backStacks[state.topLevelRoute] ?: return
            if (stack.lastOrNull() != route) stack.add(route)
        }
    }
}

val LocalNavigator = staticCompositionLocalOf<Navigator> { error("No Navigator provided") }

@Composable
fun NavigationState.toEntries(entryProvider: (NavKey) -> NavEntry<NavKey>): List<NavEntry<NavKey>> {
    val decoratedEntries =
        backStacks.mapValues { (_, stack) ->
            rememberDecoratedNavEntries(
                backStack = stack,
                entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
                entryProvider = entryProvider,
            )
        }

    return stacksInUse.flatMap { decoratedEntries[it].orEmpty() }
}
