package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.history.HistoryEntry
import com.metrolist.desktop.state.history.HistoryScreenState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.desktop.ui.components.SongContextMenu
import com.metrolist.shared.model.HistoryEntryUi
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.defaultDirection
import com.metrolist.shared.model.filterAndSortHistory
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.ui.menu.cursorContextMenu
import com.metrolist.shared.ui.menu.rememberCursorContextMenuState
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
    val songMenu = rememberCursorContextMenuState()
    var menuSong by remember { mutableStateOf<SongItem?>(null) }

    LaunchedEffect(state.query) {
        delay(300.milliseconds)
        state.debouncedQuery = state.query
    }
    LaunchedEffect(state.refreshKey) { state.loadHistory(scope) }

    val displayedEntries =
        remember(state.entries, state.debouncedQuery, state.sortMode, state.sortDirection) {
            state.entries.filterAndSortHistory(
                query = state.debouncedQuery,
                sortMode = state.sortMode,
                direction = state.sortDirection,
                extractTitle = HistoryEntry::title,
                extractArtists = HistoryEntry::artists,
                extractAlbum = HistoryEntry::album,
                extractPlayedAt = HistoryEntry::playedAt,
                extractPlayTimeMs = HistoryEntry::playTimeMs,
            )
        }

    val uiEntries = remember(state.entries) { state.entries.map(HistoryEntry::toUi) }
    val uiDisplayedEntries = remember(displayedEntries) { displayedEntries.map(HistoryEntry::toUi) }

    HistoryContent(
        modifier = Modifier.cursorContextMenu(songMenu, openOnSecondaryClick = false),
        entries = uiEntries,
        displayedEntries = uiDisplayedEntries,
        query = state.query,
        sortMode = state.sortMode,
        sortDirection = state.sortDirection,
        onSortDirectionChange = { state.sortDirection = it },
        selectedIds = state.selectedIds.mapTo(mutableSetOf(), Long::toString),
        isLoading = state.isLoading,
        isDeleting = state.isDeleting,
        error = null,
        canDeleteRemote = state.canDeleteRemote,
        onQueryChange = { state.query = it },
        onSortChange = {
            state.sortMode = it
            state.sortDirection = it.defaultDirection
        },
        onRefresh = { state.refreshKey++ },
        onPlay = { PlayerState.playFromId(it.songId) },
        onSongMenu = {
            menuSong = it.toSongItem()
            songMenu.open()
        },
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
    menuSong?.let { song ->
        SongContextMenu(song = song, expanded = songMenu.expanded, offset = songMenu.offset, onDismiss = {
            songMenu.dismiss()
            menuSong =
                null
        })
    }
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
        playTimeMs = playTimeMs,
    )

private fun formatHistoryMonth(playedAt: Long): String =
    DateTimeFormatter
        .ofPattern("MMMM yyyy", Locale.getDefault())
        .format(Instant.ofEpochMilli(playedAt).atZone(ZoneId.systemDefault()))
