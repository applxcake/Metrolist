/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.layouts

import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.BrowseState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.state.SearchState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.state.content.LibraryContentState
import com.metrolist.shared.settings.NavItem
import com.metrolist.shared.state.NavigationState

object LayoutUtils {
    var currentPageKey: String = LayoutConstants.PageKeys.HOME
    var contentRefreshKey by mutableIntStateOf(0)
        private set

    fun refreshCurrentPage() {
        when (currentPageKey) {
            LayoutConstants.PageKeys.ARTIST -> {
                ArtistState.selectedArtistId?.let { ArtistState.fetchArtistData(it, addToHistory = false) }
            }

            LayoutConstants.PageKeys.PLAYLIST -> {
                PlaylistAlbumState.selectedPlaylistId?.let {
                    PlaylistAlbumState.fetchPlaylistData(it, PlaylistAlbumState.pendingPlaylistThumbnail, addToHistory = false)
                }
            }

            LayoutConstants.PageKeys.ALBUM -> {
                PlaylistAlbumState.selectedAlbumId?.let { PlaylistAlbumState.fetchAlbumData(it, addToHistory = false) }
            }

            "browse" -> {
                BrowseState.selectedBrowseId?.let {
                    BrowseState.fetchBrowseData(it, BrowseState.selectedBrowseParams, BrowseState.selectedBrowseTitle, addToHistory = false)
                }
            }

            "podcast" -> {
                PodcastState.selectedPodcastId?.let { PodcastState.fetch(it, addToHistory = false) }
            }

            LayoutConstants.PageKeys.SEARCH -> {
                SearchState.selectedSearchFilter?.let(SearchState::updateSearchFilter)
                    ?: SearchState.currentSearchQuery.takeIf { it.isNotBlank() }?.let(SearchState::search)
            }

            LayoutConstants.PageKeys.HOME -> {
                HomeState.refresh()
            }

            LayoutConstants.NavIds.LIBRARY -> {
                LibraryContentState.fetchLibraryData()
            }

            LayoutConstants.NavIds.HISTORY -> {
                contentRefreshKey++
            }

            else -> {
                contentRefreshKey++
            }
        }
    }

    @Composable
    fun currentWidthClass(): LayoutConstants.WidthClass =
        when (currentWindowAdaptiveInfoV2().windowSizeClass.minWidthDp) {
            in 0 until 600 -> LayoutConstants.WidthClass.COMPACT
            in 600 until 840 -> LayoutConstants.WidthClass.MEDIUM
            in 840 until 1200 -> LayoutConstants.WidthClass.EXPANDED
            in 1200 until 1600 -> LayoutConstants.WidthClass.LARGE
            else -> LayoutConstants.WidthClass.EXTRA_LARGE
        }

    @Composable
    fun rememberVisibleNavItems(): State<List<NavItem>> =
        remember {
            derivedStateOf {
                if (LibraryState.isEditingSidebar) {
                    LibraryState.sidebarNavItems
                } else {
                    LibraryState.sidebarNavItems.filter { it.visible }
                }
            }
        }

    @Composable
    fun rememberPageKey(
        searchText: String,
        visibleItems: List<NavItem>,
        selectedNavIndex: Int,
    ): State<String> =
        remember(
            searchText,
            UiState.showSignIn,
            UiState.showSwitchChannel,
            UiState.showIntegrations,
            PlaylistAlbumState.selectedLocalPlaylist,
            ArtistState.selectedArtistId,
            PlaylistAlbumState.selectedPlaylistId,
            PlaylistAlbumState.selectedAlbumId,
            BrowseState.selectedBrowseId,
            PodcastState.selectedPodcastId,
            SearchState.searchSummaryPage,
            SearchState.searchResultPage,
            visibleItems,
            selectedNavIndex,
        ) {
            derivedStateOf {
                when {
                    UiState.showIntegrations -> {
                        LayoutConstants.PageKeys.INTEGRATIONS
                    }

                    // ID-suffixed keys: same page type with a different destination produces
                    // a distinct targetState so AnimatedContent fires the transition.
                    PlaylistAlbumState.selectedLocalPlaylist != null -> {
                        "${LayoutConstants.PageKeys.LOCAL_PLAYLIST}_${PlaylistAlbumState.selectedLocalPlaylist}"
                    }

                    ArtistState.selectedArtistId != null -> {
                        "${LayoutConstants.PageKeys.ARTIST}_${ArtistState.selectedArtistId}"
                    }

                    PlaylistAlbumState.selectedPlaylistId != null -> {
                        "${LayoutConstants.PageKeys.PLAYLIST}_${PlaylistAlbumState.selectedPlaylistId}"
                    }

                    PlaylistAlbumState.selectedAlbumId != null -> {
                        "${LayoutConstants.PageKeys.ALBUM}_${PlaylistAlbumState.selectedAlbumId}"
                    }

                    BrowseState.selectedBrowseId != null -> {
                        "browse_${BrowseState.selectedBrowseId}"
                    }

                    PodcastState.selectedPodcastId != null -> {
                        "podcast_${PodcastState.selectedPodcastId}"
                    }

                    searchText.isNotEmpty() || SearchState.searchSummaryPage != null ||
                        SearchState.searchResultPage != null -> {
                        LayoutConstants.PageKeys.SEARCH
                    }

                    // Tab destinations stay as their nav ID — already unique across tabs.
                    else -> {
                        visibleItems.getOrNull(selectedNavIndex)?.id ?: LayoutConstants.PageKeys.HOME
                    }
                }
            }
        }

    @Composable
    fun rememberCurrentTitle(
        visibleItems: List<NavItem>,
        selectedNavIndex: Int,
    ): State<String> =
        remember(
            PlaylistAlbumState.selectedLocalPlaylist,
            ArtistState.selectedArtistId,
            PlaylistAlbumState.selectedPlaylistId,
            PlaylistAlbumState.selectedAlbumId,
            BrowseState.selectedBrowseId,
            BrowseState.selectedBrowseTitle,
            PodcastState.selectedPodcastId,
            UiState.showIntegrations,
            visibleItems,
            selectedNavIndex,
        ) {
            derivedStateOf {
                when {
                    UiState.showIntegrations -> {
                        "Integrations"
                    }

                    PodcastState.selectedPodcastId != null -> {
                        PodcastState.page?.podcast?.title ?: "Podcast"
                    }

                    BrowseState.selectedBrowseId != null &&
                        PlaylistAlbumState.selectedLocalPlaylist == null &&
                        ArtistState.selectedArtistId == null &&
                        PlaylistAlbumState.selectedPlaylistId == null &&
                        PlaylistAlbumState.selectedAlbumId == null -> {
                        BrowseState.selectedBrowseTitle ?: "Browse"
                    }

                    else -> {
                        when (PlaylistAlbumState.selectedLocalPlaylist) {
                            LayoutConstants.PlaylistTypes.TOP50 -> {
                                LayoutConstants.PLAYLIST_DISPLAY_NAMES[LayoutConstants.PlaylistTypes.TOP50] ?: "Top 50"
                            }

                            LayoutConstants.PlaylistTypes.DOWNLOADED -> {
                                LayoutConstants.PLAYLIST_DISPLAY_NAMES[LayoutConstants.PlaylistTypes.DOWNLOADED] ?: "Downloaded"
                            }

                            LayoutConstants.PlaylistTypes.CACHED -> {
                                LayoutConstants.PLAYLIST_DISPLAY_NAMES[LayoutConstants.PlaylistTypes.CACHED] ?: "Cached"
                            }

                            LayoutConstants.PlaylistTypes.UPLOADED -> {
                                LayoutConstants.PLAYLIST_DISPLAY_NAMES[LayoutConstants.PlaylistTypes.UPLOADED] ?: "Uploaded"
                            }

                            else -> {
                                visibleItems.getOrNull(selectedNavIndex)?.label ?: "Metrolist"
                            }
                        }
                    }
                }
            }
        }

    fun clearNavigationAndReturn(
        mainTabIndex: Int? = null,
        clearSearch: () -> Unit = {},
        clearFocus: () -> Unit = {},
    ) {
        PlayerState.exitFullscreen()
        UiState.showSignIn = false
        UiState.showSwitchChannel = false
        UiState.showSettings = false
        UiState.showIntegrations = false
        PlaylistAlbumState.selectedLocalPlaylist = null
        ArtistState.selectedArtistId = null
        PlaylistAlbumState.selectedPlaylistId = null
        PlaylistAlbumState.selectedPlaylistIdSetter = null
        PlaylistAlbumState.selectedAlbumId = null
        PlaylistAlbumState.selectedAlbumIdSetter = null
        BrowseState.clear()
        SearchState.reset()
        clearSearch()
        clearFocus()
        mainTabIndex?.let { NavigationState.navigateTo(mainTabIndex = it) }
    }

    fun restoreNavigationEntry(entry: NavigationState.NavEntry?) {
        if (entry == null) return
        PlayerState.exitFullscreen()
        UiState.showSignIn = false
        UiState.showSwitchChannel = false
        UiState.showSettings = false
        UiState.showIntegrations = false
        entry.browseId?.let { browseId ->
            BrowseState.fetchBrowseData(browseId, entry.browseParams, entry.browseTitle, addToHistory = false)
        } ?: BrowseState.clear()
        PlaylistAlbumState.selectedLocalPlaylist = entry.localPlaylist
        entry.artistId?.let { ArtistState.fetchArtistData(it, addToHistory = false) } ?: run { ArtistState.selectedArtistId = null }
        entry.playlistId?.let { PlaylistAlbumState.fetchPlaylistData(it, addToHistory = false) }
            ?: run { PlaylistAlbumState.selectedPlaylistId = null }
        entry.albumId?.let { PlaylistAlbumState.fetchAlbumData(it, addToHistory = false) }
            ?: run { PlaylistAlbumState.selectedAlbumId = null }
        entry.podcastId?.let { PodcastState.fetch(it, addToHistory = false) } ?: PodcastState.clear()
        // Restore sidebar/nav tab for pure tab-destination entries.
        entry.mainTabIndex?.let { idx ->
            if (entry.artistId == null && entry.playlistId == null && entry.albumId == null &&
                entry.browseId == null && entry.podcastId == null && entry.localPlaylist == null
            ) {
                UiState.pendingNavTabIndex = idx
            }
        }
    }

    fun navigateBack() {
        restoreNavigationEntry(NavigationState.goBack())
    }

    fun navigateForward() {
        restoreNavigationEntry(NavigationState.goForward())
    }
}
