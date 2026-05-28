/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

enum class SearchMode {
    ONLINE,
    LOCAL,
}

class SearchViewModel : ViewModel() {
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

    fun onQueryChange(newQuery: String) {
        _query.value = newQuery
    }

    fun searchQuery(newQuery: String) {
        if (newQuery.isNotEmpty() && newQuery.length > 2) {
            _isQuerySubmitted.value = true
            search()
        } else if (newQuery.isEmpty()) {
            clearResults()
        }
    }

    fun toggleSearchMode() {
        _searchMode.value =
            if (_searchMode.value == SearchMode.ONLINE) {
                SearchMode.LOCAL
            } else {
                SearchMode.ONLINE
            }
        if (_query.value.isNotEmpty()) {
            search()
        }
    }

    fun search() {
        val currentQuery = _query.value
        if (currentQuery.isEmpty()) return

        viewModelScope.launch {
            _isSearching.value = true
            _hasSearched.value = true

            try {
                when (_searchMode.value) {
                    SearchMode.ONLINE -> {
                        // Search YouTube Music
                        val searchResult = GlobalYouTubeRepository.instance.search(currentQuery)

                        _songs.value = searchResult.filterIsInstance<SongItem>()
                        _albums.value = searchResult.filterIsInstance<AlbumItem>()
                        _artists.value = searchResult.filterIsInstance<ArtistItem>()
                        _playlists.value = searchResult.filterIsInstance<PlaylistItem>()
                    }

                    SearchMode.LOCAL -> {
                        // TODO: Implement local search when database is available
                        // For now, clear results for local search
                        clearResults()
                    }
                }

                // Add to search history
                addToSearchHistory(currentQuery)
            } catch (e: Exception) {
                e.printStackTrace()
                clearResults()
            } finally {
                _isSearching.value = false
            }
        }
    }

    private fun addToSearchHistory(query: String) {
        val currentHistory = _searchHistory.value.toMutableList()
        currentHistory.remove(query) // Remove if already exists
        currentHistory.add(0, query) // Add to front
        if (currentHistory.size > 10) { // Keep only last 10 searches
            currentHistory.removeAt(currentHistory.size - 1)
        }
        _searchHistory.value = currentHistory
    }

    fun searchFromHistory(query: String) {
        _query.value = query
        search()
    }

    fun clearSearchHistory() {
        _searchHistory.value = emptyList()
    }

    fun resetSearch() {
        _query.value = ""
        _isQuerySubmitted.value = false
        _hasSearched.value = false
        _songs.value = emptyList()
        _albums.value = emptyList()
        _artists.value = emptyList()
        _playlists.value = emptyList()
    }

    private fun clearResults() {
        _songs.value = emptyList()
        _albums.value = emptyList()
        _artists.value = emptyList()
        _playlists.value = emptyList()
    }
}
