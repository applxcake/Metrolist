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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import com.metrolist.android.R
import com.metrolist.android.ui.component.BottomSheetState
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.AlbumSeed
import com.metrolist.shared.ui.navigation.Screen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

val Screen.labelRes: Int?
    get() =
        when (this) {
            Screen.Home -> R.string.home
            Screen.Library -> R.string.filter_library
            Screen.Search -> R.string.search
            Screen.EasterEgg -> R.string.mysterious_fourth_tab
            Screen.Settings -> R.string.settings
            Screen.Account -> R.string.account
            else -> null
        }

val Screen.icon: ImageVector?
    get() =
        when (this) {
            Screen.Home -> MetrolistIcons.Outlined.Home
            Screen.Library -> MetrolistIcons.Outlined.LibraryMusic
            Screen.Search -> MetrolistIcons.Outlined.Search
            Screen.Settings -> MetrolistIcons.Outlined.Settings
            Screen.Account -> MetrolistIcons.Outlined.AccountCircle
            else -> null
        }

val Screen.iconFilled: ImageVector?
    get() =
        when (this) {
            Screen.Home -> MetrolistIcons.Filled.Home
            Screen.Library -> MetrolistIcons.Filled.LibraryMusic
            Screen.Search -> MetrolistIcons.Filled.Search
            Screen.EasterEgg -> MetrolistIcons.Filled.QuestionMark
            Screen.Settings -> MetrolistIcons.Filled.Settings
            Screen.Account -> MetrolistIcons.Filled.AccountCircle
            else -> null
        }

/**
 * Handles navigation events (forward and back) by updating the navigation state.
 */
class Navigator(
    val state: NavigationState,
) {
    fun navigate(route: NavKey) {
        if (route in state.backStacks.keys) {
            if (route == state.topLevelRoute) {
                val stack = state.backStacks.getValue(route)
                while (stack.size > 1) stack.removeLastOrNull()
            }
            state.topLevelRoute = route
        } else {
            val stack = state.backStacks[state.topLevelRoute] ?: return
            if (stack.lastOrNull() != route) {
                stack.add(route)
            }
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
    onScrollToTop: (Screen) -> Unit = {},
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
        val shouldScrollToTop =
            navigationState.topLevelRoute == screen &&
                (screen == Screen.Home || screen == Screen.Library)
        navigator.navigate(screen)
        if (shouldScrollToTop) onScrollToTop(screen)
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
    onScrollToTop: (Screen) -> Unit = {},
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
                    val shouldScrollToTop =
                        navigationState.topLevelRoute == screen &&
                            (screen == Screen.Home || screen == Screen.Library)
                    navigator.navigate(screen)
                    if (shouldScrollToTop) onScrollToTop(screen)
                },
                icon = { ItemIcon(screen, isSelected) },
                label = {
                    screen.labelRes?.let {
                        Text(
                            text = stringResource(it),
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                railExpanded = false,
                modifier =
                    Modifier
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
