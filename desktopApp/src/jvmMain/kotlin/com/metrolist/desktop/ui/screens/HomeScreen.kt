/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.BrowseState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.ui.components.AlbumContextMenu
import com.metrolist.desktop.ui.components.ArtistContextMenu
import com.metrolist.desktop.ui.components.ChipsRow
import com.metrolist.desktop.ui.components.EpisodeContextMenu
import com.metrolist.desktop.ui.components.NavigationTitle
import com.metrolist.desktop.ui.components.NavigationTitleWithCarousel
import com.metrolist.desktop.ui.components.PlaylistContextMenu
import com.metrolist.desktop.ui.components.PodcastContextMenu
import com.metrolist.desktop.ui.components.SongContextMenu
import com.metrolist.desktop.ui.components.YTGridItem
import com.metrolist.desktop.ui.components.YTListItem
import com.metrolist.desktop.ui.components.cursorContextMenu
import com.metrolist.desktop.ui.components.rememberCursorContextMenuState
import com.metrolist.desktop.ui.util.horizontalWheelScroll
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.NowPlayingBars
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.viewmodels.shouldShowSpeedDialSurprise
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed

private enum class HomeShelfStyle {
    CAROUSEL,
    SONG_GRID,
    MOOD_AND_GENRES,
}

private data class HomeShelf(
    val key: String,
    val title: String,
    val items: List<YTItem>,
    val style: HomeShelfStyle,
    val browseId: String? = null,
    val params: String? = null,
)

@Composable
fun HomeScreen(colorScheme: ColorScheme) {
    val uiState = HomeState.uiState
    val lazyListState = rememberLazyListState()
    val shelves = remember(uiState) { buildHomeShelves(uiState) }

    when {
        uiState.isLoading && uiState.hasNoHomeContent() -> {
            LoadingScreen()
        }

        uiState.error != null && uiState.hasNoHomeContent() -> {
            HomeError(uiState.error, colorScheme)
        }

        else -> {
            PreloadUpcomingArtwork(lazyListState, shelves)

            LaunchedEffect(lazyListState) {
                snapshotFlow {
                    if (lazyListState.firstVisibleItemIndex > 0) {
                        Int.MAX_VALUE
                    } else {
                        lazyListState.firstVisibleItemScrollOffset
                    }
                }.collect { ArtistState.topBarScrollOffset = it }
            }

            LaunchedEffect(lazyListState, uiState.continuation) {
                snapshotFlow {
                    val info = lazyListState.layoutInfo
                    val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                    lastVisible >= info.totalItemsCount - 3
                }.distinctUntilChanged().collect { nearEnd ->
                    if (nearEnd) HomeState.loadMoreSections()
                }
            }

            LazyColumn(
                state = lazyListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                if (uiState.chips.isNotEmpty()) {
                    item(key = "chips") {
                        ChipsRow(
                            chips = uiState.chips.map { it to it.title },
                            currentValue = uiState.selectedChip,
                            onValueUpdate = HomeState::toggleChip,
                        )
                    }
                }

                if (uiState.speedDialItems.isNotEmpty()) {
                    item(key = "speed_dial") {
                        SpeedDialSection(uiState.speedDialItems, colorScheme)
                    }
                }

                itemsIndexed(shelves, key = { _, shelf -> shelf.key }) { index, shelf ->
                    when (shelf.style) {
                        HomeShelfStyle.CAROUSEL -> CarouselSection(shelf, colorScheme, index)
                        HomeShelfStyle.SONG_GRID -> SongsGridSection(shelf, colorScheme, index)
                        HomeShelfStyle.MOOD_AND_GENRES -> MoodAndGenresSection(shelf, colorScheme, index)
                    }
                }

                if (uiState.isLoadingMore) {
                    item(key = "loading_more") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ContainedLoadingIndicator()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeError(
    message: String?,
    colorScheme: ColorScheme,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.layout.Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Home is unavailable", style = MaterialTheme.typography.headlineSmall)
            Text(message.orEmpty(), color = colorScheme.onSurfaceVariant)
            FilledTonalButton(onClick = HomeState::refresh) { Text("Try again") }
        }
    }
}

private fun buildHomeShelves(state: com.metrolist.shared.viewmodels.HomeViewModel.HomeUiState): List<HomeShelf> =
    buildList {
        fun browse(prefix: String): HomeSection? = state.data?.firstOrNull { it.browseId?.startsWith(prefix) == true }

        fun addShelf(
            key: String,
            title: String,
            items: List<YTItem>,
            style: HomeShelfStyle,
            section: HomeSection? = null,
        ) {
            if (items.isNotEmpty()) {
                add(HomeShelf(key, title, items.distinctBy { it.id }, style, section?.browseId, section?.params))
            }
        }

        addShelf("keep_listening", "Keep listening", state.keepListening, HomeShelfStyle.CAROUSEL, browse("FEmusic_listen_again"))
        addShelf("quick_picks", "Quick picks", state.quickPicks, HomeShelfStyle.SONG_GRID)
        addShelf(
            "user_library",
            "Your YouTube library",
            state.userPlaylists.map { playlist ->
                PlaylistItem(
                    id = playlist.id,
                    title = playlist.name,
                    thumbnail = playlist.thumbnailUrl,
                    author = playlist.author,
                    songCount = playlist.songCount?.toString(),
                )
            },
            HomeShelfStyle.CAROUSEL,
            browse("FEmusic_library_landing"),
        )
        addShelf("new_releases", "New releases", state.newReleases, HomeShelfStyle.CAROUSEL, browse("FEmusic_new_releases"))
        addShelf("forgotten_favorites", "Forgotten favorites", state.forgottenFavorites, HomeShelfStyle.SONG_GRID)
        addShelf("podcasts", "Podcasts for you", state.podcasts, HomeShelfStyle.CAROUSEL, browse("FEmusic_immersive"))
        addShelf("recap", "Recap", state.recapPlaylists, HomeShelfStyle.CAROUSEL, browse("FEmusic_listening_review"))
        addShelf(
            "moods",
            "Mood and genres",
            state.moodsAndGenres.map { BrowseItem(it.id, it.name, it.thumbnail, it.params) },
            HomeShelfStyle.MOOD_AND_GENRES,
            browse("FEmusic_moods_and_genres"),
        )
        state.similarRecommendations.forEachIndexed { index, recommendation ->
            addShelf("similar_$index", "Similar to ${recommendation.artist.title}", recommendation.items, HomeShelfStyle.CAROUSEL)
        }
        addShelf("trending", "Pop tube of the moment", state.trending, HomeShelfStyle.CAROUSEL, browse("FEmusic_charts"))
        addShelf("community", "Community playlists", state.communityPlaylist, HomeShelfStyle.CAROUSEL, browse("FEmusic_community"))
        state.sections
            .filter { Settings.shared.shouldShowHomeSection(it.title) }
            .forEachIndexed { index, section ->
                addShelf(
                    key = "section_${section.browseId ?: section.title}_$index",
                    title = section.title,
                    items = section.items,
                    style =
                        if (section.isListStyle ||
                            section.items.all { it is SongItem }
                        ) {
                            HomeShelfStyle.SONG_GRID
                        } else {
                            HomeShelfStyle.CAROUSEL
                        },
                    section = section,
                )
            }
    }

@Composable
private fun SpeedDialSection(
    items: List<YTItem>,
    colorScheme: ColorScheme,
) {
    val songs = remember(items) { items.filterIsInstance<SongItem>() }
    val surprisePinned = HomeState.uiState.speedDialSurprisePinned
    val entries =
        remember(items, surprisePinned) {
            items.map<YTItem, YTItem?> { it }.toMutableList().apply {
                if (shouldShowSpeedDialSurprise(size, surprisePinned)) add(minOf(8, size), null)
            }
        }
    val gridState = HomeState.rememberGridState("speed_dial")
    NavigationTitle(title = "Speed dial")
    LazyHorizontalGrid(
        rows = GridCells.Fixed(2),
        state = gridState,
        modifier = Modifier.fillMaxWidth().height(328.dp).horizontalWheelScroll(gridState),
        contentPadding = PaddingValues(horizontal = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        gridItemsIndexed(entries, key = { index, item -> item?.let { "speed_${it.id}_$index" } ?: "speed_surprise" }) { _, item ->
            if (item == null) {
                SpeedDialSurprise(
                    items = items,
                    isPinned = surprisePinned,
                    onSetPinned = HomeState::setSpeedDialSurprisePinned,
                ) { selected -> openHomeItem(selected, songs) }
            } else {
                SpeedDialItem(item) { openHomeItem(item, songs) }
            }
        }
    }
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun SpeedDialItem(
    item: YTItem,
    onClick: () -> Unit,
) {
    val contextMenu = rememberCursorContextMenuState()
    val pinnedIds = HomeState.uiState.speedDialPinnedIds
    val pinnedIndex = pinnedIds.indexOf(item.id)
    val currentTrack = PlayerState.currentTrack
    val isCurrentItem =
        remember(item.id, currentTrack?.id) {
            item.id == currentTrack?.id ||
                (item is PlaylistItem && item.id == PlaylistAlbumState.selectedPlaylistId) ||
                (item is AlbumItem && item.id == PlaylistAlbumState.selectedAlbumId)
        }

    val reorderActions =
        if (pinnedIndex >= 0) {
            listOf(
                PlayerMenuAction(
                    MetrolistIcons.Default.ChevronLeft,
                    "Move earlier",
                    enabled = pinnedIndex > 0,
                ) {
                    HomeState.moveSpeedDialItemEarlier(item.id)
                    contextMenu.dismiss()
                },
                PlayerMenuAction(
                    MetrolistIcons.Default.ChevronRight,
                    "Move later",
                    enabled = pinnedIndex < pinnedIds.lastIndex,
                ) {
                    HomeState.moveSpeedDialItemLater(item.id)
                    contextMenu.dismiss()
                },
            )
        } else {
            emptyList()
        }
    Box(
        modifier =
            Modifier
                .width(156.dp)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .cursorContextMenu(contextMenu)
                .clickable(onClick = onClick),
    ) {
        AsyncImage(
            url = item.thumbnail,
            contentDescription = item.title,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier =
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.62f)),
                    ),
                ),
        )
        if (isCurrentItem) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                NowPlayingBars(PlayerState.isPlaying, Color.White, Modifier.size(28.dp))
            }
        }
        Text(
            text = item.title,
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(8.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (pinnedIndex >= 0) {
            SpeedDialPinBadge(Modifier.align(Alignment.TopStart).padding(6.dp))
        }
        if (item is SongItem || item is AlbumItem || item is ArtistItem || item is PlaylistItem || item is PodcastItem ||
            item is EpisodeItem
        ) {
            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                IconButton(
                    onClick = contextMenu::open,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        MetrolistIcons.Default.MoreVert,
                        contentDescription = "Speed Dial options",
                        tint = Color.White,
                    )
                }
            }
        }
        when (item) {
            is SongItem -> {
                SongContextMenu(
                    item,
                    contextMenu.expanded,
                    contextMenu.offset,
                    additionalActions = reorderActions,
                    onDismiss = contextMenu::dismiss,
                )
            }

            is AlbumItem -> {
                AlbumContextMenu(
                    item,
                    expanded = contextMenu.expanded,
                    offset = contextMenu.offset,
                    additionalActions = reorderActions,
                    onDismiss = contextMenu::dismiss,
                )
            }

            is ArtistItem -> {
                ArtistContextMenu(
                    item,
                    contextMenu.expanded,
                    contextMenu.offset,
                    contextMenu::dismiss,
                    additionalActions = reorderActions,
                )
            }

            is PlaylistItem -> {
                PlaylistContextMenu(
                    item,
                    expanded = contextMenu.expanded,
                    offset = contextMenu.offset,
                    additionalActions = reorderActions,
                    onDismiss = contextMenu::dismiss,
                )
            }

            is PodcastItem -> {
                PodcastContextMenu(
                    item,
                    expanded = contextMenu.expanded,
                    offset = contextMenu.offset,
                    additionalActions = reorderActions,
                    onDismiss = contextMenu::dismiss,
                )
            }

            is EpisodeItem -> {
                EpisodeContextMenu(
                    item,
                    contextMenu.expanded,
                    contextMenu.offset,
                    contextMenu::dismiss,
                    additionalActions = reorderActions,
                )
            }

            else -> {}
        }
    }
}

@Composable
private fun SpeedDialSurprise(
    items: List<YTItem>,
    isPinned: Boolean,
    onSetPinned: (Boolean) -> Unit,
    onSelected: (YTItem) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    Box(
        modifier =
            Modifier
                .width(156.dp)
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .clickable { items.randomOrNull()?.let(onSelected) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = MetrolistIcons.Default.Shuffle,
            contentDescription = "Play something from Speed Dial",
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(44.dp),
        )
        if (isPinned) {
            SpeedDialPinBadge(Modifier.align(Alignment.TopStart).padding(6.dp))
        }
        Box(modifier = Modifier.align(Alignment.TopEnd)) {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    MetrolistIcons.Default.MoreVert,
                    contentDescription = "Shuffle Speed Dial options",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text(if (isPinned) "Unpin from Speed Dial" else "Pin to Speed Dial") },
                    leadingIcon = { Icon(MetrolistIcons.Filled.PushPin, contentDescription = null) },
                    onClick = {
                        onSetPinned(!isPinned)
                        menuExpanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun SpeedDialPinBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(26.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        contentColor = MaterialTheme.colorScheme.primary,
        shadowElevation = 2.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                MetrolistIcons.Filled.PushPin,
                contentDescription = "Pinned to Speed Dial",
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun CarouselSection(
    shelf: HomeShelf,
    colorScheme: ColorScheme,
    index: Int,
) {
    val scope = rememberCoroutineScope()
    val state = HomeState.rememberListState("carousel_${shelf.key}_$index")
    val songs = remember(shelf.items) { shelf.items.filterIsInstance<SongItem>() }

    NavigationTitleWithCarousel(
        title = shelf.title,
        onClick =
            shelf.browseId?.let { browseId ->
                { BrowseState.fetchBrowseData(browseId, shelf.params, shelf.title) }
            },
        onPrevious = {
            scope.launch { state.animateScrollToItem((state.firstVisibleItemIndex - 1).coerceAtLeast(0)) }
        },
        onNext = {
            scope.launch { state.animateScrollToItem((state.firstVisibleItemIndex + 1).coerceAtMost(shelf.items.lastIndex)) }
        },
    )

    LazyRow(
        state = state,
        modifier = Modifier.fillMaxWidth().height(228.dp).horizontalWheelScroll(state),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 32.dp),
    ) {
        itemsIndexed(shelf.items, key = { itemIndex, item -> "${shelf.key}_${item.id}_$itemIndex" }) { _, item ->
            val bringIntoViewRequester = remember { BringIntoViewRequester() }
            YTGridItem(
                item = item,
                colorScheme = colorScheme,
                modifier =
                    Modifier
                        .width(160.dp)
                        .bringIntoViewRequester(bringIntoViewRequester)
                        .onFocusChanged { if (it.hasFocus) scope.launch { bringIntoViewRequester.bringIntoView() } },
                imageShape = RoundedCornerShape(12.dp),
            ) { openHomeItem(item, songs) }
        }
    }
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun SongsGridSection(
    shelf: HomeShelf,
    colorScheme: ColorScheme,
    index: Int,
) {
    val rows = minOf(4, shelf.items.size).coerceAtLeast(1)
    val state = HomeState.rememberGridState("grid_${shelf.key}_$index")
    val songs = remember(shelf.items) { shelf.items.filterIsInstance<SongItem>() }

    NavigationTitle(
        title = shelf.title,
        onClick =
            shelf.browseId?.let { browseId ->
                { BrowseState.fetchBrowseData(browseId, shelf.params, shelf.title) }
            },
    )
    LazyHorizontalGrid(
        rows = GridCells.Fixed(rows),
        state = state,
        modifier = Modifier.fillMaxWidth().height(68.dp * rows).horizontalWheelScroll(state),
        contentPadding = PaddingValues(horizontal = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(shelf.items, key = { "${shelf.key}_${it.id}" }) { item ->
            Box(Modifier.width(280.dp)) {
                YTListItem(item, colorScheme) { openHomeItem(item, songs) }
            }
        }
    }
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun MoodAndGenresSection(
    shelf: HomeShelf,
    colorScheme: ColorScheme,
    index: Int,
) {
    val browseItems = remember(shelf.items) { shelf.items.filterIsInstance<BrowseItem>() }
    val state = HomeState.rememberGridState("mood_${shelf.key}_$index")

    NavigationTitle(
        title = shelf.title,
        onClick =
            shelf.browseId?.let { browseId ->
                { BrowseState.fetchBrowseData(browseId, shelf.params, shelf.title) }
            },
    )

    LazyHorizontalGrid(
        rows = GridCells.Fixed(4),
        state = state,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(223.dp)
                .horizontalWheelScroll(state),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        contentPadding = PaddingValues(horizontal = 32.dp),
    ) {
        items(
            count = browseItems.size,
            key = { index -> "${shelf.key}_${browseItems[index].id}_${browseItems[index].params.orEmpty()}" },
        ) { index ->
            val genre = browseItems[index]
            val outerRadius = 12.dp
            val innerRadius = 5.dp
            val isEvenRow = (index / 4) % 2 == 0
            val shape =
                if (isEvenRow) {
                    RoundedCornerShape(
                        topStart = outerRadius,
                        topEnd = innerRadius,
                        bottomEnd = innerRadius,
                        bottomStart = outerRadius,
                    )
                } else {
                    RoundedCornerShape(
                        topStart = innerRadius,
                        topEnd = outerRadius,
                        bottomEnd = outerRadius,
                        bottomStart = innerRadius,
                    )
                }
            Surface(
                onClick = { openHomeItem(genre, emptyList()) },
                modifier =
                    Modifier
                        .width(185.dp)
                        .fillMaxHeight(),
                shape = shape,
                color = colorScheme.secondaryContainer,
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = genre.title,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(24.dp))
}

private fun openHomeItem(
    item: YTItem,
    songs: List<SongItem>,
) {
    when (item) {
        is SongItem -> PlayerState.playTrack(item, songs.ifEmpty { null })
        is AlbumItem -> PlaylistAlbumState.fetchAlbumData(item.id)
        is ArtistItem -> ArtistState.fetchArtistData(item.id)
        is PlaylistItem -> PlaylistAlbumState.fetchPlaylistData(item.id, item.thumbnail)
        is BrowseItem -> BrowseState.fetchBrowseData(item.id, item.params, item.title)
        is PodcastItem -> PodcastState.fetch(item.id)
        is EpisodeItem -> PlayerState.playTrack(item.toSongItem())
    }
}

@Composable
private fun PreloadUpcomingArtwork(
    listState: LazyListState,
    shelves: List<HomeShelf>,
) {
    val context = LocalPlatformContext.current
    val imageLoader = SingletonImageLoader.get(context)
    LaunchedEffect(listState, shelves, imageLoader) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { firstVisible ->
                val shelfIndex = (firstVisible - 2).coerceAtLeast(0)
                shelves
                    .drop(shelfIndex + 1)
                    .take(2)
                    .flatMap { shelf -> shelf.items.mapNotNull(YTItem::thumbnail) }
                    .distinct()
                    .forEach { url ->
                        imageLoader.enqueue(
                            ImageRequest
                                .Builder(context)
                                .data(url)
                                .size(320, 320)
                                .build(),
                        )
                    }
            }
    }
}
