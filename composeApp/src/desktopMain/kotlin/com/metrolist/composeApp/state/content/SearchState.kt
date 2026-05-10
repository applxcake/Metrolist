/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state
import com.metrolist.shared.settings.Settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SearchResultPage
import com.metrolist.shared.model.SearchSummaryPage
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.launch

object SearchState {
    // Search Results
    var searchSummaryPage by mutableStateOf<SearchSummaryPage?>(null)
    var searchResultPage by mutableStateOf<SearchResultPage?>(null)
    var selectedSearchFilter by mutableStateOf<SearchFilter?>(null)
    var isSearchLoading by mutableStateOf(false)
    var currentSearchQuery by mutableStateOf("")

    // Search History
    var searchHistory by mutableStateOf(loadSearchHistory())

    private fun loadSearchHistory(): List<String> {
        /* TODO: use room for this */
        // val saved = Settings.shared.settings.getStringOrNull("SEARCH_HISTORY") ?: ""
        // if (saved.isEmpty()) return emptyList()
        // return saved.split("|")
        return emptyList()
    }

    fun addSearchQuery(query: String) {
        if (query.isBlank() || Settings.shared.pauseSearchHistory) return
        val current = searchHistory.toMutableList()
        current.remove(query)
        current.add(0, query)
        val limited = current.take(10)
        searchHistory = limited
        // Settings.shared.settings.putString("SEARCH_HISTORY", limited.joinToString("|"))
    }

    fun removeSearchQuery(query: String) {
        val current = searchHistory.toMutableList()
        current.remove(query)
        searchHistory = current
        // Settings.shared.settings.putString("SEARCH_HISTORY", current.joinToString("|"))
    }

    fun clearSearchHistory() {
        searchHistory = emptyList()
        // Settings.shared.settings.putString("SEARCH_HISTORY", "")
    }

    fun search(query: String) {
        if (query.isBlank()) return
        currentSearchQuery = query
        isSearchLoading = true
        selectedSearchFilter = null
        searchSummaryPage = null
        searchResultPage = null

        // Navigation Logic: ensure we leave detail pages when searching
        ArtistState.selectedArtistId = null
        PlaylistAlbumState.selectedPlaylistId = null
        PlaylistAlbumState.selectedAlbumId = null
        UiState.showSettings = false
        UiState.showSignIn = false
        UiState.showIntegrations = false
        PlaylistAlbumState.selectedLocalPlaylist = null

        AppState.scope.launch {
            try {
                searchSummaryPage = GlobalYouTubeRepository.instance.getSearchSummary(query)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isSearchLoading = false
            }
        }
    }

    fun updateSearchFilter(filter: SearchFilter?) {
        if (selectedSearchFilter == filter) return
        selectedSearchFilter = filter
        if (filter == null) {
            search(currentSearchQuery)
        } else {
            isSearchLoading = true
            AppState.scope.launch {
                try {
                    searchResultPage = GlobalYouTubeRepository.instance.searchFiltered(currentSearchQuery, filter)
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    isSearchLoading = false
                }
            }
        }
    }
}
