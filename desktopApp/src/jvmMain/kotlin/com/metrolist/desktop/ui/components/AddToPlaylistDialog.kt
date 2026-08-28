/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.foundation.clickable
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.AuthState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_to_playlist
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.sign_in
import com.metrolist.shared.generated.resources.sign_in_to_add_playlists
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun AddToPlaylistDialog() {
    val song = PlayerState.showAddToPlaylistSong ?: return

    // Always fetch playlists when dialog opens
    LaunchedEffect(PlayerState.showAddToPlaylistSong) {
        if (PlayerState.showAddToPlaylistSong != null) {
            PlayerState.fetchUserPlaylists()
        }
    }

    var addResult by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = {
            PlayerState.showAddToPlaylistSong = null
            addResult = null
        },
        title = { Text(stringResource(Res.string.add_to_playlist)) },
        text = {
            when {
                !AuthState.isSignedIn -> {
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
                            PlayerState.showAddToPlaylistSong = null
                            UiState.showSignIn = true
                            UiState.showSwitchChannel = false
                        }) {
                            Text(stringResource(Res.string.sign_in))
                        }
                    }
                }

                PlayerState.userPlaylists.isEmpty() -> {
                    Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                        ContainedLoadingIndicator()
                    }
                }

                addResult != null -> {
                    Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) {
                        Text(addResult ?: "", color = MaterialTheme.colorScheme.primary)
                    }
                }

                else -> {
                    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp)) {
                        items(PlayerState.userPlaylists) { playlist ->
                            ListItem(
                                headlineContent = { Text(playlist.title) },
                                supportingContent = playlist.author?.let { { Text(it) } },
                                leadingContent = {
                                    if (playlist.thumbnail != null) {
                                        AsyncImage(
                                            url = playlist.thumbnail ?: "",
                                            modifier = Modifier.size(40.dp),
                                        )
                                    }
                                },
                                modifier =
                                    Modifier.clickable {
                                        PlayerState.addToPlaylist(playlist.id, song)
                                        addResult = "Added to \"${playlist.title}\"!"
                                        // Optionally update playlist state here
                                    },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = {
                PlayerState.showAddToPlaylistSong = null
                addResult = null
            }) {
                Text(stringResource(Res.string.cancel))
            }
        },
    )
}
