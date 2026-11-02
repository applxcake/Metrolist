@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.search_no_results
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.PlaylistSongSort
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.filterForPlaylistSearch
import com.metrolist.shared.model.sortedForPlaylist
import com.metrolist.shared.ui.components.AlbumHeader
import com.metrolist.shared.ui.components.CollectionHeaderHorizontalPadding
import com.metrolist.shared.ui.components.CollectionHeaderNavigation
import com.metrolist.shared.ui.components.ExpandableSearchBar
import com.metrolist.shared.ui.components.GroupedListItem
import com.metrolist.shared.ui.components.LazyListScrollbar
import com.metrolist.shared.ui.components.MediaPlaybackButtons
import com.metrolist.shared.ui.components.OtherVersionItem
import com.metrolist.shared.ui.components.PlaylistOrderControls
import com.metrolist.shared.ui.components.SongListItem
import com.metrolist.shared.ui.menu.onSecondaryClick
import com.metrolist.shared.ui.utils.DragScrollableColumn
import com.metrolist.shared.ui.utils.carouselScroll
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import com.metrolist.shared.utils.isDesktop
import org.jetbrains.compose.resources.stringResource

private val AlbumSortOptions =
    setOf(PlaylistSongSort.ORIGINAL, PlaylistSongSort.TITLE, PlaylistSongSort.ARTIST, PlaylistSongSort.DURATION)

data class AlbumContentText(
    val play: String,
    val shuffle: String,
    val songs: String,
    val otherVersions: String,
    val showMore: String,
    val showLess: String,
)

@Composable
fun AlbumContent(
    album: AlbumItem,
    songs: List<SongItem>,
    text: AlbumContentText,
    paginationContent: (@Composable () -> Unit)? = null,
    onPlayAll: (List<SongItem>) -> Unit,
    onShuffle: (List<SongItem>) -> Unit,
    onMoreOptions: (() -> Unit)? = null,
    onArtistClick: (String) -> Unit,
    onTrackClick: (SongItem, List<SongItem>, Int) -> Unit,
    onTrackMenuClick: (SongItem) -> Unit,
    onBackClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    downloadedSongIds: Set<String> = emptySet(),
    description: String? = null,
    otherVersions: List<AlbumItem> = emptyList(),
    onAlbumClick: (String) -> Unit = {},
    header: @Composable (() -> Unit)? = null,
    trackContainer: @Composable (SongItem, @Composable () -> Unit) -> Unit = { _, content -> content() },
    searchQuery: String = "",
    onSearchQueryChange: ((String) -> Unit)? = null,
    searchAvailable: Boolean = true,
    // Shows the shared sort row (sort split button and search toggle) above the tracks.
    sortAvailable: Boolean = true,
    onTrackLongClick: ((SongItem) -> Unit)? = null,
    selectionControls: @Composable (() -> Unit)? = null,
    trackTrailingContent: @Composable ((SongItem, Int) -> Unit)? = null,
    isTrackSelected: (SongItem) -> Boolean = { false },
) {
    var sort by remember(album.id) { mutableStateOf(PlaylistSongSort.ORIGINAL) }
    var sortDirection by remember(album.id) { mutableStateOf(SortDirection.ASCENDING) }
    var isSearchOpen by remember(album.id, searchAvailable) {
        mutableStateOf(searchAvailable && searchQuery.isNotBlank())
    }
    var internalSearchQuery by remember(album.id) { mutableStateOf("") }
    val effectiveQuery =
        if (searchAvailable) {
            onSearchQueryChange?.let { searchQuery } ?: internalSearchQuery
        } else {
            ""
        }
    val updateQuery: (String) -> Unit = { newQuery ->
        if (onSearchQueryChange != null) {
            onSearchQueryChange(newQuery)
        } else {
            internalSearchQuery = newQuery
        }
    }
    val toggleSearch: () -> Unit = {
        isSearchOpen = !isSearchOpen
        if (!isSearchOpen) {
            updateQuery("")
        }
    }
    val sortedSongs =
        remember(songs, sortAvailable, sort, sortDirection) {
            if (sortAvailable) songs.sortedForPlaylist(sort, sortDirection) else songs
        }
    val displayedSongs =
        remember(sortedSongs, effectiveQuery) {
            if (onSearchQueryChange == null && effectiveQuery.isNotBlank()) {
                sortedSongs.filterForPlaylistSearch(effectiveQuery)
            } else {
                sortedSongs
            }
        }
    val orderText =
        playlistOrderControlsText().let { base ->
            base.copy(sortLabels = base.sortLabels.filterKeys { it in AlbumSortOptions })
        }

    val showPlayback = displayedSongs.isNotEmpty()
    var floatingActionsHeight by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    val layoutDirection = LocalLayoutDirection.current
    val floatingActionsPadding = if (showPlayback) floatingActionsHeight + 32.dp else 0.dp
    val listPadding =
        PaddingValues(
            start = contentPadding.calculateStartPadding(layoutDirection),
            top = contentPadding.calculateTopPadding(),
            end = contentPadding.calculateEndPadding(layoutDirection),
            bottom = contentPadding.calculateBottomPadding() + floatingActionsPadding,
        )

    Box(modifier = modifier.fillMaxSize()) {
        CollectionHeaderNavigation(onBackClick, onMoreOptions) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                val isWide = maxWidth >= 960.dp
                val isMedium = maxWidth >= 600.dp && !isWide

                if (isWide) {
                    // Desktop Wide Layout: Centered 1400dp content
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(top = contentPadding.calculateTopPadding()),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxHeight()
                                    .widthIn(max = 1400.dp)
                                    .fillMaxWidth()
                                    .padding(end = 24.dp),
                            horizontalArrangement = Arrangement.Start,
                        ) {
                            // Left Panel: Header
                            Column(
                                modifier =
                                    Modifier
                                        .width(384.dp)
                                        .padding(horizontal = 24.dp)
                                        .verticalScrollWithDrag(rememberScrollState()),
                                horizontalAlignment = Alignment.Start,
                            ) {
                                if (header != null) {
                                    header()
                                }

                                AlbumHeader(
                                    modifier = Modifier.onSecondaryClick(onMoreOptions),
                                    album = album,
                                    songs = songs,
                                    isWide = true,
                                    onArtistClick = onArtistClick,
                                    description = description,
                                    showMoreLabel = text.showMore,
                                    showLessLabel = text.showLess,
                                )
                                Spacer(Modifier.height(contentPadding.calculateBottomPadding()))
                            }

                            // Right Panel: List
                            Column(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                            ) {
                                if (sortAvailable) {
                                    PlaylistOrderControls(
                                        text = orderText,
                                        sort = sort,
                                        sortDirection = sortDirection,
                                        reorderMode = false,
                                        canReorder = false,
                                        onSortChange = { sort = it },
                                        onSortDirectionChange = { sortDirection = it },
                                        onReorderModeChange = {},
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        onSearchToggle = toggleSearch.takeIf { searchAvailable },
                                        isSearchOpen = isSearchOpen,
                                    )
                                }
                                if (searchAvailable) {
                                    ExpandableSearchBar(
                                        visible = isSearchOpen,
                                        query = effectiveQuery,
                                        onQueryChange = updateQuery,
                                        onClose = toggleSearch,
                                        modifier = Modifier.padding(bottom = 16.dp),
                                    )
                                }
                                Box(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                ) {
                                    DragScrollableColumn(
                                        state = listState,
                                        modifier = Modifier.fillMaxSize().padding(end = 16.dp),
                                        contentPadding = PaddingValues(bottom = listPadding.calculateBottomPadding()),
                                    ) {
                                        if (displayedSongs.isEmpty() && effectiveQuery.isNotBlank()) {
                                            item(key = "search_no_results") {
                                                Box(
                                                    modifier = Modifier.fillMaxWidth().padding(vertical = 32.dp),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Text(
                                                        text = stringResource(Res.string.search_no_results),
                                                        style = MaterialTheme.typography.bodyLarge,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        } else {
                                            itemsIndexed(displayedSongs, key = {
                                                index,
                                                song,
                                                ->
                                                "${song.id}_$index"
                                            }, contentType = { _, _ -> "song" }) { index, song ->
                                                trackContainer(song) {
                                                    GroupedListItem(
                                                        index = index,
                                                        count = displayedSongs.size,
                                                        isSelected = isTrackSelected(song),
                                                    ) {
                                                        SongListItem(
                                                            song = song,
                                                            index = index,
                                                            isCurrent = song.id == currentSongId,
                                                            isPlaying = isPlaying,
                                                            isDownloaded = song.id in downloadedSongIds,
                                                            onClick = { onTrackClick(song, displayedSongs, index) },
                                                            onShowMenu = { onTrackMenuClick(song) },
                                                            onArtistClick = onArtistClick,
                                                            onLongClick = onTrackLongClick?.let { { it(song) } },
                                                            trailingContent = trackTrailingContent?.let { { it(song, index) } },
                                                            showThumbnail = false,
                                                            showAlbum = false,
                                                            clickableMetadata = isDesktop,
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        if (paginationContent != null) {
                                            item(key = "pagination") { paginationContent() }
                                        }
                                        if (otherVersions.isNotEmpty() && effectiveQuery.isBlank()) {
                                            item(key = "other_versions_title") {
                                                Text(
                                                    text = text.otherVersions,
                                                    style = MaterialTheme.typography.titleLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(16.dp),
                                                )
                                            }

                                            item(key = "other_versions_list") {
                                                val otherRowState = rememberLazyListState()
                                                LazyRow(
                                                    state = otherRowState,
                                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                                    modifier = Modifier.fillMaxWidth().carouselScroll(otherRowState),
                                                ) {
                                                    items(otherVersions, key = { it.id }, contentType = { "album" }) { other ->
                                                        OtherVersionItem(
                                                            album = other,
                                                            onClick = { onAlbumClick(other.id) },
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    LazyListScrollbar(
                                        state = listState,
                                        modifier = Modifier.align(Alignment.CenterEnd),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Mobile Layout: Single Column
                    Box(modifier = Modifier.fillMaxSize()) {
                        DragScrollableColumn(
                            state = listState,
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = listPadding,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val headerPadding = CollectionHeaderHorizontalPadding
                            val controlsModifier =
                                Modifier.padding(
                                    start = headerPadding,
                                    end = headerPadding,
                                )
                            val itemModifier =
                                Modifier
                                    .widthIn(max = 1400.dp)
                                    .fillMaxWidth()

                            if (header != null) {
                                item(key = "custom_header") {
                                    Box(itemModifier) {
                                        header()
                                    }
                                }
                            }

                            item(key = "header") {
                                Box(itemModifier) {
                                    AlbumHeader(
                                        modifier = Modifier.onSecondaryClick(onMoreOptions),
                                        album = album,
                                        songs = songs,
                                        isWide = false,
                                        onArtistClick = onArtistClick,
                                        description = description,
                                        showMoreLabel = text.showMore,
                                        showLessLabel = text.showLess,
                                        isMedium = isMedium,
                                    )
                                }
                            }

                            if (searchAvailable) {
                                item(key = "search_bar") {
                                    Box(itemModifier) {
                                        ExpandableSearchBar(
                                            visible = isSearchOpen,
                                            query = effectiveQuery,
                                            onQueryChange = updateQuery,
                                            onClose = toggleSearch,
                                            modifier = controlsModifier.padding(vertical = 8.dp),
                                        )
                                    }
                                }
                            }

                            if (sortAvailable) {
                                item(key = "order_controls") {
                                    Box(itemModifier) {
                                        PlaylistOrderControls(
                                            text = orderText,
                                            sort = sort,
                                            sortDirection = sortDirection,
                                            reorderMode = false,
                                            canReorder = false,
                                            onSortChange = { sort = it },
                                            onSortDirectionChange = { sortDirection = it },
                                            onReorderModeChange = {},
                                            modifier = controlsModifier.padding(vertical = 8.dp),
                                            onSearchToggle = if (searchAvailable) toggleSearch else null,
                                            isSearchOpen = isSearchOpen,
                                        )
                                    }
                                }
                            }

                            if (displayedSongs.isEmpty() && effectiveQuery.isNotBlank()) {
                                item(key = "search_no_results") {
                                    Box(
                                        modifier = itemModifier.padding(vertical = 32.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = stringResource(Res.string.search_no_results),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            } else {
                                itemsIndexed(displayedSongs, key = {
                                    index,
                                    song,
                                    ->
                                    "${song.id}_$index"
                                }, contentType = { _, _ -> "song" }) { index, song ->
                                    trackContainer(song) {
                                        GroupedListItem(
                                            index = index,
                                            count = displayedSongs.size,
                                            modifier = itemModifier.padding(horizontal = CollectionHeaderHorizontalPadding),
                                        ) {
                                            SongListItem(
                                                song = song,
                                                index = index,
                                                isCurrent = song.id == currentSongId,
                                                isPlaying = isPlaying,
                                                isDownloaded = song.id in downloadedSongIds,
                                                onClick = { onTrackClick(song, displayedSongs, index) },
                                                onShowMenu = { onTrackMenuClick(song) },
                                                onArtistClick = onArtistClick,
                                                onLongClick = onTrackLongClick?.let { { it(song) } },
                                                trailingContent = trackTrailingContent?.let { { it(song, index) } },
                                                showThumbnail = false,
                                                showAlbum = false,
                                                clickableMetadata = isDesktop,
                                            )
                                        }
                                    }
                                }
                            }

                            if (paginationContent != null) {
                                item(key = "pagination") { paginationContent() }
                            }
                            if (otherVersions.isNotEmpty() && effectiveQuery.isBlank()) {
                                item(key = "other_versions_title") {
                                    Box(itemModifier) {
                                        Text(
                                            text = text.otherVersions,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(16.dp),
                                        )
                                    }
                                }

                                item(key = "other_versions_list") {
                                    Box(itemModifier) {
                                        val otherRowState = rememberLazyListState()
                                        LazyRow(
                                            state = otherRowState,
                                            contentPadding = PaddingValues(horizontal = 16.dp),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                                            modifier = Modifier.fillMaxWidth().carouselScroll(otherRowState),
                                        ) {
                                            items(otherVersions, key = { it.id }, contentType = { "album" }) { other ->
                                                OtherVersionItem(
                                                    album = other,
                                                    onClick = { onAlbumClick(other.id) },
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Spacer(Modifier.height(32.dp))
                            }
                        }
                        LazyListScrollbar(
                            state = listState,
                            modifier = Modifier.align(Alignment.CenterEnd).padding(contentPadding),
                        )
                    }
                }
            }
        }
        if (showPlayback) {
            MediaPlaybackButtons(
                listState = listState,
                onPlayAllClick = { onPlayAll(displayedSongs) },
                onShuffleClick = { onShuffle(displayedSongs) },
                playLabel = text.play,
                shuffleLabel = text.shuffle,
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            end = contentPadding.calculateEndPadding(layoutDirection) + 16.dp,
                            bottom =
                                contentPadding.calculateBottomPadding() + 16.dp,
                        ).onSizeChanged { floatingActionsHeight = with(density) { it.height.toDp() } },
            )
        }
        selectionControls?.let { bar ->
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()) { bar() }
        }
    }
}
