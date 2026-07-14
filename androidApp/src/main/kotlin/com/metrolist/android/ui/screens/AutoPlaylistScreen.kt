/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.metrolist.android.ui.screens

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.data.DeviceLibraryRepository
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.KIND_CACHE
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.android.ui.components.SongMetadataRow
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.viewmodels.toSongItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.valentinilk.shimmer.shimmer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutoPlaylistScreen(
    type: String,
    onBackClick: () -> Unit = {},
) {
    val playerConnection = LocalPlayerConnection.current
    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val database: MusicDatabase = koinInject()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val deviceLibraryRepository = remember { DeviceLibraryRepository(context) }

    var currentType by remember(type) { mutableStateOf(type) }

    fun autoPlaylistTitle(type: String) = when (type) {
        "liked" -> "Liked Songs"
        "downloaded" -> "Downloaded"
        "device" -> "Device Files"
        "top50" -> "My top 100"
        "cached" -> "Cached"
        "uploaded" -> "Uploaded"
        "podcasts" -> "Podcasts"
        else -> "Songs"
    }

    fun autoPlaylistIcon(type: String) = when (type) {
        "liked" -> MetrolistIcons.Rounded.FavoriteBorder
        "downloaded" -> MetrolistIcons.Outlined.Download
        "device" -> MetrolistIcons.Outlined.LibraryMusic
        "top50" -> MetrolistIcons.AutoMirrored.Outlined.TrendingUp
        "cached" -> MetrolistIcons.Outlined.Cached
        "uploaded" -> MetrolistIcons.Outlined.CloudUpload
        "podcasts" -> MetrolistIcons.Filled.Podcasts
        else -> MetrolistIcons.Outlined.LibraryMusic
    }

    val galleryItems = remember {
        listOf(
            DetailGalleryItem("liked", "Liked Songs", null),
            DetailGalleryItem("downloaded", "Downloaded", null),
            DetailGalleryItem("device", "Device Files", null),
            DetailGalleryItem("top50", "My top 100", null),
            DetailGalleryItem("cached", "Cached", null),
            DetailGalleryItem("uploaded", "Uploaded", null),
            DetailGalleryItem("podcasts", "Podcasts", null),
        )
    }

    // Load songs based on type
    var songs by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isUploading by remember { mutableStateOf(false) }
    var hasLoadedOnce by remember { mutableStateOf(false) }

    suspend fun loadUploadedSongs(): List<SongItem> = GlobalYouTubeRepository.instance.getLibraryUploadSongs(limit = 500)

    val uploadLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri == null || isUploading) return@rememberLauncherForActivityResult
            scope.launch {
                isUploading = true
                try {
                    val result =
                        withContext(Dispatchers.IO) {
                            val fileName = context.displayName(uri) ?: uri.lastPathSegment?.substringAfterLast('/') ?: "upload"
                            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)
                            GlobalYouTubeRepository.instance.uploadSong(fileName, bytes)
                        }
                    if (result.success) {
                        Toast.makeText(context, "Uploaded song to YouTube Music", Toast.LENGTH_SHORT).show()
                        if (currentType == "uploaded") songs = withContext(Dispatchers.IO) { loadUploadedSongs() }
                    } else {
                        Toast.makeText(context, result.errorMessage ?: "Upload failed", Toast.LENGTH_LONG).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(context, e.message ?: "Upload failed", Toast.LENGTH_LONG).show()
                } finally {
                    isUploading = false
                }
            }
        }

    LaunchedEffect(currentType) {
        isLoading = true
        when (currentType) {
            "liked" -> {
                val remoteSongs =
                    runCatching {
                        if (!GlobalYouTubeRepository.instance.isYouTubeHistoryAvailable()) return@runCatching null
                        val likedPlaylist =
                            GlobalYouTubeRepository.instance
                                .getUserPlaylists()
                                .firstOrNull { it.isLikedMusicPlaylist() }
                        val playlistData =
                            listOfNotNull(likedPlaylist?.id, "VLLM", "LM:", "LM")
                                .distinct()
                                .firstNotNullOfOrNull { id ->
                                    GlobalYouTubeRepository.instance
                                        .getPlaylist(id)
                                        .takeIf { it.isNotEmpty() }
                                } ?: return@runCatching null
                        playlistData
                            .values
                            .flatten()
                            .filterIsInstance<SongItem>()
                    }.getOrNull()
                if (remoteSongs != null) {
                    SongLikeState.replaceLikesFromRemote(remoteSongs)
                    songs = remoteSongs
                } else {
                    songs =
                        SongLikeState.likedSongs.ifEmpty {
                            database.dao().likedSongsByCreateDateAsc().first().map { it.toSongItem() }
                        }
                }
            }
            "downloaded" -> {
                database.dao().cachedAudioByKind(KIND_DOWNLOAD).collectLatest { downloadedSongs ->
                    songs =
                        downloadedSongs.map { entry ->
                            SongItem(
                                id = entry.songId,
                                title = entry.title,
                                thumbnail = entry.thumbnailUrl,
                                artists = entry.artist.split(",").mapNotNull { name ->
                                    name.trim().takeIf { it.isNotBlank() && it != "Unknown" }?.let { ArtistTiny(id = null, name = it) }
                                },
                                album = entry.album?.let { AlbumTiny(id = null, name = it) },
                            )
                        }
                    isLoading = false
                    hasLoadedOnce = true
                }
                return@LaunchedEffect
            }
            "device" -> {
                songs = deviceLibraryRepository.getLocalSongs()
            }
            "cached" -> {
                database.dao().cachedAudioByKind(KIND_CACHE).collectLatest { cachedSongs ->
                    songs =
                        cachedSongs.map { entry ->
                            SongItem(
                                id = entry.songId,
                                title = entry.title,
                                thumbnail = entry.thumbnailUrl,
                                artists = entry.artist.split(",").mapNotNull { name ->
                                    name.trim().takeIf { it.isNotBlank() && it != "Unknown" }?.let { ArtistTiny(id = null, name = it) }
                                },
                                album = entry.album?.let { AlbumTiny(id = null, name = it) },
                            )
                        }
                    isLoading = false
                    hasLoadedOnce = true
                }
                return@LaunchedEffect
            }
            "top50" -> {
                songs = database.dao().mostPlayedSongs(0L, limit = 100).first().map { it.toSongItem() }
            }
            "uploaded" -> {
                songs = loadUploadedSongs()
            }
            "podcasts" -> {
                songs = database.dao().savedPodcastEpisodesByCreateDateAsc().first().map { it.toSongItem() }
            }
        }
        isLoading = false
        hasLoadedOnce = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = onBackClick,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
                        ),
                    ) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.ui.graphics.Color.Transparent),
            )
        },
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                isLoading && !hasLoadedOnce -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ContainedLoadingIndicator()
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().focusGroup().focusRestorer(),
                        contentPadding = PaddingValues(bottom = miniPlayerInset + 16.dp),
                    ) {
                        item {
                            Spacer(Modifier.height(paddingValues.calculateTopPadding()))
                        }

                        item {
                            DetailArtGallery(
                                items = galleryItems,
                                selectedId = currentType,
                                onItemSelected = { currentType = it.id },
                            )
                        }

                        item {
                            AutoPlaylistHeader(
                                title = autoPlaylistTitle(currentType),
                                subtitle = "${songs.size} tracks",
                                icon = autoPlaylistIcon(currentType),
                                onPlayAll = {
                                    if (songs.isNotEmpty()) playerConnection?.playQueue(songs, 0, autoPlaylistTitle(currentType))
                                },
                                onShuffle = {
                                    if (songs.isNotEmpty()) playerConnection?.playQueue(songs.shuffled(), 0, autoPlaylistTitle(currentType))
                                },
                                isUploading = isUploading,
                                onUpload = if (currentType == "uploaded") {
                                    { uploadLauncher.launch(arrayOf("audio/*", "application/octet-stream")) }
                                } else {
                                    null
                                },
                            )
                        }

                        if (songs.isEmpty()) {
                            item {
                                EmptyAutoPlaylistState(currentType)
                            }
                        }

                        itemsIndexed(songs) { index, song ->
                            Box(modifier = if (isLoading) Modifier.shimmer() else Modifier) {
                                AutoPlaylistSongItem(
                                    song = song,
                                    index = index,
                                    onClick = { playerConnection?.playQueue(songs, index, autoPlaylistTitle(currentType)) },
                                )
                            }
                            if (index < songs.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(start = 72.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                )
                            }
                        }

                        item {
                            Spacer(Modifier.height(16.dp))
                        }
                    }
                }
            }

            if (isLoading && hasLoadedOnce) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = paddingValues.calculateTopPadding()),
                ) {
                    ContainedLoadingIndicator()
                }
            }
        }
    }
}

@Composable
private fun AutoPlaylistHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    isUploading: Boolean = false,
    onUpload: (() -> Unit)? = null,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(top = 16.dp, bottom = 8.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium.copy(lineHeight = 32.sp),
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(24.dp))
                }
            }
            Button(
                onClick = onPlayAll,
                shape = RoundedCornerShape(100.dp),
                modifier = Modifier.weight(1f).height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(MetrolistIcons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(8.dp))
                Text("Play", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            FilledTonalButton(
                onClick = onShuffle,
                shape = RoundedCornerShape(100.dp),
                modifier = Modifier.weight(1f).height(48.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                ),
            ) {
                Icon(MetrolistIcons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Shuffle", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            if (onUpload != null) {
                FilledTonalButton(
                    onClick = onUpload,
                    enabled = !isUploading,
                    shape = RoundedCornerShape(100.dp),
                    modifier = Modifier.weight(1f).height(48.dp),
                ) {
                    Icon(MetrolistIcons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (isUploading) "Uploading" else "Upload",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyAutoPlaylistState(type: String) {
    Text(
        text = when (type) {
            "liked" -> "No liked songs yet"
            "downloaded" -> "No downloaded songs"
            "top50" -> "No songs played yet"
            "uploaded" -> "No uploaded songs"
            "podcasts" -> "No podcasts"
            else -> "No songs"
        },
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(24.dp),
    )
}

private fun PlaylistItem.isLikedMusicPlaylist(): Boolean =
    id.equals("LM", ignoreCase = true) ||
        id.equals("VLLM", ignoreCase = true) ||
        id.startsWith("LM:") ||
        title.equals("Liked Music", ignoreCase = true)

@Composable
private fun AutoPlaylistSongItem(
    song: SongItem,
    index: Int,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${index + 1}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(32.dp),
        )

        song.thumbnail?.let {
            AsyncImage(
                url = it,
                contentDescription = null,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(4.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.width(12.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title.ifEmpty { "Unknown Track" },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            SongMetadataRow(song)
        }
    }
}

private fun Context.displayName(uri: Uri): String? =
    contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
