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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.listentogether.AndroidListenTogetherManager
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.viewmodels.AddSongToPlaylistResult
import com.metrolist.android.viewmodels.addSongToPlaylist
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
    removeLabel: String = "Remove",
    onEdit: ((String, String) -> Unit)? = null,
    onRefetch: (() -> Unit)? = null,
    onShowInfo: (() -> Unit)? = null,
) {
    val context = LocalContext.current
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
            title = { Text("Duplicates") },
            text = { Text("${song.title} is already in ${playlist.title}.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        duplicatePlaylist = null
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                addSongToPlaylist(database, playlist, song, allowDuplicate = true)
                            }
                            Toast.makeText(context, "Added to ${playlist.title}", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }
                    },
                ) { Text("Add anyway") }
            },
            dismissButton = {
                androidx.compose.foundation.layout.Row {
                    TextButton(onClick = { duplicatePlaylist = null }) { Text("Cancel") }
                    TextButton(onClick = {
                        duplicatePlaylist = null
                        onDismiss()
                    }) { Text("Skip") }
                }
            },
        )
    }

    if (showEditDialog && onEdit != null) {
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit song") },
            text = {
                androidx.compose.foundation.layout.Column {
                    OutlinedTextField(
                        value = editedTitle,
                        onValueChange = { editedTitle = it },
                        label = { Text("Title") },
                        singleLine = true,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = editedArtist,
                        onValueChange = { editedArtist = it },
                        label = { Text("Artist") },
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
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showEditDialog = false }) { Text("Cancel") } },
        )
    }

    if (showPlaylistChooser) {
        AdaptiveModalBottomSheet(onDismissRequest = onDismiss) {
            PlaylistChooser(
                playlists = editablePlaylists,
                onBack = { showPlaylistChooser = false },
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
                                        "Couldn't add to ${playlist.title}: ${error.message ?: "Unknown error"}",
                                        Toast.LENGTH_SHORT,
                                    ).show()
                                return@launch
                            }
                        when (result) {
                            AddSongToPlaylistResult.Added -> {
                                Toast.makeText(context, "Added to ${playlist.title}", Toast.LENGTH_SHORT).show()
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
                            contentDescription = if (isLiked) "Unlike" else "Like",
                            tint = if (isLiked) MaterialTheme.colorScheme.primary else null,
                            onClick = action,
                        )
                    },
                    onPlay?.let { action ->
                        MediaMenuHeaderAction(
                            MetrolistIcons.Filled.PlayArrow,
                            "Play",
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
                            "Start radio",
                            onClick = it,
                        )
                    },
                    PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd, "Add to playlist") {
                        if (onAddToPlaylist != null) onAddToPlaylist() else showPlaylistChooser = true
                    },
                    onShare?.let {
                        PlayerMenuAction(MetrolistIcons.Outlined.Share, "Share") {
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
                        PlayerMenuAction(MetrolistIcons.AutoMirrored.Outlined.QueueMusic, "Suggest to host") {
                            listenTogetherManager?.suggestTrack(song)
                            Toast.makeText(context, "Suggested to host", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        },
                    )
                } else {
                    listOfNotNull(
                        onPlayNext?.let {
                            PlayerMenuAction(
                                MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                                "Play next",
                                "Add to the top of your queue",
                            ) {
                                it()
                                onDismiss()
                            }
                        },
                        onAddToQueue?.let {
                            PlayerMenuAction(
                                MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                                "Add to queue",
                                "Add to the bottom of the queue",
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
                    speedDialToggle?.let { toggle ->
                        PlayerMenuAction(
                            MetrolistIcons.Filled.PushPin,
                            if (toggle.isPinned) "Unpin from Speed Dial" else "Pin to Speed Dial",
                        ) {
                            toggle.toggle()
                            onDismiss()
                        }
                    },
                    onRemove?.let {
                        PlayerMenuAction(MetrolistIcons.Outlined.Delete, removeLabel) {
                            it()
                            onDismiss()
                        }
                    },
                    PlayerMenuAction(
                        if (downloadAction.isDownloaded) MetrolistIcons.Outlined.OfflinePin else MetrolistIcons.Outlined.Download,
                        if (downloadAction.isDownloaded) "Remove download" else "Download",
                        if (downloadAction.isDownloaded) "Delete downloaded audio" else "Make available for offline playback",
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
                        PlayerMenuAction(MetrolistIcons.Outlined.Person, "View artist", artistName) {
                            it()
                            onDismiss()
                        }
                    },
                    onGoToAlbum?.let {
                        PlayerMenuAction(
                            MetrolistIcons.Outlined.Album,
                            if (song.podcastId != null) "View podcast" else "View album",
                            song.album?.name,
                        ) {
                            it()
                            onDismiss()
                        }
                    },
                    onShowInfo?.let {
                        PlayerMenuAction(MetrolistIcons.Outlined.Info, "Details") {
                            it()
                            onDismiss()
                        }
                    },
                    onRefetch?.let {
                        PlayerMenuAction(MetrolistIcons.Outlined.Refresh, "Refetch", "Fetch the latest metadata from YouTube Music") {
                            it()
                            onDismiss()
                        }
                    },
                    onEdit?.let {
                        PlayerMenuAction(MetrolistIcons.Outlined.Edit, "Edit", "Change the title and artist of the track") {
                            showEditDialog =
                                true
                        }
                    },
                ),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}
