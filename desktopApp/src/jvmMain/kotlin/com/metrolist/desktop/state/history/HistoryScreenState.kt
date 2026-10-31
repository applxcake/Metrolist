package com.metrolist.desktop.state.history

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.desktop.history.HistoryEntry
import com.metrolist.desktop.history.HistoryRepository
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.db.HistoryCursor
import com.metrolist.shared.model.HistoryEntryUi
import com.metrolist.shared.model.HistorySortMode
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.filterAndSortHistory
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HistoryScreenState(
    private val readRecentHistory: suspend (Int) -> List<HistoryEntry> = { HistoryRepository.getRecentHistory(it) },
    private val syncHistory: suspend () -> Boolean = { HistoryRepository.syncFromYouTubeHistory() },
) {
    var entries by mutableStateOf(emptyList<HistoryEntry>())
    var uiEntries by mutableStateOf(emptyList<HistoryEntryUi>())
    var displayedEntries by mutableStateOf(emptyList<HistoryEntryUi>())
    var hasMore by mutableStateOf(false)
    private var loadJob: Job? = null
    private var pageJob: Job? = null
    private val pageSize = 100
    private var uiSource: List<HistoryEntry>? = null
    var loadFailed by mutableStateOf(false)
        private set
    var isLoading by mutableStateOf(true)
    var refreshKey by mutableStateOf(0)
    var isDeleting by mutableStateOf(false)
    var query by mutableStateOf("")
    var debouncedQuery by mutableStateOf("")
    var sortDirection by mutableStateOf(SortDirection.DESCENDING)
    var sortMode by mutableStateOf(HistorySortMode.NEWEST)
    var selectedIds by mutableStateOf(emptySet<Long>())

    fun loadHistory(scope: CoroutineScope) {
        loadJob?.cancel()
        pageJob?.cancel()
        loadJob =
            scope.launch {
                isLoading = true
                loadFailed = false
                try {
                    val local = withContext(Dispatchers.IO) { readRecentHistory(pageSize) }
                    entries = local
                    hasMore = local.size == pageSize
                    selectedIds = selectedIds.intersect(local.mapTo(mutableSetOf()) { it.id })
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    loadFailed = true
                    return@launch
                } finally {
                    if (currentCoroutineContext().isActive) isLoading = false
                }
                val synced =
                    try {
                        if (!withContext(Dispatchers.IO) { syncHistory() }) return@launch
                        withContext(Dispatchers.IO) { readRecentHistory(pageSize) }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        return@launch
                    }
                pageJob?.cancel()
                entries = synced
                hasMore = synced.size == pageSize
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
                withContext(Dispatchers.Main) {
                    entries = entries.filterNot { it.id == entry.id }
                    refillEmptyPage()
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
                withContext(Dispatchers.Main) {
                    entries = entries.filterNot { it.id in ids }
                    refillEmptyPage()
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
            withContext(Dispatchers.Main) {
                entries = entries.map { if (it.id == entry.id) it.copy(title = title, artists = artists, album = album) else it }
                PlayerState.refreshHistory()
            }
        }
    }

    private suspend fun refillEmptyPage() {
        if (entries.isNotEmpty() || !hasMore) return
        entries = withContext(Dispatchers.IO) { readRecentHistory(pageSize) }
        hasMore = entries.size == pageSize
    }

    fun loadMore(scope: CoroutineScope) {
        if (!hasMore || pageJob?.isActive == true || isLoading) return
        val last = entries.lastOrNull() ?: return
        pageJob =
            scope.launch {
                val next =
                    withContext(Dispatchers.IO) {
                        HistoryRepository.getRecentHistory(pageSize, HistoryCursor(last.playedAt, last.id, last.remoteOrder))
                    }
                entries = entries + next
                hasMore = next.size == pageSize
            }
    }

    fun selectAll(
        ids: Set<Long>,
        scope: CoroutineScope,
    ) {
        if (ids.isEmpty() || !hasMore) {
            selectedIds = ids
        } else {
            scope.launch {
                pageJob?.cancel()
                entries = withContext(Dispatchers.IO) { HistoryRepository.getRecentHistory(Int.MAX_VALUE) }
                hasMore = false
                preparePresentation()
                selectedIds = displayedEntries.mapTo(mutableSetOf()) { it.id.toLong() }
            }
        }
    }

    suspend fun preparePresentation() {
        if (hasMore && (debouncedQuery.isNotBlank() || sortMode != HistorySortMode.NEWEST || sortDirection != SortDirection.DESCENDING)) {
            pageJob?.cancel()
            val all = withContext(Dispatchers.IO) { HistoryRepository.getRecentHistory(Int.MAX_VALUE) }
            hasMore = false
            entries = all
            return
        }
        val source = entries
        val cachedUi = uiEntries.takeIf { uiSource === source }
        val query = debouncedQuery
        val mode = sortMode
        val direction = sortDirection
        val result =
            withContext(Dispatchers.Default) {
                val context = currentCoroutineContext()
                val ui =
                    cachedUi ?: source.map {
                        context.ensureActive()
                        HistoryEntryUi(
                            it.id.toString(),
                            it.songId,
                            it.title,
                            it.artists,
                            it.album,
                            it.thumbnailUrl,
                            it.playedAt,
                            it.remoteFeedbackToken,
                            it.playTimeMs,
                            it.remoteDateLabel,
                            it.remoteOrder,
                            hasEstimatedDate = it.source == "YOUTUBE" && it.playTimeMs == null,
                        )
                    }
                ui to
                    ui.filterAndSortHistory(
                        query,
                        mode,
                        HistoryEntryUi::title,
                        HistoryEntryUi::artists,
                        HistoryEntryUi::album,
                        HistoryEntryUi::playedAt,
                        HistoryEntryUi::playTimeMs,
                        checkCancelled = { context.ensureActive() },
                        direction = direction,
                        extractRemoteOrder = HistoryEntryUi::remoteOrder,
                    )
            }
        uiSource = source
        uiEntries = result.first
        displayedEntries = result.second
    }

    val canDeleteRemote: Boolean
        get() = GlobalYouTubeRepository.instance.isYouTubeHistoryAvailable()
}
