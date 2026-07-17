/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PlayerState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.AuthState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.HomeState
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.theme.ComponentShapes
import androidx.compose.ui.draw.clip

@Stable
class CursorContextMenuState {
    var expanded by mutableStateOf(false)
        private set
    var offset by mutableStateOf(DpOffset.Zero)
        private set

    fun open() {
        expanded = true
    }

    fun dismiss() {
        expanded = false
    }

    internal fun updateCursor(position: Offset, density: androidx.compose.ui.unit.Density) {
        with(density) { offset = DpOffset(position.x.toDp(), position.y.toDp()) }
    }
}

@Composable
fun rememberCursorContextMenuState(): CursorContextMenuState = remember { CursorContextMenuState() }

@Composable
fun Modifier.cursorContextMenu(
    state: CursorContextMenuState,
    openOnSecondaryClick: Boolean = true,
): Modifier {
    val density = LocalDensity.current
    var windowOrigin by remember(state) { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { coordinates -> windowOrigin = coordinates.localToWindow(Offset.Zero) }
        .pointerInput(state, density, windowOrigin) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.type == PointerEventType.Press) {
                        event.changes.firstOrNull()?.let { state.updateCursor(windowOrigin + it.position, density) }
                        if (openOnSecondaryClick && event.buttons.isSecondaryPressed) state.open()
                    }
                }
            }
        }
}

@Composable
fun CursorDropdownMenu(
    expanded: Boolean,
    offset: DpOffset,
    onDismissRequest: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (offset == DpOffset.Zero) {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = Modifier.clip(ComponentShapes.MenuExteriorShape),
            content = content,
        )
        return
    }
    if (!expanded) return
    val density = LocalDensity.current
    val cursor = with(density) { IntOffset(offset.x.roundToPx(), offset.y.roundToPx()) }
    val positionProvider = remember(cursor) {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: androidx.compose.ui.unit.IntRect,
                windowSize: IntSize,
                layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset =
                IntOffset(
                    x = cursor.x.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)),
                    y = cursor.y.coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0)),
                )
        }
    }
    Popup(
        popupPositionProvider = positionProvider,
        onDismissRequest = onDismissRequest,
        properties = PopupProperties(focusable = true),
    ) {
        Surface(
            shape = ComponentShapes.MenuExteriorShape,
            tonalElevation = 8.dp,
            shadowElevation = 8.dp,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(min = 220.dp, max = 340.dp)
                    .heightIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(4.dp),
                content = content,
            )
        }
    }
}

@Composable
fun MenuItem(
    text: String,
    leadingIcon: ImageVector? = null,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        modifier = Modifier.clip(ComponentShapes.MenuItemShape),
        text = { Text(text) },
        leadingIcon = leadingIcon?.let { icon -> { Icon(icon, contentDescription = null) } },
        onClick = onClick,
    )
}

@Composable
fun SongContextMenu(
    song: SongItem,
    expanded: Boolean,
    offset: DpOffset = DpOffset.Zero,
    onRemoveFromPlaylist: (() -> Unit)? = null,
    onMoveUp: (() -> Unit)? = null,
    onMoveDown: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    CursorDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = offset,
    ) {
        val isLiked = PlayerState.isLiked(song.id)
        val isDisliked = PlayerState.isDisliked(song.id)
        val isPinned = song.id in HomeState.uiState.speedDialPinnedIds

        val isDownloaded = LibraryState.downloadStates[song.id] == com.metrolist.desktop.utils.DownloadState.DOWNLOADED
        val isDownloading = LibraryState.downloadStates[song.id] == com.metrolist.desktop.utils.DownloadState.DOWNLOADING

        MenuItem("Play Next") {
            PlayerState.playNext(song)
            onDismiss()
        }
        MenuItem("Add to Queue") {
            PlayerState.addToQueue(song)
            onDismiss()
        }
        onMoveUp?.let { action -> MenuItem("Move up") { action(); onDismiss() } }
        onMoveDown?.let { action -> MenuItem("Move down") { action(); onDismiss() } }
        onRemoveFromPlaylist?.let { action -> MenuItem("Remove from playlist", MetrolistIcons.Filled.Delete) { action(); onDismiss() } }
        MenuItem("Start Radio") {
            PlayerState.startRadio(song)
            onDismiss()
        }
        MenuItem(
            if (isPinned) "Remove from Speed Dial" else "Pin to Speed Dial",
            MetrolistIcons.Filled.PushPin,
        ) {
            if (isPinned) HomeState.unpinSpeedDialItem(song.id) else HomeState.pinSpeedDialItem(song)
            onDismiss()
        }
        HorizontalDivider()
        MenuItem(
            if (isLiked) "Unlike" else "Like",
            leadingIcon = if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
        ) {
            PlayerState.toggleLike(song)
            onDismiss()
        }
        MenuItem(
            if (isDisliked) "Remove dislike" else "Dislike song",
            leadingIcon = MetrolistIcons.Filled.Remove,
        ) {
            PlayerState.toggleDislike(song)
            onDismiss()
        }
        if (isDownloading) {
            val progress = LibraryState.downloadProgress[song.id] ?: 0f
            MenuItem(
                text = "Downloading... ${(progress * 100).toInt()}%",
                leadingIcon = MetrolistIcons.Outlined.Download,
                onClick = { onDismiss() },
            )
        } else if (isDownloaded) {
            MenuItem("Remove Download", leadingIcon = MetrolistIcons.Outlined.Download) {
                com.metrolist.desktop.utils.DownloadManager
                    .deleteDownload(song.id)
                LibraryState.downloadedFiles =
                    com.metrolist.desktop.utils.DownloadManager
                        .getDownloadedFiles()
                LibraryState.downloadStates =
                    com.metrolist.desktop.utils.DownloadManager.downloadStates.value
                onDismiss()
            }
        } else {
            MenuItem("Download", leadingIcon = MetrolistIcons.Outlined.Download) {
                com.metrolist.desktop.utils.DownloadManager
                    .download(song)
                onDismiss()
            }
        }
        if (AuthState.isSignedIn) {
            MenuItem("Add to Playlist") {
                PlayerState.showAddToPlaylistSong = song
                PlayerState.fetchUserPlaylists()
                onDismiss()
            }
        }
        MenuItem("Share") {
            AppState.copyToClipboard("https://music.youtube.com/watch?v=${song.id}")
            onDismiss()
        }
        val navigableArtists = song.artists.filter { it.id != null }
        val albumId = song.album?.id
        if (navigableArtists.isNotEmpty() || albumId != null) {
            HorizontalDivider()
            if (navigableArtists.size == 1) {
                val artistId = navigableArtists[0].id
                if (artistId != null) {
                    MenuItem("Go to Artist") {
                        ArtistState.fetchArtistData(artistId)
                        onDismiss()
                    }
                }
            } else {
                navigableArtists.forEach { artist ->
                    val artistId = artist.id
                    if (artistId != null) {
                        MenuItem("Go to ${artist.name}") {
                            ArtistState.fetchArtistData(artistId)
                            onDismiss()
                        }
                    }
                }
            }
            if (albumId != null) {
                MenuItem("Go to Album") {
                    PlaylistAlbumState.fetchAlbumData(albumId)
                    onDismiss()
                }
            }
        }
    }
}

@Composable
fun AlbumContextMenu(
    album: AlbumItem,
    songs: List<SongItem> = emptyList(),
    expanded: Boolean,
    offset: DpOffset = DpOffset.Zero,
    onDismiss: () -> Unit,
) {
    CursorDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = offset,
    ) {
        val isPinned = album.id in HomeState.uiState.speedDialPinnedIds
        if (songs.isNotEmpty()) {
            MenuItem("Play") {
                PlayerState.playTrack(songs.first(), songs)
                onDismiss()
            }
            MenuItem("Play Next") {
                PlayerState.playNext(songs)
                onDismiss()
            }
            MenuItem("Add to Queue") {
                PlayerState.addToQueue(songs)
                onDismiss()
            }
            HorizontalDivider()
        }
        MenuItem("Start Radio") {
            PlayerState.startRadio(
                SongItem(
                    id = album.id,
                    title = album.title,
                    thumbnail = album.thumbnail,
                    artists = album.artists,
                    album = null,
                ),
            )
            onDismiss()
        }
        MenuItem("Share") {
            AppState.copyToClipboard("https://music.youtube.com/playlist?list=${album.playlistId ?: album.id}")
            onDismiss()
        }
        MenuItem(
            if (isPinned) "Remove from Speed Dial" else "Pin to Speed Dial",
            MetrolistIcons.Filled.PushPin,
        ) {
            if (isPinned) HomeState.unpinSpeedDialItem(album.id) else HomeState.pinSpeedDialItem(album)
            onDismiss()
        }
        val navigableArtists = album.artists.filter { it.id != null }
        if (navigableArtists.isNotEmpty()) {
            HorizontalDivider()
            if (navigableArtists.size == 1) {
                val artistId = navigableArtists[0].id
                if (artistId != null) {
                    MenuItem("Go to Artist") {
                        ArtistState.fetchArtistData(artistId)
                        onDismiss()
                    }
                }
            } else {
                navigableArtists.forEach { artist ->
                    val artistId = artist.id
                    if (artistId != null) {
                        MenuItem("Go to ${artist.name}") {
                            ArtistState.fetchArtistData(artistId)
                            onDismiss()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ArtistContextMenu(
    artist: ArtistItem,
    expanded: Boolean,
    offset: DpOffset = DpOffset.Zero,
    onDismiss: () -> Unit,
) {
    CursorDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = offset,
    ) {
        val isPinned = artist.id in HomeState.uiState.speedDialPinnedIds
        MenuItem("Share") {
            AppState.copyToClipboard("https://music.youtube.com/channel/${artist.id}")
            onDismiss()
        }
        MenuItem(
            if (isPinned) "Remove from Speed Dial" else "Pin to Speed Dial",
            MetrolistIcons.Filled.PushPin,
        ) {
            if (isPinned) HomeState.unpinSpeedDialItem(artist.id) else HomeState.pinSpeedDialItem(artist)
            onDismiss()
        }
    }
}

@Composable
fun PlaylistContextMenu(
    playlist: PlaylistItem,
    songs: List<SongItem> = emptyList(),
    expanded: Boolean,
    offset: DpOffset = DpOffset.Zero,
    onDismiss: () -> Unit,
    onSelect: (() -> Unit)? = null,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    CursorDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        offset = offset,
    ) {
        val isPinned = playlist.id in HomeState.uiState.speedDialPinnedIds
        if (songs.isNotEmpty()) {
            MenuItem("Play") {
                PlayerState.playTrack(songs.first(), songs)
                onDismiss()
            }
            MenuItem("Play Next") {
                PlayerState.playNext(songs)
                onDismiss()
            }
            MenuItem("Add to Queue") {
                PlayerState.addToQueue(songs)
                onDismiss()
            }
            HorizontalDivider()
        }
        MenuItem("Share") {
            AppState.copyToClipboard("https://music.youtube.com/playlist?list=${playlist.id}")
            onDismiss()
        }
        MenuItem(
            if (isPinned) "Remove from Speed Dial" else "Pin to Speed Dial",
            MetrolistIcons.Filled.PushPin,
        ) {
            if (isPinned) HomeState.unpinSpeedDialItem(playlist.id) else HomeState.pinSpeedDialItem(playlist)
            onDismiss()
        }
        onSelect?.let { action ->
            MenuItem("Select songs") {
                onDismiss()
                action()
            }
        }
        if (playlist.isEditable && (onRename != null || onDelete != null)) {
            HorizontalDivider()
            onRename?.let { action ->
                MenuItem("Edit", MetrolistIcons.Outlined.Edit) {
                    onDismiss()
                    action()
                }
            }
            onDelete?.let { action ->
                MenuItem("Delete", MetrolistIcons.Outlined.Delete) {
                    onDismiss()
                    action()
                }
            }
        }
    }
}

@Composable
fun LibraryItemContextMenu(
    playlist: PlaylistItem?,
    expanded: Boolean,
    offset: DpOffset,
    onDismiss: () -> Unit,
    onHide: () -> Unit,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    pinnedId: String? = null,
) {
    CursorDropdownMenu(expanded, offset, onDismiss) {
        if (pinnedId != null) {
            val isPinned = pinnedId in LibraryState.pinnedPlaylistIds
            MenuItem(
                if (isPinned) "Unpin" else "Pin to sidebar",
                MetrolistIcons.Filled.PushPin,
            ) {
                LibraryState.toggleSidebarPin(pinnedId)
                onDismiss()
            }
            HorizontalDivider()
        }
        if (playlist?.isEditable == true) {
            onRename?.let { action ->
                MenuItem("Rename", MetrolistIcons.Outlined.Edit) {
                    onDismiss()
                    action()
                }
            }
            onDelete?.let { action ->
                MenuItem("Delete", MetrolistIcons.Outlined.Delete) {
                    onDismiss()
                    action()
                }
            }
            HorizontalDivider()
        }
        MenuItem("Hide from library", MetrolistIcons.Filled.VisibilityOff) {
            onDismiss()
            onHide()
        }
    }
}
