package com.metrolist.android.spotifyimport

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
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
import com.metrolist.android.R
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.shared.spotifyimport.SpotifyImportManager
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import meow.nyx.spotlib.PlaylistMeta

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpotifyPlaylistPickerSheet(
    playlists: List<PlaylistMeta>,
    selectedUris: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    onReview: () -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalResources.current
    val allSelected = playlists.isNotEmpty() && selectedUris.size == playlists.size
    AdaptiveModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    stringResource(R.string.spotify_import_picker_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    stringResource(R.string.spotify_choose_playlists_supporting),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        resources.getQuantityString(
                            R.plurals.spotify_selected_playlist_count,
                            selectedUris.size,
                            selectedUris.size,
                        ),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    TextButton(
                        onClick = {
                            onSelectionChange(
                                if (allSelected) emptySet() else playlists.mapTo(linkedSetOf(), PlaylistMeta::uri),
                            )
                        },
                    ) {
                        Text(stringResource(if (allSelected) R.string.clear else R.string.select_all))
                    }
                }
            }
            HorizontalDivider()
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(playlists, key = PlaylistMeta::uri) { playlist ->
                    val selected = playlist.uri in selectedUris
                    val rowShape = MaterialTheme.shapes.large
                    Surface(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .toggleable(
                                    value = selected,
                                    role = Role.Checkbox,
                                ) {
                                    onSelectionChange(
                                        if (selected) selectedUris - playlist.uri else selectedUris + playlist.uri,
                                    )
                                },
                        shape = rowShape,
                        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SpotifyPlaylistArtwork(playlist)
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    playlist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val details =
                                    listOfNotNull(
                                        playlist.trackCount.takeIf { it > 0 }?.let {
                                            resources.getQuantityString(R.plurals.spotify_playlist_track_count, it, it)
                                        },
                                        playlist.owner?.takeIf(String::isNotBlank),
                                        playlist.folderPath.takeIf(List<String>::isNotEmpty)?.joinToString(" / "),
                                    ).joinToString(" / ")
                                if (details.isNotBlank()) {
                                    Text(
                                        details,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Checkbox(checked = selected, onCheckedChange = null)
                        }
                    }
                }
            }
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(android.R.string.cancel))
                }
                Spacer(Modifier.weight(1f))
                Button(onClick = onReview, enabled = selectedUris.isNotEmpty()) {
                    Text(resources.getString(R.string.spotify_import_review, selectedUris.size))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpotifyPlaylistPreviewSheet(
    playlists: List<SpotifyImportManager.LoadedPlaylist>,
    selectedPlaylistUri: String?,
    onPlaylistSelected: (String) -> Unit,
    onBack: () -> Unit,
    onContinue: () -> Unit,
) {
    val resources = LocalResources.current
    val selectedPlaylist = playlists.firstOrNull { it.uri == selectedPlaylistUri } ?: playlists.first()
    val totalTracks = playlists.sumOf { it.tracks.size }
    AdaptiveModalBottomSheet(
        onDismissRequest = onBack,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        Column(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    stringResource(R.string.spotify_import_review_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    resources.getString(
                        R.string.spotify_preview_summary,
                        resources.getQuantityString(R.plurals.spotify_playlist_count, playlists.size, playlists.size),
                        resources.getQuantityString(R.plurals.spotify_playlist_track_count, totalTracks, totalTracks),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (playlists.size > 1) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(playlists, key = SpotifyImportManager.LoadedPlaylist::uri) { playlist ->
                        FilterChip(
                            selected = playlist.uri == selectedPlaylist.uri,
                            onClick = { onPlaylistSelected(playlist.uri) },
                            label = {
                                Text(
                                    playlist.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                        )
                    }
                }
            }
            key(selectedPlaylist.uri) {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    if (playlists.any { it.reachedTrackLimit }) {
                        item(key = "track-limit-warning") {
                            Text(
                                stringResource(R.string.spotify_track_limit_warning),
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    item(key = "playlist-summary") {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            SpotifyPlaylistArtwork(selectedPlaylist.image)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    selectedPlaylist.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    resources.getQuantityString(
                                        R.plurals.spotify_playlist_track_count,
                                        selectedPlaylist.tracks.size,
                                        selectedPlaylist.tracks.size,
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    item(key = "playlist-divider") { HorizontalDivider() }
                    itemsIndexed(
                        items = selectedPlaylist.tracks,
                        key = { index, _ -> "${selectedPlaylist.uri}:$index" },
                    ) { index, track ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .padding(horizontal = 20.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                (index + 1).toString(),
                                modifier = Modifier.width(32.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    track.title,
                                    style = MaterialTheme.typography.bodyLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (track.artist.isNotBlank()) {
                                    Text(
                                        track.artist,
                                        style = MaterialTheme.typography.bodyMedium,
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
            HorizontalDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(onClick = onBack) {
                    Text(stringResource(R.string.back))
                }
                Spacer(Modifier.weight(1f))
                Button(onClick = onContinue) {
                    Text(stringResource(R.string.continue_action))
                }
            }
        }
    }
}

internal data class SpotifyImportProgress(
    val status: String,
    val playlistPosition: Int? = null,
    val playlistCount: Int? = null,
    val trackPosition: Int? = null,
    val trackCount: Int? = null,
)

@Composable
internal fun SpotifyImportProgressHost(
    progress: State<SpotifyImportProgress?>,
    canCancel: Boolean,
    onCancel: () -> Unit,
) {
    progress.value?.let {
        SpotifyImportProgressDialog(
            progress = it,
            canCancel = canCancel,
            onCancel = onCancel,
        )
    }
}

@Composable
internal fun SpotifyImportProgressDialog(
    progress: SpotifyImportProgress,
    canCancel: Boolean,
    onCancel: () -> Unit,
) {
    val resources = LocalResources.current
    val determinate = progress.trackPosition != null && progress.trackCount != null && progress.trackCount > 0
    Dialog(
        onDismissRequest = { if (canCancel) onCancel() },
        properties =
            DialogProperties(
                dismissOnBackPress = canCancel,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
            ),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp).widthIn(max = 420.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .semantics { liveRegion = LiveRegionMode.Polite }
                        .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    progress.status,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                if (progress.playlistPosition != null && progress.playlistCount != null && progress.playlistCount > 1) {
                    Text(
                        resources.getString(
                            R.string.spotify_import_playlist_progress,
                            progress.playlistPosition,
                            progress.playlistCount,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (determinate) {
                    LinearProgressIndicator(
                        progress = {
                            (progress.trackPosition.toFloat() / progress.trackCount).coerceIn(0f, 1f)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        resources.getString(
                            R.string.spotify_import_songs_progress,
                            progress.trackPosition,
                            progress.trackCount,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.End,
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (canCancel) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(onClick = onCancel) {
                            Text(stringResource(android.R.string.cancel))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SpotifyPlaylistArtwork(playlist: PlaylistMeta) {
    SpotifyPlaylistArtwork(playlist.image)
}

@Composable
private fun SpotifyPlaylistArtwork(imageUrl: String?) {
    Box(
        modifier =
            Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            MetrolistIcons.Outlined.LibraryMusic,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                url = imageUrl,
                modifier = Modifier.fillMaxSize(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
            )
        }
    }
}
