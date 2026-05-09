/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens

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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.state.ArtistState
import com.metrolist.composeApp.state.PlaylistAlbumState
import com.metrolist.composeApp.state.PlayerState
import com.metrolist.composeApp.state.SearchState
import com.metrolist.composeApp.ui.components.ChipsRow
import com.metrolist.composeApp.ui.components.NavigationTitle
import com.metrolist.composeApp.ui.components.YTListItem
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SearchFilter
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
            chips =
                listOf(
                    null to "All",
                    SearchFilter.SONG to "Songs",
                    SearchFilter.VIDEO to "Videos",
                    SearchFilter.ALBUM to "Albums",
                    SearchFilter.ARTIST to "Artists",
                    SearchFilter.FEATURED_PLAYLIST to "Featured Playlists",
                    SearchFilter.COMMUNITY_PLAYLIST to "Community Playlists",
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
                        searchSummary.summaries.forEach { summary ->
                            item {
                                NavigationTitle(
                                    title = summary.title,
                                    onClick = {
                                        val filter =
                                            when (summary.title) {
                                                "Songs" -> SearchFilter.SONG
                                                "Videos" -> SearchFilter.VIDEO
                                                "Albums" -> SearchFilter.ALBUM
                                                "Artists" -> SearchFilter.ARTIST
                                                "Community playlists" -> SearchFilter.COMMUNITY_PLAYLIST
                                                "Featured playlists" -> SearchFilter.FEATURED_PLAYLIST
                                                else -> null
                                            }
                                        if (filter != null) SearchState.updateSearchFilter(filter)
                                    },
                                )
                            }

                            items(summary.items) { item ->
                                val sectionSongs = summary.items.filterIsInstance<SongItem>()
                                Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                                    YTListItem(item, colorScheme) {
                                        if (item is SongItem) {
                                            PlayerState.playTrack(item, sectionSongs)
                                        } else if (item is AlbumItem) {
                                            PlaylistAlbumState.fetchAlbumData(item.id)
                                        } else if (item is ArtistItem) {
                                            ArtistState.fetchArtistData(item.id)
                                        } else if (item is PlaylistItem) {
                                            PlaylistAlbumState.fetchPlaylistData(item.id)
                                        }
                                    }
                                }
                            }

                            item {
                                Spacer(Modifier.height(16.dp))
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
                        items(searchResult.items) { item ->
                            val sectionSongs = searchResult.items.filterIsInstance<SongItem>()
                            Box(modifier = Modifier.padding(horizontal = 24.dp)) {
                                YTListItem(item, colorScheme) {
                                    if (item is SongItem) {
                                        PlayerState.playTrack(item, sectionSongs)
                                    } else if (item is AlbumItem) {
                                        PlaylistAlbumState.fetchAlbumData(item.id)
                                    } else if (item is ArtistItem) {
                                        ArtistState.fetchArtistData(item.id)
                                    } else if (item is PlaylistItem) {
                                        PlaylistAlbumState.fetchPlaylistData(item.id)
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
