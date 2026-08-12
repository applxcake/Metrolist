package com.metrolist.desktop.spotifyimport

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindow
import androidx.compose.ui.window.rememberDialogState
import com.metrolist.desktop.generated.resources.Res
import com.metrolist.desktop.generated.resources.action_cancel
import com.metrolist.desktop.generated.resources.action_import
import com.metrolist.desktop.generated.resources.library_playlist_name
import com.metrolist.desktop.generated.resources.spotify_import_back
import com.metrolist.desktop.generated.resources.spotify_import_choose_destination
import com.metrolist.desktop.generated.resources.spotify_import_clear_selection
import com.metrolist.desktop.generated.resources.spotify_import_create_new_playlist
import com.metrolist.desktop.generated.resources.spotify_import_destination_description
import com.metrolist.desktop.generated.resources.spotify_import_destination_title
import com.metrolist.desktop.generated.resources.spotify_import_existing_playlists
import com.metrolist.desktop.generated.resources.spotify_import_import_playlists
import com.metrolist.desktop.generated.resources.spotify_import_limit_warning
import com.metrolist.desktop.generated.resources.spotify_import_picker_description
import com.metrolist.desktop.generated.resources.spotify_import_picker_title
import com.metrolist.desktop.generated.resources.spotify_import_playlist_count
import com.metrolist.desktop.generated.resources.spotify_import_playlist_count_plural
import com.metrolist.desktop.generated.resources.spotify_import_playlist_label
import com.metrolist.desktop.generated.resources.spotify_import_playlist_progress
import com.metrolist.desktop.generated.resources.spotify_import_review
import com.metrolist.desktop.generated.resources.spotify_import_review_title
import com.metrolist.desktop.generated.resources.spotify_import_select_all
import com.metrolist.desktop.generated.resources.spotify_import_selected_count
import com.metrolist.desktop.generated.resources.spotify_import_song_count
import com.metrolist.desktop.generated.resources.spotify_import_song_count_plural
import com.metrolist.desktop.generated.resources.spotify_import_songs_progress
import com.metrolist.shared.db.entities.PlaylistEntity
import com.metrolist.shared.spotifyimport.SpotifyImportManager
import com.metrolist.shared.ui.components.images.AsyncImage
import meow.nyx.spotlib.PlaylistMeta
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun SpotifyPlaylistPickerDialog(
    playlists: List<PlaylistMeta>,
    selectedUris: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    onReview: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    DialogWindow(
        onCloseRequest = onDismissRequest,
        title = stringResource(Res.string.spotify_import_picker_title),
        state = rememberDialogState(width = 760.dp, height = 720.dp),
        visible = true,
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        stringResource(Res.string.spotify_import_picker_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        stringResource(Res.string.spotify_import_picker_description),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(Res.string.spotify_import_selected_count, selectedUris.size),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        TextButton(
                            onClick = {
                                onSelectionChange(
                                    if (selectedUris.size ==
                                        playlists.size
                                    ) {
                                        emptySet()
                                    } else {
                                        playlists.mapTo(linkedSetOf()) { it.uri }
                                    },
                                )
                            },
                        ) {
                            Text(
                                stringResource(
                                    if (selectedUris.size ==
                                        playlists.size
                                    ) {
                                        Res.string.spotify_import_clear_selection
                                    } else {
                                        Res.string.spotify_import_select_all
                                    },
                                ),
                            )
                        }
                    }
                }
                HorizontalDivider()
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(playlists, key = PlaylistMeta::uri) { playlist ->
                        val selected = playlist.uri in selectedUris
                        val shape = RoundedCornerShape(14.dp)
                        Surface(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(shape)
                                    .toggleable(
                                        value = selected,
                                        role = Role.Checkbox,
                                        onValueChange = {
                                            onSelectionChange(
                                                if (selected) selectedUris - playlist.uri else selectedUris + playlist.uri,
                                            )
                                        },
                                    ),
                            shape = shape,
                            color =
                                if (selected) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                SpotifyArtwork(playlist.image, playlist.name)
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Text(
                                        playlist.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        listOfNotNull(
                                            playlist.owner?.takeIf(String::isNotBlank),
                                            playlist.trackCount.takeIf { it > 0 }?.let {
                                                stringResource(
                                                    if (it ==
                                                        1
                                                    ) {
                                                        Res.string.spotify_import_song_count
                                                    } else {
                                                        Res.string.spotify_import_song_count_plural
                                                    },
                                                    it,
                                                )
                                            },
                                        ).joinToString(" / ").ifBlank { stringResource(Res.string.spotify_import_playlist_label) },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Checkbox(checked = selected, onCheckedChange = null)
                            }
                        }
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismissRequest) { Text(stringResource(Res.string.action_cancel)) }
                    Spacer(Modifier.width(12.dp))
                    Button(enabled = selectedUris.isNotEmpty(), onClick = onReview) {
                        Text(stringResource(Res.string.spotify_import_review, selectedUris.size))
                    }
                }
            }
        }
    }
}

@Composable
internal fun SpotifyPlaylistPreviewDialog(
    playlists: List<SpotifyImportManager.LoadedPlaylist>,
    selectedUri: String,
    onPlaylistSelected: (String) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    val selectedPlaylist = playlists.firstOrNull { it.uri == selectedUri } ?: playlists.first()
    DialogWindow(
        onCloseRequest = onDismissRequest,
        title = stringResource(Res.string.spotify_import_review_title),
        state = rememberDialogState(width = 980.dp, height = 760.dp),
        visible = true,
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Text(
                        stringResource(Res.string.spotify_import_review_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        stringResource(
                            if (playlists.size ==
                                1
                            ) {
                                Res.string.spotify_import_playlist_count
                            } else {
                                Res.string.spotify_import_playlist_count_plural
                            },
                            playlists.size,
                            playlists.sumOf { it.tracks.size },
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                HorizontalDivider()
                Row(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    LazyColumn(
                        modifier = Modifier.width(290.dp).fillMaxHeight(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(playlists, key = SpotifyImportManager.LoadedPlaylist::uri) { playlist ->
                            val selected = playlist.uri == selectedPlaylist.uri
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .selectable(
                                            selected = selected,
                                            role = Role.RadioButton,
                                            onClick = { onPlaylistSelected(playlist.uri) },
                                        ).padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                SpotifyArtwork(playlist.image, playlist.name, 44)
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        playlist.name,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        stringResource(
                                            if (playlist.tracks.size ==
                                                1
                                            ) {
                                                Res.string.spotify_import_song_count
                                            } else {
                                                Res.string.spotify_import_song_count_plural
                                            },
                                            playlist.tracks.size,
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(modifier = Modifier.fillMaxHeight().width(1.dp))
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            SpotifyArtwork(selectedPlaylist.image, selectedPlaylist.name)
                            Column(Modifier.weight(1f)) {
                                Text(
                                    selectedPlaylist.name,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    stringResource(
                                        if (selectedPlaylist.tracks.size ==
                                            1
                                        ) {
                                            Res.string.spotify_import_song_count
                                        } else {
                                            Res.string.spotify_import_song_count_plural
                                        },
                                        selectedPlaylist.tracks.size,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (selectedPlaylist.reachedTrackLimit) {
                            Text(
                                stringResource(Res.string.spotify_import_limit_warning),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        HorizontalDivider()
                        key(selectedPlaylist.uri) {
                            LazyColumn(
                                modifier = Modifier.fillMaxWidth().weight(1f),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                            ) {
                                itemsIndexed(
                                    items = selectedPlaylist.tracks,
                                    key = { index, _ -> "${selectedPlaylist.uri}:$index" },
                                ) { index, track ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    ) {
                                        Text(
                                            (index + 1).toString(),
                                            modifier = Modifier.width(38.dp),
                                            textAlign = TextAlign.End,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            if (track.artist.isNotBlank()) {
                                                Text(
                                                    track.artist,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    OutlinedButton(onClick = onBack) { Text(stringResource(Res.string.spotify_import_back)) }
                    Spacer(Modifier.width(12.dp))
                    Button(onClick = onContinue) {
                        Text(
                            stringResource(
                                if (playlists.size ==
                                    1
                                ) {
                                    Res.string.spotify_import_choose_destination
                                } else {
                                    Res.string.spotify_import_import_playlists
                                },
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SpotifyDestinationDialog(
    playlistName: String,
    existingPlaylists: List<PlaylistEntity>,
    selectedPlaylist: PlaylistEntity?,
    onNameChange: (String) -> Unit,
    onPlaylistSelected: (PlaylistEntity?) -> Unit,
    onImport: () -> Unit,
    onBack: () -> Unit,
    onDismissRequest: () -> Unit,
) {
    DialogWindow(
        onCloseRequest = onDismissRequest,
        title = stringResource(Res.string.spotify_import_destination_title),
        state = rememberDialogState(width = 620.dp, height = 680.dp),
        visible = true,
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        stringResource(Res.string.spotify_import_destination_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        stringResource(Res.string.spotify_import_destination_description),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .selectable(
                                    selected = selectedPlaylist == null,
                                    role = Role.RadioButton,
                                    onClick = { onPlaylistSelected(null) },
                                ).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = selectedPlaylist == null, onClick = null)
                        Text(stringResource(Res.string.spotify_import_create_new_playlist), modifier = Modifier.padding(start = 10.dp))
                    }
                    if (selectedPlaylist == null) {
                        OutlinedTextField(
                            value = playlistName,
                            onValueChange = onNameChange,
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text(stringResource(Res.string.library_playlist_name)) },
                        )
                    }
                    if (existingPlaylists.isNotEmpty()) {
                        Text(
                            stringResource(Res.string.spotify_import_existing_playlists),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    items(existingPlaylists, key = PlaylistEntity::id) { playlist ->
                        val selected = selectedPlaylist?.id == playlist.id
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .selectable(
                                        selected = selected,
                                        role = Role.RadioButton,
                                        onClick = { onPlaylistSelected(playlist) },
                                    ).padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = selected, onClick = null)
                            Text(playlist.name, modifier = Modifier.padding(start = 10.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                HorizontalDivider()
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    OutlinedButton(onClick = onBack) { Text(stringResource(Res.string.spotify_import_back)) }
                    Spacer(Modifier.width(12.dp))
                    Button(enabled = selectedPlaylist != null || playlistName.isNotBlank(), onClick = onImport) {
                        Text(stringResource(Res.string.action_import))
                    }
                }
            }
        }
    }
}

internal data class DesktopSpotifyProgress(
    val status: String,
    val playlistPosition: Int? = null,
    val playlistCount: Int? = null,
    val songPosition: Int? = null,
    val songCount: Int? = null,
)

@Composable
internal fun SpotifyProgressDialog(
    progress: DesktopSpotifyProgress,
    canCancel: Boolean,
    onCancel: () -> Unit,
) {
    Dialog(
        onDismissRequest = { if (canCancel) onCancel() },
        properties = DialogProperties(dismissOnBackPress = canCancel, dismissOnClickOutside = false),
    ) {
        Surface(shape = RoundedCornerShape(24.dp), tonalElevation = 6.dp) {
            Column(
                modifier =
                    Modifier
                        .width(430.dp)
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .padding(28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(progress.status, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                if (progress.playlistCount != null && progress.playlistCount > 1) {
                    Text(
                        stringResource(Res.string.spotify_import_playlist_progress, progress.playlistPosition ?: 0, progress.playlistCount),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val songCount = progress.songCount
                if (songCount != null && songCount > 0) {
                    val current = (progress.songPosition ?: 0).coerceIn(0, songCount)
                    LinearProgressIndicator(
                        progress = { current.toFloat() / songCount },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        stringResource(Res.string.spotify_import_songs_progress, current, songCount),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (canCancel) {
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.align(Alignment.End),
                    ) { Text(stringResource(Res.string.action_cancel)) }
                }
            }
        }
    }
}

@Composable
private fun SpotifyArtwork(
    imageUrl: String?,
    name: String,
    size: Int = 52,
) {
    Surface(
        modifier = Modifier.size(size.dp),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                name
                    .trim()
                    .firstOrNull()
                    ?.uppercase()
                    .orEmpty(),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            if (!imageUrl.isNullOrBlank()) {
                AsyncImage(
                    url = imageUrl,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
