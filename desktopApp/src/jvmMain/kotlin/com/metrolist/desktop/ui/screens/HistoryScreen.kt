package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.history.HistoryScreenState
import com.metrolist.desktop.utils.HistoryEntry
import com.metrolist.shared.model.HistoryEntryUi
import com.metrolist.shared.model.filterAndSortHistory
import com.metrolist.shared.ui.screens.HistoryContent
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun HistoryScreen() {
    val state = remember { HistoryScreenState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(state.query) {
        delay(300.milliseconds)
        state.debouncedQuery = state.query
    }
    LaunchedEffect(state.refreshKey) { state.loadHistory(scope) }

    val displayedEntries =
        remember(state.entries, state.debouncedQuery, state.sortMode) {
            state.entries.filterAndSortHistory(
                query = state.debouncedQuery,
                sortMode = state.sortMode,
                extractTitle = HistoryEntry::title,
                extractArtists = HistoryEntry::artists,
                extractAlbum = HistoryEntry::album,
                extractPlayedAt = HistoryEntry::playedAt,
                extractPlayTimeMs = { it.duration?.times(1000L) },
            )
        }

    HistoryContent(
        entries = state.entries.map(HistoryEntry::toUi),
        displayedEntries = displayedEntries.map(HistoryEntry::toUi),
        query = state.query,
        sortMode = state.sortMode,
        selectedIds = state.selectedIds.mapTo(mutableSetOf(), Long::toString),
        isLoading = state.isLoading,
        isDeleting = state.isDeleting,
        error = null,
        canDeleteRemote = state.canDeleteRemote,
        onQueryChange = { state.query = it },
        onSortChange = { state.sortMode = it },
        onRefresh = { state.refreshKey++ },
        onPlay = { PlayerState.playFromId(it.songId) },
        onToggleSelection = { id ->
            state.selectedIds =
                state.selectedIds.toMutableSet().apply {
                    val longId = id.toLong()
                    if (!add(longId)) remove(longId)
                }
        },
        onSelectAll = { state.selectedIds = it.mapTo(mutableSetOf(), String::toLong) },
        onUpdate = { entry, title, artists, album ->
            state.entries.firstOrNull { it.id.toString() == entry.id }?.let {
                state.updateEntry(it, title, artists, album, scope)
            }
        },
        onDelete = { entry, alsoRemote ->
            state.entries.firstOrNull { it.id.toString() == entry.id }?.let {
                state.deleteEntry(it, alsoRemote, scope)
            }
        },
        onDeleteSelected = { ids, alsoRemote ->
            state.deleteEntries(ids.mapTo(mutableSetOf(), String::toLong), alsoRemote, scope)
        },
        formatMonth = ::formatHistoryMonth,
        contentPadding = PaddingValues(bottom = 100.dp),
    )
}

private fun HistoryEntry.toUi() =
    HistoryEntryUi(
        id = id.toString(),
        songId = songId,
        title = title,
        artists = artists,
        album = album,
        thumbnailUrl = thumbnailUrl,
        playedAt = playedAt,
        remoteFeedbackToken = remoteFeedbackToken,
        playTimeMs = duration?.times(1000L) ?: 0L,
    )

private fun formatHistoryMonth(playedAt: Long): String =
    DateTimeFormatter
        .ofPattern("MMMM yyyy", Locale.getDefault())
        .format(Instant.ofEpochMilli(playedAt).atZone(ZoneId.systemDefault()))
