package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.android.data.HistoryEntry
import com.metrolist.android.data.PlayHistoryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HistoryUiState(
    val entries: List<HistoryEntry> = emptyList(),
    val query: String = "",
    val sortMode: HistorySortMode = HistorySortMode.NEWEST,
    val selectedIds: Set<Long> = emptySet(),
    val isLoading: Boolean = true,
    val isDeleting: Boolean = false,
    val canDeleteRemote: Boolean = false,
)

enum class HistorySortMode {
    NEWEST,
    OLDEST,
    TITLE,
    ARTIST,
    PLAY_TIME,
}

internal fun presentHistory(
    entries: List<HistoryEntry>,
    query: String,
    sortMode: HistorySortMode,
): List<HistoryEntry> {
    val normalized = query.trim()
    val filtered =
        if (normalized.isEmpty()) {
            entries
        } else {
            entries.filter { entry ->
                entry.title.contains(normalized, ignoreCase = true) ||
                    entry.artists.contains(normalized, ignoreCase = true) ||
                    entry.album?.contains(normalized, ignoreCase = true) == true
            }
        }
    return when (sortMode) {
        HistorySortMode.NEWEST -> filtered.sortedByDescending(HistoryEntry::playedAt)
        HistorySortMode.OLDEST -> filtered.sortedBy(HistoryEntry::playedAt)
        HistorySortMode.TITLE -> filtered.sortedBy { it.title.lowercase() }
        HistorySortMode.ARTIST -> filtered.sortedBy { it.artists.lowercase() }
        HistorySortMode.PLAY_TIME -> filtered.sortedByDescending(HistoryEntry::playTimeMs)
    }
}

class HistoryViewModel(
    private val repository: PlayHistoryRepository,
) : ViewModel() {
    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    init {
        loadHistory()
    }

    fun loadHistory() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val entries =
                withContext(Dispatchers.IO) {
                    repository.syncFromYouTubeHistory()
                    repository.getRecentHistory(Int.MAX_VALUE)
                }
            _uiState.value =
                _uiState.value.copy(
                    entries = entries,
                    selectedIds = _uiState.value.selectedIds.intersect(entries.mapTo(mutableSetOf()) { it.id }),
                    isLoading = false,
                    canDeleteRemote =
                        com.metrolist.shared.state.GlobalYouTubeRepository.instance
                            .isYouTubeHistoryAvailable(),
                )
        }
    }

    fun setQuery(query: String) {
        _uiState.value = _uiState.value.copy(query = query)
    }

    fun setSortMode(sortMode: HistorySortMode) {
        _uiState.value = _uiState.value.copy(sortMode = sortMode)
    }

    fun toggleSelection(id: Long) {
        val selected = _uiState.value.selectedIds
        _uiState.value = _uiState.value.copy(selectedIds = if (id in selected) selected - id else selected + id)
    }

    fun selectAll(ids: Set<Long>) {
        val selected = _uiState.value.selectedIds
        _uiState.value =
            _uiState.value.copy(
                selectedIds = if (ids.isNotEmpty() && ids.all(selected::contains)) selected - ids else selected + ids,
            )
    }

    fun clearSelection() {
        _uiState.value = _uiState.value.copy(selectedIds = emptySet())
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
}
