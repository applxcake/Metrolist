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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.AuthState
import com.metrolist.desktop.state.ListenTogetherState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.ui.screens.AlbumScreen
import com.metrolist.desktop.ui.screens.ArtistScreen
import com.metrolist.desktop.ui.screens.HistoryScreen
import com.metrolist.desktop.ui.screens.HomeScreen
import com.metrolist.desktop.ui.screens.LibraryScreen
import com.metrolist.desktop.ui.screens.ListenTogetherScreen
import com.metrolist.desktop.ui.screens.LocalPlaylistScreen
import com.metrolist.desktop.ui.screens.LoginScreen
import com.metrolist.desktop.ui.screens.PlaylistScreen
import com.metrolist.desktop.ui.screens.SearchResultsList
import com.metrolist.desktop.ui.screens.StatsScreen
import com.metrolist.shared.ui.TokenLoginScreen
import com.metrolist.desktop.state.UiState

@Composable
fun AppContentHost(
    pageKey: String,
    searchText: String,
    isSearchFocused: Boolean,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
    showFloatingControls: Boolean = false,
    windowControls: Triple<() -> Unit, () -> Unit, () -> Unit>? = null,
) {
    Box(
        modifier = modifier.background(colorScheme.surface, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)),
    ) {
        com.metrolist.desktop.ui.components.PageTransition(pageKey = pageKey) { key ->
            when (key) {
                "signIn" -> {
                    LoginScreen(
                        onAuthDataExtracted = { cookie, visitorData, dataSyncId ->
                            AuthState.updateAuth(cookie, visitorData, dataSyncId)
                        },
                    )
                }

                "tokenLogin" -> {
                    TokenLoginScreen(
                        onNavigateBack = { UiState.pageKey = "home" }
                    )
                }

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
                    if (PlaylistAlbumState.selectedAlbumId != null) {
                        AlbumScreen(
                            PlaylistAlbumState.selectedAlbumId!!,
                            colorScheme,
                        )
                    } else {
                        Box(Modifier.fillMaxSize())
                    }
                }

                "search" -> {
                    SearchResultsList(colorScheme)
                }

                "localPlaylist" -> {
                    LocalPlaylistScreen(PlaylistAlbumState.selectedLocalPlaylist ?: "top50", colorScheme)
                }

                "home" -> {
                    HomeScreen(colorScheme)
                }

                "library" -> {
                    LibraryScreen(HomeState.librarySections, colorScheme)
                }

                "history" -> {
                    HistoryScreen(colorScheme)
                }

                "stats" -> {
                    StatsScreen(colorScheme)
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
