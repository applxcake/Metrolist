/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui

import android.content.res.Configuration
import com.metrolist.shared.ui.icons.MetrolistIcons
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.LocalIsTv
import com.metrolist.android.R
import com.metrolist.android.constants.NavigationBarHeight
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.components.ChipsRow
import com.metrolist.android.ui.tv.RequestTvFocus
import com.metrolist.android.ui.components.YtGridItem
import com.metrolist.android.ui.components.handleItemClick
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.HiddenLibraryPlaylists
import com.metrolist.shared.settings.Settings
import com.metrolist.android.viewmodels.LibraryViewModel
import org.koin.androidx.compose.koinViewModel

private data class AutoPlaylist(
    val type: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
)

private val autoPlaylists = listOf(
    AutoPlaylist("liked", "Liked", "Favorite songs", MetrolistIcons.Rounded.FavoriteBorder),
    AutoPlaylist("downloaded", "Downloaded", "Offline songs", MetrolistIcons.Outlined.Download),
    AutoPlaylist("device", "Device files", "Music on this device", MetrolistIcons.Outlined.LibraryMusic),
    AutoPlaylist("top50", "My top 100", "Your top songs", MetrolistIcons.AutoMirrored.Outlined.TrendingUp),
    AutoPlaylist("cached", "Cached", "Cached songs", MetrolistIcons.Outlined.Cached),
    AutoPlaylist("uploaded", "Uploaded", "Your uploaded songs", MetrolistIcons.Outlined.CloudUpload),
)

@Composable
private fun Modifier.focusedItemBorder(shape: Shape): Modifier {
    var isFocused by remember { mutableStateOf(false) }
    return onFocusChanged { isFocused = it.isFocused }
        .border(
            width = if (isFocused) 2.dp else 0.dp,
            color = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
            shape = shape,
        )
}

private val libraryFilterChips = listOf(
    Chip("Playlists"),
    Chip("Songs"),
    Chip("Owned"),
    Chip("Artists"),
    Chip("Albums"),
    Chip("Local"),
)

private enum class SortType(val displayName: String) {
    RECENTLY_ADDED("Date added"),
    NAME("Name"),
    LAST_UPDATED("Updated"),
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryScreen(
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    onNavigateToAutoPlaylist: ((String) -> Unit)? = null,
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val playerConnection = LocalPlayerConnection.current
    val isTv = LocalIsTv.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsState()
    var selectedChip by remember { mutableStateOf<Chip?>(null) }
    var isGridView by remember { mutableStateOf(Settings.shared.libraryGridView) }
    var sortType by remember { mutableStateOf(SortType.RECENTLY_ADDED) }
    var hiddenPlaylistVersion by remember { mutableStateOf(0) }
    val hiddenPlaylistIds = remember(hiddenPlaylistVersion) { HiddenLibraryPlaylists.ids() }
    val libraryItems = remember(uiState.items, sortType) { uiState.items.sortedBy(sortType) }
    val visibleAutoPlaylists =
        autoPlaylists.filter { playlist ->
            when (playlist.type) {
                "liked" -> Settings.shared.showLikedPlaylist
                "downloaded" -> Settings.shared.showDownloadedPlaylist
                "device" -> Settings.shared.showLocalPlaylist
                "top50" -> Settings.shared.showTopPlaylist
                "cached" -> Settings.shared.showCachedPlaylist
                "uploaded" -> Settings.shared.showUploadedPlaylist
                else -> true
            }
        }

    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val bottomContentInset = if (isLandscape || miniPlayerInset > 0.dp) miniPlayerInset else NavigationBarHeight
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topAppBarHeight = 64.dp
    val topPadding = statusBarPadding + topAppBarHeight

    val libraryContent: @Composable () -> Unit = {
        val filteredItems = libraryItems.filteredFor(selectedChip?.title, hiddenPlaylistIds)

        LibraryMixView(
            autoPlaylists = visibleAutoPlaylists,
            libraryItems = filteredItems,
            isLoading = uiState.isLoading,
            isGridView = isGridView,
            sortType = sortType,
            filterChips = libraryFilterChips,
            selectedChip = selectedChip,
            topPadding = topPadding,
            isLandscape = isLandscape,
            hiddenPlaylistIds = hiddenPlaylistIds,
            onFilterChange = { selectedChip = it },
            onViewModeChange = { gridView ->
                isGridView = gridView
                Settings.shared.libraryGridView = gridView
            },
            onSortTypeChange = { sortType = it },
            onItemClick = { item ->
                handleItemClick(
                    item,
                    onNavigateToAlbum,
                    onNavigateToArtist,
                    onNavigateToPlaylist,
                    onNavigateToPodcast,
                    playerConnection,
                    scope
                )
            },
            onHidePlaylist = { playlist ->
                HiddenLibraryPlaylists.hide(playlist)
                hiddenPlaylistVersion++
            },
            onAutoPlaylistClick = onNavigateToAutoPlaylist,
            onRefresh = viewModel::refresh,
            showTvRefresh = isTv,
        )
    }

    if (isLandscape) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bottomContentInset),
        ) {
            libraryContent()
        }
    } else {
        val pullToRefreshState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = { viewModel.refresh() },
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullToRefreshState,
                    isRefreshing = uiState.isRefreshing,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = topPadding),
                )
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bottomContentInset),
        ) {
            libraryContent()
        }
    }
}

private fun List<YTItem>.filteredFor(filterLabel: String?, hiddenPlaylistIds: Set<String>): List<YTItem> =
    when (filterLabel) {
        "Songs" -> filterIsInstance<SongItem>()
        "Artists" -> filterIsInstance<ArtistItem>()
        "Playlists" -> filterIsInstance<PlaylistItem>()
            .filterNot { it.isHiddenLibraryPlaylist() }
            .filterNot { it.id in hiddenPlaylistIds }
        "Albums" -> filterIsInstance<com.metrolist.shared.model.AlbumItem>()
        "Owned" -> filterIsInstance<PlaylistItem>()
            .filter { it.id.startsWith("VL") || it.author.isNullOrBlank() }
            .filterNot { it.isHiddenLibraryPlaylist() }
            .filterNot { it.id in hiddenPlaylistIds }
        else -> this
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

private fun List<YTItem>.sortedBy(sortType: SortType): List<YTItem> =
    when (sortType) {
        SortType.RECENTLY_ADDED -> this
        SortType.NAME -> sortedBy { it.title.lowercase() }
        SortType.LAST_UPDATED -> asReversed()
    }

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun TopButtonsRow(
    sortType: SortType,
    isGridView: Boolean,
    onSortTypeChange: (SortType) -> Unit,
    onViewModeChange: (Boolean) -> Unit,
    edgePadding: Boolean = true,
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (edgePadding) Modifier.padding(horizontal = 16.dp) else Modifier)
            .heightIn(min = SplitButtonDefaults.MediumContainerHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            SplitButtonLayout(
                leadingButton = {
                    SplitButtonDefaults.TonalLeadingButton(
                        onClick = { onSortTypeChange(sortType.next()) },
                    ) {
                        Text(sortType.displayName, maxLines = 1)
                    }
                },
                trailingButton = {
                    SplitButtonDefaults.TonalTrailingButton(
                        checked = sortMenuExpanded,
                        onCheckedChange = { sortMenuExpanded = it },
                    ) {
                        val rotation by animateFloatAsState(
                            targetValue = if (sortMenuExpanded) 180f else 0f,
                            label = "Sort menu icon rotation",
                        )
                        Icon(
                            imageVector = MetrolistIcons.Outlined.KeyboardArrowDown,
                            contentDescription = "Sort options",
                            modifier = Modifier
                                .size(SplitButtonDefaults.TrailingIconSize)
                                .graphicsLayer { rotationZ = rotation },
                        )
                    }
                },
            )

            DropdownMenu(
                expanded = sortMenuExpanded,
                onDismissRequest = { sortMenuExpanded = false },
            ) {
                SortType.entries.forEach { sort ->
                    DropdownMenuItem(
                        text = { Text(sort.displayName) },
                        onClick = {
                            onSortTypeChange(sort)
                            sortMenuExpanded = false
                        },
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))

        ButtonGroup(
            overflowIndicator = { menuState ->
                ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
            },
            expandedRatio = 1f,
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            listOf(false, true).forEachIndexed { index, gridView ->
                val label = if (gridView) "Grid" else "List"
                val icon = if (gridView) MetrolistIcons.Default.GridView else MetrolistIcons.AutoMirrored.Outlined.List
                customItem(
                    buttonGroupContent = {
                        ToggleButton(
                            checked = isGridView == gridView,
                            onCheckedChange = { onViewModeChange(gridView) },
                            shapes = when (index) {
                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                else -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            },
                            contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
                            modifier = Modifier.semantics { role = Role.RadioButton },
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    menuContent = {
                        DropdownMenuItem(
                            leadingIcon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                )
                            },
                            text = { Text(label) },
                            onClick = { onViewModeChange(gridView) },
                        )
                    },
                )
            }
        }
    }
}

private fun SortType.next(): SortType =
    when (this) {
        SortType.RECENTLY_ADDED -> SortType.NAME
        SortType.NAME -> SortType.LAST_UPDATED
        SortType.LAST_UPDATED -> SortType.RECENTLY_ADDED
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
    topPadding: androidx.compose.ui.unit.Dp,
    isLandscape: Boolean,
    hiddenPlaylistIds: Set<String>,
    onFilterChange: (Chip?) -> Unit,
    onViewModeChange: (Boolean) -> Unit,
    onSortTypeChange: (SortType) -> Unit,
    onItemClick: (YTItem) -> Unit,
    onHidePlaylist: (PlaylistItem) -> Unit,
    onAutoPlaylistClick: ((String) -> Unit)? = null,
    onRefresh: () -> Unit,
    showTvRefresh: Boolean,
) {
    val filtered = libraryItems.filterNot { item ->
        item is PlaylistItem && (item.isHiddenLibraryPlaylist() || item.id in hiddenPlaylistIds)
    }
    val initialFocusRequester = remember { FocusRequester() }
    RequestTvFocus(initialFocusRequester, autoPlaylists.isNotEmpty(), filtered.isNotEmpty(), isGridView)

    LazyVerticalGrid(
        columns = if (isLandscape) GridCells.Adaptive(168.dp) else GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize().focusGroup().focusRestorer(),
        contentPadding = PaddingValues(top = topPadding, start = 16.dp, end = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(if (isGridView) 16.dp else 0.dp),
    ) {
        if (showTvRefresh) {
            item(key = "tv_refresh", span = { GridItemSpan(maxLineSpan) }) {
                androidx.compose.material3.Button(
                    onClick = onRefresh,
                    enabled = !isLoading,
                    modifier = Modifier.focusRequester(initialFocusRequester),
                ) {
                    Text(if (isLoading) "Refreshing" else "Refresh library")
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            LibraryHeader(
                filterChips = filterChips,
                selectedChip = selectedChip,
                sortType = sortType,
                isGridView = isGridView,
                onFilterChange = onFilterChange,
                onSortTypeChange = onSortTypeChange,
                onViewModeChange = onViewModeChange,
                edgePadding = false,
            )
        }

        items(
            count = autoPlaylists.size,
            key = { index -> "auto_${autoPlaylists[index].type}" },
            span = { GridItemSpan(if (isGridView) 1 else maxLineSpan) },
        ) { index ->
            val playlist = autoPlaylists[index]
            LibraryAutoPlaylistItem(
                playlist = playlist,
                isGridView = isGridView,
                onClick = { onAutoPlaylistClick?.invoke(playlist.type) },
                modifier = if (!showTvRefresh && index == 0) Modifier.focusRequester(initialFocusRequester) else Modifier,
            )
        }

        if (filtered.isEmpty() && !isLoading) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                EmptyState("Your library is empty")
            }
        } else {
            items(
                count = filtered.size,
                key = { index -> "library_${filtered[index].id}_${filtered[index].title}" },
                span = { GridItemSpan(if (isGridView) 1 else maxLineSpan) },
            ) { index ->
                val item = filtered[index]
                LibraryItem(
                    item = item,
                    isGridView = isGridView,
                    onClick = { onItemClick(item) },
                    onHidePlaylist = onHidePlaylist,
                    modifier = if (!showTvRefresh && autoPlaylists.isEmpty() && index == 0) Modifier.focusRequester(initialFocusRequester) else Modifier,
                )
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(80.dp)) }
    }
}

@Composable
private fun LibraryAutoPlaylistItem(
    playlist: AutoPlaylist,
    isGridView: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = isGridView,
        transitionSpec = { (fadeIn() togetherWith fadeOut()).using(SizeTransform(clip = false)) },
        label = "Library auto playlist item transition",
    ) { gridView ->
        if (gridView) {
            AutoPlaylistGridCard(playlist = playlist, onClick = onClick, modifier = modifier)
        } else {
            AutoPlaylistListItem(playlist = playlist, onClick = onClick, modifier = modifier)
        }
    }
}

@Composable
private fun LibraryItem(
    item: YTItem,
    isGridView: Boolean,
    onClick: () -> Unit,
    onHidePlaylist: (PlaylistItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedContent(
        targetState = isGridView,
        transitionSpec = { (fadeIn() togetherWith fadeOut()).using(SizeTransform(clip = false)) },
        label = "Library item transition",
    ) { gridView ->
        if (gridView) {
            Box(modifier = Modifier.fillMaxWidth()) {
                YtGridItem(
                    item = item,
                    onClick = onClick,
                    modifier = modifier.fillMaxWidth(),
                    imageSize = 120.dp,
                    imageShape = RoundedCornerShape(12.dp),
                    fillWidth = false,
                )
                if (item is PlaylistItem) {
                    PlaylistHideMenu(
                        onHide = { onHidePlaylist(item) },
                        modifier = Modifier.align(Alignment.TopEnd),
                    )
                }
            }
        } else {
            LibraryListItem(item = item, onClick = onClick, onHidePlaylist = onHidePlaylist, modifier = modifier)
        }
    }
}

@Composable
private fun LibraryHeader(
    filterChips: List<Chip>,
    selectedChip: Chip?,
    sortType: SortType,
    isGridView: Boolean,
    onFilterChange: (Chip?) -> Unit,
    onSortTypeChange: (SortType) -> Unit,
    onViewModeChange: (Boolean) -> Unit,
    edgePadding: Boolean = true,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ChipsRow(
            chips = filterChips,
            currentValue = selectedChip,
            onValueUpdate = onFilterChange,
            contentPadding = if (edgePadding) {
                PaddingValues(horizontal = 16.dp, vertical = 8.dp)
            } else {
                PaddingValues(vertical = 8.dp)
            },
        )

        TopButtonsRow(
            sortType = sortType,
            isGridView = isGridView,
            onSortTypeChange = onSortTypeChange,
            onViewModeChange = onViewModeChange,
            edgePadding = edgePadding,
        )
    }
}

@Composable
private fun AutoPlaylistGridCard(playlist: AutoPlaylist, onClick: () -> Unit = {}, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .focusedItemBorder(shape)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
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
private fun AutoPlaylistListItem(playlist: AutoPlaylist, onClick: () -> Unit = {}, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .focusedItemBorder(shape)
            .clickable(onClick = onClick)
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
    onHidePlaylist: (PlaylistItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .focusedItemBorder(shape)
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

        if (item is PlaylistItem) {
            PlaylistHideMenu(onHide = { onHidePlaylist(item) })
        }
    }
}

@Composable
private fun PlaylistHideMenu(
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(MetrolistIcons.Default.MoreVert, contentDescription = "More options")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                leadingIcon = { Icon(MetrolistIcons.Filled.VisibilityOff, contentDescription = null) },
                text = { Text(stringResource(R.string.hide_from_library)) },
                onClick = {
                    expanded = false
                    onHide()
                },
            )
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
