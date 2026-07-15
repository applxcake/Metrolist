package com.metrolist.shared.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons

enum class LibraryFilter(val label: String) {
    PLAYLISTS("Playlists"),
    OWNED("Owned"),
    ARTISTS("Artists"),
    ALBUMS("Albums"),
    PODCASTS("Podcasts"),
}

enum class LibrarySortType(val label: String) {
    RECENTLY_ADDED("Date added"),
    NAME("Name"),
    LAST_UPDATED("Updated"),
}

data class LibraryAutoPlaylist(
    val type: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
)

@Composable
fun LibraryContent(
    items: List<YTItem>,
    autoPlaylists: List<LibraryAutoPlaylist>,
    hiddenPlaylistIds: Set<String>,
    isLoading: Boolean,
    isGridView: Boolean,
    selectedFilter: LibraryFilter?,
    sortType: LibrarySortType,
    topPadding: Dp,
    compactGrid: Boolean,
    onFilterChange: (LibraryFilter?) -> Unit,
    onGridViewChange: (Boolean) -> Unit,
    onSortTypeChange: (LibrarySortType) -> Unit,
    onItemClick: (YTItem) -> Unit,
    onAutoPlaylistClick: (String) -> Unit,
    onHidePlaylist: (PlaylistItem) -> Unit,
    onRenamePlaylist: (PlaylistItem) -> Unit,
    onDeletePlaylist: (PlaylistItem) -> Unit,
    onCreatePlaylist: (() -> Unit)?,
    bottomPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val visibleItems = remember(items, selectedFilter, hiddenPlaylistIds, sortType) {
        items
            .filterNot { it is SongItem || it is EpisodeItem }
            .filterForLibrary(selectedFilter, hiddenPlaylistIds)
            .let { filtered ->
                when (sortType) {
                    LibrarySortType.RECENTLY_ADDED -> filtered
                    LibrarySortType.NAME -> filtered.sortedBy { it.title.lowercase() }
                    LibrarySortType.LAST_UPDATED -> filtered.asReversed()
                }
            }
    }
    val visibleAutoPlaylists = autoPlaylists

    Box(modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = if (compactGrid) GridCells.Fixed(3) else GridCells.Adaptive(168.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                top = topPadding,
                start = 16.dp,
                end = 16.dp,
                bottom = bottomPadding + 96.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(if (isGridView) 16.dp else 0.dp),
        ) {
            item(key = "library_header", span = { GridItemSpan(maxLineSpan) }) {
                LibraryHeader(
                    selectedFilter = selectedFilter,
                    isGridView = isGridView,
                    sortType = sortType,
                    onFilterChange = onFilterChange,
                    onGridViewChange = onGridViewChange,
                    onSortTypeChange = onSortTypeChange,
                )
            }
            items(
                count = visibleAutoPlaylists.size,
                key = { "auto_${visibleAutoPlaylists[it].type}" },
                span = { GridItemSpan(if (isGridView) 1 else maxLineSpan) },
            ) { index ->
                val playlist = visibleAutoPlaylists[index]
                AutoPlaylistItem(playlist, isGridView) { onAutoPlaylistClick(playlist.type) }
            }
            if (visibleItems.isEmpty()) {
                item(key = "library_empty", span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        if (!isLoading) Text("Your library is empty", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(
                    count = visibleItems.size,
                    key = { index -> "${visibleItems[index]::class.simpleName}_${visibleItems[index].id}_$index" },
                    span = { GridItemSpan(if (isGridView) 1 else maxLineSpan) },
                ) { index ->
                    val item = visibleItems[index]
                    LibraryItem(
                        item = item,
                        isGridView = isGridView,
                        onClick = { onItemClick(item) },
                        onHidePlaylist = onHidePlaylist,
                        onRenamePlaylist = onRenamePlaylist,
                        onDeletePlaylist = onDeletePlaylist,
                    )
                }
            }
        }

        onCreatePlaylist?.let { create ->
            ExtendedFloatingActionButton(
                onClick = create,
                icon = { Icon(MetrolistIcons.Default.Add, contentDescription = null) },
                text = { Text("New playlist") },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 16.dp, bottom = bottomPadding + 16.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryHeader(
    selectedFilter: LibraryFilter?,
    isGridView: Boolean,
    sortType: LibrarySortType,
    onFilterChange: (LibraryFilter?) -> Unit,
    onGridViewChange: (Boolean) -> Unit,
    onSortTypeChange: (LibrarySortType) -> Unit,
) {
    var sortExpanded by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LazyRow(
            modifier = Modifier.fillMaxWidth().height(56.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 8.dp),
        ) {
            items(LibraryFilter.entries) { filter ->
                val selected = selectedFilter == filter
                val backgroundColor by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    tween(200),
                )
                val contentColor by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                    tween(200),
                )
                Surface(
                    onClick = { onFilterChange(filter.takeUnless { selected }) },
                    shape = RoundedCornerShape(50.dp),
                    color = backgroundColor,
                    modifier = Modifier.height(36.dp),
                ) {
                    Box(Modifier.padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                        Text(filter.label, style = MaterialTheme.typography.labelLarge, color = contentColor)
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().heightIn(min = SplitButtonDefaults.MediumContainerHeight),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                SplitButtonLayout(
                    leadingButton = {
                        SplitButtonDefaults.TonalLeadingButton(onClick = { onSortTypeChange(sortType.next()) }) {
                            Text(sortType.label, maxLines = 1)
                        }
                    },
                    trailingButton = {
                        SplitButtonDefaults.TonalTrailingButton(
                            checked = sortExpanded,
                            onCheckedChange = { sortExpanded = it },
                        ) {
                            val rotation by animateFloatAsState(if (sortExpanded) 180f else 0f)
                            Icon(
                                MetrolistIcons.Outlined.KeyboardArrowDown,
                                contentDescription = "Sort options",
                                modifier = Modifier.size(SplitButtonDefaults.TrailingIconSize).graphicsLayer { rotationZ = rotation },
                            )
                        }
                    }
                )
                DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                    LibrarySortType.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = { onSortTypeChange(option); sortExpanded = false },
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            ButtonGroup(
                overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
                expandedRatio = 1f,
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            ) {
                listOf(false, true).forEachIndexed { index, grid ->
                    val icon = if (grid) MetrolistIcons.Default.GridView else MetrolistIcons.AutoMirrored.Outlined.List
                    val label = if (grid) "Grid" else "List"
                    customItem(
                        buttonGroupContent = {
                            ToggleButton(
                                checked = isGridView == grid,
                                onCheckedChange = { onGridViewChange(grid) },
                                shapes = if (index == 0) ButtonGroupDefaults.connectedLeadingButtonShapes() else ButtonGroupDefaults.connectedTrailingButtonShapes(),
                                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                            ) {
                                Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp))
                            }
                        },
                        menuContent = {
                            DropdownMenuItem(
                                leadingIcon = { Icon(icon, contentDescription = null) },
                                text = { Text(label) },
                                onClick = { onGridViewChange(grid) },
                            )
                        },
                    )
                }
            }
        }
    }
}

private fun LibrarySortType.next(): LibrarySortType = when (this) {
    LibrarySortType.RECENTLY_ADDED -> LibrarySortType.NAME
    LibrarySortType.NAME -> LibrarySortType.LAST_UPDATED
    LibrarySortType.LAST_UPDATED -> LibrarySortType.RECENTLY_ADDED
}

@Composable
private fun AutoPlaylistItem(playlist: LibraryAutoPlaylist, isGridView: Boolean, onClick: () -> Unit) {
    AnimatedContent(
        targetState = isGridView,
        transitionSpec = { (fadeIn() togetherWith fadeOut()).using(SizeTransform(clip = false)) },
        label = "Library auto playlist layout",
    ) { grid ->
        if (grid) {
            GridCard(playlist.title, playlist.subtitle, null, playlist.icon, onClick)
        } else {
            ListCard(playlist.title, playlist.subtitle, null, playlist.icon, onClick)
        }
    }
}

@Composable
private fun LibraryItem(
    item: YTItem,
    isGridView: Boolean,
    onClick: () -> Unit,
    onHidePlaylist: (PlaylistItem) -> Unit,
    onRenamePlaylist: (PlaylistItem) -> Unit,
    onDeletePlaylist: (PlaylistItem) -> Unit,
) {
    val subtitle = when (item) {
        is SongItem -> item.artists.joinToString { it.name }
        is AlbumItem -> item.artists.joinToString { it.name }
        is ArtistItem -> "Artist"
        is PlaylistItem -> item.author.orEmpty()
        is PodcastItem -> item.author.orEmpty()
        is EpisodeItem -> item.author?.name.orEmpty()
        else -> ""
    }
    Box(Modifier.fillMaxWidth()) {
        AnimatedContent(
            targetState = isGridView,
            transitionSpec = { (fadeIn() togetherWith fadeOut()).using(SizeTransform(clip = false)) },
            label = "Library item layout",
        ) { grid ->
            if (grid) GridCard(item.title, subtitle, item.thumbnail, null, onClick)
            else ListCard(item.title, subtitle, item.thumbnail, null, onClick)
        }
        if (item is PlaylistItem) {
            PlaylistMenu(
                playlist = item,
                onHide = { onHidePlaylist(item) },
                onRename = { onRenamePlaylist(item) },
                onDelete = { onDeletePlaylist(item) },
                modifier = Modifier.align(if (isGridView) Alignment.TopEnd else Alignment.CenterEnd),
            )
        }
    }
}

@Composable
private fun GridCard(title: String, subtitle: String, thumbnail: String?, icon: ImageVector?, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Artwork(thumbnail, icon, Modifier.size(120.dp).aspectRatio(1f), 56.dp)
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        if (subtitle.isNotEmpty()) Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun ListCard(title: String, subtitle: String, thumbnail: String?, icon: ImageVector?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (thumbnail != null || icon != null) Artwork(thumbnail, icon, Modifier.size(48.dp), 24.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(end = 40.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotEmpty()) Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun Artwork(thumbnail: String?, icon: ImageVector?, modifier: Modifier, iconSize: Dp) {
    val shape = RoundedCornerShape(12.dp)
    Box(modifier.clip(shape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
        if (thumbnail != null) {
            AsyncImage(thumbnail, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

@Composable
private fun PlaylistMenu(
    playlist: PlaylistItem,
    onHide: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(MetrolistIcons.Default.MoreVert, contentDescription = "More options")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            if (playlist.isEditable) {
                DropdownMenuItem(text = { Text("Rename") }, onClick = { expanded = false; onRename() })
                DropdownMenuItem(text = { Text("Delete") }, onClick = { expanded = false; onDelete() })
            }
            DropdownMenuItem(text = { Text("Hide from library") }, onClick = { expanded = false; onHide() })
        }
    }
}

private fun List<YTItem>.filterForLibrary(filter: LibraryFilter?, hiddenPlaylistIds: Set<String>): List<YTItem> =
    filter { item -> item !is PlaylistItem || (!item.isSystemPlaylist() && item.id !in hiddenPlaylistIds) }
        .let { visible ->
            when (filter) {
                LibraryFilter.PLAYLISTS -> visible.filterIsInstance<PlaylistItem>()
                LibraryFilter.OWNED -> visible.filterIsInstance<PlaylistItem>().filter { it.id.startsWith("VL") || it.author.isNullOrBlank() || it.author == "You" }
                LibraryFilter.ARTISTS -> visible.filterIsInstance<ArtistItem>()
                LibraryFilter.ALBUMS -> visible.filterIsInstance<AlbumItem>()
                LibraryFilter.PODCASTS -> visible.filterIsInstance<PodcastItem>()
                null -> visible
            }
        }

private fun PlaylistItem.isSystemPlaylist(): Boolean =
    id.equals("LM", true) || id.equals("VLLM", true) || id.startsWith("LM:") ||
        id.equals("RDPN", true) || id.equals("VLRDPN", true) || id.equals("SE", true) ||
        id.equals("VLSE", true) || title.equals("Liked Music", true) ||
        title.equals("New Episodes", true) || title.equals("Episodes for Later", true)
