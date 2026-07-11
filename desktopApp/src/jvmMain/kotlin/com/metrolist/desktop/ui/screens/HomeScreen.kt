/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.BrowseState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.ui.components.ChipsRow
import com.metrolist.desktop.ui.components.NavigationTitle
import com.metrolist.desktop.ui.components.NavigationTitleWithCarousel
import com.metrolist.desktop.ui.components.YTGridItem
import com.metrolist.desktop.ui.components.YTListItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.LoadingScreen
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(colorScheme: ColorScheme) {
    val homePageData = HomeState.homePageData
    val isLoading = HomeState.isHomeLoading
    val selectedChip = HomeState.selectedChip

    if (isLoading && homePageData.sections.isEmpty()) {
        LoadingScreen()
    } else {
        val lazyListState = rememberLazyListState()

        LaunchedEffect(lazyListState) {
            snapshotFlow {
                if (lazyListState.firstVisibleItemIndex > 0) {
                    Int.MAX_VALUE
                } else {
                    lazyListState.firstVisibleItemScrollOffset
                }
            }.collect { ArtistState.topBarScrollOffset = it }
        }

        LazyColumn(
            state = lazyListState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
        ) {
            item {
                ChipsRow(
                    chips = homePageData.chips.map { it to it.title },
                    currentValue = selectedChip,
                    onValueUpdate = { HomeState.toggleChip(it) },
                )
            }

            homePageData.sections
                .filter { section -> Settings.shared.shouldShowHomeSection(section.title) }
                .forEachIndexed { index, section ->
                    val sectionSongs = section.items.filterIsInstance<SongItem>()
                    val isSongsOnly = section.items.isNotEmpty() && section.items.all { it is SongItem }

                    item(key = "section_${section.title}_$index") {
                        if (section.isListStyle || isSongsOnly) {
                            SongsGridSection(section, section.items, sectionSongs, colorScheme, index)
                        } else {
                            CarouselSection(section, sectionSongs, colorScheme, index)
                        }
                    }
                }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CarouselSection(
    section: HomeSection,
    sectionSongs: List<SongItem>,
    colorScheme: ColorScheme,
    index: Int,
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    // Calculate how many items are visible to scroll by a full page
    val visibleItemCount = remember {
        // Approximate visible items based on item width and spacing
        // Item width: 160.dp + 8.dp spacing = 168.dp
        // Screen width varies, but we can estimate ~4-5 items visible
        4
    }

    NavigationTitleWithCarousel(
        title = section.title,
        onClick =
            section.browseId?.let { browseId ->
                { BrowseState.fetchBrowseData(browseId, section.params, section.title) }
            },
        onPrevious = { 
            scope.launch { 
                val newIndex = (listState.firstVisibleItemIndex - visibleItemCount).coerceAtLeast(0)
                listState.animateScrollToItem(newIndex) 
            } 
        },
        onNext = { 
            scope.launch { 
                val newIndex = (listState.firstVisibleItemIndex + visibleItemCount).coerceAtMost(section.items.size - 1)
                listState.animateScrollToItem(newIndex) 
            } 
        },
    )

    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth().height(228.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(horizontal = 32.dp),
    ) {
        itemsIndexed(section.items, key = { innerIndex, item -> "${item::class.simpleName}_${item.id}_$innerIndex" }) { innerIndex, item ->
            YTGridItem(
                item = item,
                colorScheme = colorScheme,
                modifier = Modifier.width(160.dp),
                imageShape = RoundedCornerShape(12.dp),
            ) {
                if (item is SongItem) {
                    PlayerState.playTrack(item, sectionSongs.ifEmpty { null })
                } else if (item is BrowseItem) {
                    BrowseState.fetchBrowseData(item.id, item.params, item.title)
                }
            }
        }
    }

    Spacer(Modifier.height(24.dp))
}

@Composable
private fun SongsGridSection(
    section: HomeSection,
    items: List<YTItem>,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    index: Int,
) {
    val stateKey = "grid_${section.title}_$index"
    val gridState = HomeState.getLazyGridState(stateKey)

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
                ),
        contentPadding = PaddingValues(horizontal = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(items.mapIndexed { itemIndex, item -> "${item::class.simpleName}_${item.id}_$itemIndex" to item }, key = { it.first }) { (_, item) ->
            Box(Modifier.width(280.dp)) {
                YTListItem(item, colorScheme) {
                    if (item is SongItem) {
                        PlayerState.playTrack(item, songs.ifEmpty { null })
                    } else if (item is BrowseItem) {
                        BrowseState.fetchBrowseData(item.id, item.params, item.title)
                    }
                }
            }
        }
    }

    Spacer(Modifier.height(24.dp))
}
