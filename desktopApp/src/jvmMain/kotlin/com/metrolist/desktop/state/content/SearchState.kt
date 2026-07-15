/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.viewmodels.SearchMode
import com.metrolist.shared.viewmodels.SearchViewModel
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

object SearchState {
    private val controller by lazy {
        SearchViewModel(GlobalContext.get().get<MusicDatabase>(), AppState.scope)
    }
    var uiState by mutableStateOf(controller.uiState.value)
        private set

    val searchSummaryPage get() = uiState.searchSummary
    val searchResultPage get() = uiState.filteredResults
    val selectedSearchFilter get() = uiState.selectedFilter
    val isSearchLoading get() = uiState.isSearching
    val currentSearchQuery get() = uiState.query
    val searchHistory get() = uiState.searchHistory
    val searchSuggestions get() = uiState.searchSuggestions
    val searchMode get() = uiState.searchMode

    init {
        AppState.scope.launch { controller.uiState.collect { uiState = it } }
    }

    fun onQueryChange(query: String) = controller.onQueryChange(query)

    fun addSearchQuery(query: String) = controller.addSearchHistory(query)

    fun removeSearchQuery(query: String) = controller.removeSearchHistoryItem(query)

    fun clearSearchHistory() = controller.clearSearchHistory()

    fun search(query: String) {
        if (query.isBlank()) return
        PodcastState.clear()
        ArtistState.selectedArtistId = null
        PlaylistAlbumState.selectedPlaylistId = null
        PlaylistAlbumState.selectedAlbumId = null
        UiState.showSettings = false
        UiState.showSignIn = false
        UiState.showIntegrations = false
        PlaylistAlbumState.selectedLocalPlaylist = null
        controller.searchQuery(query)
    }

    fun updateSearchFilter(filter: SearchFilter?) {
        if (filter == null) controller.clearFilter() else controller.searchFiltered(filter)
    }

    fun setSearchMode(mode: SearchMode) {
        if (uiState.searchMode != mode) controller.toggleSearchMode()
    }

    fun reset() = controller.resetSearch()

    fun close() = controller.close()
}
