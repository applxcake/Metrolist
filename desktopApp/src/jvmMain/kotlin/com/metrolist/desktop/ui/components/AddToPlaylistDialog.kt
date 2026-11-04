/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.desktop.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.auth.AuthState
import com.metrolist.desktop.state.content.LibraryContentState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.desktop.state.playback.PlaylistAdditionStopped
import com.metrolist.desktop.ui.screens.PlaylistNameDialog
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_to_playlist
import com.metrolist.shared.generated.resources.added_songs_to_playlist
import com.metrolist.shared.generated.resources.already_in_playlist_name
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.could_not_add_to_playlist
import com.metrolist.shared.generated.resources.create_playlist_dialog_title
import com.metrolist.shared.generated.resources.error_unknown
import com.metrolist.shared.generated.resources.no_editable_playlists
import com.metrolist.shared.generated.resources.playlist_add_progress
import com.metrolist.shared.generated.resources.playlist_add_stopped
import com.metrolist.shared.generated.resources.playlist_add_uncertain
import com.metrolist.shared.generated.resources.playlist_create_action
import com.metrolist.shared.generated.resources.sign_in
import com.metrolist.shared.generated.resources.sign_in_to_add_playlists
import com.metrolist.shared.model.sortedForPlaylistPicker
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.PlaylistPickerOrderControls
import com.metrolist.shared.ui.components.PopupVisibility
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.MdSpacing
import com.metrolist.shared.ui.utils.DragScrollableColumn
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.stringResource

@Composable
fun AddToPlaylistDialog() {
    val songs = PlayerState.showAddToPlaylistSongs
    if (songs.isEmpty()) return
    val playlists = PlayerState.userPlaylists
    val sort = Settings.shared.playlistPickerSort
    val direction = Settings.shared.playlistPickerSortDirection
    val sortedPlaylists =
        remember(playlists, sort, direction) {
            playlists.sortedForPlaylistPicker(
                sort,
                direction,
                name = { it.title },
                addedAt = { it.libraryAddedAt },
                lastUpdated = { it.libraryUpdatedAt },
                songCount = { it.songCount?.toIntOrNull() },
            )
        }
    var addErrorPlaylist by remember(songs) { mutableStateOf<String?>(null) }
    var additionStopped by remember(songs) { mutableStateOf<PlaylistAdditionStopped?>(null) }
    var addInProgress by remember(songs) { mutableStateOf(false) }
    var creating by remember(songs) { mutableStateOf(false) }
    var name by remember(songs) { mutableStateOf("") }
    var createdPlaylistId by remember(songs) { mutableStateOf<String?>(null) }

    LaunchedEffect(songs, AuthState.isSignedIn) {
        PlayerState.fetchUserPlaylists(songs, AuthState.isSignedIn)
    }

    fun dismiss() {
        if (addInProgress) return
        PlayerState.dismissAddToPlaylist()
    }

    fun onAdded(playlistName: String) {
        PlayerState.dismissAddToPlaylist()
        AppState.scope.launch {
            AppState.snackbarHostState.showSnackbar(
                getPluralString(Res.plurals.added_songs_to_playlist, songs.size, songs.size, playlistName),
                duration = SnackbarDuration.Short,
            )
        }
    }

    AlertDialog(
        onDismissRequest = ::dismiss,
        title = { Text(stringResource(Res.string.add_to_playlist)) },
        text = {
            Column {
                PlaylistPickerOrderControls(Modifier.padding(bottom = MdSpacing.xs))
                if (addInProgress && PlayerState.playlistAddTotal > 0) {
                    Text(stringResource(Res.string.playlist_add_progress, PlayerState.playlistAddCompleted, PlayerState.playlistAddTotal))
                }
                additionStopped?.let {
                    Text(stringResource(Res.string.playlist_add_stopped, it.completed, it.total - it.completed))
                    if (it.uncertain) Text(stringResource(Res.string.playlist_add_uncertain))
                }
                addErrorPlaylist?.let {
                    Text(
                        stringResource(
                            Res.string.could_not_add_to_playlist,
                            it,
                            stringResource(Res.string.error_unknown),
                        ),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                when {
                    !AuthState.isSignedIn && !PlayerState.isUserPlaylistsLoading && PlayerState.userPlaylists.isEmpty() -> {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(vertical = MdSpacing.sm),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                        ) {
                            Icon(
                                MetrolistIcons.Outlined.AccountCircle,
                                contentDescription = null,
                                modifier = Modifier.size(40.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            )
                            Text(stringResource(Res.string.sign_in_to_add_playlists), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Button(
                                onClick = {
                                    dismiss()
                                    UiState.showSignIn = true
                                    UiState.showSwitchChannel = false
                                },
                                shapes = ButtonDefaults.shapes(),
                            ) {
                                Text(stringResource(Res.string.sign_in))
                            }
                        }
                    }

                    PlayerState.isUserPlaylistsLoading -> {
                        Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                            ContainedLoadingIndicator()
                        }
                    }

                    PlayerState.userPlaylists.isEmpty() -> {
                        Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                            Text(stringResource(Res.string.no_editable_playlists))
                        }
                    }

                    else -> {
                        Column(verticalArrangement = Arrangement.spacedBy(MdSpacing.xs)) {
                            DragScrollableColumn(
                                modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                                verticalArrangement = Arrangement.spacedBy(MdSpacing.xxs),
                            ) {
                                items(sortedPlaylists, key = { it.id }) { playlist ->
                                    val normalizedId = playlist.id.removePrefix("VL")
                                    val containsSong = normalizedId in PlayerState.userPlaylistMembership
                                    Surface(
                                        onClick = {
                                            addErrorPlaylist = null
                                            additionStopped = null
                                            addInProgress = true
                                            PlayerState.addToPlaylist(playlist.id, songs) { result ->
                                                addInProgress = false
                                                result.fold(
                                                    onSuccess = { onAdded(playlist.title) },
                                                    onFailure = {
                                                        additionStopped = it as? PlaylistAdditionStopped
                                                        addErrorPlaylist = playlist.title
                                                    },
                                                )
                                            }
                                        },
                                        enabled = !containsSong && !addInProgress,
                                        shape = MaterialTheme.shapes.small,
                                        color =
                                            if (containsSong) {
                                                MaterialTheme.colorScheme.secondaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainer
                                            },
                                    ) {
                                        ListItem(
                                            supportingContent =
                                                if (containsSong) {
                                                    { Text(stringResource(Res.string.already_in_playlist_name, playlist.title)) }
                                                } else {
                                                    playlist.author?.let { author -> { Text(author) } }
                                                },
                                            leadingContent =
                                                playlist.thumbnail?.let { thumbnail ->
                                                    {
                                                        AsyncImage(
                                                            url = thumbnail,
                                                            modifier = Modifier.size(40.dp),
                                                        )
                                                    }
                                                },
                                            colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                                        ) { Text(playlist.title) }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !addInProgress, onClick = { creating = true }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.playlist_create_action))
            }
        },
        dismissButton = {
            TextButton(
                onClick = { if (addInProgress) PlayerState.cancelPlaylistAddition() else dismiss() },
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(Res.string.cancel))
            }
        },
    )
    PopupVisibility(visible = creating) {
        PlaylistNameDialog(
            title = stringResource(Res.string.create_playlist_dialog_title),
            confirmActionLabel = stringResource(Res.string.playlist_create_action),
            value = name,
            onValueChange = { if (!addInProgress && createdPlaylistId == null) name = it },
            onDismiss = { if (!addInProgress) creating = false },
        ) {
            if (!addInProgress) {
                addInProgress = true

                fun save(id: String) {
                    PlayerState.addToPlaylist(id, songs) { result ->
                        addInProgress = false
                        result
                            .onSuccess { onAdded(name) }
                            .onFailure {
                                creating = false
                                additionStopped = it as? PlaylistAdditionStopped
                                addErrorPlaylist = name
                            }
                    }
                }
                val existing = createdPlaylistId
                if (existing != null) {
                    save(existing)
                } else {
                    LibraryContentState.createPlaylist(name) { result ->
                        result
                            .onSuccess { id ->
                                createdPlaylistId = id
                                save(id)
                            }.onFailure {
                                addInProgress = false
                                creating = false
                                additionStopped = it as? PlaylistAdditionStopped
                                addErrorPlaylist = name
                            }
                    }
                }
            }
        }
    }
}
