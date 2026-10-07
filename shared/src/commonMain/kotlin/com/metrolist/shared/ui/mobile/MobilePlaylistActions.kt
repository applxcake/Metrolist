@file:Suppress("FunctionName")

package com.metrolist.shared.ui.mobile

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.preserveKnownPlaylistEditability
import com.metrolist.shared.db.syncRemotePlaylists
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_anyway
import com.metrolist.shared.generated.resources.add_to_playlist
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.create_playlist
import com.metrolist.shared.generated.resources.duplicates
import com.metrolist.shared.generated.resources.playlist_name
import com.metrolist.shared.generated.resources.playlist_update_failed
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.song_already_in_named_playlist
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.ComponentShapes
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MobilePlaylistActions(
    workflow: MobilePlaylistWorkflow,
    database: MusicDatabase,
) {
    if (workflow.song == null && !workflow.creating && workflow.duplicate == null) return
    val userPlaylists by database.dao().allPlaylists().collectAsState(emptyList())
    val editablePlaylists =
        remember(userPlaylists) {
            userPlaylists.filter {
                it.isEditable && it.id != "LP_LIKED" && it.id != "LP_DOWNLOADED" &&
                    it.id != "LP_WEEKLY_MOST" && it.id != "LP_MONTHLY_MOST"
            }
        }
    LaunchedEffect(workflow.song != null) {
        if (workflow.song != null && GlobalYouTubeRepository.instance.canManagePlaylists()) {
            try {
                val result = GlobalYouTubeRepository.instance.getUserPlaylistsResult()
                val playlists =
                    database
                        .preserveKnownPlaylistEditability(result.items, result.unresolvedPlaylistEditabilityIds)
                        .filterIsInstance<PlaylistItem>()
                database.syncRemotePlaylists(playlists)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                // Saved playlists remain available when refreshing the remote list fails.
            }
        }
    }
    workflow.song?.let { _ ->
        ModalBottomSheet(
            onDismissRequest = { workflow.dismissSong() },
            sheetState =
                rememberBottomSheetState(
                    initialValue = SheetValue.Hidden,
                    confirmValueChange = { !workflow.busy || it != SheetValue.Hidden },
                ),
            shape = ComponentShapes.BottomSheetShape,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(Res.string.add_to_playlist),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    TextButton(
                        onClick = { workflow.dismissSong() },
                        enabled = !workflow.busy,
                    ) {
                        Text(stringResource(Res.string.cancel))
                    }
                }
                if (workflow.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (workflow.failed) {
                    Text(
                        stringResource(Res.string.playlist_update_failed),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(16.dp),
                    )
                }

                ListItem(
                    headlineContent = { Text(stringResource(Res.string.create_playlist)) },
                    leadingContent = {
                        Icon(
                            MetrolistIcons.AutoMirrored.Outlined.PlaylistAdd,
                            contentDescription = null,
                        )
                    },
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !workflow.busy) {
                                workflow.showCreate()
                            },
                )

                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 400.dp),
                ) {
                    itemsIndexed(editablePlaylists) { _, playlist ->
                        ListItem(
                            headlineContent = { Text(playlist.name) },
                            leadingContent = {
                                Icon(
                                    MetrolistIcons.AutoMirrored.Outlined.QueueMusic,
                                    contentDescription = null,
                                )
                            },
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !workflow.busy) {
                                        workflow.addTo(playlist)
                                    },
                        )
                    }
                }
            }
        }
    }

    workflow.duplicate?.let { playlist ->
        workflow.song?.let { song ->
            AlertDialog(
                onDismissRequest = { workflow.dismissDuplicate() },
                title = { Text(stringResource(Res.string.duplicates)) },
                text = { Text(stringResource(Res.string.song_already_in_named_playlist, song.title, playlist.name)) },
                confirmButton = {
                    TextButton(
                        enabled = !workflow.busy,
                        onClick = {
                            workflow.dismissDuplicate()
                            workflow.addTo(playlist, allowDuplicate = true)
                        },
                    ) { Text(stringResource(Res.string.add_anyway)) }
                },
                dismissButton = {
                    TextButton(onClick = { workflow.dismissDuplicate() }) { Text(stringResource(Res.string.cancel)) }
                },
            )
        }
    }

    if (workflow.creating) {
        AlertDialog(
            onDismissRequest = {
                workflow.dismissCreate()
            },
            title = { Text(stringResource(Res.string.create_playlist)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = workflow.name,
                        onValueChange = { workflow.name = it },
                        label = { Text(stringResource(Res.string.playlist_name)) },
                        singleLine = true,
                        enabled = !workflow.busy,
                    )
                    if (workflow.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (workflow.failed) {
                        Text(stringResource(Res.string.playlist_update_failed), color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = workflow.name.isNotBlank() && !workflow.busy,
                    onClick = {
                        workflow.createPlaylist()
                    },
                ) {
                    Text(stringResource(Res.string.save))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        workflow.dismissCreate()
                    },
                    enabled = !workflow.busy,
                ) {
                    Text(stringResource(Res.string.cancel))
                }
            },
        )
    }
}
