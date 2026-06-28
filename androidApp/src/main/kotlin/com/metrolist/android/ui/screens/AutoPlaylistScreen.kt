/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.metrolist.android.ui.screens

import com.metrolist.shared.ui.icons.MetrolistIcons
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.shared.constants.SongSortType
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.flow.collectLatest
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

    val title = when (type) {
        "liked" -> "Liked Songs"
        "downloaded" -> "Downloaded"
        "top50" -> "My Top 50"
        "uploaded" -> "Uploaded"
        "podcasts" -> "Podcasts"
        else -> "Songs"
    }

    val icon = when (type) {
        "liked" -> MetrolistIcons.Rounded.FavoriteBorder
        "downloaded" -> MetrolistIcons.Outlined.Download
        "top50" -> MetrolistIcons.AutoMirrored.Outlined.TrendingUp
        "uploaded" -> MetrolistIcons.Outlined.CloudUpload
        else -> MetrolistIcons.Outlined.LibraryMusic
    }

    // Load songs based on type
    var songs by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(type) {
        when (type) {
            "liked" -> {
                val likedIds = Settings.shared.likedSongIds.split(",").filter { it.isNotBlank() }
                // Convert to SongItem with minimal info
                songs = likedIds.map { id ->
                    SongItem(
                        id = id,
                        title = "",
                        thumbnail = null,
                        artists = emptyList(),
                        album = null,
                    )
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
                }
                return@LaunchedEffect
                    }
            "top50" -> {
                // TODO: Load top songs from database/stats
                songs = emptyList()
            }
            "uploaded" -> {
                // TODO: Load uploaded songs
                songs = emptyList()
            }
            "podcasts" -> {
                // TODO: Load podcasts
                songs = emptyList()
            }
        }
        isLoading = false
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            when {
                isLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ContainedLoadingIndicator()
                    }
                }

                songs.isEmpty() -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                icon,
                                contentDescription = null,
                                modifier = Modifier.size(64.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                            )
                            Spacer(Modifier.height(16.dp))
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
                            )
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = miniPlayerInset + 80.dp),
                    ) {
                        item {
                            Spacer(Modifier.height(16.dp))
                        }

                        itemsIndexed(songs) { index, song ->
                            AutoPlaylistSongItem(song = song, index = index)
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
        }
    }
}

@Composable
private fun AutoPlaylistSongItem(
    song: SongItem,
    index: Int,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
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
            if (song.artists.isNotEmpty()) {
                Text(
                    text = song.artists.joinToString(", ") { it.name },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
