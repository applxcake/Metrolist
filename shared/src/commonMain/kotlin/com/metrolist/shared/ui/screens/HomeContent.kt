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
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.previewAspectRatio
import com.metrolist.shared.ui.components.GenreCard
import com.metrolist.shared.ui.components.SectionTitle
import com.metrolist.shared.ui.components.SpeedDialGrid
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.components.YTListItem
import com.metrolist.shared.ui.utils.carouselScroll
import com.metrolist.shared.viewmodels.HomeViewModel.HomeUiState
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed

enum class HomeShelfStyle {
    CAROUSEL,
    SONG_GRID,
    SPEED_DIAL,
    MOOD_AND_GENRES,
    SONG_LIST,
    ALBUM_CAROUSEL,
    SIMILAR_TO,
}

data class HomeShelf(
    val key: String,
    val title: String,
    val items: List<YTItem>,
    val style: HomeShelfStyle,
    val rows: Int? = null,
    val browseId: String? = null,
    val params: String? = null,
    val speedDialPinnedIds: List<String>? = null,
    val speedDialSurprisePinned: Boolean? = null,
)

data class HomeContentText(
    val moodsAndGenres: String,
    val footerGreeting: String,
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
    onSpeedDialItemLongClick: ((YTItem) -> Unit)? = onItemLongClick,
    onSpeedDialItemSecondaryClick: ((YTItem) -> Unit)? = null,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    isItemEnabled: (YTItem) -> Boolean = { true },
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    shelves: List<HomeShelf>? = null,
    shelfContent: @Composable LazyItemScope.(HomeShelf) -> Boolean = { false },
    onShowSurpriseMenu: (() -> Unit)? = null,
    onShowSurpriseSecondaryMenu: (() -> Unit)? = null,
    onLoadMoreRetry: (() -> Unit)? = null,
    isLandscape: Boolean = false,
    speedDialSurpriseAtEndOfFirstPage: Boolean = false,
    header: (LazyListScope.() -> Unit)? = null,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val isWide = maxWidth > 840.dp
        val effectiveShelves =
            shelves ?: remember(uiState, text, isWide) {
                HomeShelfBuilder.build(uiState, text, maxWidth)
            }

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
            verticalArrangement = Arrangement.spacedBy(if (isWide) 16.dp else 8.dp),
        ) {
            header?.invoke(this)

            renderHomeShelves(
                shelves = effectiveShelves,
                onItemClick = onItemClick,
                onItemLongClick = onItemLongClick,
                onSpeedDialItemLongClick = onSpeedDialItemLongClick,
                onSpeedDialItemSecondaryClick = onSpeedDialItemSecondaryClick,
                onArtistClick = onArtistClick,
                onAlbumClick = onAlbumClick,
                isItemEnabled = isItemEnabled,
                shelfContent = shelfContent,
                onShowSurpriseMenu = onShowSurpriseMenu,
                onShowSurpriseSecondaryMenu = onShowSurpriseSecondaryMenu,
                isLandscape = isLandscape,
                speedDialSurpriseAtEndOfFirstPage = speedDialSurpriseAtEndOfFirstPage,
                isWide = isWide,
            )

            if (!uiState.isLoading && uiState.error.isNullOrBlank()) {
                item(key = "home_footer") {
                    if (uiState.loadMoreError && onLoadMoreRetry != null) {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            TextButton(onClick = onLoadMoreRetry) { Text(text.tryAgain) }
                        }
                    } else {
                        Text(
                            text = text.footerGreeting,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

fun LazyListScope.renderHomeShelves(
    shelves: List<HomeShelf>,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onSpeedDialItemLongClick: ((YTItem) -> Unit)?,
    onSpeedDialItemSecondaryClick: ((YTItem) -> Unit)?,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    isItemEnabled: (YTItem) -> Boolean = { true },
    shelfContent: @Composable LazyItemScope.(HomeShelf) -> Boolean = { false },
    onShowSurpriseMenu: (() -> Unit)? = null,
    onShowSurpriseSecondaryMenu: (() -> Unit)? = null,
    isLandscape: Boolean = false,
    speedDialSurpriseAtEndOfFirstPage: Boolean = false,
    isWide: Boolean = false,
) {
    items(shelves, key = { it.key }, contentType = { it.style }) { shelf ->
        Box(
            modifier = Modifier.fillMaxWidth().padding(bottom = if (isWide) 24.dp else 16.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(modifier = if (isWide) Modifier.widthIn(max = 1400.dp).fillMaxWidth() else Modifier.fillMaxWidth()) {
                if (!shelfContent(shelf)) {
                    DefaultHomeShelf(
                        shelf = shelf,
                        onItemClick = onItemClick,
                        onItemLongClick = onItemLongClick,
                        onSpeedDialItemLongClick = onSpeedDialItemLongClick,
                        onSpeedDialItemSecondaryClick = onSpeedDialItemSecondaryClick,
                        onArtistClick = onArtistClick,
                        onAlbumClick = onAlbumClick,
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

@Composable
private fun DefaultHomeShelf(
    shelf: HomeShelf,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onSpeedDialItemLongClick: ((YTItem) -> Unit)?,
    onSpeedDialItemSecondaryClick: ((YTItem) -> Unit)?,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    isItemEnabled: (YTItem) -> Boolean = { true },
    onShowSurpriseMenu: (() -> Unit)? = null,
    onShowSurpriseSecondaryMenu: (() -> Unit)? = null,
    isLandscape: Boolean = false,
    speedDialSurpriseAtEndOfFirstPage: Boolean = false,
    isWide: Boolean = false,
) {
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(
            title = shelf.title,
            modifier = Modifier.padding(horizontal = if (isWide) 24.dp else 16.dp),
            isWide = isWide,
        )
        Spacer(Modifier.height(if (isWide) 14.dp else 8.dp))

        when (shelf.style) {
            HomeShelfStyle.CAROUSEL, HomeShelfStyle.ALBUM_CAROUSEL, HomeShelfStyle.SIMILAR_TO -> {
                HomeCarouselShelf(
                    shelf,
                    onItemClick,
                    onItemLongClick,
                    onArtistClick,
                    onAlbumClick,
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
                    isItemEnabled,
                    isWide,
                )
            }
        }
    }
}

@Composable
private fun HomeCarouselShelf(
    shelf: HomeShelf,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: ((YTItem) -> Unit)?,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    isItemEnabled: (YTItem) -> Boolean,
    isWide: Boolean = false,
) {
    val rowState = rememberLazyListState()
    val itemWidth = if (isWide) 240.dp else 150.dp
    val imageSize = if (isWide) 230.dp else 140.dp

    LazyRow(
        state = rowState,
        modifier = Modifier.fillMaxWidth().carouselScroll(rowState),
        contentPadding = PaddingValues(horizontal = if (isWide) 24.dp else 12.dp),
        horizontalArrangement = Arrangement.spacedBy(if (isWide) 16.dp else 12.dp),
    ) {
        itemsIndexed(
            items = shelf.items,
            key = { index, item -> item.homeKey(shelf.key, index) },
            contentType = { _, item -> item::class },
        ) { _, item ->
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
            )
        }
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
) {
    val aspectRatio = (item as? SongItem)?.previewAspectRatio ?: 1f
    val actualWidth = if (isWide && aspectRatio != 1f) 410.dp else itemWidth

    Box(Modifier.width(actualWidth)) {
        val enabled = isItemEnabled(item)
        YTGridItem(
            item = item,
            onClick = { onItemClick(item) },
            onLongClick = onItemLongClick?.let { handler -> { handler(item) } },
            onArtistClick = onArtistClick.takeIf { enabled },
            onAlbumClick = onAlbumClick.takeIf { enabled },
            enabled = enabled,
            imageSize = imageSize,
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
    isItemEnabled: (YTItem) -> Boolean,
    isWide: Boolean = false,
) {
    val gridState = rememberLazyGridState()
    val rows = shelf.rows ?: 2
    val useWideSizing = isWide && shelf.key != "keep_listening"
    val itemWidth = if (useWideSizing) 460.dp else 300.dp
    val gridHeight =
        when {
            useWideSizing && rows == 1 -> 120.dp
            useWideSizing && rows == 2 -> 240.dp
            useWideSizing -> 360.dp
            rows == 1 -> 80.dp
            rows == 2 -> 160.dp
            else -> 240.dp
        }

    LazyHorizontalGrid(
        rows = GridCells.Fixed(rows),
        state = gridState,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(gridHeight)
                .carouselScroll(gridState),
        contentPadding = PaddingValues(horizontal = if (isWide) 16.dp else 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(if (useWideSizing) 10.dp else 12.dp),
    ) {
        gridItemsIndexed(shelf.items, key = { index: Int, item: YTItem -> item.homeKey(shelf.key, index) }) { _, item ->
            GridShelfItem(item, itemWidth, isWide, isItemEnabled, onItemClick, onItemLongClick, onArtistClick, onAlbumClick)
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
) {
    Box(Modifier.width(itemWidth)) {
        val enabled = isItemEnabled(item)
        YTListItem(
            item = item,
            onClick = { onItemClick(item) },
            onLongClick = onItemLongClick?.let { handler -> { handler(item) } },
            onArtistClick = onArtistClick.takeIf { enabled },
            onAlbumClick = onAlbumClick.takeIf { enabled },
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
    isItemEnabled: (YTItem) -> Boolean,
    isLandscape: Boolean = false,
    speedDialSurpriseAtEndOfFirstPage: Boolean = false,
    isWide: Boolean = false,
) {
    val horizontalPadding = if (isWide) 24.dp else 16.dp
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
    val gridState = rememberLazyGridState()
    val cardWidth = if (isWide) 300.dp else 180.dp
    val verticalSpacing = if (isWide) 10.dp else 8.dp

    LazyHorizontalGrid(
        rows = GridCells.Fixed(3),
        state = gridState,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(52.dp * 3 + verticalSpacing * 2)
                .carouselScroll(gridState),
        contentPadding = PaddingValues(horizontal = if (isWide) 24.dp else 16.dp),
        horizontalArrangement = Arrangement.spacedBy(if (isWide) 12.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
    ) {
        gridItemsIndexed(shelf.items, key = { index: Int, item: YTItem -> item.homeKey(shelf.key, index) }) { _, item ->
            MoodsItem(item, cardWidth, isItemEnabled, onItemClick)
        }
    }
}

@Composable
private fun MoodsItem(
    item: YTItem,
    cardWidth: Dp,
    isItemEnabled: (YTItem) -> Boolean,
    onItemClick: (YTItem) -> Unit,
) {
    GenreCard(
        title = item.title,
        onClick = { if (isItemEnabled(item)) onItemClick(item) },
        shape = RoundedCornerShape(8.dp),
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
    isItemEnabled: (YTItem) -> Boolean,
    isWide: Boolean = false,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = if (isWide) 24.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (isWide) 8.dp else 4.dp),
    ) {
        shelf.items.forEach { item ->
            val enabled = isItemEnabled(item)
            YTListItem(
                item = item,
                onClick = { onItemClick(item) },
                onLongClick = onItemLongClick?.let { handler -> { handler(item) } },
                onArtistClick = onArtistClick.takeIf { enabled },
                onAlbumClick = onAlbumClick.takeIf { enabled },
                enabled = enabled,
                clickableMetadata = isWide,
            )
        }
    }
}
