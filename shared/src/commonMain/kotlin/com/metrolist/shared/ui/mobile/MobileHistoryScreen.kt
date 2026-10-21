@file:Suppress("FunctionName")

package com.metrolist.shared.ui.mobile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.metrolist.shared.db.HistoryCursor
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.StoredHistoryRow
import com.metrolist.shared.db.historyChanges
import com.metrolist.shared.db.historySong
import com.metrolist.shared.db.recentVisibleHistory
import com.metrolist.shared.db.updateHistorySong
import com.metrolist.shared.db.withDatabaseTransaction
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.delete_failed
import com.metrolist.shared.generated.resources.error
import com.metrolist.shared.model.HistoryEntryUi
import com.metrolist.shared.model.HistorySortMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.defaultDirection
import com.metrolist.shared.model.filterAndSortHistory
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.screens.HistoryContent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun MobileHistoryScreen(
    database: MusicDatabase,
    playbackController: PlaybackController,
    onBack: () -> Unit,
    formatMonth: (Long) -> String,
    onSongMenu: (SongItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var rows by remember(database) { mutableStateOf(emptyList<StoredHistoryRow>()) }
    var entries by remember(database) { mutableStateOf(emptyList<HistoryEntryUi>()) }
    var displayedEntries by remember(database) { mutableStateOf(emptyList<HistoryEntryUi>()) }
    var hasMore by remember(database) { mutableStateOf(false) }
    var isLoading by remember(database) { mutableStateOf(true) }
    var loadingPage by remember(database) { mutableStateOf(false) }
    var expanded by remember(database) { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var sortDirection by remember { mutableStateOf(SortDirection.DESCENDING) }
    var sortMode by remember { mutableStateOf(HistorySortMode.NEWEST) }
    var selectedIds by remember { mutableStateOf(emptySet<String>()) }
    var isDeleting by remember { mutableStateOf(false) }
    var failedDeletion by remember { mutableStateOf<Pair<Set<String>, Boolean>?>(null) }
    var failedUpdate by remember { mutableStateOf<(() -> Unit)?>(null) }
    val needsAll = expanded || query.isNotBlank() || sortMode != HistorySortMode.NEWEST || sortDirection != SortDirection.DESCENDING
    LaunchedEffect(database, needsAll) {
        database.historyChanges().collectLatest {
            isLoading = true
            try {
                val limit = if (needsAll) Int.MAX_VALUE else maxOf(100, rows.size)
                rows = database.recentVisibleHistory(limit, catalogArtistIds = true)
                hasMore = rows.size == limit && !needsAll
            } finally {
                isLoading = false
            }
        }
    }
    LaunchedEffect(rows, query, sortMode, sortDirection) {
        val result =
            withContext(Dispatchers.Default) {
                val context = currentCoroutineContext()
                val ui =
                    rows.map {
                        context.ensureActive()
                        it.toHistoryEntry()
                    }
                ui to
                    ui.filterAndSortHistory(
                        query,
                        sortMode,
                        HistoryEntryUi::title,
                        HistoryEntryUi::artists,
                        HistoryEntryUi::album,
                        HistoryEntryUi::playedAt,
                        HistoryEntryUi::playTimeMs,
                        checkCancelled = { context.ensureActive() },
                        direction = sortDirection,
                    )
            }
        entries = result.first
        displayedEntries = result.second
        selectedIds = selectedIds.intersect(entries.mapTo(mutableSetOf()) { it.id })
    }

    fun loadMore() {
        if (!hasMore || loadingPage || isLoading || needsAll) return
        val last = rows.lastOrNull() ?: return
        loadingPage = true
        scope.launch {
            try {
                val page = database.recentVisibleHistory(100, before = HistoryCursor(last.playedAt, last.id), catalogArtistIds = true)
                rows = rows + page
                hasMore = page.size == 100
            } finally {
                loadingPage = false
            }
        }
    }

    fun deleteEntries(
        ids: Set<String>,
        alsoRemote: Boolean,
    ) {
        if (ids.isEmpty() || isDeleting) return
        val chunks = ids.map(String::toLong).chunked(500)
        isDeleting = true
        failedDeletion = null
        failedUpdate = null
        scope.launch {
            try {
                if (alsoRemote) {
                    val tokens =
                        chunks
                            .flatMap { database.dao().historyTokens(it) }
                            .filterNotNull()
                            .filter(String::isNotBlank)
                            .distinct()
                    GlobalYouTubeRepository.instance.removeHistoryItems(tokens)
                }
                database.withDatabaseTransaction { chunks.forEach { database.dao().deleteHistoryIds(it) } }
                selectedIds = emptySet()
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                failedDeletion = ids to alsoRemote
            } finally {
                isDeleting = false
            }
        }
    }

    fun updateEntry(
        songId: String,
        title: String,
        artists: String,
        album: String?,
    ) {
        failedUpdate = null
        failedDeletion = null
        scope.launch {
            try {
                database.updateHistorySong(songId, title, artists, album)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                failedUpdate = { updateEntry(songId, title, artists, album) }
            }
        }
    }

    HistoryContent(
        entries = entries,
        displayedEntries = displayedEntries,
        query = query,
        sortMode = sortMode,
        sortDirection = sortDirection,
        onSortDirectionChange = { sortDirection = it },
        selectedIds = selectedIds,
        isLoading = isLoading,
        onLoadMore = if (hasMore) ::loadMore else null,
        isDeleting = isDeleting,
        error =
            when {
                failedDeletion != null -> stringResource(Res.string.delete_failed)
                failedUpdate != null -> stringResource(Res.string.error)
                else -> null
            },
        canDeleteRemote = GlobalYouTubeRepository.instance.isYouTubeHistoryAvailable(),
        onQueryChange = { query = it },
        onSortChange = {
            sortMode = it
            sortDirection = it.defaultDirection
        },
        onRefresh = { failedDeletion?.let { deleteEntries(it.first, it.second) } ?: failedUpdate?.invoke() },
        onPlay = { entry -> scope.launch { database.historySong(entry.id.toLong())?.let(playbackController::play) } },
        onSongMenu = { entry -> scope.launch { database.historySong(entry.id.toLong())?.let(onSongMenu) } },
        onToggleSelection = { id -> selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id },
        onSelectAll = { ids ->
            if (ids.isEmpty() || !hasMore) {
                selectedIds = ids
            } else {
                scope.launch {
                    val all = database.recentVisibleHistory(Int.MAX_VALUE, catalogArtistIds = true)
                    rows = all
                    hasMore = false
                    expanded = true
                    selectedIds = all.mapTo(mutableSetOf()) { it.id.toString() }
                }
            }
        },
        onUpdate = { entry, title, artists, album -> updateEntry(entry.songId, title, artists, album) },
        onDelete = { entry, alsoRemote -> deleteEntries(setOf(entry.id), alsoRemote) },
        onDeleteSelected = ::deleteEntries,
        onNavigateBack = onBack,
        formatMonth = formatMonth,
        modifier = modifier,
        canRefresh = false,
    )
}

private fun StoredHistoryRow.toHistoryEntry() =
    HistoryEntryUi(id.toString(), songId, title, artists, album, thumbnailUrl, playedAt, remoteFeedbackToken, playTimeMs)
