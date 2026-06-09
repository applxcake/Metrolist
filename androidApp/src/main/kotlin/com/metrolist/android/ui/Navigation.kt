package com.metrolist.android.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import com.metrolist.android.R
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import timber.log.Timber
import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Contextual
import kotlinx.serialization.Serializable

@Serializable
sealed class Screen(
    val label: String? = null,
    @Contextual val iconRes: Int = 0,
    @Contextual val iconFilledRes: Int = 0,
) : NavKey {
    // Navigation bar items
    @Serializable
    data object Home : Screen("Home", R.drawable.ic_home_outlined, R.drawable.ic_home_filled)

    @Serializable
    data object Library : Screen("Library", R.drawable.ic_library_music_outlined, R.drawable.ic_library_music_filled)

    @Serializable
    data object Search : Screen("Search", R.drawable.ic_search_outlined, R.drawable.ic_search_filled)

    @Serializable
    data object Settings : Screen("Settings", R.drawable.ic_settings_outlined, R.drawable.ic_settings_filled)

    @Serializable
    data object Account : Screen()

    @Serializable
    data object Statistics : Screen()

    @Serializable
    data object Login : Screen()

    @Serializable
    data object TokenLogin : Screen()

    // Album, artist and the playlist screen
    @Serializable
    data class Album(
        val id: String,
    ) : Screen()

    @Serializable
    data class Artist(
        val id: String,
    ) : Screen()

    @Serializable
    data class Playlist(
        val id: String,
    ) : Screen()

    // Settings sub-screens
    @Serializable
    data object Appearance : Screen()

    @Serializable
    data object PlayerAudio : Screen()

    @Serializable
    data object Integrations : Screen()

    @Serializable
    data object Discord : Screen()

    @Serializable
    data object LastFm : Screen()

    @Serializable
    data object ListenTogether : Screen()

    @Serializable
    data object History : Screen()

    @Serializable
    data object AndroidAuto : Screen()

    @Serializable
    data object ContentFilters : Screen()

    @Serializable
    data object Lyrics : Screen()

    @Serializable
    data object LyricsSource : Screen()

    @Serializable
    data object LyricsAiTranslation : Screen()

    @Serializable
    data object LyricsRomanization : Screen()

    @Serializable
    data object Privacy : Screen()

    @Serializable
    data object Storage : Screen()

    @Serializable
    data object BackupRestore : Screen()

    @Serializable
    data object Updates : Screen()

    @Serializable
    data object About : Screen()

    @Serializable
    data object Style : Screen()

    @Serializable
    data object PlayerStyle : Screen()
}

/** True when the bottom mini player strip should be hidden so it does not cover the screen. */
fun NavKey.shouldHideMiniPlayerOverlay(): Boolean {
    if (this !is Screen) return false
    return when (this) {
        Screen.TokenLogin,
        Screen.Discord,
        -> true
        else -> false
    }
}

/**
 * Handles navigation events (forward and back) by updating the navigation state.
 */
class Navigator(
    val state: NavigationState,
) {
    fun navigate(route: NavKey) {
        if (route in state.backStacks.keys) {
            // This is a top level route, just switch to it.
            state.topLevelRoute = route
        } else {
            state.backStacks[state.topLevelRoute]?.add(route)
        }
    }

    fun goBack() {
        val currentStack =
            state.backStacks[state.topLevelRoute]
                ?: error("Stack for ${state.topLevelRoute} not found")
        val currentRoute = currentStack.last()

        // If we're at the base of the current route, go back to the start route stack.
        if (currentRoute == state.topLevelRoute) {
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

    val hapticManager = rememberHapticManager()

    AnimatedVisibility(
        visible = showBottomBar,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier,
    ) {
        NavigationBar {
            items.forEach { screen ->
                val isSelected = currentRoute == screen
                NavigationBarItem(
                    icon = {
                        val iconRes = if (isSelected) screen.iconFilledRes else screen.iconRes
                        if (iconRes != 0) {
                            Icon(painterResource(iconRes), contentDescription = screen.label)
                        }
                    },
                    label = { screen.label?.let { Text(it) } },
                    selected = isSelected,
                    onClick = {
                        Timber.tag("Haptics").d("Trigger BottomBar navigation click screen=%s", screen.label)
                        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                        navigator.navigate(screen)
                    },
                )
            }
        }
    }
}
