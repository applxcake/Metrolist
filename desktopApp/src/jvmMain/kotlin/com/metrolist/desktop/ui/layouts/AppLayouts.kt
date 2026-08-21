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

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowScope
import com.metrolist.desktop.constants.SideRailCollapsedWidth
import com.metrolist.desktop.constants.SideRailWidth
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.state.content.LibraryContentState
import com.metrolist.desktop.ui.components.AddToPlaylistDialog
import com.metrolist.desktop.ui.components.CustomTitleBar
import com.metrolist.desktop.ui.components.LyricsDrawer
import com.metrolist.desktop.ui.components.PersistentPlayerDrawer
import com.metrolist.desktop.ui.components.SidebarContent
import com.metrolist.desktop.ui.components.StandardBottomPlayer
import com.metrolist.desktop.ui.components.TopBarWithPlayer
import com.metrolist.desktop.ui.components.VideoMiniViewer
import com.metrolist.desktop.ui.screens.settings.SettingsOverlay
import com.metrolist.shared.settings.NavItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons

data class LayoutState(
    val searchText: String,
    val onSearchChange: (String) -> Unit,
    val isSearchFocused: Boolean,
    val onSearchFocusChange: (Boolean) -> Unit,
    val selectedNavIndex: Int,
    val onNavSelect: (Int) -> Unit,
    val showAccountPanel: Boolean,
    val onShowAccountPanel: () -> Unit,
    val onDismissAccountPanel: () -> Unit,
)

private var searchText by mutableStateOf("")
private var isSearchFocused by mutableStateOf(false)
private var selectedNavIndex by mutableIntStateOf(getDefaultNavIndex())
private var selectedNavId by
    mutableStateOf(
        LibraryState.sidebarNavItems
            .filter(NavItem::visible)
            .getOrNull(selectedNavIndex)
            ?.id,
    )
private var isSidebarExpanded by mutableStateOf(Settings.shared.desktopSidebarExpanded)
private var showAccountPanel by mutableStateOf(false)

private val LayoutConstants.WidthClass.isCompact: Boolean
    get() = this == LayoutConstants.WidthClass.COMPACT

@Composable
private fun currentSelectedNavIndex(visibleItems: List<NavItem>): Int {
    val index = visibleItems.indexOfFirst { it.id == selectedNavId }.coerceAtLeast(0)
    val normalizedId = visibleItems.getOrNull(index)?.id
    androidx.compose.runtime.LaunchedEffect(index, normalizedId) {
        selectedNavIndex = index
        selectedNavId = normalizedId
    }
    return index
}

private fun supportingPaneBudget(
    windowWidth: Dp,
    sidebarVisible: Boolean,
    sidebarW: Dp,
): Dp =
    (
        windowWidth -
            (if (sidebarVisible) sidebarW else 0.dp) -
            LayoutConstants.MinimumPrimaryPaneWidth
    ).coerceAtLeast(0.dp)

private fun toggleSidebarExpanded() {
    isSidebarExpanded = !isSidebarExpanded
    Settings.shared.desktopSidebarExpanded = isSidebarExpanded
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

@Composable
private fun CompactBottomNavigation(
    visibleItems: List<NavItem>,
    selectedNavId: String?,
    onSelectedNavIdChange: (String) -> Unit,
    onNavSelect: (Int) -> Unit,
    colorScheme: ColorScheme,
) {
    // Keep the custom suite: it also owns sidebar editing, persisted width, search, and window chrome.
    val compactItems = visibleItems.filter(NavItem::visible)
    NavigationBar(
        containerColor = colorScheme.surfaceContainer,
    ) {
        compactItems.forEachIndexed { idx, navItem ->
            val icons = navIcons(navItem.id)
            NavigationBarItem(
                selected = navItem.id == selectedNavId,
                onClick = {
                    onSelectedNavIdChange(navItem.id)
                    LibraryState.isEditingSidebar = false
                    onNavSelect(idx)
                },
                icon = {
                    Icon(
                        imageVector = if (navItem.id == selectedNavId) icons.second else icons.first,
                        contentDescription = navItem.label,
                    )
                },
                label = { Text(navItem.label) },
            )
        }
    }
}

fun persistDesktopLayoutState() {
    Settings.shared.desktopSidebarExpanded = isSidebarExpanded
}

private fun sidebarWidth(expanded: Boolean) = if (expanded) SideRailWidth else SideRailCollapsedWidth

@Composable
fun WindowScope.ExpressLayout(
    onMaximized: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current

    val visibleItems by LayoutUtils.rememberVisibleNavItems()
    val currentNavIndex = currentSelectedNavIndex(visibleItems)
    val currentTitle by LayoutUtils.rememberCurrentTitle(visibleItems, currentNavIndex)
    val pageKey by LayoutUtils.rememberPageKey(searchText, visibleItems, currentNavIndex)

    LaunchedEffect(Unit) {
        if (!com.metrolist.shared.state.NavigationState.canGoBack && !com.metrolist.shared.state.NavigationState.canGoForward) {
            com.metrolist.shared.state.NavigationState
                .navigateTo(mainTabIndex = currentNavIndex)
        }
    }

    // Restore the correct sidebar tab when back/forward navigates to a mainTabIndex entry.
    LaunchedEffect(UiState.pendingNavTabIndex) {
        val idx = UiState.pendingNavTabIndex ?: return@LaunchedEffect
        selectedNavIndex = idx
        selectedNavId = visibleItems.getOrNull(idx)?.id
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
            onNavSelect = { idx ->
                selectedNavId = visibleItems.getOrNull(idx)?.id
                LayoutUtils.clearNavigationAndReturn(
                    mainTabIndex = idx,
                    clearSearch = { searchText = "" },
                    clearFocus = { focusManager.clearFocus() },
                )
                selectedNavIndex = idx
            },
            showAccountPanel = showAccountPanel,
            onShowAccountPanel = { showAccountPanel = true },
            onDismissAccountPanel = { showAccountPanel = false },
        )

    StandardLayoutWithSidebar(
        layoutState = layoutState,
        colorScheme = colorScheme,
        onMaximized = onMaximized,
        toggleWindowFullscreen = toggleWindowFullscreen,
        pageKey = pageKey,
        currentTitle = currentTitle,
        isSidebarExpanded = isSidebarExpanded,
        onToggleSidebar = {
            toggleSidebarExpanded()
            focusManager.clearFocus()
        },
        hasTopBar = true,
        showPlayer = PlayerState.currentTrack != null && !PlayerState.isExpanded,
    )
}

@Composable
fun WindowScope.ComfortableLayout(
    onMaximized: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
) {
    SidebarPriorityLayout(onMaximized, toggleWindowFullscreen)
}

@Composable
fun WindowScope.FocusedLayout(
    onMaximized: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
) {
    TopBarPlayerLayout(onMaximized, toggleWindowFullscreen)
}

@Composable
fun WindowScope.DynamicLayout(
    onMaximized: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
) {
    TopBarPlayerLayout(onMaximized, toggleWindowFullscreen)
}

@Composable
private fun WindowScope.SidebarPriorityLayout(
    onMaximized: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
) {
    val focusManager = LocalFocusManager.current

    val visibleItems by LayoutUtils.rememberVisibleNavItems()
    val currentNavIndex = currentSelectedNavIndex(visibleItems)
    val currentTitle by LayoutUtils.rememberCurrentTitle(visibleItems, currentNavIndex)
    val pageKey by LayoutUtils.rememberPageKey(searchText, visibleItems, currentNavIndex)

    LaunchedEffect(Unit) {
        if (!com.metrolist.shared.state.NavigationState.canGoBack && !com.metrolist.shared.state.NavigationState.canGoForward) {
            com.metrolist.shared.state.NavigationState
                .navigateTo(mainTabIndex = currentNavIndex)
        }
    }

    // Restore the correct sidebar tab when back/forward navigates to a mainTabIndex entry.
    LaunchedEffect(UiState.pendingNavTabIndex) {
        val idx = UiState.pendingNavTabIndex ?: return@LaunchedEffect
        selectedNavIndex = idx
        selectedNavId = visibleItems.getOrNull(idx)?.id
        UiState.pendingNavTabIndex = null
    }
    val widthClass = LayoutUtils.currentWidthClass()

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
            onNavSelect = { idx ->
                selectedNavId = visibleItems.getOrNull(idx)?.id
                LayoutUtils.clearNavigationAndReturn(
                    mainTabIndex = idx,
                    clearSearch = { searchText = "" },
                    clearFocus = { focusManager.clearFocus() },
                )
                selectedNavIndex = idx
            },
            showAccountPanel = showAccountPanel,
            onShowAccountPanel = { showAccountPanel = true },
            onDismissAccountPanel = { showAccountPanel = false },
        )

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isCompactBreakpoint = widthClass.isCompact
        val autoCompact = isCompactBreakpoint || widthClass == LayoutConstants.WidthClass.MEDIUM || maxWidth < 840.dp
        val effectiveSidebarExpanded = isSidebarExpanded
        val sidebarVisible = !isCompactBreakpoint
        val animatedSidebarWidth by animateDpAsState(
            targetValue = if (effectiveSidebarExpanded) SideRailWidth else SideRailCollapsedWidth,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "sidebarWidth",
        )
        val sidebarW = if (sidebarVisible) animatedSidebarWidth else 0.dp

        val availableSupportingWidth =
            supportingPaneBudget(maxWidth, sidebarVisible, sidebarW)

        Column(Modifier.fillMaxSize()) {
            Row(modifier = Modifier.weight(1f).fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
                if (sidebarVisible) {
                    Surface(
                        modifier = Modifier.fillMaxHeight().width(sidebarW),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        SidebarContent(
                            selectedNavIndex = layoutState.selectedNavIndex,
                            isSidebarExpanded = effectiveSidebarExpanded,
                            onToggleSidebar = {
                                toggleSidebarExpanded()
                                focusManager.clearFocus()
                            },
                            colorScheme = MaterialTheme.colorScheme,
                            onNavSelect = layoutState.onNavSelect,
                            showSearchInSidebar = true,
                            searchText = layoutState.searchText,
                            onSearchChange = layoutState.onSearchChange,
                            onShowAccountPanel = layoutState.onShowAccountPanel,
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    CustomTitleBar(
                        title = currentTitle,
                        colorScheme = MaterialTheme.colorScheme,
                        searchText = "",
                        onSearchChange = {},
                        onSearchFocusChange = {},
                        onMaximize = onMaximized,
                        isSidebarExpanded = effectiveSidebarExpanded,
                        onToggleSidebar = {
                            toggleSidebarExpanded()
                            focusManager.clearFocus()
                        },
                        isEditingSidebar = LibraryState.isEditingSidebar,
                        onToggleEdit = { LibraryState.isEditingSidebar = !LibraryState.isEditingSidebar },
                        selectedNavIndex = layoutState.selectedNavIndex,
                        onNavSelect = layoutState.onNavSelect,
                        hideSearch = true,
                        onRefresh = refreshActionFor(pageKey),
                    )

                    Surface(
                        modifier =
                            Modifier.weight(1f).fillMaxWidth().padding(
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
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            AppContentHost(
                                pageKey = pageKey,
                                searchText = layoutState.searchText,
                                isSearchFocused = layoutState.isSearchFocused,
                                onSearchChange = layoutState.onSearchChange,
                                colorScheme = MaterialTheme.colorScheme,
                                modifier = Modifier.fillMaxSize().padding(bottom = 8.dp),
                                showFloatingControls = true,
                                isSidebarVisible = sidebarVisible,
                            )
                            VideoMiniViewer(
                                colorScheme = MaterialTheme.colorScheme,
                                modifier =
                                    Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(end = 16.dp, bottom = 16.dp),
                            )
                        }
                    }
                }

                PersistentPlayerDrawer(
                    colorScheme = MaterialTheme.colorScheme,
                    availableWidth = availableSupportingWidth,
                    modifier = Modifier.fillMaxHeight(),
                )

                LyricsDrawer(
                    colorScheme = MaterialTheme.colorScheme,
                    availableWidth = availableSupportingWidth,
                    modifier = Modifier.fillMaxHeight(),
                )
            }

            if (isCompactBreakpoint) {
                CompactBottomNavigation(
                    visibleItems = visibleItems,
                    selectedNavId = visibleItems.getOrNull(layoutState.selectedNavIndex)?.id,
                    onSelectedNavIdChange = { selectedNavId = it },
                    onNavSelect = layoutState.onNavSelect,
                    colorScheme = MaterialTheme.colorScheme,
                )
            }

            if (PlayerState.currentTrack != null && !PlayerState.isExpanded) {
                StandardBottomPlayer(MaterialTheme.colorScheme, toggleWindowFullscreen)
            }

            AddToPlaylistDialog()

            if (UiState.showSettings) {
                SettingsOverlay(MaterialTheme.colorScheme)
            }
        }
    }
}

@Composable
private fun WindowScope.TopBarPlayerLayout(
    onMaximized: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
) {
    val focusManager = LocalFocusManager.current

    val visibleItems by LayoutUtils.rememberVisibleNavItems()
    val currentNavIndex = currentSelectedNavIndex(visibleItems)
    val pageKey by LayoutUtils.rememberPageKey(searchText, visibleItems, currentNavIndex)

    LaunchedEffect(Unit) {
        if (!com.metrolist.shared.state.NavigationState.canGoBack && !com.metrolist.shared.state.NavigationState.canGoForward) {
            com.metrolist.shared.state.NavigationState
                .navigateTo(mainTabIndex = currentNavIndex)
        }
    }

    // Restore the correct sidebar tab when back/forward navigates to a mainTabIndex entry.
    LaunchedEffect(UiState.pendingNavTabIndex) {
        val idx = UiState.pendingNavTabIndex ?: return@LaunchedEffect
        selectedNavIndex = idx
        selectedNavId = visibleItems.getOrNull(idx)?.id
        UiState.pendingNavTabIndex = null
    }
    val widthClass = LayoutUtils.currentWidthClass()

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
            onNavSelect = { idx ->
                selectedNavId = visibleItems.getOrNull(idx)?.id
                LayoutUtils.clearNavigationAndReturn(
                    mainTabIndex = idx,
                    clearSearch = { searchText = "" },
                    clearFocus = { focusManager.clearFocus() },
                )
                selectedNavIndex = idx
            },
            showAccountPanel = showAccountPanel,
            onShowAccountPanel = { showAccountPanel = true },
            onDismissAccountPanel = { showAccountPanel = false },
        )

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isCompactBreakpoint = widthClass.isCompact
        val autoCompact = isCompactBreakpoint || widthClass == LayoutConstants.WidthClass.MEDIUM || maxWidth < 840.dp
        val effectiveSidebarExpanded = isSidebarExpanded
        val sidebarVisible = !isCompactBreakpoint
        val animatedSidebarWidth by animateDpAsState(
            targetValue = if (effectiveSidebarExpanded) SideRailWidth else SideRailCollapsedWidth,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "sidebarWidth",
        )
        val sidebarW = if (sidebarVisible) animatedSidebarWidth else 0.dp

        val availableSupportingWidth =
            supportingPaneBudget(maxWidth, sidebarVisible, sidebarW)

        Column(Modifier.fillMaxSize()) {
            TopBarWithPlayer(
                colorScheme = MaterialTheme.colorScheme,
                searchText = "",
                onSearchChange = {},
                onSearchFocusChange = {},
                onMaximized = onMaximized,
                toggleWindowFullscreen = toggleWindowFullscreen,
                showSearchInTopBar = false,
                showAccountPanel = layoutState.showAccountPanel,
                onShowAccountPanel = layoutState.onShowAccountPanel,
                onDismissAccountPanel = layoutState.onDismissAccountPanel,
                onNavSelect = layoutState.onNavSelect,
                onRefresh = refreshActionFor(pageKey),
            )

            Row(modifier = Modifier.weight(1f).fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
                if (sidebarVisible) {
                    Surface(
                        modifier = Modifier.fillMaxHeight().width(sidebarW),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        SidebarContent(
                            selectedNavIndex = layoutState.selectedNavIndex,
                            isSidebarExpanded = effectiveSidebarExpanded,
                            onToggleSidebar = {
                                toggleSidebarExpanded()
                                focusManager.clearFocus()
                            },
                            colorScheme = MaterialTheme.colorScheme,
                            onNavSelect = layoutState.onNavSelect,
                            showSearchInSidebar = true,
                            searchText = layoutState.searchText,
                            onSearchChange = layoutState.onSearchChange,
                            onShowAccountPanel = layoutState.onShowAccountPanel,
                        )
                    }
                }

                Surface(
                    modifier =
                        Modifier.weight(1f).fillMaxHeight().padding(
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
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AppContentHost(
                            pageKey = pageKey,
                            searchText = layoutState.searchText,
                            isSearchFocused = layoutState.isSearchFocused,
                            onSearchChange = layoutState.onSearchChange,
                            colorScheme = MaterialTheme.colorScheme,
                            modifier = Modifier.fillMaxSize().padding(bottom = 8.dp),
                            showFloatingControls = true,
                            isSidebarVisible = sidebarVisible,
                        )
                        VideoMiniViewer(
                            colorScheme = MaterialTheme.colorScheme,
                            modifier =
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 16.dp, bottom = 16.dp),
                        )
                    }
                }

                PersistentPlayerDrawer(
                    colorScheme = MaterialTheme.colorScheme,
                    availableWidth = availableSupportingWidth,
                    modifier = Modifier.fillMaxHeight(),
                )

                LyricsDrawer(
                    colorScheme = MaterialTheme.colorScheme,
                    availableWidth = availableSupportingWidth,
                    modifier = Modifier.fillMaxHeight(),
                )
            }

            if (isCompactBreakpoint) {
                CompactBottomNavigation(
                    visibleItems = visibleItems,
                    selectedNavId = visibleItems.getOrNull(layoutState.selectedNavIndex)?.id,
                    onSelectedNavIdChange = { selectedNavId = it },
                    onNavSelect = layoutState.onNavSelect,
                    colorScheme = MaterialTheme.colorScheme,
                )
            }

            AddToPlaylistDialog()

            if (UiState.showSettings) {
                SettingsOverlay(MaterialTheme.colorScheme)
            }
        }
    }
}

@Composable
private fun WindowScope.StandardLayoutWithSidebar(
    layoutState: LayoutState,
    colorScheme: ColorScheme,
    onMaximized: () -> Unit,
    toggleWindowFullscreen: () -> Unit,
    pageKey: String,
    currentTitle: String,
    isSidebarExpanded: Boolean,
    onToggleSidebar: () -> Unit,
    hasTopBar: Boolean,
    showPlayer: Boolean = false,
) {
    val visibleItems by LayoutUtils.rememberVisibleNavItems()
    val widthClass = LayoutUtils.currentWidthClass()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isCompactBreakpoint = widthClass.isCompact
        val isSmallWindow = isCompactBreakpoint || widthClass == LayoutConstants.WidthClass.MEDIUM || maxWidth < 840.dp
        val effectiveSidebarExpanded = isSidebarExpanded
        val sidebarW = sidebarWidth(effectiveSidebarExpanded)

        Column(Modifier.fillMaxSize()) {
            if (hasTopBar) {
                CustomTitleBar(
                    title = currentTitle,
                    colorScheme = colorScheme,
                    searchText = layoutState.searchText,
                    onSearchChange = layoutState.onSearchChange,
                    onSearchFocusChange = layoutState.onSearchFocusChange,
                    onMaximize = onMaximized,
                    isSidebarExpanded = effectiveSidebarExpanded,
                    onToggleSidebar = onToggleSidebar,
                    isEditingSidebar = LibraryState.isEditingSidebar,
                    onToggleEdit = { LibraryState.isEditingSidebar = !LibraryState.isEditingSidebar },
                    selectedNavIndex = layoutState.selectedNavIndex,
                    onNavSelect = layoutState.onNavSelect,
                    hideSearch = isSmallWindow,
                    onRefresh = refreshActionFor(pageKey),
                )
            }

            MainLayoutContent(
                layoutState = layoutState,
                colorScheme = colorScheme,
                pageKey = pageKey,
                isSidebarVisible = !isCompactBreakpoint,
                isSidebarExpanded = effectiveSidebarExpanded,
                onToggleSidebar = onToggleSidebar,
                showSearchInSidebar = isSmallWindow,
                showPlayer = showPlayer,
            )

            if (isCompactBreakpoint) {
                CompactBottomNavigation(
                    visibleItems = visibleItems,
                    selectedNavId = visibleItems.getOrNull(layoutState.selectedNavIndex)?.id,
                    onSelectedNavIdChange = { selectedNavId = it },
                    onNavSelect = layoutState.onNavSelect,
                    colorScheme = colorScheme,
                )
            }

            if (showPlayer) {
                StandardBottomPlayer(colorScheme, toggleWindowFullscreen)
            }

            AddToPlaylistDialog()

            if (UiState.showSettings) {
                SettingsOverlay(colorScheme)
            }
        }
    }
}

/**
 * Common main layout content area
 */
@Composable
private fun ColumnScope.MainLayoutContent(
    layoutState: LayoutState,
    colorScheme: ColorScheme,
    pageKey: String,
    isSidebarVisible: Boolean,
    isSidebarExpanded: Boolean = false,
    onToggleSidebar: () -> Unit = {},
    showSearchInSidebar: Boolean = false,
    showPlayer: Boolean = false,
) {
    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
        val animatedSidebarWidth by animateDpAsState(
            targetValue = if (isSidebarExpanded) SideRailWidth else SideRailCollapsedWidth,
            animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
            label = "sidebarWidth",
        )
        val sidebarW = if (isSidebarVisible) animatedSidebarWidth else 0.dp
        val availableSupportingWidth =
            supportingPaneBudget(
                windowWidth = maxWidth,
                sidebarVisible = isSidebarVisible,
                sidebarW = sidebarW,
            )
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(colorScheme.surfaceContainer),
        ) {
            if (isSidebarVisible) {
                Surface(
                    modifier = Modifier.fillMaxHeight().width(sidebarW),
                    color = colorScheme.surfaceContainer,
                ) {
                    SidebarContent(
                        selectedNavIndex = layoutState.selectedNavIndex,
                        isSidebarExpanded = isSidebarExpanded,
                        onToggleSidebar = onToggleSidebar,
                        colorScheme = colorScheme,
                        onNavSelect = layoutState.onNavSelect,
                        showSearchInSidebar = showSearchInSidebar,
                        searchText = layoutState.searchText,
                        onSearchChange = layoutState.onSearchChange,
                        onShowAccountPanel = layoutState.onShowAccountPanel,
                    )
                }
            }

            StandardContentSurface(
                pageKey = pageKey,
                layoutState = layoutState,
                colorScheme = colorScheme,
                isSidebarVisible = isSidebarVisible,
                bottomPadding = 0.dp,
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

/**
 * Standardized content surface
 */
@Composable
private fun RowScope.StandardContentSurface(
    pageKey: String,
    layoutState: LayoutState,
    colorScheme: ColorScheme,
    isSidebarVisible: Boolean,
    bottomPadding: Dp = 0.dp,
) {
    Surface(
        modifier =
            Modifier.weight(1f).fillMaxHeight().padding(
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
                isSidebarVisible = isSidebarVisible,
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

/**
 * Utility extension for LayoutUtils
 */
fun getDefaultNavIndex(): Int =
    LibraryState.sidebarNavItems
        .filter { it.visible }
        .indexOfFirst { it.id == Settings.shared.defaultOpenTab }
        .coerceAtLeast(0)
