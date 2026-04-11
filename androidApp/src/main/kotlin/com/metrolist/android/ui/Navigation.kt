package com.metrolist.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable

@Serializable
sealed class Screen(
    val route: String,
    val label: String? = null,
    @Contextual val icon: ImageVector? = null,
) : NavKey {
    // Navigation bar items
    @Serializable data object Home : Screen("home", "Home", Icons.Default.Home)
    @Serializable data object Library : Screen("library", "Library", Icons.Default.LibraryMusic)
    @Serializable data object Search : Screen("search", "Search", Icons.Default.Search)
    @Serializable data object Settings : Screen("settings", "Settings", Icons.Default.Settings)

    @Serializable data object Account : Screen("account")
    @Serializable data object Login : Screen("login")
    @Serializable data class Album(val id: String) : Screen("album")
    @Serializable data class Artist(val id: String) : Screen("artist")
    @Serializable data class Playlist(val id: String) : Screen("playlist")

    // Settings sub-screens
    @Serializable data object Appearance : Screen("appearance")
    @Serializable data object PlayerAudio : Screen("player_audio")
    @Serializable data object Integrations : Screen("integrations")

    @Serializable data object Discord : Screen("discord")
    @Serializable data object History : Screen("history")

    @Serializable data object AndroidAuto : Screen("android_auto")
    @Serializable data object ContentFilters : Screen("content_filters")
    @Serializable data object AiTranslation : Screen("ai_translation")
    @Serializable data object Privacy : Screen("privacy")
    @Serializable data object Storage : Screen("storage")
    @Serializable data object BackupRestore : Screen("backup_restore")
    @Serializable data object Updates : Screen("updates")
    @Serializable data object About : Screen("about")
}

/**
 * Handles navigation events (forward and back) by updating the navigation state.
 */
class Navigator(val state: NavigationState){
    fun navigate(route: NavKey){
        if (route in state.backStacks.keys){
            // This is a top level route, just switch to it.
            state.topLevelRoute = route
        } else {
            state.backStacks[state.topLevelRoute]?.add(route)
        }
    }

    fun goBack(){
        val currentStack = state.backStacks[state.topLevelRoute] ?:
        error("Stack for ${state.topLevelRoute} not found")
        val currentRoute = currentStack.last()

        // If we're at the base of the current route, go back to the start route stack.
        if (currentRoute == state.topLevelRoute){
            state.topLevelRoute = state.startRoute
        } else {
            currentStack.removeLastOrNull()
        }
    }
}

@Composable
fun BottomBar(
    navigator: Navigator,
    navigationState: NavigationState,
    modifier: Modifier = Modifier,
) {
    val items = listOf(Screen.Home, Screen.Search, Screen.Library)
    val currentRoute = navigationState.backStacks[navigationState.topLevelRoute]?.last()

    val showBottomBar = items.any { it == currentRoute }

    AnimatedVisibility(
        visible = showBottomBar,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        NavigationBar {
            items.forEach { screen ->
                NavigationBarItem(
                    icon = { screen.icon?.let { Icon(it, contentDescription = screen.label) } },
                    label = { screen.label?.let { Text(it) } },
                    selected = currentRoute == screen,
                    onClick = {
                        navigator.navigate(screen)
                    },
                )
            }
        }
    }
}
