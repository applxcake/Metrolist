package com.metrolist.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.InsertChart
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.components.ChipsRow
import com.metrolist.android.ui.components.YtGridItem
import com.metrolist.android.ui.components.handleItemClick
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.launch

private data class AutoPlaylist(
    val type: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
)

private val autoPlaylists = listOf(
    AutoPlaylist("liked", "Liked Songs", "Favorite songs", Icons.Rounded.FavoriteBorder),
    AutoPlaylist("downloaded", "Downloaded", "Offline songs", Icons.Outlined.Download),
    AutoPlaylist("top50", "My Top 50", "Your top songs", Icons.AutoMirrored.Outlined.TrendingUp),
    AutoPlaylist("uploaded", "Uploaded", "Your uploaded songs", Icons.Outlined.CloudUpload),
    AutoPlaylist("podcasts", "Podcasts", "Your podcasts", Icons.Filled.Podcasts),
)

private val libraryFilterChips = listOf(
    Chip("Mix"),
    Chip("Playlists"),
    Chip("Songs"),
    Chip("Artists"),
    Chip("Albums"),
)

private enum class SortType(val displayName: String) {
    RECENTLY_ADDED("Recently added"),
    NAME("Name"),
    LAST_UPDATED("Last updated"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    onNavigateToStatistics: () -> Unit = {},
    onNavigateToListentogether: () -> Unit = {},
    onNavigateToAccount: () -> Unit = {},
) {
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()
    val authManager = remember { AuthManager() }
    val accountName = authManager.accountName
    val accountThumbnail = authManager.accountThumbnail
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    var selectedChip by remember { mutableStateOf<Chip?>(libraryFilterChips.first()) }
    var libraryItems by remember { mutableStateOf<List<YTItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isRefreshing by remember { mutableStateOf(false) }
    var isGridView by remember { mutableStateOf(true) }
    var sortType by remember { mutableStateOf(SortType.RECENTLY_ADDED) }
    var showSortMenu by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        try {
            val page = GlobalYouTubeRepository.instance.getLibrary()
            libraryItems = page.items
        } catch (_: Exception) { }
        isLoading = false
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Text("Library", fontWeight = FontWeight.Bold)
                },
                scrollBehavior = scrollBehavior,
                actions = {
                    IconButton(onClick = onNavigateToHistory) {
                        Icon(Icons.Outlined.History, contentDescription = "History")
                    }
                    IconButton(onClick = onNavigateToStatistics) {
                        Icon(Icons.Outlined.InsertChart, contentDescription = "Statistics")
                    }
                    IconButton(onClick = onNavigateToListentogether) {
                        Icon(Icons.Outlined.Group, contentDescription = "Listen Together")
                    }
                    IconButton(onClick = { onNavigateToAccount() }) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(
                                    if (accountName.isNotEmpty()) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (accountName.isNotEmpty() && accountThumbnail.isNotEmpty()) {
                                 AsyncImage(
                                     url = accountThumbnail,
                                     contentDescription = "Profile",
                                     modifier = Modifier.fillMaxSize(),
                                 )
                            } else {
                                Icon(
                                    Icons.Outlined.Person,
                                    contentDescription = "Profile",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                },
            )
        },
    ) { paddingValues ->
        val miniPlayerInset = LocalMiniPlayerBottomInset.current

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                isRefreshing = true
                scope.launch {
                    try {
                        val page = GlobalYouTubeRepository.instance.getLibrary()
                        libraryItems = page.items
                    } catch (_: Exception) { }
                    isRefreshing = false
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(bottom = miniPlayerInset),
        ) {
            val filterLabel = selectedChip?.title ?: "Mix"

            if (filterLabel == "Mix") {
                LibraryMixView(
                    autoPlaylists = autoPlaylists,
                    libraryItems = libraryItems,
                    isLoading = isLoading,
                    isGridView = isGridView,
                    sortType = sortType,
                    filterChips = libraryFilterChips,
                    selectedChip = selectedChip,
                    onFilterChange = { selectedChip = it },
                    onToggleView = { isGridView = !isGridView },
                    onSortClick = { showSortMenu = true },
                    showSortMenu = showSortMenu,
                    onSortMenuDismiss = { showSortMenu = false },
                    onSortTypeChange = { sortType = it; showSortMenu = false },
                    onItemClick = { item ->
                        handleItemClick(item, onNavigateToAlbum, onNavigateToArtist, onNavigateToPlaylist, onNavigateToPodcast, playerConnection, scope)
                    },
                )
            } else {
                val items = when (filterLabel) {
                    "Songs" -> libraryItems.filterIsInstance<SongItem>()
                    "Artists" -> libraryItems.filterIsInstance<ArtistItem>()
                    "Playlists" -> libraryItems.filterIsInstance<PlaylistItem>()
                        .filterNot { it.id.startsWith("LM:") || it.title.equals("Liked Music", ignoreCase = true) || it.title.equals("Episodes for Later", ignoreCase = true) }
                    "Albums" -> libraryItems.filterIsInstance<PlaylistItem>()
                    else -> emptyList()
                }

                LibraryFilteredView(
                    items = items,
                    isLoading = isLoading,
                    isGridView = isGridView && filterLabel != "Songs",
                    filterLabel = filterLabel,
                    filterChips = libraryFilterChips,
                    selectedChip = selectedChip,
                    sortType = sortType,
                    onFilterChange = { selectedChip = it },
                    onToggleView = { isGridView = !isGridView },
                    onSortClick = { showSortMenu = true },
                    showSortMenu = showSortMenu,
                    onSortMenuDismiss = { showSortMenu = false },
                    onSortTypeChange = { sortType = it; showSortMenu = false },
                    onItemClick = { item ->
                        handleItemClick(item, onNavigateToAlbum, onNavigateToArtist, onNavigateToPlaylist, onNavigateToPodcast, playerConnection, scope)
                    },
                )
            }
        }
    }
}

@Composable
private fun TopButtonsRow(
    sortType: SortType,
    isGridView: Boolean,
    onSortClick: () -> Unit,
    showSortMenu: Boolean,
    onSortMenuDismiss: () -> Unit,
    onSortTypeChange: (SortType) -> Unit,
    onToggleView: () -> Unit,
    edgePadding: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (edgePadding) Modifier.padding(horizontal = 16.dp) else Modifier)
            .height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Left: Sort split button
        Box {
            Row(
                modifier = Modifier
                    .height(40.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable(onClick = onSortClick),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = sortType.displayName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(start = 16.dp, end = 8.dp),
                )
                Box(
                    modifier = Modifier
                        .size(48.dp, 40.dp)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 20.dp, bottomEnd = 20.dp))
                        .clickable(onClick = onSortClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.KeyboardArrowDown,
                        contentDescription = "Sort",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            DropdownMenu(
                expanded = showSortMenu,
                onDismissRequest = onSortMenuDismiss,
            ) {
                SortType.entries.forEach { sort ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                sort.displayName,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        onClick = { onSortTypeChange(sort) },
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Right: View toggle connected button group
        Row(
            modifier = Modifier
                .height(40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            // List button
            Surface(
                onClick = { if (isGridView) onToggleView() },
                shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 8.dp, bottomEnd = 8.dp),
                color = if (!isGridView) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Box(
                    modifier = Modifier.size(width = 52.dp, height = 40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.List,
                        contentDescription = "List",
                        tint = if (!isGridView) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            // Grid button
            Surface(
                onClick = { if (!isGridView) onToggleView() },
                shape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 20.dp, bottomEnd = 20.dp),
                color = if (isGridView) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Box(
                    modifier = Modifier.size(width = 52.dp, height = 40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.GridView,
                        contentDescription = "Grid",
                        tint = if (isGridView) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryMixView(
    autoPlaylists: List<AutoPlaylist>,
    libraryItems: List<YTItem>,
    isLoading: Boolean,
    isGridView: Boolean,
    sortType: SortType,
    filterChips: List<Chip>,
    selectedChip: Chip?,
    onFilterChange: (Chip?) -> Unit,
    onToggleView: () -> Unit,
    onSortClick: () -> Unit,
    showSortMenu: Boolean,
    onSortMenuDismiss: () -> Unit,
    onSortTypeChange: (SortType) -> Unit,
    onItemClick: (YTItem) -> Unit,
) {
    val filtered = libraryItems.filterNot { item ->
        item is PlaylistItem && (item.id.startsWith("LM:") || item.title.equals("Liked Music", ignoreCase = true) || item.title.equals("Episodes for Later", ignoreCase = true))
    }

    if (isGridView) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 140.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ChipsRow(
                    chips = filterChips,
                    currentValue = selectedChip,
                    onValueUpdate = onFilterChange,
                    contentPadding = PaddingValues(vertical = 10.dp),
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                TopButtonsRow(
                    sortType = sortType,
                    isGridView = isGridView,
                    onSortClick = onSortClick,
                    showSortMenu = showSortMenu,
                    onSortMenuDismiss = onSortMenuDismiss,
                    onSortTypeChange = onSortTypeChange,
                    onToggleView = onToggleView,
                    edgePadding = false,
                )
            }

            items(autoPlaylists) { playlist ->
                AutoPlaylistGridCard(playlist = playlist)
            }

            if (filtered.isEmpty() && !isLoading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState("Your library is empty")
                }
            } else {
                items(filtered) { item ->
                    YtGridItem(
                        item = item,
                        onClick = { onItemClick(item) },
                        modifier = Modifier.fillMaxWidth(),
                        fillWidth = true,
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(80.dp)) }
        }
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                ChipsRow(
                    chips = filterChips,
                    currentValue = selectedChip,
                    onValueUpdate = onFilterChange,
                )
            }

            item {
                TopButtonsRow(
                    sortType = sortType,
                    isGridView = isGridView,
                    onSortClick = onSortClick,
                    showSortMenu = showSortMenu,
                    onSortMenuDismiss = onSortMenuDismiss,
                    onSortTypeChange = onSortTypeChange,
                    onToggleView = onToggleView,
                )
            }

            items(autoPlaylists) { playlist ->
                AutoPlaylistListItem(playlist = playlist)
            }

            if (filtered.isEmpty() && !isLoading) {
                item { EmptyState("Your library is empty") }
            } else {
                items(filtered) { item ->
                    LibraryListItem(item = item, onClick = { onItemClick(item) })
                }
            }

            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

@Composable
private fun LibraryFilteredView(
    items: List<YTItem>,
    isLoading: Boolean,
    isGridView: Boolean,
    filterLabel: String,
    filterChips: List<Chip>,
    selectedChip: Chip?,
    sortType: SortType,
    onFilterChange: (Chip?) -> Unit,
    onToggleView: () -> Unit,
    onSortClick: () -> Unit,
    showSortMenu: Boolean,
    onSortMenuDismiss: () -> Unit,
    onSortTypeChange: (SortType) -> Unit,
    onItemClick: (YTItem) -> Unit,
) {
    if (isGridView) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 140.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                ChipsRow(
                    chips = filterChips,
                    currentValue = selectedChip,
                    onValueUpdate = onFilterChange,
                    contentPadding = PaddingValues(vertical = 10.dp),
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                TopButtonsRow(
                    sortType = sortType,
                    isGridView = isGridView,
                    onSortClick = onSortClick,
                    showSortMenu = showSortMenu,
                    onSortMenuDismiss = onSortMenuDismiss,
                    onSortTypeChange = onSortTypeChange,
                    onToggleView = onToggleView,
                    edgePadding = false,
                )
            }

            if (items.isEmpty() && !isLoading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    EmptyState("Nothing here yet")
                }
            } else {
                items(items) { item ->
                    YtGridItem(
                        item = item,
                        onClick = { onItemClick(item) },
                        modifier = Modifier.fillMaxWidth(),
                        fillWidth = true,
                        subtitleOverride = if (item is ArtistItem) "" else null,
                    )
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(80.dp)) }
        }
    } else {
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            item {
                ChipsRow(
                    chips = filterChips,
                    currentValue = selectedChip,
                    onValueUpdate = onFilterChange,
                )
            }

            item {
                TopButtonsRow(
                    sortType = sortType,
                    isGridView = isGridView,
                    onSortClick = onSortClick,
                    showSortMenu = showSortMenu,
                    onSortMenuDismiss = onSortMenuDismiss,
                    onSortTypeChange = onSortTypeChange,
                    onToggleView = onToggleView,
                )
            }

            if (filterLabel == "Artists") {
                if (items.isNotEmpty()) {
                    item {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            contentPadding = PaddingValues(horizontal = 16.dp),
                        ) {
                            items(items) { item ->
                                YtGridItem(
                                    item = item,
                                    onClick = { onItemClick(item) },
                                    imageSize = 120.dp,
                                    subtitleOverride = "",
                                )
                            }
                        }
                    }
                }
            } else {
                items(items) { item ->
                    LibraryListItem(item = item, onClick = { onItemClick(item) })
                }
            }

            if (items.isEmpty() && !isLoading) {
                item { EmptyState("Nothing here yet") }
            }

            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

@Composable
private fun AutoPlaylistGridCard(playlist: AutoPlaylist) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { },
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = playlist.icon,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = playlist.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Text(
            text = playlist.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AutoPlaylistListItem(playlist: AutoPlaylist) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = playlist.icon,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = playlist.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LibraryListItem(
    item: YTItem,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (item.thumbnail != null) {
             AsyncImage(
                 url = item.thumbnail,
                 contentDescription = null,
                 modifier = Modifier
                     .size(48.dp)
                     .clip(RoundedCornerShape(4.dp)),
                 contentScale = ContentScale.Crop,
             )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = when (item) {
                is SongItem -> item.artists.joinToString { it.name }
                is ArtistItem -> "Artist"
                else -> ""
            }
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EmptyState(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
