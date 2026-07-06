@file:OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.metrolist.android.ui.screens

import android.widget.Toast
import coil3.ImageLoader
import coil3.request.ImageRequest
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.component.SwipeGestureHandler
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.android.ui.menu.PlaylistMenu
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.utils.shouldReduceVisualEffects
import com.metrolist.android.viewmodels.PlaylistViewModel
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.NowPlayingBars
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.valentinilk.shimmer.shimmer
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun PlaylistScreen(
    playlistId: String,
    viewModel: PlaylistViewModel =
        koinViewModel(
            key = playlistId,
            parameters = { parametersOf(playlistId) },
    ),
    onBackClick: () -> Unit = {},
    onArtistClick: (String) -> Unit = {},
) {
    val playlistInfo by viewModel.playlistInfo
    val songs by viewModel.songs
    val libraryPlaylists by viewModel.libraryPlaylists
    var galleryItems by remember { mutableStateOf<List<DetailGalleryItem>>(emptyList()) }
    val isLoading by viewModel.isLoading
    val error by viewModel.errorMessage
    val playerConnection = LocalPlayerConnection.current
    val context = LocalContext.current
    val reduceVisualEffects = remember(context) { shouldReduceVisualEffects(context) }
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
    val downloadManager: SongDownloadManager = koinInject()
    val imageLoader: ImageLoader = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    val currentSong by playerConnection?.currentSong?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val isPlaying by playerConnection?.isPlaying?.collectAsState(initial = false)
        ?: remember { mutableStateOf(false) }

    var showMenu by remember { mutableStateOf(false) }
    var selectedSongForMenu by remember { mutableStateOf<SongItem?>(null) }
    val listState = rememberLazyListState()

    androidx.compose.runtime.LaunchedEffect(songs, imageLoader, context) {
        snapshotFlow {
            val lastVisibleSongIndex = listState.layoutInfo.visibleItemsInfo
                .maxOfOrNull { it.index - PlaylistSongItemsStartIndex }
                ?: -1
            songs
                .asSequence()
                .drop((lastVisibleSongIndex + 1).coerceAtLeast(0))
                .take(PlaylistArtworkPrefetchCount)
                .mapNotNull { it.thumbnail }
                .distinct()
                .toList()
        }.distinctUntilChanged()
            .collectLatest { urls ->
                urls.forEach { url ->
                    imageLoader.enqueue(
                        ImageRequest.Builder(context)
                            .data(url)
                            .size(128, 128)
                            .build(),
                    )
                }
            }
    }

    androidx.compose.runtime.LaunchedEffect(libraryPlaylists, playlistInfo) {
        val currentPlaylist = playlistInfo ?: return@LaunchedEffect
        val nextGalleryItems = (listOf(currentPlaylist) + libraryPlaylists)
            .distinctBy { it.id }
            .map { DetailGalleryItem(it.id, it.title, it.thumbnail) }
        if (galleryItems.isEmpty() || galleryItems.none { it.id == currentPlaylist.id }) {
            galleryItems = nextGalleryItems
        }
    }

    fun downloadSongs(targetSongs: List<SongItem>) {
        requireDownloadNotifications {
            coroutineScope.launch {
                val completed = downloadManager.downloadAll(targetSongs)
                Toast.makeText(context, "Downloaded $completed/${targetSongs.distinctBy { it.id }.size} songs", Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = { 
                    if (scrollBehavior.state.overlappedFraction > 0.5f) {
                        Text(
                            text = playlistInfo?.title ?: "",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                },
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = onBackClick,
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (scrollBehavior.state.overlappedFraction > 0.5f) 
                                Color.Transparent 
                            else 
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
                        ),
                    ) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    FilledTonalIconButton(
                        onClick = { showMenu = true },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (scrollBehavior.state.overlappedFraction > 0.5f) 
                                Color.Transparent 
                            else 
                                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f),
                        ),
                    ) {
                        Icon(MetrolistIcons.Default.MoreVert, contentDescription = "More")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    scrolledContainerColor = MaterialTheme.colorScheme.surface,
                ),
                scrollBehavior = scrollBehavior
            )
        },
    ) { paddingValues ->
        val miniPlayerInset = LocalMiniPlayerBottomInset.current
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = miniPlayerInset),
        ) {
            when {
                isLoading && playlistInfo == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.ContainedLoadingIndicator()
                    }
                }

                error != null && playlistInfo == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Error: $error")
                            TextButton(onClick = { viewModel.loadPlaylist() }) {
                                Text("Retry")
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            top = 0.dp,
                            bottom = 16.dp
                        )
                    ) {
                        item {
                            Spacer(Modifier.height(paddingValues.calculateTopPadding()))
                        }
                        item {
                            DetailArtGallery(
                                items = galleryItems.ifEmpty {
                                    playlistInfo?.let { listOf(DetailGalleryItem(it.id, it.title, it.thumbnail)) } ?: emptyList()
                                },
                                selectedId = playlistInfo?.id,
                                onItemSelected = { viewModel.loadPlaylist(it.id) },
                            )
                        }

                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp)
                                    .padding(top = 16.dp, bottom = 8.dp),
                            ) {
                                PlaylistHeaderInfo(
                                    playlistInfo = playlistInfo,
                                    songs = songs,
                                    onPlayAll = {
                                        if (songs.isNotEmpty()) {
                                            playerConnection?.playQueue(songs, 0, playlistInfo?.title)
                                        }
                                    },
                                    onShuffle = {
                                        if (songs.isNotEmpty()) {
                                            playerConnection?.playQueue(songs.shuffled(), 0, playlistInfo?.title)
                                        }
                                    },
                                )
                            }
                        }

                        itemsIndexed(
                            items = songs,
                            key = { index, song -> "${song.id}_$index" },
                        ) { index, song ->
                            val isCurrentSong = song.id == currentSong?.id
                            val isLiked = SongLikeState.isLiked(song.id)
                            
                            val shape = when {
                                songs.size == 1 -> RoundedCornerShape(20.dp)
                                index == 0 -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 5.dp, bottomEnd = 5.dp)
                                index == songs.size - 1 -> RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp, bottomStart = 20.dp, bottomEnd = 20.dp)
                                else -> RoundedCornerShape(5.dp)
                            }
                            val canRemoveFromPlaylist = playlistInfo?.id?.startsWith("LP") == true

                            Box(modifier = if (isLoading) Modifier.shimmer() else Modifier) {
                                TrackListItem(
                                    song = song,
                                    index = index,
                                    isPlaying = isCurrentSong && isPlaying,
                                    isCurrentSong = isCurrentSong,
                                    isLiked = isLiked,
                                    shape = shape,
                                    reduceVisualEffects = reduceVisualEffects,
                                    onClick = {
                                        playerConnection?.playQueue(songs, index, playlistInfo?.title)
                                    },
                                    onMenuClick = {
                                        selectedSongForMenu = song
                                    },
                                    onSwipeAddToQueue = { playerConnection?.addToQueue(song) },
                                    onSwipePlayNext = { playerConnection?.addToQueue(song, playNext = true) },
                                    onSwipeRemove = {
                                        viewModel.removeLocalSongAt(index)
                                        Toast.makeText(context, "Removed from playlist", Toast.LENGTH_SHORT).show()
                                    },
                                    canSwipeRemove = canRemoveFromPlaylist,
                                    onArtistClick = onArtistClick
                                )
                            }
                        }

                        item {
                            Spacer(Modifier.height(80.dp))
                        }
                    }
                }
            }

            if (isLoading && playlistInfo != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = paddingValues.calculateTopPadding()),
                ) {
                    androidx.compose.material3.ContainedLoadingIndicator()
                }
            }
        }

        playlistInfo?.let { playlist ->
            if (showMenu) {
                PlaylistMenu(
                    playlist = playlist,
                    onDismiss = { showMenu = false },
                    onPlay = { playerConnection?.playQueue(songs, 0, playlist.title); showMenu = false },
                    onShuffle = { playerConnection?.playQueue(songs.shuffled(), 0, playlist.title); showMenu = false },
                    onDownload = { downloadSongs(songs) },
                )
            }
        }

        if (selectedSongForMenu != null) {
            SongMenu(
                song = selectedSongForMenu!!,
                isLiked = SongLikeState.isLiked(selectedSongForMenu!!.id),
                onDismiss = { selectedSongForMenu = null },
                onLike = {
                    SongLikeState.toggleLike(selectedSongForMenu!!)
                },
                onDownload = { selectedSongForMenu?.let { downloadSongs(listOf(it)) } },
            )
        }
    }
}

@Composable
private fun PlaylistHeaderInfo(
    playlistInfo: com.metrolist.shared.model.PlaylistItem?,
    songs: List<SongItem>,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Text(
            text = playlistInfo?.title ?: "",
            style = MaterialTheme.typography.headlineMedium.copy(
                lineHeight = 32.sp
            ),
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        val metadata = buildString {
            append("Playlist")
            playlistInfo?.author?.let { if (it.isNotBlank()) append(" • $it") }
            append(" • ${songs.size} tracks")
            val totalDuration = songs.sumOf { it.duration ?: 0L }
            if (totalDuration > 0) {
                val mins = totalDuration / 60
                append(" • ${mins}m")
            }
        }
        Text(
            text = metadata,
            style = MaterialTheme.typography.bodyMedium.copy(
                lineHeight = 20.sp
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalIconButton(
                onClick = { /* TODO: Favorite */ },
                modifier = Modifier.size(48.dp),
                shape = CircleShape
            ) {
                Icon(
                    MetrolistIcons.Default.FavoriteBorder,
                    contentDescription = "Favorite",
                    modifier = Modifier.size(24.dp),
                )
            }

            Button(
                onClick = onPlayAll,
                shape = RoundedCornerShape(100.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    MetrolistIcons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Play",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            FilledTonalButton(
                onClick = onShuffle,
                shape = RoundedCornerShape(100.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                )
            ) {
                Icon(
                    MetrolistIcons.Default.Shuffle,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Shuffle",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun TrackListItem(
    song: SongItem,
    index: Int,
    isPlaying: Boolean,
    isCurrentSong: Boolean,
    isLiked: Boolean,
    shape: Shape,
    reduceVisualEffects: Boolean,
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
    onSwipeAddToQueue: () -> Unit,
    onSwipePlayNext: () -> Unit,
    onSwipeRemove: () -> Unit,
    canSwipeRemove: Boolean,
    onArtistClick: (String) -> Unit,
) {
    val swipeToSong = Settings.shared.swipeToSong
    val swipeToRemoveSong = Settings.shared.swipeToRemoveSong && canSwipeRemove
    SwipeGestureHandler(
        onSwipeLeft = when {
            swipeToRemoveSong -> onSwipeRemove
            swipeToSong -> onSwipeAddToQueue
            else -> ({})
        },
        onSwipeRight = if (swipeToSong) onSwipePlayNext else ({}),
        enabled = swipeToSong || swipeToRemoveSong,
    ) {
        Surface(
            onClick = onClick,
            color = if (isCurrentSong) 
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f) 
            else 
                MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
            shape = shape,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    url = song.thumbnail ?: "",
                    contentDescription = null,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop
                )
                if (isCurrentSong) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        NowPlayingBars(isPlaying, Color.White, animated = !reduceVisualEffects)
                    }
                }
            }

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    color = if (isCurrentSong) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isLiked) {
                        Icon(
                            MetrolistIcons.Default.Favorite,
                            contentDescription = null,
                            modifier = Modifier.size(12.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    if (song.isExplicit) {
                        Text(
                            text = "E",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.outlineVariant)
                                .padding(horizontal = 2.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                    }
                    
                    Row(modifier = Modifier.weight(1f, fill = false)) {
                        song.artists.forEachIndexed { i, artist ->
                            Text(
                                text = artist.name + (if (i < song.artists.size - 1) ", " else ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.clickable { artist.id?.let { onArtistClick(it) } }
                            )
                        }
                        song.duration?.let {
                            Text(
                                text = " • " + formatDuration(it),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            IconButton(onClick = onMenuClick) {
                Icon(
                    MetrolistIcons.Default.MoreVert,
                    contentDescription = "More",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            }
        }
    }
}

private fun formatDuration(durationSec: Long?): String {
    if (durationSec == null) return "0:00"
    val minutes = durationSec / 60
    val seconds = durationSec % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}

private const val PlaylistSongItemsStartIndex = 3
private const val PlaylistArtworkPrefetchCount = 10
