/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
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
import com.metrolist.desktop.state.app.UiState
import com.metrolist.desktop.state.auth.AuthState
import com.metrolist.desktop.state.playback.PlayerState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_to_playlist
import com.metrolist.shared.generated.resources.already_in_playlist_name
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.could_not_add_to_playlist
import com.metrolist.shared.generated.resources.error_unknown
import com.metrolist.shared.generated.resources.no_editable_playlists
import com.metrolist.shared.generated.resources.sign_in
import com.metrolist.shared.generated.resources.sign_in_to_add_playlists
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun AddToPlaylistDialog() {
    val songs = PlayerState.showAddToPlaylistSongs
    if (songs.isEmpty()) return
    var addErrorPlaylist by remember(songs) { mutableStateOf<String?>(null) }
    var addInProgress by remember(songs) { mutableStateOf(false) }

    LaunchedEffect(songs, AuthState.isSignedIn) {
        PlayerState.fetchUserPlaylists(songs, AuthState.isSignedIn)
    }

    fun dismiss() {
        PlayerState.dismissAddToPlaylist()
    }

    AlertDialog(
        onDismissRequest = ::dismiss,
        title = { Text(stringResource(Res.string.add_to_playlist)) },
        text = {
            when {
                !AuthState.isSignedIn && !PlayerState.isUserPlaylistsLoading && PlayerState.userPlaylists.isEmpty() -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            MetrolistIcons.Outlined.AccountCircle,
                            contentDescription = null,
                            modifier = Modifier.size(40.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                        )
                        Text(stringResource(Res.string.sign_in_to_add_playlists), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = {
                            dismiss()
                            UiState.showSignIn = true
                            UiState.showSwitchChannel = false
                        }) {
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
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            items(PlayerState.userPlaylists, key = { it.id }) { playlist ->
                                val normalizedId = playlist.id.removePrefix("VL")
                                val containsSong = normalizedId in PlayerState.userPlaylistMembership
                                Surface(
                                    onClick = {
                                        addErrorPlaylist = null
                                        addInProgress = true
                                        PlayerState.addToPlaylist(playlist.id, songs) { result ->
                                            addInProgress = false
                                            result.fold(
                                                onSuccess = { dismiss() },
                                                onFailure = { addErrorPlaylist = playlist.title },
                                            )
                                        }
                                    },
                                    enabled = !containsSong && !addInProgress,
                                    shape = RoundedCornerShape(12.dp),
                                    color =
                                        if (containsSong) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        },
                                ) {
                                    ListItem(
                                        headlineContent = { Text(playlist.title) },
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
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = ::dismiss) {
                Text(stringResource(Res.string.cancel))
            }
        },
    )
}
