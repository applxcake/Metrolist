package com.metrolist.android.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.metrolist.android.data.HistoryEntry
import com.metrolist.android.data.PlayHistoryRepository
import com.metrolist.shared.db.HistoryCursor
import com.metrolist.shared.model.HistoryEntryUi
import com.metrolist.shared.model.HistorySortMode
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.defaultDirection
import com.metrolist.shared.model.filterAndSortHistory
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class HistoryUiState(
    val entries: List<HistoryEntry> = emptyList(),
    val displayedEntries: List<HistoryEntry> = emptyList(),
    val uiEntries: List<HistoryEntryUi> = emptyList(),
    val uiDisplayedEntries: List<HistoryEntryUi> = emptyList(),
    val query: String = "",
    val sortMode: HistorySortMode = HistorySortMode.NEWEST,
    val sortDirection: SortDirection = SortDirection.DESCENDING,
    val selectedIds: Set<Long> = emptySet(),
    val isLoading: Boolean = true,
    val hasMore: Boolean = false,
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
    private var pageJob: Job? = null
    private val pageSize = 100
    private var presentedSource: List<HistoryEntry>? = null
    private var presentedRows: Map<Long, HistoryEntryUi> = emptyMap()

    init {
        loadHistory()
    }

    fun loadHistory() {
        loadJob?.cancel()
        pageJob?.cancel()
        presentationJob?.cancel()
        _uiState.value = _uiState.value.copy(isLoading = true, error = null)
        loadJob =
            viewModelScope.launch {
                try {
                    val local = withContext(Dispatchers.IO) { repository.getRecentHistory(pageSize) }
                    _uiState.value =
                        _uiState.value.copy(
                            entries = local,
                            hasMore = local.size == pageSize,
                            selectedIds = _uiState.value.selectedIds.intersect(local.mapTo(mutableSetOf()) { it.id }),
                            isLoading = false,
                            canDeleteRemote =
                                GlobalYouTubeRepository.instance
                                    .isYouTubeHistoryAvailable(),
                        )
                    refreshPresentation()
                    val synced =
                        try {
                            if (!repository.syncFromYouTubeHistory()) return@launch
                            repository.getRecentHistory(pageSize)
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            return@launch
                        }
                    pageJob?.cancel()
                    _uiState.value =
                        _uiState.value.copy(
                            entries = synced,
                            hasMore = synced.size == pageSize,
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
        if (ids.isEmpty() || !_uiState.value.hasMore) {
            _uiState.value = _uiState.value.copy(selectedIds = ids)
            return
        }
        refreshPresentation(selectAll = true)
    }

    fun loadMore() {
        if (!_uiState.value.hasMore || pageJob?.isActive == true || presentationJob?.isActive == true) return
        val last = _uiState.value.entries.lastOrNull() ?: return
        pageJob =
            viewModelScope.launch {
                val next = repository.getRecentHistory(pageSize, HistoryCursor(last.playedAt, last.id))
                _uiState.value = _uiState.value.copy(entries = _uiState.value.entries + next, hasMore = next.size == pageSize)
                refreshPresentation()
            }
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
                _uiState.value = _uiState.value.copy(entries = _uiState.value.entries.filterNot { it.id in ids }, selectedIds = emptySet())
                if (_uiState.value.entries.isEmpty() && _uiState.value.hasMore) {
                    val next = repository.getRecentHistory(pageSize)
                    _uiState.value = _uiState.value.copy(entries = next, hasMore = next.size == pageSize)
                }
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
            _uiState.value =
                _uiState.value.copy(
                    entries =
                        _uiState.value.entries.map {
                            if (it.id == id) it.copy(title = title, artists = artists, album = album) else it
                        },
                )
            refreshPresentation()
        }
    }

    private fun refreshPresentation(selectAll: Boolean = false) {
        presentationJob?.cancel()
        val original = _uiState.value
        presentationJob =
            viewModelScope.launch {
                val needsAll =
                    selectAll || original.query.isNotBlank() || original.sortMode != HistorySortMode.NEWEST ||
                        original.sortDirection != SortDirection.DESCENDING
                val state =
                    if (needsAll && original.hasMore) {
                        pageJob?.cancel()
                        original.copy(entries = repository.getRecentHistory(Int.MAX_VALUE), hasMore = false)
                    } else {
                        original
                    }
                val cachedRows = presentedRows.takeIf { presentedSource === state.entries }
                val (displayed, rows, uiDisplayed) =
                    withContext(Dispatchers.Default) {
                        val job = currentCoroutineContext()[Job]
                        val displayed =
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
                        val rows =
                            cachedRows ?: state.entries.associate { entry ->
                                job?.ensureActive()
                                entry.id to
                                    HistoryEntryUi(
                                        entry.id.toString(),
                                        entry.songId,
                                        entry.title,
                                        entry.artists,
                                        entry.album,
                                        entry.thumbnailUrl,
                                        entry.playedAt,
                                        entry.remoteFeedbackToken,
                                        entry.playTimeMs,
                                    )
                            }
                        Triple(displayed, rows, displayed.map { rows.getValue(it.id) })
                    }
                val current = _uiState.value
                if (current.entries === original.entries && current.query == state.query && current.sortMode == state.sortMode &&
                    current.sortDirection == state.sortDirection
                ) {
                    presentedSource = state.entries
                    presentedRows = rows
                    _uiState.value =
                        current.copy(
                            entries = state.entries,
                            hasMore = state.hasMore,
                            displayedEntries = displayed,
                            uiEntries = rows.values.toList(),
                            uiDisplayedEntries = uiDisplayed,
                            selectedIds = if (selectAll) displayed.mapTo(mutableSetOf()) { it.id } else current.selectedIds,
                        )
                }
            }
    }
}
