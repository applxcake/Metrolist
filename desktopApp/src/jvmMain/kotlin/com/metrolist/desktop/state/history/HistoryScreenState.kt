package com.metrolist.desktop.state.history

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.desktop.history.HistoryEntry
import com.metrolist.desktop.history.HistoryRepository
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.model.HistorySortMode
import com.metrolist.shared.state.GlobalYouTubeRepository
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
    var sortMode by mutableStateOf(HistorySortMode.NEWEST)
    var selectedIds by mutableStateOf(emptySet<Long>())

    fun loadHistory(scope: CoroutineScope) {
        scope.launch {
            isLoading = true
            val fresh =
                withContext(Dispatchers.IO) {
                    HistoryRepository.syncFromYouTubeHistory()
                    HistoryRepository.getRecentHistory(Int.MAX_VALUE)
                }
            val survivingIds = selectedIds.intersect(fresh.mapTo(mutableSetOf()) { it.id })
            entries = fresh
            selectedIds = survivingIds
            isLoading = false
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
                val fresh = HistoryRepository.getRecentHistory(500)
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
                val fresh = HistoryRepository.getRecentHistory(500)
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
            val fresh = HistoryRepository.getRecentHistory(500)
            withContext(Dispatchers.Main) {
                entries = fresh
                PlayerState.refreshHistory()
            }
        }
    }

    val canDeleteRemote: Boolean
        get() = GlobalYouTubeRepository.instance.isYouTubeHistoryAvailable()

    fun canDeleteEntryRemote(entry: HistoryEntry): Boolean = canDeleteRemote && !entry.remoteFeedbackToken.isNullOrBlank()

    fun bulkCanDeleteRemote(
        entries: List<HistoryEntry>,
        ids: Set<Long>,
    ): Boolean = canDeleteRemote && entries.any { it.id in ids && !it.remoteFeedbackToken.isNullOrBlank() }
}
