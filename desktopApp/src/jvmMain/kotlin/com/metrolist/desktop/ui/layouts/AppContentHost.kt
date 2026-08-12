/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.metrolist.desktop.ui.layouts

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.BrowseState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.ListenTogetherState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.state.SearchState
import com.metrolist.desktop.state.content.LibraryContentState
import com.metrolist.desktop.ui.screens.AlbumScreen
import com.metrolist.desktop.ui.screens.ArtistScreen
import com.metrolist.desktop.ui.screens.BrowseScreen
import com.metrolist.desktop.ui.screens.HistoryScreen
import com.metrolist.desktop.ui.screens.HomeScreen
import com.metrolist.desktop.ui.screens.LibraryScreen
import com.metrolist.desktop.ui.screens.ListenTogetherScreen
import com.metrolist.desktop.ui.screens.LocalPlaylistScreen
import com.metrolist.desktop.ui.screens.PlaylistScreen
import com.metrolist.desktop.ui.screens.PodcastScreen
import com.metrolist.desktop.ui.screens.SearchResultsList
import com.metrolist.desktop.ui.screens.StatsScreen

@Composable
fun AppContentHost(
    pageKey: String,
    searchText: String,
    isSearchFocused: Boolean,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    onSearchChange: (String) -> Unit = {},
    showFloatingControls: Boolean = false,
    windowControls: Triple<() -> Unit, () -> Unit, () -> Unit>? = null,
    isSidebarVisible: Boolean = false,
) {
    SideEffect { LayoutUtils.currentPageKey = pageKey }
    val contentShape =
        RoundedCornerShape(
            topStart = 10.dp,
            topEnd = 10.dp,
            bottomEnd = 10.dp,
            bottomStart = 10.dp,
        )
    Box(
        modifier = modifier.background(colorScheme.surface, contentShape).clip(contentShape),
    ) {
        key(LayoutUtils.contentRefreshKey) {
            com.metrolist.desktop.ui.components.PageTransition(pageKey = pageKey) { key ->
                // Strip the ID suffix (e.g. "artist_UCfoo" → "artist") for routing;
                // the full key is what drives the AnimatedContent animation.
                when (key.substringBefore("_")) {
                    "artist" -> {
                        if (ArtistState.selectedArtistId != null) {
                            ArtistScreen(
                                colorScheme,
                            )
                        } else {
                            Box(Modifier.fillMaxSize())
                        }
                    }

                    "playlist" -> {
                        if (PlaylistAlbumState.selectedPlaylistId != null) {
                            PlaylistScreen(
                                colorScheme,
                            )
                        } else {
                            Box(Modifier.fillMaxSize())
                        }
                    }

                    "album" -> {
                        val albumId = PlaylistAlbumState.selectedAlbumId
                        if (albumId != null) {
                            AlbumScreen(
                                albumId,
                                colorScheme,
                            )
                        } else {
                            Box(Modifier.fillMaxSize())
                        }
                    }

                    "browse" -> {
                        if (BrowseState.selectedBrowseId != null) {
                            BrowseScreen(colorScheme)
                        } else {
                            Box(Modifier.fillMaxSize())
                        }
                    }

                    "podcast" -> {
                        if (PodcastState.selectedPodcastId != null) PodcastScreen(colorScheme) else Box(Modifier.fillMaxSize())
                    }

                    "search" -> {
                        SearchResultsList(
                            colorScheme = colorScheme,
                            onBack = {
                                SearchState.reset()
                                onSearchChange("")
                            },
                        )
                    }

                    "localPlaylist" -> {
                        LocalPlaylistScreen(PlaylistAlbumState.selectedLocalPlaylist ?: "top50", colorScheme)
                    }

                    "home" -> {
                        HomeScreen(colorScheme)
                    }

                    "library" -> {
                        LibraryScreen(LibraryContentState.librarySections, colorScheme)
                    }

                    "history" -> {
                        HistoryScreen()
                    }

                    "stats" -> {
                        StatsScreen()
                    }

                    "together" -> {
                        ListenTogetherScreen(ListenTogetherState.listenTogetherManager)
                    }

                    else -> {
                        HomeScreen(colorScheme)
                    }
                }
            }
        }
    }
}
