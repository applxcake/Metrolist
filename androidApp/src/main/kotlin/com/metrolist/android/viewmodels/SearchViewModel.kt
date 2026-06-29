/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SearchResultPage
import com.metrolist.shared.model.SearchSuggestions
import com.metrolist.shared.model.SearchSummaryPage
import com.metrolist.shared.model.SongItem

import com.metrolist.shared.model.YTItem
import com.metrolist.shared.viewmodels.SearchMode
import com.metrolist.shared.viewmodels.SearchViewModel as SharedSearchViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

typealias SearchMode = SearchMode

class SearchViewModel : ViewModel() {
    private val sharedViewModel = SharedSearchViewModel(viewModelScope)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query

    private val _searchMode = MutableStateFlow(SearchMode.ONLINE)
    val searchMode: StateFlow<SearchMode> = _searchMode

    private val _isSearching = MutableStateFlow(false)
    val isSearching: StateFlow<Boolean> = _isSearching

    private val _isQuerySubmitted = MutableStateFlow(false)
    val isQuerySubmitted: StateFlow<Boolean> = _isQuerySubmitted

    private val _searchSummary = MutableStateFlow<SearchSummaryPage?>(null)
    val searchSummary: StateFlow<SearchSummaryPage?> = _searchSummary

    private val _filteredResults = MutableStateFlow<SearchResultPage?>(null)
    val filteredResults: StateFlow<SearchResultPage?> = _filteredResults

    private val _selectedFilter = MutableStateFlow<SearchFilter?>(null)
    val selectedFilter: StateFlow<SearchFilter?> = _selectedFilter

    private val _searchHistory = MutableStateFlow<List<String>>(emptyList())
    val searchHistory: StateFlow<List<String>> = _searchHistory

    private val _recentSearchItems = MutableStateFlow<List<YTItem>>(emptyList())
    val recentSearchItems: StateFlow<List<YTItem>> = _recentSearchItems

    private val _hasSearched = MutableStateFlow(false)
    val hasSearched: StateFlow<Boolean> = _hasSearched

    private val _searchSuggestions = MutableStateFlow<SearchSuggestions?>(null)
    val searchSuggestions: StateFlow<SearchSuggestions?> = _searchSuggestions

    init {
        viewModelScope.launch {
            sharedViewModel.uiState.collectLatest { state ->
                _query.value = state.query
                _searchMode.value = state.searchMode
                _isSearching.value = state.isSearching
                _isQuerySubmitted.value = state.isQuerySubmitted
                _searchSummary.value = state.searchSummary
                _filteredResults.value = state.filteredResults
                _selectedFilter.value = state.selectedFilter
                _searchHistory.value = state.searchHistory
                _recentSearchItems.value = state.recentSearchItems
                _hasSearched.value = state.hasSearched
                _searchSuggestions.value = state.searchSuggestions
            }
        }
    }

    fun onQueryChange(newQuery: String) {
        sharedViewModel.onQueryChange(newQuery)
    }

    fun searchQuery(newQuery: String) {
        sharedViewModel.searchQuery(newQuery)
    }

    fun toggleSearchMode() {
        sharedViewModel.toggleSearchMode()
    }

    fun search() {
        sharedViewModel.search()
    }

    fun searchFiltered(filter: SearchFilter) {
        sharedViewModel.searchFiltered(filter)
    }

    fun clearFilter() {
        sharedViewModel.clearFilter()
    }

    fun searchFromHistory(query: String) {
        sharedViewModel.searchFromHistory(query)
    }

    fun addPlayedSearchSong(song: SongItem) {
        sharedViewModel.addPlayedSearchSong(song)
    }

    fun removeRecentPlayedSearchSong(item: YTItem) {
        sharedViewModel.removeRecentPlayedSearchSong(item)
    }

    fun clearRecentPlayedSearchSongs() {
        sharedViewModel.clearRecentPlayedSearchSongs()
    }

    fun removeSearchHistoryItem(query: String) {
        sharedViewModel.removeSearchHistoryItem(query)
    }

    fun clearSearchHistory() {
        sharedViewModel.clearSearchHistory()
    }

    fun resetSearch() {
        sharedViewModel.resetSearch()
    }
}
