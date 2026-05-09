/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.ui.ExperimentalComposeUiApi::class,
    ExperimentalFoundationApi::class,
)

package com.metrolist.composeApp.ui.layouts

import com.metrolist.composeApp.state.PlayerState

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowScope
import com.metrolist.composeApp.constants.SideRailWidth
import com.metrolist.composeApp.state.AppState
import com.metrolist.composeApp.ui.components.AddToPlaylistDialog
import com.metrolist.composeApp.ui.components.CustomTitleBar
import com.metrolist.composeApp.ui.components.FloatingAccountPanel
import com.metrolist.composeApp.ui.components.FloatingSidebarControls
import com.metrolist.composeApp.ui.components.LyricsDrawer
import com.metrolist.composeApp.ui.components.PersistentPlayerDrawer
import com.metrolist.composeApp.ui.components.SidebarContent
import com.metrolist.composeApp.ui.components.StandardBottomPlayer
import com.metrolist.composeApp.ui.components.TopBarWithPlayer
import com.metrolist.composeApp.ui.components.WindowControls
import com.metrolist.composeApp.ui.screens.settings.SettingsOverlay
import com.metrolist.composeApp.state.UiState
import com.metrolist.composeApp.state.LibraryState
import com.metrolist.shared.settings.Settings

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

@Composable
fun WindowScope.ExpressLayout(
    onClose: () -> Unit,
    onMinimize: () -> Unit,
    onMaximize: () -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme
    val focusManager = LocalFocusManager.current

    var searchText by remember { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }
    var selectedNavIndex by remember {
        mutableIntStateOf(
            LayoutUtils.getDefaultNavIndex(),
        )
    }
    var isSidebarVisible by remember { mutableStateOf(true) }
    var sidebarWidth by remember { mutableFloatStateOf(SideRailWidth.value) }
    var showAccountPanel by remember { mutableStateOf(false) }

    val visibleItems by LayoutUtils.rememberVisibleNavItems()
    val currentTitle by LayoutUtils.rememberCurrentTitle(visibleItems, selectedNavIndex)
    val pageKey by LayoutUtils.rememberPageKey(searchText, visibleItems, selectedNavIndex)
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
            selectedNavIndex = selectedNavIndex,
            onNavSelect = { idx ->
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
            onSidebarWidthChange = { sidebarWidth = it },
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
            isSidebarVisible = !isSidebarVisible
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

    var searchText by remember { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }
    var selectedNavIndex by remember { mutableIntStateOf(LayoutUtils.getDefaultNavIndex()) }
    var isSidebarVisible by remember { mutableStateOf(true) }
    var sidebarWidth by remember { mutableFloatStateOf(SideRailWidth.value) }
    var showAccountPanel by remember { mutableStateOf(false) }

    // Optimized derived states
    val visibleItems by LayoutUtils.rememberVisibleNavItems()
    val currentTitle by LayoutUtils.rememberCurrentTitle(visibleItems, selectedNavIndex)
    val pageKey by LayoutUtils.rememberPageKey(searchText, visibleItems, selectedNavIndex)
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
            selectedNavIndex = selectedNavIndex,
            onNavSelect = { idx ->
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
            onSidebarWidthChange = { sidebarWidth = it },
        )

    Column(Modifier.fillMaxSize()) {
        // Main content area with sidebar priority
        Row(modifier = Modifier.weight(1f).fillMaxSize()) {
            // Sidebar with drag handle inside
            AnimatedVisibility(
                visible = isSidebarVisible,
                enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
            ) {
                Row {
                    Surface(
                        modifier = Modifier.fillMaxHeight().width(sidebarWidth.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Row {
                            // Sidebar content
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                SidebarContent(
                                    selectedNavIndex = layoutState.selectedNavIndex,
                                    isSidebarExpanded = LayoutUtils.isSidebarExpanded(sidebarWidth),
                                    expansionProgress = expansionProgress,
                                    colorScheme = MaterialTheme.colorScheme,
                                    onNavSelect = layoutState.onNavSelect,
                                    showSearchInSidebar = true,
                                    searchText = layoutState.searchText,
                                    onSearchChange = layoutState.onSearchChange,
                                    onShowAccountPanel = layoutState.onShowAccountPanel,
                                )
                            }
                            // Drag handle on right edge of sidebar
                            SidebarDragHandle(
                                sidebarWidth = sidebarWidth,
                                onWidthChange = { sidebarWidth = it },
                                colorScheme = MaterialTheme.colorScheme,
                            )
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
                    isSidebarExpanded = isSidebarVisible,
                    onToggleSidebar = {
                        isSidebarVisible = !isSidebarVisible
                        if (!isSidebarVisible) LibraryState.isEditingSidebar = false
                        focusManager.clearFocus()
                    },
                    isEditingSidebar = LibraryState.isEditingSidebar,
                    onToggleEdit = { LibraryState.isEditingSidebar = !LibraryState.isEditingSidebar },
                    hideSearch = true,
                )

                // Content surface - no rounded corners on left when sidebar is visible
                Surface(
                    modifier =
                        Modifier.weight(1f).fillMaxWidth().padding(
                            start = if (!isSidebarVisible) 8.dp else 0.dp,
                            end = if (!UiState.showPersistentPlayerDrawer) 8.dp else 0.dp,
                        ),
                    shape =
                        RoundedCornerShape(
                            topStart = if (isSidebarVisible) 0.dp else 16.dp,
                            topEnd = 16.dp,
                        ),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AppContentHost(
                            pageKey = pageKey,
                            searchText = layoutState.searchText,
                            isSearchFocused = layoutState.isSearchFocused,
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
                modifier = Modifier.fillMaxHeight(),
            )

            // Lyrics drawer
            LyricsDrawer(
                colorScheme = MaterialTheme.colorScheme,
                modifier = Modifier.fillMaxHeight(),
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
    var searchText by remember { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }
    var selectedNavIndex by remember { mutableIntStateOf(LayoutUtils.getDefaultNavIndex()) }
    var isSidebarVisible by remember { mutableStateOf(true) }
    var sidebarWidth by remember { mutableFloatStateOf(SideRailWidth.value) }
    var showAccountPanel by remember { mutableStateOf(false) }

    // Optimized derived states
    val visibleItems by LayoutUtils.rememberVisibleNavItems()
    val pageKey by LayoutUtils.rememberPageKey(searchText, visibleItems, selectedNavIndex)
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
            selectedNavIndex = selectedNavIndex,
            onNavSelect = { idx ->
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
            onSidebarWidthChange = { sidebarWidth = it },
        )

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
                visible = isSidebarVisible,
                enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
                exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
            ) {
                Row {
                    Surface(
                        modifier = Modifier.fillMaxHeight().width(sidebarWidth.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Row {
                            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                SidebarContent(
                                    selectedNavIndex = layoutState.selectedNavIndex,
                                    isSidebarExpanded = LayoutUtils.isSidebarExpanded(sidebarWidth),
                                    expansionProgress = expansionProgress,
                                    colorScheme = MaterialTheme.colorScheme,
                                    onNavSelect = layoutState.onNavSelect,
                                    showSearchInSidebar = true,
                                    searchText = layoutState.searchText,
                                    onSearchChange = layoutState.onSearchChange,
                                    onShowAccountPanel = layoutState.onShowAccountPanel,
                                )
                            }
                            SidebarDragHandle(
                                sidebarWidth = sidebarWidth,
                                onWidthChange = { sidebarWidth = it },
                                colorScheme = MaterialTheme.colorScheme,
                            )
                        }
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
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AppContentHost(
                        pageKey = pageKey,
                        searchText = layoutState.searchText,
                        isSearchFocused = layoutState.isSearchFocused,
                        colorScheme = MaterialTheme.colorScheme,
                        modifier = Modifier.fillMaxSize().padding(bottom = 8.dp),
                        showFloatingControls = true,
                    )
                }
            }

            // Persistent player drawer
            PersistentPlayerDrawer(
                colorScheme = MaterialTheme.colorScheme,
                modifier = Modifier.fillMaxHeight(),
            )

            // Lyrics drawer
            LyricsDrawer(
                colorScheme = MaterialTheme.colorScheme,
                modifier = Modifier.fillMaxHeight(),
            )
        }

        // Bottom player hidden for these layouts
        AddToPlaylistDialog()

        if (UiState.showSettings) {
            SettingsOverlay(MaterialTheme.colorScheme)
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
    var searchText by remember { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }
    var selectedNavIndex by remember {
        mutableIntStateOf(
            LayoutUtils.getDefaultNavIndex(),
        )
    }
    var isSidebarVisible by remember { mutableStateOf(true) }
    var sidebarWidth by remember { mutableFloatStateOf(SideRailWidth.value) }
    var showAccountPanel by remember { mutableStateOf(false) }

    // Optimized derived states
    val visibleItems by LayoutUtils.rememberVisibleNavItems()
    val currentTitle by LayoutUtils.rememberCurrentTitle(visibleItems, selectedNavIndex)
    val pageKey by LayoutUtils.rememberPageKey(searchText, visibleItems, selectedNavIndex)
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
            selectedNavIndex = selectedNavIndex,
            onNavSelect = { idx ->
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
            onSidebarWidthChange = { sidebarWidth = it },
        )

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
            isSidebarExpanded = isSidebarVisible,
            onToggleSidebar = {
                isSidebarVisible = !isSidebarVisible
                if (!isSidebarVisible) LibraryState.isEditingSidebar = false
                focusManager.clearFocus()
            },
            isEditingSidebar = LibraryState.isEditingSidebar,
            onToggleEdit = { LibraryState.isEditingSidebar = !LibraryState.isEditingSidebar },
            hideSearch = true,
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
            layoutState = layoutState,
            colorScheme = MaterialTheme.colorScheme,
            pageKey = pageKey,
            isSidebarVisible = isSidebarVisible,
            expansionProgress = expansionProgress,
        )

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
    val frosted = Settings.shared.useFrostedGlassChrome

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(colorScheme.surfaceContainer.copy(alpha = if (frosted) 0.7f else 1f)),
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
                        color = colorScheme.surfaceContainer.copy(alpha = if (frosted) 0.75f else 1f),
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
                    modifier = Modifier.fillMaxHeight(),
                )
            }

            // Lyrics drawer
            LyricsDrawer(
                colorScheme = colorScheme,
                modifier = Modifier.fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun rememberLayoutState(): LayoutState {
    val focusManager = LocalFocusManager.current

    var searchText by remember { mutableStateOf("") }
    var isSearchFocused by remember { mutableStateOf(false) }
    var selectedNavIndex by remember { mutableIntStateOf(LayoutUtils.getDefaultNavIndex()) }
    var showAccountPanel by remember { mutableStateOf(false) }
    var sidebarWidth by remember { mutableFloatStateOf(SideRailWidth.value) }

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
        onSidebarWidthChange = { sidebarWidth = it },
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
                isSidebarExpanded = isSidebarVisible,
                onToggleSidebar = onToggleSidebar,
                isEditingSidebar = LibraryState.isEditingSidebar,
                onToggleEdit = { LibraryState.isEditingSidebar = !LibraryState.isEditingSidebar },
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
            layoutState = layoutState,
            colorScheme = colorScheme,
            pageKey = pageKey,
            isSidebarVisible = isSidebarVisible,
            expansionProgress = expansionProgress,
            showDragHandle = true,
            showPlayer = showPlayer,
        )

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

    val frosted = Settings.shared.useFrostedGlassChrome
    val showPlayer = PlayerState.currentTrack != null && !PlayerState.isExpanded

    Column(Modifier.fillMaxSize()) {
        if (layoutState.showAccountPanel) {
            FloatingAccountPanel(
                colorScheme = colorScheme,
                onDismiss = layoutState.onDismissAccountPanel,
            )
        }

        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .background(colorScheme.surfaceContainer.copy(alpha = if (frosted) 0.7f else 1f)),
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                // Expanded sidebar
                Surface(
                    modifier = Modifier.fillMaxHeight().width(layoutState.sidebarWidth.dp),
                    color = colorScheme.surfaceContainer.copy(alpha = if (frosted) 0.75f else 1f),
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
                    modifier = Modifier.fillMaxHeight(),
                )

                // Lyrics drawer
                LyricsDrawer(
                    colorScheme = colorScheme,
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
        com.metrolist.composeApp.ui.components.TopBarWithPlayer(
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
    val frosted = Settings.shared.useFrostedGlassChrome

    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
        // Main content area with bottom padding for player
        Row(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(colorScheme.surfaceContainer.copy(alpha = if (frosted) 0.7f else 1f)),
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
                        color = colorScheme.surfaceContainer.copy(alpha = if (frosted) 0.75f else 1f),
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
                    modifier = Modifier.fillMaxHeight(),
                )
            }

            // Lyrics drawer
            LyricsDrawer(
                colorScheme = colorScheme,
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
                androidx.compose.material.icons.Icons.Outlined.MoreVert,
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
