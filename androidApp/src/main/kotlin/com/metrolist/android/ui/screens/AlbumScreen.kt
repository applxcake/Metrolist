package com.metrolist.android.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.viewmodels.AlbumViewModel
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.extraction.models.toContentHints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumScreen(
    albumId: String,
    viewModel: AlbumViewModel =
        koinViewModel(
            key = albumId,
            parameters = { parametersOf(albumId) },
        ),
    onBackClick: () -> Unit = {},
    onArtistClick: (String) -> Unit = {},
) {
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()

    val albumInfo by viewModel.albumInfo
    val songs by viewModel.songs
    val isLoading by viewModel.isLoading
    val error by viewModel.errorMessage

    val currentSong by playerConnection?.currentSong?.collectAsState(initial = null)
        ?: remember { androidx.compose.runtime.mutableStateOf(null) }
    val isPlaying by playerConnection?.isPlaying?.collectAsState(initial = false)
        ?: remember { androidx.compose.runtime.mutableStateOf(false) }

    fun playSong(song: SongItem) {
        playerConnection?.let { pc ->
            scope.launch {
                val resource =
                    withContext(Dispatchers.IO) {
                        val resolver = com.metrolist.shared.state.GlobalYouTubeRepository.streamResolver
                        if (resolver != null) {
                            try {
                                resolver.resolve(song.id, song.toContentHints())
                            } catch (_: Exception) {
                                null
                            }
                        } else {
                            val url =
                                com.metrolist.shared.state.GlobalYouTubeRepository.instance
                                    .getStreamUrl(song.id)
                            url?.let {
                                com.metrolist.shared.youtube.playback.PlaybackResource(
                                    videoId = song.id,
                                    url = it,
                                    headers = emptyMap(),
                                    loudnessDb = null,
                                    expiresAt = null,
                                )
                            }
                        }
                    }
                if (resource != null) pc.playSong(song, resource)
            }
        }
    }

    fun playQueue(
        songs: List<SongItem>,
        index: Int,
    ) {
        playerConnection?.playQueue(songs, index, albumInfo?.title, finite = true)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(albumInfo?.title ?: "Album") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { paddingValues ->
        val miniPlayerInset = LocalMiniPlayerBottomInset.current
        Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
            when {
                isLoading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.ContainedLoadingIndicator()
                    }
                }

                error != null -> {
                    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = error ?: "Error loading album")
                        TextButton(onClick = { viewModel.refresh() }) { Text("Retry") }
                    }
                }

                songs.isEmpty() -> {
                    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No songs in this album")
                    }
                }

                else -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        item {
                            CoverCarousel(albumInfo)
                        }

                        item {
                            Spacer(Modifier.height(16.dp))
                        }

                        item {
                            Surface(
                                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 12.dp),
                                ) {
                                    AlbumInfo(
                                        albumInfo = albumInfo,
                                        songs = songs,
                                        onArtistClick = onArtistClick,
                                        onPlayAll = { playQueue(songs, 0) },
                                        onShuffle = { playQueue(songs.shuffled(), 0) },
                                    )

                                    Spacer(Modifier.height(16.dp))

                                    HorizontalDivider(
                                        modifier = Modifier.padding(start = 16.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )

                                    Spacer(Modifier.height(12.dp))

                                    TrackListGroup(
                                        items = songs.mapIndexed { index, song ->
                                            val isCurrentSong = song.id == currentSong?.id
                                            AlbumTrackListGroupItem(
                                                song = song,
                                                index = index,
                                                isPlaying = isCurrentSong && isPlaying,
                                                isCurrentSong = isCurrentSong,
                                                onClick = {
                                                    if (isCurrentSong) {
                                                        playerConnection?.togglePlayPause()
                                                    } else {
                                                        playSong(song)
                                                    }
                                                },
                                            )
                                        },
                                    )

                                    Spacer(Modifier.height(8.dp))
                                }
                            }
                        }

                        item {
                            Spacer(Modifier.height(miniPlayerInset + 80.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoverCarousel(
    albumInfo: com.metrolist.shared.model.AlbumItem?,
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(280.dp)
                .clip(RoundedCornerShape(16.dp)),
        ) {
            if (albumInfo?.thumbnail != null) {
             AsyncImage(
                 url = albumInfo.thumbnail,
                 contentDescription = null,
                 modifier = Modifier.fillMaxSize(),
                 contentScale = ContentScale.Crop,
             )
            }
        }
    }
}

@Composable
private fun AlbumInfo(
    albumInfo: com.metrolist.shared.model.AlbumItem?,
    songs: List<SongItem>,
    onArtistClick: (String) -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
) {
    Text(
        text = albumInfo?.title ?: "",
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )

    albumInfo?.artists?.firstOrNull()?.let { artist ->
        Spacer(Modifier.height(2.dp))
        Text(
            text = artist.name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clickable { artist.id?.let { onArtistClick(it) } },
        )
    }

    if (albumInfo?.year != null || songs.isNotEmpty()) {
        Spacer(Modifier.height(2.dp))
        Text(
            text = buildString {
                albumInfo?.year?.let { append("$it • ") }
                append("${songs.size} songs")
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    Spacer(Modifier.height(16.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledTonalIconButton(
            onClick = { },
            modifier = Modifier.size(56.dp),
        ) {
            Icon(
                Icons.Outlined.FavoriteBorder,
                contentDescription = "Like",
                modifier = Modifier.size(24.dp),
            )
        }

        Button(
            onClick = onPlayAll,
            shape = RoundedCornerShape(100.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier
                .weight(1f)
                .height(56.dp),
        ) {
            Icon(
                Icons.Outlined.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Play",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }

        Button(
            onClick = onShuffle,
            shape = RoundedCornerShape(100.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
            modifier = Modifier
                .weight(1f)
                .height(56.dp),
        ) {
            Icon(
                Icons.Outlined.Shuffle,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Shuffle",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun TrackListItem(
    song: SongItem,
    index: Int,
    isPlaying: Boolean,
    isCurrentSong: Boolean,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .height(64.dp)
            .padding(horizontal = 12.dp),
    ) {
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (isCurrentSong && isPlaying) {
                Icon(
                    Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Text(
                    text = "${index + 1}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isCurrentSong) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
        }

        if (song.thumbnail != null) {
            Spacer(Modifier.width(10.dp))
             AsyncImage(
                 url = song.thumbnail,
                 contentDescription = null,
                 modifier = Modifier
                     .size(40.dp)
                     .clip(RoundedCornerShape(6.dp)),
                 contentScale = ContentScale.Crop,
             )
        }

        Spacer(Modifier.width(10.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = if (isCurrentSong) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = song.artists.joinToString(", ") { it.name },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )

                song.duration?.let { durationSec ->
                    Spacer(Modifier.width(4.dp))
                    val minutes = durationSec / 60
                    val seconds = durationSec % 60
                    Text(
                        text = "$minutes:${seconds.toString().padStart(2, '0')}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Outlined.MoreVert,
                contentDescription = "More",
                tint = if (isCurrentSong) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun TrackListGroup(
    items: List<AlbumTrackListGroupItem>,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items.forEachIndexed { index, item ->
            val isFirst = index == 0
            val isLast = index == items.lastIndex

            Surface(
                onClick = item.onClick,
                shape = RoundedCornerShape(
                    topStart = if (isFirst) 20.dp else 5.dp,
                    topEnd = if (isFirst) 20.dp else 5.dp,
                    bottomStart = if (isLast) 20.dp else 5.dp,
                    bottomEnd = if (isLast) 20.dp else 5.dp,
                ),
                color = if (item.isCurrentSong) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                TrackListItem(
                    song = item.song,
                    index = item.index,
                    isPlaying = item.isPlaying,
                    isCurrentSong = item.isCurrentSong,
                    onClick = item.onClick,
                )
            }
        }
    }
}

private data class AlbumTrackListGroupItem(
    val song: SongItem,
    val index: Int,
    val isPlaying: Boolean,
    val isCurrentSong: Boolean,
    val onClick: () -> Unit,
)
