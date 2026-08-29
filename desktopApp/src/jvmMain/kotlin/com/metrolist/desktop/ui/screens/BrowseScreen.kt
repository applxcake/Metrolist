/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.BrowseState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.ui.components.NavigationTitle
import com.metrolist.desktop.ui.components.NavigationTitleWithCarousel
import com.metrolist.desktop.ui.components.YTGridItem
import com.metrolist.desktop.ui.components.YTListItem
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
import com.metrolist.shared.ui.components.LoadingScreen
import kotlinx.coroutines.launch

@Composable
fun BrowseScreen(colorScheme: ColorScheme) {
    val pageData = BrowseState.browsePageData
    val pageTitle = pageData.title ?: BrowseState.selectedBrowseTitle

    if (BrowseState.isBrowseLoading && pageData.sections.isEmpty()) {
        LoadingScreen()
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val isWide = maxWidth >= 960.dp
        val horizontalPadding = if (isWide) (maxWidth - 1400.dp).coerceAtLeast(0.dp) / 2 else 0.dp

        if (pageData.sections.size == 1) {
            val section = pageData.sections.first()
            val sectionSongs = remember(section.items) { section.items.filterIsInstance<SongItem>() }
            val isSongsOnly = remember(section.items) { section.items.all { it is SongItem } }
            val isList = section.isListStyle || isSongsOnly
            val titleToUse =
                if (!pageTitle.isNullOrBlank()) pageTitle else section.title.ifBlank { "Browse" }

            val scope = rememberCoroutineScope()

            if (isList) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = horizontalPadding, end = horizontalPadding, bottom = 32.dp),
                ) {
                    item(key = "header") {
                        NavigationTitle(
                            title = titleToUse,
                            onClick = null,
                            modifier = Modifier.padding(horizontal = 0.dp),
                        )
                    }

                    itemsIndexed(
                        section.items,
                        key = { index, item -> "${item::class.simpleName}_${item.id}_$index" },
                    ) { _, item ->
                        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp)) {
                            YTListItem(item, colorScheme) {
                                openBrowseItem(item, sectionSongs)
                            }
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 160.dp),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding =
                        PaddingValues(
                            start = horizontalPadding + 16.dp,
                            end = horizontalPadding + 16.dp,
                            top = 8.dp,
                            bottom = 32.dp,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "header") {
                        NavigationTitle(
                            title = titleToUse,
                            onClick = null,
                            modifier = Modifier.padding(horizontal = 0.dp),
                        )
                    }

                    itemsIndexed(
                        section.items,
                        key = { index, item -> "${item::class.simpleName}_${item.id}_$index" },
                    ) { _, item ->
                        val bringIntoViewRequester = remember { BringIntoViewRequester() }
                        YTGridItem(
                            item = item,
                            colorScheme = colorScheme,
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .bringIntoViewRequester(bringIntoViewRequester)
                                    .onFocusChanged { if (it.hasFocus) scope.launch { bringIntoViewRequester.bringIntoView() } },
                            imageShape = RoundedCornerShape(12.dp),
                        ) {
                            openBrowseItem(item, sectionSongs)
                        }
                    }
                }
            }
            return@BoxWithConstraints
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = horizontalPadding, end = horizontalPadding, bottom = 32.dp),
        ) {
            pageData.sections.forEachIndexed { index, section ->
                if (section.items.isNotEmpty()) {
                    val sectionSongs = section.items.filterIsInstance<SongItem>()
                    val isSongsOnly = section.items.all { it is SongItem }
                    val titleToUse =
                        if (!pageTitle.isNullOrBlank() &&
                            (
                                pageData.sections.size == 1 || section.title.isBlank() ||
                                    section.title.equals(
                                        "Tracks",
                                        ignoreCase = true,
                                    ) ||
                                    section.title.equals("Results", ignoreCase = true) ||
                                    section.title.equals("Items", ignoreCase = true)
                            )
                        ) {
                            pageTitle
                        } else {
                            section.title
                        }
                    item(key = "browse_${section.title}_$index") {
                        if (section.isListStyle || isSongsOnly) {
                            BrowseListSection(section.copy(title = titleToUse), section.items, sectionSongs, colorScheme, index)
                        } else {
                            BrowseCarouselSection(section.copy(title = titleToUse), sectionSongs, colorScheme, index)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowseCarouselSection(
    section: HomeSection,
    sectionSongs: List<SongItem>,
    colorScheme: ColorScheme,
    index: Int,
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val visibleItemCount = remember { 4 }

    NavigationTitleWithCarousel(
        title = section.title,
        onClick =
            section.browseId?.let { browseId ->
                { BrowseState.fetchBrowseData(browseId, section.params, section.title) }
            },
        onPrevious = {
            scope.launch {
                listState.animateScrollToItem((listState.firstVisibleItemIndex - visibleItemCount).coerceAtLeast(0))
            }
        },
        onNext = {
            scope.launch {
                listState.animateScrollToItem((listState.firstVisibleItemIndex + visibleItemCount).coerceAtMost(section.items.size - 1))
            }
        },
    )

    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth().height(228.dp).horizontalWheelScroll(listState),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 32.dp),
    ) {
        itemsIndexed(section.items, key = { itemIndex, item -> "${item::class.simpleName}_${item.id}_$itemIndex" }) { _, item ->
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
            ) {
                openBrowseItem(item, sectionSongs)
            }
        }
    }

    Spacer(Modifier.height(24.dp))
}

@Composable
private fun BrowseListSection(
    section: HomeSection,
    items: List<YTItem>,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    index: Int,
) {
    val gridState = rememberLazyGridState()

    NavigationTitle(
        title = section.title,
        onClick =
            section.browseId?.let { browseId ->
                { BrowseState.fetchBrowseData(browseId, section.params, section.title) }
            },
    )

    LazyHorizontalGrid(
        rows =
            GridCells.Fixed(
                when {
                    items.size <= 4 -> 1
                    items.size <= 8 -> 2
                    items.size <= 16 -> 4
                    else -> 5
                },
            ),
        state = gridState,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(
                    when {
                        items.size <= 4 -> 68.dp
                        items.size <= 8 -> 140.dp
                        items.size <= 16 -> 276.dp
                        else -> 344.dp
                    },
                ).horizontalWheelScroll(gridState),
        contentPadding = PaddingValues(horizontal = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(items.withDuplicateSafeKeys(), key = { it.first }) { (_, item) ->
            Box(Modifier.width(280.dp)) {
                YTListItem(item, colorScheme) {
                    openBrowseItem(item, songs)
                }
            }
        }
    }

    Spacer(Modifier.height(24.dp))
}

private fun List<YTItem>.withDuplicateSafeKeys(): List<Pair<String, YTItem>> =
    mapIndexed { index, item -> "${item::class.simpleName}_${item.id}_$index" to item }

private fun openBrowseItem(
    item: YTItem,
    songs: List<SongItem>,
) {
    when (item) {
        is SongItem -> {
            PlayerState.playTrack(item, songs.ifEmpty { null })
        }

        is AlbumItem -> {
            PlaylistAlbumState.fetchAlbumData(item.id)
        }

        is ArtistItem -> {
            ArtistState.fetchArtistData(item.id)
        }

        is PlaylistItem -> {
            PlaylistAlbumState.fetchPlaylistData(item.id, item.thumbnail)
        }

        is BrowseItem -> {
            BrowseState.fetchBrowseData(item.id, item.params, item.title)
        }

        is PodcastItem -> {
            PodcastState.fetch(item.id)
        }

        is EpisodeItem -> {
            PlayerState.playTrack(item.toSongItem())
        }
    }
}
