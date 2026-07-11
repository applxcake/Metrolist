/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.SearchState
import com.metrolist.desktop.ui.components.ChipsRow
import com.metrolist.desktop.ui.components.NavigationTitle
import com.metrolist.desktop.ui.components.YTListItem
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.LoadingScreen

@Composable
fun SearchResultsList(colorScheme: ColorScheme) {
    val searchSummary = SearchState.searchSummaryPage
    val searchResult = SearchState.searchResultPage
    val selectedFilter = SearchState.selectedSearchFilter
    val isLoading = SearchState.isSearchLoading
    val lazyListState = rememberLazyListState()

    Column(modifier = Modifier.fillMaxSize()) {
        ChipsRow(
            chips = listOf(
                null to "All",
                SearchFilter.SONG to "Songs",
                SearchFilter.VIDEO to "Videos",
                SearchFilter.ALBUM to "Albums",
                SearchFilter.ARTIST to "Artists",
                SearchFilter.FEATURED_PLAYLIST to "Featured Playlists",
                SearchFilter.COMMUNITY_PLAYLIST to "Community Playlists",
                SearchFilter.PODCAST to "Podcasts",
                SearchFilter.PROFILE to "Profiles",
            ),
            currentValue = selectedFilter,
            onValueUpdate = { SearchState.updateSearchFilter(it) },
        )

        Box(modifier = Modifier.weight(1f)) {
            if (isLoading && searchSummary == null && searchResult == null) {
                LoadingScreen()
            } else if (selectedFilter == null) {
                if (searchSummary == null || searchSummary.summaries.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("No results found", color = colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 32.dp),
                    ) {
                        searchSummary.summaries.forEachIndexed { sectionIndex, summary ->
                            if (summary.title.isNotBlank()) {
                                item(key = "heading_${sectionIndex}_${summary.title}") {
                                    NavigationTitle(
                                        title = summary.title,
                                        onClick = {
                                            val filter = summaryFilter(summary.title, summary.items)
                                            if (filter != null) SearchState.updateSearchFilter(filter)
                                        },
                                    )
                                }
                            }

                            val sectionSongs = summary.items.filterIsInstance<SongItem>()
                            itemsIndexed(summary.items, key = { index, item -> "${item::class.simpleName}_${item.id}_$index" }) { _, item ->
                                Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                                    YTListItem(item, colorScheme) {
                                        if (item is SongItem) {
                                            PlayerState.playTrack(item, sectionSongs)
                                        }
                                    }
                                }
                            }

                            if (summary.title.isNotBlank()) {
                                item(key = "spacer_${sectionIndex}_${summary.title}") {
                                    Spacer(Modifier.height(16.dp))
                                }
                            }
                        }
                    }
                }
            } else {
                if (searchResult == null || searchResult.items.isEmpty()) {
                    if (!isLoading) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text("No results found", color = colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    LazyColumn(
                        state = lazyListState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 32.dp),
                    ) {
                        val sectionSongs = searchResult.items.filterIsInstance<SongItem>()
                        itemsIndexed(searchResult.items, key = { index, item -> "${item::class.simpleName}_${item.id}_$index" }) { _, item ->
                            Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                                YTListItem(item, colorScheme) {
                                    if (item is SongItem) {
                                        PlayerState.playTrack(item, sectionSongs)
                                    }
                                }
                            }
                        }

                        if (isLoading) {
                            item {
                                LoadingScreen(
                                    modifier = Modifier.fillMaxWidth().height(120.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun summaryFilter(title: String, items: List<com.metrolist.shared.model.YTItem>): SearchFilter? {
    val itemTypes = items.map { it::class }.distinct()
    if (itemTypes.size == 1) {
        return when (items.firstOrNull()) {
            is AlbumItem -> SearchFilter.ALBUM
            is ArtistItem -> SearchFilter.ARTIST
            is PodcastItem -> SearchFilter.PODCAST
            is PlaylistItem -> null // The model does not distinguish featured from community playlists.
            is SongItem -> if (items.all { (it as SongItem).musicVideoType != null }) SearchFilter.VIDEO else SearchFilter.SONG
            else -> null
        }
    }

    val normalizedTitle = title.trim().lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
    return SearchFilter.entries.firstOrNull {
        it.label.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim() == normalizedTitle
    }
}
