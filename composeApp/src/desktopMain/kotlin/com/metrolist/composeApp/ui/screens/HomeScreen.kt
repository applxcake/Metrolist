/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens

import androidx.compose.foundation.gestures.animateScrollBy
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.state.ArtistState
import com.metrolist.composeApp.state.PlayerState
import com.metrolist.shared.settings.Settings
import com.metrolist.composeApp.state.HomeState
import com.metrolist.composeApp.ui.components.ChipsRow
import com.metrolist.composeApp.ui.components.NavigationTitle
import com.metrolist.composeApp.ui.components.YTGridItem
import com.metrolist.composeApp.ui.components.YTListItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.SongItem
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
                            SongsGridSection(section, sectionSongs, colorScheme, index)
                        } else {
                            CarouselSection(section, sectionSongs, colorScheme, index)
                        }
                    }
                }
        }
    }
}

@Composable
private fun CarouselSection(
    section: HomeSection,
    sectionSongs: List<SongItem>,
    colorScheme: ColorScheme,
    index: Int,
) {
    val stateKey = "carousel_${section.title}_$index"
    val listState = HomeState.getLazyListState(stateKey)
    val scope = rememberCoroutineScope()

    NavigationTitle(
        title = section.title,
        label = section.subtitle,
        onPlayAllClick =
            if (sectionSongs.isNotEmpty()) {
                { PlayerState.playTrack(sectionSongs.first(), sectionSongs) }
            } else {
                null
            },
        onClick =
            if (section.browseId != null) {
                {}
            } else {
                null
            },
        canScrollBack = listState.canScrollBackward,
        canScrollForward = listState.canScrollForward,
        onScrollBack = { scope.launch { listState.animateScrollBy(-480f) } },
        onScrollForward = { scope.launch { listState.animateScrollBy(480f) } },
    )

    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(section.items) { item ->
            YTGridItem(item, colorScheme) {
                if (item is SongItem) PlayerState.playTrack(item, sectionSongs.ifEmpty { null })
            }
        }
    }

    Spacer(Modifier.height(24.dp))
}

@Composable
private fun SongsGridSection(
    section: HomeSection,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    index: Int,
) {
    val stateKey = "grid_${section.title}_$index"
    val gridState = HomeState.getLazyGridState(stateKey)
    val scope = rememberCoroutineScope()

    NavigationTitle(
        title = section.title,
        label = section.subtitle,
        onPlayAllClick =
            if (songs.isNotEmpty()) {
                { PlayerState.playTrack(songs.first(), songs) }
            } else {
                null
            },
        onClick =
            if (section.browseId != null) {
                {}
            } else {
                null
            },
        canScrollBack = gridState.canScrollBackward,
        canScrollForward = gridState.canScrollForward,
        onScrollBack = { scope.launch { gridState.animateScrollBy(-560f) } },
        onScrollForward = { scope.launch { gridState.animateScrollBy(560f) } },
    )

    LazyHorizontalGrid(
        rows =
            GridCells.Fixed(
                when {
                    songs.size <= 4 -> 1
                    songs.size <= 8 -> 2
                    songs.size <= 16 -> 4
                    else -> 5
                },
            ),
        state = gridState,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(
                    when {
                        songs.size <= 4 -> 68.dp
                        songs.size <= 8 -> 140.dp
                        songs.size <= 16 -> 276.dp
                        else -> 344.dp
                    },
                ),
        contentPadding = PaddingValues(horizontal = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(songs) { song ->
            Box(Modifier.width(280.dp)) {
                YTListItem(song, colorScheme) {
                    PlayerState.playTrack(song, songs)
                }
            }
        }
    }

    Spacer(Modifier.height(24.dp))
}
