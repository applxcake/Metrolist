package com.metrolist.shared.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PageSize
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.constants.GridScreenPadding
import com.metrolist.shared.constants.GridTileSpacing
import com.metrolist.shared.constants.currentGridThumbnailHeight
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.canonicalHomeItemId
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.GenreCard
import com.metrolist.shared.ui.components.SectionTitle
import com.metrolist.shared.ui.components.SpeedDialGrid
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.components.YTListItem
import com.metrolist.shared.ui.utils.carouselScroll
import com.metrolist.shared.ui.utils.rememberReduceVisualEffects
import com.metrolist.shared.viewmodels.HomeViewModel.HomeUiState

enum class HomeShelfStyle {
    CAROUSEL,
    SONG_GRID,
    SPEED_DIAL,
    MOOD_AND_GENRES,
    SONG_LIST,
    ALBUM_CAROUSEL,
    SIMILAR_TO,
}

enum class HomeShelfHeaderAction {
    NONE,
    BROWSE,
    LIBRARY,
    SHUFFLE,
}

data class HomeShelf(
    val key: String,
    val title: String,
    val items: List<YTItem>,
    val style: HomeShelfStyle,
    val headerAction: HomeShelfHeaderAction = HomeShelfHeaderAction.NONE,
    val rows: Int? = null,
    val browseId: String? = null,
    val params: String? = null,
    val speedDialPinnedIds: List<String>? = null,
    val speedDialSurprisePinned: Boolean? = null,
    val label: String? = null,
    val headerTitle: String? = null,
    val thumbnail: String? = null,
    val headerArtistId: String? = null,
)

data class HomeContentText(
    val moodsAndGenres: String,
    val speedDial: String,
    val newReleases: String,
    val similarTo: String,
    val podcastsForYou: String,
    val charts: String,
    val albumCharts: String,
    val editorialPlaylists: String,
    val recapPlaylists: String,
    val shuffle: String,
    val playAll: String,
    val keepListening: String,
    val quickPicks: String,
    val forgottenFavorites: String,
    val loading: String,
    val tryAgain: String,
    val homeUnavailable: String,
)

@Composable
fun HomeContent(
    uiState: HomeUiState,
    text: HomeContentText,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onShuffleSongs: ((List<SongItem>) -> Unit)? = null,
    onLibraryClick: (() -> Unit)? = null,
    onSpeedDialItemLongClick: ((YTItem) -> Unit)? = onItemLongClick,
    onSpeedDialItemSecondaryClick: ((YTItem) -> Unit)? = null,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    onPlayAlbum: ((AlbumItem) -> Unit)? = null,
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    isItemEnabled: (YTItem) -> Boolean = { true },
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    shelves: List<HomeShelf>? = null,
    onShowSurpriseMenu: (() -> Unit)? = null,
    onShowSurpriseSecondaryMenu: (() -> Unit)? = null,
    onLoadMoreRetry: (() -> Unit)? = null,
    isLandscape: Boolean = false,
    speedDialSurpriseAtEndOfFirstPage: Boolean = false,
    header: (LazyListScope.() -> Unit)? = null,
    shelfCache: HomeShelfCache? = null,
) {
    val localShelfCache = remember { HomeShelfCache() }
    val useLazyListShelves = rememberReduceVisualEffects()
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val isWide = maxWidth > 840.dp
        val effectiveShelves =
            shelves ?: (shelfCache ?: localShelfCache).build(uiState, text, maxWidth)

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(if (isWide) 16.dp else 8.dp),
        ) {
            header?.invoke(this)

            renderHomeShelves(
                shelves = effectiveShelves,
                useLazyListShelves = useLazyListShelves,
                shuffleLabel = text.shuffle,
                onItemClick = onItemClick,
                onItemLongClick = onItemLongClick,
                onShuffleSongs = onShuffleSongs,
                onLibraryClick = onLibraryClick,
                onSpeedDialItemLongClick = onSpeedDialItemLongClick,
                onSpeedDialItemSecondaryClick = onSpeedDialItemSecondaryClick,
                onArtistClick = onArtistClick,
                onAlbumClick = onAlbumClick,
                onPlayAlbum = onPlayAlbum,
                currentSongId = currentSongId,
                isPlaying = isPlaying,
                isItemEnabled = isItemEnabled,
                onShowSurpriseMenu = onShowSurpriseMenu,
                onShowSurpriseSecondaryMenu = onShowSurpriseSecondaryMenu,
                isLandscape = isLandscape,
                speedDialSurpriseAtEndOfFirstPage = speedDialSurpriseAtEndOfFirstPage,
                isWide = isWide,
            )

            if (!uiState.isLoading && uiState.error.isNullOrBlank() && uiState.loadMoreError && onLoadMoreRetry != null) {
                item(key = "home_load_more_retry") {
                    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                        TextButton(onClick = onLoadMoreRetry) { Text(text.tryAgain) }
                    }
                }
            }
        }
    }
}

fun LazyListScope.renderHomeShelves(
    shelves: List<HomeShelf>,
    useLazyListShelves: Boolean,
    shuffleLabel: String,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onShuffleSongs: ((List<SongItem>) -> Unit)?,
    onLibraryClick: (() -> Unit)?,
    onSpeedDialItemLongClick: ((YTItem) -> Unit)?,
    onSpeedDialItemSecondaryClick: ((YTItem) -> Unit)?,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    onPlayAlbum: ((AlbumItem) -> Unit)? = null,
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    isItemEnabled: (YTItem) -> Boolean = { true },
    onShowSurpriseMenu: (() -> Unit)? = null,
    onShowSurpriseSecondaryMenu: (() -> Unit)? = null,
    isLandscape: Boolean = false,
    speedDialSurpriseAtEndOfFirstPage: Boolean = false,
    isWide: Boolean = false,
) {
    // On low-end GPUs, cache each feed item as a texture so vertical scrolling composites a few layers
    // instead of replaying every image, clip and text draw per frame.
    val staticItemLayer =
        if (useLazyListShelves) {
            Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        } else {
            Modifier
        }
    shelves.forEach { shelf ->
        if (useLazyListShelves && shelf.style == HomeShelfStyle.SONG_LIST) {
            item(key = "${shelf.key}_header", contentType = "shelf_header") {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                    Column(if (isWide) Modifier.widthIn(max = 1400.dp).fillMaxWidth() else Modifier.fillMaxWidth()) {
                        HomeShelfHeader(shelf, shuffleLabel, onItemClick, onShuffleSongs, onLibraryClick, isItemEnabled, isWide)
                    }
                }
            }
            itemsIndexed(
                items = shelf.items,
                key = { _, item -> "${shelf.key}_${canonicalHomeItemId(item)}" },
                contentType = { _, item -> item::class },
            ) { index, item ->
                Box(
                    Modifier
                        .then(staticItemLayer)
                        .fillMaxWidth()
                        .padding(bottom = if (index == shelf.items.lastIndex) 16.dp else 0.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        (if (isWide) Modifier.widthIn(max = 1400.dp).fillMaxWidth() else Modifier.fillMaxWidth())
                            .padding(horizontal = if (isWide) 24.dp else 16.dp),
                    ) {
                        HomeListItem(
                            item,
                            onItemClick,
                            onItemLongClick,
                            onArtistClick,
                            onAlbumClick,
                            onPlayAlbum,
                            currentSongId,
                            isPlaying,
                            isItemEnabled,
                            isWide,
                        )
                    }
                }
            }
        } else {
            item(key = shelf.key, contentType = shelf.style) {
                Box(
                    modifier = Modifier.then(staticItemLayer).fillMaxWidth().padding(bottom = if (isWide) 24.dp else 16.dp),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(modifier = if (isWide) Modifier.widthIn(max = 1400.dp).fillMaxWidth() else Modifier.fillMaxWidth()) {
                        DefaultHomeShelf(
                            shelf = shelf,
                            shuffleLabel = shuffleLabel,
                            onItemClick = onItemClick,
                            onItemLongClick = onItemLongClick,
                            onShuffleSongs = onShuffleSongs,
                            onLibraryClick = onLibraryClick,
                            onSpeedDialItemLongClick = onSpeedDialItemLongClick,
                            onSpeedDialItemSecondaryClick = onSpeedDialItemSecondaryClick,
                            onArtistClick = onArtistClick,
                            onAlbumClick = onAlbumClick,
                            onPlayAlbum = onPlayAlbum,
                            currentSongId = currentSongId,
                            isPlaying = isPlaying,
                            isItemEnabled = isItemEnabled,
                            onShowSurpriseMenu = onShowSurpriseMenu,
                            onShowSurpriseSecondaryMenu = onShowSurpriseSecondaryMenu,
                            isLandscape = isLandscape,
                            speedDialSurpriseAtEndOfFirstPage = speedDialSurpriseAtEndOfFirstPage,
                            isWide = isWide,
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun DefaultHomeShelf(
    shelf: HomeShelf,
    shuffleLabel: String,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onShuffleSongs: ((List<SongItem>) -> Unit)?,
    onLibraryClick: (() -> Unit)?,
    onSpeedDialItemLongClick: ((YTItem) -> Unit)?,
    onSpeedDialItemSecondaryClick: ((YTItem) -> Unit)?,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    onPlayAlbum: ((AlbumItem) -> Unit)? = null,
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    isItemEnabled: (YTItem) -> Boolean = { true },
    onShowSurpriseMenu: (() -> Unit)? = null,
    onShowSurpriseSecondaryMenu: (() -> Unit)? = null,
    isLandscape: Boolean = false,
    speedDialSurpriseAtEndOfFirstPage: Boolean = false,
    isWide: Boolean = false,
) {
    // Only the Mo style highlights the current track in home shelves.
    val activeSongId = currentSongId.takeUnless { Settings.shared.uiEnhancements }
    Column(Modifier.fillMaxWidth()) {
        HomeShelfHeader(shelf, shuffleLabel, onItemClick, onShuffleSongs, onLibraryClick, isItemEnabled, isWide)

        when (shelf.style) {
            HomeShelfStyle.CAROUSEL, HomeShelfStyle.ALBUM_CAROUSEL, HomeShelfStyle.SIMILAR_TO -> {
                HomeCarouselShelf(
                    shelf,
                    onItemClick,
                    onItemLongClick,
                    onArtistClick,
                    onAlbumClick,
                    onPlayAlbum,
                    activeSongId,
                    isPlaying,
                    isItemEnabled,
                    isWide,
                )
            }

            HomeShelfStyle.SPEED_DIAL -> {
                HomeSpeedDialShelf(
                    shelf,
                    onItemClick,
                    onSpeedDialItemLongClick,
                    onSpeedDialItemSecondaryClick,
                    onShowSurpriseMenu,
                    onShowSurpriseSecondaryMenu,
                    activeSongId,
                    isPlaying,
                    isItemEnabled,
                    isLandscape,
                    speedDialSurpriseAtEndOfFirstPage,
                    isWide,
                )
            }

            HomeShelfStyle.SONG_GRID -> {
                HomeGridShelf(
                    shelf,
                    onItemClick,
                    onItemLongClick,
                    onArtistClick,
                    onAlbumClick,
                    onPlayAlbum,
                    activeSongId,
                    isPlaying,
                    isItemEnabled,
                    isWide,
                )
            }

            HomeShelfStyle.MOOD_AND_GENRES -> {
                HomeMoodsShelf(shelf, onItemClick, isItemEnabled, isWide)
            }

            HomeShelfStyle.SONG_LIST -> {
                HomeListShelf(
                    shelf,
                    onItemClick,
                    onItemLongClick,
                    onArtistClick,
                    onAlbumClick,
                    onPlayAlbum,
                    activeSongId,
                    isPlaying,
                    isItemEnabled,
                    isWide,
                )
            }
        }
    }
}

@Composable
private fun HomeShelfHeader(
    shelf: HomeShelf,
    shuffleLabel: String,
    onItemClick: (YTItem) -> Unit,
    onShuffleSongs: ((List<SongItem>) -> Unit)?,
    onLibraryClick: (() -> Unit)?,
    isItemEnabled: (YTItem) -> Boolean,
    isWide: Boolean,
) {
    val songs = shelf.items.filterIsInstance<SongItem>().filter(isItemEnabled)
    SectionTitle(
        title = shelf.headerTitle ?: shelf.title,
        label = shelf.label,
        thumbnailUrl = shelf.thumbnail,
        isArtistEndpoint = shelf.headerArtistId != null,
        artworkSeed = shelf.headerArtistId.orEmpty(),
        modifier = Modifier.padding(horizontal = if (isWide) 24.dp else 16.dp),
        onClick =
            if (shelf.items.size > 3) {
                when (shelf.headerAction) {
                    HomeShelfHeaderAction.BROWSE -> {
                        shelf.browseId?.takeIf(String::isNotBlank)?.let { id ->
                            { onItemClick(BrowseItem(id, shelf.title, params = shelf.params)) }
                        }
                    }

                    HomeShelfHeaderAction.LIBRARY -> {
                        onLibraryClick
                    }

                    else -> {
                        null
                    }
                }
            } else {
                null
            },
        shuffleLabel = shuffleLabel,
        onShuffleClick =
            onShuffleSongs?.takeIf { shelf.headerAction == HomeShelfHeaderAction.SHUFFLE && songs.isNotEmpty() }?.let { shuffle ->
                { shuffle(songs.shuffled()) }
            },
        isWide = isWide,
    )
    Spacer(Modifier.height(10.dp))
}

@Composable
private fun HomeCarouselShelf(
    shelf: HomeShelf,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    onPlayAlbum: ((AlbumItem) -> Unit)? = null,
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    isItemEnabled: (YTItem) -> Boolean,
    isWide: Boolean = false,
) {
    val imageSize =
        if (isWide) {
            180.dp
        } else {
            currentGridThumbnailHeight()
        }
    val itemWidth = imageSize
    val itemHeight =
        imageSize + 4.dp + with(LocalDensity.current) { if (isWide) 40.sp.toDp() else 20.sp.toDp() + maxOf(12.sp.toDp(), 14.dp) }

    HomeGallery(shelf, 1, itemWidth, itemHeight, if (isWide) 12.dp else GridTileSpacing, isWide = isWide) { _, item ->
        CarouselItem(
            item,
            itemWidth,
            imageSize,
            isWide,
            isItemEnabled,
            onItemClick,
            onItemLongClick,
            onArtistClick,
            onAlbumClick,
            onPlayAlbum,
            currentSongId,
            isPlaying,
        )
    }
}

@Composable
private fun CarouselItem(
    item: YTItem,
    itemWidth: Dp,
    imageSize: Dp,
    isWide: Boolean,
    isItemEnabled: (YTItem) -> Boolean,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onArtistClick: ((String) -> Unit)?,
    onAlbumClick: ((String) -> Unit)?,
    onPlayAlbum: ((AlbumItem) -> Unit)?,
    currentSongId: String? = null,
    isPlaying: Boolean = false,
) {
    Box(Modifier.width(itemWidth).clipToBounds()) {
        val enabled = isItemEnabled(item)
        YTGridItem(
            item = item,
            onClick = { onItemClick(item) },
            onLongClick = onItemLongClick?.let { handler -> { handler(item) } },
            onArtistClick = onArtistClick.takeIf { enabled },
            onAlbumClick = onAlbumClick.takeIf { enabled },
            onAlbumPlay = onPlayAlbum?.let { play -> { (item as? AlbumItem)?.let(play) } },
            isCurrent = item.id == currentSongId,
            isPlaying = isPlaying,
            enabled = enabled,
            imageSize = imageSize,
            contentPadding = 0.dp,
            largeText = isWide,
            clickableMetadata = isWide,
        )
    }
}

@Composable
private fun HomeGridShelf(
    shelf: HomeShelf,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    onPlayAlbum: ((AlbumItem) -> Unit)? = null,
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    isItemEnabled: (YTItem) -> Boolean,
    isWide: Boolean = false,
) {
    val rows = shelf.rows ?: 2
    val useCards = rows == 2
    val imageSize =
        if (isWide) {
            180.dp
        } else {
            currentGridThumbnailHeight()
        }
    val rowHeight =
        if (useCards) {
            imageSize + 4.dp +
                with(LocalDensity.current) {
                    if (isWide) 40.sp.toDp() else 20.sp.toDp() + maxOf(12.sp.toDp(), 14.dp)
                }
        } else {
            maxOf(48.dp, with(LocalDensity.current) { 36.sp.toDp() })
        }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val itemWidth =
            if (useCards) {
                imageSize
            } else if (isWide) {
                420.dp
            } else {
                (maxWidth - 66.dp).coerceIn(240.dp, 346.dp)
            }
        HomeGallery(
            shelf,
            rows,
            itemWidth,
            rowHeight,
            if (useCards) (if (isWide) 10.dp else GridTileSpacing) else 18.dp,
            isWide = isWide,
        ) { _, item ->
            if (useCards) {
                CarouselItem(
                    item,
                    itemWidth,
                    imageSize,
                    isWide,
                    isItemEnabled,
                    onItemClick,
                    onItemLongClick,
                    onArtistClick,
                    onAlbumClick,
                    onPlayAlbum,
                    currentSongId,
                    isPlaying,
                )
            } else {
                GridShelfItem(
                    item,
                    itemWidth,
                    isWide,
                    isItemEnabled,
                    onItemClick,
                    onItemLongClick,
                    onArtistClick,
                    onAlbumClick,
                    onPlayAlbum,
                    currentSongId,
                    isPlaying,
                )
            }
        }
    }
}

@Composable
private fun GridShelfItem(
    item: YTItem,
    itemWidth: Dp,
    isWide: Boolean,
    isItemEnabled: (YTItem) -> Boolean,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onArtistClick: ((String) -> Unit)?,
    onAlbumClick: ((String) -> Unit)?,
    onPlayAlbum: ((AlbumItem) -> Unit)? = null,
    currentSongId: String? = null,
    isPlaying: Boolean = false,
) {
    Box(Modifier.width(itemWidth).clipToBounds()) {
        val enabled = isItemEnabled(item)
        YTListItem(
            item = item,
            onClick = { onItemClick(item) },
            onLongClick = onItemLongClick?.let { handler -> { handler(item) } },
            onShowMenu = onItemLongClick?.let { handler -> { handler(item) } },
            contentPadding = PaddingValues(0.dp),
            onArtistClick = onArtistClick.takeIf { enabled },
            onAlbumClick = onAlbumClick.takeIf { enabled },
            onAlbumPlay = onPlayAlbum?.let { play -> { (item as? AlbumItem)?.let(play) } },
            isCurrent = item.id == currentSongId,
            isPlaying = isPlaying,
            enabled = enabled,
            clickableMetadata = isWide,
        )
    }
}

@Composable
private fun HomeSpeedDialShelf(
    shelf: HomeShelf,
    onItemClick: (YTItem) -> Unit,
    onShowSpeedDialMenu: ((YTItem) -> Unit)?,
    onShowSpeedDialSecondaryMenu: ((YTItem) -> Unit)?,
    onShowSurpriseMenu: (() -> Unit)? = null,
    onShowSurpriseSecondaryMenu: (() -> Unit)? = null,
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    isItemEnabled: (YTItem) -> Boolean,
    isLandscape: Boolean = false,
    speedDialSurpriseAtEndOfFirstPage: Boolean = false,
    isWide: Boolean = false,
) {
    val horizontalPadding =
        if (isWide) {
            24.dp
        } else {
            16.dp
        }
    val gridState = rememberLazyGridState()
    SpeedDialGrid(
        items = shelf.items,
        pinnedIds = shelf.speedDialPinnedIds ?: emptyList(),
        surprisePinned = shelf.speedDialSurprisePinned ?: false,
        onItemClick = onItemClick,
        onShowSpeedDialMenu = onShowSpeedDialMenu,
        onShowSpeedDialSecondaryMenu = onShowSpeedDialSecondaryMenu,
        onShowSurpriseMenu = onShowSurpriseMenu,
        onShowSurpriseSecondaryMenu = onShowSurpriseSecondaryMenu,
        currentSongId = currentSongId,
        isPlaying = isPlaying,
        isItemEnabled = isItemEnabled,
        isLandscape = isLandscape,
        surpriseAtEndOfFirstPage = speedDialSurpriseAtEndOfFirstPage,
        modifier = if (isLandscape) Modifier else Modifier.padding(horizontal = horizontalPadding),
        contentPadding = if (isLandscape) PaddingValues(horizontal = horizontalPadding) else PaddingValues(0.dp),
        landscapeMaxItemSize = if (isWide) 170.dp else 136.dp,
        gridState = gridState,
    )
}

@Composable
private fun HomeMoodsShelf(
    shelf: HomeShelf,
    onItemClick: (YTItem) -> Unit,
    isItemEnabled: (YTItem) -> Boolean,
    isWide: Boolean = false,
) {
    val cardWidth =
        if (isWide) {
            240.dp
        } else {
            185.dp
        }
    HomeGallery(shelf, 4, cardWidth, 52.dp, 5.dp, rowSpacing = 5.dp, isWide = isWide) { index, item ->
        MoodsItem(item, index, shelf.items.size, cardWidth, isItemEnabled, onItemClick)
    }
}

@Composable
private fun HomeGallery(
    shelf: HomeShelf,
    rows: Int,
    itemWidth: Dp,
    rowHeight: Dp,
    pageSpacing: Dp,
    rowSpacing: Dp = 8.dp,
    isWide: Boolean,
    content: @Composable (Int, YTItem) -> Unit,
) {
    val state = rememberPagerState { (shelf.items.size + rows - 1) / rows }
    val flingBehavior = PagerDefaults.flingBehavior(state)
    HorizontalPager(
        state = state,
        pageSize = PageSize.Fixed(itemWidth),
        pageSpacing = pageSpacing,
        flingBehavior = flingBehavior,
        key = { page -> shelf.items[page * rows].homeKey(shelf.key, page * rows) },
        verticalAlignment = Alignment.Top,
        // Content padding (instead of outer padding) lets the next item peek in at the screen edge.
        contentPadding = PaddingValues(horizontal = if (isWide) 24.dp else GridScreenPadding),
        modifier =
            Modifier
                .fillMaxWidth()
                .height(rowHeight * rows + rowSpacing * (rows - 1))
                .clipToBounds()
                .carouselScroll(state, flingBehavior),
    ) { page ->
        Column(Modifier.width(itemWidth), verticalArrangement = Arrangement.spacedBy(rowSpacing)) {
            repeat(rows) { row ->
                val index = page * rows + row
                shelf.items.getOrNull(index)?.let { item ->
                    Box(Modifier.fillMaxWidth().height(rowHeight).clipToBounds()) { content(index, item) }
                }
            }
        }
    }
}

@Composable
private fun MoodsItem(
    item: YTItem,
    index: Int,
    count: Int,
    cardWidth: Dp,
    isItemEnabled: (YTItem) -> Boolean,
    onItemClick: (YTItem) -> Unit,
) {
    GenreCard(
        title = item.title,
        onClick = { if (isItemEnabled(item)) onItemClick(item) },
        shape =
            RoundedCornerShape(
                topStart = if (index == 0) 12.dp else 5.dp,
                topEnd = if (index == (count - 1) / 4 * 4) 12.dp else 5.dp,
                bottomStart = if (index == minOf(3, count - 1)) 12.dp else 5.dp,
                bottomEnd = if (index == count - 1) 12.dp else 5.dp,
            ),
        modifier = Modifier.width(cardWidth),
    )
}

private fun YTItem.homeKey(
    shelfKey: String,
    index: Int,
): String =
    when (this) {
        is SongItem -> "song_${shelfKey}_${id}_$index"
        is BrowseItem -> "browse_${shelfKey}_${id}_${params.orEmpty()}_$index"
        else -> "item_${shelfKey}_${id}_$index"
    }

@Composable
private fun HomeListShelf(
    shelf: HomeShelf,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    onPlayAlbum: ((AlbumItem) -> Unit)? = null,
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    isItemEnabled: (YTItem) -> Boolean,
    isWide: Boolean = false,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = if (isWide) 24.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (isWide) 8.dp else 4.dp),
    ) {
        shelf.items.forEach { item ->
            HomeListItem(
                item,
                onItemClick,
                onItemLongClick,
                onArtistClick,
                onAlbumClick,
                onPlayAlbum,
                currentSongId,
                isPlaying,
                isItemEnabled,
                isWide,
            )
        }
    }
}

@Composable
private fun HomeListItem(
    item: YTItem,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onArtistClick: ((String) -> Unit)?,
    onAlbumClick: ((String) -> Unit)?,
    onPlayAlbum: ((AlbumItem) -> Unit)?,
    currentSongId: String?,
    isPlaying: Boolean,
    isItemEnabled: (YTItem) -> Boolean,
    isWide: Boolean,
) {
    val enabled = isItemEnabled(item)
    YTListItem(
        item = item,
        onClick = { onItemClick(item) },
        onLongClick = onItemLongClick?.let { handler -> { handler(item) } },
        onArtistClick = onArtistClick.takeIf { enabled },
        onAlbumClick = onAlbumClick.takeIf { enabled },
        onAlbumPlay = onPlayAlbum?.let { play -> { (item as? AlbumItem)?.let(play) } },
        isCurrent = item.id == currentSongId,
        isPlaying = isPlaying,
        enabled = enabled,
        clickableMetadata = isWide,
    )
}
