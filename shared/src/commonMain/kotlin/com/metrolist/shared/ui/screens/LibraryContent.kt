package com.metrolist.shared.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
import com.metrolist.shared.settings.HiddenLibraryItem
import com.metrolist.shared.settings.HiddenLibraryItemKey
import com.metrolist.shared.settings.HiddenLibraryItemType
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons

enum class LibraryFilter {
    PLAYLISTS,
    OWNED,
    ARTISTS,
    ALBUMS,
    PODCASTS,
}

enum class LibrarySortType {
    RECENTLY_ADDED,
    NAME,
    LAST_UPDATED,
}

data class LibraryContentText(
    val filterLabels: Map<LibraryFilter, String>,
    val sortLabels: Map<LibrarySortType, String>,
    val empty: String,
    val newPlaylist: String,
    val sortOptions: String,
    val grid: String,
    val list: String,
    val artist: String,
    val loading: String = "Loading",
)

data class LibraryAutoPlaylist(
    val type: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val badge: String? = null,
)

@Composable
fun LibraryContent(
    text: LibraryContentText,
    items: List<YTItem>,
    autoPlaylists: List<LibraryAutoPlaylist>,
    hiddenItemKeys: Set<HiddenLibraryItemKey>,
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
    itemContainer: @Composable (HiddenLibraryItem, YTItem?, () -> Unit, @Composable () -> Unit) -> Unit,
    onCreatePlaylist: (() -> Unit)?,
    bottomPadding: Dp = 0.dp,
    extraBottomPadding: Dp = 96.dp,
    modifier: Modifier = Modifier,
) {
    val visibleItems =
        remember(items, selectedFilter, hiddenItemKeys, sortType) {
            items
                .filterNot { it is SongItem || it is EpisodeItem }
                .filterForLibrary(selectedFilter, hiddenItemKeys)
                .let { filtered ->
                    when (sortType) {
                        LibrarySortType.RECENTLY_ADDED -> filtered
                        LibrarySortType.NAME -> filtered.sortedBy { it.title.lowercase() }
                        LibrarySortType.LAST_UPDATED -> filtered.asReversed()
                    }
                }
        }
    val visibleAutoPlaylists =
        remember(autoPlaylists, hiddenItemKeys) {
            autoPlaylists.filterNot { HiddenLibraryItemKey(HiddenLibraryItemType.AUTO, it.type) in hiddenItemKeys }
        }

    Box(modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(if (compactGrid) 120.dp else 168.dp),
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    top = topPadding,
                    start = 16.dp,
                    end = 16.dp,
                    bottom = bottomPadding + extraBottomPadding,
                ),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item(key = "library_header", span = { GridItemSpan(maxLineSpan) }) {
                LibraryHeader(
                    text = text,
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
                itemContainer(
                    HiddenLibraryItem(HiddenLibraryItemType.AUTO, playlist.type, playlist.title, subtitle = playlist.subtitle),
                    null,
                    { onAutoPlaylistClick(playlist.type) },
                ) {
                    AutoPlaylistItem(playlist, isGridView)
                }
            }
            if (visibleItems.isEmpty()) {
                item(key = "library_empty", span = { GridItemSpan(maxLineSpan) }) {
                    Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                        if (isLoading) {
                            Column(
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                ContainedLoadingIndicator()
                                Text(text.loading, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        } else {
                            Text(
                                text.empty,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                            )
                        }
                    }
                }
            } else {
                items(
                    count = visibleItems.size,
                    key = { index -> "${visibleItems[index]::class.simpleName}_${visibleItems[index].id}_$index" },
                    span = { GridItemSpan(if (isGridView) 1 else maxLineSpan) },
                ) { index ->
                    val item = visibleItems[index]
                    itemContainer(
                        HiddenLibraryItem.from(item),
                        item,
                        { onItemClick(item) },
                    ) {
                        LibraryItem(
                            text = text,
                            item = item,
                            isGridView = isGridView,
                        )
                    }
                }
            }
        }

        onCreatePlaylist?.let { create ->
            ExtendedFloatingActionButton(
                onClick = create,
                icon = { Icon(MetrolistIcons.Default.Add, contentDescription = null) },
                text = { Text(text.newPlaylist) },
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = bottomPadding + 16.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryHeader(
    text: LibraryContentText,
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
                FilterChip(
                    selected = selected,
                    onClick = { onFilterChange(filter.takeUnless { selected }) },
                    label = { Text(text.filterLabels.getValue(filter)) },
                )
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
                            Text(text.sortLabels.getValue(sortType), maxLines = 1)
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
                                contentDescription = text.sortOptions,
                                modifier = Modifier.size(SplitButtonDefaults.TrailingIconSize).graphicsLayer { rotationZ = rotation },
                            )
                        }
                    },
                )
                DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                    LibrarySortType.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(text.sortLabels.getValue(option)) },
                            onClick = {
                                onSortTypeChange(option)
                                sortExpanded = false
                            },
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
                    val label = if (grid) text.grid else text.list
                    customItem(
                        buttonGroupContent = {
                            ToggleButton(
                                checked = isGridView == grid,
                                onCheckedChange = { onGridViewChange(grid) },
                                shapes =
                                    if (index ==
                                        0
                                    ) {
                                        ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    } else {
                                        ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    },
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

private fun LibrarySortType.next(): LibrarySortType =
    when (this) {
        LibrarySortType.RECENTLY_ADDED -> LibrarySortType.NAME
        LibrarySortType.NAME -> LibrarySortType.LAST_UPDATED
        LibrarySortType.LAST_UPDATED -> LibrarySortType.RECENTLY_ADDED
    }

@Composable
private fun AutoPlaylistItem(
    playlist: LibraryAutoPlaylist,
    isGridView: Boolean,
) {
    AnimatedContent(
        targetState = isGridView,
        transitionSpec = { (fadeIn() togetherWith fadeOut()).using(SizeTransform(clip = false)) },
        label = "Library auto playlist layout",
    ) { grid ->
        if (grid) {
            Box(Modifier.fillMaxWidth()) {
                GridCard(playlist.title, playlist.subtitle, null, playlist.icon)
                playlist.badge?.let { AutoPlaylistBadge(it, Modifier.align(Alignment.TopEnd).padding(8.dp)) }
            }
        } else {
            Box(Modifier.fillMaxWidth()) {
                ListCard(playlist.title, playlist.subtitle, null, playlist.icon)
                playlist.badge?.let { AutoPlaylistBadge(it, Modifier.align(Alignment.CenterEnd).padding(end = 8.dp)) }
            }
        }
    }
}

@Composable
private fun AutoPlaylistBadge(
    label: String,
    modifier: Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp))
    }
}

@Composable
private fun LibraryItem(
    text: LibraryContentText,
    item: YTItem,
    isGridView: Boolean,
) {
    val subtitle =
        when (item) {
            is SongItem -> item.artists.joinToString { it.name }
            is AlbumItem -> item.artists.joinToString { it.name }
            is ArtistItem -> text.artist
            is PlaylistItem -> item.author.orEmpty()
            is PodcastItem -> item.author.orEmpty()
            is EpisodeItem -> item.author?.name.orEmpty()
            else -> ""
        }
    val isArtist = item is ArtistItem
    AnimatedContent(
        targetState = isGridView,
        transitionSpec = { (fadeIn() togetherWith fadeOut()).using(SizeTransform(clip = false)) },
        label = "Library item layout",
    ) { grid ->
        if (grid) {
            GridCard(item.title, subtitle, item.thumbnail, null, isArtist = isArtist)
        } else {
            ListCard(item.title, subtitle, item.thumbnail, null, isArtist = isArtist)
        }
    }
}

@Composable
private fun GridCard(
    title: String,
    subtitle: String,
    thumbnail: String?,
    icon: ImageVector?,
    isArtist: Boolean = false,
) {
    val artworkShape = if (isArtist) CircleShape else RoundedCornerShape(12.dp)
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (isArtist) Alignment.CenterHorizontally else Alignment.Start,
    ) {
        Artwork(thumbnail, icon, Modifier.fillMaxWidth().aspectRatio(1f), 56.dp, 12.dp, shape = artworkShape)
        Spacer(Modifier.height(6.dp))
        Text(
            title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (isArtist) TextAlign.Center else TextAlign.Start,
        )
        if (subtitle.isNotEmpty()) {
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (isArtist) TextAlign.Center else TextAlign.Start,
            )
        }
    }
}

@Composable
private fun ListCard(
    title: String,
    subtitle: String,
    thumbnail: String?,
    icon: ImageVector?,
    isArtist: Boolean = false,
) {
    val artworkShape = if (isArtist) CircleShape else RoundedCornerShape(4.dp)
    Row(
        Modifier.fillMaxWidth().height(48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(thumbnail, icon, Modifier.size(48.dp), 24.dp, 4.dp, shape = artworkShape)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(end = 40.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (subtitle.isNotEmpty()) {
                Text(
                    subtitle,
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
private fun Artwork(
    thumbnail: String?,
    icon: ImageVector?,
    modifier: Modifier,
    iconSize: Dp,
    cornerRadius: Dp,
    shape: Shape = RoundedCornerShape(cornerRadius),
) {
    Box(modifier.clip(shape).background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
        if (thumbnail != null) {
            AsyncImage(thumbnail, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(iconSize), tint = MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
}

private fun List<YTItem>.filterForLibrary(
    filter: LibraryFilter?,
    hiddenItemKeys: Set<HiddenLibraryItemKey>,
): List<YTItem> =
    filter { item -> (item !is PlaylistItem || !item.isSystemPlaylist()) && HiddenLibraryItem.from(item).key !in hiddenItemKeys }
        .let { visible ->
            when (filter) {
                LibraryFilter.PLAYLISTS -> {
                    visible.filterIsInstance<PlaylistItem>()
                }

                LibraryFilter.OWNED -> {
                    visible.filterIsInstance<PlaylistItem>().filter {
                        it.id.startsWith("VL") || it.author.isNullOrBlank() ||
                            it.author == "You"
                    }
                }

                LibraryFilter.ARTISTS -> {
                    visible.filterIsInstance<ArtistItem>()
                }

                LibraryFilter.ALBUMS -> {
                    visible.filterIsInstance<AlbumItem>()
                }

                LibraryFilter.PODCASTS -> {
                    visible.filterIsInstance<PodcastItem>()
                }

                null -> {
                    visible
                }
            }
        }

private fun PlaylistItem.isSystemPlaylist(): Boolean =
    id.equals("LM", true) || id.equals("VLLM", true) || id.startsWith("LM:") ||
        id.equals("RDPN", true) || id.equals("VLRDPN", true) || id.equals("SE", true) ||
        id.equals("VLSE", true) || title.equals("Liked Music", true) ||
        title.equals("New Episodes", true) || title.equals("Episodes for Later", true)
