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
import com.metrolist.shared.model.SongItem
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

    private val _songs = MutableStateFlow<List<SongItem>>(emptyList())
    val songs: StateFlow<List<SongItem>> = _songs

    private val _albums = MutableStateFlow<List<AlbumItem>>(emptyList())
    val albums: StateFlow<List<AlbumItem>> = _albums

    private val _artists = MutableStateFlow<List<ArtistItem>>(emptyList())
    val artists: StateFlow<List<ArtistItem>> = _artists

    private val _playlists = MutableStateFlow<List<PlaylistItem>>(emptyList())
    val playlists: StateFlow<List<PlaylistItem>> = _playlists

    private val _searchHistory = MutableStateFlow<List<String>>(emptyList())
    val searchHistory: StateFlow<List<String>> = _searchHistory

    private val _hasSearched = MutableStateFlow(false)
    val hasSearched: StateFlow<Boolean> = _hasSearched

    init {
        viewModelScope.launch {
            sharedViewModel.uiState.collectLatest { state ->
                _query.value = state.query
                _searchMode.value = state.searchMode
                _isSearching.value = state.isSearching
                _isQuerySubmitted.value = state.isQuerySubmitted
                _songs.value = state.songs
                _albums.value = state.albums
                _artists.value = state.artists
                _playlists.value = state.playlists
                _searchHistory.value = state.searchHistory
                _hasSearched.value = state.hasSearched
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

    fun searchFromHistory(query: String) {
        sharedViewModel.searchFromHistory(query)
    }

    fun clearSearchHistory() {
        sharedViewModel.clearSearchHistory()
    }

    fun resetSearch() {
        sharedViewModel.resetSearch()
    }
}
