/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.state.PlayerState
import com.metrolist.composeApp.state.PlaylistAlbumState
import com.metrolist.composeApp.ui.components.AsyncImage
import com.metrolist.composeApp.ui.components.AutoPlaylistThumbnail
import com.metrolist.composeApp.ui.components.YTListItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.ui.components.LoadingScreen

@Composable
fun PlaylistScreen(colorScheme: ColorScheme) {
    if (PlaylistAlbumState.isPlaylistLoading) {
        LoadingScreen()
        return
    }

    val playlistInfo = PlaylistAlbumState.playlistData["header"]?.firstOrNull() as? PlaylistItem
    val songs =
        PlaylistAlbumState.playlistData.values
            .flatten()
            .filterIsInstance<SongItem>()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < 700.dp) {
            PlaylistNarrowLayout(playlistInfo, songs, colorScheme)
        } else {
            PlaylistWideLayout(playlistInfo, songs, colorScheme)
        }
    }
}

@Composable
private fun PlaylistWideLayout(
    playlistInfo: PlaylistItem?,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
) {
    Row(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalArrangement = Arrangement.spacedBy(48.dp),
    ) {
        Column(
            modifier = Modifier.width(320.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            IconButton(onClick = { PlaylistAlbumState.selectedPlaylistIdSetter = null }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
            }

            Spacer(Modifier.height(24.dp))

            val thumbnailUrl =
                playlistInfo?.thumbnail?.takeIf { it.isNotEmpty() } ?: PlaylistAlbumState.pendingPlaylistThumbnail ?: ""
            if (thumbnailUrl.startsWith("auto_playlist_icon_")) {
                AutoPlaylistThumbnail(
                    iconIdentifier = thumbnailUrl,
                    colorScheme = colorScheme,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .shadow(
                                elevation = 24.dp,
                                shape = RoundedCornerShape(12.dp),
                                spotColor = colorScheme.primary.copy(alpha = 0.3f),
                            ),
                )
            } else {
                AsyncImage(
                    url = thumbnailUrl,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .shadow(
                                elevation = 24.dp,
                                shape = RoundedCornerShape(12.dp),
                                spotColor = colorScheme.primary.copy(alpha = 0.3f),
                            ),
                    shape = RoundedCornerShape(12.dp),
                )
            }

            Spacer(Modifier.height(24.dp))

            Text(
                text = "PLAYLIST",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                letterSpacing =
                    androidx.compose.ui.unit
                        .TextUnit(1.2f, androidx.compose.ui.unit.TextUnitType.Sp),
            )

            Spacer(Modifier.height(8.dp))

            Text(
                text = playlistInfo?.title ?: "Playlist",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(8.dp))

            val author = playlistInfo?.author
            if (!author.isNullOrBlank()) {
                Text(
                    text = author,
                    style = MaterialTheme.typography.titleMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(12.dp))
            }

            Text(
                text = "${songs.size} song${if (songs.size != 1) "s" else ""}",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )

            Spacer(Modifier.height(32.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.material3.Surface(
                    onClick = { if (songs.isNotEmpty()) PlayerState.playTrack(songs[0], songs) },
                    color = colorScheme.primary,
                    shape = CircleShape,
                    modifier = Modifier.size(72.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Icon(
                            Icons.Filled.PlayArrow,
                            contentDescription = "Play",
                            tint = colorScheme.onPrimary,
                            modifier = Modifier.size(32.dp),
                        )
                    }
                }

                androidx.compose.material3.Surface(
                    onClick = {
                        if (songs.isNotEmpty()) {
                            val shuffled = songs.shuffled()
                            PlayerState.playTrack(shuffled[0], shuffled)
                        }
                    },
                    shape = CircleShape,
                    color = colorScheme.surfaceVariant,
                    modifier = Modifier.size(56.dp),
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            Icons.Default.Shuffle,
                            contentDescription = "Shuffle",
                            tint = colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(24.dp),
                        )
                    }
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            contentPadding = PaddingValues(top = 84.dp, bottom = 32.dp),
        ) {
            items(songs) { song ->
                YTListItem(song, colorScheme) { PlayerState.playTrack(song, songs) }
            }
        }
    }
}

@Composable
private fun PlaylistNarrowLayout(
    playlistInfo: PlaylistItem?,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
        item(key = "compact_header") {
            IconButton(onClick = { PlaylistAlbumState.selectedPlaylistIdSetter = null }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
            }
            Spacer(Modifier.height(16.dp))

            Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), verticalAlignment = Alignment.Bottom) {
                val thumbnailUrl =
                    playlistInfo?.thumbnail?.takeIf { it.isNotEmpty() } ?: PlaylistAlbumState.pendingPlaylistThumbnail ?: ""
                if (thumbnailUrl.startsWith("auto_playlist_icon_")) {
                    AutoPlaylistThumbnail(
                        iconIdentifier = thumbnailUrl,
                        colorScheme = colorScheme,
                        modifier = Modifier.size(160.dp).shadow(16.dp, RoundedCornerShape(8.dp)),
                        size = 160.dp,
                    )
                } else {
                    AsyncImage(
                        url = thumbnailUrl,
                        modifier = Modifier.size(160.dp).shadow(16.dp, RoundedCornerShape(8.dp)),
                        shape = RoundedCornerShape(8.dp),
                    )
                }
                Spacer(Modifier.width(20.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        playlistInfo?.title ?: "Playlist",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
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
                        )
                    }
                    Text(
                        "${songs.size} song${if (songs.size != 1) "s" else ""}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(16.dp))

                    androidx.compose.material3.Surface(
                        onClick = { if (songs.isNotEmpty()) PlayerState.playTrack(songs[0], songs) },
                        color = colorScheme.primary,
                        shape = CircleShape,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = "Play",
                                tint = colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                }
            }
        }

        items(songs) { song ->
            YTListItem(song, colorScheme) { PlayerState.playTrack(song, songs) }
        }
    }
}

@Composable
private fun PlaylistTableHeader(colorScheme: ColorScheme) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Title",
            modifier = Modifier.weight(1f).padding(start = 56.dp),
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
        )
        Text(
            "Duration",
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.padding(end = 40.dp),
        )
    }
    HorizontalDivider(color = colorScheme.onSurface.copy(alpha = 0.07f))
}
