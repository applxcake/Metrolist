/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
)

package com.metrolist.desktop.ui.layouts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowScope
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.state.content.LibraryContentState
import com.metrolist.desktop.ui.components.AddToPlaylistDialog
import com.metrolist.desktop.ui.components.CustomTitleBar
import com.metrolist.desktop.ui.components.LyricsDrawer
import com.metrolist.desktop.ui.components.PersistentPlayerDrawer
import com.metrolist.desktop.ui.components.StandardBottomPlayer
import com.metrolist.desktop.ui.components.TopBarWithPlayer
import com.metrolist.desktop.ui.components.VideoMiniViewer
import com.metrolist.desktop.ui.screens.settings.SettingsOverlay
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.filter_library
import com.metrolist.shared.generated.resources.history
import com.metrolist.shared.generated.resources.home
import com.metrolist.shared.generated.resources.listen_together
import com.metrolist.shared.generated.resources.statistics
import com.metrolist.shared.settings.NavItem
import com.metrolist.shared.settings.NavigationId
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.AdaptiveFormFactor
import com.metrolist.shared.ui.navigation.AdaptiveLayout
import com.metrolist.shared.ui.navigation.AdaptiveNavigationItem
import com.metrolist.shared.ui.navigation.AdaptiveNavigationScaffold
import com.metrolist.shared.ui.navigation.AdaptiveWidthBreakpoint
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.ui.navigation.currentAdaptiveLayout
import com.metrolist.shared.ui.navigation.isNavigationBar
import com.metrolist.shared.ui.navigation.navigationId
import com.metrolist.shared.ui.navigation.screenForNavigationId
import org.jetbrains.compose.resources.stringResource

data class LayoutState(
    val searchText: String,
    val onSearchChange: (String) -> Unit,
    val isSearchFocused: Boolean,
    val onSearchFocusChange: (Boolean) -> Unit,
    val selectedNavIndex: Int,
    val onNavSelect: (Int) -> Unit,
)

private var searchText by mutableStateOf("")
private var isSearchFocused by mutableStateOf(false)
private var selectedNavId by mutableStateOf(Settings.shared.defaultOpenTab)

private fun currentSelectedNavIndex(
    visibleItems: List<NavItem>,
    navigationId: String?,
): Int = visibleItems.indexOfFirst { it.id == navigationId }.coerceAtLeast(0)

private fun refreshActionFor(route: Screen): (() -> Unit)? =
    when (route) {
        Screen.Home -> {
            HomeState::refresh
        }

        Screen.Library -> {
            { LibraryContentState.fetchLibraryData(force = true) }
        }

        Screen.History,
        Screen.Statistics,
        -> {
            { LayoutUtils.refreshCurrentPage(route) }
        }

        else -> {
            null
        }
    }

private fun navIcons(navId: String): Pair<ImageVector, ImageVector> =
    when (navId) {
        NavigationId.HOME -> MetrolistIcons.Outlined.Home to MetrolistIcons.Default.Home
        NavigationId.LIBRARY -> MetrolistIcons.Outlined.LibraryMusic to MetrolistIcons.Default.LibraryMusic
        NavigationId.HISTORY -> MetrolistIcons.Outlined.History to MetrolistIcons.Default.History
        NavigationId.STATISTICS -> MetrolistIcons.Outlined.BarChart4Bars to MetrolistIcons.Outlined.BarChart4Bars
        NavigationId.LISTEN_TOGETHER -> MetrolistIcons.Outlined.Group to MetrolistIcons.Outlined.Group
        else -> MetrolistIcons.Default.QuestionMark to MetrolistIcons.Default.QuestionMark
    }

@Composable
private fun DesktopNavigationScaffold(
    visibleItems: List<NavItem>,
    layoutState: LayoutState,
    adaptiveLayout: AdaptiveLayout,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    content: @Composable (isNavigationRail: Boolean) -> Unit,
) {
    val isNavigationRail = !adaptiveLayout.navigationSuiteType.isNavigationBar
    val navigationItems =
        visibleItems.filter(NavItem::visible).mapNotNull { item ->
            val icons = navIcons(item.id)
            val labelResource =
                when (item.id) {
                    NavigationId.HOME -> Res.string.home
                    NavigationId.LIBRARY -> Res.string.filter_library
                    NavigationId.HISTORY -> Res.string.history
                    NavigationId.STATISTICS -> Res.string.statistics
                    NavigationId.LISTEN_TOGETHER -> Res.string.listen_together
                    else -> return@mapNotNull null
                }
            AdaptiveNavigationItem(
                key = item.id,
                label = stringResource(labelResource),
                icon = icons.first,
                selectedIcon = icons.second,
            )
        }

    AdaptiveNavigationScaffold(
        layout = adaptiveLayout,
        items = navigationItems,
        selectedKey = visibleItems.getOrNull(layoutState.selectedNavIndex)?.id,
        onSelect = { id ->
            visibleItems.indexOfFirst { it.id == id }.takeIf { it >= 0 }?.let { index ->
                selectedNavId = id
                layoutState.onNavSelect(index)
            }
        },
        modifier = modifier.fillMaxSize(),
        navigationSuiteColors =
            NavigationSuiteDefaults.colors(
                wideNavigationRailColors =
                    WideNavigationRailDefaults.colors(
                        containerColor = colorScheme.surfaceContainer,
                    ),
            ),
        containerColor = colorScheme.background,
        itemModifier = {
            if (isNavigationRail) {
                Modifier.fillMaxWidth().padding(start = 4.dp)
            } else {
                Modifier
            }
        },
    ) {
        content(isNavigationRail)
    }
}

@Composable
fun WindowScope.ExpressLayout(
    onMaximized: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
) {
    AdaptiveDesktopLayout(
        onMaximized = onMaximized,
        toggleWindowFullscreen = toggleWindowFullscreen,
        playerInTopBar = false,
    )
}

@Composable
fun WindowScope.ComfortableLayout(
    onMaximized: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
) {
    AdaptiveDesktopLayout(
        onMaximized = onMaximized,
        toggleWindowFullscreen = toggleWindowFullscreen,
        playerInTopBar = false,
    )
}

@Composable
fun WindowScope.FocusedLayout(
    onMaximized: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
) {
    AdaptiveDesktopLayout(
        onMaximized = onMaximized,
        toggleWindowFullscreen = toggleWindowFullscreen,
        playerInTopBar = true,
    )
}

@Composable
fun WindowScope.DynamicLayout(
    onMaximized: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
) {
    AdaptiveDesktopLayout(
        onMaximized = onMaximized,
        toggleWindowFullscreen = toggleWindowFullscreen,
        playerInTopBar = true,
    )
}

@Composable
private fun WindowScope.AdaptiveDesktopLayout(
    onMaximized: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
    playerInTopBar: Boolean,
) {
    val colorScheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current
    val visibleItems by LayoutUtils.rememberVisibleNavItems()
    val navigator = LocalNavigator.current
    val route = navigator.state.currentRoute
    val routeNavigationId = route.navigationId
    val currentNavIndex = currentSelectedNavIndex(visibleItems, routeNavigationId ?: selectedNavId)
    val currentTitle by LayoutUtils.rememberCurrentTitle(route, visibleItems, currentNavIndex)
    val adaptiveLayout = currentAdaptiveLayout(AdaptiveFormFactor.DESKTOP)

    LaunchedEffect(route) {
        routeNavigationId?.let { selectedNavId = it }
        if (routeNavigationId != null && route != Screen.Search) searchText = ""
    }

    val layoutState =
        LayoutState(
            searchText = searchText,
            onSearchChange = { value ->
                searchText = value
                if (value.isNotEmpty() && navigator.state.currentRoute != Screen.Search) {
                    navigator.navigate(Screen.Search)
                }
            },
            isSearchFocused = isSearchFocused,
            onSearchFocusChange = {
                isSearchFocused = it
                UiState.isSearchFocused = it
            },
            selectedNavIndex = currentNavIndex,
            onNavSelect = onNavSelect@{ index ->
                val item = visibleItems.getOrNull(index) ?: return@onNavSelect
                val destination = screenForNavigationId(item.id) ?: return@onNavSelect
                selectedNavId = item.id
                searchText = ""
                focusManager.clearFocus()
                navigator.navigate(destination)
            },
        )

    Column(Modifier.fillMaxSize()) {
        if (playerInTopBar) {
            TopBarWithPlayer(
                colorScheme = colorScheme,
                searchText = layoutState.searchText,
                onSearchChange = layoutState.onSearchChange,
                onSearchFocusChange = layoutState.onSearchFocusChange,
                onMaximized = onMaximized,
                toggleWindowFullscreen = toggleWindowFullscreen,
                showSearchInTopBar = true,
                onNavSelect = layoutState.onNavSelect,
                onRefresh = refreshActionFor(route),
            )
        } else {
            CustomTitleBar(
                title = currentTitle,
                colorScheme = colorScheme,
                searchText = layoutState.searchText,
                onSearchChange = layoutState.onSearchChange,
                onSearchFocusChange = layoutState.onSearchFocusChange,
                onMaximize = onMaximized,
                selectedNavIndex = layoutState.selectedNavIndex,
                onNavSelect = layoutState.onNavSelect,
                hideSearch = adaptiveLayout.widthBreakpoint <= AdaptiveWidthBreakpoint.MEDIUM,
                onRefresh = refreshActionFor(route),
            )
        }

        DesktopNavigationScaffold(
            visibleItems = visibleItems,
            layoutState = layoutState,
            adaptiveLayout = adaptiveLayout,
            colorScheme = colorScheme,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { _ ->
            Column(Modifier.fillMaxSize()) {
                MainLayoutContent(
                    layoutState = layoutState,
                    colorScheme = colorScheme,
                    route = route,
                )

                if (!playerInTopBar && PlayerState.currentTrack != null && !PlayerState.isExpanded) {
                    StandardBottomPlayer(colorScheme, toggleWindowFullscreen)
                }

                AddToPlaylistDialog()

                if (UiState.showSettings) {
                    SettingsOverlay(colorScheme)
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.ColumnScope.MainLayoutContent(
    layoutState: LayoutState,
    colorScheme: ColorScheme,
    route: Screen,
) {
    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxSize()) {
        val availableSupportingWidth = (maxWidth - LayoutConstants.MinimumPrimaryPaneWidth).coerceAtLeast(0.dp)
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(colorScheme.surfaceContainer),
        ) {
            StandardContentSurface(
                route = route,
                layoutState = layoutState,
                colorScheme = colorScheme,
            )

            Surface(
                modifier = Modifier.fillMaxHeight(),
                color = colorScheme.surface,
            ) {
                PersistentPlayerDrawer(
                    colorScheme = colorScheme,
                    availableWidth = availableSupportingWidth,
                    modifier = Modifier.fillMaxHeight(),
                )
            }

            LyricsDrawer(
                colorScheme = colorScheme,
                availableWidth = availableSupportingWidth,
                modifier = Modifier.fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun RowScope.StandardContentSurface(
    route: Screen,
    layoutState: LayoutState,
    colorScheme: ColorScheme,
) {
    Surface(
        modifier =
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(
                    start = 8.dp,
                    end = if (!UiState.showPersistentPlayerDrawer && !UiState.showLyricsDrawer) 8.dp else 0.dp,
                ),
        shape =
            RoundedCornerShape(
                topStart = 16.dp,
                topEnd = if (!UiState.showPersistentPlayerDrawer && !UiState.showLyricsDrawer) 16.dp else 0.dp,
                bottomStart = 16.dp,
                bottomEnd = if (!UiState.showPersistentPlayerDrawer && !UiState.showLyricsDrawer) 16.dp else 0.dp,
            ),
        color = colorScheme.surfaceContainer,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AppContentHost(
                route = route,
                onSearchChange = layoutState.onSearchChange,
                colorScheme = colorScheme,
                modifier = Modifier.fillMaxSize().padding(bottom = 8.dp),
            )
            VideoMiniViewer(
                colorScheme = colorScheme,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 16.dp),
            )
        }
    }
}
