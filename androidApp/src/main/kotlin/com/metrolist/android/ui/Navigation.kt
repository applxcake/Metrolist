package com.metrolist.android.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.metrolist.android.R
import com.metrolist.android.ui.component.BottomSheetState
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

@Serializable
data class AlbumSeed(
    val id: String,
    val title: String,
    val thumbnail: String? = null,
)

@Serializable
sealed class Screen(
    @Transient val labelRes: Int? = null,
    @Transient val icon: ImageVector? = null,
    @Transient val iconFilled: ImageVector? = null,
) : NavKey {
    // Navigation bar items
    @Serializable
    data object Home : Screen(R.string.home, MetrolistIcons.Outlined.Home, MetrolistIcons.Filled.Home)

    @Serializable
    data object Library : Screen(R.string.filter_library, MetrolistIcons.Outlined.LibraryMusic, MetrolistIcons.Filled.LibraryMusic)

    @Serializable
    data object Search : Screen(R.string.search, MetrolistIcons.Outlined.Search, MetrolistIcons.Filled.Search)

    @Serializable
    data object EasterEgg : Screen(R.string.mysterious_fourth_tab, MetrolistIcons.Filled.QuestionMark, MetrolistIcons.Filled.QuestionMark)

    @Serializable
    data object Settings : Screen(R.string.settings, MetrolistIcons.Outlined.Settings, MetrolistIcons.Filled.Settings)

    @Serializable
    data object Account : Screen(R.string.account, MetrolistIcons.Outlined.AccountCircle, MetrolistIcons.Filled.AccountCircle)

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
    data object ListenBrainz : Screen()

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
        Screen.Settings,
        Screen.Appearance,
        Screen.Style,
        Screen.PlayerStyle,
        Screen.PlayerAudio,
        Screen.Integrations,
        Screen.TokenLogin,
        Screen.Discord,
        Screen.LastFm,
        Screen.ListenBrainz,
        Screen.ListenTogetherSettings,
        Screen.ListenTogetherServer,
        Screen.ListenTogetherBlockedUsers,
        Screen.ListenTogetherLogs,
        Screen.AndroidAuto,
        Screen.ContentFilters,
        Screen.Lyrics,
        Screen.LyricsSource,
        Screen.LyricsAiTranslation,
        Screen.LyricsRomanization,
        Screen.Privacy,
        Screen.HiddenPlaylists,
        Screen.BlockedSongs,
        Screen.BlockedArtists,
        Screen.Storage,
        Screen.BackupRestore,
        Screen.Updates,
        Screen.About,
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
    onSearchLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = visibleNavigationItems()

    val hapticManager = rememberHapticManager()
    val scope = rememberCoroutineScope()
    var suppressSearchClick by remember { mutableStateOf(false) }
    val slimNavBar = Settings.shared.slimNavBar
    val recognizeNearbyMusic = stringResource(R.string.recognize_nearby_music)

    val navigationBarBottomPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val navBarTotalHeight = navigationBarBottomPadding + navigationBarContentHeight

    val barModifier =
        modifier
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
    fun ItemIcon(
        screen: Screen,
        isSelected: Boolean,
    ) {
        val label = screen.labelRes?.let { stringResource(it) }
        val motionProgress by animateFloatAsState(
            targetValue = if (isSelected) 1f else 0f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
            label = "${screen::class.simpleName} icon motion",
        )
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
                Icon(
                    icon,
                    contentDescription = label,
                    modifier =
                        Modifier.graphicsLayer {
                            scaleX = 0.9f + motionProgress * 0.1f
                            scaleY = scaleX
                            rotationZ =
                                when (screen) {
                                    Screen.Search -> (1f - motionProgress) * -18f
                                    Screen.Library -> (1f - motionProgress) * 8f
                                    else -> 0f
                                }
                            translationY = if (screen == Screen.Home) (1f - motionProgress) * 5f else 0f
                        },
                )
            }
        }
    }

    fun onItemClick(screen: Screen) {
        if (screen == Screen.Search && suppressSearchClick) {
            suppressSearchClick = false
            return
        }
        Timber.tag("Haptics").d("Trigger BottomBar navigation click screen=%s", screen)
        hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
        navigator.navigate(screen)
    }

    fun searchLongPressModifier(screen: Screen): Modifier =
        if (screen == Screen.Search && Settings.shared.voiceSearchEnabled) {
            Modifier
                .semantics {
                    customActions =
                        listOf(
                            CustomAccessibilityAction(recognizeNearbyMusic) {
                                hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                                onSearchLongClick()
                                true
                            },
                        )
                }.navigationLongPress(
                    onLongPress = {
                        suppressSearchClick = true
                        hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                        onSearchLongClick()
                    },
                    onLongPressRelease = {
                        scope.launch {
                            delay(100.milliseconds)
                            suppressSearchClick = false
                        }
                    },
                )
        } else {
            Modifier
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
                    modifier = searchLongPressModifier(screen),
                )
            }
        }
    } else {
        NavigationBar(modifier = barModifier) {
            items.forEach { screen ->
                val isSelected = navigationState.topLevelRoute == screen
                NavigationBarItem(
                    icon = { ItemIcon(screen, isSelected) },
                    label = { screen.labelRes?.let { Text(stringResource(it)) } },
                    selected = isSelected,
                    onClick = { onItemClick(screen) },
                    modifier = searchLongPressModifier(screen),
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
    onSearchLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val items = visibleNavigationItems()
    val hapticManager = rememberHapticManager()
    val scope = rememberCoroutineScope()
    var suppressSearchClick by remember { mutableStateOf(false) }
    val recognizeNearbyMusic = stringResource(R.string.recognize_nearby_music)

    fun searchLongPressModifier(screen: Screen): Modifier =
        if (screen == Screen.Search && Settings.shared.voiceSearchEnabled) {
            Modifier
                .semantics {
                    customActions =
                        listOf(
                            CustomAccessibilityAction(recognizeNearbyMusic) {
                                hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                                onSearchLongClick()
                                true
                            },
                        )
                }.navigationLongPress(
                    onLongPress = {
                        suppressSearchClick = true
                        hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                        onSearchLongClick()
                    },
                    onLongPressRelease = {
                        scope.launch {
                            delay(100.milliseconds)
                            suppressSearchClick = false
                        }
                    },
                )
        } else {
            Modifier
        }

    @Composable
    fun ItemIcon(
        screen: Screen,
        isSelected: Boolean,
    ) {
        val label = screen.labelRes?.let { stringResource(it) }
        val motionProgress by animateFloatAsState(
            targetValue = if (isSelected) 1f else 0f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow),
            label = "${screen::class.simpleName} rail icon motion",
        )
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
                Icon(
                    icon,
                    contentDescription = label,
                    modifier =
                        Modifier.graphicsLayer {
                            scaleX = 0.9f + motionProgress * 0.1f
                            scaleY = scaleX
                            rotationZ =
                                when (screen) {
                                    Screen.Search -> (1f - motionProgress) * -18f
                                    Screen.Library -> (1f - motionProgress) * 8f
                                    else -> 0f
                                }
                            translationY = if (screen == Screen.Home) (1f - motionProgress) * 5f else 0f
                        },
                )
            }
        }
    }

    WideNavigationRail(
        modifier = modifier.focusGroup().focusRestorer(selectedItemFocusRequester),
        arrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically),
        colors =
            WideNavigationRailDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
    ) {
        items.forEachIndexed { index, screen ->
            val isSelected = navigationState.topLevelRoute == screen
            WideNavigationRailItem(
                selected = isSelected,
                onClick = {
                    if (screen == Screen.Search && suppressSearchClick) {
                        suppressSearchClick = false
                        return@WideNavigationRailItem
                    }
                    Timber.tag("Haptics").d("Trigger SideNavigationRail navigation click screen=%s", screen)
                    hapticManager.performHapticFeedback(HapticType.VIRTUAL_KEY)
                    navigator.navigate(screen)
                },
                icon = { ItemIcon(screen, isSelected) },
                label = { screen.labelRes?.let { Text(stringResource(it)) } },
                railExpanded = false,
                modifier =
                    Modifier
                        .padding(horizontal = 12.dp)
                        .then(
                            if (index == items.lastIndex) {
                                Modifier.focusProperties { down = bottomExitFocusRequester }
                            } else {
                                Modifier
                            },
                        ).then(if (isSelected) Modifier.focusRequester(selectedItemFocusRequester) else Modifier)
                        .then(searchLongPressModifier(screen)),
            )
        }
    }
}

private fun visibleNavigationItems(): List<Screen> =
    buildList {
        if (Settings.shared.showBottomNavHome) add(Screen.Home)
        if (Settings.shared.showBottomNavSearch) add(Screen.Search)
        if (Settings.shared.showBottomNavLibrary) add(Screen.Library)
        if (isEmpty()) add(Screen.EasterEgg)
    }

private fun Modifier.navigationLongPress(
    onLongPress: () -> Unit,
    onLongPressRelease: () -> Unit,
): Modifier {
    var keyLongPressHandled = false
    return pointerInput(onLongPress) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            val releasedBeforeLongPress =
                withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                    waitForUpOrCancellation()
                    true
                }
            if (releasedBeforeLongPress == null) {
                onLongPress()
                waitForUpOrCancellation()
                onLongPressRelease()
            }
        }
    }.onPreviewKeyEvent { event ->
        val isActivationKey = event.key == Key.DirectionCenter || event.key == Key.Enter
        if (!isActivationKey) return@onPreviewKeyEvent false
        if (event.type == KeyEventType.KeyUp && keyLongPressHandled) {
            keyLongPressHandled = false
            onLongPressRelease()
            return@onPreviewKeyEvent true
        }
        if (
            event.type == KeyEventType.KeyDown &&
            event.nativeKeyEvent.repeatCount > 0 &&
            !keyLongPressHandled
        ) {
            keyLongPressHandled = true
            onLongPress()
            true
        } else {
            false
        }
    }
}
