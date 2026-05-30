/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.metrolist.desktop.ui.components

import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.shared.settings.NavItem
import com.metrolist.shared.settings.Settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.QuestionMark
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.metrolist.desktop.constants.SideRailCollapsedWidth
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.ui.layouts.LayoutConstants
import com.metrolist.desktop.ui.layouts.LayoutUtils
import com.metrolist.shared.model.PlaylistItem
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.awt.Cursor
import androidx.compose.foundation.lazy.grid.items as gridItems
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.SearchState

@Composable
fun SidebarContent(
    selectedNavIndex: Int,
    isSidebarExpanded: Boolean,
    expansionProgress: Float,
    colorScheme: ColorScheme,
    onNavSelect: (Int) -> Unit,
    showSearchInSidebar: Boolean = false,
    searchText: String = "",
    onSearchChange: (String) -> Unit = {},
    onShowAccountPanel: () -> Unit = {},
) {
    val focusManager = LocalFocusManager.current
    var isSearchFocused by remember { mutableStateOf(false) }

    val iconMap =
        mapOf(
            LayoutConstants.NavIds.HOME to (Icons.Outlined.Home to Icons.Default.Home),
            LayoutConstants.NavIds.LIBRARY to (Icons.Outlined.LibraryMusic to Icons.Default.LibraryMusic),
            LayoutConstants.NavIds.HISTORY to (Icons.Outlined.History to Icons.Default.History),
            LayoutConstants.NavIds.STATS to (MyStatsIcon to MyStatsIcon),
            LayoutConstants.NavIds.TOGETHER to (MyTogetherIcon to MyTogetherIcon),
        )

    val visibleItems by LayoutUtils.rememberVisibleNavItems()

    Column(modifier = Modifier.fillMaxSize()) {
        if (showSearchInSidebar) {
            SidebarSearchField(
                searchText = searchText,
                onSearchChange = onSearchChange,
                isSearchFocused = isSearchFocused,
                onSearchFocusChange = { isSearchFocused = it },
                colorScheme = colorScheme,
            )
        }

        if (LibraryState.isEditingSidebar) {
            EditableSidebarNavigation(
                iconMap = iconMap,
                colorScheme = colorScheme,
            )
        } else {
            StandardSidebarNavigation(
                visibleItems = visibleItems,
                selectedNavIndex = selectedNavIndex,
                isSidebarExpanded = isSidebarExpanded,
                iconMap = iconMap,
                colorScheme = colorScheme,
                onNavSelect = onNavSelect,
            )
        }

        if (isSidebarExpanded && !LibraryState.isEditingSidebar) {
            SidebarLibrarySection(
                expansionProgress = expansionProgress,
                colorScheme = colorScheme,
            )
        } else if (!LibraryState.isEditingSidebar && !isSidebarExpanded) {
            CollapsedLibrarySection(colorScheme = colorScheme)
        } else {
            Spacer(Modifier.weight(1f))
        }

        Spacer(Modifier.height(12.dp))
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
            shape = RoundedCornerShape(12.dp),
            color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Outlined.Search,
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
                                .onFocusChanged {
                                    if (Settings.shared.floatingSearch && it.isFocused) {
                                        UiState.showFloatingSearch = true
                                        focusManager.clearFocus()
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
                                PlayerState.isExpanded = false
                                SearchState.addSearchQuery(searchText)
                                SearchState.search(searchText)
                                focusManager.clearFocus()
                            }),
                        decorationBox = { innerTextField -> innerTextField() },
                    )
                }
                if (searchText.isNotEmpty()) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Clear",
                        modifier =
                            Modifier
                                .size(16.dp)
                                .clickable { onSearchChange("") },
                        tint = colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        DropdownMenu(
            expanded = isSearchFocused && SearchState.searchHistory.isNotEmpty(),
            onDismissRequest = { onSearchFocusChange(false) },
            properties = PopupProperties(focusable = false),
            modifier = Modifier.width(280.dp).padding(start = 12.dp),
        ) {
            SearchState.searchHistory.forEach { query ->
                DropdownMenuItem(
                    text = { Text(query, style = MaterialTheme.typography.bodyMedium) },
                    onClick = {
                        PlayerState.isExpanded = false
                        onSearchChange(query)
                        SearchState.addSearchQuery(query)
                        SearchState.search(query)
                        focusManager.clearFocus()
                    },
                    leadingIcon = { Icon(Icons.Default.History, null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        IconButton(onClick = { SearchState.removeSearchQuery(query) }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp))
                        }
                    },
                )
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
            ReorderableItem(reorderableState, key = navItem.id) {
                val icons = iconMap[navItem.id] ?: (Icons.Default.QuestionMark to Icons.Default.QuestionMark)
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
private fun StandardSidebarNavigation(
    visibleItems: List<NavItem>,
    selectedNavIndex: Int,
    isSidebarExpanded: Boolean,
    iconMap: Map<String, Pair<ImageVector, ImageVector>>,
    colorScheme: ColorScheme,
    onNavSelect: (Int) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        visibleItems.forEachIndexed { idx, navItem ->
            val icons = iconMap[navItem.id] ?: (Icons.Default.QuestionMark to Icons.Default.QuestionMark)
            val selected =
                selectedNavIndex == idx && !UiState.showSignIn && !UiState.showSettings &&
                    !UiState.showIntegrations && ArtistState.selectedArtistId == null &&
                    PlaylistAlbumState.selectedPlaylistId == null && PlaylistAlbumState.selectedAlbumId == null
            val onClick = { onNavSelect(idx) }

            if (isSidebarExpanded) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(if (selected) colorScheme.secondaryContainer else Color.Transparent)
                            .clickable(onClick = onClick)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icon(
                        if (selected) icons.second else icons.first,
                        navItem.label,
                        tint = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        navItem.label,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                }
            } else {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onClick,
                            ),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier =
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(if (selected) colorScheme.secondaryContainer else colorScheme.surfaceContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (selected) icons.second else icons.first,
                            navItem.label,
                            tint = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.SidebarLibrarySection(
    expansionProgress: Float,
    colorScheme: ColorScheme,
) {
    val focusManager = LocalFocusManager.current

    Spacer(Modifier.height(8.dp))

    var isLibraryExpanded by remember { mutableStateOf(true) }
    var librarySortMode by remember { mutableStateOf("Recents") }
    var libraryViewMode by remember { mutableStateOf("List") }
    var showSortMenu by remember { mutableStateOf(false) }

    val rawPlaylists =
        HomeState.librarySections["Library"]
            ?.filterIsInstance<PlaylistItem>()
            ?.filter { it.id !in LibraryState.hiddenPlaylistIds }
            ?.filter { !it.id.startsWith("LM:") && !it.title.equals("Liked Music", ignoreCase = true) && !it.title.equals("Episodes for Later", ignoreCase = true) }
            ?: emptyList()

    val sortedPlaylists =
        when (librarySortMode) {
            "Alphabetical" -> rawPlaylists.sortedBy { it.title }
            "Creator" -> rawPlaylists.sortedBy { it.author ?: "" }
            "Recently Added" -> rawPlaylists.reversed()
            else -> LibraryState.getOrderedPlaylists(rawPlaylists)
        }

    SidebarSectionHeader(
        title = "Library",
        isExpanded = isLibraryExpanded,
        onToggle = { isLibraryExpanded = !isLibraryExpanded },
        colorScheme = colorScheme,
        trailingContent = {
            if (isLibraryExpanded) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box {
                        TextButton(
                            onClick = { showSortMenu = true },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                            modifier = Modifier.height(28.dp),
                        ) {
                            Text(
                                librarySortMode,
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.onSurfaceVariant,
                            )
                            Icon(
                                Icons.Outlined.KeyboardArrowDown,
                                null,
                                modifier = Modifier.size(14.dp),
                                tint = colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false },
                        ) {
                            listOf("Recents", "Recently Added", "Alphabetical", "Creator").forEach { mode ->
                                DropdownMenuItem(
                                    text = { Text(mode, style = MaterialTheme.typography.bodySmall) },
                                    onClick = {
                                        librarySortMode = mode
                                        showSortMenu = false
                                    },
                                    leadingIcon =
                                        if (librarySortMode == mode) {
                                            { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                                        } else {
                                            null
                                        },
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { libraryViewMode = if (libraryViewMode == "List") "Grid" else "List" },
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(
                            if (libraryViewMode == "Grid") Icons.AutoMirrored.Outlined.FormatListBulleted else Icons.Outlined.GridView,
                            null,
                            modifier = Modifier.size(17.dp),
                            tint = colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    )

    if (isLibraryExpanded) {
        if (libraryViewMode == "Grid") {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f).alpha(expansionProgress).padding(horizontal = 6.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                gridItems(sortedPlaylists) { playlist ->
                    SidebarPlaylistGridEntry(
                        playlist = playlist,
                        colorScheme = colorScheme,
                        onClick = { focusManager.clearFocus() },
                    )
                }
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f).alpha(expansionProgress)) {
                items(sortedPlaylists) { playlist ->
                    // Scale thumbnail size between 40dp (collapsed feel) and 56dp (expanded) based on expansionProgress
                    val thumbSize = androidx.compose.ui.unit.lerp(40.dp, 56.dp, expansionProgress)
                    SidebarPlaylistEntry(playlist, colorScheme, onClick = { focusManager.clearFocus() }, thumbSize = thumbSize)
                }
            }
        }
    } else {
        Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun ColumnScope.CollapsedLibrarySection(colorScheme: ColorScheme) {
    val focusManager = LocalFocusManager.current
    val rawPlaylists =
        LibraryState.getOrderedPlaylists(
                HomeState.librarySections["Library"]
            ?.filterIsInstance<PlaylistItem>()
            ?.filter { it.id !in LibraryState.hiddenPlaylistIds }
            ?.filter { !it.title.equals("Episodes for Later", ignoreCase = true) }
                ?: emptyList(),
        )

    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        items(rawPlaylists) { playlist ->
            CollapsedPlaylistThumb(
                playlist = playlist,
                colorScheme = colorScheme,
                onClick = { focusManager.clearFocus() },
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
            items(LibraryState.getOrderedPlaylists(editPlaylists), key = { it.id }) { playlist ->
                ReorderableItem(playlistReorderState, key = playlist.id) {
                    EditingPlaylistItem(
                        playlist = playlist,
                        isVisible = playlist.id !in LibraryState.hiddenPlaylistIds,
                        onToggleVisibility = { LibraryState.togglePlaylistVisibility(playlist.id) },
                        colorScheme = colorScheme,
                        modifier = Modifier.draggableHandle(),
                    )
                }
            }
        }
    } else {
        Spacer(Modifier.weight(1f))
    }
}

@Composable
fun SidebarWithPlayerAndSearch(
    selectedNavIndex: Int,
    colorScheme: ColorScheme,
    onNavSelect: (Int) -> Unit,
    onShowAccountPanel: () -> Unit = {},
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .height(40.dp),
            shape = RoundedCornerShape(12.dp),
            color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    Icons.Outlined.Search,
                    contentDescription = "Search",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    "Search...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        SidebarContent(
            selectedNavIndex = selectedNavIndex,
            isSidebarExpanded = true,
            expansionProgress = 1f,
            colorScheme = colorScheme,
            onNavSelect = onNavSelect,
            onShowAccountPanel = onShowAccountPanel,
        )
    }
}

private val MyStatsIcon = Icons.Outlined.BarChart
private val MyTogetherIcon = Icons.Outlined.Group

@Composable
fun SidebarSectionHeader(
    title: String,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    colorScheme: ColorScheme,
    trailingContent: @Composable () -> Unit = {},
) {
    val rotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = tween(200),
        label = "chevronRotation",
    )

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (isExpanded) {
                        colorScheme.surfaceContainer.copy(alpha = 0.5f)
                    } else {
                        Color.Transparent
                    },
                ).clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onToggle() }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                Icons.Outlined.KeyboardArrowDown,
                contentDescription = if (isExpanded) "Collapse" else "Expand",
                modifier = Modifier.size(20.dp).rotate(rotation),
                tint = colorScheme.onSurfaceVariant,
            )
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
            )
        }
        trailingContent()
    }
}

