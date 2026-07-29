/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalFoundationApi::class)

package com.metrolist.desktop.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationItemIconPosition
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.WideNavigationRail
import androidx.compose.material3.WideNavigationRailDefaults
import androidx.compose.material3.WideNavigationRailItem
import androidx.compose.material3.WideNavigationRailValue
import androidx.compose.material3.rememberWideNavigationRailState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.state.SearchState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.ui.layouts.LayoutConstants
import com.metrolist.desktop.ui.layouts.LayoutUtils
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.settings.NavItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@Composable
fun SidebarContent(
    selectedNavIndex: Int,
    colorScheme: ColorScheme,
    onNavSelect: (Int) -> Unit,
    isSidebarExpanded: Boolean = false,
    onToggleSidebar: () -> Unit = {},
    showSearchInSidebar: Boolean = false,
    searchText: String = "",
    onSearchChange: (String) -> Unit = {},
    onShowAccountPanel: () -> Unit = {},
) {
    val iconMap =
        mapOf(
            LayoutConstants.NavIds.HOME to (MetrolistIcons.Outlined.Home to MetrolistIcons.Default.Home),
            LayoutConstants.NavIds.LIBRARY to (MetrolistIcons.Outlined.LibraryMusic to MetrolistIcons.Default.LibraryMusic),
            LayoutConstants.NavIds.HISTORY to (MetrolistIcons.Outlined.History to MetrolistIcons.Default.History),
            LayoutConstants.NavIds.STATS to (MyStatsIcon to MyStatsIcon),
            LayoutConstants.NavIds.TOGETHER to (MyTogetherIcon to MyTogetherIcon),
        )

    val visibleItems by LayoutUtils.rememberVisibleNavItems()

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = if (isSidebarExpanded) Alignment.Start else Alignment.CenterHorizontally,
    ) {
        SidebarHeader(
            isSidebarExpanded = isSidebarExpanded,
            onToggleSidebar = onToggleSidebar,
            showSearchInSidebar = showSearchInSidebar,
            searchText = searchText,
            colorScheme = colorScheme,
        )

        if (LibraryState.isEditingSidebar) {
            EditableSidebarNavigation(
                iconMap = iconMap,
                colorScheme = colorScheme,
            )
        } else {
            SidebarNavigationRail(
                visibleItems = visibleItems,
                selectedNavIndex = selectedNavIndex,
                iconMap = iconMap,
                colorScheme = colorScheme,
                onNavSelect = onNavSelect,
                railExpanded = isSidebarExpanded,
            )
        }
    }
}

@Composable
private fun SidebarHeader(
    isSidebarExpanded: Boolean,
    onToggleSidebar: () -> Unit,
    showSearchInSidebar: Boolean,
    searchText: String,
    colorScheme: ColorScheme,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isSidebarExpanded) Alignment.Start else Alignment.CenterHorizontally,
    ) {
        // Menu Header
        if (isSidebarExpanded) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onToggleSidebar,
                    modifier =
                        Modifier
                            .size(48.dp)
                            .semantics {
                                role = Role.Button
                                contentDescription = "Collapse navigation rail"
                            },
                ) {
                    Icon(
                        imageVector = MetrolistIcons.AutoMirrored.Filled.MenuOpen,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                }

                IconButton(
                    onClick = { LibraryState.isEditingSidebar = !LibraryState.isEditingSidebar },
                    modifier =
                        Modifier
                            .size(48.dp)
                            .semantics {
                                role = Role.Button
                                contentDescription =
                                    if (LibraryState.isEditingSidebar) "Done editing navigation" else "Edit navigation items"
                            },
                ) {
                    Icon(
                        imageVector =
                            if (LibraryState.isEditingSidebar) {
                                MetrolistIcons.Default.Check
                            } else {
                                MetrolistIcons.Default.Edit
                            },
                        contentDescription = null,
                        tint = if (LibraryState.isEditingSidebar) colorScheme.primary else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        } else {
            Box(
                modifier =
                    Modifier
                        .size(56.dp)
                        .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center,
            ) {
                IconButton(
                    onClick = onToggleSidebar,
                    modifier =
                        Modifier
                            .size(48.dp)
                            .semantics {
                                role = Role.Button
                                contentDescription = "Expand navigation rail"
                            },
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Filled.Menu,
                        contentDescription = null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        // Search FAB / Extended FAB
        if (showSearchInSidebar) {
            Spacer(Modifier.height(4.dp))
            if (isSidebarExpanded) {
                ExtendedFloatingActionButton(
                    onClick = { UiState.showFloatingSearch = true },
                    icon = {
                        Icon(
                            MetrolistIcons.Outlined.Search,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                    },
                    text = {
                        Text(
                            text = if (searchText.isNotEmpty()) searchText else "Search",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    expanded = true,
                    shape = MaterialTheme.shapes.large,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .semantics {
                                role = Role.Button
                                contentDescription = "Search music"
                            },
                    containerColor = colorScheme.primaryContainer,
                    contentColor = colorScheme.onPrimaryContainer,
                    elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp),
                )
            } else {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center,
                ) {
                    FloatingActionButton(
                        onClick = { UiState.showFloatingSearch = true },
                        modifier =
                            Modifier
                                .size(56.dp)
                                .semantics {
                                    role = Role.Button
                                    contentDescription = "Search music"
                                },
                        containerColor = colorScheme.primaryContainer,
                        contentColor = colorScheme.onPrimaryContainer,
                        shape = MaterialTheme.shapes.large,
                        elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp),
                    ) {
                        Icon(
                            MetrolistIcons.Outlined.Search,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        } else {
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SidebarSearchField(
    searchText: String,
    onSearchChange: (String) -> Unit,
    isSearchFocused: Boolean,
    onSearchFocusChange: (Boolean) -> Unit,
    colorScheme: ColorScheme,
) {
    val focusManager = LocalFocusManager.current

    Box {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .height(40.dp),
            shape = MaterialTheme.shapes.medium,
            color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    MetrolistIcons.Outlined.Search,
                    contentDescription = "Search",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchText.isEmpty()) {
                        Text(
                            "Search...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                        )
                    }
                    BasicTextField(
                        value = searchText,
                        onValueChange = onSearchChange,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colorScheme.onSurface),
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .semantics { contentDescription = "Search music" }
                                .onFocusChanged {
                                    if (Settings.shared.floatingSearch && it.isFocused) {
                                        if (!UiState.showFloatingSearch) {
                                            UiState.showFloatingSearch = true
                                        }
                                    } else {
                                        onSearchFocusChange(it.isFocused)
                                        UiState.isSearchFocused = it.isFocused
                                    }
                                },
                        singleLine = true,
                        cursorBrush = SolidColor(colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions =
                            KeyboardActions(onSearch = {
                                PlayerState.exitFullscreen()
                                SearchState.addSearchQuery(searchText)
                                if (SearchState.search(searchText)) onSearchChange("")
                                focusManager.clearFocus()
                            }),
                        decorationBox = { innerTextField -> innerTextField() },
                    )
                }
                if (searchText.isNotEmpty()) {
                    Icon(
                        MetrolistIcons.Default.Close,
                        contentDescription = "Clear",
                        modifier =
                            Modifier
                                .size(32.dp)
                                .clickable { onSearchChange("") },
                        tint = colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        DropdownMenu(
            expanded = isSearchFocused && SearchState.searchHistory.isNotEmpty(),
            onDismissRequest = { onSearchFocusChange(false) },
            offset = DpOffset(0.dp, 4.dp),
            properties = PopupProperties(focusable = false),
            modifier = Modifier.width(280.dp).padding(start = 12.dp),
        ) {
            Box(
                modifier =
                    Modifier
                        .heightIn(max = 200.dp)
                        .verticalScroll(rememberScrollState()),
            ) {
                Column {
                    SearchState.searchHistory.forEach { query ->
                        DropdownMenuItem(
                            text = { Text(query, style = MaterialTheme.typography.bodyMedium) },
                            onClick = {
                                PlayerState.exitFullscreen()
                                onSearchChange(query)
                                SearchState.addSearchQuery(query)
                                if (SearchState.search(query)) onSearchChange("")
                                focusManager.clearFocus()
                            },
                            leadingIcon = { Icon(MetrolistIcons.Default.History, null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                IconButton(
                                    onClick = { SearchState.removeSearchQuery(query) },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(MetrolistIcons.Default.Close, "Remove $query from search history", modifier = Modifier.size(14.dp))
                                }
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.EditableSidebarNavigation(
    iconMap: Map<String, Pair<ImageVector, ImageVector>>,
    colorScheme: ColorScheme,
) {
    val lazyListState = rememberLazyListState()
    val reorderableState =
        rememberReorderableLazyListState(lazyListState) { from, to ->
            val newList = LibraryState.sidebarNavItems.toMutableList()
            val item = newList.removeAt(from.index)
            newList.add(to.index, item)
            LibraryState.saveSidebarNavItems(newList)
        }

    LazyColumn(
        state = lazyListState,
        modifier = Modifier.fillMaxWidth(),
    ) {
        items(LibraryState.sidebarNavItems, key = { it.id }) { navItem ->
            val index = LibraryState.sidebarNavItems.indexOf(navItem)

            fun moveTo(target: Int) {
                val newList = LibraryState.sidebarNavItems.toMutableList()
                val moved = newList.removeAt(index)
                newList.add(target, moved)
                LibraryState.saveSidebarNavItems(newList)
            }
            ReorderableItem(reorderableState, key = navItem.id) {
                val icons =
                    iconMap[navItem.id] ?: (MetrolistIcons.Default.QuestionMark to MetrolistIcons.Default.QuestionMark)
                EditingSidebarNavItem(
                    navItem = navItem,
                    icon = icons.first,
                    onToggleVisibility = {
                        val newList =
                            LibraryState.sidebarNavItems.map {
                                if (it.id == navItem.id) it.copy(visible = !it.visible) else it
                            }
                        LibraryState.saveSidebarNavItems(newList)
                    },
                    colorScheme = colorScheme,
                    modifier = Modifier.draggableHandle(),
                    onMoveUp = if (index > 0) ({ moveTo(index - 1) }) else null,
                    onMoveDown = if (index < LibraryState.sidebarNavItems.lastIndex) ({ moveTo(index + 1) }) else null,
                )
            }
        }
    }

    HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
    Text(
        "Your Library",
        style = MaterialTheme.typography.labelMedium,
        fontWeight = FontWeight.SemiBold,
        color = colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 12.dp, bottom = 4.dp),
    )

    EditablePlaylistsSection(colorScheme = colorScheme)
}

@Composable
private fun SidebarNavigationRail(
    visibleItems: List<NavItem>,
    selectedNavIndex: Int,
    iconMap: Map<String, Pair<ImageVector, ImageVector>>,
    colorScheme: ColorScheme,
    onNavSelect: (Int) -> Unit,
    railExpanded: Boolean = false,
) {
    val railState =
        rememberWideNavigationRailState(
            initialValue = if (railExpanded) WideNavigationRailValue.Expanded else WideNavigationRailValue.Collapsed,
        )
    LaunchedEffect(railExpanded) {
        if (railExpanded) {
            railState.expand()
        } else {
            railState.collapse()
        }
    }
    WideNavigationRail(
        state = railState,
        modifier = Modifier.fillMaxWidth(),
        colors =
            WideNavigationRailDefaults.colors(
                containerColor = colorScheme.surfaceContainer,
            ),
        contentPadding = if (railExpanded) PaddingValues(horizontal = 12.dp) else PaddingValues(0.dp),
    ) {
        visibleItems.forEachIndexed { idx, navItem ->
            val icons =
                iconMap[navItem.id] ?: (MetrolistIcons.Default.QuestionMark to MetrolistIcons.Default.QuestionMark)
            val selected =
                selectedNavIndex == idx && !UiState.showSignIn && !UiState.showSwitchChannel && !UiState.showSettings &&
                    !UiState.showIntegrations && ArtistState.selectedArtistId == null &&
                    PlaylistAlbumState.selectedPlaylistId == null && PlaylistAlbumState.selectedAlbumId == null

            WideNavigationRailItem(
                selected = selected,
                onClick = {
                    PodcastState.clear()
                    onNavSelect(idx)
                },
                icon = {
                    Icon(
                        if (selected) icons.second else icons.first,
                        contentDescription = null,
                    )
                },
                label = { Text(navItem.label) },
                railExpanded = railExpanded,
                iconPosition = if (railExpanded) NavigationItemIconPosition.Start else NavigationItemIconPosition.Top,
                modifier =
                    Modifier
                        .padding(vertical = 4.dp)
                        .semantics {
                            role = Role.Tab
                            contentDescription = navItem.label
                        },
            )
        }
    }
}

@Composable
private fun ColumnScope.EditablePlaylistsSection(colorScheme: ColorScheme) {
    val editPlaylists =
        HomeState.librarySections["Library"]
            ?.filterIsInstance<PlaylistItem>() ?: emptyList()

    if (editPlaylists.isNotEmpty()) {
        val playlistListState = rememberLazyListState()
        val playlistReorderState =
            rememberReorderableLazyListState(playlistListState) { from, to ->
                val current =
                    HomeState.librarySections["Library"]
                        ?.filterIsInstance<PlaylistItem>() ?: emptyList()
                val ids = LibraryState.getOrderedPlaylists(current).map { it.id }.toMutableList()
                val moved = ids.removeAt(from.index)
                ids.add(to.index, moved)
                LibraryState.savePlaylistOrder(ids)
            }
        LazyColumn(
            state = playlistListState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            val orderedPlaylists = LibraryState.getOrderedPlaylists(editPlaylists)
            items(orderedPlaylists, key = { it.id }) { playlist ->
                val index = orderedPlaylists.indexOf(playlist)

                fun moveTo(target: Int) {
                    val ids = orderedPlaylists.map { it.id }.toMutableList()
                    val moved = ids.removeAt(index)
                    ids.add(target, moved)
                    LibraryState.savePlaylistOrder(ids)
                }
                ReorderableItem(playlistReorderState, key = playlist.id) {
                    EditingPlaylistItem(
                        playlist = playlist,
                        isVisible = playlist.id !in LibraryState.hiddenPlaylistIds,
                        onToggleVisibility = { LibraryState.togglePlaylistVisibility(playlist.id) },
                        colorScheme = colorScheme,
                        modifier = Modifier.draggableHandle(),
                        onMoveUp = if (index > 0) ({ moveTo(index - 1) }) else null,
                        onMoveDown = if (index < orderedPlaylists.lastIndex) ({ moveTo(index + 1) }) else null,
                    )
                }
            }
        }
    } else {
        Spacer(Modifier.weight(1f))
    }
}

private val MyStatsIcon = MetrolistIcons.Outlined.BarChart4Bars
private val MyTogetherIcon = MetrolistIcons.Outlined.Group
