package com.metrolist.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import coil3.compose.AsyncImage
import com.metrolist.music.LocalMiniPlayerBottomInset
import com.metrolist.music.playback.LocalPlayerConnection
import com.metrolist.music.viewmodels.AlbumViewModel
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.youtube.extraction.models.toContentHints
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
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

    val currentSong by playerConnection?.currentSong?.collectAsState(initial = null) ?: remember {
        androidx.compose.runtime.mutableStateOf(null)
    }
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
        playerConnection?.playQueue(songs, index, albumInfo?.title)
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
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { ContainedLoadingIndicator() }
                }

                error != null -> {
                    Column(modifier = Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(text = error ?: "Error loading album")
                        TextButton(onClick = { viewModel.refresh() }) { Text("Retry") }
                    }
                }

                songs.isEmpty() -> {
                    Column(modifier = Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("No songs in this album")
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding =
                            PaddingValues(
                                start = 16.dp,
                                top = 16.dp,
                                end = 16.dp,
                                bottom = 16.dp + miniPlayerInset,
                            ),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Header
                        item {
                            Column(modifier = Modifier.padding(bottom = 16.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (albumInfo?.thumbnail != null) {
                                        AsyncImage(
                                            model = albumInfo?.thumbnail,
                                            contentDescription = null,
                                            modifier = Modifier.size(120.dp).clip(RoundedCornerShape(12.dp)),
                                            contentScale = ContentScale.Crop,
                                        )
                                        Spacer(modifier = Modifier.width(16.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = albumInfo?.title ?: "",
                                            style = MaterialTheme.typography.headlineMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        albumInfo?.artists?.firstOrNull()?.let { artist ->
                                            Text(
                                                text = artist.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.clickable { artist.id?.let { onArtistClick(it) } },
                                            )
                                        }
                                        albumInfo?.year?.let {
                                            Text(
                                                text = "$it • ${songs.size} songs",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    FilledIconButton(
                                        onClick = { playQueue(songs, 0) },
                                        modifier = Modifier.size(56.dp),
                                    ) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = "Play", modifier = Modifier.size(28.dp))
                                    }
                                    FilledTonalIconButton(
                                        onClick = { playQueue(songs.shuffled(), 0) },
                                        modifier = Modifier.size(56.dp),
                                    ) {
                                        Icon(Icons.Default.Shuffle, contentDescription = "Shuffle")
                                    }
                                }
                            }
                        }

                        // Song list
                        itemsIndexed(songs) { index, song ->
                            val isCurrentSong = song.id == currentSong?.id
                            Row(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .combinedClickable(
                                            onClick = {
                                                if (isCurrentSong) {
                                                    playerConnection?.togglePlayPause()
                                                } else {
                                                    playSong(song)
                                                }
                                            },
                                            onLongClick = { /* TODO: Show menu */ },
                                        ).padding(vertical = 4.dp)
                                        .background(
                                            if (isCurrentSong) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                            } else {
                                                Color.Transparent
                                            },
                                        ).padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Index or playing indicator
                                Box(
                                    modifier = Modifier.size(24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isCurrentSong) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    } else {
                                        Text(
                                            text = "${index + 1}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                // Thumbnail
                                if (song.thumbnail != null) {
                                    AsyncImage(
                                        model = song.thumbnail,
                                        contentDescription = null,
                                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(4.dp)),
                                        contentScale = ContentScale.Crop,
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                }
                                // Title
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (isCurrentSong) FontWeight.Bold else FontWeight.Normal,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = if (isCurrentSong) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = song.artists.joinToString(", ") { artist -> artist.name },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { /* TODO: Show menu */ }) {
                                    Icon(Icons.Default.MoreVert, contentDescription = "More")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
