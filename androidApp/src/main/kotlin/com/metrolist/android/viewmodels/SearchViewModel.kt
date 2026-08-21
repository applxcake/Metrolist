/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.viewmodels.SearchViewModel as SharedSearchViewModel

class SearchViewModel : ViewModel() {
    private val sharedViewModel = SharedSearchViewModel(viewModelScope)
    val uiState = sharedViewModel.uiState

    fun onQueryChange(newQuery: String) {
        sharedViewModel.onQueryChange(newQuery)
    }

    fun searchQuery(newQuery: String) {
        sharedViewModel.searchQuery(newQuery)
    }

    fun search() {
        sharedViewModel.search()
    }

    fun searchFiltered(filter: SearchFilter) {
        sharedViewModel.searchFiltered(filter)
    }

    fun loadMoreFilteredResults() {
        sharedViewModel.loadMoreFilteredResults()
    }

    fun clearFilter() {
        sharedViewModel.clearFilter()
    }

    fun searchFromHistory(query: String) {
        sharedViewModel.searchFromHistory(query)
    }

    fun refreshSearchHistory() {
        sharedViewModel.refreshSearchHistory()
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
