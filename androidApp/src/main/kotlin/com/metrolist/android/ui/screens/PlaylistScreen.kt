@file:OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.metrolist.android.ui.screens

import android.widget.Toast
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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import coil3.ImageLoader
import coil3.request.ImageRequest
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.component.SwipeGestureHandler
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.android.ui.menu.PlaylistMenu
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.utils.HapticType
import com.metrolist.android.utils.rememberHapticManager
import com.metrolist.android.viewmodels.PlaylistViewModel
import com.metrolist.shared.model.PlaylistSongSort
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.filterForPlaylistSearch
import com.metrolist.shared.model.playlistLazyItemKey
import com.metrolist.shared.model.playlistOccurrenceKey
import com.metrolist.shared.model.sortedForPlaylist
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.DetailArtGallery
import com.metrolist.shared.ui.components.DetailGalleryItem
import com.metrolist.shared.ui.components.PlaylistOrderControls
import com.metrolist.shared.ui.components.PlaylistOrderControlsText
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.SongStatusIcons
import com.metrolist.shared.ui.screens.PlaylistContent
import com.metrolist.shared.ui.screens.playlistContentText
import com.metrolist.shared.ui.screens.playlistOrderControlsText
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
    galleryEnabled: Boolean = false,
    viewModel: PlaylistViewModel =
        koinViewModel(
            key = playlistId,
            parameters = { parametersOf(playlistId) },
        ),
    onBackClick: () -> Unit = {},
    onArtistClick: (String) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
) {
    val playlistInfo by viewModel.playlistInfo
    val songs by viewModel.songs
    val suggestions by viewModel.suggestions
    val downloadedSongIds by viewModel.downloadedSongIds
    val libraryPlaylists by viewModel.libraryPlaylists
    val isFavorite by viewModel.isFavorite
    var galleryItems by remember { mutableStateOf<List<DetailGalleryItem>>(emptyList()) }
    val isLoading by viewModel.isLoading
    val error by viewModel.errorMessage
    val operationState by viewModel.operationState
    val playerConnection = LocalPlayerConnection.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val downloadManager: SongDownloadManager = koinInject()
    val imageLoader: ImageLoader = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    val currentSong by playerConnection?.currentSong?.collectAsState(initial = null)
        ?: remember { mutableStateOf(null) }
    val isPlaying by playerConnection?.isPlaying?.collectAsState(initial = false)
        ?: remember { mutableStateOf(false) }
    val hapticManager = rememberHapticManager()

    var showMenu by remember { mutableStateOf(false) }
    var selectedSongForMenu by remember { mutableStateOf<SongItem?>(null) }
    var showAddSongSheet by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var editName by remember(playlistInfo?.title) { mutableStateOf(playlistInfo?.title.orEmpty()) }
    var editDescription by remember(playlistInfo?.description) { mutableStateOf(playlistInfo?.description.orEmpty()) }
    var reorderMode by remember(playlistInfo?.id) { mutableStateOf(false) }
    var searchMode by remember(playlistInfo?.id) { mutableStateOf(false) }
    var searchQuery by remember(playlistInfo?.id) { mutableStateOf("") }
    var sortType by remember { mutableStateOf(Settings.shared.playlistSongSort) }
    var sortDirection by remember { mutableStateOf(Settings.shared.playlistSongSortDirection) }
    val listState = rememberLazyListState()
    var selectionMode by remember(playlistInfo?.id) { mutableStateOf(false) }
    var selectedSongKeys by remember(playlistInfo?.id) { mutableStateOf(emptySet<String>()) }
    val isEditablePlaylist =
        playlistInfo?.isEditable == true &&
            playlistInfo?.id !in setOf("liked", "downloaded", "LP_LIKED", "LP_DOWNLOADED")
    val displayedSongs =
        remember(songs, sortType, sortDirection, reorderMode, searchQuery) {
            val ordered = if (reorderMode) songs else songs.sortedForPlaylist(sortType, sortDirection)
            ordered.filterForPlaylistSearch(searchQuery)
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
                .take(PLAYLIST_ARTWORK_PREFETCH_COUNT)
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
    val isWideLayout = LocalWindowInfo.current.containerSize.width >= with(LocalDensity.current) { 840.dp.roundToPx() }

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
                    if (searchMode) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(stringResource(R.string.search_songs)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().heightIn(max = 56.dp),
                        )
                    } else if (scrollBehavior.state.overlappedFraction > 0.5f) {
                        Text(
                            text = playlistInfo?.title ?: "",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    if (!isWideLayout || scrollBehavior.state.overlappedFraction > 0.5f) {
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
                    }
                },
                actions = {
                    if (!reorderMode) {
                        FilledTonalIconButton(
                            onClick = {
                                searchMode = !searchMode
                                if (!searchMode) searchQuery = ""
                            },
                            colors =
                                IconButtonDefaults.filledTonalIconButtonColors(
                                    containerColor =
                                        if (scrollBehavior.state.overlappedFraction > 0.5f || searchMode) {
                                            Color.Transparent
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.8f)
                                        },
                                ),
                        ) {
                            Icon(
                                if (searchMode) MetrolistIcons.Default.Close else MetrolistIcons.Default.Search,
                                contentDescription =
                                    stringResource(if (searchMode) R.string.clear_search else R.string.search_songs),
                            )
                        }
                    }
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
        Box(modifier = Modifier.fillMaxSize()) {
            PlaylistContent(
                playlist = playlistInfo,
                songs = displayedSongs,
                text = playlistContentText(),
                onPlayAll = {
                    if (displayedSongs.isNotEmpty()) {
                        playerConnection?.playQueue(displayedSongs, 0, playlistInfo?.title, finite = true)
                    }
                },
                onShuffle = {
                    if (displayedSongs.isNotEmpty()) {
                        playerConnection?.playQueue(displayedSongs.shuffled(), 0, playlistInfo?.title, finite = true)
                    }
                },
                onTrackClick = { _, index ->
                    if (index >= displayedSongs.size) {
                        val suggestionIndex = index - displayedSongs.size
                        playerConnection?.playQueue(suggestions, suggestionIndex, suggestionsTitle)
                    } else if (selectionMode) {
                        val song = displayedSongs[index]
                        val key = occurrenceKey(song)
                        selectedSongKeys = if (key in selectedSongKeys) selectedSongKeys - key else selectedSongKeys + key
                    } else {
                        playerConnection?.playQueue(displayedSongs, index, playlistInfo?.title, finite = true)
                    }
                },
                onTrackMenuClick = { if (!reorderMode) selectedSongForMenu = it },
                onTrackLongClick = { song ->
                    if (!reorderMode) {
                        selectionMode = true
                        selectedSongKeys = selectedSongKeys.toggle(occurrenceKey(song))
                    }
                },
                onBackClick = onBackClick.takeIf { isWideLayout },
                listState = listState,
                contentPadding =
                    PaddingValues(
                        top = paddingValues.calculateTopPadding(),
                        bottom =
                            paddingValues.calculateBottomPadding() +
                                miniPlayerInset +
                                if (isEditablePlaylist) 96.dp else 16.dp,
                    ),
                currentSongId = currentSong?.id,
                isPlaying = isPlaying,
                suggestions = suggestions.takeIf { searchQuery.isBlank() }.orEmpty(),
                reorderMode = reorderMode,
                onArtistClick = onArtistClick,
                onReorder = viewModel::moveSong,
                onReorderDragStarted = {
                    hapticManager.performHapticFeedback(HapticType.LONG_PRESS)
                },
                onReorderFinished = viewModel::commitPendingReorder,
                isFavorite = isFavorite,
                onFavorite =
                    if (playlistInfo?.id !in setOf("liked", "downloaded", "LP_LIKED", "LP_DOWNLOADED")) {
                        { viewModel.toggleFavorite() }
                    } else {
                        null
                    },
                header = {
                    DetailArtGallery(
                        items =
                            galleryItems.ifEmpty {
                                playlistInfo?.let { listOf(DetailGalleryItem(it.id, it.title, it.thumbnail)) } ?: emptyList()
                            },
                        selectedId = playlistInfo?.id,
                        onItemSelected = { viewModel.loadPlaylist(it.id) },
                    )
                },
                orderControls = {
                    PlaylistOrderControls(
                        text = playlistOrderControlsText(),
                        sort = sortType,
                        sortDirection = sortDirection,
                        reorderMode = reorderMode,
                        canReorder = isEditablePlaylist,
                        onSortChange = {
                            sortType = it
                            Settings.shared.playlistSongSort = it
                        },
                        onSortDirectionChange = {
                            sortDirection = it
                            Settings.shared.playlistSongSortDirection = it
                        },
                        onReorderModeChange = {
                            selectionMode = false
                            selectedSongKeys = emptySet()
                            searchMode = false
                            searchQuery = ""
                            reorderMode = it
                        },
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                    )
                },
                selectionControls = {
                    if (selectionMode) {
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
                                playerConnection?.playQueue(selectedSongs, 0, playlistInfo?.title, finite = true)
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
                },
                trackTrailingContent =
                    if (selectionMode) {
                        { song, _ ->
                            val key = occurrenceKey(song)
                            Checkbox(
                                checked = key in selectedSongKeys,
                                onCheckedChange = { selectedSongKeys = selectedSongKeys.toggle(key) },
                            )
                        }
                    } else {
                        { song, _ ->
                            if (song.id in downloadedSongIds) {
                                Icon(
                                    SongStatusIcons.Downloaded,
                                    contentDescription = stringResource(R.string.downloaded),
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    },
                trackContainer = { song, isSuggestion, content ->
                    val canRemove =
                        !isSuggestion && isEditablePlaylist && !reorderMode && Settings.shared.swipeToRemoveSong
                    SwipeGestureHandler(
                        onSwipeLeft = {
                            if (canRemove) {
                                viewModel.removeSong(song)
                            } else {
                                playerConnection?.addToQueue(song)
                            }
                        },
                        onSwipeRight = { playerConnection?.addToQueue(song, playNext = true) },
                        enabled = canRemove || Settings.shared.swipeToSong,
                        content = content,
                    )
                },
            )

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
                        playerConnection?.playQueue(displayedSongs, 0, playlist.title, finite = true)
                        showMenu = false
                    },
                    onShuffle = {
                        playerConnection?.playQueue(displayedSongs.shuffled(), 0, playlist.title, finite = true)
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

        selectedSongForMenu?.let { song ->
            SongMenu(
                song = song,
                isLiked = SongLikeState.isLiked(song.id),
                onDismiss = { selectedSongForMenu = null },
                onStartRadio = { playerConnection?.startRadio(song) },
                onPlayNext = { playerConnection?.addToQueue(song, playNext = true) },
                onAddToQueue = { playerConnection?.addToQueue(song) },
                onLike = { SongLikeState.toggleLike(song) },
                onShare = {
                    val intent =
                        android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(android.content.Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.id}")
                        }
                    context.startActivity(android.content.Intent.createChooser(intent, resources.getString(R.string.share_song)))
                },
                onDownload = { downloadSongs(listOf(song)) },
                onGoToAlbum = song.album?.id?.let { albumId -> { onAlbumClick(albumId) } },
                onGoToArtist =
                    song.artists
                        .firstOrNull()
                        ?.id
                        ?.let { artistId -> { onArtistClick(artistId) } },
                onRemove = if (isEditablePlaylist) ({ viewModel.removeSong(song) }) else null,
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

    com.metrolist.android.ui.component.AdaptiveModalBottomSheet(onDismissRequest = onDismiss) {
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
    androidx.compose.material3.Surface(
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
            com.metrolist.shared.ui.components.images.AsyncImage(
                url = song.thumbnail ?: "",
                contentDescription = null,
                modifier =
                    Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(8.dp)),
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                com.metrolist.android.ui.components
                    .SongMetadataRow(song)
            }
            Icon(MetrolistIcons.Default.Add, contentDescription = stringResource(R.string.add))
        }
    }
}

private fun localizePlaylistFailure(
    resources: android.content.res.Resources,
    message: String?,
    fallback: Int,
): String = message ?: resources.getString(fallback)

private fun Set<String>.toggle(value: String): Set<String> = if (value in this) this - value else this + value

private fun playlistSongItemKey(
    song: SongItem,
    index: Int,
): String = "playlist_song:${song.playlistLazyItemKey(index)}"

private const val PLAYLIST_ARTWORK_PREFETCH_COUNT = 10
