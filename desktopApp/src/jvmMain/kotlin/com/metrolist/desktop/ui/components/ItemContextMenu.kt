/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PlayerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.state.AuthState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem

@Composable
private fun MenuItem(
    text: String,
    leadingIcon: ImageVector? = null,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(text) },
        leadingIcon = leadingIcon?.let { icon -> { Icon(icon, contentDescription = null) } },
        onClick = onClick,
    )
}

@Composable
fun SongContextMenu(
    song: SongItem,
    expanded: Boolean,
    onDismiss: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        val isLiked = PlayerState.isLiked(song.id)
        val isBlocked = com.metrolist.shared.settings.Settings.shared.isSongBlocked(song.id)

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
        MenuItem("Start Radio") {
            PlayerState.startRadio(song)
            onDismiss()
        }
        HorizontalDivider()
        MenuItem(
            if (isLiked) "Unlike" else "Like",
            leadingIcon = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
        ) {
            PlayerState.toggleLike(song)
            onDismiss()
        }
        MenuItem(
            if (isBlocked) "Unblock song" else "Block song",
            leadingIcon = Icons.Outlined.Block,
        ) {
            if (isBlocked) {
                PlayerState.unblockSong(song)
            } else {
                PlayerState.blockSong(song)
            }
            onDismiss()
        }
        if (isDownloading) {
            val progress = LibraryState.downloadProgress[song.id] ?: 0f
            MenuItem(
                text = "Downloading... ${(progress * 100).toInt()}%",
                leadingIcon = Icons.Outlined.Download,
                onClick = { onDismiss() },
            )
        } else if (isDownloaded) {
            MenuItem("Remove Download", leadingIcon = Icons.Outlined.Download) {
                com.metrolist.desktop.utils.DownloadManager
                    .removeDownloadMetadata(song.id)
                LibraryState.downloadedFiles =
                    com.metrolist.desktop.utils.DownloadManager
                        .getDownloadedFiles()
                LibraryState.downloadStates =
                    com.metrolist.desktop.utils.DownloadManager.downloadStates.value
                onDismiss()
            }
        } else {
            MenuItem("Download", leadingIcon = Icons.Outlined.Download) {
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
    onDismiss: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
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
    onDismiss: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        MenuItem("Share") {
            AppState.copyToClipboard("https://music.youtube.com/channel/${artist.id}")
            onDismiss()
        }
    }
}

@Composable
fun PlaylistContextMenu(
    playlist: PlaylistItem,
    songs: List<SongItem> = emptyList(),
    expanded: Boolean,
    onDismiss: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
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
    }
}
