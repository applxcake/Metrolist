/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.ui.components.AutoPlaylistThumbnail
import com.metrolist.desktop.ui.components.PlaylistContextMenu
import com.metrolist.desktop.ui.components.SongContextMenu
import com.metrolist.desktop.ui.components.SongMetadataRow
import com.metrolist.desktop.ui.components.cursorContextMenu
import com.metrolist.desktop.ui.components.rememberCursorContextMenuState
import com.metrolist.desktop.ui.components.songThumbSize
import com.metrolist.desktop.utils.DownloadManager
import com.metrolist.shared.api.playlistSongs
import com.metrolist.shared.api.playlistSuggestions
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PlaylistSongSort
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.playlistOccurrenceKey
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.model.sortedForPlaylist
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.NowPlayingBars
import com.metrolist.shared.ui.components.PlaylistOrderControls
import com.metrolist.shared.ui.components.PlaylistOrderControlsText
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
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
    var sortMode by remember(playlistInfo?.id) { mutableStateOf(PlaylistSongSort.DATE_ADDED) }
    var sortDirection by remember(playlistInfo?.id) { mutableStateOf(SortDirection.ASCENDING) }
    var reorderMode by remember(playlistInfo?.id) { mutableStateOf(false) }
    var showAddSongDialog by remember(playlistInfo?.id) { mutableStateOf(false) }
    var selectionMode by remember(playlistInfo?.id) { mutableStateOf(false) }
    var selectedKeys by remember(playlistInfo?.id) { mutableStateOf(emptySet<String>()) }
    val displayedSongs =
        remember(songs, sortMode, sortDirection, reorderMode) {
            if (reorderMode) songs else songs.sortedForPlaylist(sortMode, sortDirection)
        }

    fun occurrenceKey(song: SongItem): String = song.playlistOccurrenceKey(songs.indexOfFirst { it === song }.coerceAtLeast(0))
    val selectedSongs = displayedSongs.filter { occurrenceKey(it) in selectedKeys }

    val listState = HomeState.rememberListState("playlist_${playlistInfo?.id ?: "unknown"}")

    Box(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (maxWidth < 960.dp || maxHeight < 700.dp) {
                PlaylistNarrowLayout(
                    playlistInfo,
                    displayedSongs,
                    suggestions,
                    reorderMode,
                    sortMode,
                    sortDirection,
                    selectionMode,
                    selectedKeys,
                    ::occurrenceKey,
                    { key -> selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key },
                    colorScheme,
                    listState,
                    onSortModeChange = { sortMode = it },
                    onSortDirectionChange = { sortDirection = it },
                    onBeginSelection = {
                        reorderMode = false
                        selectionMode = true
                        selectedKeys = emptySet()
                    },
                    onReorderModeChange = {
                        if (it) {
                            sortMode = PlaylistSongSort.DATE_ADDED
                            sortDirection = SortDirection.ASCENDING
                        }
                        selectionMode = false
                        selectedKeys = emptySet()
                        reorderMode = it
                    },
                )
            } else {
                PlaylistWideLayout(
                    playlistInfo,
                    displayedSongs,
                    suggestions,
                    reorderMode,
                    sortMode,
                    sortDirection,
                    selectionMode,
                    selectedKeys,
                    ::occurrenceKey,
                    { key -> selectedKeys = if (key in selectedKeys) selectedKeys - key else selectedKeys + key },
                    colorScheme,
                    listState,
                    onSortModeChange = { sortMode = it },
                    onSortDirectionChange = { sortDirection = it },
                    onBeginSelection = {
                        reorderMode = false
                        selectionMode = true
                        selectedKeys = emptySet()
                    },
                    onReorderModeChange = {
                        if (it) {
                            sortMode = PlaylistSongSort.DATE_ADDED
                            sortDirection = SortDirection.ASCENDING
                        }
                        selectionMode = false
                        selectedKeys = emptySet()
                        reorderMode = it
                    },
                )
            }
        }
        if (selectionMode) {
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(24.dp)) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = colorScheme.surfaceContainerHighest,
                    shadowElevation = 6.dp,
                ) {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = {
                            selectionMode = false
                            selectedKeys = emptySet()
                        }) { Text("Done") }
                        TextButton(onClick = {
                            selectedKeys =
                                if (selectedKeys.size == displayedSongs.size) {
                                    emptySet()
                                } else {
                                    displayedSongs.mapTo(mutableSetOf(), ::occurrenceKey)
                                }
                        }) { Text(if (selectedKeys.size == displayedSongs.size) "Clear" else "All") }
                        TextButton(
                            enabled = selectedSongs.isNotEmpty(),
                            onClick = { PlayerState.playTrack(selectedSongs.first(), selectedSongs) },
                        ) { Text("Play") }
                        TextButton(enabled = selectedSongs.isNotEmpty(), onClick = { PlayerState.playNext(selectedSongs) }) { Text("Next") }
                        TextButton(
                            enabled = selectedSongs.isNotEmpty(),
                            onClick = { PlayerState.addToQueue(selectedSongs) },
                        ) { Text("Queue") }
                        TextButton(
                            enabled = selectedSongs.isNotEmpty(),
                            onClick = { selectedSongs.forEach(DownloadManager::download) },
                        ) { Text("Download") }
                        if (playlistInfo.isUserCreatedPlaylist()) {
                            TextButton(enabled = selectedSongs.isNotEmpty(), onClick = {
                                PlaylistAlbumState.removeSongs(selectedSongs)
                                selectedKeys = emptySet()
                                selectionMode = false
                            }) { Text("Remove") }
                        }
                    }
                }
            }
        }
        if (playlistInfo.isUserCreatedPlaylist() && !selectionMode) {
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
        if (showAddSongDialog) {
            AddSongDialog(existingSongIds = songs.mapTo(mutableSetOf()) { it.id }, onDismiss = {
                showAddSongDialog =
                    false
            })
        }
    }
}

@Composable
private fun PlaylistWideLayout(
    playlistInfo: PlaylistItem?,
    songs: List<SongItem>,
    suggestions: List<SongItem>,
    reorderMode: Boolean,
    sortMode: PlaylistSongSort,
    sortDirection: SortDirection,
    selectionMode: Boolean,
    selectedKeys: Set<String>,
    occurrenceKey: (SongItem) -> String,
    onToggleSelection: (String) -> Unit,
    colorScheme: ColorScheme,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onSortModeChange: (PlaylistSongSort) -> Unit,
    onSortDirectionChange: (SortDirection) -> Unit,
    onBeginSelection: () -> Unit,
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
            modifier = Modifier.widthIn(max = 1400.dp),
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
                        modifier = Modifier.width(400.dp).cursorContextMenu(playlistMenu),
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
                            modifier = Modifier.basicMarquee(),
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
                        PlaylistOrderControls(
                            text = desktopPlaylistOrderControlsText,
                            sort = sortMode,
                            sortDirection = sortDirection,
                            reorderMode = reorderMode,
                            canReorder = playlistInfo.isUserCreatedPlaylist(),
                            onSortChange = onSortModeChange,
                            onSortDirectionChange = onSortDirectionChange,
                            onReorderModeChange = onReorderModeChange,
                            modifier = Modifier.padding(vertical = 8.dp),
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
                                    selectionMode = selectionMode,
                                    isSelected = occurrenceKey(song) in selectedKeys,
                                    onToggleSelection = { onToggleSelection(occurrenceKey(song)) },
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
                                        selectionMode = false,
                                        isSelected = false,
                                        onToggleSelection = {},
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
                onSelect = onBeginSelection,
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
    reorderMode: Boolean,
    sortMode: PlaylistSongSort,
    sortDirection: SortDirection,
    selectionMode: Boolean,
    selectedKeys: Set<String>,
    occurrenceKey: (SongItem) -> String,
    onToggleSelection: (String) -> Unit,
    colorScheme: ColorScheme,
    listState: androidx.compose.foundation.lazy.LazyListState,
    onSortModeChange: (PlaylistSongSort) -> Unit,
    onSortDirectionChange: (SortDirection) -> Unit,
    onBeginSelection: () -> Unit,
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
                    modifier = Modifier.fillMaxWidth().cursorContextMenu(playlistMenu),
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

                Row(
                    Modifier.fillMaxWidth().padding(bottom = 24.dp).cursorContextMenu(playlistMenu),
                    verticalAlignment = Alignment.Bottom,
                ) {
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
                            modifier = Modifier.basicMarquee(),
                        )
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
                PlaylistOrderControls(
                    text = desktopPlaylistOrderControlsText,
                    sort = sortMode,
                    sortDirection = sortDirection,
                    reorderMode = reorderMode,
                    canReorder = playlistInfo.isUserCreatedPlaylist(),
                    onSortChange = onSortModeChange,
                    onSortDirectionChange = onSortDirectionChange,
                    onReorderModeChange = onReorderModeChange,
                    modifier = Modifier.padding(vertical = 8.dp),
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
                    selectionMode = selectionMode,
                    isSelected = occurrenceKey(song) in selectedKeys,
                    onToggleSelection = { onToggleSelection(occurrenceKey(song)) },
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
                        selectionMode = false,
                        isSelected = false,
                        onToggleSelection = {},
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
                onSelect = onBeginSelection,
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

private val desktopPlaylistOrderControlsText =
    PlaylistOrderControlsText(
        sortLabels = PlaylistSongSort.entries.associateWith { it.label },
        sortOptions = "Sort options",
        ascending = "Direction: Ascending",
        descending = "Direction: Descending",
        reorder = "Reorder",
    )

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
                Button(
                    onClick = {
                        PlaylistAlbumState.deleteSelectedPlaylist {}
                        onDismissDelete()
                    },
                    colors =
                        androidx.compose.material3.ButtonDefaults
                            .buttonColors(containerColor = MaterialTheme.colorScheme.error),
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
    selectionMode: Boolean,
    isSelected: Boolean,
    onToggleSelection: () -> Unit,
) {
    val contextMenu = rememberCursorContextMenuState()

    val isCurrentTrack by remember(song.id) {
        derivedStateOf { PlayerState.currentTrack?.id == song.id }
    }

    Box(Modifier.cursorContextMenu(contextMenu)) {
        val shape = connectedDesktopSongShape(index, songs.lastIndex)
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(if (isCompact) 64.dp else 56.dp)
                    .padding(bottom = 4.dp)
                    .clip(shape)
                    .background(
                        if (isSelected) {
                            colorScheme.primaryContainer
                        } else if (isCurrentTrack) {
                            colorScheme.secondaryContainer.copy(alpha = 0.5f)
                        } else {
                            colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
                        },
                    ).semantics {
                        if (selectionMode) selected = isSelected
                        if (reorderMode) {
                            customActions =
                                buildList {
                                    if (index > 0) {
                                        add(
                                            CustomAccessibilityAction("Move up") {
                                                PlaylistAlbumState.moveSong(song, -1)
                                                true
                                            },
                                        )
                                    }
                                    if (index <
                                        songs.lastIndex
                                    ) {
                                        add(
                                            CustomAccessibilityAction("Move down") {
                                                PlaylistAlbumState.moveSong(song, 1)
                                                true
                                            },
                                        )
                                    }
                                }
                        }
                    }.then(
                        if (reorderMode) {
                            Modifier.onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown || !event.isAltPressed) return@onPreviewKeyEvent false
                                when {
                                    event.key == Key.DirectionUp && index > 0 -> {
                                        PlaylistAlbumState.moveSong(song, -1)
                                        true
                                    }

                                    event.key == Key.DirectionDown && index < songs.lastIndex -> {
                                        PlaylistAlbumState.moveSong(song, 1)
                                        true
                                    }

                                    else -> {
                                        false
                                    }
                                }
                            }
                        } else {
                            Modifier
                        },
                    ).clickable { if (selectionMode) onToggleSelection() else PlayerState.playTrack(song, songs) }
                    .padding(horizontal = if (isCompact) 12.dp else 16.dp, vertical = if (isCompact) 8.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Album art thumbnail with playing overlay
            Box(
                modifier = Modifier.songThumbSize(song, if (isCompact) 44.dp else 40.dp),
            ) {
                AsyncImage(
                    url = song.previewThumbnailUrl ?: "",
                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(8.dp)),
                    shape = RoundedCornerShape(8.dp),
                )
                if (isCurrentTrack) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxSize()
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
                    modifier = Modifier.basicMarquee(),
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
            onMoveUp =
                if (editable && reorderMode && song.playlistSetVideoId != null &&
                    index > 0
                ) {
                    ({ PlaylistAlbumState.moveSong(song, -1) })
                } else {
                    null
                },
            onMoveDown =
                if (editable && reorderMode && song.playlistSetVideoId != null &&
                    index < songs.lastIndex
                ) {
                    ({ PlaylistAlbumState.moveSong(song, 1) })
                } else {
                    null
                },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AddSongDialog(
    existingSongIds: Set<String>,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var duplicateSong by remember { mutableStateOf<SongItem?>(null) }
    val scope = rememberCoroutineScope()

    val performSearch: () -> Unit = {
        if (query.isNotBlank() && !isSearching) {
            scope.launch {
                isSearching = true
                error = null
                runCatching {
                    GlobalYouTubeRepository.instance
                        .searchFiltered(query.trim(), SearchFilter.SONG)
                        .items
                        .filterIsInstance<SongItem>()
                }.onSuccess { results = it }
                    .onFailure { error = it.message ?: "Search failed" }
                isSearching = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add a song") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val searchBarColors =
                    SearchBarDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    SearchBar(
                        inputField = {
                            SearchBarDefaults.InputField(
                                query = query,
                                onQueryChange = { query = it },
                                onSearch = { performSearch() },
                                expanded = false,
                                onExpandedChange = {},
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Search songs") },
                                leadingIcon = {
                                    Icon(
                                        MetrolistIcons.Outlined.Search,
                                        contentDescription = null,
                                    )
                                },
                                trailingIcon = {
                                    if (query.isNotEmpty()) {
                                        IconButton(onClick = { query = "" }) {
                                            Icon(
                                                MetrolistIcons.Default.Close,
                                                contentDescription = "Clear search",
                                            )
                                        }
                                    }
                                },
                                colors = searchBarColors.inputFieldColors,
                            )
                        },
                        expanded = false,
                        onExpandedChange = {},
                        modifier = Modifier.weight(1f),
                        colors = searchBarColors,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        windowInsets = WindowInsets(0),
                        content = {},
                    )
                    Button(
                        enabled = query.isNotBlank() && !isSearching,
                        onClick = performSearch,
                    ) { Text(if (isSearching) "Searching..." else "Search") }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                    itemsIndexed(results, key = { index, song -> "add_${song.id}_$index" }) { _, song ->
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        if (song.id in existingSongIds) {
                                            duplicateSong = song
                                        } else {
                                            PlaylistAlbumState.addSong(song) { result ->
                                                result.onSuccess { onDismiss() }
                                                result.onFailure { error = it.message ?: "Add song failed" }
                                            }
                                        }
                                    }.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AsyncImage(
                                song.previewThumbnailUrl.orEmpty(),
                                Modifier.songThumbSize(song, 44.dp),
                                shape = RoundedCornerShape(8.dp),
                            )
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
        modifier = Modifier.fillMaxWidth(0.9f).widthIn(max = 720.dp).heightIn(max = 600.dp),
    )
    duplicateSong?.let { song ->
        AlertDialog(
            onDismissRequest = { duplicateSong = null },
            title = { Text("Duplicate song") },
            text = { Text("${song.title} is already in this playlist.") },
            confirmButton = {
                TextButton(onClick = {
                    PlaylistAlbumState.addSong(song) { result ->
                        result.onSuccess { onDismiss() }
                        result.onFailure { error = it.message ?: "Add song failed" }
                    }
                    duplicateSong = null
                }) { Text("Add anyway") }
            },
            dismissButton = { TextButton(onClick = { duplicateSong = null }) { Text("Skip") } },
        )
    }
}

private fun connectedDesktopSongShape(
    index: Int,
    lastIndex: Int,
): RoundedCornerShape =
    when {
        lastIndex == 0 -> RoundedCornerShape(16.dp)
        index == 0 -> RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 4.dp)
        index == lastIndex -> RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp, bottomStart = 16.dp, bottomEnd = 16.dp)
        else -> RoundedCornerShape(4.dp)
    }

private fun PlaylistItem?.isUserCreatedPlaylist(): Boolean =
    this?.isEditable == true &&
        id !in setOf("liked", "downloaded", "LP_LIKED", "LP_DOWNLOADED")
