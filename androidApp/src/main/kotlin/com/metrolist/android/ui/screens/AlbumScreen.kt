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
import com.metrolist.android.ui.AlbumSeed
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
import com.metrolist.shared.ui.components.NowPlayingBars
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.SongStatusIcons
import com.valentinilk.shimmer.shimmer
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf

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
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back_button_desc))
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
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().focusGroup().focusRestorer(),
                        contentPadding =
                            androidx.compose.foundation.layout.PaddingValues(
                                top = 0.dp,
                                bottom = 16.dp,
                            ),
                    ) {
                        item {
                            Spacer(Modifier.height(paddingValues.calculateTopPadding()))
                        }
                        item {
                            DetailArtGallery(
                                items =
                                    galleryItems.ifEmpty {
                                        albumInfo?.let { listOf(DetailGalleryItem(it.id, it.title, it.thumbnail)) } ?: emptyList()
                                    },
                                selectedId = selectedAlbumId,
                                onItemSelected = { viewModel.loadAlbum(it.id) },
                            )
                        }

                        albumInfo?.let { loadedAlbum ->
                            item {
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 24.dp)
                                            .padding(top = 16.dp, bottom = 8.dp),
                                ) {
                                    AlbumHeaderInfo(
                                        albumInfo = loadedAlbum,
                                        songs = songs,
                                        description = albumPage?.description,
                                        isLoading = isLoading,
                                        onArtistClick = onArtistClick,
                                        onPlayAll = { playQueue(songs, 0) },
                                        onShuffle = { playQueue(songs.shuffled(), 0) },
                                        isFavorite = isFavorite,
                                        onFavorite = { viewModel.toggleFavorite(loadedAlbum, songs) },
                                    )
                                }
                            }
                        }

                        itemsIndexed(songs) { index, song ->
                            val isCurrentSong = song.id == currentSong?.id
                            val isLiked = SongLikeState.isLiked(song.id)
                            val shape =
                                when {
                                    songs.size == 1 -> {
                                        RoundedCornerShape(20.dp)
                                    }

                                    index == 0 -> {
                                        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 5.dp, bottomEnd = 5.dp)
                                    }

                                    index == songs.size - 1 -> {
                                        RoundedCornerShape(
                                            topStart = 5.dp,
                                            topEnd = 5.dp,
                                            bottomStart = 20.dp,
                                            bottomEnd = 20.dp,
                                        )
                                    }

                                    else -> {
                                        RoundedCornerShape(5.dp)
                                    }
                                }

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
                                        if (isCurrentSong) {
                                            playerConnection?.togglePlayPause()
                                        } else {
                                            playQueue(songs, index)
                                        }
                                    },
                                    onSwipeAddToQueue = { playerConnection?.addToQueue(song) },
                                    onSwipePlayNext = { playerConnection?.addToQueue(song, playNext = true) },
                                    onArtistClick = onArtistClick,
                                    onShowMenu = { selectedMenuSong = song },
                                )
                            }
                        }

                        val otherVersions = albumPage?.otherVersions ?: emptyList()
                        if (otherVersions.isNotEmpty()) {
                            item {
                                Column(modifier = Modifier.padding(top = 24.dp)) {
                                    Text(
                                        text = stringResource(R.string.other_versions),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                                    )
                                    LazyRow(
                                        modifier = Modifier.focusGroup().focusRestorer(),
                                        contentPadding =
                                            androidx.compose.foundation.layout
                                                .PaddingValues(horizontal = 24.dp),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        items(otherVersions.size) { i ->
                                            val album = otherVersions[i]
                                            OtherVersionItem(album, onClick = { onAlbumClick(album.id) })
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Spacer(Modifier.height(80.dp))
                        }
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

@Composable
private fun AlbumHeaderInfo(
    albumInfo: AlbumItem,
    songs: List<SongItem>,
    description: String?,
    isLoading: Boolean,
    onArtistClick: (String) -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    isFavorite: Boolean,
    onFavorite: () -> Unit,
) {
    var isDescriptionExpanded by remember { mutableStateOf(false) }

    val trackCount = pluralStringResource(R.plurals.n_track, songs.size, songs.size)

    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Text(
            text = albumInfo.title,
            style =
                MaterialTheme.typography.headlineMedium.copy(
                    lineHeight = 32.sp,
                ),
            fontWeight = FontWeight.Bold,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )

        val firstArtistId = albumInfo.artists.firstOrNull()?.id
        Text(
            text = albumInfo.artists.joinToString(", ") { it.name },
            style =
                MaterialTheme.typography.titleLarge.copy(
                    lineHeight = 26.sp,
                ),
            color = MaterialTheme.colorScheme.onSurface,
            modifier =
                firstArtistId?.let { artistId ->
                    Modifier.minimumInteractiveComponentSize().clickable { onArtistClick(artistId) }
                } ?: Modifier,
        )

        val defaultGenre = stringResource(R.string.album_default_genre)
        val metadata =
            buildString {
                append(defaultGenre) // The album model does not expose genre yet.
                albumInfo.year?.let { append(" • $it") }
                append(" • $trackCount")
                val totalDuration = songs.sumOf { it.duration ?: 0L }
                if (totalDuration > 0) {
                    val mins = totalDuration / 60
                    append(" • ${mins}m")
                }
            }
        Text(
            text = metadata,
            style =
                MaterialTheme.typography.bodyMedium.copy(
                    lineHeight = 20.sp,
                ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (!description.isNullOrBlank()) {
            val descriptionState = stringResource(if (isDescriptionExpanded) R.string.expanded else R.string.collapsed)
            Spacer(Modifier.height(8.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = if (isDescriptionExpanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .then(if (isLoading) Modifier.shimmer() else Modifier)
                        .semantics { stateDescription = descriptionState }
                        .clickable(
                            onClickLabel = stringResource(if (isDescriptionExpanded) R.string.collapse else R.string.expand),
                        ) { isDescriptionExpanded = !isDescriptionExpanded },
            )
        }

        Spacer(Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Button(
                onClick = onPlayAll,
                shape = RoundedCornerShape(100.dp),
                modifier =
                    Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
                Icon(
                    MetrolistIcons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.play),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }

            FilledTonalButton(
                onClick = onShuffle,
                shape = RoundedCornerShape(100.dp),
                modifier =
                    Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                colors =
                    ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                    ),
                contentPadding = PaddingValues(horizontal = 16.dp),
            ) {
                Icon(
                    MetrolistIcons.Default.Shuffle,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.shuffle),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }

            FilledTonalIconButton(
                onClick = onFavorite,
                modifier =
                    Modifier
                        .size(48.dp)
                        .semantics { selected = isFavorite },
                shape = CircleShape,
            ) {
                Icon(
                    if (isFavorite) MetrolistIcons.Filled.Favorite else MetrolistIcons.Default.FavoriteBorder,
                    contentDescription =
                        stringResource(
                            if (isFavorite) R.string.remove_from_favorites else R.string.add_to_favorites,
                        ),
                    modifier = Modifier.size(24.dp),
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
    onSwipeAddToQueue: () -> Unit,
    onSwipePlayNext: () -> Unit,
    onArtistClick: (String) -> Unit,
    onShowMenu: () -> Unit,
) {
    SwipeGestureHandler(
        onSwipeLeft = onSwipeAddToQueue,
        onSwipeRight = onSwipePlayNext,
        enabled = Settings.shared.swipeToSong,
    ) {
        Surface(
            color =
                if (isCurrentSong) {
                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f)
                },
            shape = shape,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 4.dp)
                    .combinedClickable(onClick = onClick, onLongClick = onShowMenu),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Box(
                    modifier = Modifier.width(40.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isCurrentSong) {
                        NowPlayingBars(isPlaying, MaterialTheme.colorScheme.primary, animated = !reduceVisualEffects)
                    } else {
                        Text(
                            text = "${index + 1}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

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
                                SongStatusIcons.Liked,
                                contentDescription = stringResource(R.string.song_liked),
                                modifier = Modifier.size(11.dp, 10.dp),
                                tint = Color.Unspecified,
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        if (song.libraryRemoveToken != null) {
                            Icon(
                                SongStatusIcons.Saved,
                                contentDescription = stringResource(R.string.song_saved_to_library_description),
                                modifier = Modifier.size(10.dp),
                                tint = Color.Unspecified,
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        if (song.isExplicit) {
                            Icon(
                                SongStatusIcons.Explicit,
                                contentDescription = stringResource(R.string.song_explicit_description),
                                modifier = Modifier.size(10.dp),
                                tint = Color.Unspecified,
                            )
                            Spacer(Modifier.width(4.dp))
                        }

                        Row(modifier = Modifier.weight(1f, fill = false)) {
                            Row(modifier = Modifier.weight(1f, fill = false).clipToBounds()) {
                                song.artists.forEachIndexed { i, artist ->
                                    Text(
                                        text = artist.name + (if (i < song.artists.size - 1) ", " else ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier =
                                            artist.id?.let { artistId ->
                                                Modifier.clickable { onArtistClick(artistId) }
                                            } ?: Modifier,
                                    )
                                }
                            }
                            song.duration?.let {
                                Text(
                                    text = " · " + formatDuration(it),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
                IconButton(onClick = onShowMenu) {
                    Icon(MetrolistIcons.Default.MoreVert, contentDescription = stringResource(R.string.more_actions))
                }
            }
        }
    }
}

@Composable
private fun OtherVersionItem(
    album: AlbumItem,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .width(140.dp)
                .clickable { onClick() },
    ) {
        AsyncImage(
            url = album.thumbnail ?: "",
            contentDescription = album.title,
            modifier =
                Modifier
                    .size(140.dp)
                    .clip(RoundedCornerShape(12.dp)),
            contentScale = ContentScale.Crop,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = album.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = stringResource(R.string.album_type_with_year, album.year ?: ""),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun formatDuration(durationSec: Long?): String {
    if (durationSec == null) return "0:00"
    val minutes = durationSec / 60
    val seconds = durationSec % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
