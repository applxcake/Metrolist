/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.desktop.state.PlayerState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.metrolist.shared.utils.formatDurationSeconds
import com.metrolist.shared.utils.formatFileSize
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.HomeState
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.NowPlayingBars
import com.metrolist.desktop.ui.components.PlayerMenuPanel
import com.metrolist.desktop.ui.components.SongContextMenu
import com.metrolist.desktop.ui.components.SongMetadataRow
import com.metrolist.desktop.utils.CachedSongEntry
import com.metrolist.desktop.utils.SongCacheManager
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.ui.components.LoadingScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.swing.JFileChooser
import javax.swing.filechooser.FileNameExtensionFilter

@Composable
fun LocalPlaylistScreen(
    type: String,
    colorScheme: ColorScheme,
) {
    when (type) {
        "liked" -> LikedPlaylistScreen(colorScheme)
        "top50" -> TopPlaylistScreen(colorScheme)
        "downloaded" -> DownloadedPlaylistScreen(colorScheme)
        "device" -> DevicePlaylistScreen(colorScheme)
        "cached" -> CachedPlaylistScreen(colorScheme)
        "uploaded" -> UploadedPlaylistScreen(colorScheme)
        else -> TopPlaylistScreen(colorScheme)
    }
}

@Composable
private fun DevicePlaylistScreen(colorScheme: ColorScheme) {
    var songs by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    val repository = remember { com.metrolist.desktop.data.LocalLibraryRepository() }

    LaunchedEffect(Unit) {
        songs = repository.getLocalSongs()
        isLoading = false
    }

    if (isLoading) {
        LoadingScreen()
    } else {
        LocalPlaylistLayout(
            title = "Device Files",
            subtitle = "Music on your PC",
            icon = MetrolistIcons.Outlined.LibraryMusic,
            iconBackground = colorScheme.secondaryContainer,
            iconTint = colorScheme.onSecondaryContainer,
            songs = songs,
            colorScheme = colorScheme,
            emptyMessage = "No local songs found",
            emptyHint = "Add music folders in settings to see your local files here."
        )
    }
}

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
            icon = MetrolistIcons.Filled.Favorite,
            iconBackground = colorScheme.error,
            songs = songs,
            colorScheme = colorScheme,
            emptyMessage = "No liked songs",
            emptyHint = "Songs you like will appear here.\nTap the heart icon on any song to add it to your liked songs."
        )
    }
}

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
        icon = MetrolistIcons.Outlined.Star,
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

@Composable
private fun DownloadedPlaylistScreen(colorScheme: ColorScheme) {
    val downloadedFiles = LibraryState.downloadedFiles
    val songs = downloadedFiles.map { it.toSongItem() }

    LocalPlaylistLayout(
        title = "Downloaded Songs",
        subtitle = "Available offline",
        icon = MetrolistIcons.Outlined.Download,
        iconBackground = colorScheme.secondaryContainer,
        iconTint = colorScheme.onSecondaryContainer,
        songs = songs,
        colorScheme = colorScheme,
        emptyMessage = "No downloaded songs",
        emptyHint = "Download support is now available!\nClick the download button on any song to save it for offline playback.",
        extraInfoProvider = { _, _ ->
            Icon(
                MetrolistIcons.Outlined.Download,
                contentDescription = null,
                tint = colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
    )
}

@Composable
private fun CachedPlaylistScreen(colorScheme: ColorScheme) {
    val cachedSongIds by SongCacheManager.cachedSongIds.collectAsState()
    val cachedEntries = remember(cachedSongIds) { getSafeCachedSongs() }
    val songs = cachedEntries.mapNotNull { it.toSafeSongItem() }

    val cacheSizeMB = String.format("%.1f", SongCacheManager.getCacheSizeMB().toDouble())

    LocalPlaylistLayout(
        title = "Cached Songs",
        subtitle = "$cacheSizeMB MB cached while streaming",
        icon = MetrolistIcons.Outlined.OfflinePin,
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

@Composable
private fun UploadedPlaylistScreen(colorScheme: ColorScheme) {
    val scope = rememberCoroutineScope()
    var songs by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isUploading by remember { mutableStateOf(false) }
    var uploadError by remember { mutableStateOf<String?>(null) }

    suspend fun refreshUploads() {
        songs = withContext(Dispatchers.IO) { GlobalYouTubeRepository.instance.getLibraryUploadSongs(limit = 500) }
    }

    LaunchedEffect(Unit) {
        isLoading = true
        refreshUploads()
        isLoading = false
    }

    if (isLoading) {
        LoadingScreen()
        return
    }

    LocalPlaylistLayout(
        title = "Uploaded Songs",
        subtitle = "Songs you've uploaded to YouTube Music",
        icon = MetrolistIcons.Outlined.CloudUpload,
        iconBackground = colorScheme.surfaceVariant,
        iconTint = colorScheme.onSurfaceVariant,
        songs = songs,
        colorScheme = colorScheme,
        emptyMessage = "No uploaded songs",
        emptyHint = uploadError ?: "Songs you upload to YouTube Music will appear here.",
        headerActionLabel = if (isUploading) "Uploading" else "Upload",
        headerActionIcon = MetrolistIcons.Outlined.CloudUpload,
        isHeaderActionLoading = isUploading,
        onHeaderAction = {
            val file = chooseUploadAudioFile()
            if (file != null) {
                scope.launch {
                    isUploading = true
                    uploadError = null
                    try {
                        val result =
                            withContext(Dispatchers.IO) {
                                GlobalYouTubeRepository.instance.uploadSong(file.name, file.readBytes())
                            }
                        if (result.success) {
                            refreshUploads()
                        } else {
                            uploadError = result.errorMessage ?: "Upload failed."
                        }
                    } catch (e: Exception) {
                        uploadError = e.message ?: "Upload failed."
                    } finally {
                        isUploading = false
                    }
                }
            }
        },
    )
}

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
    extraInfoProvider: @Composable (Int, SongItem) -> Unit = { _, _ -> },
    headerActionLabel: String? = null,
    headerActionIcon: ImageVector? = null,
    isHeaderActionLoading: Boolean = false,
    onHeaderAction: (() -> Unit)? = null,
) {
    val listState = HomeState.rememberListState("local_${title.lowercase().replace(" ", "_")}")

    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth < 700.dp) {
            LocalPlaylistCompactLayout(title, subtitle, icon, iconBackground, iconTint, songs, colorScheme, emptyMessage, emptyHint, listState, extraInfoProvider, headerActionLabel, headerActionIcon, isHeaderActionLoading, onHeaderAction)
        } else {
            LocalPlaylistDesktopLayout(title, subtitle, icon, iconBackground, iconTint, songs, colorScheme, emptyMessage, emptyHint, listState, extraInfoProvider, headerActionLabel, headerActionIcon, isHeaderActionLoading, onHeaderAction)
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
    extraInfoProvider: @Composable (Int, SongItem) -> Unit,
    headerActionLabel: String?,
    headerActionIcon: ImageVector?,
    isHeaderActionLoading: Boolean,
    onHeaderAction: (() -> Unit)?,
) {
    var showMenu by remember { mutableStateOf(false) }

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
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { PlaylistAlbumState.selectedLocalPlaylist = null }) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
                    }
                }

                Spacer(Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(32.dp),
                ) {
                    // Left Panel
                    Column(
                        modifier = Modifier.width(400.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            modifier = Modifier.size(350.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = iconBackground,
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
                                    Icon(MetrolistIcons.Rounded.PlayArrow, "Play", tint = colorScheme.onPrimary, modifier = Modifier.size(24.dp))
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
                                    Icon(MetrolistIcons.Default.Shuffle, "Shuffle", tint = colorScheme.onSecondaryContainer, modifier = Modifier.size(24.dp))
                                    Text("Shuffle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colorScheme.onSecondaryContainer)
                                }
                            }

                            if (headerActionLabel != null && headerActionIcon != null && onHeaderAction != null) {
                                Surface(
                                    onClick = { if (!isHeaderActionLoading) onHeaderAction() },
                                    color = colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(28.dp),
                                    modifier = Modifier.height(56.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 24.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(headerActionIcon, headerActionLabel, tint = colorScheme.onTertiaryContainer, modifier = Modifier.size(24.dp))
                                        Text(
                                            if (isHeaderActionLoading) "Uploading" else headerActionLabel,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colorScheme.onTertiaryContainer,
                                        )
                                    }
                                }
                            }

                            Surface(
                                onClick = { showMenu = true },
                                shape = CircleShape,
                                color = colorScheme.surfaceVariant,
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Icon(MetrolistIcons.Default.MoreVert, "Menu", tint = colorScheme.onSurfaceVariant, modifier = Modifier.size(24.dp))
                                }
                            }
                        }
                    }

                    // Right Panel
                    if (songs.isEmpty()) {
                        EmptyState(icon, emptyMessage, emptyHint, colorScheme, Modifier.weight(1f))
                    } else {
                        LazyColumn(
                            state = listState,
                            modifier = Modifier.weight(1f).fillMaxHeight(),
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
    extraInfoProvider: @Composable (Int, SongItem) -> Unit,
    headerActionLabel: String?,
    headerActionIcon: ImageVector?,
    isHeaderActionLoading: Boolean,
    onHeaderAction: (() -> Unit)?,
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
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
                    }
                    IconButton(onClick = { showMenu = true }) {
                        Icon(MetrolistIcons.Default.MoreVert, "Menu", tint = colorScheme.onSurface)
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
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(
                                onClick = { if (songs.isNotEmpty()) PlayerState.playTrack(songs[0], songs) },
                                color = colorScheme.primary,
                                shape = CircleShape,
                                modifier = Modifier.size(48.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                    Icon(MetrolistIcons.Filled.PlayArrow, "Play", tint = colorScheme.onPrimary, modifier = Modifier.size(24.dp))
                                }
                            }
                            if (headerActionIcon != null && onHeaderAction != null) {
                                Surface(
                                    onClick = { if (!isHeaderActionLoading) onHeaderAction() },
                                    color = colorScheme.tertiaryContainer,
                                    shape = CircleShape,
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                        Icon(headerActionIcon, headerActionLabel, tint = colorScheme.onTertiaryContainer, modifier = Modifier.size(22.dp))
                                    }
                                }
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
                SongMetadataRow(song, colorScheme)
            }

            extraInfo(index, song)

            IconButton(onClick = { showContextMenu = true }, modifier = Modifier.size(if (isCompact) 40.dp else 32.dp)) {
                Icon(MetrolistIcons.Default.MoreVert, "Menu", tint = colorScheme.onSurfaceVariant.copy(alpha = 0.6f), modifier = Modifier.size(if (isCompact) 20.dp else 18.dp))
            }
        }
        SongContextMenu(song = song, expanded = showContextMenu) { showContextMenu = false }
    }
}


private fun getSafeCachedSongs(): List<CachedSongEntry> = try { SongCacheManager.getCachedSongs() } catch (e: Exception) { emptyList() }

private fun chooseUploadAudioFile(): File? {
    val chooser = JFileChooser()
    chooser.fileFilter = FileNameExtensionFilter("Audio files", "mp3", "m4a", "wma", "flac", "ogg")
    return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
}

private fun CachedSongEntry.toSafeSongItem(): SongItem {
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
