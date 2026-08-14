package com.metrolist.shared.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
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
import com.metrolist.shared.ui.components.GenreCard
import com.metrolist.shared.ui.components.SectionTitle
import com.metrolist.shared.ui.components.SpeedDialGrid
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.components.YTListItem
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
    val loading: String = "Loading",
    val tryAgain: String = "Try again",
    val homeUnavailable: String = "Home unavailable",
)

@Composable
fun HomeContent(
    uiState: HomeUiState,
    text: HomeContentText,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onNavigateToBrowse: (String, String?, String) -> Unit,
    onNavigateToHomeSection: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    shelves: List<HomeShelf> = remember(uiState, text) { HomeShelfBuilder.build(uiState, text) },
    shelfContent: @Composable LazyItemScope.(HomeShelf) -> Boolean = { false },
    onShowSurpriseMenu: (() -> Unit)? = null,
    isLandscape: Boolean = false,
    header: (LazyListScope.() -> Unit)? = null,
) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        header?.invoke(this)

        renderHomeShelves(
            shelves = shelves,
            text = text,
            onItemClick = onItemClick,
            onItemLongClick = onItemLongClick,
            onNavigateToBrowse = onNavigateToBrowse,
            shelfContent = shelfContent,
            onShowSurpriseMenu = onShowSurpriseMenu,
            isLandscape = isLandscape,
        )
    }
}

fun LazyListScope.renderHomeShelves(
    shelves: List<HomeShelf>,
    text: HomeContentText,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onNavigateToBrowse: (String, String?, String) -> Unit,
    shelfContent: @Composable LazyItemScope.(HomeShelf) -> Boolean = { false },
    onShowSurpriseMenu: (() -> Unit)? = null,
    isLandscape: Boolean = false,
) {
    items(shelves, key = { it.key }) { shelf ->
        if (!shelfContent(shelf)) {
            DefaultHomeShelf(shelf, text, onItemClick, onItemLongClick, onNavigateToBrowse, onShowSurpriseMenu, isLandscape)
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
    onShowSurpriseMenu: (() -> Unit)? = null,
    isLandscape: Boolean = false,
) {
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(
            title = shelf.title,
            modifier = Modifier.padding(horizontal = 16.dp),
            seeAllLabel = text.seeAll,
            onClick =
                shelf.browseId?.let { browseId ->
                    { onNavigateToBrowse(browseId, shelf.params, shelf.title) }
                },
        )

        Spacer(Modifier.height(8.dp))

        when (shelf.style) {
            HomeShelfStyle.CAROUSEL, HomeShelfStyle.ALBUM_CAROUSEL -> {
                HomeCarouselShelf(shelf, onItemClick, onItemLongClick)
            }

            HomeShelfStyle.SPEED_DIAL -> {
                HomeSpeedDialShelf(shelf, onItemClick, onItemLongClick, onShowSurpriseMenu, isLandscape)
            }

            HomeShelfStyle.SONG_GRID -> {
                HomeGridShelf(shelf, onItemClick, onItemLongClick)
            }

            HomeShelfStyle.MOOD_AND_GENRES -> {
                HomeMoodsShelf(shelf, onItemClick)
            }

            HomeShelfStyle.SONG_LIST -> {
                HomeListShelf(shelf, onItemClick, onItemLongClick)
            }

            HomeShelfStyle.SIMILAR_TO -> {
                HomeCarouselShelf(shelf, onItemClick, onItemLongClick)
            }
        }
    }
}

@Composable
private fun HomeCarouselShelf(
    shelf: HomeShelf,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(shelf.items, key = { index: Int, item: YTItem -> item.homeKey(shelf.key, index) }) { _, item: YTItem ->
            Box(Modifier.width(150.dp)) {
                YTGridItem(
                    item = item,
                    onClick = { onItemClick(item) },
                    onLongClick = { onItemLongClick(item) },
                )
            }
        }
    }
}

@Composable
private fun HomeGridShelf(
    shelf: HomeShelf,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
) {
    val rows = shelf.rows ?: 2
    LazyHorizontalGrid(
        rows = GridCells.Fixed(rows),
        modifier =
            Modifier.fillMaxWidth().height(
                if (rows == 1) {
                    80.dp
                } else if (rows == 2) {
                    160.dp
                } else {
                    240.dp
                },
            ),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        gridItemsIndexed(shelf.items, key = { index: Int, item: YTItem -> item.homeKey(shelf.key, index) }) { _, item ->
            Box(Modifier.width(300.dp)) {
                YTListItem(
                    item = item,
                    onClick = { onItemClick(item) },
                    onLongClick = { onItemLongClick(item) },
                )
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
) {
    SpeedDialGrid(
        items = shelf.items,
        pinnedIds = shelf.speedDialPinnedIds ?: emptyList(),
        surprisePinned = shelf.speedDialSurprisePinned ?: false,
        onItemClick = onItemClick,
        onShowSpeedDialMenu = onShowSpeedDialMenu,
        onShowSurpriseMenu = onShowSurpriseMenu,
        isLandscape = isLandscape,
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun HomeMoodsShelf(
    shelf: HomeShelf,
    onItemClick: (YTItem) -> Unit,
) {
    LazyHorizontalGrid(
        rows = GridCells.Fixed(4),
        modifier = Modifier.fillMaxWidth().height(220.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        gridItemsIndexed(shelf.items, key = { index: Int, item: YTItem -> item.homeKey(shelf.key, index) }) { _, item ->
            GenreCard(
                title = item.title,
                onClick = { onItemClick(item) },
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.width(180.dp),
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
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        shelf.items.take(10).forEach { item ->
            YTListItem(
                item = item,
                onClick = { onItemClick(item) },
                onLongClick = { onItemLongClick(item) },
            )
        }
    }
}
