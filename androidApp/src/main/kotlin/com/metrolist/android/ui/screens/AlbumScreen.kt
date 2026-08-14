@file:OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.metrolist.android.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.shared.ui.navigation.AlbumSeed
import com.metrolist.android.ui.component.SwipeGestureHandler
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.android.ui.menu.AlbumMenu
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.utils.shouldReduceVisualEffects
import com.metrolist.android.viewmodels.AlbumViewModel
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.screens.AlbumContent
import com.metrolist.shared.ui.screens.AlbumContentText
import com.metrolist.shared.ui.components.NowPlayingBars
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.SongStatusIcons
import com.valentinilk.shimmer.shimmer
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

@Composable
private fun AlbumContentText(): AlbumContentText {
    return AlbumContentText(
        play = stringResource(R.string.play),
        shuffle = stringResource(R.string.shuffle),
        addToFavorites = stringResource(R.string.add_to_favorites),
        removeFromFavorites = stringResource(R.string.remove_from_favorites),
        songs = stringResource(R.string.songs),
        otherVersions = stringResource(R.string.other_versions),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlbumScreen(
    albumId: String,
    initialGallery: List<AlbumSeed> = emptyList(),
    viewModel: AlbumViewModel =
        koinViewModel(
            key = albumId,
            parameters = { parametersOf(albumId) },
        ),
    onBackClick: () -> Unit = {},
    onArtistClick: (String) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
) {
    val playerConnection = LocalPlayerConnection.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val reduceVisualEffects = remember(context) { shouldReduceVisualEffects(context) }
    val coroutineScope = rememberCoroutineScope()
    val downloadManager: SongDownloadManager = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()

    val albumPage by viewModel.albumPage
    val albumInfo = albumPage?.album
    val songs = albumPage?.songs ?: emptyList()
    val selectedAlbumId by viewModel.selectedAlbumId
    var galleryItems by remember(initialGallery) {
        mutableStateOf(initialGallery.map { DetailGalleryItem(it.id, it.title, it.thumbnail) })
    }
    val isLoading by viewModel.isLoading
    val error by viewModel.errorMessage
    val isFavorite by viewModel.isFavorite.collectAsState()

    val currentSong by playerConnection?.currentSong?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val isPlaying by playerConnection?.isPlaying?.collectAsState(initial = false)
        ?: remember { mutableStateOf(false) }

    fun playQueue(
        songs: List<SongItem>,
        index: Int,
    ) {
        playerConnection?.playQueue(songs, index, albumInfo?.title, finite = true)
    }

    fun downloadSongs(targetSongs: List<SongItem>) {
        requireDownloadNotifications {
            coroutineScope.launch {
                val completed = downloadManager.downloadAll(targetSongs)
                val total = targetSongs.distinctBy { it.id }.size
                Toast
                    .makeText(
                        context,
                        resources.getQuantityString(R.plurals.queued_songs, total, completed, total),
                        Toast.LENGTH_SHORT,
                    ).show()
            }
        }
    }

    var showMenu by remember { mutableStateOf(false) }
    var selectedMenuSong by remember { mutableStateOf<SongItem?>(null) }

    androidx.compose.runtime.LaunchedEffect(albumPage) {
        val page = albumPage ?: return@LaunchedEffect
        if (galleryItems.isEmpty()) {
            galleryItems =
                (listOf(page.album) + page.artistAlbums)
                    .distinctBy { it.id }
                    .map { DetailGalleryItem(it.id, it.title, it.thumbnail) }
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
                            text = albumInfo?.title ?: "",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = onBackClick,
                        colors =
                            IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor =
                                    if (scrollBehavior.state.overlappedFraction > 0.5f) {
                                        Color.Transparent
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f)
                                    },
                            ),
                    ) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                },
                actions = {
                    FilledTonalIconButton(
                        onClick = { showMenu = true },
                        colors =
                            IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor =
                                    if (scrollBehavior.state.overlappedFraction > 0.5f) {
                                        Color.Transparent
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f)
                                    },
                            ),
                    ) {
                        Icon(MetrolistIcons.Default.MoreVert, contentDescription = stringResource(R.string.more_actions))
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        val miniPlayerInset = LocalMiniPlayerBottomInset.current
        Box(modifier = Modifier.fillMaxSize().padding(bottom = miniPlayerInset)) {
            when {
                isLoading && albumInfo == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        com.metrolist.shared.ui.components
                            .ContainedLoadingIndicator()
                    }
                }

                error != null && albumInfo == null -> {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(text = error ?: stringResource(R.string.album_load_error))
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { viewModel.refresh() }) { Text(stringResource(R.string.retry)) }
                    }
                }

                songs.isEmpty() && albumInfo == null -> {
                    Column(
                        Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(stringResource(R.string.album_no_songs))
                    }
                }

                else -> {
                        albumInfo?.let { info ->
                            AlbumContent(
                                album = info,
                                songs = songs,
                                text = AlbumContentText(),
                                isFavorite = isFavorite,
                                onPlayAll = { playQueue(songs, 0) },
                                onShuffle = { playQueue(songs.shuffled(), 0) },
                                onFavorite = { viewModel.toggleFavorite(info, songs) },
                                onArtistClick = onArtistClick,
                                onTrackClick = { song, index ->
                                    if (song.id == currentSong?.id) {
                                        playerConnection?.togglePlayPause()
                                    } else {
                                        playQueue(songs, index)
                                    }
                                },
                                onTrackMenuClick = { selectedMenuSong = it },
                                currentSongId = currentSong?.id,
                                isPlaying = isPlaying,
                                description = albumPage?.description,
                                otherVersions = albumPage?.otherVersions.orEmpty(),
                                onAlbumClick = onAlbumClick,
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp),
                                header = {
                                    DetailArtGallery(
                                        items =
                                            if (galleryItems.isEmpty()) {
                                                listOf(DetailGalleryItem(info.id, info.title, info.thumbnail))
                                            } else {
                                                galleryItems
                                            },
                                        selectedId = selectedAlbumId,
                                        onItemSelected = { viewModel.loadAlbum(it.id) },
                                    )
                                }
                            )
                        }
                    }
                }

            if (isLoading && albumInfo != null) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = paddingValues.calculateTopPadding()),
                ) {
                    com.metrolist.shared.ui.components
                        .ContainedLoadingIndicator()
                }
            }
        }
    }

    albumInfo?.let { album ->
        if (showMenu) {
            AlbumMenu(
                album = album,
                onDismiss = { showMenu = false },
                onPlay = {
                    playQueue(songs, 0)
                    showMenu = false
                },
                onShuffle = {
                    playQueue(songs.shuffled(), 0)
                    showMenu = false
                },
                onDownload = { downloadSongs(songs) },
                onPlayNext = { songs.asReversed().forEach { playerConnection?.addToQueue(it, playNext = true) } },
                onAddToQueue = { songs.forEach { playerConnection?.addToQueue(it) } },
                onShare = {
                    context.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/browse/${album.id}")
                            },
                            null,
                        ),
                    )
                },
                onGoToArtist =
                    album.artists
                        .firstOrNull()
                        ?.id
                        ?.let { artistId -> { onArtistClick(artistId) } },
            )
        }
    }

    selectedMenuSong?.let { song ->
        SongMenu(
            song = song,
            isLiked = SongLikeState.isLiked(song.id),
            onDismiss = { selectedMenuSong = null },
            onPlayNext = { playerConnection?.addToQueue(song, playNext = true) },
            onAddToQueue = { playerConnection?.addToQueue(song) },
            onLike = { SongLikeState.toggleLike(song) },
            onDownload = { downloadSongs(listOf(song)) },
            onGoToAlbum = song.album?.id?.let { albumId -> { onAlbumClick(albumId) } },
            onGoToArtist =
                song.artists
                    .firstOrNull()
                    ?.id
                     ?.let { artistId -> { onArtistClick(artistId) } },
        )
    }
}

private fun formatDuration(durationSec: Long?): String {
    if (durationSec == null) return "0:00"
    val minutes = durationSec / 60
    val seconds = durationSec % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
