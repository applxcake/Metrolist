@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.clear_search
import com.metrolist.shared.generated.resources.partial_song_count
import com.metrolist.shared.generated.resources.search_no_results
import com.metrolist.shared.generated.resources.search_songs
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.playlistLazyItemKeys
import com.metrolist.shared.model.playlistSearchIndices
import com.metrolist.shared.model.withLocalArtwork
import com.metrolist.shared.ui.LocalIsTv
import com.metrolist.shared.ui.components.CollectionHeaderHorizontalPadding
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.ExpandableSearchBar
import com.metrolist.shared.ui.components.GroupedListItem
import com.metrolist.shared.ui.components.LazyListScrollbar
import com.metrolist.shared.ui.components.PlaylistHeader
import com.metrolist.shared.ui.components.ReorderMenu
import com.metrolist.shared.ui.components.SongListItem
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.utils.DragScrollableColumn
import com.metrolist.shared.ui.utils.desktopArrowScroll
import com.metrolist.shared.utils.isDesktop
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.ReorderableLazyListState
import sh.calvin.reorderable.rememberReorderableLazyListState

data class PlaylistContentText(
    val play: String,
    val shuffle: String,
    val songCount: @Composable (Int) -> String,
    val suggestions: String,
)

@Composable
fun PlaylistContent(
    playlist: PlaylistItem?,
    songs: List<SongItem>,
    artworkSongs: List<SongItem> = songs,
    hasMoreSongs: Boolean = false,
    isLoading: Boolean = false,
    previewThumbnail: String? = null,
    loadingHeader: (@Composable () -> Unit)? = null,
    paginationContent: (@Composable () -> Unit)? = null,
    text: PlaylistContentText,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onTrackClick: (SongItem, Int) -> Unit,
    onTrackMenuClick: (SongItem, Int) -> Unit,
    onTrackLongClick: ((SongItem) -> Unit)? = null,
    onBackClick: (() -> Unit)? = null,
    fallbackIcon: ImageVector? = null,
    cover: DrawableResource? = null,
    isFavorite: Boolean = false,
    onFavorite: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    preparedSongKeys: List<String>? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    suggestions: List<SongItem> = emptyList(),
    downloadedSongIds: Set<String> = emptySet(),
    onArtistClick: ((String) -> Unit)? = null,
    header: @Composable (() -> Unit)? = null,
    orderControls: @Composable (() -> Unit)? = null,
    selectionControls: @Composable (() -> Unit)? = null,
    emptyContent: @Composable (() -> Unit)? = null,
    reorderMode: Boolean = false,
    searchEnabled: Boolean = true,
    trackContainer: @Composable (SongItem, Boolean, @Composable () -> Unit) -> Unit = { _, _, content -> content() },
    isTrackSelected: (SongItem) -> Boolean = { false },
    trackTrailingContent: (@Composable (SongItem, Int) -> Unit)? = null,
    onReorder: (fromIndex: Int, toIndex: Int) -> Unit = { _, _ -> },
    onReorderDragStarted: () -> Unit = {},
    onReorderFinished: () -> Unit = {},
    searchQuery: String = "",
    onSearchQueryChange: ((String) -> Unit)? = null,
    // Non-null lets the host own the search toggle and visibility.
    searchOpen: Boolean? = null,
    onSearchOpenChange: (Boolean) -> Unit = {},
    onMoreOptions: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onEditCover: (() -> Unit)? = null,
) {
    val headerPlaylist = remember(playlist, artworkSongs) { playlist?.withLocalArtwork(artworkSongs) }
    val reportedSongCount = playlist?.songCount?.takeIf { it.isNotBlank() }
    val songCountLabel =
        reportedSongCount?.toIntOrNull()?.let { text.songCount(it) }
            ?: reportedSongCount
            ?: if (hasMoreSongs) {
                stringResource(Res.string.partial_song_count, text.songCount(artworkSongs.size))
            } else {
                text.songCount(artworkSongs.size)
            }

    var internalSearchOpen by remember(playlist?.id) { mutableStateOf(searchQuery.isNotBlank()) }
    val isSearchOpen = searchOpen ?: internalSearchOpen
    val setSearchOpen: (Boolean) -> Unit = { if (searchOpen != null) onSearchOpenChange(it) else internalSearchOpen = it }
    var internalSearchQuery by remember(playlist?.id) { mutableStateOf("") }
    val effectiveQuery = onSearchQueryChange?.let { searchQuery } ?: internalSearchQuery
    val updateQuery: (String) -> Unit = { newQuery ->
        if (onSearchQueryChange != null) {
            onSearchQueryChange(newQuery)
        } else {
            internalSearchQuery = newQuery
        }
    }
    val toggleSearch: () -> Unit = {
        setSearchOpen(!isSearchOpen)
        if (isSearchOpen) {
            updateQuery("")
        }
    }
    val displayedIndices =
        remember(songs, effectiveQuery, onSearchQueryChange == null) {
            if (onSearchQueryChange == null && effectiveQuery.isNotBlank()) {
                songs.playlistSearchIndices(effectiveQuery)
            } else {
                null
            }
        }
    val displayedSongs = remember(songs, displayedIndices) { displayedIndices?.map(songs::get) ?: songs }
    val songKeys = preparedSongKeys ?: remember(displayedSongs) { displayedSongs.playlistLazyItemKeys() }
    val effectiveSuggestions = suggestions.takeIf { effectiveQuery.isBlank() }.orEmpty()
    val onAddToLibrary = onFavorite.takeUnless { playlist?.isEditable == true || playlist?.isLocal == true }

    val moveAndCommit: (Int, Int) -> Unit = { from, to ->
        val firstIndex = listState.firstVisibleItemIndex
        val firstOffset = listState.firstVisibleItemScrollOffset
        listState.requestScrollToItem(firstIndex, firstOffset)
        onReorder(from, to)
        onReorderFinished()
    }

    LaunchedEffect(reorderMode) {
        if (reorderMode && isSearchOpen) {
            setSearchOpen(false)
            updateQuery("")
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            if (isLoading) {
                Box(
                    Modifier.fillMaxWidth().padding(top = contentPadding.calculateTopPadding(), bottom = 8.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    ContainedLoadingIndicator()
                }
            }
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                val isWide = maxWidth >= 960.dp
                val isMedium = maxWidth >= 600.dp && !isWide
                LaunchedEffect(isSearchOpen) {
                    // Opened from outside the list (top bar) while scrolled away: bring the search bar into view.
                    if (isSearchOpen && !isWide && listState.layoutInfo.visibleItemsInfo.none { it.key == "search_bar" }) {
                        listState.animateScrollToItem(listOfNotNull(onBackClick, header).size + 1)
                    }
                }
                val songIndexByKey =
                    remember(songKeys, reorderMode) {
                        if (reorderMode) songKeys.withIndex().associate { (index, key) -> key to index } else emptyMap()
                    }
                val reorderableState =
                    if (reorderMode) {
                        rememberReorderableLazyListState(listState) { from, to ->
                            val fromIndex = songIndexByKey[from.key]
                            val toIndex = songIndexByKey[to.key]
                            if (fromIndex != null && toIndex != null) {
                                onReorder(fromIndex, toIndex)
                            }
                        }
                    } else {
                        null
                    }
                var dragWasActive by remember { mutableStateOf(false) }
                LaunchedEffect((reorderableState?.isAnyItemDragging == true)) {
                    if ((reorderableState?.isAnyItemDragging == true)) {
                        dragWasActive = true
                    } else if (dragWasActive) {
                        dragWasActive = false
                        onReorderFinished()
                    }
                }

                if (isWide) {
                    // Desktop Wide Layout: Centered 1400dp content
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(contentPadding),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxHeight()
                                    .widthIn(max = 1400.dp)
                                    .fillMaxWidth()
                                    .padding(horizontal = CollectionHeaderHorizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(36.dp),
                        ) {
                            // Left Panel: Header
                            Column(
                                modifier = Modifier.width(360.dp),
                                horizontalAlignment = Alignment.Start,
                            ) {
                                if (onBackClick != null) {
                                    IconButton(
                                        onClick = onBackClick,
                                        modifier = Modifier.padding(bottom = 16.dp),
                                        shapes = IconButtonDefaults.shapes(),
                                    ) {
                                        Icon(
                                            MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = stringResource(Res.string.back),
                                        )
                                    }
                                }

                                if (header != null) {
                                    header()
                                }

                                if (loadingHeader != null) {
                                    loadingHeader()
                                } else {
                                    PlaylistHeader(
                                        playlist = headerPlaylist,
                                        onEdit = onEdit,
                                        cover = cover,
                                        previewThumbnail = previewThumbnail,
                                        isWide = true,
                                        onPlayAll = onPlayAll,
                                        onShuffle = onShuffle,
                                        playLabel = text.play,
                                        shuffleLabel = text.shuffle,
                                        songCountLabel = songCountLabel,
                                        fallbackIcon = fallbackIcon,
                                        isFavorite = isFavorite,
                                        onFavorite = onAddToLibrary,
                                        onEditCover = onEditCover,
                                        onMoreOptions = onMoreOptions,
                                    )
                                }
                            }

                            // Right Panel: Song List
                            Column(modifier = Modifier.weight(1f)) {
                                ExpandableSearchBar(
                                    visible = isSearchOpen,
                                    query = effectiveQuery,
                                    onQueryChange = updateQuery,
                                    onClose = toggleSearch,
                                    modifier = Modifier.padding(bottom = 12.dp),
                                )

                                if (loadingHeader == null && (orderControls != null || searchEnabled)) {
                                    PlaylistSearchRow(
                                        onToggleSearch = toggleSearch.takeIf { searchEnabled && !reorderMode && searchOpen == null },
                                        isSearchOpen = isSearchOpen,
                                        orderControls = orderControls,
                                    )
                                }

                                if (displayedSongs.isEmpty() && effectiveQuery.isNotBlank() && paginationContent == null) {
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = stringResource(Res.string.search_no_results),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                } else if (displayedSongs.isEmpty() && emptyContent != null) {
                                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        emptyContent()
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                    ) {
                                        DragScrollableColumn(
                                            state = listState,
                                            // Keep scroll input nodes attached during reorder; the drag handle consumes movement.
                                            modifier =
                                                Modifier
                                                    .fillMaxSize()
                                                    .padding(end = 16.dp)
                                                    .desktopArrowScroll(
                                                        listState,
                                                        enabled = reorderableState?.isAnyItemDragging != true,
                                                    ),
                                        ) {
                                            itemsIndexed(displayedSongs, key = {
                                                index,
                                                _,
                                                ->
                                                songKeys[index]
                                            }, contentType = { _, _ -> "song" }) { index, song ->
                                                PlaylistSongItemRow(
                                                    song = song,
                                                    index = index,
                                                    count = displayedSongs.size,
                                                    sourceIndex = displayedIndices?.get(index) ?: index,
                                                    itemKey = songKeys[index],
                                                    currentSongId = currentSongId,
                                                    isPlaying = isPlaying,
                                                    isDownloaded = song.id in downloadedSongIds,
                                                    onTrackClick = onTrackClick,
                                                    onTrackMenuClick = onTrackMenuClick,
                                                    onTrackLongClick = onTrackLongClick,
                                                    onArtistClick = onArtistClick,
                                                    trackContainer = trackContainer,
                                                    trackTrailingContent = trackTrailingContent,
                                                    reorderableState = reorderableState.takeIf { reorderMode },
                                                    onReorderDragStarted = onReorderDragStarted,
                                                    onMove = moveAndCommit,
                                                    isSelected = isTrackSelected(song),
                                                )
                                            }

                                            if (paginationContent != null) {
                                                item(key = "pagination") { paginationContent() }
                                            }
                                            if (effectiveSuggestions.isNotEmpty()) {
                                                item(key = "suggestions_title") {
                                                    Text(
                                                        text = text.suggestions,
                                                        style = MaterialTheme.typography.titleLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        modifier = Modifier.padding(16.dp),
                                                    )
                                                }

                                                itemsIndexed(
                                                    effectiveSuggestions,
                                                    key = { index, song -> "suggestion_${song.id}_$index" },
                                                    contentType = { _, _ -> "suggestion" },
                                                ) { index, song ->
                                                    PlaylistSuggestionItemRow(
                                                        song = song,
                                                        index = index,
                                                        count = effectiveSuggestions.size,
                                                        offset = displayedSongs.size,
                                                        currentSongId = currentSongId,
                                                        isPlaying = isPlaying,
                                                        isDownloaded = song.id in downloadedSongIds,
                                                        onTrackClick = onTrackClick,
                                                        onTrackMenuClick = onTrackMenuClick,
                                                        onArtistClick = onArtistClick,
                                                        trackContainer = trackContainer,
                                                    )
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
                    }
                } else {
                    // Mobile Layout: Single Column
                    Box(modifier = Modifier.fillMaxSize()) {
                        DragScrollableColumn(
                            state = listState,
                            // Detaching a desktop scroll handler also cancels its child reorder gesture.
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .desktopArrowScroll(
                                        listState,
                                        enabled = reorderableState?.isAnyItemDragging != true,
                                    ),
                            contentPadding = contentPadding,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            val itemModifier =
                                Modifier
                                    .widthIn(max = 1400.dp)
                                    .fillMaxWidth()
                                    .padding(
                                        horizontal =
                                            when {
                                                isMedium -> 16.dp
                                                else -> 0.dp
                                            },
                                    )

                            if (onBackClick != null) {
                                item(key = "back_button") {
                                    Box(itemModifier.padding(16.dp), contentAlignment = Alignment.CenterStart) {
                                        IconButton(onClick = onBackClick, shapes = IconButtonDefaults.shapes()) {
                                            Icon(
                                                MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                                                contentDescription = stringResource(Res.string.back),
                                            )
                                        }
                                    }
                                }
                            }

                            if (header != null) {
                                item(key = "custom_header") {
                                    Box(itemModifier) {
                                        header()
                                    }
                                }
                            }

                            item(key = "header") {
                                Box(itemModifier) {
                                    if (loadingHeader != null) {
                                        loadingHeader()
                                    } else {
                                        PlaylistHeader(
                                            playlist = headerPlaylist,
                                            onEdit = onEdit,
                                            cover = cover,
                                            previewThumbnail = previewThumbnail,
                                            isWide = false,
                                            onPlayAll = onPlayAll,
                                            onShuffle = onShuffle,
                                            playLabel = text.play,
                                            shuffleLabel = text.shuffle,
                                            songCountLabel = songCountLabel,
                                            fallbackIcon = fallbackIcon,
                                            isMedium = isMedium,
                                            isFavorite = isFavorite,
                                            onFavorite = onAddToLibrary,
                                            onMoreOptions = onMoreOptions,
                                            onEditCover = onEditCover,
                                        )
                                    }
                                }
                            }

                            item(key = "search_bar") {
                                Box(itemModifier) {
                                    ExpandableSearchBar(
                                        visible = isSearchOpen,
                                        query = effectiveQuery,
                                        onQueryChange = updateQuery,
                                        onClose = toggleSearch,
                                        modifier = Modifier.padding(horizontal = if (isMedium) 0.dp else 16.dp, vertical = 8.dp),
                                    )
                                }
                            }

                            if (loadingHeader == null && (orderControls != null || searchEnabled)) {
                                item(key = "order_controls") {
                                    Box(itemModifier) {
                                        PlaylistSearchRow(
                                            onToggleSearch = toggleSearch.takeIf { searchEnabled && !reorderMode && searchOpen == null },
                                            isSearchOpen = isSearchOpen,
                                            orderControls = orderControls,
                                        )
                                    }
                                }
                            }

                            if (displayedSongs.isEmpty() && effectiveQuery.isNotBlank() && paginationContent == null) {
                                item(key = "search_no_results") {
                                    Box(itemModifier.padding(vertical = 32.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            text = stringResource(Res.string.search_no_results),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            } else if (displayedSongs.isEmpty() && emptyContent != null) {
                                item(key = "empty") {
                                    Box(itemModifier, contentAlignment = Alignment.Center) {
                                        emptyContent()
                                    }
                                }
                            }

                            if (displayedSongs.isNotEmpty()) {
                                itemsIndexed(displayedSongs, key = {
                                    index,
                                    _,
                                    ->
                                    songKeys[index]
                                }, contentType = { _, _ -> "song" }) { index, song ->
                                    PlaylistSongItemRow(
                                        song = song,
                                        index = index,
                                        count = displayedSongs.size,
                                        sourceIndex = displayedIndices?.get(index) ?: index,
                                        itemKey = songKeys[index],
                                        modifier = itemModifier.padding(horizontal = if (isMedium) 0.dp else 16.dp),
                                        currentSongId = currentSongId,
                                        isPlaying = isPlaying,
                                        isDownloaded = song.id in downloadedSongIds,
                                        onTrackClick = onTrackClick,
                                        onTrackMenuClick = onTrackMenuClick,
                                        onTrackLongClick = onTrackLongClick,
                                        onArtistClick = onArtistClick,
                                        trackContainer = trackContainer,
                                        trackTrailingContent = trackTrailingContent,
                                        reorderableState = reorderableState.takeIf { reorderMode },
                                        onReorderDragStarted = onReorderDragStarted,
                                        onMove = moveAndCommit,
                                        isSelected = isTrackSelected(song),
                                    )
                                }
                            }

                            if (paginationContent != null) {
                                item(key = "pagination") { paginationContent() }
                            }
                            if (effectiveSuggestions.isNotEmpty()) {
                                item(key = "suggestions_title") {
                                    Box(itemModifier) {
                                        Text(
                                            text = text.suggestions,
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(16.dp),
                                        )
                                    }
                                }

                                itemsIndexed(
                                    effectiveSuggestions,
                                    key = { index, song -> "suggestion_${song.id}_$index" },
                                    contentType = { _, _ -> "suggestion" },
                                ) { index, song ->
                                    PlaylistSuggestionItemRow(
                                        song = song,
                                        index = index,
                                        count = effectiveSuggestions.size,
                                        offset = displayedSongs.size,
                                        modifier = itemModifier.padding(horizontal = if (isMedium) 0.dp else 16.dp),
                                        currentSongId = currentSongId,
                                        isPlaying = isPlaying,
                                        isDownloaded = song.id in downloadedSongIds,
                                        onTrackClick = onTrackClick,
                                        onTrackMenuClick = onTrackMenuClick,
                                        onArtistClick = onArtistClick,
                                        trackContainer = trackContainer,
                                    )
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
        // Selection replaces the screen's top bar so X, select-all and the menu look the same everywhere.
        selectionControls?.let { bar ->
            Box(Modifier.align(Alignment.TopCenter).fillMaxWidth()) { bar() }
        }
    }
}

@Composable
private fun LazyItemScope.PlaylistSongItem(
    song: SongItem,
    key: String,
    modifier: Modifier,
    container: @Composable (@Composable () -> Unit) -> Unit,
    currentSongId: String?,
    isPlaying: Boolean,
    isDownloaded: Boolean,
    onClick: () -> Unit,
    onShowMenu: () -> Unit,
    onLongClick: (() -> Unit)?,
    onArtistClick: ((String) -> Unit)?,
    trailingContent: (@Composable () -> Unit)?,
    reorderableState: ReorderableLazyListState?,
    onReorderDragStarted: () -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
    onMoveToTop: (() -> Unit)? = null,
    onMoveToBottom: (() -> Unit)? = null,
) {
    if (reorderableState == null) {
        container {
            SongListItem(
                song = song,
                index = null,
                isCurrent = song.id == currentSongId,
                isPlaying = isPlaying,
                isDownloaded = isDownloaded,
                onClick = onClick,
                onShowMenu = onShowMenu,
                onLongClick = onLongClick,
                onArtistClick = onArtistClick,
                trailingContent = trailingContent,
                showThumbnail = true,
                clickableMetadata = isDesktop,
            )
        }
    } else {
        ReorderableItem(
            state = reorderableState,
            key = key,
        ) {
            val dragHandleModifier =
                Modifier
                    .draggableHandle(
                        onDragStarted = { _ -> onReorderDragStarted() },
                    )
            container {
                SongListItem(
                    song = song,
                    index = null,
                    isCurrent = song.id == currentSongId,
                    isPlaying = isPlaying,
                    isDownloaded = isDownloaded,
                    onClick = onClick,
                    onShowMenu = onShowMenu,
                    onLongClick = onLongClick,
                    onArtistClick = onArtistClick,
                    trailingContent = trailingContent,
                    modifier =
                        modifier.longPressDraggableHandle(
                            enabled = !LocalIsTv.current,
                            onDragStarted = { _ -> onReorderDragStarted() },
                        ),
                    showThumbnail = true,
                    clickableMetadata = isDesktop,
                    longClickEnabled = false,
                    leadingContent = {
                        ReorderMenu(
                            onMoveUp = onMoveUp,
                            onMoveDown = onMoveDown,
                            onMoveToTop = onMoveToTop,
                            onMoveToBottom = onMoveToBottom,
                            dragHandleModifier = if (LocalIsTv.current) Modifier else dragHandleModifier,
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun LazyItemScope.PlaylistSongItemRow(
    song: SongItem,
    index: Int,
    count: Int,
    sourceIndex: Int,
    itemKey: String,
    modifier: Modifier = Modifier,
    currentSongId: String?,
    isPlaying: Boolean,
    isDownloaded: Boolean,
    onTrackClick: (SongItem, Int) -> Unit,
    onTrackMenuClick: (SongItem, Int) -> Unit,
    onTrackLongClick: ((SongItem) -> Unit)?,
    onArtistClick: ((String) -> Unit)?,
    trackContainer: @Composable (SongItem, Boolean, @Composable () -> Unit) -> Unit,
    trackTrailingContent: (@Composable (SongItem, Int) -> Unit)?,
    reorderableState: ReorderableLazyListState?,
    onReorderDragStarted: () -> Unit,
    onMove: (Int, Int) -> Unit,
    isSelected: Boolean,
) {
    PlaylistSongItem(
        song = song,
        key = itemKey,
        modifier = Modifier.fillMaxWidth(),
        container = { content ->
            trackContainer(song, reorderableState != null) {
                GroupedListItem(index = index, count = count, modifier = modifier, isSelected = isSelected, content = content)
            }
        },
        currentSongId = currentSongId,
        isPlaying = isPlaying,
        isDownloaded = isDownloaded,
        onClick = { onTrackClick(song, sourceIndex) },
        onShowMenu = { onTrackMenuClick(song, sourceIndex) },
        onLongClick = onTrackLongClick?.let { { it(song) } },
        onArtistClick = onArtistClick,
        trailingContent = trackTrailingContent?.let { { it(song, sourceIndex) } },
        reorderableState = reorderableState,
        onReorderDragStarted = onReorderDragStarted,
        onMoveUp = if (index > 0) ({ onMove(index, index - 1) }) else null,
        onMoveDown = if (index < count - 1) ({ onMove(index, index + 1) }) else null,
        onMoveToTop = if (index > 0) ({ onMove(index, 0) }) else null,
        onMoveToBottom = if (index < count - 1) ({ onMove(index, count - 1) }) else null,
    )
}

@Composable
private fun PlaylistSuggestionItemRow(
    song: SongItem,
    index: Int,
    count: Int,
    offset: Int,
    modifier: Modifier = Modifier,
    currentSongId: String?,
    isPlaying: Boolean,
    isDownloaded: Boolean,
    onTrackClick: (SongItem, Int) -> Unit,
    onTrackMenuClick: (SongItem, Int) -> Unit,
    onArtistClick: ((String) -> Unit)?,
    trackContainer: @Composable (SongItem, Boolean, @Composable () -> Unit) -> Unit,
) {
    trackContainer(song, true) {
        GroupedListItem(index = index, count = count, modifier = modifier) {
            SongListItem(
                song = song,
                index = null,
                isCurrent = song.id == currentSongId,
                isPlaying = isPlaying,
                isDownloaded = isDownloaded,
                onClick = { onTrackClick(song, offset + index) },
                onShowMenu = { onTrackMenuClick(song, offset + index) },
                onArtistClick = onArtistClick,
                showThumbnail = true,
                clickableMetadata = isDesktop,
            )
        }
    }
}

@Composable
private fun PlaylistSearchRow(
    onToggleSearch: (() -> Unit)?,
    isSearchOpen: Boolean,
    orderControls: (@Composable () -> Unit)?,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { orderControls?.invoke() }
        if (onToggleSearch != null) {
            FilledTonalIconButton(
                onClick = onToggleSearch,
                modifier = Modifier.padding(end = CollectionHeaderHorizontalPadding),
                shapes = IconButtonDefaults.shapes(),
            ) {
                Icon(
                    if (isSearchOpen) MetrolistIcons.Default.Close else MetrolistIcons.Default.Search,
                    stringResource(if (isSearchOpen) Res.string.clear_search else Res.string.search_songs),
                )
            }
        }
    }
}
