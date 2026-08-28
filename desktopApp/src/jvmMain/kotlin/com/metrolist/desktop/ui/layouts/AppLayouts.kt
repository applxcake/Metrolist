/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
    ExperimentalFoundationApi::class,
)

package com.metrolist.desktop.ui.layouts

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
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
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.AdaptiveFormFactor
import com.metrolist.shared.ui.navigation.AdaptiveLayout
import com.metrolist.shared.ui.navigation.AdaptiveNavigationItem
import com.metrolist.shared.ui.navigation.AdaptiveNavigationScaffold
import com.metrolist.shared.ui.navigation.AdaptiveWidthBreakpoint
import com.metrolist.shared.ui.navigation.currentAdaptiveLayout
import com.metrolist.shared.ui.navigation.isNavigationBar
import org.jetbrains.compose.resources.stringResource
import java.awt.Cursor

data class LayoutState(
    val searchText: String,
    val onSearchChange: (String) -> Unit,
    val isSearchFocused: Boolean,
    val onSearchFocusChange: (Boolean) -> Unit,
    val selectedNavIndex: Int,
    val onNavSelect: (Int) -> Unit,
)

private var searchText by mutableStateOf("")
private const val MIN_NAVIGATION_RAIL_WIDTH_DP = 96f
private const val EXPANDED_NAVIGATION_RAIL_WIDTH_DP = 176f
private const val MAX_NAVIGATION_RAIL_WIDTH_DP = 360f

private var isSearchFocused by mutableStateOf(false)
private var selectedNavIndex by mutableIntStateOf(getDefaultNavIndex())
private var selectedNavId by
    mutableStateOf(
        LibraryState.sidebarNavItems
            .filter(NavItem::visible)
            .getOrNull(selectedNavIndex)
            ?.id,
    )
private var navigationRailWidthDp by
    mutableFloatStateOf(
        Settings.shared.desktopNavigationRailWidthDp.coerceIn(
            MIN_NAVIGATION_RAIL_WIDTH_DP,
            MAX_NAVIGATION_RAIL_WIDTH_DP,
        ),
    )

@Composable
private fun currentSelectedNavIndex(visibleItems: List<NavItem>): Int {
    val index = visibleItems.indexOfFirst { it.id == selectedNavId }.coerceAtLeast(0)
    val normalizedId = visibleItems.getOrNull(index)?.id
    LaunchedEffect(index, normalizedId) {
        selectedNavIndex = index
        selectedNavId = normalizedId
    }
    return index
}

private fun refreshActionFor(pageKey: String): (() -> Unit)? =
    when (pageKey) {
        LayoutConstants.PageKeys.HOME -> {
            HomeState::refresh
        }

        LayoutConstants.NavIds.LIBRARY -> {
            { LibraryContentState.fetchLibraryData(force = true) }
        }

        LayoutConstants.NavIds.HISTORY,
        LayoutConstants.NavIds.STATS,
        -> {
            LayoutUtils::refreshCurrentPage
        }

        else -> {
            null
        }
    }

private fun navIcons(navId: String): Pair<ImageVector, ImageVector> =
    when (navId) {
        LayoutConstants.NavIds.HOME -> MetrolistIcons.Outlined.Home to MetrolistIcons.Default.Home
        LayoutConstants.NavIds.LIBRARY -> MetrolistIcons.Outlined.LibraryMusic to MetrolistIcons.Default.LibraryMusic
        LayoutConstants.NavIds.HISTORY -> MetrolistIcons.Outlined.History to MetrolistIcons.Default.History
        LayoutConstants.NavIds.STATS -> MetrolistIcons.Outlined.BarChart4Bars to MetrolistIcons.Outlined.BarChart4Bars
        LayoutConstants.NavIds.TOGETHER -> MetrolistIcons.Outlined.Group to MetrolistIcons.Outlined.Group
        else -> MetrolistIcons.Default.QuestionMark to MetrolistIcons.Default.QuestionMark
    }

fun persistDesktopLayoutState() {
    Settings.shared.desktopNavigationRailWidthDp = navigationRailWidthDp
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
    val navigationSuiteType = adaptiveLayout.navigationSuiteType
    val isNavigationRail = !navigationSuiteType.isNavigationBar
    val railWidth = navigationRailWidthDp.dp
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val resizeInteractionSource = remember { MutableInteractionSource() }
    val isResizeHovered by resizeInteractionSource.collectIsHoveredAsState()
    val resizeCursor =
        remember {
            PointerIcon(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR))
        }
    val navigationItems =
        visibleItems.filter(NavItem::visible).mapNotNull { item ->
            val icons = navIcons(item.id)
            val labelResource =
                when (item.id) {
                    LayoutConstants.NavIds.HOME -> Res.string.home
                    LayoutConstants.NavIds.LIBRARY -> Res.string.filter_library
                    LayoutConstants.NavIds.HISTORY -> Res.string.history
                    LayoutConstants.NavIds.STATS -> Res.string.statistics
                    LayoutConstants.NavIds.TOGETHER -> Res.string.listen_together
                    else -> return@mapNotNull null
                }
            AdaptiveNavigationItem(
                key = item.id,
                label = stringResource(labelResource),
                icon = icons.first,
                selectedIcon = icons.second,
            )
        }

    Box(modifier) {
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
            modifier = Modifier.fillMaxSize(),
            navigationSuiteColors =
                NavigationSuiteDefaults.colors(
                    wideNavigationRailColors =
                        WideNavigationRailDefaults.colors(
                            containerColor = colorScheme.surfaceContainer,
                        ),
                ),
            navigationRailWidth = railWidth.takeIf { isNavigationRail },
            containerColor = colorScheme.surfaceContainer,
        ) {
            content(isNavigationRail)
        }

        if (isNavigationRail) {
            Box(
                modifier =
                    Modifier
                        .align(
                            if (layoutDirection == LayoutDirection.Ltr) {
                                Alignment.TopStart
                            } else {
                                Alignment.TopEnd
                            },
                        ).width(railWidth + 4.dp)
                        .fillMaxHeight(),
            ) {
                Box(
                    modifier =
                        Modifier
                            .align(
                                if (layoutDirection == LayoutDirection.Ltr) {
                                    Alignment.CenterEnd
                                } else {
                                    Alignment.CenterStart
                                },
                            ).width(8.dp)
                            .fillMaxHeight()
                            .hoverable(resizeInteractionSource)
                            .pointerHoverIcon(resizeCursor)
                            .draggable(
                                state =
                                    rememberDraggableState { delta ->
                                        val deltaDp = with(density) { delta.toDp().value }
                                        navigationRailWidthDp =
                                            (navigationRailWidthDp + deltaDp)
                                                .coerceIn(
                                                    MIN_NAVIGATION_RAIL_WIDTH_DP,
                                                    MAX_NAVIGATION_RAIL_WIDTH_DP,
                                                )
                                    },
                                orientation = Orientation.Horizontal,
                                reverseDirection = layoutDirection == LayoutDirection.Rtl,
                                onDragStopped = {
                                    Settings.shared.desktopNavigationRailWidthDp = navigationRailWidthDp
                                },
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier
                            .width(1.dp)
                            .fillMaxHeight()
                            .background(
                                if (isResizeHovered) {
                                    colorScheme.primary
                                } else {
                                    colorScheme.outlineVariant
                                },
                            ),
                    )
                }
            }
        }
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
    val currentNavIndex = currentSelectedNavIndex(visibleItems)
    val currentTitle by LayoutUtils.rememberCurrentTitle(visibleItems, currentNavIndex)
    val pageKey by LayoutUtils.rememberPageKey(searchText, visibleItems, currentNavIndex)
    val adaptiveLayout =
        currentAdaptiveLayout(
            AdaptiveFormFactor.DESKTOP,
            navigationRailExpanded = navigationRailWidthDp >= EXPANDED_NAVIGATION_RAIL_WIDTH_DP,
        )

    LaunchedEffect(Unit) {
        if (!com.metrolist.shared.state.NavigationState.canGoBack && !com.metrolist.shared.state.NavigationState.canGoForward) {
            com.metrolist.shared.state.NavigationState
                .navigateTo(mainTabIndex = currentNavIndex)
        }
    }

    LaunchedEffect(UiState.pendingNavTabIndex) {
        val index = UiState.pendingNavTabIndex ?: return@LaunchedEffect
        selectedNavIndex = index
        selectedNavId = visibleItems.getOrNull(index)?.id
        UiState.pendingNavTabIndex = null
    }

    val layoutState =
        LayoutState(
            searchText = searchText,
            onSearchChange = { searchText = it },
            isSearchFocused = isSearchFocused,
            onSearchFocusChange = {
                isSearchFocused = it
                UiState.isSearchFocused = it
            },
            selectedNavIndex = currentNavIndex,
            onNavSelect = { index ->
                selectedNavId = visibleItems.getOrNull(index)?.id
                LayoutUtils.clearNavigationAndReturn(
                    mainTabIndex = index,
                    clearSearch = { searchText = "" },
                    clearFocus = focusManager::clearFocus,
                )
                selectedNavIndex = index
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
                onRefresh = refreshActionFor(pageKey),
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
                onRefresh = refreshActionFor(pageKey),
            )
        }

        DesktopNavigationScaffold(
            visibleItems = visibleItems,
            layoutState = layoutState,
            adaptiveLayout = adaptiveLayout,
            colorScheme = colorScheme,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { isNavigationRail ->
            Column(Modifier.fillMaxSize()) {
                MainLayoutContent(
                    layoutState = layoutState,
                    colorScheme = colorScheme,
                    pageKey = pageKey,
                    isNavigationRail = isNavigationRail,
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
    pageKey: String,
    isNavigationRail: Boolean,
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
                pageKey = pageKey,
                layoutState = layoutState,
                colorScheme = colorScheme,
                isNavigationRail = isNavigationRail,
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
    pageKey: String,
    layoutState: LayoutState,
    colorScheme: ColorScheme,
    isNavigationRail: Boolean,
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
                pageKey = pageKey,
                searchText = layoutState.searchText,
                isSearchFocused = layoutState.isSearchFocused,
                onSearchChange = layoutState.onSearchChange,
                colorScheme = colorScheme,
                modifier = Modifier.fillMaxSize().padding(bottom = 8.dp),
                showFloatingControls = true,
                isSidebarVisible = isNavigationRail,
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

fun getDefaultNavIndex(): Int =
    LibraryState.sidebarNavItems
        .filter(NavItem::visible)
        .indexOfFirst { it.id == Settings.shared.defaultOpenTab }
        .coerceAtLeast(0)
