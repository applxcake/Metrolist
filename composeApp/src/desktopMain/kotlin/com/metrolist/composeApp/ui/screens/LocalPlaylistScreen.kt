/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.ui.screens

import com.metrolist.composeApp.state.PlayerState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.OfflinePin
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.state.PlaylistAlbumState
import com.metrolist.composeApp.state.LibraryState
import com.metrolist.composeApp.state.HomeState
import com.metrolist.composeApp.ui.components.AsyncImage
import com.metrolist.composeApp.ui.components.NowPlayingBars
import com.metrolist.composeApp.ui.components.PlayerMenuPanel
import com.metrolist.composeApp.ui.components.SongContextMenu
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
    var ytmSongs by remember { mutableStateOf<List<SongItem>?>(null) }
    var isLoading by remember { mutableStateOf(false) }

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
                    val distinctSongs = songs.distinctBy { it.id }
                    ytmSongs = distinctSongs
                    PlayerState.likedSongs = distinctSongs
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
        LocalPlaylistLayout(
            title = "Liked Songs",
            subtitle = "Your favorite songs",
            icon = Icons.Filled.Favorite,
            iconBackground = colorScheme.error,
            songs = songs,
            colorScheme = colorScheme,
            emptyMessage = "No liked songs",
            emptyHint = "Songs you like will appear here.\nTap the heart icon on any song to add it to your liked songs."
        )
    }
}

// ──────────────────────────────────────────────────────────── My Top 50 ──

@Composable
private fun TopPlaylistScreen(colorScheme: ColorScheme) {
    val stats = PlayerState.topSongs
    val songs = stats.map { stat ->
        SongItem(
            id = stat.songId,
            title = stat.title,
            artists = stat.artists.split(", ").map { name ->
                com.metrolist.shared.model.ArtistTiny(id = null, name = name)
            },
            thumbnail = stat.thumbnailUrl ?: "https://img.youtube.com/vi/${stat.songId}/maxresdefault.jpg",
            duration = null,
            album = null,
        )
    }

    LocalPlaylistLayout(
        title = "My Top 50",
        subtitle = "Based on your play history",
        icon = Icons.Outlined.Star,
        iconBackground = colorScheme.primaryContainer,
        iconTint = colorScheme.onPrimaryContainer,
        songs = songs,
        colorScheme = colorScheme,
        emptyMessage = "No songs yet",
        emptyHint = "Play some music to build your top 50.",
        extraInfoProvider = { index, _ ->
            val playCount = stats.getOrNull(index)?.playCount
            if (playCount != null) {
                Text(
                    text = "$playCount",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(32.dp)
                )
            }
        }
    )
}

// ───────────────────────────────────────────────────────────── Downloaded ──

@Composable
private fun DownloadedPlaylistScreen(colorScheme: ColorScheme) {
    val downloadedFiles = LibraryState.downloadedFiles
    val songs = downloadedFiles.map { it.toSongItem() }

    LocalPlaylistLayout(
        title = "Downloaded Songs",
        subtitle = "Available offline",
        icon = Icons.Outlined.Download,
        iconBackground = colorScheme.secondaryContainer,
        iconTint = colorScheme.onSecondaryContainer,
        songs = songs,
        colorScheme = colorScheme,
        emptyMessage = "No downloaded songs",
        emptyHint = "Download support is now available!\nClick the download button on any song to save it for offline playback.",
        extraInfoProvider = { _, _ ->
            Icon(
                Icons.Outlined.Download,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
    )
}

// ────────────────────────────────────────────────────────────────── Cached ──

@Composable
private fun CachedPlaylistScreen(colorScheme: ColorScheme) {
    val cachedEntries = remember { getSafeCachedSongs() }
    val songs = cachedEntries.mapNotNull { it.toSafeSongItem() }

    val cacheSizeMB = String.format("%.1f", SongCacheManager.getCacheSizeMB().toDouble())

    LocalPlaylistLayout(
        title = "Cached Songs",
        subtitle = "$cacheSizeMB MB cached while streaming",
        icon = Icons.Outlined.OfflinePin,
        iconBackground = colorScheme.tertiaryContainer,
        iconTint = colorScheme.onTertiaryContainer,
        songs = songs,
        colorScheme = colorScheme,
        emptyMessage = "No cached songs",
        emptyHint = "Songs cached as a side effect of playback will appear here.",
        extraInfoProvider = { index, _ ->
            val fileSize = cachedEntries.getOrNull(index)?.fileSize
            if (fileSize != null) {
                Text(
                    text = formatFileSize(fileSize),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    textAlign = TextAlign.End,
                )
            }
        }
    )
}

// ────────────────────────────────────────────────────────────────── Uploaded ──

@Composable
private fun UploadedPlaylistScreen(colorScheme: ColorScheme) {
    LocalPlaylistLayout(
        title = "Uploaded Songs",
        subtitle = "Songs you've uploaded to YouTube Music",
        icon = Icons.Outlined.CloudUpload,
        iconBackground = colorScheme.surfaceVariant,
        iconTint = colorScheme.onSurfaceVariant,
        songs = emptyList(),
        colorScheme = colorScheme,
        emptyMessage = "No uploaded songs",
        emptyHint = "Songs you upload to YouTube Music will appear here.\nRequires YouTube Music Premium."
    )
}

// ─────────────────────────────────────────────────────── Shared components ──

@Composable
private fun LocalPlaylistLayout(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBackground: Color,
    iconTint: Color = Color.White,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    emptyMessage: String,
    emptyHint: String,
    extraInfoProvider: @Composable (Int, SongItem) -> Unit = { _, _ -> }
) {
    val listState = HomeState.getLazyListState("local_${title.lowercase().replace(" ", "_")}")

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < 700.dp) {
            LocalPlaylistCompactLayout(title, subtitle, icon, iconBackground, iconTint, songs, colorScheme, emptyMessage, emptyHint, listState, extraInfoProvider)
        } else {
            LocalPlaylistDesktopLayout(title, subtitle, icon, iconBackground, iconTint, songs, colorScheme, emptyMessage, emptyHint, listState, extraInfoProvider)
        }
    }
}

@Composable
private fun LocalPlaylistDesktopLayout(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBackground: Color,
    iconTint: Color,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    emptyMessage: String,
    emptyHint: String,
    listState: androidx.compose.foundation.lazy.LazyListState,
    extraInfoProvider: @Composable (Int, SongItem) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().padding(horizontal = 48.dp, vertical = 24.dp), contentAlignment = Alignment.Center) {
        Surface(
            modifier = Modifier.fillMaxWidth().widthIn(max = 1600.dp),
            shape = RoundedCornerShape(24.dp),
            color = colorScheme.surface,
            tonalElevation = 1.dp,
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { PlaylistAlbumState.selectedLocalPlaylist = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
                    }
                }

                Spacer(Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(48.dp),
                ) {
                    // Left Panel
                    Column(
                        modifier = Modifier.weight(0.35f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(0.9f).aspectRatio(1f),
                            shape = RoundedCornerShape(16.dp),
                            color = iconBackground,
                            tonalElevation = 2.dp,
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(
                                    icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(120.dp),
                                    tint = iconTint,
                                )
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        Text(
                            title,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodyLarge,
                            color = colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )

                        Spacer(Modifier.height(8.dp))

                        Text(
                            "${songs.size} songs",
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
                                    Icon(Icons.Rounded.PlayArrow, "Play", tint = colorScheme.onPrimary, modifier = Modifier.size(24.dp))
                                    Text("Play", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colorScheme.onPrimary)
                                }
                            }

                            Surface(
                                onClick = { if (songs.isNotEmpty()) { val shuffled = songs.shuffled(); PlayerState.playTrack(shuffled[0], shuffled) } },
                                color = colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(28.dp),
                                modifier = Modifier.height(56.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 24.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Default.Shuffle, "Shuffle", tint = colorScheme.onSecondaryContainer, modifier = Modifier.size(24.dp))
                                    Text("Shuffle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colorScheme.onSecondaryContainer)
                                }
                            }

                            Surface(
                                onClick = { showMenu = true },
                                shape = CircleShape,
                                color = colorScheme.surfaceVariant,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.MoreVert, "Menu", tint = colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
                                }
                            }
                        }
                    }

                    // Right Panel
                    if (songs.isEmpty()) {
                        EmptyState(icon, emptyMessage, emptyHint, colorScheme, Modifier.weight(0.65f))
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.weight(0.65f).fillMaxHeight(),
                            contentPadding = PaddingValues(bottom = 32.dp),
                        ) {
                            itemsIndexed(songs, key = { index, song -> "${song.id}_$index" }) { index, song ->
                                LocalTrackRow(index, song, songs, colorScheme, false, extraInfoProvider)
                            }
                        }
                    }
                }
            }
        }

        if (showMenu) {
            PlayerMenuPanel(
                colorScheme = colorScheme,
                song = songs.firstOrNull(),
                onDismiss = { showMenu = false },
                onShowAddToPlaylistDialog = {
                    songs.firstOrNull()?.let { song ->
                        PlayerState.showAddToPlaylistSong = song
                        PlayerState.fetchUserPlaylists()
                    }
                    showMenu = false
                },
                onShowDetailsDialog = { showMenu = false },
                onShowSleepTimerDialog = { showMenu = false },
            )
        }
    }
}

@Composable
private fun LocalPlaylistCompactLayout(
    title: String,
    subtitle: String,
    icon: ImageVector,
    iconBackground: Color,
    iconTint: Color,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    emptyMessage: String,
    emptyHint: String,
    listState: androidx.compose.foundation.lazy.LazyListState,
    extraInfoProvider: @Composable (Int, SongItem) -> Unit
) {
    var showMenu by remember { mutableStateOf(false) }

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
                    IconButton(onClick = { PlaylistAlbumState.selectedLocalPlaylist = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
                    }
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Default.MoreVert, "Menu", tint = colorScheme.onSurface)
                    }
                }
                Spacer(Modifier.height(16.dp))

                Row(Modifier.fillMaxWidth().padding(bottom = 24.dp), verticalAlignment = Alignment.Bottom) {
                    Surface(
                        modifier = Modifier.size(160.dp).shadow(16.dp, RoundedCornerShape(8.dp)),
                        shape = RoundedCornerShape(8.dp),
                        color = iconBackground,
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                            Icon(icon, null, modifier = Modifier.size(64.dp), tint = iconTint)
                        }
                    }
                    Spacer(Modifier.width(20.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(4.dp))
                        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${songs.size} songs", style = MaterialTheme.typography.bodyMedium, color = colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(16.dp))
                        Surface(
                            onClick = { if (songs.isNotEmpty()) PlayerState.playTrack(songs[0], songs) },
                            color = colorScheme.primary,
                            shape = CircleShape,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                Icon(Icons.Filled.PlayArrow, "Play", tint = colorScheme.onPrimary, modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                }
            }
            if (songs.isEmpty()) {
                item { EmptyState(icon, emptyMessage, emptyHint, colorScheme, Modifier.fillMaxWidth().padding(top = 64.dp)) }
            } else {
                itemsIndexed(songs, key = { index, song -> "${song.id}_$index" }) { index, song ->
                    LocalTrackRow(index, song, songs, colorScheme, true, extraInfoProvider)
                }
            }
        }

        if (showMenu) {
            PlayerMenuPanel(
                colorScheme = colorScheme,
                song = songs.firstOrNull(),
                onDismiss = { showMenu = false },
                onShowAddToPlaylistDialog = {
                    songs.firstOrNull()?.let { song ->
                        PlayerState.showAddToPlaylistSong = song
                        PlayerState.fetchUserPlaylists()
                    }
                    showMenu = false
                },
                onShowDetailsDialog = { showMenu = false },
                onShowSleepTimerDialog = { showMenu = false },
            )
        }
    }
}

@Composable
private fun LocalTrackRow(
    index: Int,
    song: SongItem,
    songs: List<SongItem>,
    colorScheme: ColorScheme,
    isCompact: Boolean,
    extraInfo: @Composable (Int, SongItem) -> Unit
) {
    var showContextMenu by remember { mutableStateOf(false) }
    val isCurrentTrack by remember(song.id) { derivedStateOf { PlayerState.currentTrack?.id == song.id } }

    Box {
        Row(
            modifier = Modifier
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
            Box(modifier = Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                AsyncImage(
                    url = song.thumbnail ?: "https://img.youtube.com/vi/${song.id}/maxresdefault.jpg",
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(4.dp),
                )
                if (isCurrentTrack) {
                    Box(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(4.dp)).background(Color.Black.copy(alpha = 0.4f)), contentAlignment = Alignment.Center) {
                        NowPlayingBars(PlayerState.isPlaying, Color.White, Modifier.size(20.dp))
                    }
                }
            }

            Spacer(Modifier.width(16.dp))

            Column(Modifier.weight(1f)) {
                Text(song.title, style = MaterialTheme.typography.bodyLarge, fontWeight = if (isCurrentTrack) FontWeight.SemiBold else FontWeight.Normal, color = if (isCurrentTrack) colorScheme.primary else colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val artistNames by remember(song.artists) { derivedStateOf { song.artists.joinToString { it.name } } }
                Text(artistNames, style = MaterialTheme.typography.bodyMedium, color = colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            extraInfo(index, song)

            if (song.duration != null) {
                Spacer(Modifier.width(8.dp))
                Text(formatDuration(song.duration!!), style = MaterialTheme.typography.bodyMedium, color = colorScheme.onSurfaceVariant.copy(alpha = 0.6f), textAlign = TextAlign.End, modifier = Modifier.width(48.dp))
            }

            IconButton(onClick = { showContextMenu = true }, modifier = Modifier.size(if (isCompact) 40.dp else 32.dp)) {
                Icon(Icons.Default.MoreVert, "Menu", tint = colorScheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(if (isCompact) 20.dp else 18.dp))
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

private fun formatFileSize(bytes: Long): String =
    when {
        bytes < 1024 -> "$bytes B"
        bytes < 1024 * 1024 -> "%.1f KB".format(bytes.toDouble() / 1024.0)
        bytes < 1024 * 1024 * 1024 -> "%.1f MB".format(bytes.toDouble() / (1024.0 * 1024.0))
        else -> "%.1f GB".format(bytes.toDouble() / (1024.0 * 1024.0 * 1024.0))
    }

private fun getSafeCachedSongs(): List<CachedSongEntry> = try { SongCacheManager.getCachedSongs() } catch (e: Exception) { emptyList() }

private fun CachedSongEntry.toSafeSongItem(): SongItem? {
    val safeThumbnail = try {
        thumbnailPath?.let { path ->
            val file = java.io.File(path)
            if (file.exists() && file.length() > 0) file.toURI().toString() else null
        }
    } catch (e: Exception) { null }

    return SongItem(
        id = songId,
        title = title,
        artists = listOf(com.metrolist.shared.model.ArtistTiny(id = null, name = artist)),
        thumbnail = safeThumbnail,
        duration = null,
        album = null,
    )
}

@Composable
private fun EmptyState(icon: ImageVector, message: String, hint: String, colorScheme: ColorScheme, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(32.dp)) {
            Icon(icon, null, modifier = Modifier.size(52.dp), tint = colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
            Spacer(Modifier.height(14.dp))
            Text(message, style = MaterialTheme.typography.titleMedium, color = colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(hint, style = MaterialTheme.typography.bodySmall, color = colorScheme.onSurfaceVariant.copy(alpha = 0.65f), textAlign = TextAlign.Center)
        }
    }
}
