package com.metrolist.shared.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.clear
import com.metrolist.shared.generated.resources.clear_collection_confirm
import com.metrolist.shared.generated.resources.confirm_clear_collection
import com.metrolist.shared.generated.resources.confirm_delete_stored_audio
import com.metrolist.shared.generated.resources.menu
import com.metrolist.shared.generated.resources.remove
import com.metrolist.shared.generated.resources.remove_from_device_desc
import com.metrolist.shared.generated.resources.remove_songs_from_device_confirm
import com.metrolist.shared.model.CollectionMeta
import com.metrolist.shared.model.CollectionSort
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PlaylistSongSort
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.defaultDirection
import com.metrolist.shared.model.filterForPlaylistSearch
import com.metrolist.shared.model.presentCollection
import com.metrolist.shared.model.sortedForLikedPlaylist
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.state.moveLikedSong
import com.metrolist.shared.ui.components.CollectionFilterBar
import com.metrolist.shared.ui.components.PlaylistOrderControls
import com.metrolist.shared.ui.components.SongSelectionControls
import com.metrolist.shared.ui.components.libraryCover
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.playback.LocalPlaybackController
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun StoredPlaylistContent(
    id: String,
    title: String,
    subtitle: String,
    icon: ImageVector,
    songs: List<SongItem>,
    emptyContent: @Composable () -> Unit,
    listState: LazyListState,
    onBackClick: () -> Unit,
    onCollectionMenu: (List<SongItem>) -> Unit,
    onTrackMenu: (SongItem) -> Unit,
    onArtistClick: ((String) -> Unit)? = null,
    extraInfo: (@Composable (Int, SongItem) -> Unit)? = null,
    headerAction: (@Composable () -> Unit)? = null,
    collectionMetadata: Map<String, CollectionMeta>? = null,
    playCounts: Map<String, Int> = emptyMap(),
    onRemoveSongs: ((Set<String>) -> Unit)? = null,
    onClearCollection: (() -> Unit)? = null,
    onReorderSongs: ((List<SongItem>) -> Unit)? = null,
    onDownload: (List<SongItem>) -> Unit,
    onAddToPlaylist: (List<SongItem>) -> Unit,
    trackContainer: @Composable (SongItem, Boolean, @Composable () -> Unit) -> Unit = { _, _, content -> content() },
) {
    var collectionDirection by remember(id) { mutableStateOf(SortDirection.DESCENDING) }
    val playback = LocalPlaybackController.current
    val playbackState by playback.state.collectAsState()
    var query by remember(id) { mutableStateOf("") }
    var collectionSort by remember(id) { mutableStateOf(CollectionSort.NEWEST) }
    var playlistSort by remember(id) { mutableStateOf(Settings.shared.playlistSongSort) }
    var playlistSortDirection by remember(id) { mutableStateOf(Settings.shared.playlistSongSortDirection) }
    var reorderMode by remember(id) { mutableStateOf(false) }
    var selectionMode by remember(id) { mutableStateOf(false) }
    var selectedIds by remember(id) { mutableStateOf(emptySet<String>()) }
    var confirmSelectedRemoval by remember { mutableStateOf(false) }
    var confirmClear by remember { mutableStateOf(false) }
    val displayedSongs =
        remember(
            songs,
            collectionMetadata,
            playCounts,
            collectionDirection,
            query,
            collectionSort,
            playlistSort,
            playlistSortDirection,
            reorderMode,
        ) {
            when {
                collectionMetadata != null -> {
                    songs.presentCollection(query, collectionSort, collectionDirection) { song ->
                        collectionMetadata[song.id]?.copy(playCount = playCounts[song.id] ?: 0)
                    }
                }

                onReorderSongs != null && !reorderMode -> {
                    songs
                        .sortedForLikedPlaylist(
                            playlistSort,
                            playlistSortDirection,
                        ).filterForPlaylistSearch(query)
                }

                else -> {
                    songs.filterForPlaylistSearch(query)
                }
            }
        }
    val displayedIds = remember(displayedSongs) { displayedSongs.mapTo(mutableSetOf()) { it.id } }
    val selectedSongs = displayedSongs.filter { it.id in selectedIds }
    val selectionEnabled = collectionMetadata != null && onRemoveSongs != null

    LaunchedEffect(songs) {
        selectedIds = selectedIds.intersect(songs.mapTo(mutableSetOf()) { it.id })
    }

    PlaylistContent(
        trackContainer = { song, _, content ->
            trackContainer(song, reorderMode || selectedIds.isNotEmpty(), content)
        },
        playlist =
            PlaylistItem(
                id = id,
                title = title,
                thumbnail = songs.firstOrNull { !it.thumbnail.isNullOrBlank() }?.thumbnail,
                author = subtitle,
            ),
        songs = displayedSongs,
        text = playlistContentText(),
        onPlayAll = { displayedSongs.firstOrNull()?.let { playback.play(it, displayedSongs) } },
        onShuffle = {
            displayedSongs.shuffled().let { shuffled -> shuffled.firstOrNull()?.let { playback.play(it, shuffled) } }
        },
        onTrackClick = { song, _ ->
            if (selectionMode || selectedIds.isNotEmpty()) {
                selectedIds = selectedIds.toggle(song.id)
            } else {
                playback.play(song, displayedSongs)
            }
        },
        onTrackMenuClick = { song, _ -> onTrackMenu(song) },
        searchQuery = query,
        onSearchQueryChange = { query = it },
        onTrackLongClick = { song ->
            if (!reorderMode) {
                selectionMode = true
                selectedIds = selectedIds + song.id
            }
        },
        selectionControls = {
            if (selectionMode || selectedIds.isNotEmpty()) {
                SongSelectionControls(
                    selectedCount = selectedSongs.size,
                    allSelected = displayedIds.isNotEmpty() && selectedIds.containsAll(displayedIds),
                    onDone = {
                        selectionMode = false
                        selectedIds = emptySet()
                    },
                    onSelectAll = {
                        selectedIds =
                            if (selectedIds.containsAll(displayedIds)) selectedIds - displayedIds else selectedIds + displayedIds
                    },
                    onPlayNext = { playback.playNext(selectedSongs) },
                    onAddToQueue = { playback.addToQueue(selectedSongs) },
                    onDownload = { onDownload(selectedSongs) },
                    onAddToPlaylist = { onAddToPlaylist(selectedSongs) },
                    onRemove =
                        if (id == "local:liked") {
                            { selectedSongs.forEach { SongLikeState.removeLike(it.id) } }
                        } else {
                            null
                        },
                )
            }
        },
        onArtistClick = onArtistClick,
        onBackClick = onBackClick,
        fallbackIcon = icon,
        cover = libraryCover(id.removePrefix("local:")),
        listState = listState,
        currentSongId = playbackState.currentSong?.id,
        isPlaying = playbackState.isPlaying,
        header = {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                headerAction?.invoke()
                IconButton(onClick = { onCollectionMenu(displayedSongs) }) {
                    Icon(MetrolistIcons.Default.MoreVert, stringResource(Res.string.menu))
                }
            }
        },
        orderControls =
            when {
                selectionEnabled -> {
                    {
                        CollectionFilterBar(
                            text = collectionFilterBarText(includeClear = true),
                            query = query,
                            onQueryChange = { query = it },
                            sort = collectionSort,
                            onSortChange = {
                                collectionSort = it
                                collectionDirection = it.defaultDirection
                            },
                            sortDirection = collectionDirection,
                            onSortDirectionChange = { collectionDirection = it },
                            selectedCount = selectedIds.size,
                            selectAllEnabled = displayedIds.isNotEmpty(),
                            allDisplayedSelected = displayedIds.isNotEmpty() && displayedIds.all(selectedIds::contains),
                            onSelectAll = {
                                selectedIds =
                                    if (displayedIds.isNotEmpty() && displayedIds.all(selectedIds::contains)) {
                                        selectedIds - displayedIds
                                    } else {
                                        selectedIds + displayedIds
                                    }
                            },
                            onRemoveSelected = { confirmSelectedRemoval = true },
                            onClear = { confirmClear = true },
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }

                onReorderSongs != null -> {
                    {
                        PlaylistOrderControls(
                            text = playlistOrderControlsText(),
                            sort = playlistSort,
                            sortDirection = playlistSortDirection,
                            reorderMode = reorderMode,
                            canReorder = true,
                            reorderEnabled =
                                playlistSort == PlaylistSongSort.ORIGINAL ||
                                    (playlistSort == PlaylistSongSort.DATE_ADDED && playlistSortDirection == SortDirection.ASCENDING),
                            onSortChange = {
                                playlistSort = it
                                Settings.shared.playlistSongSort = it
                            },
                            onSortDirectionChange = {
                                playlistSortDirection = it
                                Settings.shared.playlistSongSortDirection = it
                            },
                            onReorderModeChange = {
                                reorderMode = it
                                selectionMode = false
                                selectedIds = emptySet()
                            },
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }
                }

                else -> {
                    null
                }
            },
        reorderMode = reorderMode,
        onReorder = { fromIndex, toIndex ->
            val from = displayedSongs.getOrNull(fromIndex)
            val to = displayedSongs.getOrNull(toIndex)
            if (from != null && to != null) {
                onReorderSongs?.invoke(moveLikedSong(songs, from.id, to.id))
            }
        },
        emptyContent = emptyContent,
        trackTrailingContent =
            if (selectionEnabled || selectionMode || extraInfo != null) {
                { song, index ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        extraInfo?.invoke(index, song)
                        IconButton(onClick = { onTrackMenu(song) }) {
                            Icon(MetrolistIcons.Default.MoreVert, stringResource(Res.string.menu))
                        }
                        if (selectionEnabled || selectionMode) {
                            Checkbox(
                                checked = song.id in selectedIds,
                                onCheckedChange = { selectedIds = selectedIds.toggle(song.id) },
                            )
                            if (onRemoveSongs != null) {
                                IconButton(onClick = { onRemoveSongs(setOf(song.id)) }) {
                                    Icon(
                                        MetrolistIcons.Outlined.Delete,
                                        contentDescription = stringResource(Res.string.remove_from_device_desc),
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                null
            },
    )

    if (confirmSelectedRemoval) {
        AlertDialog(
            onDismissRequest = { confirmSelectedRemoval = false },
            title = {
                Text(pluralStringResource(Res.plurals.remove_songs_from_device_confirm, selectedIds.size, selectedIds.size))
            },
            text = { Text(stringResource(Res.string.confirm_delete_stored_audio)) },
            confirmButton = {
                Button(
                    onClick = {
                        onRemoveSongs?.invoke(selectedIds)
                        selectedIds = emptySet()
                        confirmSelectedRemoval = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(Res.string.remove)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSelectedRemoval = false }) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(Res.string.clear_collection_confirm, title)) },
            text = { Text(stringResource(Res.string.confirm_clear_collection)) },
            confirmButton = {
                Button(
                    onClick = {
                        onClearCollection?.invoke()
                        selectedIds = emptySet()
                        confirmClear = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(Res.string.clear)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}

private fun Set<String>.toggle(id: String): Set<String> = if (id in this) this - id else this + id
