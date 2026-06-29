package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SearchResultPage
import com.metrolist.shared.model.SearchSuggestions
import com.metrolist.shared.model.SearchSummaryPage
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class SearchMode {
    ONLINE,
    LOCAL,
}

class SearchViewModel(
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob()),
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var suggestionsJob: kotlinx.coroutines.Job? = null

    init {
        // Load persisted search history from Settings
        val saved = Settings.shared.searchHistory
        if (saved.isNotBlank()) {
            val history = saved.split(",").filter { it.isNotBlank() }
            _uiState.update { it.copy(searchHistory = history) }
        }
        loadRecentPlayedSearchSongs()?.let { items ->
            _uiState.update { it.copy(recentSearchItems = items) }
        }
    }

    private fun persistSearchHistory(history: List<String>) {
        Settings.shared.searchHistory = history.joinToString(",")
    }

    fun onQueryChange(newQuery: String) {
        _uiState.update { it.copy(query = newQuery) }
        if (newQuery.length >= 2 && !_uiState.value.isQuerySubmitted) {
            suggestionsJob?.cancel()
            suggestionsJob = scope.launch {
                kotlinx.coroutines.delay(300L)
                val result = GlobalYouTubeRepository.instance.getSearchSuggestions(newQuery)
                _uiState.update { it.copy(searchSuggestions = result) }
            }
        } else if (newQuery.isEmpty()) {
            suggestionsJob?.cancel()
            _uiState.update { it.copy(searchSuggestions = null) }
        }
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
            _uiState.update { it.copy(isSearching = true, hasSearched = true, selectedFilter = null, filteredResults = null) }

            try {
                when (_uiState.value.searchMode) {
                    SearchMode.ONLINE -> {
                        val summary = GlobalYouTubeRepository.instance.getSearchSummary(currentQuery)
                        _uiState.update { state ->
                            state.copy(
                                searchSummary = summary,
                                isSearching = false
                            )
                        }
                    }
                    SearchMode.LOCAL -> {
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

    fun searchFiltered(filter: SearchFilter) {
        val currentQuery = _uiState.value.query
        if (currentQuery.isEmpty()) return

        scope.launch {
            _uiState.update { it.copy(isSearching = true, selectedFilter = filter) }

            try {
                val result = GlobalYouTubeRepository.instance.searchFiltered(currentQuery, filter)
                _uiState.update { state ->
                    state.copy(
                        filteredResults = result,
                        isSearching = false
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(filteredResults = SearchResultPage(emptyList(), null), isSearching = false) }
            }
        }
    }

    fun clearFilter() {
        _uiState.update { it.copy(selectedFilter = null, filteredResults = null) }
        if (_uiState.value.query.isNotEmpty()) {
            search()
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
            persistSearchHistory(currentHistory)
            state.copy(searchHistory = currentHistory)
        }
    }

    fun searchFromHistory(query: String) {
        _uiState.update { it.copy(query = query, isQuerySubmitted = true) }
        search()
    }

    fun removeSearchHistoryItem(query: String) {
        _uiState.update { state ->
            val updated = state.searchHistory.filter { it != query }
            persistSearchHistory(updated)
            state.copy(searchHistory = updated)
        }
    }

    fun clearSearchHistory() {
        _uiState.update { it.copy(searchHistory = emptyList()) }
        persistSearchHistory(emptyList())
    }

    fun removeRecentPlayedSearchSong(song: YTItem) {
        _uiState.update { state ->
            val updated = state.recentSearchItems.filter { it.id != song.id }
            saveRecentPlayedSearchSongs(updated)
            state.copy(recentSearchItems = updated)
        }
    }

    fun clearRecentPlayedSearchSongs() {
        _uiState.update { it.copy(recentSearchItems = emptyList()) }
        saveRecentPlayedSearchSongs(emptyList())
    }

    fun addPlayedSearchSong(song: SongItem) {
        _uiState.update { state ->
            val updated = listOf(song) + state.recentSearchItems.filter { it.id != song.id }
            val limited = updated.take(12)
            saveRecentPlayedSearchSongs(limited)
            state.copy(recentSearchItems = limited)
        }
    }

    private fun loadRecentPlayedSearchSongs(): List<YTItem>? {
        val saved = Settings.shared.recentPlayedSearchSongsJson
        if (saved.isBlank()) return null
        return try {
            json.decodeFromString<PersistedSearchItems>(saved).items
        } catch (_: Exception) {
            null
        }
    }

    private fun saveRecentPlayedSearchSongs(items: List<YTItem>) {
        try {
            Settings.shared.recentPlayedSearchSongsJson = if (items.isEmpty()) {
                ""
            } else {
                json.encodeToString(PersistedSearchItems(items))
            }
        } catch (_: Exception) {
        }
    }

    @Serializable
    private data class PersistedSearchItems(
        val items: List<YTItem>,
    )

    fun resetSearch() {
        _uiState.update {
            it.copy(
                query = "",
                isQuerySubmitted = false,
                hasSearched = false,
                searchSummary = null,
                filteredResults = null,
                selectedFilter = null,
                searchSuggestions = null
            )
        }
    }

    private fun clearResults() {
        _uiState.update {
            it.copy(
                searchSummary = null,
                filteredResults = null,
                selectedFilter = null
            )
        }
    }

    data class SearchUiState(
        val query: String = "",
        val searchMode: SearchMode = SearchMode.ONLINE,
        val isSearching: Boolean = false,
        val isQuerySubmitted: Boolean = false,
        val searchSummary: SearchSummaryPage? = null,
        val filteredResults: SearchResultPage? = null,
        val selectedFilter: SearchFilter? = null,
        val searchHistory: List<String> = emptyList(),
        val recentSearchItems: List<YTItem> = emptyList(),
        val hasSearched: Boolean = false,
        val searchSuggestions: SearchSuggestions? = null
    )
}
