@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
package com.metrolist.desktop.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import java.awt.Cursor
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.metrolist.desktop.state.AppState
import com.metrolist.shared.model.*
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.desktop.ui.layouts.LayoutConstants
import com.metrolist.desktop.ui.layouts.LayoutUtils
import com.metrolist.desktop.constants.*
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

/**
 * Main sidebar content component with search, navigation items, and library
 * Extracted from Main.kt to reduce code duplication and improve maintainability
 */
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
    onShowAccountPanel: () -> Unit = {}
) {
    val focusManager = LocalFocusManager.current
    var isSearchFocused by remember { mutableStateOf(false) }

    // Use constants instead of magic strings
    val iconMap = mapOf(
        LayoutConstants.NavIds.HOME to (Icons.Outlined.Home to Icons.Default.Home),
        LayoutConstants.NavIds.LIBRARY to (Icons.Outlined.LibraryMusic to Icons.Default.LibraryMusic),
        LayoutConstants.NavIds.HISTORY to (Icons.Outlined.History to Icons.Default.History),
        LayoutConstants.NavIds.STATS to (MyStatsIcon to MyStatsIcon),
        LayoutConstants.NavIds.TOGETHER to (MyTogetherIcon to MyTogetherIcon)
    )

    // Use optimized visible items calculation
    val visibleItems by LayoutUtils.rememberVisibleNavItems()

    Column(modifier = Modifier.fillMaxSize()) {
        // Search in sidebar
        if (showSearchInSidebar) {
            SidebarSearchField(
                searchText = searchText,
                onSearchChange = onSearchChange,
                isSearchFocused = isSearchFocused,
                onSearchFocusChange = { isSearchFocused = it },
                colorScheme = colorScheme
            )
        }

        // Navigation items (editing mode or normal mode)
        if (AppState.isEditingSidebar) {
            EditableSidebarNavigation(
                iconMap = iconMap,
                colorScheme = colorScheme
            )
        } else {
            StandardSidebarNavigation(
                visibleItems = visibleItems,
                selectedNavIndex = selectedNavIndex,
                isSidebarExpanded = isSidebarExpanded,
                iconMap = iconMap,
                colorScheme = colorScheme,
                onNavSelect = onNavSelect
            )
        }

        // Library section (only when expanded and not editing)
        if (isSidebarExpanded && !AppState.isEditingSidebar) {
            SidebarLibrarySection(
                expansionProgress = expansionProgress,
                colorScheme = colorScheme
            )
        } else if (!AppState.isEditingSidebar && !isSidebarExpanded) {
            CollapsedLibrarySection(colorScheme = colorScheme)
        } else if (isSidebarExpanded && !AppState.isEditingSidebar) {
            Spacer(Modifier.weight(1f))
        }

        // Account section at bottom
        BottomAccountSection(
            isSidebarExpanded = isSidebarExpanded,
            expansionProgress = expansionProgress,
            colorScheme = colorScheme,
            onShowAccountPanel = onShowAccountPanel
        )

        Spacer(Modifier.height(12.dp))
    }
}

/**
 * Search field component for the sidebar
 */
@Composable
private fun SidebarSearchField(
    searchText: String,
    onSearchChange: (String) -> Unit,
    isSearchFocused: Boolean,
    onSearchFocusChange: (Boolean) -> Unit,
    colorScheme: ColorScheme
) {
    val focusManager = LocalFocusManager.current

    Box {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .height(40.dp),
            shape = RoundedCornerShape(12.dp),
            color = colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Outlined.Search,
                    contentDescription = "Search",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchText.isEmpty()) {
                        Text(
                            "Search...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                    BasicTextField(
                        value = searchText,
                        onValueChange = onSearchChange,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colorScheme.onSurface),
                        modifier = Modifier.fillMaxSize()
                            .onFocusChanged { onSearchFocusChange(it.isFocused) },
                        singleLine = true,
                        cursorBrush = SolidColor(colorScheme.primary),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            AppState.isExpanded = false
                            AppState.addSearchQuery(searchText)
                            AppState.search(searchText)
                            focusManager.clearFocus()
                        }),
                        decorationBox = { innerTextField -> innerTextField() }
                    )
                }
                if (searchText.isNotEmpty()) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Clear",
                        modifier = Modifier.size(16.dp)
                            .clickable { onSearchChange("") },
                        tint = colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Search history dropdown
        DropdownMenu(
            expanded = isSearchFocused && AppState.searchHistory.isNotEmpty(),
            onDismissRequest = { onSearchFocusChange(false) },
            properties = PopupProperties(focusable = false),
            modifier = Modifier.width(280.dp).padding(start = 12.dp)
        ) {
            AppState.searchHistory.forEach { query ->
                DropdownMenuItem(
                    text = { Text(query, style = MaterialTheme.typography.bodyMedium) },
                    onClick = {
                        AppState.isExpanded = false
                        onSearchChange(query)
                        AppState.addSearchQuery(query)
                        AppState.search(query)
                        focusManager.clearFocus()
                    },
                    leadingIcon = { Icon(Icons.Default.History, null, modifier = Modifier.size(18.dp)) },
                    trailingIcon = {
                        IconButton(onClick = { AppState.removeSearchQuery(query) }, modifier = Modifier.size(24.dp)) {
                            Icon(Icons.Default.Close, null, modifier = Modifier.size(14.dp))
                        }
                    }
                )
            }
        }
    }
}

/**
 * Editable sidebar navigation (when in edit mode)
 */
@Composable
private fun ColumnScope.EditableSidebarNavigation(
    iconMap: Map<String, Pair<ImageVector, ImageVector>>,
    colorScheme: ColorScheme
) {
    val lazyListState = rememberLazyListState()
    val reorderableState = rememberReorderableLazyListState(lazyListState) { from, to ->
        val newList = AppState.sidebarNavItems.toMutableList()
        val item = newList.removeAt(from.index)
        newList.add(to.index, item)
        AppState.saveSidebarNavItems(newList)
    }

    LazyColumn(
        state = lazyListState,
        modifier = Modifier.fillMaxWidth()
    ) {
        items(AppState.sidebarNavItems, key = { it.id }) { navItem ->
            ReorderableItem(reorderableState, key = navItem.id) {
                val icons = iconMap[navItem.id] ?: (Icons.Default.QuestionMark to Icons.Default.QuestionMark)
                EditingSidebarNavItem(
                    navItem = navItem,
                    icon = icons.first,
                    onToggleVisibility = {
                        val newList = AppState.sidebarNavItems.map {
                            if (it.id == navItem.id) it.copy(visible = !it.visible) else it
                        }
                        AppState.saveSidebarNavItems(newList)
                    },
                    colorScheme = colorScheme,
                    modifier = Modifier.draggableHandle()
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
        modifier = Modifier.padding(start = 12.dp, bottom = 4.dp)
    )

    // Editable playlists section
    EditablePlaylistsSection(colorScheme = colorScheme)
}

/**
 * Standard sidebar navigation (normal mode)
 */
@Composable
private fun StandardSidebarNavigation(
    visibleItems: List<com.metrolist.desktop.state.NavItem>,
    selectedNavIndex: Int,
    isSidebarExpanded: Boolean,
    iconMap: Map<String, Pair<ImageVector, ImageVector>>,
    colorScheme: ColorScheme,
    onNavSelect: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        visibleItems.forEachIndexed { idx, navItem ->
            val icons = iconMap[navItem.id] ?: (Icons.Default.QuestionMark to Icons.Default.QuestionMark)
            val selected = selectedNavIndex == idx && !AppState.showSignIn && !AppState.showSettings &&
                          !AppState.showIntegrations && AppState.selectedArtistId == null &&
                          AppState.selectedPlaylistId == null && AppState.selectedAlbumId == null
            val onClick = { onNavSelect(idx) }

            if (isSidebarExpanded) {
                NavigationDrawerItem(
                    selected = selected,
                    onClick = onClick,
                    icon = { Icon(if (selected) icons.second else icons.first, navItem.label) },
                    label = { Text(navItem.label) },
                    colors = NavigationDrawerItemDefaults.colors(
                        unselectedContainerColor = Color.Transparent
                    ),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClick
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(if (selected) colorScheme.secondaryContainer else Color.Transparent),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (selected) icons.second else icons.first,
                            navItem.label,
                            tint = if (selected) colorScheme.onSecondaryContainer else colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

/**
 * Library section for expanded sidebar
 */
@Composable
private fun ColumnScope.SidebarLibrarySection(
    expansionProgress: Float,
    colorScheme: ColorScheme
) {
    val focusManager = LocalFocusManager.current

    Spacer(Modifier.height(8.dp))

    var librarySortMode by remember { mutableStateOf("Recents") }
    var libraryViewMode by remember { mutableStateOf("List") }
    var showSortMenu by remember { mutableStateOf(false) }

    val rawPlaylists = AppState.librarySections["Library"]
        ?.filterIsInstance<PlaylistItem>()
        ?.filter { it.id !in AppState.hiddenPlaylistIds }
        ?: emptyList()

    val sortedPlaylists = when (librarySortMode) {
        "Alphabetical" -> rawPlaylists.sortedBy { it.title }
        "Creator" -> rawPlaylists.sortedBy { it.author ?: "" }
        "Recently Added" -> rawPlaylists.reversed()
        else -> AppState.getOrderedPlaylists(rawPlaylists)
    }

    // Library header with sort controls
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
            .alpha(expansionProgress),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "Your Library",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )

        // Sort dropdown
        Box {
            TextButton(
                onClick = { showSortMenu = true },
                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                modifier = Modifier.height(28.dp)
            ) {
                Text(
                    librarySortMode,
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant
                )
                Icon(
                    Icons.Outlined.KeyboardArrowDown, null,
                    modifier = Modifier.size(14.dp),
                    tint = colorScheme.onSurfaceVariant
                )
            }
            DropdownMenu(
                expanded = showSortMenu,
                onDismissRequest = { showSortMenu = false }
            ) {
                listOf("Recents", "Recently Added", "Alphabetical", "Creator").forEach { mode ->
                    DropdownMenuItem(
                        text = { Text(mode, style = MaterialTheme.typography.bodySmall) },
                        onClick = { librarySortMode = mode; showSortMenu = false },
                        leadingIcon = if (librarySortMode == mode) {
                            { Icon(Icons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
            }
        }

        // View mode toggle
        IconButton(
            onClick = { libraryViewMode = if (libraryViewMode == "List") "Grid" else "List" },
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                if (libraryViewMode == "Grid") Icons.AutoMirrored.Outlined.FormatListBulleted else Icons.Outlined.GridView,
                null,
                modifier = Modifier.size(17.dp),
                tint = colorScheme.onSurfaceVariant
            )
        }
    }

    // Playlist display (grid or list)
    if (libraryViewMode == "Grid") {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            modifier = Modifier.weight(1f).alpha(expansionProgress).padding(horizontal = 6.dp),
            contentPadding = PaddingValues(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            gridItems(sortedPlaylists) { playlist ->
                SidebarPlaylistGridEntry(
                    playlist = playlist,
                    colorScheme = colorScheme,
                    onClick = { focusManager.clearFocus() }
                )
            }
        }
    } else {
        LazyColumn(modifier = Modifier.weight(1f).alpha(expansionProgress)) {
            items(sortedPlaylists) { playlist ->
                SidebarPlaylistEntry(playlist, colorScheme, onClick = { focusManager.clearFocus() })
            }
        }
    }
}

/**
 * Collapsed library section for compact sidebar
 */
@Composable
private fun ColumnScope.CollapsedLibrarySection(colorScheme: ColorScheme) {
    val focusManager = LocalFocusManager.current
    val rawPlaylists = AppState.getOrderedPlaylists(
        AppState.librarySections["Library"]
            ?.filterIsInstance<PlaylistItem>()
            ?.filter { it.id !in AppState.hiddenPlaylistIds }
            ?: emptyList()
    )

    LazyColumn(
        modifier = Modifier.weight(1f).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(vertical = 4.dp)
    ) {
        items(rawPlaylists) { playlist ->
            CollapsedPlaylistThumb(
                playlist = playlist,
                colorScheme = colorScheme,
                onClick = { focusManager.clearFocus() }
            )
        }
    }
}

/**
 * Editable playlists section when in edit mode
 */
@Composable
private fun ColumnScope.EditablePlaylistsSection(colorScheme: ColorScheme) {
    val editPlaylists = AppState.librarySections["Library"]
        ?.filterIsInstance<PlaylistItem>() ?: emptyList()

    if (editPlaylists.isNotEmpty()) {
        val playlistListState = rememberLazyListState()
        val playlistReorderState = rememberReorderableLazyListState(playlistListState) { from, to ->
            val current = AppState.librarySections["Library"]
                ?.filterIsInstance<PlaylistItem>() ?: emptyList()
            val ids = AppState.getOrderedPlaylists(current).map { it.id }.toMutableList()
            val moved = ids.removeAt(from.index)
            ids.add(to.index, moved)
            AppState.savePlaylistOrder(ids)
        }
        LazyColumn(
            state = playlistListState,
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            items(AppState.getOrderedPlaylists(editPlaylists), key = { it.id }) { playlist ->
                ReorderableItem(playlistReorderState, key = playlist.id) {
                    EditingPlaylistItem(
                        playlist = playlist,
                        isVisible = playlist.id !in AppState.hiddenPlaylistIds,
                        onToggleVisibility = { AppState.togglePlaylistVisibility(playlist.id) },
                        colorScheme = colorScheme,
                        modifier = Modifier.draggableHandle()
                    )
                }
            }
        }
    } else {
        Spacer(Modifier.weight(1f))
    }
}

/**
 * Bottom account section for sidebar
 */
@Composable
fun BottomAccountSection(
    isSidebarExpanded: Boolean,
    expansionProgress: Float,
    colorScheme: ColorScheme,
    onShowAccountPanel: () -> Unit
) {
    if (isSidebarExpanded) {
        // Expanded mode - show card with username + profile picture
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .alpha(expansionProgress),
            shape = RoundedCornerShape(12.dp),
            color = colorScheme.surfaceContainerHigh,
            onClick = onShowAccountPanel
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Profile picture
                if (AppState.isSignedIn && AppState.profilePicUrl != null) {
                    AsyncImage(
                        url = AppState.profilePicUrl ?: "",
                        modifier = Modifier.size(40.dp).clip(CircleShape),
                        shape = CircleShape
                    )
                } else {
                    Box(
                        modifier = Modifier.size(40.dp).background(colorScheme.surfaceVariant, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.AccountCircle,
                            null,
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                // Username and email column
                Column(modifier = Modifier.weight(1f)) {
                    if (AppState.isSignedIn) {
                        Text(
                            text = GlobalYouTubeRepository.instance.lastAccountInfo?.name ?: "User",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = colorScheme.onSurface
                        )
                        val email = GlobalYouTubeRepository.instance.lastAccountInfo?.email
                        if (email != null) {
                            Text(
                                text = email,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Text(
                            "Not signed in",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    } else {
        // Compact mode - show profile picture only
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
                .clickable { onShowAccountPanel() },
            contentAlignment = Alignment.Center
        ) {
            if (AppState.isSignedIn && AppState.profilePicUrl != null) {
                AsyncImage(
                    url = AppState.profilePicUrl ?: "",
                    modifier = Modifier.size(36.dp).clip(CircleShape),
                    shape = CircleShape
                )
            } else {
                Box(
                    modifier = Modifier.size(36.dp).background(colorScheme.surfaceVariant, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.AccountCircle,
                        null,
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

/**
 * Sidebar with player and search (used in certain layouts)
 */
@Composable
fun SidebarWithPlayerAndSearch(
    selectedNavIndex: Int,
    colorScheme: ColorScheme,
    onNavSelect: (Int) -> Unit,
    onShowAccountPanel: () -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxSize()) {
        // Removed MiniPlayerInSidebar - player should not be in top left

        // Search in sidebar (moved to top)
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .height(40.dp),
            shape = RoundedCornerShape(12.dp),
            color = colorScheme.surfaceVariant.copy(alpha = 0.5f)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Outlined.Search,
                    contentDescription = "Search",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    "Search...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant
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
            onShowAccountPanel = onShowAccountPanel
        )
    }
}

/**
 * Mini player component for sidebar
 */
@Composable
fun MiniPlayerInSidebar(colorScheme: ColorScheme) {
    val track = AppState.currentTrack
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp),
        shape = RoundedCornerShape(12.dp),
        color = colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AsyncImage(
                url = track?.thumbnail ?: "",
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(6.dp))
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    track?.title ?: "",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    track?.artists?.joinToString { it.name } ?: "",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { AppState.togglePlay() }) {
                Icon(
                    if (AppState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = if (AppState.isPlaying) "Pause" else "Play",
                    tint = colorScheme.onSurface
                )
            }
        }
    }
}

/**
 * Placeholder icons for stats and together (these need to be imported from their actual location)
 */
private val MyStatsIcon = Icons.Outlined.BarChart
private val MyTogetherIcon = Icons.Outlined.Group

/**
 * Draggable handle for sidebar resizing
 */
@Composable
fun SidebarDragHandle(
    sidebarWidth: Float,
    onWidthChange: (Float) -> Unit,
    colorScheme: ColorScheme
) {
    Box(
        modifier = Modifier
            .width(8.dp)
            .fillMaxHeight()
            .pointerHoverIcon(PointerIcon(Cursor.getPredefinedCursor(Cursor.E_RESIZE_CURSOR)))
            .pointerInput(Unit) {
                detectDragGestures { change ->
                    val newWidth = (sidebarWidth + change.x).coerceIn(
                        SideRailCollapsedWidth.value,
                        400f // Max width
                    )
                    onWidthChange(newWidth)
                }
            }
            .drawBehind {
                // Optional visual indicator
                drawLine(
                    color = colorScheme.outline.copy(alpha = 0.3f),
                    start = Offset(size.width / 2, 0f),
                    end = Offset(size.width / 2, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            }
    )
}