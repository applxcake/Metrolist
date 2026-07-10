package com.metrolist.android.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.focusGroup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.metrolist.android.ui.component.BottomSheetState
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import timber.log.Timber

@Serializable
data class AlbumSeed(
    val id: String,
    val title: String,
    val thumbnail: String? = null,
)

@Serializable
sealed class Screen(
    val label: String? = null,
    @Transient val icon: ImageVector? = null,
    @Transient val iconFilled: ImageVector? = null,
) : NavKey {
    // Navigation bar items
    @Serializable
    data object Home : Screen("Home", MetrolistIcons.Outlined.Home, MetrolistIcons.Filled.Home)

    @Serializable
    data object Library : Screen("Library", MetrolistIcons.Outlined.LibraryMusic, MetrolistIcons.Filled.LibraryMusic)

    @Serializable
    data object Search : Screen("Search", MetrolistIcons.Outlined.Search, MetrolistIcons.Filled.Search)

    @Serializable
    data object Settings : Screen("Settings", MetrolistIcons.Outlined.Settings, MetrolistIcons.Filled.Settings)

    @Serializable
    data object Account : Screen("Account", MetrolistIcons.Outlined.AccountCircle, MetrolistIcons.Filled.AccountCircle)

    @Serializable
    data object Statistics : Screen()

    @Serializable
    data class StatisticsDetail(
        val detail: String,
        val period: String,
    ) : Screen()

    @Serializable
    data object Recognition : Screen()

    @Serializable
    data object Login : Screen()

    @Serializable
    data object TokenLogin : Screen()

    // Album, artist and the playlist screen
    @Serializable
    data class Album(
        val id: String,
        val gallery: List<AlbumSeed> = emptyList(),
    ) : Screen()

    @Serializable
    data class Artist(
        val id: String,
    ) : Screen()

    @Serializable
    data class Playlist(
        val id: String,
    ) : Screen()

    @Serializable
    data class Podcast(
        val id: String,
    ) : Screen()

    @Serializable
    data class HomeSection(
        val key: String,
        val title: String,
    ) : Screen()

    @Serializable
    data class Browse(
        val browseId: String,
        val params: String? = null,
        val title: String? = null,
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
    data object ListenTogetherSettings : Screen()

    @Serializable
    data object ListenTogetherServer : Screen()

    @Serializable
    data object ListenTogetherBlockedUsers : Screen()

    @Serializable
    data object ListenTogetherLogs : Screen()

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
    data object HiddenPlaylists : Screen()

    @Serializable
    data object BlockedSongs : Screen()

    @Serializable
    data object BlockedArtists : Screen()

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

    @Serializable
    data class AutoPlaylist(
        val type: String,
    ) : Screen()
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

    fun goBack(): Boolean {
        val currentStack =
            state.backStacks[state.topLevelRoute]
                ?: error("Stack for ${state.topLevelRoute} not found")
        val currentRoute = currentStack.last()

        // If we're at the base of the current route, go back to the start route stack.
        if (currentRoute == state.topLevelRoute) {
            if (state.topLevelRoute == state.startRoute) return false
            state.topLevelRoute = state.startRoute
        } else {
            currentStack.removeLastOrNull()
        }
        return true
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun BottomBar(
    navigator: Navigator,
    navigationState: NavigationState,
    playerBottomSheetState: BottomSheetState,
    navigationBarHeight: Dp,
    navigationBarContentHeight: Dp,
    modifier: Modifier = Modifier,
) {
    val items = listOf(Screen.Home, Screen.Search, Screen.Library)

    val hapticManager = rememberHapticManager()
    val slimNavBar = Settings.shared.slimNavBar

    val navigationBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val navBarTotalHeight = navigationBarBottomPadding + navigationBarContentHeight

    val barModifier = modifier
        .height(navBarTotalHeight)
        .graphicsLayer {
            val navBarHeightPx = navigationBarHeight.toPx()
            val totalHeightPx = navBarTotalHeight.toPx()

            translationY =
                if (navBarHeightPx == 0f) {
                    totalHeightPx
                } else {
                    // Read progress only during draw phase
                    val progress = playerBottomSheetState.progress.coerceIn(0f, 1f)
                    val slideOffset = totalHeightPx * progress
                    val hideOffset =
                        totalHeightPx * (1 - navBarHeightPx / navigationBarContentHeight.toPx())
                    slideOffset + hideOffset
                }
        }

    @Composable
    fun ItemIcon(screen: Screen, isSelected: Boolean) {
        AnimatedContent(
            targetState = isSelected,
            transitionSpec = {
                (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith
                    (fadeOut() + scaleOut(targetScale = 0.8f))
            },
            contentKey = { it },
        ) { selected ->
            val icon = if (selected) screen.iconFilled else screen.icon
            if (icon != null) {
                Icon(icon, contentDescription = screen.label)
            }
        }
    }

    fun onItemClick(screen: Screen) {
        Timber.tag("Haptics").d("Trigger BottomBar navigation click screen=%s", screen.label)
        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
        navigator.navigate(screen)
    }

    if (slimNavBar) {
        ShortNavigationBar(modifier = barModifier) {
            items.forEach { screen ->
                val isSelected = navigationState.topLevelRoute == screen
                ShortNavigationBarItem(
                    icon = { ItemIcon(screen, isSelected) },
                    label = null,
                    selected = isSelected,
                    onClick = { onItemClick(screen) },
                )
            }
        }
    } else {
        NavigationBar(modifier = barModifier) {
            items.forEach { screen ->
                val isSelected = navigationState.topLevelRoute == screen
                NavigationBarItem(
                    icon = { ItemIcon(screen, isSelected) },
                    label = { screen.label?.let { Text(it) } },
                    selected = isSelected,
                    onClick = { onItemClick(screen) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SideNavigationRail(
    navigator: Navigator,
    navigationState: NavigationState,
    selectedItemFocusRequester: FocusRequester = FocusRequester.Default,
    bottomExitFocusRequester: FocusRequester = FocusRequester.Default,
    modifier: Modifier = Modifier,
) {
    val items = listOf(Screen.Home, Screen.Search, Screen.Library)
    val hapticManager = rememberHapticManager()

    @Composable
    fun ItemIcon(screen: Screen, isSelected: Boolean) {
        AnimatedContent(
            targetState = isSelected,
            transitionSpec = {
                (fadeIn() + scaleIn(initialScale = 0.8f)) togetherWith
                    (fadeOut() + scaleOut(targetScale = 0.8f))
            },
            contentKey = { it },
        ) { selected ->
            val icon = if (selected) screen.iconFilled else screen.icon
            if (icon != null) {
                Icon(icon, contentDescription = screen.label)
            }
        }
    }

    WideNavigationRail(
        modifier = modifier.focusGroup().focusRestorer(selectedItemFocusRequester),
        arrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
    ) {
        items.forEachIndexed { index, screen ->
            val isSelected = navigationState.topLevelRoute == screen
            WideNavigationRailItem(
                selected = isSelected,
                onClick = {
                    Timber.tag("Haptics").d("Trigger SideNavigationRail navigation click screen=%s", screen.label)
                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                    navigator.navigate(screen)
                },
                icon = { ItemIcon(screen, isSelected) },
                label = { screen.label?.let { Text(it) } },
                railExpanded = false,
                modifier = Modifier
                    .padding(horizontal = 12.dp)
                    .then(
                        if (index == items.lastIndex) {
                            Modifier.focusProperties { down = bottomExitFocusRequester }
                        } else {
                            Modifier
                        },
                    )
                    .then(if (isSelected) Modifier.focusRequester(selectedItemFocusRequester) else Modifier),
            )
        }
    }
}
