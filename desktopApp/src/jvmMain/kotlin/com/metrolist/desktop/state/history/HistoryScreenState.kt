package com.metrolist.desktop.state.history

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.desktop.history.HistoryEntry
import com.metrolist.desktop.history.HistoryRepository
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.model.HistorySortMode
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HistoryScreenState {
    var entries by mutableStateOf(PlayerState.historyEntries)
    var isLoading by mutableStateOf(true)
    var refreshKey by mutableStateOf(0)
    var isDeleting by mutableStateOf(false)
    var query by mutableStateOf("")
    var debouncedQuery by mutableStateOf("")
    var sortDirection by mutableStateOf(SortDirection.DESCENDING)
    var sortMode by mutableStateOf(HistorySortMode.NEWEST)
    var selectedIds by mutableStateOf(emptySet<Long>())

    fun loadHistory(scope: CoroutineScope) {
        scope.launch {
            isLoading = true
            val local = withContext(Dispatchers.IO) { HistoryRepository.getRecentHistory(Int.MAX_VALUE) }
            entries = local
            selectedIds = selectedIds.intersect(local.mapTo(mutableSetOf()) { it.id })
            isLoading = false
            val synced =
                try {
                    withContext(Dispatchers.IO) {
                        HistoryRepository.syncFromYouTubeHistory()
                        HistoryRepository.getRecentHistory(Int.MAX_VALUE)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    return@launch
                }
            entries = synced
            selectedIds = selectedIds.intersect(synced.mapTo(mutableSetOf()) { it.id })
        }
    }

    fun deleteEntry(
        entry: HistoryEntry,
        alsoRemote: Boolean,
        scope: CoroutineScope,
    ) {
        isDeleting = true
        scope.launch(Dispatchers.IO) {
            try {
                HistoryRepository.deleteHistoryEntry(entry.id, deleteRemote = alsoRemote)
                val fresh = HistoryRepository.getRecentHistory(Int.MAX_VALUE)
                withContext(Dispatchers.Main) {
                    entries = fresh
                    PlayerState.refreshHistory()
                }
            } finally {
                withContext(Dispatchers.Main) { isDeleting = false }
            }
        }
    }

    fun deleteEntries(
        ids: Set<Long>,
        alsoRemote: Boolean,
        scope: CoroutineScope,
    ) {
        isDeleting = true
        scope.launch(Dispatchers.IO) {
            try {
                HistoryRepository.deleteHistoryEntries(ids, alsoRemote)
                val fresh = HistoryRepository.getRecentHistory(Int.MAX_VALUE)
                withContext(Dispatchers.Main) {
                    entries = fresh
                    selectedIds = emptySet()
                    PlayerState.refreshHistory()
                }
            } finally {
                withContext(Dispatchers.Main) { isDeleting = false }
            }
        }
    }

    fun updateEntry(
        entry: HistoryEntry,
        title: String,
        artists: String,
        album: String?,
        scope: CoroutineScope,
    ) {
        scope.launch(Dispatchers.IO) {
            HistoryRepository.updateHistoryEntry(entry.id, title, artists, album)
            val fresh = HistoryRepository.getRecentHistory(Int.MAX_VALUE)
            withContext(Dispatchers.Main) {
                entries = fresh
                PlayerState.refreshHistory()
            }
        }
    }

    val canDeleteRemote: Boolean
        get() = GlobalYouTubeRepository.instance.isYouTubeHistoryAvailable()
}
