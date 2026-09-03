/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.innertubex.utils.YouTubeUrlParser
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.utils.parseYouTubeUrl
import com.metrolist.shared.viewmodels.SearchViewModel
import kotlinx.coroutines.launch

object SearchState {
    private val controller by lazy {
        SearchViewModel(AppState.scope)
    }
    var uiState by mutableStateOf(controller.uiState.value)
        private set

    val searchSummaryPage get() = uiState.searchSummary
    val searchResultPage get() = uiState.filteredResults
    val selectedSearchFilter get() = uiState.selectedFilter
    val isSearchLoading get() = uiState.isSearching
    val isLoadingMore get() = uiState.isLoadingMore
    val currentSearchQuery get() = uiState.query
    val searchHistory get() = uiState.searchHistory
    val searchSuggestions get() = uiState.searchSuggestions

    init {
        AppState.scope.launch { controller.uiState.collect { uiState = it } }
    }

    fun onQueryChange(query: String) = controller.onQueryChange(query)

    fun previewSearch(query: String) = controller.previewSearchQuery(query)

    fun removeSearchQuery(query: String) = controller.removeSearchHistoryItem(query)

    fun clearSearchHistory() = controller.clearSearchHistory()

    fun refreshSearchHistory() = controller.refreshSearchHistory()

    fun search(query: String): Boolean {
        val normalized = query.trim()
        if (normalized.isBlank()) return false
        val parsed = parseYouTubeUrl(normalized)
        if (parsed != null) {
            UiState.showSettings = false
            UiState.showSignIn = false
            UiState.showSwitchChannel = false
            PlaylistAlbumState.selectedLocalPlaylist = null
            controller.resetSearch()
            when (parsed) {
                is YouTubeUrlParser.ParsedUrl.Video -> PlayerState.playFromId(parsed.id)
                is YouTubeUrlParser.ParsedUrl.Playlist -> PlaylistAlbumState.fetchPlaylistData(parsed.id)
                is YouTubeUrlParser.ParsedUrl.Album -> PlaylistAlbumState.fetchAlbumData(parsed.id)
                is YouTubeUrlParser.ParsedUrl.Artist -> ArtistState.fetchArtistData(parsed.id)
            }
            return true
        }
        DesktopNavigation.navigate(Screen.Search)
        PodcastState.clear()
        ArtistState.selectedArtistId = null
        PlaylistAlbumState.selectedPlaylistId = null
        PlaylistAlbumState.selectedAlbumId = null
        UiState.showSettings = false
        UiState.showSignIn = false
        UiState.showSwitchChannel = false
        PlaylistAlbumState.selectedLocalPlaylist = null
        controller.searchQuery(normalized)
        return false
    }

    fun updateSearchFilter(filter: SearchFilter?) {
        if (filter == null) controller.clearFilter() else controller.searchFiltered(filter)
    }

    fun loadMoreFilteredResults() = controller.loadMoreFilteredResults()

    fun reset() = controller.resetSearch()

    fun close() = controller.close()
}
