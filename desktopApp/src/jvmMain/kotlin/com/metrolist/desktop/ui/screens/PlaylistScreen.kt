/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import com.metrolist.shared.ui.icons.MetrolistIcons
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.utils.formatDurationSeconds
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.desktop.ui.components.AutoPlaylistThumbnail
import com.metrolist.shared.ui.components.NowPlayingBars
import com.metrolist.desktop.ui.components.PlaylistContextMenu
import com.metrolist.desktop.ui.components.SongContextMenu
import com.metrolist.desktop.ui.components.cursorContextMenu
import com.metrolist.desktop.ui.components.rememberCursorContextMenuState
import com.metrolist.desktop.ui.components.SongMetadataRow
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.api.playlistSuggestions
import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.LoadingScreen
import kotlinx.coroutines.launch

@Composable
fun PlaylistScreen(colorScheme: ColorScheme) {
    if (PlaylistAlbumState.isPlaylistLoading) {
        LoadingScreen()
        return
    }

    val playlistInfo = PlaylistAlbumState.playlistData["header"]?.firstOrNull() as? PlaylistItem
    val songs = PlaylistAlbumState.playlistData.playlistSongs()
    val suggestions = PlaylistAlbumState.playlistData.playlistSuggestions()
    val hiddenCount = (PlaylistAlbumState.playlistTrackCount - songs.size).coerceAtLeast(0)
    var sortMode by remember(playlistInfo?.id) { mutableStateOf(PlaylistSortMode.DATE_ADDED) }
    var reorderMode by remember(playlistInfo?.id) { mutableStateOf(false) }
    var showAddSongDialog by remember(playlistInfo?.id) { mutableStateOf(false) }
    val displayedSongs = remember(songs, sortMode, reorderMode) {
        if (reorderMode) songs else sortMode.apply(songs)
    }

    val listState = HomeState.rememberListState("playlist_${playlistInfo?.id ?: "unknown"}")

    Box(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (maxWidth < 700.dp) {
                PlaylistNarrowLayout(
                    playlistInfo,
                    displayedSongs,
                    suggestions,
                    hiddenCount,
                    reorderMode,
                    sortMode,
                    colorScheme,
                    listState,
                    onSortModeChange = { sortMode = it },
                    onReorderModeChange = {
                        sortMode = PlaylistSortMode.DATE_ADDED
                        reorderMode = it
                    },
                )
            } else {
                PlaylistWideLayout(
                    playlistInfo,
                    displayedSongs,
                    suggestions,
                    hiddenCount,
                    reorderMode,
                    sortMode,
                    colorScheme,
                    listState,
                    onSortModeChange = { sortMode = it },
                    onReorderModeChange = {
                        sortMode = PlaylistSortMode.DATE_ADDED
                        reorderMode = it
                    },
                )
            }
        }
        if (playlistInfo.isUserCreatedPlaylist()) {
            Surface(
                onClick = { showAddSongDialog = true },
                modifier = Modifier.align(Alignment.BottomEnd).padding(24.dp).height(56.dp),
                shape = RoundedCornerShape(28.dp),
                color = colorScheme.primaryContainer,
                shadowElevation = 6.dp,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(MetrolistIcons.Filled.Add, contentDescription = null)
                    Text("Add a song", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        if (showAddSongDialog) AddSongDialog(onDismiss = { showAddSongDialog = false })
    }
}

@Composable
private fun PlaylistWideLayout(
    playlistInfo: PlaylistItem?,
    songs: List<SongItem>,
    suggestions: List<SongItem>,
    hiddenCount: Int,
    reorderMode: Boolean,
    sortMode: PlaylistSortMode,
    colorScheme: ColorScheme,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onSortModeChange: (PlaylistSortMode) -> Unit,
    onReorderModeChange: (Boolean) -> Unit,
) {
    val playlistMenu = rememberCursorContextMenuState()
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize().cursorContextMenu(playlistMenu, openOnSecondaryClick = false),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 1200.dp),
            shape = RoundedCornerShape(18.dp),
            color = colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
            ) {
                // Header with back button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { PlaylistAlbumState.selectedPlaylistId = null }) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
                    }
                }

                Spacer(Modifier.height(24.dp))

                // Main content: playlist art + info on left, song list on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                ) {
                    // Left Panel - Playlist Art and Buttons
                    Column(
                        modifier = Modifier.width(400.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Playlist Artwork
                        Surface(
                            modifier = Modifier.size(350.dp),
                            shape = RoundedCornerShape(12.dp),
                            tonalElevation = 0.dp,
                        ) {
                            val thumbnailUrl =
                                playlistInfo?.thumbnail?.takeIf { it.isNotEmpty() }
                                    ?: PlaylistAlbumState.pendingPlaylistThumbnail ?: ""
                            if (thumbnailUrl.startsWith("auto_playlist_icon_")) {
                                AutoPlaylistThumbnail(
                                    iconIdentifier = thumbnailUrl,
                                    colorScheme = colorScheme,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            } else {
                                AsyncImage(
                                    url = thumbnailUrl,
                                    modifier = Modifier.fillMaxSize(),
                                    shape = RoundedCornerShape(12.dp),
                                )
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        // Playlist Title
                        Text(
                            playlistInfo?.title ?: "Playlist",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.basicMarquee()
                        )

                        Spacer(Modifier.height(8.dp))

                        // Author
                        val author = playlistInfo?.author
                        if (!author.isNullOrBlank()) {
                            Text(
                                author,
                                style = MaterialTheme.typography.bodyLarge,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.basicMarquee()
                            )
                        }

                        playlistInfo?.description?.takeIf { it.isNotBlank() }?.let { description ->
                            Spacer(Modifier.height(8.dp))
                            Text(
                                description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center,
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        // Song count and total duration
                        val totalDuration by remember(songs) {
                            derivedStateOf { songs.sumOf { it.duration ?: 0L } }
                        }
                        val durationText by remember(totalDuration) {
                            derivedStateOf {
                                val hours = totalDuration / 3600
                                val minutes = (totalDuration % 3600) / 60
                                if (hours > 0) {
                                    "${hours}h ${minutes}m"
                                } else {
                                    "${minutes}m"
                                }
                            }
                        }
                        Text(
                            playlistTrackCountText(songs.size, hiddenCount) + " • $durationText",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center,
                        )

                        Spacer(Modifier.height(24.dp))

                        // Buttons
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Play Button - Pill shape with text
                            Surface(
                                onClick = { if (songs.isNotEmpty()) PlayerState.playTrack(songs[0], songs) },
                                color = colorScheme.primary,
                                shape = RoundedCornerShape(28.dp),
                                modifier = Modifier.height(56.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 24.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = MetrolistIcons.Rounded.PlayArrow,
                                        contentDescription = "Play",
                                        tint = colorScheme.onPrimary,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Text(
                                        "Play",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onPrimary,
                                    )
                                }
                            }

                            // Shuffle Button - Pill shape with text
                            Surface(
                                onClick = {
                                    if (songs.isNotEmpty()) {
                                        val shuffled = songs.shuffled()
                                        PlayerState.playTrack(shuffled[0], shuffled)
                                    }
                                },
                                color = colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(28.dp),
                                modifier = Modifier.height(56.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 24.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = MetrolistIcons.Default.Shuffle,
                                        contentDescription = "Shuffle",
                                        tint = colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Text(
                                        "Shuffle",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colorScheme.onSecondaryContainer,
                                    )
                                }
                            }

                            // Menu Button
                            Surface(
                                onClick = playlistMenu::open,
                                shape = CircleShape,
                                color = colorScheme.surfaceVariant,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = MetrolistIcons.Default.MoreVert,
                                        contentDescription = "Menu",
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Right Panel - Track List
                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        PlaylistControls(
                            sortMode = sortMode,
                            reorderMode = reorderMode,
                            canReorder = playlistInfo.isUserCreatedPlaylist(),
                            onSortModeChange = onSortModeChange,
                            onReorderModeChange = onReorderModeChange,
                        )
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            contentPadding = PaddingValues(bottom = 88.dp),
                        ) {
                            itemsIndexed(songs, key = { index, song -> song.playlistSetVideoId ?: "${song.id}_$index" }) { index, song ->
                                PlaylistTrackRow(
                                    index = index,
                                    song = song,
                                    songs = songs,
                                    reorderMode = reorderMode,
                                    colorScheme = colorScheme,
                                    isCompact = false,
                                )
                            }
                            if (suggestions.isNotEmpty()) {
                                item(key = "suggestions_title") {
                                    Text(
                                        text = "Suggestions",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
                                    )
                                }
                                itemsIndexed(
                                    suggestions,
                                    key = { index, song -> "suggestion_${song.id}_$index" },
                                ) { index, song ->
                                    PlaylistTrackRow(
                                        index = index,
                                        song = song,
                                        songs = suggestions,
                                        reorderMode = false,
                                        playlistOperationsEnabled = false,
                                        colorScheme = colorScheme,
                                        isCompact = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Playlist Menu Panel
        playlistInfo?.let { playlist ->
            PlaylistContextMenu(
                playlist = playlist,
                songs = songs,
                expanded = playlistMenu.expanded,
                offset = playlistMenu.offset,
                onDismiss = playlistMenu::dismiss,
                onRename = if (playlist.isUserCreatedPlaylist()) ({ showRenameDialog = true }) else null,
                onDelete = if (playlist.isUserCreatedPlaylist()) ({ showDeleteDialog = true }) else null,
            )
            PlaylistManagementDialogs(
                playlist = playlist,
                showRename = showRenameDialog,
                showDelete = showDeleteDialog,
                onDismissRename = { showRenameDialog = false },
                onDismissDelete = { showDeleteDialog = false },
            )
        }
    }
}

@Composable
private fun PlaylistNarrowLayout(
    playlistInfo: PlaylistItem?,
    songs: List<SongItem>,
    suggestions: List<SongItem>,
    hiddenCount: Int,
    reorderMode: Boolean,
    sortMode: PlaylistSortMode,
    colorScheme: ColorScheme,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onSortModeChange: (PlaylistSortMode) -> Unit,
    onReorderModeChange: (Boolean) -> Unit,
) {
    val playlistMenu = rememberCursorContextMenuState()
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Box(Modifier.cursorContextMenu(playlistMenu, openOnSecondaryClick = false)) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        ) {
            item(key = "compact_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { PlaylistAlbumState.selectedPlaylistId = null }) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
                    }

                    // Three dot menu button for compact layout
                    IconButton(onClick = playlistMenu::open) {
                        Icon(MetrolistIcons.Default.MoreVert, "Menu", tint = colorScheme.onSurface)
                    }
                }
                Spacer(Modifier.height(16.dp))

                Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), verticalAlignment = Alignment.Bottom) {
                    Surface(
                        modifier = Modifier.size(160.dp).shadow(16.dp, RoundedCornerShape(8.dp)),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        val thumbnailUrl =
                            playlistInfo?.thumbnail?.takeIf { it.isNotEmpty() }
                                ?: PlaylistAlbumState.pendingPlaylistThumbnail ?: ""
                        if (thumbnailUrl.startsWith("auto_playlist_icon_")) {
                            AutoPlaylistThumbnail(
                                iconIdentifier = thumbnailUrl,
                                colorScheme = colorScheme,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            AsyncImage(
                                url = thumbnailUrl,
                                modifier = Modifier.fillMaxSize(),
                                shape = RoundedCornerShape(8.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(20.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            playlistInfo?.title ?: "Playlist",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.basicMarquee()
                        )
                        Spacer(Modifier.height(4.dp))

                        val author = playlistInfo?.author
                        if (!author.isNullOrBlank()) {
                            Text(
                                author,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.basicMarquee()
                            )
                        }
                        Text(
                            playlistTrackCountText(songs.size, hiddenCount),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        playlistInfo?.description?.takeIf { it.isNotBlank() }?.let { description ->
                            Spacer(Modifier.height(4.dp))
                            Text(
                                description,
                                style = MaterialTheme.typography.bodySmall,
                                color = colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(16.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = { if (songs.isNotEmpty()) PlayerState.playTrack(songs[0], songs) },
                                color = colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(MetrolistIcons.Filled.PlayArrow, "Play", tint = colorScheme.onPrimary)
                                }
                            }
                            Surface(
                                onClick = {
                                    val shuffled = songs.shuffled()
                                    if (shuffled.isNotEmpty()) PlayerState.playTrack(shuffled.first(), shuffled)
                                },
                                color = colorScheme.secondaryContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(MetrolistIcons.Default.Shuffle, "Shuffle", tint = colorScheme.onSecondaryContainer)
                                }
                            }
                        }
                    }
                }
            }
            item(key = "playlist_controls") {
                PlaylistControls(
                    sortMode = sortMode,
                    reorderMode = reorderMode,
                    canReorder = playlistInfo.isUserCreatedPlaylist(),
                    onSortModeChange = onSortModeChange,
                    onReorderModeChange = onReorderModeChange,
                )
            }
            itemsIndexed(songs, key = { index, song -> song.playlistSetVideoId ?: "${song.id}_$index" }) { index, song ->
                PlaylistTrackRow(
                    index = index,
                    song = song,
                    songs = songs,
                    reorderMode = reorderMode,
                    colorScheme = colorScheme,
                    isCompact = true,
                )
            }
            if (suggestions.isNotEmpty()) {
                item(key = "suggestions_title") {
                    Text(
                        text = "Suggestions",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
                    )
                }
                itemsIndexed(
                    suggestions,
                    key = { index, song -> "suggestion_${song.id}_$index" },
                ) { index, song ->
                    PlaylistTrackRow(
                        index = index,
                        song = song,
                        songs = suggestions,
                        reorderMode = false,
                        playlistOperationsEnabled = false,
                        colorScheme = colorScheme,
                        isCompact = true,
                    )
                }
            }
        }

        // Playlist Menu Panel for compact layout
        playlistInfo?.let { playlist ->
            PlaylistContextMenu(
                playlist = playlist,
                songs = songs,
                expanded = playlistMenu.expanded,
                offset = playlistMenu.offset,
                onDismiss = playlistMenu::dismiss,
                onRename = if (playlist.isUserCreatedPlaylist()) ({ showRenameDialog = true }) else null,
                onDelete = if (playlist.isUserCreatedPlaylist()) ({ showDeleteDialog = true }) else null,
            )
            PlaylistManagementDialogs(
                playlist = playlist,
                showRename = showRenameDialog,
                showDelete = showDeleteDialog,
                onDismissRename = { showRenameDialog = false },
                onDismissDelete = { showDeleteDialog = false },
            )
        }
    }
}

@Composable
private fun PlaylistManagementDialogs(
    playlist: PlaylistItem,
    showRename: Boolean,
    showDelete: Boolean,
    onDismissRename: () -> Unit,
    onDismissDelete: () -> Unit,
) {
    var name by remember(playlist.id, playlist.title, showRename) { mutableStateOf(playlist.title) }
    var description by remember(playlist.id, playlist.description, showRename) { mutableStateOf(playlist.description.orEmpty()) }
    var editError by remember(playlist.id, showRename) { mutableStateOf<String?>(null) }
    var isSubmitting by remember(playlist.id, showRename) { mutableStateOf(false) }
    if (showRename) {
        AlertDialog(
            onDismissRequest = { if (!isSubmitting) onDismissRename() },
            title = { Text("Edit playlist") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            editError = null
                        },
                        label = { Text("Playlist name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = {
                            description = it
                            editError = null
                        },
                        label = { Text("Description") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    editError?.let { error ->
                        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    enabled = name.isNotBlank() && !isSubmitting,
                    onClick = {
                        isSubmitting = true
                        editError = null
                        PlaylistAlbumState.updateSelectedPlaylist(name, description) { result ->
                            isSubmitting = false
                            result.onSuccess { onDismissRename() }
                            result.onFailure { editError = it.message ?: "Playlist update failed" }
                        }
                    },
                ) { Text(if (isSubmitting) "Saving..." else "Save") }
            },
            dismissButton = {
                TextButton(onClick = onDismissRename, enabled = !isSubmitting) { Text("Cancel") }
            },
        )
    }
    if (showDelete) {
        AlertDialog(
            onDismissRequest = onDismissDelete,
            title = { Text("Delete playlist?") },
            text = { Text("This removes ${playlist.title} from YouTube Music.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        PlaylistAlbumState.deleteSelectedPlaylist {}
                        onDismissDelete()
                    },
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = onDismissDelete) { Text("Cancel") } },
        )
    }
}

@Composable
private fun PlaylistTrackRow(
    index: Int,
    song: SongItem,
    songs: List<SongItem>,
    reorderMode: Boolean,
    colorScheme: ColorScheme,
    isCompact: Boolean,
    playlistOperationsEnabled: Boolean = true,
) {
    val contextMenu = rememberCursorContextMenuState()

    val isCurrentTrack by remember(song.id) {
        derivedStateOf { PlayerState.currentTrack?.id == song.id }
    }

    Box(Modifier.cursorContextMenu(contextMenu)) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(if (isCompact) 64.dp else 56.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { PlayerState.playTrack(song, songs) }
                    .padding(horizontal = if (isCompact) 12.dp else 16.dp, vertical = if (isCompact) 8.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Album art thumbnail with playing overlay
            Box(
                modifier = Modifier.size(if (isCompact) 44.dp else 40.dp),
            ) {
                AsyncImage(
                    url = song.thumbnail ?: "",
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
                    shape = RoundedCornerShape(8.dp),
                )
                if (isCurrentTrack) {
                    Box(
                        modifier = Modifier.fillMaxSize()
                            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        NowPlayingBars(PlayerState.isPlaying, Color.White)
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            // Song info
            Column(Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isCurrentTrack) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isCurrentTrack) colorScheme.primary else colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.basicMarquee()
                )
                Spacer(Modifier.height(2.dp))
                SongMetadataRow(song, colorScheme)
            }

            if (reorderMode) {
                IconButton(onClick = contextMenu::open) {
                    Icon(MetrolistIcons.Outlined.DragHandle, "Reorder", tint = colorScheme.onSurfaceVariant)
                }
            } else {
                IconButton(
                    onClick = contextMenu::open,
                    modifier = Modifier.size(if (isCompact) 40.dp else 32.dp),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Default.MoreVert,
                        contentDescription = "Menu",
                        tint = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(if (isCompact) 20.dp else 18.dp),
                    )
                }
            }
        }
        val editable =
            playlistOperationsEnabled &&
                (PlaylistAlbumState.playlistData["header"]?.firstOrNull() as? PlaylistItem).isUserCreatedPlaylist()
        SongContextMenu(
            song = song,
            expanded = contextMenu.expanded,
            offset = contextMenu.offset,
            onDismiss = contextMenu::dismiss,
            onRemoveFromPlaylist = if (editable && song.playlistSetVideoId != null) ({ PlaylistAlbumState.removeSong(song) }) else null,
            onMoveUp = if (editable && reorderMode && song.playlistSetVideoId != null && index > 0) ({ PlaylistAlbumState.moveSong(song, -1) }) else null,
            onMoveDown = if (editable && reorderMode && song.playlistSetVideoId != null && index < songs.lastIndex) ({ PlaylistAlbumState.moveSong(song, 1) }) else null,
        )
    }
}

@Composable
private fun PlaylistControls(
    sortMode: PlaylistSortMode,
    reorderMode: Boolean,
    canReorder: Boolean,
    onSortModeChange: (PlaylistSortMode) -> Unit,
    onReorderModeChange: (Boolean) -> Unit,
) {
    var sortExpanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Surface(
                onClick = { if (!reorderMode) sortExpanded = true },
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
            ) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(sortMode.label)
                    Spacer(Modifier.width(6.dp))
                    Icon(MetrolistIcons.Outlined.KeyboardArrowDown, "Sort options", modifier = Modifier.size(18.dp))
                }
            }
            DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                PlaylistSortMode.entries.forEach { mode ->
                    DropdownMenuItem(
                        text = { Text(mode.label) },
                        onClick = {
                            onSortModeChange(mode)
                            sortExpanded = false
                        },
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        if (canReorder) {
            Surface(
                onClick = { onReorderModeChange(!reorderMode) },
                shape = RoundedCornerShape(20.dp),
                color = if (reorderMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(
                    "Reorder",
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    color = if (reorderMode) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
    }
}

@Composable
private fun AddSongDialog(onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a song") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text("Search songs") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    Button(
                        enabled = query.isNotBlank() && !isSearching,
                        onClick = {
                            scope.launch {
                                isSearching = true
                                error = null
                                runCatching {
                                    GlobalYouTubeRepository.instance.searchFiltered(query.trim(), SearchFilter.SONG)
                                        .items.filterIsInstance<SongItem>()
                                }.onSuccess { results = it }
                                    .onFailure { error = it.message ?: "Search failed" }
                                isSearching = false
                            }
                        },
                    ) { Text(if (isSearching) "Searching..." else "Search") }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                LazyColumn(modifier = Modifier.fillMaxWidth().height(360.dp)) {
                    itemsIndexed(results, key = { index, song -> "add_${song.id}_$index" }) { _, song ->
                        Row(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable {
                                PlaylistAlbumState.addSong(song) { result ->
                                    result.onSuccess { onDismiss() }
                                    result.onFailure { error = it.message ?: "Add song failed" }
                                }
                            }.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(song.thumbnail.orEmpty(), Modifier.size(44.dp), shape = RoundedCornerShape(8.dp))
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                SongMetadataRow(song, MaterialTheme.colorScheme)
                            }
                            Icon(MetrolistIcons.Filled.Add, "Add")
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}

private enum class PlaylistSortMode(val label: String) {
    DATE_ADDED("Date added"),
    DATE_ADDED_REVERSED("Date added reversed"),
    NAME("Alphabetical"),
    NAME_REVERSED("Alphabetical reversed");

    fun apply(songs: List<SongItem>): List<SongItem> = when (this) {
        DATE_ADDED -> songs
        DATE_ADDED_REVERSED -> songs.asReversed()
        NAME -> songs.sortedBy { it.title.lowercase() }
        NAME_REVERSED -> songs.sortedByDescending { it.title.lowercase() }
    }
}

private fun playlistTrackCountText(visibleCount: Int, hiddenCount: Int): String =
    if (hiddenCount > 0) "$visibleCount tracks ($hiddenCount hidden)" else "$visibleCount tracks"

private fun PlaylistItem?.isUserCreatedPlaylist(): Boolean =
    this?.isEditable == true &&
        id !in setOf("liked", "downloaded", "LP_LIKED", "LP_DOWNLOADED")
