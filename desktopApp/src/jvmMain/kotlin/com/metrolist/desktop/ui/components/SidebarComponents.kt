/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.metrolist.desktop.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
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
import com.metrolist.shared.state.NavigationState
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics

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

    var isLibraryExpanded by remember { mutableStateOf(true) }
    var librarySortMode by remember { mutableStateOf("Recents") }
    var libraryViewMode by remember { mutableStateOf("List") }

    val iconMap =
        mapOf(
            LayoutConstants.NavIds.HOME to (MetrolistIcons.Outlined.Home to MetrolistIcons.Default.Home),
            LayoutConstants.NavIds.LIBRARY to (MetrolistIcons.Outlined.LibraryMusic to MetrolistIcons.Default.LibraryMusic),
            LayoutConstants.NavIds.HISTORY to (MetrolistIcons.Outlined.History to MetrolistIcons.Default.History),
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
                isLibraryExpanded = isLibraryExpanded,
                onToggleExpanded = { isLibraryExpanded = !isLibraryExpanded },
                librarySortMode = librarySortMode,
                onSortModeChange = { librarySortMode = it },
                libraryViewMode = libraryViewMode,
                onViewModeChange = { libraryViewMode = it },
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
                                        UiState.showFloatingSearch = true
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
                        if (SearchState.search(query)) onSearchChange("")
                        focusManager.clearFocus()
                    },
                    leadingIcon = { Icon(MetrolistIcons.Default.History, null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        IconButton(
                            onClick = { SearchState.removeSearchQuery(query) },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(MetrolistIcons.Default.Close, "Remove $query from search history", modifier = Modifier.size(14.dp))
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
            val icons =
                iconMap[navItem.id] ?: (MetrolistIcons.Default.QuestionMark to MetrolistIcons.Default.QuestionMark)
            val selected =
                selectedNavIndex == idx && !UiState.showSignIn && !UiState.showSettings &&
                        !UiState.showIntegrations && ArtistState.selectedArtistId == null &&
                        PlaylistAlbumState.selectedPlaylistId == null && PlaylistAlbumState.selectedAlbumId == null
            val onClick = {
                PodcastState.clear()
                onNavSelect(idx)
            }

            if (isSidebarExpanded) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(if (selected) colorScheme.secondaryContainer else Color.Transparent)
                            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Icon(
                        if (selected) icons.second else icons.first,
                        null,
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
                            .selectable(selected = selected, role = Role.Tab, onClick = onClick),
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
                            null,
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
    isLibraryExpanded: Boolean,
    onToggleExpanded: () -> Unit,
    librarySortMode: String,
    onSortModeChange: (String) -> Unit,
    libraryViewMode: String,
    onViewModeChange: (String) -> Unit,
) {
    val focusManager = LocalFocusManager.current

    Spacer(Modifier.height(8.dp))

    var showSortMenu by remember { mutableStateOf(false) }

    val rawPlaylists =
        HomeState.librarySections["Library"]
            ?.filterIsInstance<PlaylistItem>()
            ?.filter { it.id !in LibraryState.hiddenPlaylistIds }
            ?.filterNot(LibraryState::isHiddenLibraryItem)
            ?.filterNot { it.isHiddenLibraryPlaylist() }
            ?: emptyList()

    val sortedPlaylists =
        when (librarySortMode) {
            "Alphabetical" -> rawPlaylists.sortedBy { it.title }
            "Creator" -> rawPlaylists.sortedBy { it.author ?: "" }
            "Recently Added" -> rawPlaylists.reversed()
            else -> LibraryState.getOrderedPlaylists(rawPlaylists)
        }

    val pinnedIds = LibraryState.pinnedPlaylistIds
    val pinnedPlaylists = sortedPlaylists.filter { it.id in pinnedIds }
    val regularPlaylists = sortedPlaylists.filter { it.id !in pinnedIds }
    val pinnedAutoEntries = pinnedIds
        .filter { it.startsWith("auto:") }
        .mapNotNull { id ->
            val type = id.removePrefix("auto:")
            val info = autoPlaylistInfo(type)
            if (info != null) id to info else null
        }

    SidebarSectionHeader(
        title = "Library",
        isExpanded = isLibraryExpanded,
        onToggle = onToggleExpanded,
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
                                MetrolistIcons.Outlined.KeyboardArrowDown,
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
                                    modifier = Modifier.semantics {
                                        selected = librarySortMode == mode
                                        role = Role.RadioButton
                                    },
                                    text = { Text(mode, style = MaterialTheme.typography.bodySmall) },
                                                onClick = {
                                                        onSortModeChange(mode)
                                                        showSortMenu = false
                                                    },
                                    leadingIcon =
                                        if (librarySortMode == mode) {
                                            {
                                                Icon(
                                                    MetrolistIcons.Default.Check,
                                                    null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { onViewModeChange(if (libraryViewMode == "List") "Grid" else "List") },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            if (libraryViewMode == "Grid") MetrolistIcons.AutoMirrored.Outlined.FormatListBulleted else MetrolistIcons.Outlined.GridView,
                            if (libraryViewMode == "Grid") "Show list view" else "Show grid view",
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
                val hasPinned = pinnedPlaylists.isNotEmpty() || pinnedAutoEntries.isNotEmpty()
                if (hasPinned) {
                    pinnedAutoEntries.forEach { (id, info) ->
                        val playlistType = id.removePrefix("auto:")
                        item(key = "grid_pinned_$id") {
                            var showMenu by remember { mutableStateOf(false) }
                            Box(Modifier.fillMaxWidth().pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) showMenu = true
                                    }
                                }
                            }) {
                                PinnedAutoGridThumb(
                                    title = info.first,
                                    icon = info.third,
                                    colorScheme = colorScheme,
                                    onClick = {
                                        focusManager.clearFocus()
                                        PlaylistAlbumState.selectedLocalPlaylist = playlistType
                                        NavigationState.navigateTo(localPlaylist = playlistType)
                                    },
                                )
                                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Unpin") },
                                        leadingIcon = { Icon(MetrolistIcons.Filled.PushPin, null) },
                                        onClick = { LibraryState.toggleSidebarPin(id); showMenu = false },
                                    )
                                }
                            }
                        }
                    }
                    pinnedPlaylists.forEach { playlist ->
                        item(key = "grid_pinned_${playlist.id}") {
                            var showMenu by remember { mutableStateOf(false) }
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                                    showMenu = true
                                                }
                                            }
                                        }
                                    },
                            ) {
                                SidebarPlaylistGridEntry(
                                    playlist = playlist,
                                    colorScheme = colorScheme,
                                    onClick = { focusManager.clearFocus() },
                                )
                                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Unpin") },
                                        leadingIcon = { Icon(MetrolistIcons.Filled.PushPin, null) },
                                        onClick = {
                                            LibraryState.toggleSidebarPin(playlist.id)
                                            showMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                            color = colorScheme.outlineVariant,
                        )
                    }
                }
                gridItems(regularPlaylists) { playlist ->
                    SidebarPlaylistGridEntry(
                        playlist = playlist,
                        colorScheme = colorScheme,
                        onClick = { focusManager.clearFocus() },
                    )
                }
            }
        } else {
            LazyColumn(modifier = Modifier.weight(1f).alpha(expansionProgress)) {
                val hasPinned = pinnedPlaylists.isNotEmpty() || pinnedAutoEntries.isNotEmpty()
                if (hasPinned) {
                    item {
                        Text(
                            "Pinned",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 20.dp, bottom = 4.dp, top = 4.dp),
                        )
                    }
                    pinnedAutoEntries.forEach { (id, info) ->
                        val playlistType = id.removePrefix("auto:")
                        item(key = "pinned_$id") {
                            var showMenu by remember { mutableStateOf(false) }
                            Box(Modifier.fillMaxWidth().pointerInput(Unit) {
                                awaitPointerEventScope {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) showMenu = true
                                    }
                                }
                            }) {
                                PinnedAutoSidebarRow(
                                    title = info.first,
                                    subtitle = info.second,
                                    icon = info.third,
                                    colorScheme = colorScheme,
                                    onClick = {
                                        focusManager.clearFocus()
                                        PlaylistAlbumState.selectedLocalPlaylist = playlistType
                                        NavigationState.navigateTo(localPlaylist = playlistType)
                                    },
                                )
                                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Unpin") },
                                        leadingIcon = { Icon(MetrolistIcons.Filled.PushPin, null) },
                                        onClick = { LibraryState.toggleSidebarPin(id); showMenu = false },
                                    )
                                }
                            }
                        }
                    }
                    pinnedPlaylists.forEach { playlist ->
                        item(key = "pinned_${playlist.id}") {
                            var showMenu by remember { mutableStateOf(false) }
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .pointerInput(Unit) {
                                        awaitPointerEventScope {
                                            while (true) {
                                                val event = awaitPointerEvent()
                                                if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                                    showMenu = true
                                                }
                                            }
                                        }
                                    },
                            ) {
                                SidebarPlaylistEntry(
                                    playlist,
                                    colorScheme,
                                    onClick = { focusManager.clearFocus() },
                                    thumbSize = 40.dp
                                )
                                DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Unpin") },
                                        leadingIcon = { Icon(MetrolistIcons.Filled.PushPin, null) },
                                        onClick = {
                                            LibraryState.toggleSidebarPin(playlist.id)
                                            showMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                    item {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            color = colorScheme.outlineVariant,
                        )
                    }
                }
                items(regularPlaylists) { playlist ->
                    val thumbSize = androidx.compose.ui.unit.lerp(40.dp, 56.dp, expansionProgress)
                    SidebarPlaylistEntry(
                        playlist,
                        colorScheme,
                        onClick = { focusManager.clearFocus() },
                        thumbSize = thumbSize
                    )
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
    val pinnedIds = LibraryState.pinnedPlaylistIds
    val rawPlaylists =
        LibraryState.getOrderedPlaylists(
            HomeState.librarySections["Library"]
                ?.filterIsInstance<PlaylistItem>()
                ?.filter { it.id !in LibraryState.hiddenPlaylistIds }
                ?.filterNot(LibraryState::isHiddenLibraryItem)
                ?.filterNot { it.isHiddenLibraryPlaylist() }
                ?: emptyList(),
        )
    val pinnedPlaylists = rawPlaylists.filter { it.id in pinnedIds }
    val pinnedAutoEntries = pinnedIds
        .filter { it.startsWith("auto:") }
        .mapNotNull { id ->
            val type = id.removePrefix("auto:")
            val info = autoPlaylistInfo(type)
            if (info != null) id to info else null
        }

    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        pinnedAutoEntries.forEach { (id, info) ->
            val playlistType = id.removePrefix("auto:")
            item(key = "collapsed_pinned_$id") {
                var showMenu by remember { mutableStateOf(false) }
                Box(Modifier.fillMaxWidth().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) showMenu = true
                        }
                    }
                }) {
                    CollapsedAutoThumb(
                        icon = info.third,
                        colorScheme = colorScheme,
                        onClick = {
                            focusManager.clearFocus()
                            PlaylistAlbumState.selectedLocalPlaylist = playlistType
                            NavigationState.navigateTo(localPlaylist = playlistType)
                        },
                    )
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Unpin") },
                            leadingIcon = { Icon(MetrolistIcons.Filled.PushPin, null) },
                            onClick = { LibraryState.toggleSidebarPin(id); showMenu = false },
                        )
                    }
                }
            }
        }
        pinnedPlaylists.forEach { playlist ->
            item(key = "collapsed_pinned_${playlist.id}") {
                var showMenu by remember { mutableStateOf(false) }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                        showMenu = true
                                    }
                                }
                            }
                        },
                ) {
                    CollapsedPlaylistThumb(
                        playlist = playlist,
                        colorScheme = colorScheme,
                        onClick = { focusManager.clearFocus() },
                    )
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Unpin") },
                            leadingIcon = { Icon(MetrolistIcons.Filled.PushPin, null) },
                            onClick = {
                                LibraryState.toggleSidebarPin(playlist.id)
                                showMenu = false
                            },
                        )
                    }
                }
            }
        }
        if (pinnedAutoEntries.isNotEmpty() || pinnedPlaylists.isNotEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(2.dp, 16.dp).background(colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(1.dp)))
                }
            }
        }
        items(rawPlaylists.filter { it.id !in pinnedIds }) { playlist ->
            CollapsedPlaylistThumb(
                playlist = playlist,
                colorScheme = colorScheme,
                onClick = { focusManager.clearFocus() },
            )
        }
    }
}

@Composable
private fun CollapsedAutoThumb(
    icon: ImageVector,
    colorScheme: ColorScheme,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .padding(horizontal = 14.dp, vertical = 4.dp)
            .fillMaxWidth()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = colorScheme.onSecondaryContainer, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun PinnedAutoGridThumb(
    title: String,
    icon: ImageVector,
    colorScheme: ColorScheme,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(8.dp))
                    .background(colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, null, tint = colorScheme.onSecondaryContainer, modifier = Modifier.size(32.dp))
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            title,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            color = colorScheme.onSurfaceVariant,
        )
    }
}

private fun PlaylistItem.isHiddenLibraryPlaylist(): Boolean =
    id.equals("LM", ignoreCase = true) ||
        id.equals("VLLM", ignoreCase = true) ||
        id.startsWith("LM:") ||
        id.equals("RDPN", ignoreCase = true) ||
        id.equals("VLRDPN", ignoreCase = true) ||
        id.equals("SE", ignoreCase = true) ||
        id.equals("VLSE", ignoreCase = true) ||
        title.equals("Liked Music", ignoreCase = true) ||
        title.equals("New Episodes", ignoreCase = true) ||
        title.equals("Episodes for Later", ignoreCase = true)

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
                    MetrolistIcons.Outlined.Search,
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

private val MyStatsIcon = MetrolistIcons.Outlined.Whatshot
private val MyTogetherIcon = MetrolistIcons.Outlined.Group

private fun autoPlaylistInfo(type: String): Triple<String, String, ImageVector>? = when (type) {
    "liked" -> Triple("Liked", "Favorite songs", MetrolistIcons.Rounded.FavoriteBorder)
    "downloaded" -> Triple("Downloaded", "Offline songs", MetrolistIcons.Outlined.Download)
    "top50" -> Triple("My top 100", "Your top songs", MetrolistIcons.AutoMirrored.Outlined.TrendingUp)
    "cached" -> Triple("Cached", "Cached songs", MetrolistIcons.Outlined.Cached)
    "uploaded" -> Triple("Uploaded", "Your uploaded songs", MetrolistIcons.Outlined.CloudUpload)
    else -> null
}

@Composable
private fun PinnedAutoSidebarRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    colorScheme: ColorScheme,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = colorScheme.onSecondaryContainer, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}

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
                ).clickable { onToggle() }
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                MetrolistIcons.Outlined.KeyboardArrowDown,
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
