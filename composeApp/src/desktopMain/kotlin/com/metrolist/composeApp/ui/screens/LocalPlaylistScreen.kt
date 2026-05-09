/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens

import com.metrolist.composeApp.state.PlayerState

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.state.PlaylistAlbumState
import com.metrolist.composeApp.state.LibraryState
import com.metrolist.composeApp.state.HomeState
import com.metrolist.composeApp.ui.components.AsyncImage
import com.metrolist.composeApp.ui.components.NowPlayingBars
import com.metrolist.composeApp.utils.CachedSongEntry
import com.metrolist.composeApp.utils.HistoryStat
import com.metrolist.composeApp.utils.SongCacheManager
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.LoadingScreen

// ───────────────────────────────────────────────────────────────── Router ──

@Composable
fun LocalPlaylistScreen(
    type: String,
    colorScheme: ColorScheme,
) {
    when (type) {
        "liked" -> LikedPlaylistScreen(colorScheme)
        "top50" -> TopPlaylistScreen(colorScheme)
        "downloaded" -> DownloadedPlaylistScreen(colorScheme)
        "cached" -> CachedPlaylistScreen(colorScheme)
        "uploaded" -> UploadedPlaylistScreen(colorScheme)
    }
}

// ──────────────────────────────────────────────────────────── Liked Songs ──

@Composable
private fun LikedPlaylistScreen(colorScheme: ColorScheme) {
    // Fetch YTM liked songs to work like YTM's playlist
    var ytmSongs by remember { mutableStateOf<List<SongItem>?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    // Fetch YTM liked playlist on first load
    LaunchedEffect(Unit) {
        val ytmPlaylist =
            HomeState.librarySections["Library"]
                ?.filterIsInstance<PlaylistItem>()
                ?.find { it.id.startsWith("LM:") || it.title.equals("Liked Music", ignoreCase = true) }

        if (ytmPlaylist != null) {
            isLoading = true
            try {
                val playlistData = GlobalYouTubeRepository.instance.getPlaylist(ytmPlaylist.id)
                val songs = playlistData.values.flatten().filterIsInstance<SongItem>()
                if (songs.isNotEmpty()) {
                    ytmSongs = songs
                    // Update local liked songs with YTM data
                    PlayerState.likedSongs = songs.distinctBy { it.id }
                    PlayerState.saveLikedSongs()
                }
            } catch (_: Exception) {
                ytmSongs = null
            } finally {
                isLoading = false
            }
        }
    }

    val songs = ytmSongs ?: PlayerState.likedSongs

    if (isLoading) {
        LoadingScreen()
    } else {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            if (maxWidth < 700.dp) {
                LikedPlaylistNarrowLayout(songs, colorScheme)
            } else {
                LikedPlaylistWideLayout(songs, colorScheme)
            }
        }
    }
}

@Composable
private fun LikedPlaylistWideLayout(
    songs: List<SongItem>,
    colorScheme: ColorScheme,
) {
    Row(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalArrangement = Arrangement.spacedBy(48.dp),
    ) {
        // Left Panel - Playlist Art and Info
        Column(
            modifier = Modifier.width(320.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            // Back Button
            IconButton(onClick = { PlaylistAlbumState.selectedLocalPlaylist = null }, modifier = Modifier.size(40.dp)) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
            }

            Spacer(Modifier.height(24.dp))

            // Playlist Artwork
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .shadow(
                            elevation = 24.dp,
                            shape = RoundedCornerShape(12.dp),
                            spotColor = colorScheme.error.copy(alpha = 0.3f),
                        ).clip(RoundedCornerShape(12.dp))
                        .background(colorScheme.error),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Favorite,
                    contentDescription = null,
                    modifier = Modifier.size(80.dp),
                    tint = Color.White,
                )
            }

            Spacer(Modifier.height(24.dp))

            // Playlist Type Label
            Text(
                text = "PLAYLIST",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                letterSpacing =
                    androidx.compose.ui.unit
                        .TextUnit(1.2f, androidx.compose.ui.unit.TextUnitType.Sp),
            )

            Spacer(Modifier.height(8.dp))

            // Playlist Title
            Text(
                text = "Liked Songs",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(8.dp))

            // Playlist Description
            Text(
                text = "Your favorite songs",
                style = MaterialTheme.typography.titleMedium,
                color = colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(Modifier.height(12.dp))

            // Playlist Details
            Text(
                text = "${songs.size} song${if (songs.size != 1) "s" else ""}",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )

            Spacer(Modifier.height(32.dp))

            // Action Buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Play Button - Primary, larger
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

                // Shuffle Button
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

        // Right Panel - Track List
        if (songs.isEmpty()) {
            EmptyState(
                icon = Icons.Filled.Favorite,
                message = "No liked songs",
                hint = "Songs you like will appear here.\nTap the heart icon on any song to add it to your liked songs.",
                colorScheme = colorScheme,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentPadding = PaddingValues(top = 84.dp, bottom = 32.dp), // Align with artwork
            ) {
                itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                    PlaylistTrackRowDesktop(index, song, songs, colorScheme, songs.size)
                }
            }
        }
    }
}

@Composable
private fun LikedPlaylistNarrowLayout(
    songs: List<SongItem>,
    colorScheme: ColorScheme,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp)) {
        item(key = "compact_header") {
            IconButton(onClick = { PlaylistAlbumState.selectedLocalPlaylist = null }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
            }
            Spacer(Modifier.height(16.dp))

            Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), verticalAlignment = Alignment.Bottom) {
                // Playlist thumbnail
                Box(
                    modifier =
                        Modifier
                            .size(160.dp)
                            .shadow(16.dp, RoundedCornerShape(8.dp))
                            .clip(RoundedCornerShape(8.dp))
                            .background(colorScheme.error),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Favorite,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                        tint = Color.White,
                    )
                }
                Spacer(Modifier.width(20.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Liked Songs",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${songs.size} song${if (songs.size != 1) "s" else ""}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(16.dp))

                    // Play button for compact view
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

        if (songs.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Filled.Favorite,
                    message = "No liked songs",
                    hint = "Songs you like will appear here.\nTap the heart icon on any song to add it to your liked songs.",
                    colorScheme = colorScheme,
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                )
            }
        } else {
            itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                PlaylistTrackRowCompact(index, song, songs, colorScheme, songs.size)
            }
        }
    }
}

@Composable
private fun PlaylistTrackRowDesktop(
    index: Int,
    song: SongItem,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    totalCount: Int,
) {
    val isCurrentTrack = PlayerState.currentTrack?.id == song.id

    // Determine card position for connected layout
    val isFirst = index == 0
    val isLast = index == totalCount - 1
    val isSingle = totalCount == 1

    // Determine card shape based on position
    val cardShape =
        when {
            isSingle -> RoundedCornerShape(8.dp)
            isFirst -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
            isLast -> RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            else -> RoundedCornerShape(0.dp) // Middle items have no rounded corners
        }

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = if (isSingle) 2.dp else 0.dp)
                .clickable { PlayerState.playTrack(song, songs) },
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Album art with indicator
            Box {
                AsyncImage(
                    url = song.thumbnail ?: "https://img.youtube.com/vi/${song.id}/maxresdefault.jpg",
                    modifier =
                        Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(4.dp)),
                )
                if (isCurrentTrack) {
                    Box(
                        modifier =
                            Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        com.metrolist.composeApp.ui.components.NowPlayingBars(
                            PlayerState.isPlaying,
                            Color.White,
                            Modifier.size(24.dp),
                        )
                    }
                }
            }

            Spacer(Modifier.width(16.dp))

            // Song info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isCurrentTrack) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isCurrentTrack) colorScheme.primary else colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (song.artists.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = song.artists.joinToString { it.name },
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
                    modifier = Modifier.widthIn(min = 48.dp),
                )
            }
        }
    }
}

@Composable
private fun PlaylistTrackRowCompact(
    index: Int,
    song: SongItem,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    totalCount: Int,
) {
    val isCurrentTrack = PlayerState.currentTrack?.id == song.id

    // Determine card position for connected layout
    val isFirst = index == 0
    val isLast = index == totalCount - 1
    val isSingle = totalCount == 1

    // Determine card shape based on position
    val cardShape =
        when {
            isSingle -> RoundedCornerShape(8.dp)
            isFirst -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
            isLast -> RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            else -> RoundedCornerShape(0.dp) // Middle items have no rounded corners
        }

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = if (isSingle) 2.dp else 0.dp)
                .clickable { PlayerState.playTrack(song, songs) },
        shape = cardShape,
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Album art with indicator
            Box {
                AsyncImage(
                    url = song.thumbnail ?: "https://img.youtube.com/vi/${song.id}/maxresdefault.jpg",
                    modifier =
                        Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(4.dp)),
                )
                if (isCurrentTrack) {
                    Box(
                        modifier =
                            Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        com.metrolist.composeApp.ui.components.NowPlayingBars(
                            PlayerState.isPlaying,
                            Color.White,
                            Modifier.size(24.dp),
                        )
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
                Spacer(Modifier.height(2.dp))
                Text(
                    text = song.artists.joinToString { it.name },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Duration
            if (song.duration != null) {
                Text(
                    text = formatDuration(song.duration!!),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.widthIn(min = 48.dp),
                    textAlign = TextAlign.End,
                )
            }
        }
    }
}

private fun formatDuration(seconds: Long): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return "%d:%02d".format(mins, secs)
}

private fun formatFileSize(bytes: Long?): String =
    try {
        val safeBytes = bytes ?: 0L
        when {
            safeBytes <= 0 -> {
                "0 B"
            }

            safeBytes < 1024 -> {
                "$safeBytes B"
            }

            safeBytes < 1024 * 1024 -> {
                val kb = safeBytes.toDouble() / 1024.0
                "%.1f KB".format(kb)
            }

            safeBytes < 1024 * 1024 * 1024 -> {
                val mb = safeBytes.toDouble() / (1024.0 * 1024.0)
                "%.1f MB".format(mb)
            }

            else -> {
                val gb = safeBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
                "%.1f GB".format(gb)
            }
        }
    } catch (e: Exception) {
        println("Error formatting file size: ${e.message}")
        "Unknown"
    }

// ──────────────────────────────────────────────────────────── My Top 50 ──

@Composable
private fun TopPlaylistScreen(colorScheme: ColorScheme) {
    val stats = PlayerState.topSongs
    val songs =
        stats.map { stat ->
            SongItem(
                id = stat.songId,
                title = stat.title,
                artists =
                    stat.artists.split(", ").map { name ->
                        com.metrolist.shared.model
                            .ArtistTiny(id = null, name = name)
                    },
                thumbnail = stat.thumbnailUrl ?: "https://img.youtube.com/vi/${stat.songId}/maxresdefault.jpg",
                duration = null,
                album = null,
            )
        }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < 700.dp) {
            TopPlaylistNarrowLayout(stats, songs, colorScheme)
        } else {
            TopPlaylistWideLayout(stats, songs, colorScheme)
        }
    }
}

@Composable
private fun TopPlaylistWideLayout(
    stats: List<HistoryStat>,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
) {
    Box(Modifier.fillMaxSize()) {
        Row(
            modifier =
                Modifier
                    .widthIn(max = 1360.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .align(Alignment.TopCenter)
                    .padding(start = 48.dp, end = 48.dp, top = 28.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(56.dp),
        ) {
            // ── Left panel ───────────────────────────────────────────────
            Column(
                modifier =
                    Modifier
                        .width(220.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
            ) {
                IconButton(onClick = { PlaylistAlbumState.selectedLocalPlaylist = null }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
                }
                Spacer(Modifier.height(20.dp))

                // Playlist thumbnail
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .shadow(24.dp, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .background(colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Star,
                        null,
                        modifier = Modifier.size(64.dp),
                        tint = colorScheme.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.height(20.dp))

                Text(
                    "PLAYLIST",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    letterSpacing =
                        androidx.compose.ui.unit
                            .TextUnit(1f, androidx.compose.ui.unit.TextUnitType.Sp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "My Top 50",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "${songs.size} song${if (songs.size != 1) "s" else ""} • Based on your play history",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(20.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { if (songs.isNotEmpty()) PlayerState.playTrack(songs.first(), songs) },
                        modifier = Modifier.height(36.dp),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 20.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = {
                            if (songs.isNotEmpty()) {
                                val s = songs.shuffled()
                                PlayerState.playTrack(s.first(), s)
                            }
                        },
                        modifier = Modifier.height(36.dp),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // ── Right panel ──────────────────────────────────────────────
            if (songs.isEmpty()) {
                EmptyState(
                    icon = Icons.Outlined.Star,
                    message = "No songs yet",
                    hint = "Play some music to build your top 50.",
                    colorScheme = colorScheme,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentPadding = PaddingValues(bottom = 32.dp),
                ) {
                    item {
                        Spacer(Modifier.height(52.dp))
                    }
                    itemsIndexed(stats, key = { _, stat -> stat.songId }) { idx, stat ->
                        TopSongRow(
                            rank = idx + 1,
                            stat = stat,
                            colorScheme = colorScheme,
                            songs = songs,
                            useAlternateBackground = idx % 2 == 1,
                            totalCount = stats.size,
                            index = idx,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopPlaylistNarrowLayout(
    stats: List<HistoryStat>,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp)) {
        item {
            IconButton(onClick = { PlaylistAlbumState.selectedLocalPlaylist = null }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), verticalAlignment = Alignment.Bottom) {
                // Playlist thumbnail
                Box(
                    modifier =
                        Modifier
                            .size(160.dp)
                            .shadow(16.dp, RoundedCornerShape(8.dp))
                            .clip(RoundedCornerShape(8.dp))
                            .background(colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Star,
                        null,
                        modifier = Modifier.size(48.dp),
                        tint = colorScheme.onPrimaryContainer,
                    )
                }
                Spacer(Modifier.width(20.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "My Top 50",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${songs.size} song${if (songs.size != 1) "s" else ""}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { if (songs.isNotEmpty()) PlayerState.playTrack(songs.first(), songs) },
                            modifier = Modifier.height(36.dp),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                        ) {
                            Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = {
                                if (songs.isNotEmpty()) {
                                    val s = songs.shuffled()
                                    PlayerState.playTrack(s.first(), s)
                                }
                            },
                            modifier = Modifier.height(36.dp),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        if (songs.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Star,
                    message = "No songs yet",
                    hint = "Play some music to build your top 50.",
                    colorScheme = colorScheme,
                )
            }
        } else {
            itemsIndexed(stats, key = { _, stat -> stat.songId }) { idx, stat ->
                TopSongRow(
                    rank = idx + 1,
                    stat = stat,
                    colorScheme = colorScheme,
                    songs = songs,
                    useAlternateBackground = idx % 2 == 1,
                    totalCount = stats.size,
                    index = idx,
                )
            }
        }
    }
}

// ───────────────────────────────────────────────────────────── Downloaded ──

@Composable
private fun DownloadedPlaylistScreen(colorScheme: ColorScheme) {
    val downloadedFiles = LibraryState.downloadedFiles
    val songs = downloadedFiles.map { it.toSongItem() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < 700.dp) {
            if (songs.isEmpty()) {
                EmptyPlaylistNarrowLayout(
                    title = "Downloaded",
                    subtitle = "Songs saved for offline listening",
                    icon = Icons.Outlined.Download,
                    iconTint = colorScheme.onSecondaryContainer,
                    iconBackground = colorScheme.secondaryContainer,
                    emptyMessage = "No downloaded songs",
                    emptyHint = "Download support is now available!\nClick the download button on any song to save it for offline playback.",
                    colorScheme = colorScheme,
                )
            } else {
                DownloadedPlaylistNarrowLayout(songs, colorScheme)
            }
        } else {
            if (songs.isEmpty()) {
                EmptyPlaylistWideLayout(
                    title = "Downloaded",
                    subtitle = "Songs saved for offline listening",
                    icon = Icons.Outlined.Download,
                    iconTint = colorScheme.onSecondaryContainer,
                    iconBackground = colorScheme.secondaryContainer,
                    emptyMessage = "No downloaded songs",
                    emptyHint = "Download support is now available!\nClick the download button on any song to save it for offline playback.",
                    colorScheme = colorScheme,
                )
            } else {
                DownloadedPlaylistWideLayout(songs, colorScheme)
            }
        }
    }
}

@Composable
private fun DownloadedPlaylistWideLayout(
    songs: List<SongItem>,
    colorScheme: ColorScheme,
) {
    Box(Modifier.fillMaxSize()) {
        Row(
            modifier =
                Modifier
                    .widthIn(max = 1360.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .align(Alignment.TopCenter)
                    .padding(start = 48.dp, end = 48.dp, top = 28.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(56.dp),
        ) {
            // ── Left panel ───────────────────────────────────────────────
            Column(
                modifier =
                    Modifier
                        .width(220.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
            ) {
                IconButton(onClick = { PlaylistAlbumState.selectedLocalPlaylist = null }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
                }
                Spacer(Modifier.height(20.dp))

                // Playlist thumbnail
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .shadow(24.dp, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .background(colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Download,
                        null,
                        modifier = Modifier.size(64.dp),
                        tint = colorScheme.onSecondaryContainer,
                    )
                }
                Spacer(Modifier.height(20.dp))

                Text(
                    "PLAYLIST",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    letterSpacing =
                        androidx.compose.ui.unit
                            .TextUnit(1f, androidx.compose.ui.unit.TextUnitType.Sp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Downloaded Songs",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "${songs.size} song${if (songs.size != 1) "s" else ""} • Available offline",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(20.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { if (songs.isNotEmpty()) PlayerState.playTrack(songs.first(), songs) },
                        modifier = Modifier.height(36.dp),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 20.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = {
                            if (songs.isNotEmpty()) {
                                val s = songs.shuffled()
                                PlayerState.playTrack(s.first(), s)
                            }
                        },
                        modifier = Modifier.height(36.dp),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(18.dp))
                    }
                }
            }

            // ── Right panel ──────────────────────────────────────────────
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                item {
                    Spacer(Modifier.height(52.dp))
                }
                itemsIndexed(songs, key = { _, song -> song.id }) { idx, song ->
                    DownloadedSongRow(idx + 1, song, colorScheme, idx % 2 == 1, songs.size, idx)
                }
            }
        }
    }
}

@Composable
private fun DownloadedPlaylistNarrowLayout(
    songs: List<SongItem>,
    colorScheme: ColorScheme,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp)) {
        item {
            IconButton(onClick = { PlaylistAlbumState.selectedLocalPlaylist = null }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), verticalAlignment = Alignment.Bottom) {
                // Playlist thumbnail
                Box(
                    modifier =
                        Modifier
                            .size(160.dp)
                            .shadow(16.dp, RoundedCornerShape(8.dp))
                            .clip(RoundedCornerShape(8.dp))
                            .background(colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.Download,
                        null,
                        modifier = Modifier.size(48.dp),
                        tint = colorScheme.onSecondaryContainer,
                    )
                }
                Spacer(Modifier.width(20.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Downloaded Songs",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${songs.size} song${if (songs.size != 1) "s" else ""}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { if (songs.isNotEmpty()) PlayerState.playTrack(songs.first(), songs) },
                            modifier = Modifier.height(36.dp),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                        ) {
                            Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = {
                                if (songs.isNotEmpty()) {
                                    val s = songs.shuffled()
                                    PlayerState.playTrack(s.first(), s)
                                }
                            },
                            modifier = Modifier.height(36.dp),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        if (songs.isEmpty()) {
            item {
                EmptyState(
                    icon = Icons.Outlined.Download,
                    message = "No downloaded songs",
                    hint = "Download support is now available!\nClick the download button on any song to save it for offline playback.",
                    colorScheme = colorScheme,
                )
            }
        } else {
            itemsIndexed(songs, key = { _, song -> song.id }) { idx, song ->
                DownloadedSongRow(idx + 1, song, colorScheme, idx % 2 == 1, songs.size, idx)
            }
        }
    }
}

@Composable
private fun DownloadedSongRow(
    rank: Int,
    song: SongItem,
    colorScheme: ColorScheme,
    useAlternateBackground: Boolean,
    totalCount: Int,
    index: Int,
) {
    val isCurrentTrack = PlayerState.currentTrack?.id == song.id

    // Determine card position for connected layout
    val isFirst = index == 0
    val isLast = index == totalCount - 1
    val isSingle = totalCount == 1

    // Determine card shape based on position
    val cardShape =
        when {
            isSingle -> RoundedCornerShape(8.dp)
            isFirst -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
            isLast -> RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            else -> RoundedCornerShape(0.dp) // Middle items have no rounded corners
        }

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = if (isSingle) 2.dp else 0.dp)
                .clickable { PlayerState.playTrack(song, LibraryState.downloadedFiles.map { it.toSongItem() }) },
        colors =
            CardDefaults.cardColors(
                containerColor =
                    if (useAlternateBackground) {
                        colorScheme.secondaryContainer // Use secondaryContainer for better contrast
                    } else {
                        colorScheme.surface // Keep surface for regular cards
                    },
            ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = cardShape,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                AsyncImage(
                    url = song.thumbnail ?: "https://img.youtube.com/vi/${song.id}/maxresdefault.jpg",
                    modifier =
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    shape = RoundedCornerShape(4.dp),
                )
                if (isCurrentTrack) {
                    Box(
                        modifier =
                            Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        com.metrolist.composeApp.ui.components.NowPlayingBars(
                            PlayerState.isPlaying,
                            Color.White,
                            Modifier.size(20.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    song.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrentTrack) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isCurrentTrack) colorScheme.primary else colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (song.artists.isNotEmpty()) {
                    Text(
                        song.artists.joinToString(", ") { it.name },
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Icon(
                Icons.Outlined.Download,
                contentDescription = "Downloaded",
                tint = colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

// ────────────────────────────────────────────────────────────────── Cached ──

// Helper function to safely convert CachedSongEntry to SongItem with proper thumbnail handling
private fun CachedSongEntry.toSafeSongItem(): SongItem {
    val safeThumbnail =
        try {
            thumbnailPath?.let { path ->
                println("Processing thumbnail path: $path")
                val file = java.io.File(path)
                when {
                    file.exists() && file.length() > 0 -> {
                        // Convert to URI safely
                        try {
                            val uri = file.toURI().toString()
                            println("Successfully converted thumbnail to URI: $uri")
                            uri
                        } catch (e: Exception) {
                            println("Error converting thumbnail path to URI: ${e.message}")
                            null
                        }
                    }

                    else -> {
                        println(
                            "Thumbnail file doesn't exist or is empty: $path (exists: ${file.exists()}, size: ${if (file.exists()) {
                                file
                                    .length()
                            } else {
                                "N/A"
                            }})",
                        )
                        null
                    }
                }
            }
        } catch (e: Exception) {
            println("Error processing thumbnail for ${this.songId}: ${e.message}")
            null
        }

    println("Final thumbnail URL for ${this.songId}: $safeThumbnail")

    return SongItem(
        id = songId,
        title = title,
        artists =
            listOf(
                com.metrolist.shared.model
                    .ArtistTiny(id = null, name = artist),
            ),
        thumbnail = safeThumbnail,
        duration = null,
        album = null,
    )
}

// Helper function to safely get cached songs with better error handling
private fun getSafeCachedSongs(): List<CachedSongEntry> =
    try {
        println("Attempting to get cached songs...")
        SongCacheManager.getCachedSongs()
    } catch (e: Exception) {
        println("Failed to get cached songs, error: ${e.message}")
        when (e.message?.contains("Long")) {
            true -> {
                println("Long type conversion error detected. This might be due to corrupted cache data.")
                // Return empty list to prevent crash
                emptyList()
            }

            else -> {
                println("General error in cache loading: ${e.javaClass.simpleName}")
                e.printStackTrace()
                emptyList()
            }
        }
    }

@Composable
private fun CachedPlaylistScreen(colorScheme: ColorScheme) {
    val cachedEntries = remember { getSafeCachedSongs() }
    val songs =
        cachedEntries.mapIndexedNotNull { index, entry ->
            try {
                println("Converting entry $index: ${entry.songId} - ${entry.title}")
                println(
                    "Entry details - fileSize: ${entry.fileSize}, cachedAt: ${entry.cachedAt}, thumbnailPath: ${entry.thumbnailPath}",
                )
                val songItem = entry.toSafeSongItem()
                println("Successfully converted entry $index")
                songItem
            } catch (e: Exception) {
                println("Error converting cached entry $index (${entry.songId}): ${e.message}")
                e.printStackTrace()
                null
            }
        }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < 700.dp) {
            if (songs.isEmpty()) {
                EmptyPlaylistNarrowLayout(
                    title = "Cached",
                    subtitle = "Songs cached while streaming",
                    icon = Icons.Outlined.OfflinePin,
                    iconTint = colorScheme.onTertiaryContainer,
                    iconBackground = colorScheme.tertiaryContainer,
                    emptyMessage = "No cached songs",
                    emptyHint = "Songs cached as a side effect of playback will appear here.",
                    colorScheme = colorScheme,
                )
            } else {
                CachedPlaylistNarrowLayout(cachedEntries, songs, colorScheme)
            }
        } else {
            if (songs.isEmpty()) {
                EmptyPlaylistWideLayout(
                    title = "Cached",
                    subtitle = "Songs cached while streaming",
                    icon = Icons.Outlined.OfflinePin,
                    iconTint = colorScheme.onTertiaryContainer,
                    iconBackground = colorScheme.tertiaryContainer,
                    emptyMessage = "No cached songs",
                    emptyHint = "Songs cached as a side effect of playback will appear here.",
                    colorScheme = colorScheme,
                )
            } else {
                CachedPlaylistWideLayout(cachedEntries, songs, colorScheme)
            }
        }
    }
}

@Composable
private fun CachedPlaylistWideLayout(
    cachedEntries: List<CachedSongEntry>,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
) {
    Box(Modifier.fillMaxSize()) {
        Row(
            modifier =
                Modifier
                    .widthIn(max = 1360.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .align(Alignment.TopCenter)
                    .padding(start = 48.dp, end = 48.dp, top = 28.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(56.dp),
        ) {
            Column(
                modifier =
                    Modifier
                        .width(220.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
            ) {
                IconButton(onClick = { PlaylistAlbumState.selectedLocalPlaylist = null }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
                }
                Spacer(Modifier.height(20.dp))

                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .shadow(24.dp, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .background(colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.OfflinePin,
                        null,
                        modifier = Modifier.size(64.dp),
                        tint = colorScheme.onTertiaryContainer,
                    )
                }
                Spacer(Modifier.height(20.dp))

                Text(
                    "PLAYLIST",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    letterSpacing =
                        androidx.compose.ui.unit
                            .TextUnit(1f, androidx.compose.ui.unit.TextUnitType.Sp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Cached Songs",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                val cacheSizeMB = String.format("%.1f", SongCacheManager.getCacheSizeMB().toDouble())
                Text(
                    "${songs.size} song${if (songs.size != 1) "s" else ""} • $cacheSizeMB MB cached",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(20.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { if (songs.isNotEmpty()) PlayerState.playTrack(songs.first(), songs) },
                        modifier = Modifier.height(36.dp),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 20.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Play", style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = {
                            if (songs.isNotEmpty()) {
                                val s = songs.shuffled()
                                PlayerState.playTrack(s.first(), s)
                            }
                        },
                        modifier = Modifier.height(36.dp),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 14.dp),
                    ) {
                        Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(18.dp))
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                item {
                    Spacer(Modifier.height(52.dp))
                }
                itemsIndexed(songs, key = { _, song -> song.id }) { idx, song ->
                    CachedSongRow(idx + 1, cachedEntries[idx], song, colorScheme, idx % 2 == 1, songs.size, idx)
                }
            }
        }
    }
}

@Composable
private fun CachedPlaylistNarrowLayout(
    cachedEntries: List<CachedSongEntry>,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp)) {
        item {
            IconButton(onClick = { PlaylistAlbumState.selectedLocalPlaylist = null }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), verticalAlignment = Alignment.Bottom) {
                Box(
                    modifier =
                        Modifier
                            .size(160.dp)
                            .shadow(16.dp, RoundedCornerShape(8.dp))
                            .clip(RoundedCornerShape(8.dp))
                            .background(colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.OfflinePin,
                        null,
                        modifier = Modifier.size(48.dp),
                        tint = colorScheme.onTertiaryContainer,
                    )
                }
                Spacer(Modifier.width(20.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "Cached Songs",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    val cacheSizeMB = String.format("%.1f", SongCacheManager.getCacheSizeMB().toDouble())
                    Text(
                        "${songs.size} song${if (songs.size != 1) "s" else ""} • $cacheSizeMB MB",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { if (songs.isNotEmpty()) PlayerState.playTrack(songs.first(), songs) },
                            modifier = Modifier.height(36.dp),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 16.dp),
                        ) {
                            Icon(Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play", style = MaterialTheme.typography.labelLarge)
                        }
                        OutlinedButton(
                            onClick = {
                                if (songs.isNotEmpty()) {
                                    val s = songs.shuffled()
                                    PlayerState.playTrack(s.first(), s)
                                }
                            },
                            modifier = Modifier.height(36.dp),
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                        ) {
                            Icon(Icons.Default.Shuffle, null, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
        itemsIndexed(songs, key = { _, song -> song.id }) { idx, song ->
            CachedSongRow(idx + 1, cachedEntries[idx], song, colorScheme, idx % 2 == 1, songs.size, idx)
        }
    }
}

@Composable
private fun CachedSongRow(
    rank: Int,
    cachedEntry: CachedSongEntry,
    song: SongItem,
    colorScheme: ColorScheme,
    useAlternateBackground: Boolean,
    totalCount: Int,
    index: Int,
) {
    val isCurrentTrack = PlayerState.currentTrack?.id == song.id

    // Determine card position for connected layout
    val isFirst = index == 0
    val isLast = index == totalCount - 1
    val isSingle = totalCount == 1

    // Determine card shape based on position
    val cardShape =
        when {
            isSingle -> RoundedCornerShape(8.dp)
            isFirst -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
            isLast -> RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            else -> RoundedCornerShape(0.dp) // Middle items have no rounded corners
        }

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = if (isSingle) 2.dp else 0.dp)
                .clickable {
                    try {
                        val cachedSongs = getSafeCachedSongs()
                        val songItems =
                            cachedSongs.mapNotNull {
                                try {
                                    it.toSafeSongItem()
                                } catch (e: Exception) {
                                    null
                                }
                            }
                        PlayerState.playTrack(song, songItems)
                    } catch (e: Exception) {
                        println("Error playing cached track: ${e.message}")
                    }
                },
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = cardShape,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box {
                AsyncImage(
                    url = song.thumbnail?.takeIf { it.isNotBlank() } ?: "",
                    modifier =
                        Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(4.dp)),
                    shape = RoundedCornerShape(4.dp),
                )
                if (isCurrentTrack) {
                    Box(
                        modifier =
                            Modifier
                                .matchParentSize()
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color.Black.copy(alpha = 0.4f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        com.metrolist.composeApp.ui.components.NowPlayingBars(
                            PlayerState.isPlaying,
                            Color.White,
                            Modifier.size(20.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    song.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (isCurrentTrack) FontWeight.SemiBold else FontWeight.Medium,
                    color = if (isCurrentTrack) colorScheme.primary else colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (song.artists.isNotEmpty()) {
                    Text(
                        song.artists.joinToString(", ") { it.name },
                        style = MaterialTheme.typography.bodySmall,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Text(
                try {
                    formatFileSize(cachedEntry.fileSize)
                } catch (e: Exception) {
                    println("Error displaying file size for ${cachedEntry.songId}: ${e.message}")
                    "Unknown size"
                },
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

// ────────────────────────────────────────────────────────────────── Uploaded ──

@Composable
private fun UploadedPlaylistScreen(colorScheme: ColorScheme) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < 700.dp) {
            EmptyPlaylistNarrowLayout(
                title = "Uploaded",
                subtitle = "Songs you've uploaded to YouTube Music",
                icon = Icons.Outlined.CloudUpload,
                iconTint = colorScheme.onSurfaceVariant,
                iconBackground = colorScheme.surfaceVariant,
                emptyMessage = "No uploaded songs",
                emptyHint = "Songs you upload to YouTube Music will appear here.\nRequires YouTube Music Premium.",
                colorScheme = colorScheme,
            )
        } else {
            EmptyPlaylistWideLayout(
                title = "Uploaded",
                subtitle = "Songs you've uploaded to YouTube Music",
                icon = Icons.Outlined.CloudUpload,
                iconTint = colorScheme.onSurfaceVariant,
                iconBackground = colorScheme.surfaceVariant,
                emptyMessage = "No uploaded songs",
                emptyHint = "Songs you upload to YouTube Music will appear here.\nRequires YouTube Music Premium.",
                colorScheme = colorScheme,
            )
        }
    }
}

// ─────────────────────────────────────────────────────── Shared components ──

@Composable
private fun EmptyPlaylistWideLayout(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    emptyMessage: String,
    emptyHint: String,
    colorScheme: ColorScheme,
) {
    Box(Modifier.fillMaxSize()) {
        Row(
            modifier =
                Modifier
                    .widthIn(max = 1360.dp)
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .align(Alignment.TopCenter)
                    .padding(start = 48.dp, end = 48.dp, top = 28.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(56.dp),
        ) {
            // ── Left panel ───────────────────────────────────────────────
            Column(
                modifier =
                    Modifier
                        .width(220.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
            ) {
                IconButton(onClick = { PlaylistAlbumState.selectedLocalPlaylist = null }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
                }
                Spacer(Modifier.height(20.dp))

                // Playlist thumbnail
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .shadow(24.dp, RoundedCornerShape(12.dp))
                            .clip(RoundedCornerShape(12.dp))
                            .background(iconBackground),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        icon,
                        null,
                        modifier = Modifier.size(64.dp),
                        tint = iconTint,
                    )
                }
                Spacer(Modifier.height(20.dp))

                Text(
                    "PLAYLIST",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                    letterSpacing =
                        androidx.compose.ui.unit
                            .TextUnit(1f, androidx.compose.ui.unit.TextUnitType.Sp),
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // ── Right panel ──────────────────────────────────────────────
            EmptyState(
                icon = icon,
                message = emptyMessage,
                hint = emptyHint,
                colorScheme = colorScheme,
                modifier = Modifier.weight(1f).fillMaxHeight(),
            )
        }
    }
}

@Composable
private fun EmptyPlaylistNarrowLayout(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconTint: Color,
    iconBackground: Color,
    emptyMessage: String,
    emptyHint: String,
    colorScheme: ColorScheme,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp)) {
        item {
            IconButton(onClick = { PlaylistAlbumState.selectedLocalPlaylist = null }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
            }
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), verticalAlignment = Alignment.Bottom) {
                // Playlist thumbnail
                Box(
                    modifier =
                        Modifier
                            .size(160.dp)
                            .shadow(16.dp, RoundedCornerShape(8.dp))
                            .clip(RoundedCornerShape(8.dp))
                            .background(iconBackground),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        icon,
                        null,
                        modifier = Modifier.size(48.dp),
                        tint = iconTint,
                    )
                }
                Spacer(Modifier.width(20.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            EmptyState(
                icon = icon,
                message = emptyMessage,
                hint = emptyHint,
                colorScheme = colorScheme,
            )
        }
    }
}

@Composable
private fun EmptyState(
    icon: ImageVector,
    message: String,
    hint: String,
    colorScheme: ColorScheme,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(32.dp),
        ) {
            Icon(
                icon,
                null,
                modifier = Modifier.size(52.dp),
                tint = colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                message,
                style = MaterialTheme.typography.titleMedium,
                color = colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                hint,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun TopSongRow(
    rank: Int,
    stat: HistoryStat,
    colorScheme: ColorScheme,
    songs: List<SongItem>,
    useAlternateBackground: Boolean,
    totalCount: Int,
    index: Int,
) {
    // Determine card position for connected layout
    val isFirst = index == 0
    val isLast = index == totalCount - 1
    val isSingle = totalCount == 1

    // Determine card shape based on position
    val cardShape =
        when {
            isSingle -> RoundedCornerShape(8.dp)
            isFirst -> RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 0.dp, bottomEnd = 0.dp)
            isLast -> RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp, bottomStart = 8.dp, bottomEnd = 8.dp)
            else -> RoundedCornerShape(0.dp) // Middle items have no rounded corners
        }

    Card(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = if (isSingle) 2.dp else 0.dp)
                .clickable { PlayerState.playTrack(songs[rank - 1], songs) },
        colors = CardDefaults.cardColors(containerColor = colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        shape = cardShape,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "$rank",
                style = MaterialTheme.typography.bodyMedium,
                color = colorScheme.onSurfaceVariant,
                modifier = Modifier.width(32.dp),
            )
            AsyncImage(
                url = stat.thumbnailUrl ?: "https://img.youtube.com/vi/${stat.songId}/maxresdefault.jpg",
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(4.dp)),
                shape = RoundedCornerShape(4.dp),
            )
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    stat.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stat.artists,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                "${stat.playCount}",
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}
