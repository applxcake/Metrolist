@file:OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
)

package com.metrolist.android.ui.screens

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import coil3.ImageLoader
import coil3.request.ImageRequest
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.LocalPlaylistAdder
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.component.SwipeGestureHandler
import com.metrolist.android.ui.components.SongMetadataRow
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.android.ui.menu.CollectionExportDialog
import com.metrolist.android.ui.menu.PlaylistMenu
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.ui.utils.appBarScrollBehavior
import com.metrolist.android.viewmodels.PlaylistViewModel
import com.metrolist.shared.api.PlaylistRemovalFailedException
import com.metrolist.shared.db.isHistoryPlaylistId
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_cannot_be_undone
import com.metrolist.shared.generated.resources.action_download
import com.metrolist.shared.generated.resources.add
import com.metrolist.shared.generated.resources.add_a_song
import com.metrolist.shared.generated.resources.add_anyway
import com.metrolist.shared.generated.resources.add_to_playlist
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.choose_from_library
import com.metrolist.shared.generated.resources.clear
import com.metrolist.shared.generated.resources.delete
import com.metrolist.shared.generated.resources.delete_failed
import com.metrolist.shared.generated.resources.delete_playlist_question
import com.metrolist.shared.generated.resources.description
import com.metrolist.shared.generated.resources.done
import com.metrolist.shared.generated.resources.duplicate_song
import com.metrolist.shared.generated.resources.edit_playlist
import com.metrolist.shared.generated.resources.edit_playlist_cover
import com.metrolist.shared.generated.resources.edit_playlist_cover_note
import com.metrolist.shared.generated.resources.edit_playlist_cover_note_wait
import com.metrolist.shared.generated.resources.error_occurred
import com.metrolist.shared.generated.resources.error_unknown
import com.metrolist.shared.generated.resources.logo
import com.metrolist.shared.generated.resources.more
import com.metrolist.shared.generated.resources.ok
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.play_next
import com.metrolist.shared.generated.resources.playlist_cover_update_failed
import com.metrolist.shared.generated.resources.playlist_name
import com.metrolist.shared.generated.resources.playlist_update_failed
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.queued_songs
import com.metrolist.shared.generated.resources.remove_custom_image
import com.metrolist.shared.generated.resources.remove_from_library
import com.metrolist.shared.generated.resources.remove_from_playlist
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.search_songs
import com.metrolist.shared.generated.resources.select_all
import com.metrolist.shared.generated.resources.share_playlist
import com.metrolist.shared.generated.resources.share_song
import com.metrolist.shared.generated.resources.skip
import com.metrolist.shared.generated.resources.song_already_in_playlist
import com.metrolist.shared.generated.resources.suggestions
import com.metrolist.shared.model.PlaylistPresentationOptions
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.filterForPlaylistSearch
import com.metrolist.shared.model.playlistOccurrenceKey
import com.metrolist.shared.model.sortedForPlaylist
import com.metrolist.shared.settings.HiddenLibraryItems
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.CollectionLoadingPlaceholder
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.PlaylistOrderControls
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.haptics.HapticType
import com.metrolist.shared.ui.haptics.rememberHapticManager
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.screens.PlaylistContent
import com.metrolist.shared.ui.screens.playlistContentText
import com.metrolist.shared.ui.screens.playlistOrderControlsText
import com.metrolist.shared.ui.theme.uiEnhanced
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject
import org.koin.core.parameter.parametersOf
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@UnstableApi
@Composable
fun PlaylistScreen(
    playlistId: String,
    thumbnailHint: String? = null,
    viewModel: PlaylistViewModel =
        koinViewModel(
            key = playlistId,
            parameters = { parametersOf(playlistId) },
        ),
    onBackClick: () -> Unit = {},
    onArtistClick: (String) -> Unit = {},
    onAlbumClick: (String) -> Unit = {},
) {
    val sharePlaylistText = stringResource(Res.string.share_playlist)
    val shareSongText = stringResource(Res.string.share_song)

    val playlistInfo by viewModel.playlistInfo
    val songs by viewModel.songs
    val suggestions by viewModel.suggestions
    val downloadedSongIds by viewModel.downloadedSongIds
    val isFavorite by viewModel.isFavorite
    val isLoading by viewModel.isLoading
    val page by viewModel.page
    val isLoadingMore by viewModel.isLoadingMore
    val errorMessage by viewModel.errorMessage
    val operationState by viewModel.operationState
    val playerConnection = LocalPlayerConnection.current
    val coverUpdateFailedText = stringResource(Res.string.playlist_cover_update_failed)
    val updateFailedText = stringResource(Res.string.playlist_update_failed)
    val deleteFailedText = stringResource(Res.string.delete_failed)
    val errorOccurredText = stringResource(Res.string.error_occurred)
    val context = LocalContext.current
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
    val addToPlaylist = LocalPlaylistAdder.current
    var exportSongs by remember { mutableStateOf<List<SongItem>?>(null) }
    var selectedSongForMenu by remember { mutableStateOf<SongItem?>(null) }
    var showAddSongSheet by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var editName by remember(playlistInfo?.title) { mutableStateOf(playlistInfo?.title.orEmpty()) }
    var editDescription by remember(playlistInfo?.description) { mutableStateOf(playlistInfo?.description.orEmpty()) }
    var reorderMode by remember(playlistInfo?.id) { mutableStateOf(false) }
    var searchQuery by remember(playlistInfo?.id) { mutableStateOf("") }
    var searchOpen by remember(playlistInfo?.id) { mutableStateOf(false) }
    var sortType by remember { mutableStateOf(Settings.shared.playlistSongSort) }
    var sortDirection by remember { mutableStateOf(Settings.shared.playlistSongSortDirection) }
    val listState = rememberLazyListState()
    var selectionMode by remember(playlistInfo?.id) { mutableStateOf(false) }
    var selectedSongKeys by remember(playlistInfo?.id) { mutableStateOf(emptySet<String>()) }
    val isEditablePlaylist =
        playlistInfo?.isEditable == true &&
            playlistInfo?.id !in setOf("liked", "downloaded", "LP_LIKED", "LP_DOWNLOADED")
    val isLocalPlaylist = playlistInfo?.isLocal == true || playlistId.startsWith("LP")
    val canRemoveFromLibrary = !isLocalPlaylist && (isFavorite || isEditablePlaylist)
    val canEditCover =
        playlistId !in setOf("liked", "downloaded", "LP_LIKED", "LP_DOWNLOADED") &&
            (isEditablePlaylist || (isLocalPlaylist && playlistId.startsWith("LP")))
    val canEditSingle = isEditablePlaylist || canEditCover
    var showCoverNoteDialog by remember { mutableStateOf(false) }
    var isCoverUploading by remember { mutableStateOf(false) }

    fun coverFiles(id: String): List<File> {
        val dir = File(context.filesDir, "playlist_covers")
        return dir
            .listFiles { _, name ->
                name == "$id.jpg" || (name.startsWith("${id}_") && name.endsWith(".jpg"))
            }?.toList()
            .orEmpty()
    }

    fun persistLocalCoverBytes(
        bytes: ByteArray,
        id: String,
    ): String? =
        runCatching {
            val coversDir = File(context.filesDir, "playlist_covers").apply { mkdirs() }
            val dest = File(coversDir, "${id}_${System.currentTimeMillis()}.jpg")
            dest.outputStream().use { output -> output.write(bytes) }
            coverFiles(id).filter { it.absolutePath != dest.absolutePath }.forEach { runCatching { it.delete() } }
            dest.absolutePath
        }.getOrNull()

    var stagedCoverUri by remember { mutableStateOf<Uri?>(null) }
    var stagedCoverBytes by remember { mutableStateOf<ByteArray?>(null) }
    var stagedCoverRemove by remember { mutableStateOf(false) }

    fun handleRemoveCover() {
        val info = playlistInfo ?: return
        viewModel.removePlaylistCover { result ->
            result.onSuccess { coverFiles(info.id).forEach { runCatching { it.delete() } } }
            result.onFailure {
                Toast.makeText(context, coverUpdateFailedText, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun clearStagedCover() {
        stagedCoverUri = null
        stagedCoverBytes = null
        stagedCoverRemove = false
    }

    fun applyStagedCover() {
        val info = playlistInfo ?: return
        if (stagedCoverRemove) {
            handleRemoveCover()
            return
        }
        val bytes = stagedCoverBytes ?: return
        if (isCoverUploading) return
        isCoverUploading = true
        coroutineScope.launch(Dispatchers.IO) {
            try {
                if (info.isLocal) {
                    val path = persistLocalCoverBytes(bytes, info.id)
                    if (path != null) {
                        withContext(Dispatchers.Main) {
                            viewModel.setPlaylistCover(path) { result ->
                                result.onFailure {
                                    Toast.makeText(context, coverUpdateFailedText, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    } else {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, coverUpdateFailedText, Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        viewModel.uploadPlaylistCover(bytes) { result ->
                            result.onFailure {
                                Toast.makeText(context, coverUpdateFailedText, Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                }
            } finally {
                isCoverUploading = false
            }
        }
    }

    fun handlePickedCover(uri: Uri) {
        if (isCoverUploading) return
        isCoverUploading = true
        coroutineScope.launch(Dispatchers.IO) {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                withContext(Dispatchers.Main) {
                    if (bytes == null) {
                        Toast.makeText(context, coverUpdateFailedText, Toast.LENGTH_SHORT).show()
                    } else {
                        stagedCoverUri = uri
                        stagedCoverBytes = bytes
                        stagedCoverRemove = false
                    }
                }
            } finally {
                isCoverUploading = false
            }
        }
    }
    val coverPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            if (uri != null) handlePickedCover(uri)
        }

    fun launchCoverPicker() {
        val info = playlistInfo ?: return
        if (info.isLocal) {
            coverPicker.launch(arrayOf("image/*"))
        } else {
            showCoverNoteDialog = true
        }
    }

    fun openFullEdit() {
        editName = playlistInfo?.title.orEmpty()
        editDescription = playlistInfo?.description.orEmpty()
        clearStagedCover()
        showRenameDialog = true
    }

    fun saveFullEdit() {
        applyStagedCover()
        if (isEditablePlaylist && editName.isNotBlank()) {
            viewModel.updatePlaylist(editName, editDescription) { result ->
                result.onFailure {
                    Toast
                        .makeText(
                            context,
                            if (it is PlaylistRemovalFailedException) errorOccurredText else updateFailedText,
                            Toast.LENGTH_SHORT,
                        ).show()
                }
            }
        }
        clearStagedCover()
        showRenameDialog = false
    }

    fun cancelFullEdit() {
        clearStagedCover()
        showRenameDialog = false
    }
    SideEffect {
        viewModel.presentationOptions.value = PlaylistPresentationOptions(sortType, sortDirection, reorderMode, searchQuery)
    }
    val presentation by viewModel.presentation
    val displayedSongs = presentation.songs
    val displayedIndexByKey = presentation.indexByKey

    fun occurrenceKey(song: SongItem): String = song.playlistOccurrenceKey(viewModel.sourceIndices[song] ?: 0)

    LaunchedEffect(playlistId, searchQuery) {
        viewModel.cancelSearchLoad()
        if (searchQuery.isNotBlank()) {
            try {
                viewModel.loadForSearch()
                awaitCancellation()
            } finally {
                viewModel.cancelSearchLoad()
            }
        }
    }
    LaunchedEffect(playlistId, searchQuery, page, isLoadingMore, errorMessage) {
        if (searchQuery.isNotBlank() && page?.hasMore == true && !isLoadingMore && errorMessage == null) {
            viewModel.loadForSearch()
        }
    }
    LaunchedEffect(page, displayedIndexByKey, isLoading, searchQuery) {
        if (searchQuery.isNotBlank()) return@LaunchedEffect
        snapshotFlow {
            val visible = listState.layoutInfo.visibleItemsInfo
            val isPaginationVisible = visible.any { it.key == "pagination" }
            val lastVisibleSong = visible.mapNotNull { displayedIndexByKey[it.key] }.maxOrNull() ?: -1
            if (isPaginationVisible) Int.MAX_VALUE else lastVisibleSong
        }.distinctUntilChanged().collect { lastVisible ->
            if (errorMessage == null) viewModel.loadMore(lastVisible)
        }
    }
    val selectedSongs =
        remember(displayedSongs, selectedSongKeys) {
            if (selectedSongKeys.isEmpty()) emptyList() else displayedSongs.filter { occurrenceKey(it) in selectedSongKeys }
        }
    val suggestionsTitle = stringResource(Res.string.suggestions)

    LaunchedEffect(playlistId, songs) {
        if (downloadManager.isTrackingPlaylist(playlistId)) downloadManager.downloadMissing(songs, playlistId)
    }

    val artworkLookahead = PLAYLIST_ARTWORK_PREFETCH_COUNT
    LaunchedEffect(presentation, imageLoader, context, artworkLookahead) {
        snapshotFlow {
            val lastVisibleSongIndex =
                listState.layoutInfo.visibleItemsInfo
                    .mapNotNull { displayedIndexByKey[it.key] }
                    .maxOrNull()
                    ?: -1
            if (lastVisibleSongIndex < 0) return@snapshotFlow emptyList<String>()
            displayedSongs
                .asSequence()
                .drop((lastVisibleSongIndex + 1).coerceAtLeast(0))
                .take(artworkLookahead)
                .mapNotNull { it.thumbnail }
                .distinct()
                .toList()
        }.distinctUntilChanged()
            .collectLatest { urls ->
                val requests =
                    urls.map { url ->
                        imageLoader.enqueue(
                            ImageRequest
                                .Builder(context)
                                .data(url)
                                .size(128, 128)
                                .build(),
                        )
                    }
                try {
                    awaitCancellation()
                } finally {
                    requests.forEach { it.dispose() }
                }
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
                        getPluralString(Res.plurals.queued_songs, total, completed, total),
                        Toast.LENGTH_SHORT,
                    ).show()
            }
        }
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val scrollBehavior = if (isLandscape) appBarScrollBehavior() else TopAppBarDefaults.pinnedScrollBehavior()
    val isTopBarCollapsed by remember(scrollBehavior) { derivedStateOf { scrollBehavior.state.overlappedFraction > 0.5f } }
    val miniPlayerInset = LocalMiniPlayerBottomInset.current

    Scaffold(
        modifier = Modifier.imePadding().nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = WindowInsets(0),
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (isEditablePlaylist) {
                ExtendedFloatingActionButton(
                    onClick = { showAddSongSheet = true },
                    icon = { Icon(MetrolistIcons.Default.Add, contentDescription = stringResource(Res.string.add_a_song)) },
                    text = { Text(stringResource(Res.string.add_a_song)) },
                    expanded = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0,
                    modifier = Modifier.padding(bottom = miniPlayerInset),
                )
            }
        },
        topBar = {
            TopAppBar(
                title = {
                    if (isTopBarCollapsed) {
                        Text(
                            text = playlistInfo?.title ?: "",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    if (!isLandscape) {
                        IconButton(onClick = onBackClick) {
                            Icon(
                                MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(Res.string.back),
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(MetrolistIcons.Default.MoreVert, contentDescription = stringResource(Res.string.more))
                    }
                },
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = if (isTopBarCollapsed) MaterialTheme.colorScheme.surface else Color.Transparent,
                        scrolledContainerColor = if (isTopBarCollapsed) MaterialTheme.colorScheme.surface else Color.Transparent,
                    ),
                scrollBehavior = scrollBehavior,
            )
        },
    ) { paddingValues ->
        Box(modifier = Modifier.fillMaxSize()) {
            if (playlistInfo == null && (isLoading || errorMessage == null)) {
                CollectionLoadingPlaceholder(thumbnailHint, Modifier.padding(top = paddingValues.calculateTopPadding()))
            } else if (playlistInfo == null && !isLoading && errorMessage != null) {
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(errorMessage ?: stringResource(Res.string.error_unknown))
                    TextButton(onClick = { viewModel.loadPlaylist() }) { Text(stringResource(Res.string.retry)) }
                }
            } else {
                PlaylistContent(
                    playlist = playlistInfo,
                    loadingHeader =
                        if (playlistInfo == null) {
                            { CollectionLoadingPlaceholder(thumbnailHint) }
                        } else {
                            null
                        },
                    artworkSongs = songs,
                    hasMoreSongs = page?.hasMore == true,
                    onEdit = null,
                    onEditCover = if (canEditSingle) ({ openFullEdit() }) else null,
                    previewThumbnail = thumbnailHint,
                    paginationContent =
                        if (page?.hasMore == true) {
                            {
                                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    if (isLoadingMore) {
                                        ContainedLoadingIndicator()
                                    } else if (errorMessage != null) {
                                        TextButton(onClick = { viewModel.loadMore(Int.MAX_VALUE, retry = true) }) {
                                            Text(stringResource(Res.string.retry))
                                        }
                                    }
                                }
                            }
                        } else {
                            null
                        },
                    songs = displayedSongs,
                    preparedSongKeys = presentation.keys,
                    text = playlistContentText(),
                    onPlayAll = {
                        if (displayedSongs.isNotEmpty()) {
                            playerConnection?.playQueue(
                                displayedSongs,
                                0,
                                playlistInfo?.title,
                                finite = true,
                                playlistPage = page.takeIf { searchQuery.isBlank() },
                            )
                        }
                    },
                    onShuffle = {
                        if (displayedSongs.isNotEmpty()) {
                            playerConnection?.shuffleQueue(
                                displayedSongs,
                                playlistInfo?.title,
                                finite = true,
                                playlistPage = page.takeIf { searchQuery.isBlank() },
                            )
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
                            playerConnection?.playQueue(
                                displayedSongs,
                                index,
                                playlistInfo?.title,
                                finite = true,
                                playlistPage = page.takeIf { searchQuery.isBlank() },
                            )
                        }
                    },
                    onTrackMenuClick = { song, _ -> if (!reorderMode) selectedSongForMenu = song },
                    onTrackLongClick = { song ->
                        if (!reorderMode) {
                            selectionMode = true
                            selectedSongKeys = selectedSongKeys.toggle(occurrenceKey(song))
                        }
                    },
                    listState = listState,
                    contentPadding =
                        PaddingValues(
                            top = paddingValues.calculateTopPadding(),
                            bottom =
                                paddingValues.calculateBottomPadding() +
                                    miniPlayerInset +
                                    if (isEditablePlaylist) 96.dp else 0.dp,
                        ),
                    currentSongId = currentSong?.id,
                    isPlaying = isPlaying,
                    suggestions = suggestions.takeIf { searchQuery.isBlank() }.orEmpty(),
                    downloadedSongIds = downloadedSongIds,
                    searchQuery = searchQuery,
                    onSearchQueryChange = { searchQuery = it },
                    searchOpen = searchOpen,
                    onSearchOpenChange = { searchOpen = it },
                    reorderMode = reorderMode,
                    onArtistClick = onArtistClick,
                    onReorder = viewModel::moveDisplayedSong,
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
                                searchQuery = ""
                                val enabled = it
                                if (enabled && page?.hasMore == true) {
                                    viewModel.withAllSongs { reorderMode = true }
                                } else {
                                    reorderMode = enabled
                                }
                            },
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                            onSearchToggle =
                                if (reorderMode) {
                                    null
                                } else {
                                    {
                                        if (searchOpen) searchQuery = ""
                                        searchOpen = !searchOpen
                                    }
                                },
                            isSearchOpen = searchOpen,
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
                                }) { Text(stringResource(Res.string.done)) }
                                TextButton(onClick = {
                                    selectedSongKeys =
                                        if (displayedSongs.isNotEmpty() && displayedSongs.all { occurrenceKey(it) in selectedSongKeys }) {
                                            emptySet()
                                        } else {
                                            displayedSongs.mapTo(mutableSetOf(), ::occurrenceKey)
                                        }
                                }) {
                                    Text(
                                        stringResource(
                                            if (displayedSongs.isNotEmpty() &&
                                                displayedSongs.all {
                                                    occurrenceKey(
                                                        it,
                                                    ) in selectedSongKeys
                                                }
                                            ) {
                                                Res.string.clear
                                            } else {
                                                Res.string.select_all
                                            },
                                        ),
                                    )
                                }
                                TextButton(enabled = selectedSongs.isNotEmpty(), onClick = {
                                    playerConnection?.playQueue(selectedSongs, 0, playlistInfo?.title, finite = true)
                                }) { Text(stringResource(Res.string.play)) }
                                TextButton(enabled = selectedSongs.isNotEmpty(), onClick = {
                                    playerConnection?.addToQueue(selectedSongs, playNext = true)
                                }) { Text(stringResource(Res.string.play_next)) }
                                TextButton(enabled = selectedSongs.isNotEmpty(), onClick = {
                                    playerConnection?.addToQueue(selectedSongs)
                                }) { Text(stringResource(Res.string.queue)) }
                                TextButton(enabled = selectedSongs.isNotEmpty(), onClick = {
                                    downloadSongs(selectedSongs)
                                }) { Text(stringResource(Res.string.action_download)) }
                                TextButton(enabled = selectedSongs.isNotEmpty(), onClick = { addToPlaylist(selectedSongs) }) {
                                    Text(stringResource(Res.string.add_to_playlist))
                                }
                                if (isEditablePlaylist) {
                                    TextButton(enabled = selectedSongs.isNotEmpty(), onClick = {
                                        viewModel.removeSongs(selectedSongs)
                                        selectedSongKeys = emptySet()
                                        selectionMode = false
                                    }) { Text(stringResource(Res.string.remove_from_playlist)) }
                                }
                            }
                        }
                    },
                    trackTrailingContent =
                        if (selectionMode) {
                            { song, _ ->
                                val key = occurrenceKey(song)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = key in selectedSongKeys,
                                        onCheckedChange = { selectedSongKeys = selectedSongKeys.toggle(key) },
                                    )
                                    IconButton(onClick = { selectedSongForMenu = song }) {
                                        Icon(MetrolistIcons.Default.MoreVert, stringResource(Res.string.more))
                                    }
                                }
                            }
                        } else {
                            { song, _ ->
                                IconButton(
                                    onClick = { if (!reorderMode) selectedSongForMenu = song },
                                    enabled = !reorderMode,
                                ) {
                                    Icon(
                                        MetrolistIcons.Default.MoreVert,
                                        contentDescription = stringResource(Res.string.more),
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
                            enabled =
                                playerConnection != null && !reorderMode && !selectionMode && (canRemove || Settings.shared.swipeToSong),
                            removeOnSwipeLeft = canRemove,
                            content = content,
                        )
                    },
                )
            }

            if ((isLoading || (searchQuery.isNotBlank() && isLoadingMore)) && playlistInfo != null) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = paddingValues.calculateTopPadding()),
                ) {
                    ContainedLoadingIndicator()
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

            if (isLandscape) {
                IconButton(
                    onClick = onBackClick,
                    modifier =
                        Modifier
                            .align(Alignment.TopStart)
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Start))
                            .padding(start = 8.dp, top = 12.dp),
                ) {
                    Icon(
                        MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(Res.string.back),
                    )
                }
            }
        }

        playlistInfo?.let { playlist ->
            if (showMenu) {
                PlaylistMenu(
                    playlist = playlist,
                    onDismiss = { showMenu = false },
                    onPlay = {
                        playerConnection?.playQueue(
                            displayedSongs,
                            0,
                            playlist.title,
                            finite = true,
                            playlistPage = page.takeIf { searchQuery.isBlank() },
                        )
                        showMenu = false
                    },
                    onShuffle = {
                        playerConnection?.shuffleQueue(
                            displayedSongs,
                            playlist.title,
                            finite = true,
                            playlistPage = page.takeIf { searchQuery.isBlank() },
                        )
                        showMenu = false
                    },
                    onDownload = {
                        viewModel.withAllSongs {
                            downloadSongs(
                                it.sortedForPlaylist(sortType, sortDirection).filterForPlaylistSearch(searchQuery),
                            )
                        }
                    },
                    onShare = {
                        val intent =
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "https://music.youtube.com/playlist?list=${playlist.id.removePrefix("VL")}",
                                )
                            }
                        context.startActivity(Intent.createChooser(intent, sharePlaylistText))
                    },
                    onPlayNext = {
                        viewModel.withAllSongs { all ->
                            all
                                .sortedForPlaylist(sortType, sortDirection)
                                .filterForPlaylistSearch(searchQuery)
                                .let { playerConnection?.addToQueue(it, playNext = true) }
                        }
                    },
                    onAddToQueue = {
                        viewModel.withAllSongs { all ->
                            all
                                .sortedForPlaylist(sortType, sortDirection)
                                .filterForPlaylistSearch(searchQuery)
                                .let { playerConnection?.addToQueue(it) }
                        }
                    },
                    onRename =
                        if (canEditSingle) {
                            { openFullEdit() }
                        } else {
                            null
                        },
                    onDelete =
                        if ((isEditablePlaylist && isLocalPlaylist) || canRemoveFromLibrary) {
                            { showDeleteDialog = true }
                        } else {
                            null
                        },
                    onHideFromLibrary = { HiddenLibraryItems.hide(playlist) }.takeUnless { isHistoryPlaylistId(playlist.id) },
                    onExport = { viewModel.withAllSongs { exportSongs = it } },
                    loadSongs = { songs },
                )
            }
        }

        exportSongs?.let { collection ->
            CollectionExportDialog(
                title = playlistInfo?.title.orEmpty(),
                onDismiss = { exportSongs = null },
                loadSongs = { collection },
            )
        }

        if (showRenameDialog) {
            val dialogPreview =
                when {
                    stagedCoverRemove -> null
                    stagedCoverUri != null -> stagedCoverUri.toString()
                    else -> playlistInfo?.customThumbnail ?: playlistInfo?.thumbnail
                }
            val hasStagedCustom = !playlistInfo?.customThumbnail.isNullOrBlank() && !stagedCoverRemove
            AlertDialog(
                onDismissRequest = { cancelFullEdit() },
                title = { Text(stringResource(Res.string.edit_playlist)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (dialogPreview != null) {
                                AsyncImage(
                                    url = dialogPreview,
                                    contentDescription = null,
                                    modifier =
                                        Modifier
                                            .size(72.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                            } else {
                                Image(
                                    painterResource(Res.drawable.logo),
                                    contentDescription = null,
                                    modifier =
                                        Modifier
                                            .size(72.dp)
                                            .clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                TextButton(onClick = { launchCoverPicker() }) {
                                    Text(stringResource(Res.string.choose_from_library))
                                }
                                if (stagedCoverUri != null || hasStagedCustom) {
                                    TextButton(onClick = {
                                        stagedCoverUri = null
                                        stagedCoverBytes = null
                                        stagedCoverRemove = true
                                    }) {
                                        Text(stringResource(Res.string.remove_custom_image))
                                    }
                                }
                            }
                        }
                        if (isEditablePlaylist) {
                            OutlinedTextField(
                                value = editName,
                                onValueChange = { editName = it },
                                label = { Text(stringResource(Res.string.playlist_name)) },
                                singleLine = true,
                            )
                            OutlinedTextField(
                                value = editDescription,
                                onValueChange = { editDescription = it },
                                label = { Text(stringResource(Res.string.description)) },
                                minLines = 3,
                                maxLines = 6,
                            )
                        }
                    }
                },
                confirmButton = {
                    if (isEditablePlaylist) {
                        TextButton(
                            enabled = editName.isNotBlank(),
                            onClick = { saveFullEdit() },
                        ) { Text(stringResource(Res.string.save)) }
                    } else {
                        TextButton(onClick = { saveFullEdit() }) { Text(stringResource(Res.string.done)) }
                    }
                },
                dismissButton = { TextButton(onClick = { cancelFullEdit() }) { Text(stringResource(Res.string.cancel)) } },
            )
        }

        if (showDeleteDialog) {
            AlertDialog(
                onDismissRequest = { showDeleteDialog = false },
                title = {
                    Text(
                        stringResource(
                            if (isLocalPlaylist ||
                                isEditablePlaylist
                            ) {
                                Res.string.delete_playlist_question
                            } else {
                                Res.string.remove_from_library
                            },
                        ),
                    )
                },
                text =
                    if (isLocalPlaylist || isEditablePlaylist) {
                        { Text(stringResource(Res.string.action_cannot_be_undone)) }
                    } else {
                        null
                    },
                confirmButton = {
                    TextButton(
                        onClick = {
                            viewModel.deletePlaylist { result ->
                                result.onSuccess {
                                    showDeleteDialog = false
                                    onBackClick()
                                }
                                result.onFailure {
                                    Toast
                                        .makeText(
                                            context,
                                            if (it is PlaylistRemovalFailedException) errorOccurredText else deleteFailedText,
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                }
                            }
                        },
                    ) {
                        Text(
                            stringResource(
                                if (isLocalPlaylist ||
                                    isEditablePlaylist
                                ) {
                                    Res.string.delete
                                } else {
                                    Res.string.remove_from_library
                                },
                            ),
                        )
                    }
                },
                dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text(stringResource(Res.string.cancel)) } },
            )
        }

        if (showCoverNoteDialog) {
            AlertDialog(
                onDismissRequest = { showCoverNoteDialog = false },
                title = { Text(stringResource(Res.string.edit_playlist_cover)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(Res.string.edit_playlist_cover_note))
                        Text(
                            stringResource(Res.string.edit_playlist_cover_note_wait),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        showCoverNoteDialog = false
                        coverPicker.launch(arrayOf("image/*"))
                    }) { Text(stringResource(Res.string.ok)) }
                },
                dismissButton = { TextButton(onClick = { showCoverNoteDialog = false }) { Text(stringResource(Res.string.cancel)) } },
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
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.id}")
                        }
                    context.startActivity(Intent.createChooser(intent, shareSongText))
                },
                onDownload = { downloadSongs(listOf(song)) },
                onGoToAlbum = song.album?.id?.let { albumId -> { onAlbumClick(albumId) } },
                onGoToArtist = onArtistClick,
                onRemove = if (isEditablePlaylist) ({ viewModel.removeSong(song) }) else null,
                removeLabel = stringResource(Res.string.remove_from_playlist),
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
                text = stringResource(Res.string.add_a_song),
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
                                            .searchFiltered(
                                                textFieldState.text.toString(),
                                                SearchFilter.SONG,
                                                recordSearchHistory = !Settings.shared.pauseSearchHistory,
                                            ).items
                                            .filterIsInstance<SongItem>()
                                    isSearching = false
                                }
                            },
                            expanded = true,
                            onExpandedChange = {},
                            modifier = Modifier.weight(1f),
                            placeholder = { Text(stringResource(Res.string.search_songs)) },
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
                                    .searchFiltered(
                                        query,
                                        SearchFilter.SONG,
                                        recordSearchHistory = !Settings.shared.pauseSearchHistory,
                                    ).items
                                    .filterIsInstance<SongItem>()
                            isSearching = false
                        }
                    },
                ) {
                    Text(stringResource(Res.string.search))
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
                    ContainedLoadingIndicator()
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
        AlertDialog(
            onDismissRequest = { duplicateSong = null },
            title = { Text(stringResource(Res.string.duplicate_song)) },
            text = { Text(stringResource(Res.string.song_already_in_playlist, song.title)) },
            confirmButton = {
                TextButton(onClick = {
                    onAddSong(song, true)
                    duplicateSong = null
                    onDismiss()
                }) { Text(stringResource(Res.string.add_anyway)) }
            },
            dismissButton = { TextButton(onClick = { duplicateSong = null }) { Text(stringResource(Res.string.skip)) } },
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
                        .clip(RoundedCornerShape(uiEnhanced(4.dp, 8.dp))),
                contentScale = ContentScale.Crop,
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                SongMetadataRow(song)
            }
            Icon(MetrolistIcons.Default.Add, contentDescription = stringResource(Res.string.add))
        }
    }
}

private fun Set<String>.toggle(value: String): Set<String> = if (value in this) this - value else this + value

private const val PLAYLIST_ARTWORK_PREFETCH_COUNT = 10
