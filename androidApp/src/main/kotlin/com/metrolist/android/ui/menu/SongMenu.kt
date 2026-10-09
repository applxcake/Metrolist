package com.metrolist.android.ui.menu

import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.listentogether.AndroidListenTogetherManager
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.viewmodels.AddSongToPlaylistResult
import com.metrolist.android.viewmodels.addSongToPlaylist
import com.metrolist.android.viewmodels.createEditablePlaylist
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_anyway
import com.metrolist.shared.generated.resources.added_to_named_playlist
import com.metrolist.shared.generated.resources.blocked_artists_count
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.could_not_add_to_playlist
import com.metrolist.shared.generated.resources.details
import com.metrolist.shared.generated.resources.disliked_song
import com.metrolist.shared.generated.resources.duplicates
import com.metrolist.shared.generated.resources.error_unknown
import com.metrolist.shared.generated.resources.refetch
import com.metrolist.shared.generated.resources.refetch_desc
import com.metrolist.shared.generated.resources.removed_dislike
import com.metrolist.shared.generated.resources.skip
import com.metrolist.shared.generated.resources.song_already_in_named_playlist
import com.metrolist.shared.generated.resources.song_updated
import com.metrolist.shared.generated.resources.suggested_to_host
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.editSongMetadata
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.EditSongDialog
import com.metrolist.shared.ui.menu.MediaDownloadState
import com.metrolist.shared.ui.menu.MediaMenuSheetContent
import com.metrolist.shared.ui.menu.songMediaMenuModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SongMenu(
    song: SongItem,
    isLiked: Boolean,
    onDismiss: () -> Unit,
    onPlay: (() -> Unit)? = null,
    onStartRadio: (() -> Unit)? = null,
    onPlayNext: (() -> Unit)? = null,
    onAddToQueue: (() -> Unit)? = null,
    onAddToPlaylist: (() -> Unit)? = null,
    onLike: (() -> Unit)? = null,
    onShare: (() -> Unit)? = null,
    onDownload: (() -> Unit)? = null,
    onGoToAlbum: (() -> Unit)? = null,
    onGoToArtist: ((String) -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    removeLabel: String? = null,
    onEdit: ((String, String) -> Unit)? = null,
    onRefetch: (() -> Unit)? = null,
    onShowInfo: (() -> Unit)? = null,
) {
    val suggestedToHostText = stringResource(Res.string.suggested_to_host)

    val blockedArtistText = pluralStringResource(Res.plurals.blocked_artists_count, 1, 1)
    val dislikedText = stringResource(Res.string.disliked_song)
    val removedDislikeText = stringResource(Res.string.removed_dislike)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val database: MusicDatabase = koinInject()
    val downloadAction = rememberMediaDownloadAction(song, onDownload)
    val speedDialToggle = rememberSpeedDialToggle(song)
    val editablePlaylists = rememberEditablePlaylists(database)
    val listenTogetherManager = LocalListenTogetherManager.current
    val listenTogetherRole by listenTogetherManager?.role?.collectAsState()
        ?: remember { mutableStateOf(ListenTogetherRoomRole.NONE) }
    val isInListenTogetherRoom by listenTogetherManager?.isInRoom?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val isGuest = isInListenTogetherRoom && listenTogetherRole == ListenTogetherRoomRole.GUEST
    var showPlaylistChooser by remember { mutableStateOf(false) }
    var duplicatePlaylist by remember { mutableStateOf<Playlist?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    val editAction =
        onEdit ?: { title, artist ->
            scope.launch {
                withContext(Dispatchers.IO) { editSongMetadata(database, song, title, artist) }
                Toast.makeText(context, getString(Res.string.song_updated), Toast.LENGTH_SHORT).show()
            }
        }

    if (showEditDialog) {
        val effectiveSong = SongMetadataState.apply(song)
        EditSongDialog(
            title = effectiveSong.title,
            artist =
                effectiveSong.artists
                    .firstOrNull()
                    ?.name
                    .orEmpty(),
            onSave = { title, artist ->
                editAction(title, artist)
                showEditDialog = false
                onDismiss()
            },
            onDismiss = { showEditDialog = false },
        )
        return
    }

    if (showPlaylistChooser) {
        AdaptiveModalBottomSheet(onDismissRequest = onDismiss) {
            PlaylistChooser(
                playlists = editablePlaylists,
                onBack = { showPlaylistChooser = false },
                onCreatePlaylist =
                    if (GlobalYouTubeRepository.instance
                            .canManagePlaylists()
                    ) {
                        { name -> createEditablePlaylist(database, name) }
                    } else {
                        null
                    },
                onChoosePlaylist = choosePlaylist@{ playlist ->

                    val result =
                        try {
                            withContext(Dispatchers.IO) { addSongToPlaylist(database, playlist, song) }
                        } catch (error: CancellationException) {
                            throw error
                        } catch (error: Exception) {
                            Toast
                                .makeText(
                                    context,
                                    getString(
                                        Res.string.could_not_add_to_playlist,
                                        playlist.title,
                                        error.message ?: getString(Res.string.error_unknown),
                                    ),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            return@choosePlaylist
                        }
                    when (result) {
                        AddSongToPlaylistResult.InProgress -> {
                            return@choosePlaylist
                        }

                        AddSongToPlaylistResult.Added -> {
                            Toast
                                .makeText(
                                    context,
                                    getString(Res.string.added_to_named_playlist, playlist.title),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            onDismiss()
                        }

                        AddSongToPlaylistResult.AlreadyPresent -> {
                            duplicatePlaylist = playlist
                        }
                    }
                },
            )
        }
        duplicatePlaylist?.let { playlist ->
            AlertDialog(
                onDismissRequest = { duplicatePlaylist = null },
                title = { Text(stringResource(Res.string.duplicates)) },
                text = { Text(stringResource(Res.string.song_already_in_named_playlist, song.title, playlist.title)) },
                confirmButton = {
                    TextButton(onClick = {
                        duplicatePlaylist = null
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { addSongToPlaylist(database, playlist, song, allowDuplicate = true) }
                            if (result == AddSongToPlaylistResult.InProgress) return@launch
                            Toast
                                .makeText(
                                    context,
                                    getString(Res.string.added_to_named_playlist, playlist.title),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            onDismiss()
                        }
                    }) { Text(stringResource(Res.string.add_anyway)) }
                },
                dismissButton = {
                    androidx.compose.foundation.layout.Row {
                        TextButton(onClick = { duplicatePlaylist = null }) { Text(stringResource(Res.string.cancel)) }
                        TextButton(onClick = {
                            duplicatePlaylist = null
                            onDismiss()
                        }) { Text(stringResource(Res.string.skip)) }
                    }
                },
            )
        }
        return
    }

    val model =
        songMediaMenuModel(
            song = song,
            onDismiss = onDismiss,
            isLiked = isLiked,
            isDisliked = SongLikeState.isDisliked(song.id),
            isGuest = isGuest,
            isPinned = speedDialToggle.isPinned,
            downloadState =
                if (downloadAction.isDownloaded) {
                    MediaDownloadState.DOWNLOADED
                } else {
                    MediaDownloadState.NOT_DOWNLOADED
                },
            onPlay = onPlay,
            onLike = onLike,
            onDislike = {
                SongLikeState.toggleDislike(song)
                val isDisliked = SongLikeState.isDisliked(song.id)
                Toast
                    .makeText(
                        context,
                        if (isDisliked) dislikedText else removedDislikeText,
                        Toast.LENGTH_SHORT,
                    ).show()
            },
            onStartRadio = onStartRadio,
            onAddToPlaylist = { if (onAddToPlaylist != null) onAddToPlaylist() else showPlaylistChooser = true },
            onShare = onShare,
            onSuggestToHost = {
                AndroidListenTogetherManager.suggestTrack(song)
                Toast.makeText(context, suggestedToHostText, Toast.LENGTH_SHORT).show()
            },
            onPlayNext = onPlayNext,
            onAddToQueue = onAddToQueue,
            onTogglePin = speedDialToggle.toggle,
            onDownload = downloadAction.invoke,
            onBlockArtist =
                song.artists.firstOrNull { it.id != null }?.let { artist ->
                    {
                        BlockedContent.blockArtist(artist)
                        Toast
                            .makeText(
                                context,
                                blockedArtistText,
                                Toast.LENGTH_SHORT,
                            ).show()
                    }
                },
            onRemove = onRemove,
            removeLabel = removeLabel,
            onEdit = { showEditDialog = true },
            onGoToArtist = onGoToArtist,
            onGoToAlbum = onGoToAlbum,
            additionalActions =
                listOfNotNull(
                    onShowInfo?.let {
                        PlayerMenuAction(MetrolistIcons.Outlined.Info, stringResource(Res.string.details)) {
                            it()
                            onDismiss()
                        }
                    },
                    onRefetch?.let {
                        PlayerMenuAction(
                            MetrolistIcons.Outlined.Refresh,
                            stringResource(Res.string.refetch),
                            stringResource(Res.string.refetch_desc),
                        ) {
                            it()
                            onDismiss()
                        }
                    },
                ),
        )
    MediaMenuBottomSheet(onDismissRequest = onDismiss) {
        MediaMenuSheetContent(model)
    }
}
