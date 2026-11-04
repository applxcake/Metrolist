package com.metrolist.shared.ui.components

import androidx.compose.runtime.Composable
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.menu.MediaDownloadState
import com.metrolist.shared.ui.menu.songSelectionActions
import com.metrolist.shared.ui.navigation.NavigationBackHandler
import com.metrolist.shared.ui.selection.SelectionToolbar

@Composable
fun SongSelectionControls(
    selectedCount: Int,
    allSelected: Boolean,
    onDone: () -> Unit,
    onSelectAll: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onDownload: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onRemove: (() -> Unit)? = null,
    selectedSongs: List<SongItem> = emptyList(),
    onPlay: (() -> Unit)? = null,
    onShuffle: (() -> Unit)? = null,
    downloadState: MediaDownloadState = MediaDownloadState.NOT_DOWNLOADED,
    isGuest: Boolean = false,
    removeLabel: String? = null,
) {
    NavigationBackHandler(onBack = onDone)
    val actions =
        songSelectionActions(
            songs = selectedSongs,
            isGuest = isGuest,
            downloadState = downloadState,
            onPlay = onPlay,
            onShuffle = onShuffle,
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onAddToPlaylist = onAddToPlaylist,
            onDownload = onDownload,
            onRemove = onRemove,
            removeLabel = removeLabel,
            onLikeAll = {
                val allLiked = selectedSongs.all { SongLikeState.isLiked(it.id) }
                if (allLiked) {
                    SongLikeState.removeLikes(selectedSongs.map { it.id })
                } else {
                    SongLikeState.addLikes(selectedSongs)
                }
            },
        )
    SelectionToolbar(
        count = selectedCount,
        allSelected = allSelected,
        onClose = onDone,
        onSelectAll = onSelectAll,
        primaryActions = actions.primary,
        overflowActions = actions.overflow,
    )
}
