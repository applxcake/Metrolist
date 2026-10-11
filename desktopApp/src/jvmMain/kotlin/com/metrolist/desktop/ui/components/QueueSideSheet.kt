package com.metrolist.desktop.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.playback.ListenTogetherState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.desktop.storage.DownloadManager
import com.metrolist.desktop.storage.DownloadState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.close_queue
import com.metrolist.shared.generated.resources.lock_queue
import com.metrolist.shared.generated.resources.remove_from_queue
import com.metrolist.shared.generated.resources.removed_from_queue
import com.metrolist.shared.generated.resources.undo
import com.metrolist.shared.generated.resources.unlock_queue
import com.metrolist.shared.generated.resources.up_next
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.previewAspectRatio
import com.metrolist.shared.playback.QueueRemoval
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.player.PlaylistInfo
import com.metrolist.shared.ui.player.QueueEvent
import com.metrolist.shared.ui.player.QueueScreen
import com.metrolist.shared.ui.player.QueueScreenState
import com.metrolist.shared.ui.player.QueueTrack
import com.metrolist.shared.utils.formatQueueDuration
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/** Related songs are not queue entries, so they use negative keys that never collide with queue entry keys. */
private fun relatedEntryKey(index: Int): Long = -(index + 1L)

@Composable
internal fun DesktopQueueContent(
    onDismiss: () -> Unit,
    colorScheme: ColorScheme = MaterialTheme.colorScheme,
    modifier: Modifier = Modifier,
) {
    val queueState by PlayerState.queue.state.collectAsState()
    val downloadStates by DownloadManager.downloadStates.collectAsState()
    val isListenTogetherGuest = ListenTogetherState.isListenTogetherGuest()
    val relatedSongs = PlayerState.relatedSongs
    var isQueueLocked by remember { mutableStateOf(Settings.shared.isQueueLocked) }
    var selectedEntryKeys by remember { mutableStateOf(setOf<Long>()) }
    var menuSong by remember { mutableStateOf<Pair<Long, SongItem>?>(null) }
    var menuOffset by remember { mutableStateOf(DpOffset.Zero) }
    var pendingRemoval by remember { mutableStateOf<QueueRemoval?>(null) }
    var showSleepDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(queueState.entries) {
        selectedEntryKeys = selectedEntryKeys.intersect(queueState.entries.mapTo(mutableSetOf()) { it.key })
    }

    val videoId = PlayerState.currentTrack?.id
    LaunchedEffect(videoId) {
        if (videoId != null) PlayerState.fetchRelated(videoId)
    }

    LaunchedEffect(pendingRemoval) {
        val removal = pendingRemoval ?: return@LaunchedEffect
        val count = removal.items.size
        val result =
            snackbarHostState.showSnackbar(
                message = getPluralString(Res.plurals.removed_from_queue, count, count),
                actionLabel = getString(Res.string.undo),
                duration = SnackbarDuration.Short,
            )
        if (result == SnackbarResult.ActionPerformed) PlayerState.restoreQueueItems(removal)
        pendingRemoval = null
    }

    fun SongItem.toQueueTrack(
        entryKey: Long,
        queueIndex: Int,
        isActive: Boolean,
        isSuggested: Boolean,
    ) = QueueTrack(
        id = id,
        title = title,
        artist = artists.joinToString(", ") { it.displayName },
        thumbnailUrl = thumbnail,
        duration = formatQueueDuration(duration?.times(1000L)),
        isExplicit = isExplicit,
        isLiked = PlayerState.isLiked(id),
        isSaved = false,
        isActive = isActive,
        isPlaying = isActive && PlayerState.isPlaying,
        isDownloaded = downloadStates[id] == DownloadState.DOWNLOADED,
        isSuggested = isSuggested,
        canRemove = !isSuggested && queueIndex > queueState.currentIndex && !isQueueLocked,
        queueIndex = queueIndex,
        entryKey = entryKey,
        uniqueKey = if (isSuggested) "rec_$entryKey" else entryKey.toString(),
        thumbnailAspectRatio = previewAspectRatio,
    )

    // Like the previous desktop queue, played tracks stay out of the side sheet: it starts at the current track.
    val tracks =
        queueState.entries
            .withIndex()
            .drop(queueState.currentIndex.coerceAtLeast(0))
            .map { (index, entry) ->
                entry.song.toQueueTrack(entry.key, index, isActive = index == queueState.currentIndex, isSuggested = false)
            }
    val suggestedTracks =
        relatedSongs.mapIndexed { index, song ->
            song.toQueueTrack(relatedEntryKey(index), -1, isActive = false, isSuggested = true)
        }
    val queueSongs = queueState.entries.drop((queueState.currentIndex + 1).coerceAtLeast(0)).map { it.song }
    val totalDuration = queueSongs.sumOf { it.duration ?: 0L }.takeIf { queueSongs.all { song -> song.duration != null } }

    fun songFor(entryKey: Long): SongItem? =
        if (entryKey < 0) {
            relatedSongs.getOrNull((-entryKey - 1).toInt())
        } else {
            queueState.entries.firstOrNull { it.key == entryKey }?.song
        }

    fun selectedSongs() =
        queueState.entries.filter { it.key in selectedEntryKeys }.map { it.song } +
            suggestedTracks.filter { it.entryKey in selectedEntryKeys }.mapNotNull { songFor(it.entryKey) }

    Surface(
        modifier = modifier.fillMaxHeight(),
        shape = RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp),
        color = colorScheme.surfaceContainerLowest,
        tonalElevation = 2.dp,
    ) {
        Box(Modifier.fillMaxSize()) {
            QueueScreen(
                state =
                    QueueScreenState(
                        playlist =
                            PlaylistInfo(
                                name = stringResource(Res.string.up_next),
                                trackCount = queueSongs.size,
                                totalDuration = formatQueueDuration(totalDuration?.times(1000L)),
                            ),
                        tracks = tracks,
                        suggestedTracks = suggestedTracks,
                        isShuffleOn = PlayerState.shuffleEnabled,
                        repeatMode =
                            when (PlayerState.repeatMode) {
                                RepeatMode.OFF -> 0
                                RepeatMode.ONE -> 1
                                RepeatMode.ALL -> 2
                            },
                        isQueueLoading = PlayerState.isRelatedLoading && queueSongs.isEmpty(),
                        selectedEntryKeys = selectedEntryKeys,
                    ),
                isListenTogetherGuest = isListenTogetherGuest,
                onDismiss = onDismiss,
                backHandlerEnabled = false,
                reorderEnabled = !isQueueLocked,
                snackbarHostState = snackbarHostState,
                onEvent = { event ->
                    when (event) {
                        is QueueEvent.PlayTrack -> {
                            if (event.entryKey < 0) {
                                songFor(event.entryKey)?.let { PlayerState.playTrack(it, relatedSongs) }
                            } else {
                                PlayerState.playQueueOccurrence(event.entryKey)
                            }
                        }

                        is QueueEvent.OpenTrackMenu -> {
                            menuSong = songFor(event.entryKey)?.let { event.entryKey to it }
                            menuOffset = event.offset
                        }

                        is QueueEvent.SelectChip -> {}

                        is QueueEvent.SelectTrack -> {
                            selectedEntryKeys = selectedEntryKeys + event.entryKey
                        }

                        is QueueEvent.DeselectTrack -> {
                            selectedEntryKeys = selectedEntryKeys - event.entryKey
                        }

                        // The local desktop queue applies moves synchronously, so each drag step is committed directly.
                        is QueueEvent.ReorderTrack -> {
                            if (event.fromEntryKey >= 0 && event.toEntryKey >= 0) {
                                PlayerState.moveQueueItem(event.fromEntryKey, event.toEntryKey)
                            }
                        }

                        QueueEvent.CommitReorder, QueueEvent.CollapseToolbar -> {}

                        is QueueEvent.RemoveTrack -> {
                            PlayerState.removeQueueOccurrence(event.entryKey)?.let { pendingRemoval = it }
                        }

                        QueueEvent.SelectAll -> {
                            selectedEntryKeys = queueState.entries.mapTo(mutableSetOf()) { it.key }
                        }

                        QueueEvent.AddSelectedToPlaylist -> {
                            PlayerState.showAddToPlaylistSongs = selectedSongs()
                        }

                        QueueEvent.ClearSelection -> {
                            selectedEntryKeys = emptySet()
                        }

                        QueueEvent.DeleteSelected -> {
                            if (!isQueueLocked) {
                                val indices =
                                    queueState.entries
                                        .withIndex()
                                        .filter { (index, entry) -> entry.key in selectedEntryKeys && index > queueState.currentIndex }
                                        .mapTo(mutableSetOf()) { it.index }
                                PlayerState.removeQueueItems(indices)?.let { pendingRemoval = it }
                            }
                            selectedEntryKeys = emptySet()
                        }

                        QueueEvent.DownloadSelected -> {
                            DownloadManager.downloadAll(selectedSongs())
                            selectedEntryKeys = emptySet()
                        }

                        QueueEvent.LikeSelected -> {
                            selectedSongs().forEach(SongLikeState::addLike)
                            selectedEntryKeys = emptySet()
                        }

                        QueueEvent.ToggleShuffle -> {
                            PlayerState.toggleShuffle()
                        }

                        QueueEvent.CycleRepeat -> {
                            PlayerState.cycleRepeatMode()
                        }

                        QueueEvent.ToggleSleepTimer -> {
                            showSleepDialog = true
                        }

                        QueueEvent.TogglePlayPause -> {
                            PlayerState.togglePlay()
                        }

                        QueueEvent.Previous -> {
                            PlayerState.skipPrevious()
                        }

                        QueueEvent.Next -> {
                            PlayerState.skipNext()
                        }

                        QueueEvent.Dismiss -> {
                            onDismiss()
                        }
                    }
                },
                headerActions = {
                    IconButton(
                        onClick = {
                            isQueueLocked = !isQueueLocked
                            Settings.shared.isQueueLocked = isQueueLocked
                        },
                        modifier = Modifier.size(40.dp),
                    ) {
                        Icon(
                            if (isQueueLocked) MetrolistIcons.Rounded.Lock else MetrolistIcons.Rounded.LockOpen,
                            contentDescription = stringResource(if (isQueueLocked) Res.string.unlock_queue else Res.string.lock_queue),
                            tint = if (isQueueLocked) colorScheme.primary else colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(40.dp)) {
                        Icon(
                            MetrolistIcons.Default.Close,
                            contentDescription = stringResource(Res.string.close_queue),
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )

            menuSong?.let { (entryKey, song) ->
                SongContextMenu(
                    song = song,
                    expanded = true,
                    offset = menuOffset,
                    onRemoveFromPlaylist =
                        if (!isListenTogetherGuest && tracks.any { it.entryKey == entryKey && it.canRemove }) {
                            { PlayerState.removeQueueOccurrence(entryKey)?.let { pendingRemoval = it } }
                        } else {
                            null
                        },
                    removeLabel = stringResource(Res.string.remove_from_queue),
                    onDismiss = { menuSong = null },
                )
            }
        }
    }

    if (showSleepDialog) {
        SleepTimerDialog(onDismiss = { showSleepDialog = false })
    }
}
