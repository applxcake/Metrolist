package com.metrolist.shared.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.previewAspectRatio
import com.metrolist.shared.ui.components.GenreCard
import com.metrolist.shared.ui.components.ScrollableGridWithArrows
import com.metrolist.shared.ui.components.ScrollableRowWithArrows
import com.metrolist.shared.ui.components.SectionHeaderWithCarousel
import com.metrolist.shared.ui.components.SectionTitle
import com.metrolist.shared.ui.components.SpeedDialGrid
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.components.YTListItem
import com.metrolist.shared.ui.components.scrollGrid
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
    val speedDial: String,
    val newReleases: String,
    val similarTo: String,
    val podcastsForYou: String,
    val charts: String,
    val albumCharts: String,
    val editorialPlaylists: String,
    val recapPlaylists: String,
    val seeAll: String,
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
    onItemLongClick: (YTItem) -> Unit,
    onNavigateToBrowse: (String, String?, String) -> Unit,
    onNavigateToHomeSection: (String, String) -> Unit,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    shelves: List<HomeShelf>? = null,
    shelfContent: @Composable LazyItemScope.(HomeShelf) -> Boolean = { false },
    onShowSurpriseMenu: (() -> Unit)? = null,
    isLandscape: Boolean = false,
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
            verticalArrangement = Arrangement.spacedBy(if (isWide) 40.dp else 24.dp),
        ) {
            header?.invoke(this)

            renderHomeShelves(
                shelves = effectiveShelves,
                text = text,
                onItemClick = onItemClick,
                onItemLongClick = onItemLongClick,
                onNavigateToBrowse = onNavigateToBrowse,
                onArtistClick = onArtistClick,
                onAlbumClick = onAlbumClick,
                shelfContent = shelfContent,
                onShowSurpriseMenu = onShowSurpriseMenu,
                isLandscape = isLandscape,
                isWide = isWide,
            )
        }
    }
}

fun LazyListScope.renderHomeShelves(
    shelves: List<HomeShelf>,
    text: HomeContentText,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onNavigateToBrowse: (String, String?, String) -> Unit,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    shelfContent: @Composable LazyItemScope.(HomeShelf) -> Boolean = { false },
    onShowSurpriseMenu: (() -> Unit)? = null,
    isLandscape: Boolean = false,
    isWide: Boolean = false,
) {
    items(shelves, key = { it.key }) { shelf ->
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            Box(modifier = if (isWide) Modifier.widthIn(max = 1400.dp).fillMaxWidth() else Modifier.fillMaxWidth()) {
                if (!shelfContent(shelf)) {
                    DefaultHomeShelf(
                        shelf = shelf,
                        text = text,
                        onItemClick = onItemClick,
                        onItemLongClick = onItemLongClick,
                        onNavigateToBrowse = onNavigateToBrowse,
                        onArtistClick = onArtistClick,
                        onAlbumClick = onAlbumClick,
                        onShowSurpriseMenu = onShowSurpriseMenu,
                        isLandscape = isLandscape,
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
    text: HomeContentText,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onNavigateToBrowse: (String, String?, String) -> Unit,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    onShowSurpriseMenu: (() -> Unit)? = null,
    isLandscape: Boolean = false,
    isWide: Boolean = false,
) {
    val seeAllClick =
        shelf.browseId?.let { browseId ->
            { onNavigateToBrowse(browseId, shelf.params, shelf.title) }
        }

    when (shelf.style) {
        HomeShelfStyle.CAROUSEL, HomeShelfStyle.ALBUM_CAROUSEL, HomeShelfStyle.SIMILAR_TO -> {
            HomeCarouselShelf(
                shelf = shelf,
                onItemClick = onItemClick,
                onItemLongClick = onItemLongClick,
                onArtistClick = onArtistClick,
                onAlbumClick = onAlbumClick,
                seeAllLabel = text.seeAll,
                onSeeAllClick = seeAllClick,
                isWide = isWide,
            )
        }

        HomeShelfStyle.SPEED_DIAL -> {
            HomeSpeedDialShelf(
                shelf = shelf,
                onItemClick = onItemClick,
                onShowSpeedDialMenu = onItemLongClick,
                onShowSurpriseMenu = onShowSurpriseMenu,
                isLandscape = isLandscape,
                isWide = isWide,
            )
        }

        HomeShelfStyle.SONG_GRID -> {
            HomeGridShelf(
                shelf = shelf,
                onItemClick = onItemClick,
                onItemLongClick = onItemLongClick,
                onArtistClick = onArtistClick,
                onAlbumClick = onAlbumClick,
                seeAllLabel = text.seeAll,
                onSeeAllClick = seeAllClick,
                isWide = isWide,
            )
        }

        HomeShelfStyle.MOOD_AND_GENRES -> {
            Column(Modifier.fillMaxWidth()) {
                SectionTitle(
                    title = shelf.title,
                    modifier = Modifier.padding(horizontal = if (isWide) 24.dp else 16.dp),
                    seeAllLabel = text.seeAll,
                    onClick = seeAllClick,
                    isWide = isWide,
                )
                Spacer(Modifier.height(if (isWide) 14.dp else 8.dp))
                HomeMoodsShelf(shelf, onItemClick, isWide)
            }
        }

        HomeShelfStyle.SONG_LIST -> {
            Column(Modifier.fillMaxWidth()) {
                SectionTitle(
                    title = shelf.title,
                    modifier = Modifier.padding(horizontal = if (isWide) 24.dp else 16.dp),
                    seeAllLabel = text.seeAll,
                    onClick = seeAllClick,
                    isWide = isWide,
                )
                Spacer(Modifier.height(if (isWide) 14.dp else 8.dp))
                HomeListShelf(shelf, onItemClick, onItemLongClick, onArtistClick, onAlbumClick, isWide)
            }
        }
    }
}

@Composable
private fun HomeCarouselShelf(
    shelf: HomeShelf,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    seeAllLabel: String? = null,
    onSeeAllClick: (() -> Unit)? = null,
    isWide: Boolean = false,
) {
    val itemWidth = if (isWide) 240.dp else 150.dp
    val imageSize = if (isWide) 230.dp else 140.dp

    ScrollableRowWithArrows(
        title = shelf.title,
        isWide = isWide,
        seeAllLabel = seeAllLabel,
        onSeeAllClick = onSeeAllClick,
    ) { state ->
        LazyRow(
            state = state,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = if (isWide) 24.dp else 12.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isWide) 16.dp else 12.dp),
        ) {
            itemsIndexed(shelf.items, key = { index: Int, item: YTItem -> item.homeKey(shelf.key, index) }) { _, item: YTItem ->
                val aspectRatio = (item as? SongItem)?.previewAspectRatio ?: 1f
                val actualWidth = if (isWide && aspectRatio != 1f) 410.dp else itemWidth

                Box(Modifier.width(actualWidth)) {
                    YTGridItem(
                        item = item,
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongClick(item) },
                        onArtistClick = onArtistClick,
                        onAlbumClick = onAlbumClick,
                        imageSize = imageSize,
                        clickableMetadata = isWide,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeGridShelf(
    shelf: HomeShelf,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    seeAllLabel: String? = null,
    onSeeAllClick: (() -> Unit)? = null,
    isWide: Boolean = false,
) {
    val rows = shelf.rows ?: 2
    val itemWidth = if (isWide) 460.dp else 300.dp
    val gridHeight =
        if (isWide) {
            if (rows == 1) {
                120.dp
            } else if (rows == 2) {
                240.dp
            } else {
                360.dp
            }
        } else {
            if (rows == 1) {
                80.dp
            } else if (rows == 2) {
                160.dp
            } else {
                240.dp
            }
        }

    ScrollableGridWithArrows(
        title = shelf.title,
        isWide = isWide,
        seeAllLabel = seeAllLabel,
        onSeeAllClick = onSeeAllClick,
    ) { state ->
        LazyHorizontalGrid(
            state = state,
            rows = GridCells.Fixed(rows),
            modifier = Modifier.fillMaxWidth().height(gridHeight),
            contentPadding = PaddingValues(horizontal = if (isWide) 16.dp else 8.dp),
            horizontalArrangement = Arrangement.spacedBy(if (isWide) 12.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (isWide) 10.dp else 12.dp),
        ) {
            gridItemsIndexed(shelf.items, key = { index: Int, item: YTItem -> item.homeKey(shelf.key, index) }) { _, item ->
                Box(Modifier.width(itemWidth)) {
                    YTListItem(
                        item = item,
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongClick(item) },
                        onArtistClick = onArtistClick,
                        onAlbumClick = onAlbumClick,
                        clickableMetadata = isWide,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeSpeedDialShelf(
    shelf: HomeShelf,
    onItemClick: (YTItem) -> Unit,
    onShowSpeedDialMenu: (YTItem) -> Unit,
    onShowSurpriseMenu: (() -> Unit)? = null,
    isLandscape: Boolean = false,
    isWide: Boolean = false,
) {
    val gridState = rememberLazyGridState()
    Column(Modifier.fillMaxWidth()) {
        SectionHeaderWithCarousel(
            title = shelf.title,
            isWide = isWide,
            onPrevious = { scrollGrid(gridState, -1) },
            onNext = { scrollGrid(gridState, 1) },
        )
        Spacer(Modifier.height(8.dp))
        SpeedDialGrid(
            items = shelf.items,
            pinnedIds = shelf.speedDialPinnedIds ?: emptyList(),
            surprisePinned = shelf.speedDialSurprisePinned ?: false,
            onItemClick = onItemClick,
            onShowSpeedDialMenu = onShowSpeedDialMenu,
            onShowSurpriseMenu = onShowSurpriseMenu,
            isLandscape = isLandscape,
            gridState = gridState,
            modifier = Modifier.padding(horizontal = if (isWide) 24.dp else 16.dp),
            landscapeMaxItemSize = if (isWide) 170.dp else 136.dp,
        )
    }
}

@Composable
private fun HomeMoodsShelf(
    shelf: HomeShelf,
    onItemClick: (YTItem) -> Unit,
    isWide: Boolean = false,
) {
    val cardWidth = if (isWide) 300.dp else 180.dp

    FlowRow(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = if (isWide) 24.dp else 16.dp),
        horizontalArrangement = Arrangement.spacedBy(if (isWide) 12.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(if (isWide) 10.dp else 8.dp),
        maxItemsInEachRow = Int.MAX_VALUE,
    ) {
        shelf.items.forEach { item ->
            GenreCard(
                title = item.title,
                onClick = { onItemClick(item) },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.width(cardWidth),
            )
        }
    }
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
    onItemLongClick: (YTItem) -> Unit,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    isWide: Boolean = false,
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = if (isWide) 24.dp else 16.dp),
        verticalArrangement = Arrangement.spacedBy(if (isWide) 8.dp else 4.dp),
    ) {
        shelf.items.forEach { item ->
            YTListItem(
                item = item,
                onClick = { onItemClick(item) },
                onLongClick = { onItemLongClick(item) },
                onArtistClick = onArtistClick,
                onAlbumClick = onAlbumClick,
                clickableMetadata = isWide,
            )
        }
    }
}
