/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.generated.resources.Res
import com.metrolist.desktop.generated.resources.your_playlists
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.state.content.LibraryContentState
import com.metrolist.desktop.ui.components.AlbumContextMenu
import com.metrolist.desktop.ui.components.ArtistContextMenu
import com.metrolist.desktop.ui.components.EpisodeContextMenu
import com.metrolist.desktop.ui.components.LibraryItemContextMenu
import com.metrolist.desktop.ui.components.PlaylistContextMenu
import com.metrolist.desktop.ui.components.PodcastContextMenu
import com.metrolist.desktop.ui.components.SongContextMenu
import com.metrolist.desktop.ui.components.cursorContextMenu
import com.metrolist.desktop.ui.components.rememberCursorContextMenuState
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.settings.HiddenLibraryItems
import com.metrolist.shared.settings.LibraryViewType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.NavigationState
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.screens.LibraryAutoPlaylist
import com.metrolist.shared.ui.screens.LibraryContent
import com.metrolist.shared.ui.screens.LibraryContentText
import com.metrolist.shared.ui.screens.LibraryFilter
import com.metrolist.shared.ui.screens.LibrarySortType
import com.metrolist.shared.viewmodels.UserPlaylist
import org.jetbrains.compose.resources.stringResource

@Composable
fun LibraryScreen(
    sections: Map<String, List<YTItem>>,
    colorScheme: ColorScheme,
) {
    var selectedFilter by remember { mutableStateOf<LibraryFilter?>(null) }
    var isGridView by remember { mutableStateOf(LibraryState.libraryViewType == LibraryViewType.GRID) }
    var sortType by remember { mutableStateOf(LibrarySortType.RECENTLY_ADDED) }
    var hiddenItemVersion by remember { mutableStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var createName by remember { mutableStateOf("") }
    var playlistToRename by remember { mutableStateOf<PlaylistItem?>(null) }
    var renameName by remember { mutableStateOf("") }
    var playlistToDelete by remember { mutableStateOf<PlaylistItem?>(null) }
    var showHiddenItems by remember { mutableStateOf(false) }
    val hiddenItemKeys = remember(hiddenItemVersion) { HiddenLibraryItems.keys() }
    val hiddenItems = remember(hiddenItemVersion) { HiddenLibraryItems.all() }
    val autoPlaylists =
        remember {
            buildList {
                if (Settings.shared.showLikedPlaylist) {
                    add(
                        LibraryAutoPlaylist("liked", "Liked", "Favorite songs", MetrolistIcons.Rounded.FavoriteBorder),
                    )
                }
                if (Settings.shared.showDownloadedPlaylist) {
                    add(
                        LibraryAutoPlaylist("downloaded", "Downloaded", "Offline songs", MetrolistIcons.Outlined.Download),
                    )
                }
                if (Settings.shared.showTopPlaylist) {
                    add(
                        LibraryAutoPlaylist("top50", "My top 100", "Your top songs", MetrolistIcons.AutoMirrored.Outlined.TrendingUp),
                    )
                }
                if (Settings.shared.showCachedPlaylist) {
                    add(
                        LibraryAutoPlaylist("cached", "Cached", "Cached songs", MetrolistIcons.Outlined.Cached),
                    )
                }
                if (Settings.shared.showUploadedPlaylist) {
                    add(
                        LibraryAutoPlaylist("uploaded", "Uploaded", "Your uploaded songs", MetrolistIcons.Outlined.CloudUpload),
                    )
                }
            }
        }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            UserPlaylistsHeader(
                playlists = LibraryContentState.userPlaylists,
                onPlaylistClick = { userPlaylist ->
                    PlaylistAlbumState.fetchPlaylistData(userPlaylist.id, userPlaylist.thumbnailUrl)
                },
            )
            LibraryContent(
                text = desktopLibraryContentText,
                items = sections.values.flatten(),
                autoPlaylists = autoPlaylists,
                hiddenItemKeys = hiddenItemKeys,
                isLoading = LibraryContentState.isLibraryLoading,
                isGridView = isGridView,
                selectedFilter = selectedFilter,
                sortType = sortType,
                topPadding = 16.dp,
                compactGrid = false,
                onFilterChange = { selectedFilter = it },
                onGridViewChange = {
                    isGridView = it
                    LibraryState.updateLibraryViewType(if (it) LibraryViewType.GRID else LibraryViewType.LIST)
                },
                onSortTypeChange = { sortType = it },
                onItemClick = ::openLibraryItem,
                onAutoPlaylistClick = { type ->
                    PlaylistAlbumState.selectedLocalPlaylist = type
                    NavigationState.navigateTo(localPlaylist = type)
                },
                itemContainer = { hiddenItem, item, onClick, itemContent ->
                    val playlist = item as? PlaylistItem
                    val contextMenu = rememberCursorContextMenuState()
                    val pinnedId = playlist?.id ?: "auto:${hiddenItem.id}"
                    val shape = if (item is ArtistItem) RoundedCornerShape(16.dp) else RoundedCornerShape(12.dp)
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .cursorContextMenu(contextMenu)
                            .clickable(onClick = onClick)
                            .padding(6.dp),
                    ) {
                        itemContent()
                    }
                    val hideFromLibrary = {
                        HiddenLibraryItems.hide(hiddenItem)
                        LibraryState.refreshHiddenLibraryItems()
                        hiddenItemVersion++
                        Unit
                    }
                    when (item) {
                        is SongItem -> {
                            SongContextMenu(
                                song = item,
                                expanded = contextMenu.expanded,
                                offset = contextMenu.offset,
                                onHideFromLibrary = hideFromLibrary,
                                onDismiss = contextMenu::dismiss,
                            )
                        }

                        is EpisodeItem -> {
                            EpisodeContextMenu(
                                episode = item,
                                expanded = contextMenu.expanded,
                                offset = contextMenu.offset,
                                onHideFromLibrary = hideFromLibrary,
                                onDismiss = contextMenu::dismiss,
                            )
                        }

                        is AlbumItem -> {
                            AlbumContextMenu(
                                album = item,
                                expanded = contextMenu.expanded,
                                offset = contextMenu.offset,
                                onHideFromLibrary = hideFromLibrary,
                                pinnedId = pinnedId,
                                onDismiss = contextMenu::dismiss,
                            )
                        }

                        is ArtistItem -> {
                            ArtistContextMenu(
                                artist = item,
                                expanded = contextMenu.expanded,
                                offset = contextMenu.offset,
                                onHideFromLibrary = hideFromLibrary,
                                pinnedId = pinnedId,
                                onDismiss = contextMenu::dismiss,
                            )
                        }

                        is PlaylistItem -> {
                            PlaylistContextMenu(
                                playlist = item,
                                expanded = contextMenu.expanded,
                                offset = contextMenu.offset,
                                onHideFromLibrary = hideFromLibrary,
                                pinnedId = pinnedId,
                                onRename =
                                    item.takeIf { it.isEditable }?.let {
                                        {
                                            renameName = it.title
                                            playlistToRename = it
                                        }
                                    },
                                onDelete =
                                    item.takeIf { it.isEditable }?.let {
                                        { playlistToDelete = it }
                                    },
                                onDismiss = contextMenu::dismiss,
                            )
                        }

                        is PodcastItem -> {
                            PodcastContextMenu(
                                podcast = item,
                                expanded = contextMenu.expanded,
                                offset = contextMenu.offset,
                                onRemoveFromLibrary = hideFromLibrary,
                                pinnedId = pinnedId,
                                onDismiss = contextMenu::dismiss,
                            )
                        }

                        else -> {
                            LibraryItemContextMenu(
                                playlist = playlist,
                                pinnedId = pinnedId,
                                expanded = contextMenu.expanded,
                                offset = contextMenu.offset,
                                onDismiss = contextMenu::dismiss,
                                onHide = hideFromLibrary,
                            )
                        }
                    }
                },
            )
        }
        if (GlobalYouTubeRepository.instance.canManagePlaylists()) {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(MetrolistIcons.Default.Add, contentDescription = null) },
                text = { Text("New playlist") },
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = 16.dp),
            )
        }
        if (hiddenItems.isNotEmpty()) {
            TextButton(
                onClick = { showHiddenItems = true },
                modifier = Modifier.align(Alignment.BottomStart).padding(16.dp),
            ) {
                Text("Hidden items (${hiddenItems.size})")
            }
        }
    }

    if (showHiddenItems) {
        AlertDialog(
            onDismissRequest = { showHiddenItems = false },
            title = { Text("Hidden library items") },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    hiddenItems.forEach { item ->
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(item.title, modifier = Modifier.weight(1f))
                            TextButton(onClick = {
                                HiddenLibraryItems.restore(item.key)
                                LibraryState.refreshHiddenLibraryItems()
                                hiddenItemVersion++
                                if (hiddenItems.size == 1) showHiddenItems = false
                            }) { Text("Restore") }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHiddenItems = false }) { Text("Close") } },
        )
    }

    if (showCreateDialog) {
        PlaylistNameDialog("Create playlist", createName, { createName = it }, { showCreateDialog = false }) {
            val name = createName
            showCreateDialog = false
            createName = ""
            LibraryContentState.createPlaylist(name) { result -> result.onSuccess { PlaylistAlbumState.fetchPlaylistData(it) } }
        }
    }
    playlistToRename?.let { playlist ->
        PlaylistNameDialog("Rename playlist", renameName, { renameName = it }, { playlistToRename = null }) {
            LibraryContentState.renamePlaylist(playlist, renameName) {}
            playlistToRename = null
        }
    }
    playlistToDelete?.let { playlist ->
        val cancelFocusRequester = remember { FocusRequester() }
        LaunchedEffect(playlist.id) { cancelFocusRequester.requestFocus() }
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            title = { Text("Delete playlist?") },
            text = { Text("This removes ${playlist.title} from YouTube Music.") },
            confirmButton = {
                Button(
                    onClick = {
                        LibraryContentState.deletePlaylist(playlist) {}
                        playlistToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = colorScheme.error),
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(
                    onClick = { playlistToDelete = null },
                    modifier = Modifier.focusRequester(cancelFocusRequester),
                ) { Text("Cancel") }
            },
        )
    }
}

private val desktopLibraryContentText =
    LibraryContentText(
        filterLabels =
            mapOf(
                LibraryFilter.PLAYLISTS to "Playlists",
                LibraryFilter.OWNED to "Owned",
                LibraryFilter.ARTISTS to "Artists",
                LibraryFilter.ALBUMS to "Albums",
                LibraryFilter.PODCASTS to "Podcasts",
            ),
        sortLabels =
            mapOf(
                LibrarySortType.RECENTLY_ADDED to "Date added",
                LibrarySortType.NAME to "Name",
                LibrarySortType.LAST_UPDATED to "Updated",
            ),
        empty = "Your library is empty",
        sortOptions = "Sort options",
        grid = "Grid",
        list = "List",
        artist = "Artist",
    )

private fun openLibraryItem(item: YTItem) {
    when (item) {
        is SongItem -> {
            PlayerState.playTrack(item)
        }

        is EpisodeItem -> {
            PlayerState.playTrack(item.toSongItem())
        }

        is PlaylistItem -> {
            PlaylistAlbumState.fetchPlaylistData(item.id, item.thumbnail)
        }

        is AlbumItem -> {
            val id = item.playlistId ?: item.id
            PlaylistAlbumState.selectedAlbumIdSetter = id
            PlaylistAlbumState.fetchAlbumData(id)
        }

        is ArtistItem -> {
            ArtistState.fetchArtistData(item.id)
        }

        is PodcastItem -> {
            PodcastState.fetch(item.id)
        }

        else -> {}
    }
}

@Composable
private fun PlaylistNameDialog(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value, onValueChange, label = { Text("Playlist name") }, singleLine = true) },
        confirmButton = {
            TextButton(enabled = value.isNotBlank(), onClick = onConfirm) { Text(if (title.startsWith("Create")) "Create" else "Rename") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun UserPlaylistsHeader(
    playlists: List<UserPlaylist>,
    onPlaylistClick: (UserPlaylist) -> Unit,
) {
    if (playlists.isEmpty()) return
    val title = stringResource(Res.string.your_playlists)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        androidx.compose.foundation.lazy.LazyRow(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement =
                androidx.compose.foundation.layout.Arrangement
                    .spacedBy(8.dp),
        ) {
            items(playlists, key = { it.id }) { playlist ->
                UserPlaylistChip(playlist, onPlaylistClick)
            }
        }
    }
}

@Composable
private fun UserPlaylistChip(
    playlist: UserPlaylist,
    onClick: (UserPlaylist) -> Unit,
) {
    Surface(
        onClick = { onClick(playlist) },
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.width(140.dp),
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
        ) {
            AsyncImage(
                url = playlist.thumbnailUrl,
                contentDescription = null,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .size(width = 124.dp, height = 70.dp)
                        .clip(RoundedCornerShape(8.dp)),
            )
            Text(
                text = playlist.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp),
            )
            val songCount = playlist.songCount
            if (songCount != null) {
                Text(
                    text = songCount.toString(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}
