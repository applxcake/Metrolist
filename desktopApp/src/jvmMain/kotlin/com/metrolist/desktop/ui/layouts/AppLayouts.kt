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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.metrolist.desktop.constants.SideRailExpandThreshold
import com.metrolist.desktop.constants.SideRailWidth
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.ui.components.AddToPlaylistDialog
import com.metrolist.desktop.ui.components.CustomTitleBar
import com.metrolist.desktop.ui.components.FloatingAccountPanel
import com.metrolist.desktop.ui.components.FloatingSidebarControls
import com.metrolist.desktop.ui.components.LyricsDrawer
import com.metrolist.desktop.ui.components.PersistentPlayerDrawer
import com.metrolist.desktop.ui.components.SidebarContent
import com.metrolist.desktop.ui.components.StandardBottomPlayer
import com.metrolist.desktop.ui.components.TopBarWithPlayer
import com.metrolist.desktop.ui.components.WindowControls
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
    val sidebarWidth: Float,
    val onSidebarWidthChange: (Float) -> Unit,
)

private var searchText by mutableStateOf("")
private var isSearchFocused by mutableStateOf(false)
private var selectedNavIndex by mutableIntStateOf(LayoutUtils.getDefaultNavIndex())
private var selectedNavId by
    mutableStateOf(
        LibraryState.sidebarNavItems
            .filter(NavItem::visible)
            .getOrNull(selectedNavIndex)
            ?.id,
    )
private var isSidebarVisible by mutableStateOf(Settings.shared.desktopSidebarVisible)
private var sidebarWidth by mutableFloatStateOf(
    Settings.shared.desktopSidebarWidth.coerceIn(
        SideRailCollapsedWidth.value,
        SideRailWidth.value,
    ),
)
private var lastExpandedSidebarWidth by mutableFloatStateOf(
    Settings.shared.desktopSidebarWidth.coerceIn(
        SideRailExpandThreshold.value + 1f,
        SideRailWidth.value,
    ),
)
private var showAccountPanel by mutableStateOf(false)

private val LayoutConstants.WidthClass.isCompact: Boolean
    get() = this == LayoutConstants.WidthClass.COMPACT

private val LayoutConstants.WidthClass.usesCollapsedNavigation: Boolean
    get() = this == LayoutConstants.WidthClass.COMPACT || this == LayoutConstants.WidthClass.MEDIUM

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
    sidebarWidth: Float,
    resizeHandleWidth: Dp = 0.dp,
): Dp =
    (
        windowWidth -
            (if (sidebarVisible) sidebarWidth.dp + resizeHandleWidth else 0.dp) -
            LayoutConstants.MinimumPrimaryPaneWidth
    ).coerceAtLeast(0.dp)

private fun updateSidebarWidth(width: Float) {
    sidebarWidth = width.coerceIn(SideRailCollapsedWidth.value, SideRailWidth.value)
    if (LayoutUtils.isSidebarExpanded(sidebarWidth)) {
        lastExpandedSidebarWidth = sidebarWidth
    }
    Settings.shared.desktopSidebarWidth = sidebarWidth
}

private fun toggleSidebarVisibility() {
    if (!isSidebarVisible) {
        isSidebarVisible = true
        sidebarWidth = lastExpandedSidebarWidth
    } else if (LayoutUtils.isSidebarExpanded(sidebarWidth)) {
        sidebarWidth = SideRailCollapsedWidth.value
        LibraryState.isEditingSidebar = false
    } else {
        sidebarWidth = lastExpandedSidebarWidth
    }
    Settings.shared.desktopSidebarVisible = isSidebarVisible
    Settings.shared.desktopSidebarWidth = sidebarWidth
}

private fun refreshActionFor(pageKey: String): (() -> Unit)? =
    when (pageKey) {
        LayoutConstants.PageKeys.HOME -> HomeState::refresh
        LayoutConstants.NavIds.LIBRARY -> { { HomeState.fetchLibraryData(force = true) } }
        else -> null
    }

private fun navIcons(navId: String): Pair<ImageVector, ImageVector> =
    when (navId) {
        LayoutConstants.NavIds.HOME -> MetrolistIcons.Outlined.Home to MetrolistIcons.Default.Home
        LayoutConstants.NavIds.LIBRARY -> MetrolistIcons.Outlined.LibraryMusic to MetrolistIcons.Default.LibraryMusic
        LayoutConstants.NavIds.HISTORY -> MetrolistIcons.Outlined.History to MetrolistIcons.Default.History
        LayoutConstants.NavIds.STATS -> MetrolistIcons.Outlined.Whatshot to MetrolistIcons.Outlined.Whatshot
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
    Settings.shared.desktopSidebarVisible = isSidebarVisible
    Settings.shared.desktopSidebarWidth = sidebarWidth.coerceIn(
        SideRailCollapsedWidth.value,
        SideRailWidth.value,
    )
}

@Composable
fun WindowScope.ExpressLayout(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current

    val visibleItems by LayoutUtils.rememberVisibleNavItems()
    val currentNavIndex = currentSelectedNavIndex(visibleItems)
    val currentTitle by LayoutUtils.rememberCurrentTitle(visibleItems, currentNavIndex)
    val pageKey by LayoutUtils.rememberPageKey(searchText, visibleItems, currentNavIndex)
    val expansionProgress by LayoutUtils.rememberExpansionProgress(sidebarWidth)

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
            sidebarWidth = sidebarWidth,
            onSidebarWidthChange = ::updateSidebarWidth,
        )

    StandardLayoutWithSidebar(
        layoutState = layoutState,
        colorScheme = colorScheme,
        onClose = onClose,
        onMinimize = onMinimize,
        onMaximize = onMaximize,
        pageKey = pageKey,
        currentTitle = currentTitle,
        isSidebarVisible = isSidebarVisible,
        onToggleSidebar = {
            toggleSidebarVisibility()
            if (!isSidebarVisible) LibraryState.isEditingSidebar = false
            focusManager.clearFocus()
        },
        expansionProgress = expansionProgress,
        hasTopBar = true,
        showPlayer = PlayerState.currentTrack != null && !PlayerState.isExpanded,
    )
}

@Composable
fun WindowScope.ComfortableLayout(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
) {
    SidebarPriorityLayout(onClose, onMinimize, onMaximize)
}

@Composable
fun WindowScope.FocusedLayout(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
) {
    TopBarPlayerLayout(onClose, onMinimize, onMaximize)
}

@Composable
fun WindowScope.DynamicLayout(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
) {
    TopBarPlayerLayout(onClose, onMinimize, onMaximize)
}

@Composable
private fun WindowScope.SidebarPriorityLayout(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
) {
    val focusManager = LocalFocusManager.current

    // Optimized derived states
    val visibleItems by LayoutUtils.rememberVisibleNavItems()
    val currentNavIndex = currentSelectedNavIndex(visibleItems)
    val currentTitle by LayoutUtils.rememberCurrentTitle(visibleItems, currentNavIndex)
    val pageKey by LayoutUtils.rememberPageKey(searchText, visibleItems, currentNavIndex)
    val expansionProgress by LayoutUtils.rememberExpansionProgress(sidebarWidth)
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
            sidebarWidth = sidebarWidth,
            onSidebarWidthChange = ::updateSidebarWidth,
        )

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isCompactBreakpoint = widthClass.isCompact
        val effectiveSidebarVisible = isSidebarVisible && !isCompactBreakpoint

        val isNarrowWindow = widthClass.usesCollapsedNavigation
        val effectiveSidebarWidth = if (isNarrowWindow) SideRailCollapsedWidth.value else sidebarWidth
        val effectiveExpansionProgress = if (isNarrowWindow) 0f else expansionProgress
        val availableSupportingWidth =
            supportingPaneBudget(maxWidth, effectiveSidebarVisible, effectiveSidebarWidth)

        Column(Modifier.fillMaxSize()) {
            // Main content area with sidebar priority
            Row(modifier = Modifier.weight(1f).fillMaxSize()) {
                // Sidebar with drag handle inside
                AnimatedVisibility(
                    visible = effectiveSidebarVisible,
                    enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
                    exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
                ) {
                    Row {
                        Surface(
                            modifier = Modifier.fillMaxHeight().width(effectiveSidebarWidth.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Row {
                                // Sidebar content
                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    SidebarContent(
                                        selectedNavIndex = layoutState.selectedNavIndex,
                                        isSidebarExpanded = LayoutUtils.isSidebarExpanded(effectiveSidebarWidth),
                                        expansionProgress = effectiveExpansionProgress,
                                        colorScheme = MaterialTheme.colorScheme,
                                        onNavSelect = layoutState.onNavSelect,
                                        showSearchInSidebar = true,
                                        searchText = layoutState.searchText,
                                        onSearchChange = layoutState.onSearchChange,
                                        onShowAccountPanel = layoutState.onShowAccountPanel,
                                    )
                                }
                                // Drag handle on right edge of sidebar
                                if (!isNarrowWindow) {
                                    SidebarDragHandle(
                                        sidebarWidth = sidebarWidth,
                                        onWidthChange = ::updateSidebarWidth,
                                        colorScheme = MaterialTheme.colorScheme,
                                    )
                                }
                            }
                        }
                    }
                }

                // Main content area with top bar
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Account panel overlay
                    if (layoutState.showAccountPanel) {
                        FloatingAccountPanel(
                            colorScheme = MaterialTheme.colorScheme,
                            onDismiss = layoutState.onDismissAccountPanel,
                        )
                    }

                    // Top bar (normal, with window controls on right)
                    CustomTitleBar(
                        title = currentTitle,
                        colorScheme = MaterialTheme.colorScheme,
                        searchText = "",
                        onSearchChange = {},
                        onSearchFocusChange = {},
                        onClose = onClose,
                        onMinimize = onMinimize,
                        onMaximize = onMaximize,
                        isSidebarExpanded = effectiveSidebarVisible && LayoutUtils.isSidebarExpanded(effectiveSidebarWidth),
                        onToggleSidebar = {
                            toggleSidebarVisibility()
                            if (!isSidebarVisible) LibraryState.isEditingSidebar = false
                            focusManager.clearFocus()
                        },
                        isEditingSidebar = LibraryState.isEditingSidebar,
                        onToggleEdit = { LibraryState.isEditingSidebar = !LibraryState.isEditingSidebar },
                        hideSearch = true,
                        onRefresh = refreshActionFor(pageKey),
                    )

                    // Content surface - no rounded corners on left when sidebar is visible
                    Surface(
                        modifier =
                            Modifier.weight(1f).fillMaxWidth().padding(
                                start = if (!effectiveSidebarVisible) 8.dp else 0.dp,
                                end = if (!UiState.showPersistentPlayerDrawer) 8.dp else 0.dp,
                            ),
                        shape =
                            RoundedCornerShape(
                                topStart = if (effectiveSidebarVisible) 0.dp else 16.dp,
                                topEnd = 16.dp,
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
                            )
                        }
                    }
                }

                // Persistent player drawer
                PersistentPlayerDrawer(
                    colorScheme = MaterialTheme.colorScheme,
                    availableWidth = availableSupportingWidth,
                    modifier = Modifier.fillMaxHeight(),
                )

                // Lyrics drawer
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

            // Bottom player
            if (PlayerState.currentTrack != null && !PlayerState.isExpanded) {
                StandardBottomPlayer(MaterialTheme.colorScheme)
            }

            AddToPlaylistDialog()

            if (UiState.showSettings) {
                SettingsOverlay(MaterialTheme.colorScheme)
            }
        }
    }
}

/**
 * Layout with player in top bar (used by Focused and Dynamic)
 */
@Composable
private fun WindowScope.TopBarPlayerLayout(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
) {
    val focusManager = LocalFocusManager.current

    // Shared state
    // Optimized derived states
    val visibleItems by LayoutUtils.rememberVisibleNavItems()
    val currentNavIndex = currentSelectedNavIndex(visibleItems)
    val pageKey by LayoutUtils.rememberPageKey(searchText, visibleItems, currentNavIndex)
    val expansionProgress by LayoutUtils.rememberExpansionProgress(sidebarWidth)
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
            sidebarWidth = sidebarWidth,
            onSidebarWidthChange = ::updateSidebarWidth,
        )

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isCompactBreakpoint = widthClass.isCompact
        val effectiveSidebarVisible = isSidebarVisible && !isCompactBreakpoint

        val isNarrowWindow = widthClass.usesCollapsedNavigation
        val effectiveSidebarWidth = if (isNarrowWindow) SideRailCollapsedWidth.value else sidebarWidth
        val effectiveExpansionProgress = if (isNarrowWindow) 0f else expansionProgress
        val availableSupportingWidth =
            supportingPaneBudget(maxWidth, effectiveSidebarVisible, effectiveSidebarWidth)

        Column(Modifier.fillMaxSize()) {
            // Top bar with player
            TopBarWithPlayer(
                colorScheme = MaterialTheme.colorScheme,
                searchText = "",
                onSearchChange = {},
                onSearchFocusChange = {},
                onClose = onClose,
                onMinimize = onMinimize,
                onMaximize = onMaximize,
                showSearchInTopBar = false,
                showAccountPanel = layoutState.showAccountPanel,
                onShowAccountPanel = layoutState.onShowAccountPanel,
                onDismissAccountPanel = layoutState.onDismissAccountPanel,
                onRefresh = refreshActionFor(pageKey),
            )

            // Account panel overlay
            if (layoutState.showAccountPanel) {
                FloatingAccountPanel(
                    colorScheme = MaterialTheme.colorScheme,
                    onDismiss = layoutState.onDismissAccountPanel,
                )
            }

            // Main content area
            Row(modifier = Modifier.weight(1f).fillMaxSize()) {
                // Sidebar with search
                AnimatedVisibility(
                    visible = effectiveSidebarVisible,
                    enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
                    exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
                ) {
                    Row {
                        Surface(
                            modifier = Modifier.fillMaxHeight().width(effectiveSidebarWidth.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Row {
                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    SidebarContent(
                                        selectedNavIndex = layoutState.selectedNavIndex,
                                        isSidebarExpanded = LayoutUtils.isSidebarExpanded(effectiveSidebarWidth),
                                        expansionProgress = effectiveExpansionProgress,
                                        colorScheme = MaterialTheme.colorScheme,
                                        onNavSelect = layoutState.onNavSelect,
                                        showSearchInSidebar = true,
                                        searchText = layoutState.searchText,
                                        onSearchChange = layoutState.onSearchChange,
                                        onShowAccountPanel = layoutState.onShowAccountPanel,
                                    )
                                }
                                if (!isNarrowWindow) {
                                    SidebarDragHandle(
                                        sidebarWidth = sidebarWidth,
                                        onWidthChange = ::updateSidebarWidth,
                                        colorScheme = MaterialTheme.colorScheme,
                                    )
                                }
                            }
                        }
                    }
                }

                // Main content surface
                Surface(
                    modifier =
                        Modifier.weight(1f).fillMaxHeight().padding(
                            start = if (!effectiveSidebarVisible) 8.dp else 0.dp,
                            end = if (!UiState.showPersistentPlayerDrawer) 8.dp else 0.dp,
                        ),
                    shape =
                        RoundedCornerShape(
                            topStart = if (effectiveSidebarVisible) 0.dp else 16.dp,
                            topEnd = 16.dp,
                            bottomStart = 0.dp,
                            bottomEnd = 0.dp,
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
                        )
                    }
                }

                // Persistent player drawer
                PersistentPlayerDrawer(
                    colorScheme = MaterialTheme.colorScheme,
                    availableWidth = availableSupportingWidth,
                    modifier = Modifier.fillMaxHeight(),
                )

                // Lyrics drawer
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

            // Bottom player hidden for these layouts
            AddToPlaylistDialog()

            if (UiState.showSettings) {
                SettingsOverlay(MaterialTheme.colorScheme)
            }
        }
    }
}

/**
 * Layout with search in sidebar (used by Focused - same as Express but with sidebar search)
 */
@Composable
private fun WindowScope.SidebarSearchLayout(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
) {
    val focusManager = LocalFocusManager.current

    // Shared state using utilities
    // Optimized derived states
    val visibleItems by LayoutUtils.rememberVisibleNavItems()
    val currentNavIndex = currentSelectedNavIndex(visibleItems)
    val currentTitle by LayoutUtils.rememberCurrentTitle(visibleItems, currentNavIndex)
    val pageKey by LayoutUtils.rememberPageKey(searchText, visibleItems, currentNavIndex)
    val expansionProgress by LayoutUtils.rememberExpansionProgress(sidebarWidth)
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
            sidebarWidth = sidebarWidth,
            onSidebarWidthChange = ::updateSidebarWidth,
        )

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isCompactBreakpoint = widthClass.isCompact
        val effectiveSidebarVisible = isSidebarVisible && !isCompactBreakpoint
        val effectiveSidebarWidth = if (widthClass.usesCollapsedNavigation) SideRailCollapsedWidth.value else sidebarWidth

        Column(Modifier.fillMaxSize()) {
            // Top bar without search
            CustomTitleBar(
                title = currentTitle,
                colorScheme = MaterialTheme.colorScheme,
                searchText = "",
                onSearchChange = {},
                onSearchFocusChange = {},
                onClose = onClose,
                onMinimize = onMinimize,
                onMaximize = onMaximize,
                isSidebarExpanded = effectiveSidebarVisible && LayoutUtils.isSidebarExpanded(sidebarWidth),
                onToggleSidebar = {
                    toggleSidebarVisibility()
                    if (!isSidebarVisible) LibraryState.isEditingSidebar = false
                    focusManager.clearFocus()
                },
                isEditingSidebar = LibraryState.isEditingSidebar,
                onToggleEdit = { LibraryState.isEditingSidebar = !LibraryState.isEditingSidebar },
                hideSearch = true,
                onRefresh = refreshActionFor(pageKey),
            )

            // Account panel overlay
            if (layoutState.showAccountPanel) {
                FloatingAccountPanel(
                    colorScheme = MaterialTheme.colorScheme,
                    onDismiss = layoutState.onDismissAccountPanel,
                )
            }

            // Main content area with sidebar search
            SidebarSearchLayoutContent(
                layoutState = layoutState.copy(sidebarWidth = effectiveSidebarWidth),
                colorScheme = MaterialTheme.colorScheme,
                pageKey = pageKey,
                isSidebarVisible = effectiveSidebarVisible,
                expansionProgress = if (widthClass.usesCollapsedNavigation) 0f else expansionProgress,
            )

            if (isCompactBreakpoint) {
                CompactBottomNavigation(
                    visibleItems = visibleItems,
                    selectedNavId = visibleItems.getOrNull(currentNavIndex)?.id,
                    onSelectedNavIdChange = { selectedNavId = it },
                    onNavSelect = layoutState.onNavSelect,
                    colorScheme = MaterialTheme.colorScheme,
                )
            }

            // Bottom player
            if (PlayerState.currentTrack != null && !PlayerState.isExpanded) {
                StandardBottomPlayer(MaterialTheme.colorScheme)
            }

            AddToPlaylistDialog()

            if (UiState.showSettings) {
                SettingsOverlay(MaterialTheme.colorScheme)
            }
        }
    }
}

/**
 * Main layout content with search in sidebar
 */
@Composable
private fun ColumnScope.SidebarSearchLayoutContent(
    layoutState: LayoutState,
    colorScheme: ColorScheme,
    pageKey: String,
    isSidebarVisible: Boolean,
    expansionProgress: Float,
) {
    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
        val availableSupportingWidth =
            supportingPaneBudget(maxWidth, isSidebarVisible, layoutState.sidebarWidth)
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(colorScheme.surfaceContainer),
        ) {
            // Sidebar with search
            AnimatedVisibility(
                visible = isSidebarVisible,
                enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
            ) {
                Row {
                    Surface(
                        modifier = Modifier.fillMaxHeight().width(layoutState.sidebarWidth.dp),
                        color = colorScheme.surfaceContainer,
                    ) {
                        SidebarContent(
                            selectedNavIndex = layoutState.selectedNavIndex,
                            isSidebarExpanded = LayoutUtils.isSidebarExpanded(layoutState.sidebarWidth),
                            expansionProgress = expansionProgress,
                            colorScheme = colorScheme,
                            onNavSelect = layoutState.onNavSelect,
                            showSearchInSidebar = true,
                            searchText = layoutState.searchText,
                            onSearchChange = layoutState.onSearchChange,
                            onShowAccountPanel = layoutState.onShowAccountPanel,
                        )
                    }
                }
            }

            // Main content surface
            Surface(
                modifier =
                    Modifier.weight(1f).fillMaxHeight().padding(
                        start = if (!isSidebarVisible) 8.dp else 0.dp,
                        end = if (!UiState.showPersistentPlayerDrawer) 8.dp else 0.dp,
                    ),
                shape =
                    RoundedCornerShape(
                        topStart = if (isSidebarVisible) 0.dp else 16.dp,
                        topEnd = 16.dp,
                        bottomStart = 0.dp,
                        bottomEnd = 0.dp,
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
                    )
                }
            }

            // Persistent player drawer (match Express layout)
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

            // Lyrics drawer
            LyricsDrawer(
                colorScheme = colorScheme,
                availableWidth = availableSupportingWidth,
                modifier = Modifier.fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun rememberLayoutState(): LayoutState {
    val focusManager = LocalFocusManager.current

    return LayoutState(
        searchText = searchText,
        onSearchChange = { searchText = it },
        isSearchFocused = isSearchFocused,
        onSearchFocusChange = {
            isSearchFocused = it
            UiState.isSearchFocused = it
        },
        selectedNavIndex = selectedNavIndex,
        onNavSelect = { idx ->
            selectedNavId =
                (
                    if (LibraryState.isEditingSidebar) {
                        LibraryState.sidebarNavItems
                    } else {
                        LibraryState.sidebarNavItems.filter(NavItem::visible)
                    }
                ).getOrNull(idx)?.id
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
        sidebarWidth = sidebarWidth,
        onSidebarWidthChange = ::updateSidebarWidth,
    )
}

@Composable
private fun WindowScope.StandardLayoutWithSidebar(
    layoutState: LayoutState,
    colorScheme: ColorScheme,
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    pageKey: String,
    currentTitle: String,
    isSidebarVisible: Boolean,
    onToggleSidebar: () -> Unit,
    expansionProgress: Float,
    hasTopBar: Boolean,
    showPlayer: Boolean = false,
) {
    val visibleItems by LayoutUtils.rememberVisibleNavItems()
    val widthClass = LayoutUtils.currentWidthClass()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val isCompactBreakpoint = widthClass.isCompact
        val effectiveSidebarVisible = isSidebarVisible && !isCompactBreakpoint

        val isNarrowWindow = widthClass.usesCollapsedNavigation
        val effectiveSidebarWidth = if (isNarrowWindow) SideRailCollapsedWidth.value else layoutState.sidebarWidth
        val effectiveExpansionProgress = if (isNarrowWindow) 0f else expansionProgress

        Column(Modifier.fillMaxSize()) {
            // Top bar (if enabled)
            if (hasTopBar) {
                CustomTitleBar(
                    title = currentTitle,
                    colorScheme = colorScheme,
                    searchText = layoutState.searchText,
                    onSearchChange = layoutState.onSearchChange,
                    onSearchFocusChange = layoutState.onSearchFocusChange,
                    onClose = onClose,
                    onMinimize = onMinimize,
                    onMaximize = onMaximize,
                    isSidebarExpanded = effectiveSidebarVisible && LayoutUtils.isSidebarExpanded(effectiveSidebarWidth),
                    onToggleSidebar = onToggleSidebar,
                    isEditingSidebar = LibraryState.isEditingSidebar,
                    onToggleEdit = { LibraryState.isEditingSidebar = !LibraryState.isEditingSidebar },
                    onRefresh = refreshActionFor(pageKey),
                )
            }

            // Account panel overlay
            if (layoutState.showAccountPanel) {
                FloatingAccountPanel(
                    colorScheme = colorScheme,
                    onDismiss = layoutState.onDismissAccountPanel,
                )
            }

            // Main content area
            MainLayoutContent(
                layoutState = layoutState.copy(sidebarWidth = effectiveSidebarWidth),
                colorScheme = colorScheme,
                pageKey = pageKey,
                isSidebarVisible = effectiveSidebarVisible,
                expansionProgress = effectiveExpansionProgress,
                showDragHandle = !isNarrowWindow,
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

            // Bottom player at Column level so it overlays everything
            if (showPlayer) {
                StandardBottomPlayer(colorScheme)
            }

            AddToPlaylistDialog()

            if (UiState.showSettings) {
                SettingsOverlay(colorScheme)
            }
        }
    }
}

/**
 * Floating content layout (used by Comfortable)
 */
@Composable
private fun FloatingContentLayout(
    layoutState: LayoutState,
    colorScheme: ColorScheme,
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    sidebarContent: @Composable (ColorScheme) -> Unit,
) {
    val visibleItems by LayoutUtils.rememberVisibleNavItems()
    val pageKey by LayoutUtils.rememberPageKey(layoutState.searchText, visibleItems, layoutState.selectedNavIndex)

    val showPlayer = PlayerState.currentTrack != null && !PlayerState.isExpanded

    Column(Modifier.fillMaxSize()) {
        if (layoutState.showAccountPanel) {
            FloatingAccountPanel(
                colorScheme = colorScheme,
                onDismiss = layoutState.onDismissAccountPanel,
            )
        }

        BoxWithConstraints(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .background(colorScheme.surfaceContainer),
        ) {
            val availableSupportingWidth =
                supportingPaneBudget(maxWidth, sidebarVisible = true, layoutState.sidebarWidth)
            Row(modifier = Modifier.fillMaxSize()) {
                // Expanded sidebar
                Surface(
                    modifier = Modifier.fillMaxHeight().width(layoutState.sidebarWidth.dp),
                    color = colorScheme.surfaceContainer,
                ) {
                    sidebarContent(colorScheme)
                }

                // Content area with floating controls
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    FloatingControlsRow(
                        onClose = onClose,
                        onMinimize = onMinimize,
                        onMaximize = onMaximize,
                        colorScheme = colorScheme,
                        onShowAccountPanel = layoutState.onShowAccountPanel,
                    )

                    ContentAreaWithFloatingControls(
                        pageKey = pageKey,
                        layoutState = layoutState,
                        colorScheme = colorScheme,
                        bottomPadding = 0.dp,
                    )
                }

                // Player drawer
                PersistentPlayerDrawer(
                    colorScheme = colorScheme,
                    availableWidth = availableSupportingWidth,
                    modifier = Modifier.fillMaxHeight(),
                )

                // Lyrics drawer
                LyricsDrawer(
                    colorScheme = colorScheme,
                    availableWidth = availableSupportingWidth,
                    modifier = Modifier.fillMaxHeight(),
                )
            }
        }

// Bottom player - placed at Column level so it overlays everything properly
        if (showPlayer) {
            StandardBottomPlayer(colorScheme)
        }

        AddToPlaylistDialog()

        if (UiState.showSettings) {
            SettingsOverlay(colorScheme)
        }
    }
}

/**
 * Top bar with player layout (used by Focused and Dynamic)
 */
@Composable
private fun TopBarPlayerContent(
    layoutState: LayoutState,
    colorScheme: ColorScheme,
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    showSearchInTopBar: Boolean,
) {
    val visibleItems by LayoutUtils.rememberVisibleNavItems()
    val pageKey by LayoutUtils.rememberPageKey(layoutState.searchText, visibleItems, layoutState.selectedNavIndex)
    val expansionProgress by LayoutUtils.rememberExpansionProgress(layoutState.sidebarWidth)

    Column(Modifier.fillMaxSize()) {
        // This calls the actual TopBarWithPlayer from PlayerComponents
        TopBarWithPlayer(
            colorScheme = colorScheme,
            searchText = layoutState.searchText,
            onSearchChange = layoutState.onSearchChange,
            onSearchFocusChange = layoutState.onSearchFocusChange,
            onClose = onClose,
            onMinimize = onMinimize,
            onMaximize = onMaximize,
            showSearchInTopBar = showSearchInTopBar,
            showAccountPanel = layoutState.showAccountPanel,
            onShowAccountPanel = layoutState.onShowAccountPanel,
            onDismissAccountPanel = layoutState.onDismissAccountPanel,
            onRefresh = refreshActionFor(pageKey),
        )

        MainLayoutContent(
            layoutState = layoutState,
            colorScheme = colorScheme,
            pageKey = pageKey,
            isSidebarVisible = LayoutUtils.isSidebarExpanded(layoutState.sidebarWidth),
            expansionProgress = expansionProgress,
            showDragHandle = true,
            showPlayer = PlayerState.currentTrack != null && !PlayerState.isExpanded,
        )

        AddToPlaylistDialog()

        if (UiState.showSettings) {
            SettingsOverlay(colorScheme)
        }

        // Bottom player at Column level
        if (PlayerState.currentTrack != null && !PlayerState.isExpanded) {
            StandardBottomPlayer(colorScheme)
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
    expansionProgress: Float,
    showDragHandle: Boolean,
    showPlayer: Boolean = false,
) {
    BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
        val availableSupportingWidth =
            supportingPaneBudget(
                windowWidth = maxWidth,
                sidebarVisible = isSidebarVisible,
                sidebarWidth = layoutState.sidebarWidth,
                resizeHandleWidth =
                    if (showDragHandle && isSidebarVisible) {
                        LayoutConstants.SidebarResizeHandleWidth
                    } else {
                        0.dp
                    },
            )
        // Main content area with bottom padding for player
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(colorScheme.surfaceContainer),
        ) {
            // Sidebar with animation
            AnimatedVisibility(
                visible = isSidebarVisible,
                enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
            ) {
                Row {
                    Surface(
                        modifier = Modifier.fillMaxHeight().width(layoutState.sidebarWidth.dp),
                        color = colorScheme.surfaceContainer,
                    ) {
                        SidebarContent(
                            selectedNavIndex = layoutState.selectedNavIndex,
                            isSidebarExpanded = LayoutUtils.isSidebarExpanded(layoutState.sidebarWidth),
                            expansionProgress = expansionProgress,
                            colorScheme = colorScheme,
                            onNavSelect = layoutState.onNavSelect,
                            onShowAccountPanel = layoutState.onShowAccountPanel,
                        )
                    }
                }
            }

            // Drag handle (if enabled)
            if (showDragHandle && isSidebarVisible) {
                SidebarDragHandle(
                    sidebarWidth = layoutState.sidebarWidth,
                    onWidthChange = layoutState.onSidebarWidthChange,
                    colorScheme = colorScheme,
                )
            }

            // Main content surface with bottom padding when player is showing
            StandardContentSurface(
                pageKey = pageKey,
                layoutState = layoutState,
                colorScheme = colorScheme,
                isSidebarVisible = isSidebarVisible,
                bottomPadding = 0.dp,
            )

            // Persistent player drawer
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

            // Lyrics drawer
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
                start = if (!isSidebarVisible) 8.dp else 0.dp,
                end = if (!UiState.showPersistentPlayerDrawer) 8.dp else 0.dp,
            ),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 0.dp, bottomEnd = 0.dp),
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
            )
        }
    }
}

/**
 * Floating controls row for layouts without title bar
 */
@Composable
private fun FloatingControlsRow(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
    colorScheme: ColorScheme,
    onShowAccountPanel: () -> Unit = {},
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        FloatingSidebarControls(
            onToggleSidebar = { /* Handle sidebar toggle */ },
            colorScheme = colorScheme,
            modifier = Modifier.padding(horizontal = 8.dp),
            isSidebarExpanded = true,
        )
        Spacer(Modifier.weight(1f))
        IconButton(
            onClick = onShowAccountPanel,
            modifier = Modifier.size(36.dp),
        ) {
            Icon(
                MetrolistIcons.Outlined.MoreVert,
                contentDescription = "Account menu",
                tint = colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
        WindowControls(
            onClose = onClose,
            onMinimize = onMinimize,
            onMaximize = onMaximize,
            colorScheme = colorScheme,
        )
    }
}

/**
 * Content area with floating controls
 */
@Composable
private fun ColumnScope.ContentAreaWithFloatingControls(
    pageKey: String,
    layoutState: LayoutState,
    colorScheme: ColorScheme,
    bottomPadding: Dp = 0.dp,
) {
    Surface(
        modifier =
            Modifier.weight(1f).fillMaxSize().padding(
                start = 8.dp,
                end = if (!UiState.showPersistentPlayerDrawer) 8.dp else 0.dp,
            ),
        shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 0.dp, bottomEnd = 0.dp),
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
            )
        }
    }
}

/**
 * Utility extension for LayoutUtils
 */
fun LayoutUtils.getDefaultNavIndex(): Int =
    LibraryState.sidebarNavItems
        .filter { it.visible }
        .indexOfFirst { it.id == Settings.shared.defaultOpenTab }
        .coerceAtLeast(0)
