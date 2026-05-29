package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SearchMode {
    ONLINE,
    LOCAL,
}

class SearchViewModel(
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob()),
) {
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
    }

    fun searchQuery(newQuery: String) {
        if (newQuery.isNotEmpty() && newQuery.length > 2) {
            _uiState.update { it.copy(isQuerySubmitted = true) }
            search()
        } else if (newQuery.isEmpty()) {
            clearResults()
        }
    }

    fun toggleSearchMode() {
        _uiState.update { state ->
            val newMode = if (state.searchMode == SearchMode.ONLINE) SearchMode.LOCAL else SearchMode.ONLINE
            state.copy(searchMode = newMode)
        }
        if (_uiState.value.query.isNotEmpty()) {
            search()
        }
    }

    fun search() {
        val currentQuery = _uiState.value.query
        if (currentQuery.isEmpty()) return

        scope.launch {
            _uiState.update { it.copy(isSearching = true, hasSearched = true) }

            try {
                when (_uiState.value.searchMode) {
                    SearchMode.ONLINE -> {
                        val searchResult = GlobalYouTubeRepository.instance.search(currentQuery)
                        _uiState.update { state ->
                            state.copy(
                                songs = searchResult.filterIsInstance<SongItem>(),
                                albums = searchResult.filterIsInstance<AlbumItem>(),
                                artists = searchResult.filterIsInstance<ArtistItem>(),
                                playlists = searchResult.filterIsInstance<PlaylistItem>(),
                                isSearching = false
                            )
                        }
                    }
                    SearchMode.LOCAL -> {
                        // TODO: Implement local search
                        clearResults()
                        _uiState.update { it.copy(isSearching = false) }
                    }
                }
                addToSearchHistory(currentQuery)
            } catch (e: Exception) {
                clearResults()
                _uiState.update { it.copy(isSearching = false) }
            }
        }
    }

    private fun addToSearchHistory(query: String) {
        _uiState.update { state ->
            val currentHistory = state.searchHistory.toMutableList()
            currentHistory.remove(query)
            currentHistory.add(0, query)
            if (currentHistory.size > 10) {
                currentHistory.removeAt(currentHistory.size - 1)
            }
            state.copy(searchHistory = currentHistory)
        }
    }

    fun searchFromHistory(query: String) {
        _uiState.update { it.copy(query = query) }
        search()
    }

    fun clearSearchHistory() {
        _uiState.update { it.copy(searchHistory = emptyList()) }
    }

    fun resetSearch() {
        _uiState.update { 
            it.copy(
                query = "",
                isQuerySubmitted = false,
                hasSearched = false,
                songs = emptyList(),
                albums = emptyList(),
                artists = emptyList(),
                playlists = emptyList()
            )
        }
    }

    private fun clearResults() {
        _uiState.update { 
            it.copy(
                songs = emptyList(),
                albums = emptyList(),
                artists = emptyList(),
                playlists = emptyList()
            )
        }
    }

    data class SearchUiState(
        val query: String = "",
        val searchMode: SearchMode = SearchMode.ONLINE,
        val isSearching: Boolean = false,
        val isQuerySubmitted: Boolean = false,
        val songs: List<SongItem> = emptyList(),
        val albums: List<AlbumItem> = emptyList(),
        val artists: List<ArtistItem> = emptyList(),
        val playlists: List<PlaylistItem> = emptyList(),
        val searchHistory: List<String> = emptyList(),
        val hasSearched: Boolean = false
    )
}
