package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.android.data.HistoryEntry
import com.metrolist.android.data.PlayHistoryRepository
import com.metrolist.shared.model.HistorySortMode
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.defaultDirection
import com.metrolist.shared.model.filterAndSortHistory
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HistoryUiState(
    val entries: List<HistoryEntry> = emptyList(),
    val displayedEntries: List<HistoryEntry> = emptyList(),
    val query: String = "",
    val sortMode: HistorySortMode = HistorySortMode.NEWEST,
    val sortDirection: SortDirection = SortDirection.DESCENDING,
    val selectedIds: Set<Long> = emptySet(),
    val isLoading: Boolean = true,
    val isDeleting: Boolean = false,
    val canDeleteRemote: Boolean = false,
    val error: String? = null,
)

class HistoryViewModel(
    private val repository: PlayHistoryRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()
    private var loadJob: Job? = null
    private var presentationJob: Job? = null

    init {
        loadHistory()
    }

    fun loadHistory() {
        loadJob?.cancel()
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        loadJob =
            viewModelScope.launch {
                try {
                    val local = withContext(Dispatchers.IO) { repository.getRecentHistory(Int.MAX_VALUE) }
                    _uiState.value =
                        _uiState.value.copy(
                            entries = local,
                            selectedIds = _uiState.value.selectedIds.intersect(local.mapTo(mutableSetOf()) { it.id }),
                            isLoading = false,
                            canDeleteRemote =
                                GlobalYouTubeRepository.instance
                                    .isYouTubeHistoryAvailable(),
                        )
                    refreshPresentation()
                    val synced =
                        try {
                            withContext(Dispatchers.IO) {
                                repository.syncFromYouTubeHistory()
                                repository.getRecentHistory(Int.MAX_VALUE)
                            }
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            return@launch
                        }
                    _uiState.value =
                        _uiState.value.copy(
                            entries = synced,
                            selectedIds = _uiState.value.selectedIds.intersect(synced.mapTo(mutableSetOf()) { it.id }),
                        )
                    refreshPresentation()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    _uiState.value = _uiState.value.copy(isLoading = false, error = error.message ?: "Failed to load history")
                }
            }
    }

    fun setQuery(query: String) {
        if (_uiState.value.query == query) return
        _uiState.value =
            _uiState.value.copy(
                query = query,
                displayedEntries = emptyList(),
                selectedIds = emptySet(),
            )
        refreshPresentation()
    }

    fun setSortMode(sortMode: HistorySortMode) {
        if (_uiState.value.sortMode == sortMode) return
        _uiState.value =
            _uiState.value.copy(
                sortMode = sortMode,
                sortDirection = sortMode.defaultDirection,
                displayedEntries = emptyList(),
                selectedIds = emptySet(),
            )
        refreshPresentation()
    }

    fun setSortDirection(direction: SortDirection) {
        _uiState.value = _uiState.value.copy(sortDirection = direction)
        refreshPresentation()
    }

    fun toggleSelection(id: Long) {
        val selected = _uiState.value.selectedIds
        _uiState.value = _uiState.value.copy(selectedIds = if (id in selected) selected - id else selected + id)
    }

    fun selectAll(ids: Set<Long>) {
        _uiState.value = _uiState.value.copy(selectedIds = ids)
    }

    fun deleteEntry(
        id: Long,
        deleteRemote: Boolean,
    ) = deleteEntries(setOf(id), deleteRemote)

    fun deleteEntries(
        ids: Set<Long>,
        deleteRemote: Boolean,
    ) {
        if (ids.isEmpty()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isDeleting = true)
            try {
                withContext(Dispatchers.IO) { repository.deleteHistoryEntries(ids, deleteRemote) }
                val entries = withContext(Dispatchers.IO) { repository.getRecentHistory(Int.MAX_VALUE) }
                _uiState.value = _uiState.value.copy(entries = entries, selectedIds = emptySet())
                refreshPresentation()
            } finally {
                _uiState.value = _uiState.value.copy(isDeleting = false, isLoading = false)
            }
        }
    }

    fun updateEntry(
        id: Long,
        title: String,
        artists: String,
        album: String?,
    ) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.updateHistoryEntry(id, title, artists, album) }
            loadHistory()
        }
    }

    private fun refreshPresentation() {
        presentationJob?.cancel()
        val state = _uiState.value
        presentationJob =
            viewModelScope.launch {
                val displayed =
                    withContext(Dispatchers.Default) {
                        val job = kotlinx.coroutines.currentCoroutineContext()[Job]
                        state.entries.filterAndSortHistory(
                            query = state.query,
                            sortMode = state.sortMode,
                            direction = state.sortDirection,
                            extractTitle = { it.title },
                            extractArtists = { it.artists },
                            extractAlbum = { it.album },
                            extractPlayedAt = { it.playedAt },
                            extractPlayTimeMs = { it.playTimeMs },
                            checkCancelled = { job?.ensureActive() },
                        )
                    }
                val current = _uiState.value
                if (current.entries === state.entries && current.query == state.query && current.sortMode == state.sortMode &&
                    current.sortDirection == state.sortDirection
                ) {
                    _uiState.value = current.copy(displayedEntries = displayed)
                }
            }
    }
}
