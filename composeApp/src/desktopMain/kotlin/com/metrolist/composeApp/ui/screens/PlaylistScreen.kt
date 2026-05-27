/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.state.HomeState
import com.metrolist.composeApp.state.PlayerState
import com.metrolist.composeApp.state.PlaylistAlbumState
import com.metrolist.composeApp.ui.components.AsyncImage
import com.metrolist.composeApp.ui.components.AutoPlaylistThumbnail
import com.metrolist.composeApp.ui.components.NowPlayingBars
import com.metrolist.composeApp.ui.components.PlayerMenuPanel
import com.metrolist.composeApp.ui.components.SongContextMenu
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

    val listState = HomeState.getLazyListState("playlist_${playlistInfo?.id ?: "unknown"}")

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < 700.dp) {
            PlaylistNarrowLayout(playlistInfo, songs, colorScheme, listState)
        } else {
            PlaylistWideLayout(playlistInfo, songs, colorScheme, listState)
        }
    }
}

@Composable
private fun PlaylistWideLayout(
    playlistInfo: PlaylistItem?,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    listState: androidx.compose.foundation.lazy.LazyListState,
) {
    var showPlaylistMenu by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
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
                            "${songs.size} songs • $durationText",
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
                                        imageVector = Icons.Rounded.PlayArrow,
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
                                        imageVector = Icons.Default.Shuffle,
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
                                onClick = { showPlaylistMenu = true },
                                shape = CircleShape,
                                color = colorScheme.surfaceVariant,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "Menu",
                                        tint = colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                        }
                    }

                    // Right Panel - Track List
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentPadding = PaddingValues(bottom = 32.dp),
                    ) {
                        itemsIndexed(songs, key = { index, song -> "${song.id}_$index" }) { index, song ->
                            PlaylistTrackRow(
                                index = index,
                                song = song,
                                songs = songs,
                                colorScheme = colorScheme,
                                isCompact = false,
                            )
                        }
                    }
                }
            }
        }

        // Playlist Menu Panel
        if (showPlaylistMenu) {
            PlayerMenuPanel(
                colorScheme = colorScheme,
                song = songs.firstOrNull(),
                onDismiss = { showPlaylistMenu = false },
                onShowAddToPlaylistDialog = {
                    songs.firstOrNull()?.let { song ->
                        PlayerState.showAddToPlaylistSong = song
                        PlayerState.fetchUserPlaylists()
                    }
                    showPlaylistMenu = false
                },
                onShowDetailsDialog = {
                    showPlaylistMenu = false
                },
                onShowSleepTimerDialog = {
                    showPlaylistMenu = false
                },
            )
        }
    }
}

@Composable
private fun PlaylistNarrowLayout(
    playlistInfo: PlaylistItem?,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    listState: androidx.compose.foundation.lazy.LazyListState,
) {
    var showPlaylistMenu by remember { mutableStateOf(false) }

    Box {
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
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
                    }

                    // Three dot menu button for compact layout
                    IconButton(onClick = { showPlaylistMenu = true }) {
                        Icon(Icons.Default.MoreVert, "Menu", tint = colorScheme.onSurface)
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
                            "${songs.size} songs",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(16.dp))

                        // Play button for compact view - filled icon
                        Surface(
                            onClick = { if (songs.isNotEmpty()) PlayerState.playTrack(songs[0], songs) },
                            color = colorScheme.primary,
                            shape = CircleShape,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play",
                                    tint = colorScheme.onPrimary,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                        }
                    }
                }
            }
            itemsIndexed(songs, key = { index, song -> "${song.id}_$index" }) { index, song ->
                PlaylistTrackRow(
                    index = index,
                    song = song,
                    songs = songs,
                    colorScheme = colorScheme,
                    isCompact = true,
                )
            }
        }

        // Playlist Menu Panel for compact layout
        if (showPlaylistMenu) {
            PlayerMenuPanel(
                colorScheme = colorScheme,
                song = songs.firstOrNull(),
                onDismiss = { showPlaylistMenu = false },
                onShowAddToPlaylistDialog = {
                    songs.firstOrNull()?.let { song ->
                        PlayerState.showAddToPlaylistSong = song
                        PlayerState.fetchUserPlaylists()
                    }
                    showPlaylistMenu = false
                },
                onShowDetailsDialog = {
                    showPlaylistMenu = false
                },
                onShowSleepTimerDialog = {
                    showPlaylistMenu = false
                },
            )
        }
    }
}

@Composable
private fun PlaylistTrackRow(
    index: Int,
    song: SongItem,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    isCompact: Boolean,
) {
    var showContextMenu by remember { mutableStateOf(false) }

    val isCurrentTrack by remember(song.id) {
        derivedStateOf { PlayerState.currentTrack?.id == song.id }
    }

    Box {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(if (isCompact) 64.dp else 56.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                                    showContextMenu = true
                                }
                            }
                        }
                    }.clickable { PlayerState.playTrack(song, songs) }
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
                )
                if (song.artists.isNotEmpty() || isCompact) {
                    Spacer(Modifier.height(2.dp))
                    val artistNames by remember(song.artists) {
                        derivedStateOf { song.artists.joinToString { it.name } }
                    }
                    Text(
                        text = artistNames,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Duration
            if (song.duration != null) {
                Text(
                    text = formatDuration(song.duration!!),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(48.dp),
                )
                Spacer(Modifier.width(8.dp))
            }

            // Menu button
            IconButton(
                onClick = { showContextMenu = true },
                modifier = Modifier.size(if (isCompact) 40.dp else 32.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Menu",
                    tint = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(if (isCompact) 20.dp else 18.dp),
                )
            }
        }
        SongContextMenu(song = song, expanded = showContextMenu) { showContextMenu = false }
    }
}

private fun formatDuration(seconds: Long): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return "%d:%02d".format(mins, secs)
}
