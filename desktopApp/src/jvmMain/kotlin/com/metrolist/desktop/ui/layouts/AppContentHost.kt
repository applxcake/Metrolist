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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.BrowseState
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
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.navigation.LocalNavigator
import com.metrolist.shared.ui.navigation.NavigationTransition
import com.metrolist.shared.ui.navigation.Screen

@Composable
fun AppContentHost(
    route: Screen,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    onSearchChange: (String) -> Unit = {},
) {
    val navigator = LocalNavigator.current
    LaunchedEffect(route) { LayoutUtils.syncContentState(route) }
    val contentShape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier.background(colorScheme.surface, contentShape).clip(contentShape),
    ) {
        key(LayoutUtils.contentRefreshKey) {
            NavigationTransition(
                route = route,
                direction = navigator.state.lastDirection,
            ) { destination ->
                when (destination) {
                    is Screen.Artist -> {
                        if (ArtistState.selectedArtistId == destination.id) ArtistScreen(colorScheme) else LoadingScreen()
                    }

                    is Screen.Playlist -> {
                        if (PlaylistAlbumState.selectedPlaylistId == destination.id) PlaylistScreen(colorScheme) else LoadingScreen()
                    }

                    is Screen.Album -> {
                        if (PlaylistAlbumState.selectedAlbumId == destination.id) {
                            AlbumScreen(destination.id, colorScheme)
                        } else {
                            LoadingScreen()
                        }
                    }

                    is Screen.Browse -> {
                        if (
                            BrowseState.selectedBrowseId == destination.browseId &&
                            BrowseState.selectedBrowseParams == destination.params
                        ) {
                            BrowseScreen(colorScheme)
                        } else {
                            LoadingScreen()
                        }
                    }

                    is Screen.Podcast -> {
                        if (PodcastState.selectedPodcastId == destination.id) PodcastScreen(colorScheme) else LoadingScreen()
                    }

                    Screen.Search -> {
                        SearchResultsList(
                            colorScheme = colorScheme,
                            onBack = {
                                SearchState.reset()
                                onSearchChange("")
                                navigator.goBack()
                            },
                        )
                    }

                    is Screen.AutoPlaylist -> {
                        LocalPlaylistScreen(destination.type, colorScheme)
                    }

                    Screen.Library -> {
                        LibraryScreen(LibraryContentState.librarySections, colorScheme)
                    }

                    Screen.History -> {
                        HistoryScreen()
                    }

                    Screen.Statistics -> {
                        StatsScreen()
                    }

                    Screen.ListenTogether -> {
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
