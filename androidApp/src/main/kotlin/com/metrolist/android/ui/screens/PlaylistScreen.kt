@file:OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.metrolist.android.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.util.UnstableApi
import coil3.ImageLoader
import coil3.request.ImageRequest
import com.metrolist.android.LocalIsTv
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.component.SwipeGestureHandler
import com.metrolist.android.ui.components.SongMetadataRow
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.android.ui.menu.PlaylistMenu
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.utils.shouldReduceVisualEffects
import com.metrolist.android.viewmodels.PlaylistViewModel
import com.metrolist.shared.model.PlaylistSongSort
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.playlistOccurrenceKey
import com.metrolist.shared.model.sortedForPlaylist
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.NowPlayingBars
import com.metrolist.shared.ui.components.PlaylistOrderControls
import com.metrolist.shared.ui.components.PlaylistOrderControlsText
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.SongStatusIcons
import com.valentinilk.shimmer.shimmer
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState

@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun PlaylistScreen(
    playlistId: String,
    galleryEnabled: Boolean = false,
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
    val suggestions by viewModel.suggestions
    val downloadedSongIds by viewModel.downloadedSongIds
    val libraryPlaylists by viewModel.libraryPlaylists
    var galleryItems by remember { mutableStateOf<List<DetailGalleryItem>>(emptyList()) }
    val isLoading by viewModel.isLoading
    val error by viewModel.errorMessage
    val operationState by viewModel.operationState
    val playerConnection = LocalPlayerConnection.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val reduceVisualEffects = remember(context) { shouldReduceVisualEffects(context) }
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val downloadManager: SongDownloadManager = koinInject()
    val imageLoader: ImageLoader = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    val currentSong by playerConnection?.currentSong?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val isPlaying by playerConnection?.isPlaying?.collectAsState(initial = false)
        ?: remember { mutableStateOf(false) }

    var showMenu by remember { mutableStateOf(false) }
    var selectedSongForMenu by remember { mutableStateOf<SongItem?>(null) }
    var showAddSongSheet by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var editName by remember(playlistInfo?.title) { mutableStateOf(playlistInfo?.title.orEmpty()) }
    var editDescription by remember(playlistInfo?.description) { mutableStateOf(playlistInfo?.description.orEmpty()) }
    var reorderMode by remember(playlistInfo?.id) { mutableStateOf(false) }
    var sortType by remember(playlistInfo?.id) { mutableStateOf(PlaylistSongSort.DATE_ADDED) }
    var sortDirection by remember(playlistInfo?.id) { mutableStateOf(SortDirection.ASCENDING) }
    val listState = rememberLazyListState()
    var selectionMode by remember(playlistInfo?.id) { mutableStateOf(false) }
    var selectedSongKeys by remember(playlistInfo?.id) { mutableStateOf(emptySet<String>()) }
    val isEditablePlaylist =
        playlistInfo?.isEditable == true &&
            playlistInfo?.id !in setOf("liked", "downloaded", "LP_LIKED", "LP_DOWNLOADED")
    val displayedSongs =
        remember(songs, sortType, sortDirection, reorderMode) {
            if (reorderMode) {
                songs
            } else {
                songs.sortedForPlaylist(sortType, sortDirection)
            }
        }

    fun occurrenceKey(song: SongItem): String = song.playlistOccurrenceKey(songs.indexOfFirst { it === song }.coerceAtLeast(0))

    fun lazyItemKey(song: SongItem): String = playlistSongItemKey(song, songs.indexOfFirst { it === song }.coerceAtLeast(0))
    val selectedSongs = displayedSongs.filter { occurrenceKey(it) in selectedSongKeys }
    val suggestionsTitle = stringResource(R.string.suggestions)

    androidx.compose.runtime.LaunchedEffect(songs, imageLoader, context) {
        snapshotFlow {
            val displayedKeys = displayedSongs.map(::lazyItemKey)
            val lastVisibleSongIndex =
                listState.layoutInfo.visibleItemsInfo
                    .mapNotNull { displayedKeys.indexOf(it.key).takeIf { index -> index >= 0 } }
                    .maxOrNull()
                    ?: -1
            displayedSongs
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
                        ImageRequest
                            .Builder(context)
                            .data(url)
                            .size(128, 128)
                            .build(),
                    )
                }
            }
    }

    val reorderableState =
        if (reorderMode) {
            rememberReorderableLazyListState(listState) { from, to ->
                val fromIndex = songs.indices.firstOrNull { playlistSongItemKey(songs[it], it) == from.key }
                val toIndex = songs.indices.firstOrNull { playlistSongItemKey(songs[it], it) == to.key }
                if (fromIndex != null && toIndex != null) viewModel.moveSong(fromIndex, toIndex)
            }
        } else {
            null
        }

    val isDragging = reorderableState?.isAnyItemDragging == true
    LaunchedEffect(isDragging) {
        if (!isDragging) {
            viewModel.commitPendingReorder()
        }
    }

    androidx.compose.runtime.LaunchedEffect(galleryEnabled, libraryPlaylists, playlistInfo) {
        val currentPlaylist = playlistInfo ?: return@LaunchedEffect
        val nextGalleryItems =
            (listOf(currentPlaylist) + libraryPlaylists.takeIf { galleryEnabled }.orEmpty())
                .distinctBy { it.id }
                .map { DetailGalleryItem(it.id, it.title, it.thumbnail) }
        if (
            galleryItems.isEmpty() ||
            galleryItems.none { it.id == currentPlaylist.id } ||
            (galleryEnabled && galleryItems.size == 1 && nextGalleryItems.size > 1)
        ) {
            galleryItems = nextGalleryItems
        }
    }

    LaunchedEffect(operationState.message) {
        val message = operationState.message ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.consumeOperationMessage()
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

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val miniPlayerInset = LocalMiniPlayerBottomInset.current

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (isEditablePlaylist) {
                ExtendedFloatingActionButton(
                    onClick = { showAddSongSheet = true },
                    icon = { Icon(MetrolistIcons.Default.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.add_a_song)) },
                    expanded = true,
                    modifier = Modifier.padding(bottom = miniPlayerInset),
                )
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    if (scrollBehavior.state.overlappedFraction > 0.5f) {
                        Text(
                            text = playlistInfo?.title ?: "",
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
                        Icon(MetrolistIcons.Default.MoreVert, contentDescription = stringResource(R.string.more))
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
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(bottom = miniPlayerInset),
        ) {
            when {
                isLoading && playlistInfo == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        com.metrolist.shared.ui.components
                            .ContainedLoadingIndicator()
                    }
                }

                error != null && playlistInfo == null -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                stringResource(
                                    R.string.error_with_message,
                                    error.orEmpty(),
                                ),
                            )
                            TextButton(onClick = { viewModel.loadPlaylist() }) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().focusGroup().focusRestorer(),
                        contentPadding =
                            PaddingValues(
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
                                        playlistInfo?.let { listOf(DetailGalleryItem(it.id, it.title, it.thumbnail)) } ?: emptyList()
                                    },
                                selectedId = playlistInfo?.id,
                                onItemSelected = { viewModel.loadPlaylist(it.id) },
                            )
                        }

                        item {
                            Column(
                                modifier =
                                    Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 24.dp)
                                        .padding(top = 16.dp, bottom = 8.dp),
                            ) {
                                PlaylistHeaderInfo(
                                    playlistInfo = playlistInfo,
                                    onPlayAll = {
                                        if (displayedSongs.isNotEmpty()) {
                                            playerConnection?.playQueue(displayedSongs, 0, playlistInfo?.title)
                                        }
                                    },
                                    onShuffle = {
                                        if (displayedSongs.isNotEmpty()) {
                                            playerConnection?.playQueue(displayedSongs.shuffled(), 0, playlistInfo?.title)
                                        }
                                    },
                                )
                            }
                        }

                        item {
                            PlaylistOrderControls(
                                text =
                                    PlaylistOrderControlsText(
                                        sortLabels =
                                            mapOf(
                                                PlaylistSongSort.DATE_ADDED to stringResource(R.string.sort_by_create_date),
                                                PlaylistSongSort.TITLE to stringResource(R.string.title),
                                                PlaylistSongSort.ARTIST to stringResource(R.string.sort_by_artist),
                                                PlaylistSongSort.ALBUM to stringResource(R.string.album),
                                                PlaylistSongSort.DURATION to stringResource(R.string.duration),
                                                PlaylistSongSort.YEAR to stringResource(R.string.sort_by_year),
                                            ),
                                        sortOptions = stringResource(R.string.sort_options),
                                        ascending = stringResource(R.string.playlist_direction_ascending),
                                        descending = stringResource(R.string.playlist_direction_descending),
                                        reorder = stringResource(R.string.playlist_reorder),
                                    ),
                                sort = sortType,
                                sortDirection = sortDirection,
                                reorderMode = reorderMode,
                                canReorder = isEditablePlaylist,
                                onSortChange = { sortType = it },
                                onSortDirectionChange = { sortDirection = it },
                                onReorderModeChange = {
                                    if (it) {
                                        sortType = PlaylistSongSort.DATE_ADDED
                                        sortDirection = SortDirection.ASCENDING
                                    }
                                    selectionMode = false
                                    selectedSongKeys = emptySet()
                                    reorderMode = it
                                },
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                            )
                        }

                        if (selectionMode) {
                            item {
                                Row(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(
                                                rememberScrollState(),
                                            ).padding(horizontal = 24.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    TextButton(onClick = {
                                        selectionMode = false
                                        selectedSongKeys = emptySet()
                                    }) { Text(stringResource(R.string.done)) }
                                    TextButton(onClick = {
                                        selectedSongKeys =
                                            if (selectedSongKeys.size == displayedSongs.size) {
                                                emptySet()
                                            } else {
                                                displayedSongs.mapTo(mutableSetOf(), ::occurrenceKey)
                                            }
                                    }) {
                                        Text(
                                            stringResource(
                                                if (selectedSongKeys.size ==
                                                    displayedSongs.size
                                                ) {
                                                    R.string.clear
                                                } else {
                                                    R.string.select_all
                                                },
                                            ),
                                        )
                                    }
                                    TextButton(enabled = selectedSongs.isNotEmpty(), onClick = {
                                        playerConnection?.playQueue(selectedSongs, 0, playlistInfo?.title)
                                    }) { Text(stringResource(R.string.play)) }
                                    TextButton(enabled = selectedSongs.isNotEmpty(), onClick = {
                                        selectedSongs.asReversed().forEach { playerConnection?.addToQueue(it, playNext = true) }
                                    }) { Text(stringResource(R.string.play_next)) }
                                    TextButton(enabled = selectedSongs.isNotEmpty(), onClick = {
                                        selectedSongs.forEach { playerConnection?.addToQueue(it) }
                                    }) { Text(stringResource(R.string.queue)) }
                                    TextButton(enabled = selectedSongs.isNotEmpty(), onClick = {
                                        downloadSongs(selectedSongs)
                                    }) { Text(stringResource(R.string.action_download)) }
                                    if (isEditablePlaylist) {
                                        TextButton(enabled = selectedSongs.isNotEmpty(), onClick = {
                                            viewModel.removeSongs(selectedSongs)
                                            selectedSongKeys = emptySet()
                                            selectionMode = false
                                        }) { Text(stringResource(R.string.remove)) }
                                    }
                                }
                            }
                        }

                        itemsIndexed(
                            items = displayedSongs,
                            key = { _, song -> lazyItemKey(song) },
                        ) { index, song ->
                            val isCurrentSong = song.id == currentSong?.id
                            val isLiked = SongLikeState.isLiked(song.id)
                            val occurrenceKey = occurrenceKey(song)

                            val shape =
                                when {
                                    displayedSongs.size == 1 -> {
                                        RoundedCornerShape(20.dp)
                                    }

                                    index == 0 -> {
                                        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 5.dp, bottomEnd = 5.dp)
                                    }

                                    index == displayedSongs.size - 1 -> {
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
                                val content: @Composable (Modifier) -> Unit = { dragHandleModifier ->
                                    TrackListItem(
                                        song = song,
                                        index = index,
                                        isPlaying = isCurrentSong && isPlaying,
                                        isCurrentSong = isCurrentSong,
                                        isLiked = isLiked,
                                        isDownloaded = downloadedSongIds.contains(song.id),
                                        isSelected = occurrenceKey in selectedSongKeys,
                                        selectionEnabled = !reorderMode,
                                        shape = shape,
                                        reduceVisualEffects = reduceVisualEffects,
                                        reorderMode = reorderMode,
                                        dragHandleModifier = dragHandleModifier,
                                        onClick = {
                                            if (selectionMode) {
                                                selectedSongKeys =
                                                    if (occurrenceKey in
                                                        selectedSongKeys
                                                    ) {
                                                        selectedSongKeys - occurrenceKey
                                                    } else {
                                                        selectedSongKeys +
                                                            occurrenceKey
                                                    }
                                            } else {
                                                playerConnection?.playQueue(displayedSongs, index, playlistInfo?.title)
                                            }
                                        },
                                        onLongClick = {
                                            if (!reorderMode) {
                                                selectionMode = true
                                                selectedSongKeys =
                                                    if (occurrenceKey in
                                                        selectedSongKeys
                                                    ) {
                                                        selectedSongKeys - occurrenceKey
                                                    } else {
                                                        selectedSongKeys +
                                                            occurrenceKey
                                                    }
                                            }
                                        },
                                        onMenuClick = {
                                            selectedSongForMenu = song
                                        },
                                        onSwipeAddToQueue = { playerConnection?.addToQueue(song) },
                                        onSwipePlayNext = { playerConnection?.addToQueue(song, playNext = true) },
                                        onSwipeRemove = {
                                            viewModel.removeSong(song)
                                        },
                                        canSwipeRemove = isEditablePlaylist && !reorderMode,
                                        onArtistClick = onArtistClick,
                                        onMoveUp =
                                            if (index > 0) {
                                                {
                                                    viewModel.moveSong(index, index - 1)
                                                    viewModel.commitPendingReorder()
                                                }
                                            } else {
                                                null
                                            },
                                        onMoveDown =
                                            if (index < displayedSongs.lastIndex) {
                                                {
                                                    viewModel.moveSong(index, index + 1)
                                                    viewModel.commitPendingReorder()
                                                }
                                            } else {
                                                null
                                            },
                                    )
                                }
                                if (reorderMode && reorderableState != null) {
                                    ReorderableItem(reorderableState, key = lazyItemKey(song)) {
                                        content(Modifier.draggableHandle())
                                    }
                                } else {
                                    content(Modifier)
                                }
                            }
                        }

                        if (suggestions.isNotEmpty()) {
                            item(key = "suggestions_title") {
                                Text(
                                    text = suggestionsTitle,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                                )
                            }
                            itemsIndexed(
                                items = suggestions,
                                key = { index, song -> "suggestion_${song.id}_$index" },
                            ) { index, song ->
                                val isCurrentSong = song.id == currentSong?.id
                                val shape =
                                    when {
                                        suggestions.size == 1 -> {
                                            RoundedCornerShape(20.dp)
                                        }

                                        index == 0 -> {
                                            RoundedCornerShape(
                                                topStart = 20.dp,
                                                topEnd = 20.dp,
                                                bottomStart = 5.dp,
                                                bottomEnd = 5.dp,
                                            )
                                        }

                                        index == suggestions.lastIndex -> {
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
                                TrackListItem(
                                    song = song,
                                    index = index,
                                    isPlaying = isCurrentSong && isPlaying,
                                    isCurrentSong = isCurrentSong,
                                    isLiked = SongLikeState.isLiked(song.id),
                                    isDownloaded = downloadedSongIds.contains(song.id),
                                    isSelected = false,
                                    selectionEnabled = false,
                                    shape = shape,
                                    reduceVisualEffects = reduceVisualEffects,
                                    reorderMode = false,
                                    dragHandleModifier = Modifier,
                                    onClick = { playerConnection?.playQueue(suggestions, index, suggestionsTitle) },
                                    onLongClick = {},
                                    onMenuClick = { selectedSongForMenu = song },
                                    onSwipeAddToQueue = { playerConnection?.addToQueue(song) },
                                    onSwipePlayNext = { playerConnection?.addToQueue(song, playNext = true) },
                                    onSwipeRemove = {},
                                    canSwipeRemove = false,
                                    onArtistClick = onArtistClick,
                                    onMoveUp = null,
                                    onMoveDown = null,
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
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = paddingValues.calculateTopPadding()),
                ) {
                    com.metrolist.shared.ui.components
                        .ContainedLoadingIndicator()
                }
            }
            if (operationState.inProgressSongIds.isNotEmpty()) {
                LinearProgressIndicator(
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .fillMaxWidth()
                            .padding(top = paddingValues.calculateTopPadding()),
                )
            }
        }

        playlistInfo?.let { playlist ->
            if (showMenu) {
                PlaylistMenu(
                    playlist = playlist,
                    onDismiss = { showMenu = false },
                    onPlay = {
                        playerConnection?.playQueue(displayedSongs, 0, playlist.title)
                        showMenu = false
                    },
                    onShuffle = {
                        playerConnection?.playQueue(displayedSongs.shuffled(), 0, playlist.title)
                        showMenu = false
                    },
                    onDownload = { downloadSongs(displayedSongs) },
                    onShare = {
                        val intent =
                            android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    android.content.Intent.EXTRA_TEXT,
                                    "https://music.youtube.com/playlist?list=${playlist.id.removePrefix("VL")}",
                                )
                            }
                        context.startActivity(android.content.Intent.createChooser(intent, resources.getString(R.string.share_playlist)))
                    },
                    onPlayNext = {
                        displayedSongs.asReversed().forEach { playerConnection?.addToQueue(it, playNext = true) }
                    },
                    onAddToQueue = {
                        displayedSongs.forEach { playerConnection?.addToQueue(it) }
                    },
                    onRename =
                        if (isEditablePlaylist) {
                            {
                                editName = playlist.title
                                editDescription = playlist.description.orEmpty()
                                showRenameDialog = true
                            }
                        } else {
                            null
                        },
                    onDelete =
                        if (isEditablePlaylist) {
                            { showDeleteDialog = true }
                        } else {
                            null
                        },
                )
            }
        }

        if (showRenameDialog) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showRenameDialog = false },
                title = { Text(stringResource(R.string.edit_playlist)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedTextField(
                            value = editName,
                            onValueChange = { editName = it },
                            label = { Text(stringResource(R.string.playlist_name)) },
                            singleLine = true,
                        )
                        OutlinedTextField(
                            value = editDescription,
                            onValueChange = { editDescription = it },
                            label = { Text(stringResource(R.string.description)) },
                            minLines = 3,
                            maxLines = 6,
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        enabled = editName.isNotBlank(),
                        onClick = {
                            viewModel.updatePlaylist(editName, editDescription) { result ->
                                result.onFailure {
                                    Toast
                                        .makeText(
                                            context,
                                            localizePlaylistFailure(resources, it.message, R.string.playlist_update_failed),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                }
                            }
                            showRenameDialog = false
                        },
                    ) { Text(stringResource(R.string.save)) }
                },
                dismissButton = { TextButton(onClick = { showRenameDialog = false }) { Text(stringResource(R.string.cancel)) } },
            )
        }

        if (showDeleteDialog) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = { Text(stringResource(R.string.delete_playlist_question)) },
                text = { Text(stringResource(R.string.delete_playlist_description)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showDeleteDialog = false
                            viewModel.deletePlaylist { result ->
                                result.onSuccess { onBackClick() }
                                result.onFailure {
                                    Toast
                                        .makeText(
                                            context,
                                            localizePlaylistFailure(resources, it.message, R.string.delete_failed),
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                }
                            }
                        },
                    ) { Text(stringResource(R.string.delete)) }
                },
                dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text(stringResource(R.string.cancel)) } },
            )
        }

        if (showAddSongSheet) {
            AddSongSheet(
                existingSongIds = songs.mapTo(mutableSetOf()) { it.id },
                onDismiss = { showAddSongSheet = false },
                onAddSong = { song, allowDuplicate ->
                    viewModel.addSong(song, allowDuplicate)
                },
            )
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
private fun AddSongSheet(
    existingSongIds: Set<String>,
    onDismiss: () -> Unit,
    onAddSong: (SongItem, Boolean) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var isSearching by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<SongItem>>(emptyList()) }
    val scope = rememberCoroutineScope()
    var duplicateSong by remember { mutableStateOf<SongItem?>(null) }

    AdaptiveModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.add_a_song),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
            )
            val textFieldState = rememberTextFieldState(initialText = query)
            val latestQuery by rememberUpdatedState(query)
            val scopeForSearch = rememberCoroutineScope()

            LaunchedEffect(query) {
                if (textFieldState.text.toString() != query) {
                    textFieldState.setTextAndPlaceCursorAtEnd(query)
                }
            }

            LaunchedEffect(textFieldState) {
                snapshotFlow { textFieldState.text.toString() }
                    .collect { text ->
                        if (text != latestQuery) {
                            query = text
                        }
                    }
            }

            val searchBarColors =
                SearchBarDefaults.colors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SearchBar(
                    inputField = {
                        SearchBarDefaults.InputField(
                            state = textFieldState,
                            onSearch = {
                                scopeForSearch.launch {
                                    isSearching = true
                                    results =
                                        GlobalYouTubeRepository.instance
                                            .searchFiltered(textFieldState.text.toString(), SearchFilter.SONG)
                                            .items
                                            .filterIsInstance<SongItem>()
                                    isSearching = false
                                }
                            },
                            expanded = true,
                            onExpandedChange = {},
                            modifier = Modifier.weight(1f),
                            placeholder = { Text(stringResource(R.string.search_songs)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = MetrolistIcons.Default.Search,
                                    contentDescription = null,
                                )
                            },
                            trailingIcon = {
                                if (query.isNotEmpty()) {
                                    IconButton(onClick = { query = "" }) {
                                        Icon(
                                            imageVector = MetrolistIcons.Default.Clear,
                                            contentDescription = null,
                                        )
                                    }
                                }
                            },
                            colors = searchBarColors.inputFieldColors,
                        )
                    },
                    expanded = false,
                    onExpandedChange = {},
                    modifier = Modifier.weight(1f),
                    colors = searchBarColors,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    windowInsets = WindowInsets(0),
                    content = {},
                )
                Button(
                    onClick = {
                        if (query.isBlank()) return@Button
                        scope.launch {
                            isSearching = true
                            results =
                                GlobalYouTubeRepository.instance
                                    .searchFiltered(query, SearchFilter.SONG)
                                    .items
                                    .filterIsInstance<SongItem>()
                            isSearching = false
                        }
                    },
                ) {
                    Text(stringResource(R.string.search))
                }
            }
            if (isSearching) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    com.metrolist.shared.ui.components
                        .ContainedLoadingIndicator()
                }
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 420.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    itemsIndexed(results, key = { index, song -> "add_${song.id}_$index" }) { _, song ->
                        AddSongResultRow(
                            song = song,
                            onClick = {
                                if (song.id in existingSongIds) {
                                    duplicateSong = song
                                } else {
                                    onAddSong(song, false)
                                    onDismiss()
                                }
                            },
                        )
                    }
                }
            }
        }
    }
    duplicateSong?.let { song ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { duplicateSong = null },
            title = { Text(stringResource(R.string.duplicate_song)) },
            text = { Text(stringResource(R.string.song_already_in_playlist, song.title)) },
            confirmButton = {
                TextButton(onClick = {
                    onAddSong(song, true)
                    duplicateSong = null
                    onDismiss()
                }) { Text(stringResource(R.string.add_anyway)) }
            },
            dismissButton = { TextButton(onClick = { duplicateSong = null }) { Text(stringResource(R.string.skip)) } },
        )
    }
}

@Composable
private fun AddSongResultRow(
    song: SongItem,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
        shape = RoundedCornerShape(16.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                url = song.thumbnail ?: "",
                contentDescription = null,
                modifier =
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                SongMetadataRow(song)
            }
            Icon(MetrolistIcons.Default.Add, contentDescription = stringResource(R.string.add))
        }
    }
}

@Composable
private fun PlaylistHeaderInfo(
    playlistInfo: com.metrolist.shared.model.PlaylistItem?,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
        Text(
            text = playlistInfo?.title ?: "",
            style =
                MaterialTheme.typography.headlineMedium.copy(
                    lineHeight = 32.sp,
                ),
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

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
    isDownloaded: Boolean,
    isSelected: Boolean,
    selectionEnabled: Boolean,
    shape: Shape,
    reduceVisualEffects: Boolean,
    reorderMode: Boolean,
    dragHandleModifier: Modifier,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onMenuClick: () -> Unit,
    onSwipeAddToQueue: () -> Unit,
    onSwipePlayNext: () -> Unit,
    onSwipeRemove: () -> Unit,
    canSwipeRemove: Boolean,
    onArtistClick: (String) -> Unit,
    onMoveUp: (() -> Unit)?,
    onMoveDown: (() -> Unit)?,
) {
    val swipeToSong = Settings.shared.swipeToSong
    val swipeToRemoveSong = Settings.shared.swipeToRemoveSong && canSwipeRemove
    val isTv = LocalIsTv.current
    SwipeGestureHandler(
        onSwipeLeft =
            when {
                swipeToRemoveSong -> onSwipeRemove
                swipeToSong -> onSwipeAddToQueue
                else -> ({})
            },
        onSwipeRight = if (swipeToSong) onSwipePlayNext else ({}),
        enabled = swipeToSong || swipeToRemoveSong,
    ) {
        Surface(
            color =
                if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else if (isCurrentSong) {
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
                    .then(
                        if (selectionEnabled) {
                            Modifier.semantics { selected = isSelected }
                        } else {
                            Modifier
                        },
                    ).combinedClickable(onClick = onClick, onLongClick = onLongClick),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Box(
                    modifier = Modifier.size(48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    AsyncImage(
                        url = song.thumbnail ?: "",
                        contentDescription = null,
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    if (isCurrentSong) {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center,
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
                                contentDescription = stringResource(R.string.saved_to_your_library),
                                modifier = Modifier.size(10.dp),
                                tint = Color.Unspecified,
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        if (isDownloaded) {
                            Icon(
                                SongStatusIcons.Downloaded,
                                contentDescription = stringResource(R.string.filter_downloaded),
                                modifier = Modifier.size(11.dp),
                                tint = Color.Unspecified,
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        if (song.isExplicit) {
                            Icon(
                                SongStatusIcons.Explicit,
                                contentDescription = stringResource(R.string.explicit),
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

                if (reorderMode) {
                    if (isTv) {
                        IconButton(onClick = { onMoveUp?.invoke() }, enabled = onMoveUp != null) {
                            Icon(
                                MetrolistIcons.Outlined.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.move_up),
                                modifier = Modifier.size(24.dp).graphicsLayer { rotationZ = 180f },
                            )
                        }
                        IconButton(onClick = { onMoveDown?.invoke() }, enabled = onMoveDown != null) {
                            Icon(
                                MetrolistIcons.Outlined.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.move_down),
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier.size(48.dp).then(dragHandleModifier),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                MetrolistIcons.Outlined.DragHandle,
                                contentDescription = stringResource(R.string.drag_to_reorder),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                    }
                } else {
                    IconButton(onClick = onMenuClick) {
                        Icon(
                            MetrolistIcons.Default.MoreVert,
                            contentDescription = stringResource(R.string.more),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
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

private fun localizePlaylistFailure(
    resources: android.content.res.Resources,
    message: String?,
    fallback: Int,
): String = message ?: resources.getString(fallback)

private fun playlistSongItemKey(
    song: SongItem,
    index: Int,
): String = "playlist_song:${song.playlistSetVideoId ?: song.playlistOccurrenceKey(index)}"

private const val PlaylistArtworkPrefetchCount = 10
