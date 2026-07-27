package com.metrolist.android.ui.menu

import android.widget.Toast
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.R
import com.metrolist.android.listentogether.AndroidListenTogetherManager
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.viewmodels.AddSongToPlaylistResult
import com.metrolist.android.viewmodels.addSongToPlaylist
import com.metrolist.android.viewmodels.createEditablePlaylist
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.PlayerMenuActionGroup
import com.metrolist.shared.ui.components.PlayerMenuPrimaryActions
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    onGoToArtist: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
    removeLabel: String? = null,
    onEdit: ((String, String) -> Unit)? = null,
    onRefetch: (() -> Unit)? = null,
    onShowInfo: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val database: MusicDatabase = koinInject()
    val downloadAction = rememberMediaDownloadAction(song, onDownload)
    val speedDialToggle = rememberSpeedDialToggle(song)
    val editablePlaylists by database.dao().editablePlaylistsByCreateDateAsc().collectAsState(initial = emptyList())
    val listenTogetherManager = LocalListenTogetherManager.current
    val listenTogetherRole by listenTogetherManager?.role?.collectAsState()
        ?: remember { mutableStateOf(AndroidListenTogetherManager.RoomRole.NONE) }
    val isInListenTogetherRoom by listenTogetherManager?.isInRoom?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val isGuest = isInListenTogetherRoom && listenTogetherRole == AndroidListenTogetherManager.RoomRole.GUEST
    val artistName = song.artists.joinToString(", ") { it.name }
    var showPlaylistChooser by remember { mutableStateOf(false) }
    var duplicatePlaylist by remember { mutableStateOf<Playlist?>(null) }
    var showEditDialog by remember { mutableStateOf(false) }
    var editedTitle by remember(song.id) { mutableStateOf(song.title) }
    var editedArtist by remember(song.id) {
        mutableStateOf(
            song.artists
                .firstOrNull()
                ?.name
                .orEmpty(),
        )
    }

    duplicatePlaylist?.let { playlist ->
        AlertDialog(
            onDismissRequest = { duplicatePlaylist = null },
            title = { Text(stringResource(R.string.duplicates)) },
            text = { Text(stringResource(R.string.song_already_in_named_playlist, song.title, playlist.title)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        duplicatePlaylist = null
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                addSongToPlaylist(database, playlist, song, allowDuplicate = true)
                            }
                            Toast
                                .makeText(
                                    context,
                                    resources.getString(R.string.added_to_named_playlist, playlist.title),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            onDismiss()
                        }
                    },
                ) { Text(stringResource(R.string.add_anyway)) }
            },
            dismissButton = {
                androidx.compose.foundation.layout.Row {
                    TextButton(onClick = { duplicatePlaylist = null }) { Text(stringResource(R.string.cancel)) }
                    TextButton(onClick = {
                        duplicatePlaylist = null
                        onDismiss()
                    }) { Text(stringResource(R.string.skip)) }
                }
            },
        )
    }

    if (showEditDialog && onEdit != null) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(stringResource(R.string.edit_song)) },
            text = {
                androidx.compose.foundation.layout.Column {
                    OutlinedTextField(
                        value = editedTitle,
                        onValueChange = { editedTitle = it },
                        label = { Text(stringResource(R.string.song_title_short)) },
                        singleLine = true,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = editedArtist,
                        onValueChange = { editedArtist = it },
                        label = { Text(stringResource(R.string.song_artist_short)) },
                        singleLine = true,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = editedTitle.isNotBlank() && editedArtist.isNotBlank(),
                    onClick = {
                        onEdit(editedTitle.trim(), editedArtist.trim())
                        showEditDialog = false
                        onDismiss()
                    },
                ) { Text(stringResource(R.string.save)) }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }

    if (showPlaylistChooser) {
        AdaptiveModalBottomSheet(onDismissRequest = onDismiss) {
            PlaylistChooser(
                playlists = editablePlaylists,
                onBack = { showPlaylistChooser = false },
                onCreatePlaylist =
                    if (com.metrolist.shared.state.GlobalYouTubeRepository.instance
                            .canManagePlaylists()
                    ) {
                        { name -> createEditablePlaylist(database, name) }
                    } else {
                        null
                    },
                onChoosePlaylist = { playlist ->
                    scope.launch {
                        val result =
                            try {
                                withContext(Dispatchers.IO) { addSongToPlaylist(database, playlist, song) }
                            } catch (error: CancellationException) {
                                throw error
                            } catch (error: Exception) {
                                Toast
                                    .makeText(
                                        context,
                                        resources.getString(
                                            R.string.could_not_add_to_playlist,
                                            playlist.title,
                                            error.message ?: resources.getString(R.string.error_unknown),
                                        ),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                return@launch
                            }
                        when (result) {
                            AddSongToPlaylistResult.Added -> {
                                Toast
                                    .makeText(
                                        context,
                                        resources.getString(R.string.added_to_named_playlist, playlist.title),
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                onDismiss()
                            }

                            AddSongToPlaylistResult.AlreadyPresent -> {
                                showPlaylistChooser = false
                                duplicatePlaylist = playlist
                            }
                        }
                    }
                },
            )
        }
        return
    }

    MediaMenuBottomSheet(onDismissRequest = onDismiss) {
        MediaMenuHeader(
            title = song.title,
            subtitle = artistName,
            thumbnail = song.thumbnail,
            isExplicit = song.isExplicit,
            actions =
                listOfNotNull(
                    onLike?.let { action ->
                        MediaMenuHeaderAction(
                            icon = if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                            contentDescription = stringResource(if (isLiked) R.string.unlike else R.string.action_like),
                            tint = if (isLiked) MaterialTheme.colorScheme.primary else null,
                            onClick = action,
                        )
                    },
                    onPlay?.let { action ->
                        MediaMenuHeaderAction(
                            MetrolistIcons.Filled.PlayArrow,
                            stringResource(R.string.play),
                            onClick = {
                                action()
                                onDismiss()
                            },
                            isPrimary = true,
                        )
                    },
                ),
        )

        PlayerMenuPrimaryActions(
            actions =
                listOfNotNull(
                    onStartRadio?.takeUnless { isGuest }?.let {
                        PlayerMenuAction(
                            MetrolistIcons.Outlined.Sensors,
                            stringResource(R.string.start_radio),
                            onClick = it,
                        )
                    },
                    PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd, stringResource(R.string.add_to_playlist)) {
                        if (onAddToPlaylist != null) onAddToPlaylist() else showPlaylistChooser = true
                    },
                    onShare?.let {
                        PlayerMenuAction(MetrolistIcons.Outlined.Share, stringResource(R.string.share)) {
                            it()
                            onDismiss()
                        }
                    },
                ),
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        Spacer(Modifier.height(12.dp))
        PlayerMenuActionGroup(
            actions =
                if (isGuest) {
                    listOf(
                        PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.QueueMusic, stringResource(R.string.suggest_to_host)) {
                            listenTogetherManager?.suggestTrack(song)
                            Toast.makeText(context, resources.getString(R.string.suggested_to_host), Toast.LENGTH_SHORT).show()
                            onDismiss()
                        },
                    )
                } else {
                    listOfNotNull(
                        onPlayNext?.let {
                            PlayerMenuAction(
                                MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                                stringResource(R.string.play_next),
                                stringResource(R.string.play_next_desc),
                            ) {
                                it()
                                onDismiss()
                            }
                        },
                        onAddToQueue?.let {
                            PlayerMenuAction(
                                MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                                stringResource(R.string.add_to_queue),
                                stringResource(R.string.add_to_queue_desc),
                            ) {
                                it()
                                onDismiss()
                            }
                        },
                    )
                },
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        Spacer(Modifier.height(12.dp))
        PlayerMenuActionGroup(
            actions =
                listOfNotNull(
                    speedDialToggle.let { toggle ->
                        PlayerMenuAction(
                            MetrolistIcons.Filled.PushPin,
                            stringResource(if (toggle.isPinned) R.string.unpin_from_speed_dial else R.string.pin_to_speed_dial),
                        ) {
                            toggle.toggle()
                            onDismiss()
                        }
                    },
                    onRemove?.let {
                        PlayerMenuAction(MetrolistIcons.Outlined.Delete, removeLabel ?: stringResource(R.string.remove)) {
                            it()
                            onDismiss()
                        }
                    },
                    PlayerMenuAction(
                        if (downloadAction.isDownloaded) MetrolistIcons.Outlined.OfflinePin else MetrolistIcons.Outlined.Download,
                        stringResource(if (downloadAction.isDownloaded) R.string.remove_download else R.string.action_download),
                        stringResource(if (downloadAction.isDownloaded) R.string.delete_downloaded_audio else R.string.download_desc),
                    ) {
                        downloadAction.invoke()
                        onDismiss()
                    },
                ),
            modifier = Modifier.padding(horizontal = 16.dp),
        )

        Spacer(Modifier.height(12.dp))
        PlayerMenuActionGroup(
            actions =
                listOfNotNull(
                    onGoToArtist?.let {
                        PlayerMenuAction(MetrolistIcons.Outlined.Person, stringResource(R.string.view_artist), artistName) {
                            it()
                            onDismiss()
                        }
                    },
                    onGoToAlbum?.let {
                        PlayerMenuAction(
                            MetrolistIcons.Outlined.Album,
                            stringResource(if (song.podcastId != null) R.string.view_podcast else R.string.view_album),
                            song.album?.name,
                        ) {
                            it()
                            onDismiss()
                        }
                    },
                    onShowInfo?.let {
                        PlayerMenuAction(MetrolistIcons.Outlined.Info, stringResource(R.string.details)) {
                            it()
                            onDismiss()
                        }
                    },
                    onRefetch?.let {
                        PlayerMenuAction(
                            MetrolistIcons.Outlined.Refresh,
                            stringResource(R.string.refetch),
                            stringResource(R.string.refetch_desc),
                        ) {
                            it()
                            onDismiss()
                        }
                    },
                    onEdit?.let {
                        PlayerMenuAction(
                            MetrolistIcons.Outlined.Edit,
                            stringResource(R.string.edit),
                            stringResource(R.string.edit_song_description),
                        ) {
                            showEditDialog =
                                true
                        }
                    },
                ),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}
