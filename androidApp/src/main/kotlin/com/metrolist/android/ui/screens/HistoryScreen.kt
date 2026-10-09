package com.metrolist.android.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.data.HistoryEntry
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.viewmodels.HistoryViewModel
import com.metrolist.shared.model.HistoryEntryUi
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.screens.HistoryContent
import org.koin.androidx.compose.koinViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun HistoryScreen(
    onNavigateBack: () -> Unit,
    viewModel: HistoryViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val playerConnection = LocalPlayerConnection.current ?: return
    var menuSong by remember { mutableStateOf<SongItem?>(null) }
    val entries = uiState.entries.map(HistoryEntry::toUi)
    val displayedEntries = uiState.displayedEntries.map(HistoryEntry::toUi)

    HistoryContent(
        entries = entries,
        displayedEntries = displayedEntries,
        query = uiState.query,
        sortMode = uiState.sortMode,
        sortDirection = uiState.sortDirection,
        onSortDirectionChange = viewModel::setSortDirection,
        selectedIds = uiState.selectedIds.mapTo(mutableSetOf(), Long::toString),
        isLoading = uiState.isLoading,
        isDeleting = uiState.isDeleting,
        error = uiState.error,
        canDeleteRemote = uiState.canDeleteRemote,
        onQueryChange = viewModel::setQuery,
        onSortChange = viewModel::setSortMode,
        onRefresh = viewModel::loadHistory,
        onPlay = { playerConnection.playSong(it.toSongItem(), url = "") },
        onSongMenu = { menuSong = it.toSongItem() },
        onToggleSelection = { viewModel.toggleSelection(it.toLong()) },
        onSelectAll = { viewModel.selectAll(it.mapTo(mutableSetOf(), String::toLong)) },
        onUpdate = { entry, title, artists, album ->
            viewModel.updateEntry(entry.id.toLong(), title, artists, album)
        },
        onDelete = { entry, alsoRemote ->
            viewModel.deleteEntry(entry.id.toLong(), deleteRemote = alsoRemote)
        },
        onDeleteSelected = { ids, alsoRemote ->
            viewModel.deleteEntries(ids.mapTo(mutableSetOf(), String::toLong), deleteRemote = alsoRemote)
        },
        formatMonth = ::formatHistoryMonth,
        onNavigateBack = onNavigateBack,
        contentPadding = PaddingValues(bottom = LocalMiniPlayerBottomInset.current),
    )
    menuSong?.let { song ->
        SongMenu(
            song = song,
            isLiked = SongLikeState.isLiked(song.id),
            onDismiss = { menuSong = null },
            onPlayNext = { playerConnection.addToQueue(song, playNext = true) },
            onAddToQueue = { playerConnection.addToQueue(song) },
            onLike = { SongLikeState.toggleLike(song) },
        )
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
