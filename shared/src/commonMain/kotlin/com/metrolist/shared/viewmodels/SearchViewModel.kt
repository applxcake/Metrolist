package com.metrolist.shared.viewmodels

import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.Album
import com.metrolist.shared.db.entities.Artist
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SearchResultPage
import com.metrolist.shared.model.SearchSummary
import com.metrolist.shared.model.SearchSuggestions
import com.metrolist.shared.model.SearchSummaryPage
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class SearchMode {
    ONLINE,
    LOCAL,
}

class SearchViewModel(
    private val database: MusicDatabase,
    private val scope: CoroutineScope = CoroutineScope(Dispatchers.Main + SupervisorJob()),
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var suggestionsJob: Job? = null
    private var searchJob: Job? = null
    private var filterJob: Job? = null

    init {
        scope.launch {
            BlockedContent.version.drop(1).collect {
                _uiState.update { state ->
                    state.copy(
                        searchSummary = state.unfilteredSearchSummary?.withoutBlockedSongs(),
                        filteredResults = state.unfilteredResults?.withoutBlockedItems(),
                    )
                }
            }
        }
        val saved = Settings.shared.searchHistory
        val history = SearchHistoryCodec.decode(saved)
        if (history.isNotEmpty()) {
            _uiState.update { it.copy(searchHistory = history) }
        }
        if (saved.isNotBlank() && !SearchHistoryCodec.isJson(saved)) persistSearchHistory(history)
        loadRecentPlayedSearchSongs()?.let { items ->
            _uiState.update { it.copy(recentSearchItems = items) }
        }
    }

    private fun persistSearchHistory(history: List<String>) {
        Settings.shared.searchHistory = SearchHistoryCodec.encode(history)
    }

    fun onQueryChange(newQuery: String) {
        suggestionsJob?.cancel()
        searchJob?.cancel()
        filterJob?.cancel()
        _uiState.update { queryChangeState(it, newQuery) }
        val currentMode = _uiState.value.searchMode
        if (newQuery.length >= 2 && currentMode == SearchMode.ONLINE) {
            suggestionsJob = scope.launch {
                kotlinx.coroutines.delay(300L)
                val result = GlobalYouTubeRepository.instance.getSearchSuggestions(newQuery)
                if (isCurrentSearchRequest(_uiState.value, newQuery, submitted = false, mode = currentMode)) {
                    _uiState.update { state ->
                        state.copy(
                            searchSuggestions = result.copy(
                                recommendedItems = BlockedContent.filterItems(result.recommendedItems),
                            ),
                        )
                    }
                }
            }
        } else {
            _uiState.update { it.copy(searchSuggestions = null) }
        }
    }

    fun searchQuery(newQuery: String) {
        if (newQuery.isNotBlank()) {
            suggestionsJob?.cancel()
            _uiState.update { it.copy(query = newQuery, isQuerySubmitted = true, searchSuggestions = null) }
            search()
        } else if (newQuery.isEmpty()) {
            clearResults()
        }
    }

    fun toggleSearchMode() {
        suggestionsJob?.cancel()
        _uiState.update { state ->
            val newMode = if (state.searchMode == SearchMode.ONLINE) SearchMode.LOCAL else SearchMode.ONLINE
            state.copy(searchMode = newMode, searchSuggestions = null)
        }
        if (_uiState.value.query.isNotEmpty()) {
            search()
        }
    }

    fun search() {
        val currentQuery = _uiState.value.query
        val currentMode = _uiState.value.searchMode
        if (currentQuery.isEmpty()) return

        searchJob?.cancel()
        filterJob?.cancel()
        searchJob = scope.launch {
            _uiState.update {
                it.copy(
                    isSearching = true,
                    hasSearched = true,
                    selectedFilter = null,
                    unfilteredResults = null,
                    filteredResults = null,
                )
            }

            try {
                when (currentMode) {
                    SearchMode.ONLINE -> {
                        val summary = GlobalYouTubeRepository.instance.getSearchSummary(currentQuery)
                        if (isCurrentSearchRequest(_uiState.value, currentQuery, filter = null, mode = currentMode)) {
                            _uiState.update { state ->
                                state.copy(
                                    unfilteredSearchSummary = summary,
                                    searchSummary = summary.withoutBlockedSongs(),
                                    isSearching = false,
                                )
                            }
                        }
                    }
                    SearchMode.LOCAL -> {
                        val summary = searchLocalSummary(currentQuery)
                        if (isCurrentSearchRequest(_uiState.value, currentQuery, filter = null, mode = currentMode)) {
                            _uiState.update { state ->
                                state.copy(
                                    unfilteredSearchSummary = summary,
                                    searchSummary = summary.withoutBlockedSongs(),
                                    isSearching = false,
                                )
                            }
                        }
                    }
                }
                if (_uiState.value.query == currentQuery) addSearchHistory(currentQuery)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (_uiState.value.query == currentQuery) {
                    clearResults()
                    _uiState.update { it.copy(isSearching = false) }
                }
            }
        }
    }

    fun searchFiltered(filter: SearchFilter) {
        val currentQuery = _uiState.value.query
        val currentMode = _uiState.value.searchMode
        if (currentQuery.isEmpty()) return

        filterJob?.cancel()
        searchJob?.cancel()
        filterJob = scope.launch {
            _uiState.update { it.copy(isSearching = true, selectedFilter = filter) }

            try {
                val result = when (currentMode) {
                    SearchMode.ONLINE -> GlobalYouTubeRepository.instance.searchFiltered(currentQuery, filter)
                    SearchMode.LOCAL -> SearchResultPage(searchLocalItems(currentQuery, filter))
                }
                if (isCurrentSearchRequest(_uiState.value, currentQuery, filter, mode = currentMode)) {
                    _uiState.update { state ->
                        state.copy(
                            unfilteredResults = result,
                            filteredResults = result.withoutBlockedItems(),
                            isSearching = false,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (isCurrentSearchRequest(_uiState.value, currentQuery, filter, mode = currentMode)) {
                    val emptyResult = SearchResultPage(emptyList(), null)
                    _uiState.update {
                        it.copy(
                            unfilteredResults = emptyResult,
                            filteredResults = emptyResult,
                            isSearching = false,
                        )
                    }
                }
            }
        }
    }

    fun clearFilter() {
        _uiState.update { it.copy(selectedFilter = null, unfilteredResults = null, filteredResults = null) }
        if (_uiState.value.query.isNotEmpty()) {
            search()
        }
    }

    fun addSearchHistory(query: String) {
        if (Settings.shared.pauseSearchHistory) return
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
        suggestionsJob?.cancel()
        _uiState.update { it.copy(query = query, isQuerySubmitted = true, searchSuggestions = null) }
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

    private suspend fun searchLocalSummary(query: String): SearchSummaryPage {
        val dao = database.dao()
        return SearchSummaryPage(
            listOf(
                SearchSummary("Songs", dao.searchSongs(query, LOCAL_SUMMARY_SIZE).first().filterNot { it.song.isEpisode }.map { it.toSongItem() }),
                SearchSummary("Episodes", dao.searchSongs(query, LOCAL_SUMMARY_SIZE).first().filter { it.song.isEpisode }.map { it.toSongItem() }),
                SearchSummary("Albums", dao.searchAlbums(query, LOCAL_SUMMARY_SIZE).first().map { it.toAlbumItem() }),
                SearchSummary("Artists", dao.searchArtists(query, LOCAL_SUMMARY_SIZE).first().map { it.toArtistItem() }),
            ),
        )
    }

    private fun SearchSummaryPage.withoutBlockedSongs(): SearchSummaryPage =
        copy(
            summaries = summaries.mapNotNull { summary ->
                val items = BlockedContent.filterItems(summary.items)
                if (items.isEmpty()) null else summary.copy(items = items)
            },
        )

    private fun SearchResultPage.withoutBlockedItems(): SearchResultPage =
        copy(items = BlockedContent.filterItems(items))

    private suspend fun searchLocalItems(query: String, filter: SearchFilter): List<YTItem> {
        val dao = database.dao()
        return when (filter) {
            SearchFilter.SONG -> dao.searchSongs(query).first().filterNot { it.song.isEpisode }.map { it.toSongItem() }
            SearchFilter.EPISODE -> dao.searchSongs(query).first().filter { it.song.isEpisode }.map { it.toSongItem() }
            SearchFilter.ALBUM -> dao.searchAlbums(query).first().map { it.toAlbumItem() }
            SearchFilter.ARTIST -> dao.searchArtists(query).first().map { it.toArtistItem() }
            else -> emptyList()
        }
    }

    @Serializable
    private data class PersistedSearchItems(
        val items: List<YTItem>,
    )

    fun resetSearch() {
        suggestionsJob?.cancel()
        searchJob?.cancel()
        filterJob?.cancel()
        _uiState.update {
            it.copy(
                query = "",
                isQuerySubmitted = false,
                hasSearched = false,
                searchSummary = null,
                unfilteredSearchSummary = null,
                filteredResults = null,
                unfilteredResults = null,
                selectedFilter = null,
                searchSuggestions = null
            )
        }
    }

    private fun clearResults() {
        _uiState.update {
            it.copy(
                searchSummary = null,
                unfilteredSearchSummary = null,
                filteredResults = null,
                unfilteredResults = null,
                selectedFilter = null
            )
        }
    }

    fun close() {
        suggestionsJob?.cancel()
        searchJob?.cancel()
        filterJob?.cancel()
    }

    data class SearchUiState(
        val query: String = "",
        val searchMode: SearchMode = SearchMode.ONLINE,
        val isSearching: Boolean = false,
        val isQuerySubmitted: Boolean = false,
        val unfilteredSearchSummary: SearchSummaryPage? = null,
        val searchSummary: SearchSummaryPage? = null,
        val unfilteredResults: SearchResultPage? = null,
        val filteredResults: SearchResultPage? = null,
        val selectedFilter: SearchFilter? = null,
        val searchHistory: List<String> = emptyList(),
        val recentSearchItems: List<YTItem> = emptyList(),
        val hasSearched: Boolean = false,
        val searchSuggestions: SearchSuggestions? = null
    )

    private companion object {
        const val LOCAL_SUMMARY_SIZE = 20
    }
}

private fun Album.toAlbumItem(): AlbumItem =
    AlbumItem(
        id = id,
        title = title,
        thumbnail = thumbnailUrl,
        artists = artists.map { ArtistTiny(it.id, it.name, it.thumbnailUrl) },
        year = album.year?.toString(),
        playlistId = album.playlistId,
        isExplicit = album.explicit,
    )

private fun Artist.toArtistItem(): ArtistItem =
    ArtistItem(
        id = id,
        title = title,
        thumbnail = thumbnailUrl,
    )

object SearchHistoryCodec {
    private val json = Json

    fun isJson(value: String): Boolean = value.trimStart().startsWith("[")

    fun decode(value: String): List<String> {
        if (value.isBlank()) return emptyList()
        if (isJson(value)) {
            return try {
                json.decodeFromString<List<String>>(value).filter { it.isNotBlank() }
            } catch (_: Exception) {
                emptyList()
            }
        }
        val delimiter = if ('|' in value) '|' else ','
        return value.split(delimiter).map(String::trim).filter(String::isNotBlank)
    }

    fun encode(history: List<String>): String = json.encodeToString(history)
}

enum class SearchPresentation {
    IDLE,
    SUGGESTIONS,
    RESULTS,
}

fun searchPresentation(query: String, isSubmitted: Boolean, hasSuggestions: Boolean): SearchPresentation =
    when {
        isSubmitted -> SearchPresentation.RESULTS
        query.length >= 2 && hasSuggestions -> SearchPresentation.SUGGESTIONS
        else -> SearchPresentation.IDLE
    }

fun isCurrentSearchRequest(
    state: SearchViewModel.SearchUiState,
    query: String,
    filter: SearchFilter? = state.selectedFilter,
    submitted: Boolean = state.isQuerySubmitted,
    mode: SearchMode = state.searchMode,
): Boolean =
    state.query == query &&
        state.selectedFilter == filter &&
        state.isQuerySubmitted == submitted &&
        state.searchMode == mode

fun queryChangeState(
    state: SearchViewModel.SearchUiState,
    query: String,
): SearchViewModel.SearchUiState = state.copy(
    query = query,
    isQuerySubmitted = false,
    isSearching = false,
    searchSuggestions = state.searchSuggestions.takeIf { query.length >= 2 },
)
