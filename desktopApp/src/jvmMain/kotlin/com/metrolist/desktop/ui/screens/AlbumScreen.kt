/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.basicMarquee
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
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.ui.components.AlbumContextMenu
import com.metrolist.desktop.ui.components.SongContextMenu
import com.metrolist.desktop.ui.components.SongMetadataRow
import com.metrolist.desktop.ui.components.cursorContextMenu
import com.metrolist.desktop.ui.components.rememberCursorContextMenuState
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.AlbumLikeState
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.NowPlayingBars
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons

@Composable
fun AlbumScreen(
    albumId: String,
    colorScheme: ColorScheme,
) {
    LaunchedEffect(albumId) {
        PlaylistAlbumState.fetchAlbumData(albumId)
        AlbumLikeState.syncAlbumLikedState(albumId)
    }

    if (PlaylistAlbumState.isAlbumLoading || PlaylistAlbumState.albumPageData == null) {
        LoadingScreen()
        return
    }

    val album = PlaylistAlbumState.albumPageData?.album ?: return
    val songs = PlaylistAlbumState.albumPageData?.songs ?: return
    val listState = HomeState.rememberListState("album_$albumId")

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < 960.dp || maxHeight < 700.dp) {
            AlbumCompactLayout(album, songs, colorScheme, listState)
        } else {
            AlbumDesktopLayout(album, songs, colorScheme, listState)
        }
    }
}

@Composable
private fun AlbumDesktopLayout(
    album: AlbumItem,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    listState: androidx.compose.foundation.lazy.LazyListState,
) {
    val albumMenu = rememberCursorContextMenuState()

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
                    IconButton(onClick = { PlaylistAlbumState.selectedAlbumId = null }) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
                    }
                }

                Spacer(Modifier.height(24.dp))

                // Main content: album art + info on left, song list on right
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                ) {
                    // Left Panel - Album Art and Buttons
                    Column(
                        modifier = Modifier.width(400.dp).cursorContextMenu(albumMenu),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Album Artwork
                        Surface(
                            modifier = Modifier.size(350.dp),
                            shape = RoundedCornerShape(12.dp),
                            tonalElevation = 0.dp,
                        ) {
                            AsyncImage(
                                url = album.thumbnail ?: "",
                                modifier = Modifier.fillMaxSize(),
                                shape = RoundedCornerShape(12.dp),
                            )
                        }

                        Spacer(Modifier.height(24.dp))

                        // Album Title
                        Text(
                            album.title,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.basicMarquee(),
                        )

                        Spacer(Modifier.height(8.dp))

                        // Artist Names
                        if (album.artists.isNotEmpty()) {
                            Row(
                                modifier = Modifier.basicMarquee(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                album.artists.forEachIndexed { index, artist ->
                                    val artistId = artist.id
                                    Text(
                                        text = artist.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (artistId != null) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        fontWeight = if (artistId != null) FontWeight.Medium else FontWeight.Normal,
                                        modifier =
                                            if (artistId != null) {
                                                Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .clickable { ArtistState.fetchArtistData(artistId) }
                                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                            } else {
                                                Modifier
                                            },
                                    )
                                    if (index < album.artists.lastIndex) {
                                        Text(
                                            ", ",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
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
                            // Like Button
                            val isAlbumLiked = AlbumLikeState.isAlbumLiked(album.id)
                            Surface(
                                onClick = { AlbumLikeState.toggleAlbumLike(album, songs) },
                                shape = CircleShape,
                                color = if (isAlbumLiked) colorScheme.primaryContainer else colorScheme.surfaceVariant,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector =
                                            if (isAlbumLiked) {
                                                MetrolistIcons.Default.Favorite
                                            } else {
                                                MetrolistIcons.Default.FavoriteBorder
                                            },
                                        contentDescription = "Like",
                                        tint = if (isAlbumLiked) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                            }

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

                            // Shuffle Button - Pill shape with text (from redesign)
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
                                onClick = albumMenu::open,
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
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        contentPadding = PaddingValues(bottom = 32.dp),
                    ) {
                        itemsIndexed(songs, key = { index, song -> "${song.id}_$index" }) { index, song ->
                            AlbumTrackRow(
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

        AlbumContextMenu(
            album = album,
            songs = songs,
            expanded = albumMenu.expanded,
            offset = albumMenu.offset,
            onDismiss = albumMenu::dismiss,
        )
    }
}

@Composable
private fun AlbumCompactLayout(
    album: AlbumItem,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    listState: androidx.compose.foundation.lazy.LazyListState,
) {
    val albumMenu = rememberCursorContextMenuState()

    Box {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        ) {
            item(key = "compact_header") {
                Row(
                    modifier = Modifier.fillMaxWidth().cursorContextMenu(albumMenu),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { PlaylistAlbumState.selectedAlbumId = null }) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
                    }

                    // Three dot menu button for compact layout
                    IconButton(onClick = albumMenu::open) {
                        Icon(MetrolistIcons.Default.MoreVert, "Menu", tint = colorScheme.onSurface)
                    }
                }
                Spacer(Modifier.height(16.dp))

                Row(
                    Modifier.fillMaxWidth().padding(bottom = 24.dp).cursorContextMenu(albumMenu),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Surface(
                        modifier = Modifier.size(160.dp).shadow(16.dp, RoundedCornerShape(8.dp)),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        AsyncImage(
                            url = album.thumbnail ?: "",
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(8.dp),
                        )
                    }
                    Spacer(Modifier.width(20.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            album.title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.basicMarquee(),
                        )
                        Spacer(Modifier.height(4.dp))

                        if (album.artists.isNotEmpty()) {
                            Row(
                                modifier = Modifier.basicMarquee(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                album.artists.forEachIndexed { index, artist ->
                                    val artistId = artist.id
                                    Text(
                                        text = artist.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (artistId != null) colorScheme.primary else colorScheme.onSurfaceVariant,
                                        fontWeight = if (artistId != null) FontWeight.Medium else FontWeight.Normal,
                                        modifier =
                                            if (artistId != null) {
                                                Modifier
                                                    .clip(RoundedCornerShape(4.dp))
                                                    .clickable { ArtistState.fetchArtistData(artistId) }
                                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                            } else {
                                                Modifier
                                            },
                                    )
                                    if (index < album.artists.lastIndex) {
                                        Text(
                                            ", ",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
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
                                    imageVector = MetrolistIcons.Filled.PlayArrow,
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
                AlbumTrackRow(
                    index = index,
                    song = song,
                    songs = songs,
                    colorScheme = colorScheme,
                    isCompact = true,
                )
            }
        }

        AlbumContextMenu(
            album = album,
            songs = songs,
            expanded = albumMenu.expanded,
            offset = albumMenu.offset,
            onDismiss = albumMenu::dismiss,
        )
    }
}

// Unified track row component addressing code duplication issues
@Composable
private fun AlbumTrackRow(
    index: Int,
    song: SongItem,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    isCompact: Boolean,
) {
    val contextMenu = rememberCursorContextMenuState()

    // Optimized state derivation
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
            // Track number or playing indicator
            Box(
                modifier = Modifier.width(if (isCompact) 40.dp else 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isCurrentTrack) {
                    NowPlayingBars(PlayerState.isPlaying, colorScheme.primary)
                } else {
                    Text(
                        text = (index + 1).toString(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center,
                    )
                }
            }

            Spacer(Modifier.width(16.dp))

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

            // Menu button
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
        SongContextMenu(song = song, expanded = contextMenu.expanded, offset = contextMenu.offset, onDismiss = contextMenu::dismiss)
    }
}
