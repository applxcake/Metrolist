@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentScope
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.SharedTransitionScope.SharedContentState
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateBounds
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LookaheadScope
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrolist.shared.constants.GridRowSpacing
import com.metrolist.shared.constants.GridScreenPadding
import com.metrolist.shared.constants.GridTileSpacing
import com.metrolist.shared.constants.currentGridCells
import com.metrolist.shared.constants.gridTileColumns
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.filter_downloaded
import com.metrolist.shared.generated.resources.library_load_failed
import com.metrolist.shared.generated.resources.playlist_direction_ascending
import com.metrolist.shared.generated.resources.playlist_direction_descending
import com.metrolist.shared.generated.resources.try_again
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.displayThumbnailUrl
import com.metrolist.shared.model.filterForLibrarySearch
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.model.isSystemPlaylist
import com.metrolist.shared.model.thumbnailAspectRatio
import com.metrolist.shared.settings.ArtistNameAliases
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.HiddenLibraryItem
import com.metrolist.shared.settings.HiddenLibraryItemKey
import com.metrolist.shared.settings.HiddenLibraryItemType
import com.metrolist.shared.settings.LibraryContentSort
import com.metrolist.shared.settings.LibraryFilterType
import com.metrolist.shared.settings.LibraryGridPinch
import com.metrolist.shared.settings.LibrarySorting
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.settings.displayTitle
import com.metrolist.shared.settings.orderLibraryItems
import com.metrolist.shared.settings.swapLibraryItems
import com.metrolist.shared.ui.components.ChipShelf
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.ExpandableSearchBar
import com.metrolist.shared.ui.components.GridCard
import com.metrolist.shared.ui.components.ListCard
import com.metrolist.shared.ui.components.albumPlayOverlay
import com.metrolist.shared.ui.components.libraryCover
import com.metrolist.shared.ui.components.menuAnchorSemantics
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.SongStatusIcons
import com.metrolist.shared.ui.menu.ExpressiveSelectionMenu
import com.metrolist.shared.ui.menu.trackPressPosition
import com.metrolist.shared.ui.navigation.LocalRootContentActive
import com.metrolist.shared.ui.navigation.LocalUseDesktopUi
import com.metrolist.shared.ui.player.staticConnectedLeadingButtonShapes
import com.metrolist.shared.ui.player.staticConnectedTrailingButtonShapes
import com.metrolist.shared.ui.utils.desktopArrowScroll
import com.metrolist.shared.viewmodels.LibraryPresentation
import com.metrolist.shared.viewmodels.LibraryPresentationInput
import kotlinx.coroutines.flow.distinctUntilChanged
import org.jetbrains.compose.resources.stringResource

enum class LibraryFilter {
    TRACKS,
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
    ARTIST,
    YEAR,
    SONG_COUNT,
    LENGTH,
    PLAYTIME,
    MANUAL,
}

data class LibraryContentText(
    val filterLabels: Map<LibraryFilter, String>,
    val sortLabels: Map<LibrarySortType, String>,
    val empty: String,
    val sortOptions: String,
    val grid: String,
    val list: String,
    val artist: String,
    val loading: String,
    val moveUp: String,
    val moveDown: String,
    val search: String,
    val searchPlaceholder: String,
    val searchNoResults: String,
)

data class LibraryAutoPlaylist(
    val type: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val badge: String? = null,
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun LibraryContent(
    text: LibraryContentText,
    items: List<YTItem>,
    autoPlaylists: List<LibraryAutoPlaylist>,
    hiddenItemKeys: Set<HiddenLibraryItemKey>,
    isLoading: Boolean,
    error: String? = null,
    onRetry: (() -> Unit)? = null,
    isGridView: Boolean,
    selectedFilter: LibraryFilter?,
    manualOrder: String,
    topPadding: Dp,
    compactGrid: Boolean,
    useGridItemSize: Boolean = true,
    onFilterChange: (LibraryFilter?) -> Unit,
    onGridViewChange: (Boolean) -> Unit,
    onManualOrderChange: (String) -> Unit,
    onItemClick: (YTItem) -> Unit,
    onAutoPlaylistClick: (String) -> Unit,
    itemContainer: @Composable (HiddenLibraryItem, YTItem?, () -> Unit, @Composable () -> Unit) -> Unit,
    sharedTransitionScope: SharedTransitionScope? = null,
    bottomPadding: Dp = 0.dp,
    extraBottomPadding: Dp = 96.dp,
    scrollState: LazyGridState,
    modifier: Modifier = Modifier,
    searchQuery: String = "",
    isSearchOpen: Boolean = false,
    onSearchQueryChange: ((String) -> Unit)? = null,
    onSearchToggle: () -> Unit = {},
    contentMatchedSongs: List<SongItem> = emptyList(),
    contentSearchHasMore: Boolean = false,
    onLoadMoreContentMatches: () -> Unit = {},
    onSearchDescendingChange: (Boolean) -> Unit = {},
    onPlayAlbum: ((AlbumItem) -> Unit)? = null,
    presentation: LibraryPresentation = remember { LibraryPresentation() },
) {
    val rootActive = LocalRootContentActive.current

    val sortingFilter = selectedFilter?.let { LibraryFilterType.valueOf(it.name) } ?: LibraryFilterType.ALL
    val sorting = Settings.shared.librarySorting(sortingFilter)
    val sortType = LibrarySortType.valueOf(sorting.sort.name)
    val sortDirection = sorting.direction
    val gridColumns = Settings.shared.libraryGridColumns
    val useDesktopUi = LocalUseDesktopUi.current
    val pinchColumns = if (useGridItemSize && !useDesktopUi) Settings.shared.libraryPinchColumns else 0
    val sizedGrid = isGridView && useGridItemSize && pinchColumns == 0
    val gridGap = if (isGridView) (14 - (if (pinchColumns > 0) pinchColumns else gridColumns) * 2).dp else 8.dp
    // Sized grids use the same cell size and spacing as the home carousels and the speed dial.
    val horizontalGap = if (sizedGrid) GridTileSpacing else gridGap
    val verticalGap = if (sizedGrid) GridRowSpacing else gridGap
    val contentFilterVersion by BlockedContent.version.collectAsStateWithLifecycle()
    val effectiveFilter = selectedFilter.takeUnless { it == LibraryFilter.PODCASTS && Settings.shared.hidePodcasts }
    val effectiveSortType = sortType.takeIf { it.isAvailableFor(effectiveFilter) } ?: LibrarySortType.RECENTLY_ADDED
    val orderableItems =
        remember(items, effectiveSortType) {
            if (effectiveSortType == LibrarySortType.MANUAL) {
                items.filterNot { it is EpisodeItem || (it is SongItem && it.isPodcast) }
            } else {
                emptyList()
            }
        }
    val presentationInput =
        LibraryPresentationInput(
            items,
            effectiveFilter,
            hiddenItemKeys,
            effectiveSortType,
            sortDirection,
            manualOrder,
            contentFilterVersion,
            searchQuery,
            contentMatchedSongs,
        )
    val preparedItems by produceState(presentation.cached(presentationInput), presentation, presentationInput, rootActive, isLoading) {
        if (!rootActive || (isLoading && items.isEmpty())) return@produceState

        value = presentation.prepare(presentationInput)
    }
    LaunchedEffect(effectiveSortType, sortDirection) {
        onSearchDescendingChange(effectiveSortType == LibrarySortType.NAME && sortDirection == SortDirection.DESCENDING)
    }
    LaunchedEffect(scrollState, preparedItems, contentMatchedSongs.size, contentSearchHasMore, rootActive, searchQuery, effectiveFilter) {
        val searchesSongs = effectiveFilter == null || effectiveFilter == LibraryFilter.TRACKS
        if (!rootActive || !searchesSongs || searchQuery.trim().length < 2 || !contentSearchHasMore ||
            preparedItems == null
        ) {
            return@LaunchedEffect
        }
        snapshotFlow {
            val layout = scrollState.layoutInfo
            (layout.visibleItemsInfo.lastOrNull()?.index ?: 0) >= layout.totalItemsCount - 12
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) onLoadMoreContentMatches()
        }
    }
    val visibleAutoPlaylists =
        remember(autoPlaylists, hiddenItemKeys, effectiveFilter, contentFilterVersion) {
            if (effectiveFilter in setOf(LibraryFilter.TRACKS, LibraryFilter.ARTISTS, LibraryFilter.ALBUMS, LibraryFilter.PODCASTS)) {
                emptyList()
            } else {
                autoPlaylists.filterNot {
                    (Settings.shared.hidePodcasts && it.type in setOf("podcasts", "SE")) ||
                        HiddenLibraryItemKey(HiddenLibraryItemType.AUTO, it.type) in hiddenItemKeys
                }
            }
        }
    val searchedAutoPlaylists =
        remember(visibleAutoPlaylists, searchQuery) {
            if (searchQuery.isBlank()) {
                visibleAutoPlaylists
            } else {
                val term = searchQuery.trim()
                visibleAutoPlaylists.filter { it.title.contains(term, ignoreCase = true) }
            }
        }

    val toggleSearch = {
        if (isSearchOpen) onSearchQueryChange?.invoke("")
        onSearchToggle()
    }
    Box(modifier.fillMaxSize()) {
        // A header-only first measure would clamp the restored scroll position before items arrive.
        val searchedItems = preparedItems
        if (searchedItems == null) {
            ContainedLoadingIndicator(Modifier.align(Alignment.Center))
            return@Box
        }
        LookaheadScope {
            // Lazy grids animate placement themselves; bounds animate size without chasing scroll.
            val boundsAnimation =
                Modifier.animateBounds(
                    lookaheadScope = this,
                    boundsTransform = { _, _ ->
                        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                    },
                )
            LazyVerticalGrid(
                columns =
                    if (!isGridView) {
                        GridCells.Fixed(1)
                    } else if (useGridItemSize) {
                        // A pinch picks 2-5 columns; otherwise the Small/Big setting decides.
                        pinchColumns.takeIf { it > 0 }?.let { GridCells.Fixed(it) } ?: currentGridCells()
                    } else if (compactGrid) {
                        GridCells.Fixed(gridColumns)
                    } else {
                        GridCells.Adaptive((360f / gridColumns).dp)
                    },
                state = scrollState,
                modifier =
                    Modifier
                        .fillMaxSize()
                        .desktopArrowScroll(scrollState)
                        .libraryGridPinch(isGridView && !useDesktopUi, useGridItemSize),
                contentPadding =
                    PaddingValues(
                        top = topPadding,
                        start = 16.dp,
                        end = 16.dp,
                        bottom = bottomPadding + extraBottomPadding,
                    ),
                horizontalArrangement = Arrangement.spacedBy(horizontalGap),
                verticalArrangement = Arrangement.spacedBy(verticalGap),
            ) {
                item(key = "library_header", contentType = "header", span = { GridItemSpan(maxLineSpan) }) {
                    LibraryHeader(
                        text = text,
                        selectedFilter = effectiveFilter,
                        isGridView = isGridView,
                        sortType = effectiveSortType,
                        isSearchOpen = isSearchOpen,
                        onSearchToggle = toggleSearch,
                        onFilterChange = onFilterChange,
                        onGridViewChange = onGridViewChange,
                    )
                }
                if (onSearchQueryChange != null) {
                    item(key = "library_search", span = { GridItemSpan(maxLineSpan) }) {
                        ExpandableSearchBar(
                            visible = isSearchOpen,
                            query = searchQuery,
                            onQueryChange = onSearchQueryChange,
                            onClose = toggleSearch,
                            placeholder = text.searchPlaceholder,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
                if (!isLoading && error != null && items.isEmpty()) {
                    item(key = "library_error", span = { GridItemSpan(maxLineSpan) }) {
                        Column(Modifier.fillMaxWidth().padding(24.dp)) {
                            Text(stringResource(Res.string.library_load_failed), color = MaterialTheme.colorScheme.error)
                            onRetry?.let { retry ->
                                TextButton(onClick = retry, shapes = ButtonDefaults.shapes()) {
                                    Text(stringResource(Res.string.try_again))
                                }
                            }
                        }
                    }
                }
                items(
                    count = searchedAutoPlaylists.size,
                    key = { "auto_${searchedAutoPlaylists[it].type}" },
                    contentType = { "auto_playlist" },
                    span = { GridItemSpan(if (isGridView) 1 else maxLineSpan) },
                ) { index ->
                    val playlist = searchedAutoPlaylists[index]
                    Box(
                        Modifier
                            .animateItem()
                            .then(boundsAnimation),
                    ) {
                        itemContainer(
                            HiddenLibraryItem(HiddenLibraryItemType.AUTO, playlist.type, playlist.title, subtitle = playlist.subtitle),
                            null,
                            { onAutoPlaylistClick(playlist.type) },
                        ) {
                            AutoPlaylistItem(playlist, isGridView, sharedTransitionScope)
                        }
                    }
                }
                if (searchedItems.isEmpty() && searchedAutoPlaylists.isEmpty() && error == null) {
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
                                    if (searchQuery.isNotBlank()) text.searchNoResults else text.empty,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                                )
                            }
                        }
                    }
                } else {
                    items(
                        count = searchedItems.size,
                        key = { index -> "${searchedItems[index]::class.simpleName}_${searchedItems[index].id}" },
                        contentType = { index -> searchedItems[index]::class },
                        span = { GridItemSpan(if (isGridView) 1 else maxLineSpan) },
                    ) { index ->
                        val item = searchedItems[index]
                        Box(
                            Modifier
                                .animateItem()
                                .then(boundsAnimation),
                        ) {
                            itemContainer(
                                HiddenLibraryItem.from(item),
                                item,
                                { onItemClick(item) },
                            ) {
                                LibraryItem(
                                    text = text,
                                    item = item,
                                    isGridView = isGridView,
                                    sharedTransitionScope = sharedTransitionScope,
                                    onAlbumPlay = (item as? AlbumItem)?.let { album -> onPlayAlbum?.let { play -> { play(album) } } },
                                    onMoveUp =
                                        if (sortType == LibrarySortType.MANUAL && searchQuery.isBlank() && index > 0) {
                                            {
                                                onManualOrderChange(
                                                    swapLibraryItems(
                                                        orderableItems,
                                                        manualOrder,
                                                        HiddenLibraryItem.from(item).key,
                                                        HiddenLibraryItem.from(searchedItems[index - 1]).key,
                                                    ),
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                    onMoveDown =
                                        if (sortType == LibrarySortType.MANUAL &&
                                            searchQuery.isBlank() &&
                                            index < searchedItems.lastIndex
                                        ) {
                                            {
                                                onManualOrderChange(
                                                    swapLibraryItems(
                                                        orderableItems,
                                                        manualOrder,
                                                        HiddenLibraryItem.from(item).key,
                                                        HiddenLibraryItem.from(searchedItems[index + 1]).key,
                                                    ),
                                                )
                                            }
                                        } else {
                                            null
                                        },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun Modifier.libraryGridPinch(
    enabled: Boolean,
    useGridItemSize: Boolean,
): Modifier =
    pointerInput(enabled, useGridItemSize) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            var pinch: LibraryGridPinch? = null
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } >= 2) {
                    pinch =
                        pinch ?: LibraryGridPinch(
                            if (useGridItemSize) {
                                // Start from what is on screen: the earlier pinch result, else the Small/Big column count.
                                Settings.shared.libraryPinchColumns.takeIf { it > 0 }
                                    ?: gridTileColumns(size.width.toDp() - GridScreenPadding * 2, Settings.shared.gridItemSize)
                            } else {
                                Settings.shared.libraryGridColumns
                            },
                        )
                    val previousColumns = pinch.columns
                    val columns = pinch.zoomBy(event.calculateZoom())
                    // A second finger alone must not replace the adaptive layout with fixed columns.
                    if (columns != previousColumns && useGridItemSize) {
                        Settings.shared.libraryPinchColumns = columns
                    } else if (columns != previousColumns) {
                        Settings.shared.libraryGridColumns = columns
                    }
                }
                // Keep ownership until both fingers lift, including the final up, to cancel tile clicks.
                if (pinch != null) event.changes.forEach { it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun LibraryHeader(
    text: LibraryContentText,
    selectedFilter: LibraryFilter?,
    isGridView: Boolean,
    sortType: LibrarySortType,
    isSearchOpen: Boolean,
    onSearchToggle: () -> Unit,
    onFilterChange: (LibraryFilter?) -> Unit,
    onGridViewChange: (Boolean) -> Unit,
) {
    var sortExpanded by remember { mutableStateOf(false) }
    var sortMenuOffset by remember { mutableStateOf(IntOffset.Zero) }
    val sortingFilter = selectedFilter?.let { LibraryFilterType.valueOf(it.name) } ?: LibraryFilterType.ALL
    val sorting = Settings.shared.librarySorting(sortingFilter)
    val ascending = sorting.direction == SortDirection.ASCENDING
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ChipShelf(
            options = LibraryFilter.entries.filterNot { it == LibraryFilter.PODCASTS && Settings.shared.hidePodcasts },
            selectedOption = selectedFilter,
            onSelectionChange = onFilterChange,
            label = { text.filterLabels.getValue(it) },
            // Match Home screen ChipShelf top padding
            modifier = Modifier.padding(top = 1.dp),
            // LazyVerticalGrid already applies 16.dp of the 18.dp horizontal inset.
            contentPadding = PaddingValues(horizontal = 2.dp),
        )
        Row(
            // Fixed height: LazyVerticalGrid gives children infinite max height, and
            // expressive ButtonGroup/SplitButton can inflate under release optimizations.
            Modifier.fillMaxWidth().height(SplitButtonDefaults.MediumContainerHeight),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.trackPressPosition { sortMenuOffset = it.round() }) {
                SplitButtonLayout(
                    leadingButton = {
                        SplitButtonDefaults.TonalLeadingButton(
                            onClick = { sortExpanded = true },
                            modifier = Modifier.menuAnchorSemantics(sortExpanded),
                        ) {
                            Text(
                                text = text.sortLabels.getValue(sortType),
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    trailingButton = {
                        SplitButtonDefaults.TrailingButton(
                            colors = ButtonDefaults.filledTonalButtonColors(),
                            elevation = ButtonDefaults.filledTonalButtonElevation(),
                            onClick = {
                                Settings.shared.setLibrarySorting(
                                    sortingFilter,
                                    sorting.copy(direction = if (ascending) SortDirection.DESCENDING else SortDirection.ASCENDING),
                                )
                            },
                            enabled = sortType != LibrarySortType.MANUAL,
                            modifier =
                                Modifier.clip(
                                    RoundedCornerShape(
                                        topStart = 4.dp,
                                        bottomStart = 4.dp,
                                        topEnd = 24.dp,
                                        bottomEnd = 24.dp,
                                    ),
                                ),
                            shapes = SplitButtonDefaults.trailingButtonShapesFor(SplitButtonDefaults.MediumContainerHeight),
                        ) {
                            val rotation by animateFloatAsState(
                                if (ascending) {
                                    180f
                                } else {
                                    0f
                                },
                            )
                            Icon(
                                MetrolistIcons.Outlined.KeyboardArrowDown,
                                contentDescription =
                                    stringResource(
                                        if (ascending) {
                                            Res.string.playlist_direction_descending
                                        } else {
                                            Res.string.playlist_direction_ascending
                                        },
                                    ),
                                modifier = Modifier.size(SplitButtonDefaults.TrailingIconSize).graphicsLayer { rotationZ = rotation },
                            )
                        }
                    },
                )
                ExpressiveSelectionMenu(
                    expanded = sortExpanded,
                    onDismissRequest = { sortExpanded = false },
                    anchorOffset = sortMenuOffset,
                    options = LibrarySortType.entries.filter { it.isAvailableFor(selectedFilter) },
                    selectedOption = sortType,
                    optionLabel = { text.sortLabels.getValue(it) },
                    onOptionSelected = { option ->
                        Settings.shared.setLibrarySorting(
                            sortingFilter,
                            LibrarySorting(LibraryContentSort.valueOf(option.name), option.defaultDirection),
                        )
                    },
                )
            }
            FilledTonalIconButton(
                onClick = onSearchToggle,
                modifier = Modifier.size(40.dp),
                colors =
                    IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor =
                            if (isSearchOpen) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                        contentColor =
                            if (isSearchOpen) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                    ),
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    if (isSearchOpen) MetrolistIcons.Default.Close else MetrolistIcons.Default.Search,
                    contentDescription = text.search,
                )
            }
            Spacer(Modifier.weight(1f))
            ButtonGroup(
                overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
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
                                modifier = Modifier.size(48.dp),
                                shapes =
                                    if (index ==
                                        0
                                    ) {
                                        staticConnectedLeadingButtonShapes()
                                    } else {
                                        staticConnectedTrailingButtonShapes()
                                    },
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(icon, contentDescription = label, modifier = Modifier.size(20.dp))
                                }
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

private fun LibrarySortType.isAvailableFor(filter: LibraryFilter?): Boolean =
    when (this) {
        LibrarySortType.ARTIST, LibrarySortType.YEAR, LibrarySortType.LENGTH -> {
            filter == LibraryFilter.ALBUMS
        }

        LibrarySortType.SONG_COUNT -> {
            filter in
                setOf(LibraryFilter.ARTISTS, LibraryFilter.ALBUMS, LibraryFilter.PLAYLISTS, LibraryFilter.OWNED, null)
        }

        LibrarySortType.PLAYTIME -> {
            filter in
                setOf(LibraryFilter.ARTISTS, LibraryFilter.ALBUMS, LibraryFilter.PLAYLISTS, LibraryFilter.OWNED, null)
        }

        else -> {
            true
        }
    }

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun SharedTransitionScope?.sharedElementModifier(
    state: SharedContentState?,
    animatedVisibilityScope: AnimatedVisibilityScope?,
): Modifier =
    if (this != null && state != null && animatedVisibilityScope != null) {
        with(this) {
            Modifier.sharedElement(
                sharedContentState = state,
                animatedVisibilityScope = animatedVisibilityScope,
            )
        }
    } else {
        Modifier
    }

@Composable
private fun SharedTransitionScope?.rememberKey(key: String): SharedContentState? =
    this?.let { with(it) { rememberSharedContentState(key) } }

@Composable
private fun LibraryCardLayout(
    isGridView: Boolean,
    content: @Composable AnimatedContentScope?.(Boolean) -> Unit,
) {
    AnimatedContent(
        targetState = isGridView,
        transitionSpec = {
            (fadeIn() togetherWith fadeOut()).using(
                SizeTransform(clip = true, sizeAnimationSpec = {
                    _,
                    _,
                    ->
                    snap()
                }),
            )
        },
        label = "Library layout",
    ) { content(this, it) }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun AutoPlaylistItem(
    playlist: LibraryAutoPlaylist,
    isGridView: Boolean,
    sharedTransitionScope: SharedTransitionScope?,
) {
    val prefix = "library_auto_"
    val artworkState = sharedTransitionScope.rememberKey("${prefix}artwork_${playlist.type}")
    val iconState = sharedTransitionScope.rememberKey("${prefix}icon_${playlist.type}")

    LibraryCardLayout(
        isGridView = isGridView,
    ) { grid ->
        val titleState = sharedTransitionScope.rememberKey("${prefix}title_${playlist.type}")
        val subtitleState = sharedTransitionScope.rememberKey("${prefix}subtitle_${playlist.type}")
        val artworkModifier =
            sharedTransitionScope.sharedElementModifier(
                state = artworkState,
                animatedVisibilityScope = this@LibraryCardLayout,
            )
        val titleModifier =
            sharedTransitionScope.sharedElementModifier(
                state = titleState,
                animatedVisibilityScope = this@LibraryCardLayout,
            )
        val subtitleModifier =
            sharedTransitionScope.sharedElementModifier(
                state = subtitleState,
                animatedVisibilityScope = this@LibraryCardLayout,
            )
        val iconModifier =
            sharedTransitionScope.sharedElementModifier(
                state = iconState,
                animatedVisibilityScope = this@LibraryCardLayout,
            )

        if (grid) {
            Box(Modifier.fillMaxWidth()) {
                GridCard(
                    cover = libraryCover(playlist.type).takeIf { Settings.shared.collectionCovers[playlist.type] == null },
                    title = playlist.title,
                    subtitle = playlist.subtitle,
                    thumbnail = Settings.shared.collectionCovers[playlist.type],
                    icon = playlist.icon,
                    artworkModifier = artworkModifier,
                    titleModifier = titleModifier,
                    subtitleModifier = subtitleModifier,
                    iconModifier = iconModifier,
                )
                playlist.badge?.let { AutoPlaylistBadge(it, Modifier.align(Alignment.TopEnd).padding(8.dp)) }
            }
        } else {
            Box(Modifier.fillMaxWidth()) {
                ListCard(
                    cover = libraryCover(playlist.type).takeIf { Settings.shared.collectionCovers[playlist.type] == null },
                    title = playlist.title,
                    subtitle = playlist.subtitle,
                    thumbnail = Settings.shared.collectionCovers[playlist.type],
                    icon = playlist.icon,
                    artworkModifier = artworkModifier,
                    titleModifier = titleModifier,
                    subtitleModifier = subtitleModifier,
                    iconModifier = iconModifier,
                )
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
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun LibraryItem(
    text: LibraryContentText,
    item: YTItem,
    isGridView: Boolean,
    sharedTransitionScope: SharedTransitionScope?,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onAlbumPlay: (() -> Unit)? = null,
) {
    val subtitle =
        when (item) {
            is SongItem -> item.artists.joinToString { it.displayName }
            is AlbumItem -> item.artists.joinToString { it.displayName }
            is ArtistItem -> text.artist
            is PlaylistItem -> item.author?.let { ArtistNameAliases.resolve(null, it) }.orEmpty()
            is PodcastItem -> item.author?.let { ArtistNameAliases.resolve(null, it) }.orEmpty()
            is EpisodeItem -> item.author?.displayName.orEmpty()
            else -> ""
        }
    val isDownloaded = (item as? PlaylistItem)?.isDownloaded == true || (item as? AlbumItem)?.isDownloaded == true
    val artistId = (item as? ArtistItem)?.id
    val artworkState = sharedTransitionScope.rememberKey("library_artwork_${item.id}")

    LibraryCardLayout(
        isGridView = isGridView,
    ) { grid ->
        val titleState = sharedTransitionScope.rememberKey("library_title_${item.id}")
        val subtitleState = sharedTransitionScope.rememberKey("library_subtitle_${item.id}")
        val artworkModifier =
            sharedTransitionScope.sharedElementModifier(
                state = artworkState,
                animatedVisibilityScope = this@LibraryCardLayout,
            )
        val titleModifier =
            sharedTransitionScope.sharedElementModifier(
                state = titleState,
                animatedVisibilityScope = this@LibraryCardLayout,
            )
        val subtitleModifier =
            sharedTransitionScope.sharedElementModifier(
                state = subtitleState,
                animatedVisibilityScope = this@LibraryCardLayout,
            )

        val localArtwork =
            (item as? PlaylistItem)
                ?.takeIf { it.isLocal && it.customThumbnail.isNullOrBlank() }
                ?.artworkThumbnails
        if (grid) {
            Column {
                Box {
                    GridCard(
                        title = item.displayTitle,
                        subtitle = subtitle,
                        thumbnail = (item as? PlaylistItem)?.customThumbnail ?: item.displayThumbnailUrl,
                        localArtwork = localArtwork,
                        isPlaylistArtwork = item is PlaylistItem,
                        icon = null,
                        artistId = artistId,
                        artworkModifier = artworkModifier,
                        titleModifier = titleModifier,
                        subtitleModifier = subtitleModifier,
                        artworkOverlay = albumPlayOverlay(onAlbumPlay),
                        artworkAspectRatio = item.thumbnailAspectRatio,
                    )
                    if (isDownloaded) DownloadedCollectionIcon(Modifier.align(Alignment.TopEnd).padding(8.dp))
                }
                ManualOrderControls(text, onMoveUp, onMoveDown)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    ListCard(
                        title = item.displayTitle,
                        subtitle = subtitle,
                        thumbnail = (item as? PlaylistItem)?.customThumbnail ?: item.displayThumbnailUrl,
                        localArtwork = localArtwork,
                        isPlaylistArtwork = item is PlaylistItem,
                        icon = null,
                        artistId = artistId,
                        artworkModifier = artworkModifier,
                        titleModifier = titleModifier,
                        subtitleModifier = subtitleModifier,
                        artworkOverlay = albumPlayOverlay(onAlbumPlay),
                        artworkAspectRatio = item.thumbnailAspectRatio,
                    )
                }
                if (isDownloaded) DownloadedCollectionIcon(Modifier.padding(horizontal = 8.dp))
                ManualOrderControls(text, onMoveUp, onMoveDown)
            }
        }
    }
}

@Composable
private fun ManualOrderControls(
    text: LibraryContentText,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
) {
    if (onMoveUp == null && onMoveDown == null) return
    Row(horizontalArrangement = Arrangement.End) {
        IconButton(onClick = onMoveUp ?: {}, enabled = onMoveUp != null, shapes = IconButtonDefaults.shapes()) {
            Icon(MetrolistIcons.Outlined.KeyboardArrowUp, contentDescription = text.moveUp)
        }
        IconButton(onClick = onMoveDown ?: {}, enabled = onMoveDown != null, shapes = IconButtonDefaults.shapes()) {
            Icon(MetrolistIcons.Outlined.KeyboardArrowDown, contentDescription = text.moveDown)
        }
    }
}

internal fun List<YTItem>.filterForLibrary(
    filter: LibraryFilter?,
    hiddenItemKeys: Set<HiddenLibraryItemKey>,
): List<YTItem> =
    filter { item -> (item !is PlaylistItem || !item.isSystemPlaylist()) && HiddenLibraryItem.from(item).key !in hiddenItemKeys }
        .let { visible ->
            when (filter) {
                LibraryFilter.TRACKS -> {
                    visible.filterIsInstance<SongItem>().filterNot { it.isPodcast }
                }

                LibraryFilter.PLAYLISTS -> {
                    visible.filterIsInstance<PlaylistItem>()
                }

                LibraryFilter.OWNED -> {
                    visible.filterIsInstance<PlaylistItem>().filter { it.isEditable || it.isLocal }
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

internal fun sortLibraryItems(
    items: List<YTItem>,
    sort: LibrarySortType,
    manualOrder: String,
    direction: SortDirection = sort.defaultDirection,
): List<YTItem> =
    when (sort) {
        LibrarySortType.RECENTLY_ADDED -> {
            items.sortedByLibraryMetadata(direction, YTItem::libraryAddedAt)
        }

        LibrarySortType.NAME -> {
            items.sortedByLibraryMetadata(direction) { it.title.lowercase() }
        }

        LibrarySortType.LAST_UPDATED -> {
            items.sortedByLibraryMetadata(direction, YTItem::libraryUpdatedAt)
        }

        LibrarySortType.ARTIST -> {
            items.sortedByLibraryMetadata(direction) {
                (it as? AlbumItem)
                    ?.artists
                    ?.firstOrNull()
                    ?.name
                    ?.lowercase()
            }
        }

        LibrarySortType.YEAR -> {
            items.sortedByLibraryMetadata(direction) { (it as? AlbumItem)?.year?.toIntOrNull() }
        }

        LibrarySortType.SONG_COUNT -> {
            items.sortedByLibraryMetadata(direction, ::librarySongCount)
        }

        LibrarySortType.LENGTH -> {
            items.sortedByLibraryMetadata(direction) { (it as? AlbumItem)?.duration }
        }

        LibrarySortType.PLAYTIME -> {
            items.sortedByLibraryMetadata(direction, ::libraryPlaytime)
        }

        LibrarySortType.MANUAL -> {
            orderLibraryItems(items, manualOrder)
        }
    }

private fun <T : Comparable<T>> List<YTItem>.sortedByLibraryMetadata(
    direction: SortDirection,
    value: (YTItem) -> T?,
): List<YTItem> =
    sortedWith { first, second ->
        val left = value(first)
        val right = value(second)
        when {
            left == null && right == null -> 0
            left == null -> 1
            right == null -> -1
            direction == SortDirection.ASCENDING -> left.compareTo(right)
            else -> right.compareTo(left)
        }
    }

internal val LibrarySortType.defaultDirection: SortDirection
    get() =
        if (this in
            setOf(LibrarySortType.RECENTLY_ADDED, LibrarySortType.LAST_UPDATED)
        ) {
            SortDirection.DESCENDING
        } else {
            SortDirection.ASCENDING
        }

private fun librarySongCount(item: YTItem): Int? =
    when (item) {
        is ArtistItem -> item.songCount
        is AlbumItem -> item.songCount
        is PlaylistItem -> item.songCount?.toIntOrNull()
        else -> null
    }

private fun libraryPlaytime(item: YTItem): Long? =
    when (item) {
        is ArtistItem -> item.playtime
        is AlbumItem -> item.playtime
        is PlaylistItem -> item.playtime
        else -> null
    }

@Composable
private fun DownloadedCollectionIcon(modifier: Modifier = Modifier) {
    Icon(
        imageVector = SongStatusIcons.Downloaded,
        contentDescription = stringResource(Res.string.filter_downloaded),
        tint = MaterialTheme.colorScheme.primary,
        modifier = modifier.size(20.dp),
    )
}

internal fun prepareLibraryItems(
    items: List<YTItem>,
    filter: LibraryFilter?,
    hiddenItemKeys: Set<HiddenLibraryItemKey>,
    sort: LibrarySortType,
    manualOrder: String,
    direction: SortDirection,
    query: String,
    contentMatchedSongs: List<SongItem>,
): List<YTItem> {
    val visibleItems =
        items
            .filterNot { it is EpisodeItem || (it is SongItem && filter != LibraryFilter.TRACKS) }
            .filterForLibrary(filter, hiddenItemKeys)
    val matches =
        if (query.isBlank()) {
            visibleItems
        } else {
            visibleItems.filterForLibrarySearch(query) + contentMatchedSongs.filterForLibrary(filter, hiddenItemKeys)
        }
    return sortLibraryItems(matches.distinctBy { it::class to it.id }, sort, manualOrder, direction)
}
