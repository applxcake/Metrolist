/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens

import android.content.Intent
import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.ImageLoader
import com.metrolist.android.LocalIsTv
import com.metrolist.android.LocalListenTogetherManager
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.component.shimmer.HomeScreenShimmer
import com.metrolist.android.ui.components.ErrorBox
import com.metrolist.android.ui.components.handleItemClick
import com.metrolist.android.ui.menu.AlbumMenu
import com.metrolist.android.ui.menu.ArtistMenu
import com.metrolist.android.ui.menu.CollectionExportDialog
import com.metrolist.android.ui.menu.PlaylistChooser
import com.metrolist.android.ui.menu.PlaylistMenu
import com.metrolist.android.ui.menu.PodcastMenu
import com.metrolist.android.ui.menu.SongDetailsSheet
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.ui.tv.RequestTvFocus
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.ui.utils.playQueue
import com.metrolist.android.ui.utils.playSong
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.android.viewmodels.AddSongToPlaylistResult
import com.metrolist.android.viewmodels.HomeViewModel
import com.metrolist.android.viewmodels.LibraryViewModel
import com.metrolist.android.viewmodels.addSongToPlaylist
import com.metrolist.android.viewmodels.createEditablePlaylist
import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.listentogether.ListenTogetherRoomRole
import com.metrolist.shared.listentogether.network.TrackInfo
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.editSongMetadata
import com.metrolist.shared.model.refetchSongMetadata
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.ChipShelf
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.menu.loadMediaItemSongs
import com.metrolist.shared.ui.screens.HomeContent
import com.metrolist.shared.ui.screens.homeContentText
import com.metrolist.shared.utils.evictArtworkCache
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalFoundationApi::class,
    ExperimentalMaterial3ExpressiveApi::class,
)
@Composable
fun HomeScreen(
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    onNavigateToRecognition: () -> Unit = {},
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
    scrollToTopEvents: Flow<Unit> = emptyFlow(),
    viewModel: HomeViewModel = koinViewModel<HomeViewModel>(),
    libraryViewModel: LibraryViewModel = koinViewModel<LibraryViewModel>(),
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val uiState by viewModel.uiState.collectAsState()
    val playerConnection = LocalPlayerConnection.current
    val listenTogetherManager = LocalListenTogetherManager.current
    val listenTogetherRole by listenTogetherManager?.role?.collectAsState()
        ?: remember { mutableStateOf(ListenTogetherRoomRole.NONE) }
    val isInListenTogetherRoom by listenTogetherManager?.isInRoom?.collectAsState()
        ?: remember { mutableStateOf(false) }
    val database: MusicDatabase = koinInject()
    val musicVideoResolver: MusicVideoResolver = koinInject()
    val imageLoader: ImageLoader = koinInject()
    val scope = rememberCoroutineScope()
    val networkState by PlaybackNetworkStateStore.state.collectAsState()
    val cachedAudio by database.dao().cachedAudio().collectAsState(initial = emptyList())
    val cachedSongIds = remember(cachedAudio) { cachedAudio.mapTo(mutableSetOf()) { it.songId } }
    val isOffline = !networkState.connected
    val isHomeItemEnabled: (YTItem) -> Boolean = { item ->
        !isOffline || item !is SongItem || item.isLocal || item.id in cachedSongIds
    }

    val listState = rememberLazyListState()

    LaunchedEffect(scrollToTopEvents) {
        scrollToTopEvents.collect { listState.scrollToItem(0) }
    }

    var selectedMenuItem by remember { mutableStateOf<YTItem?>(null) }
    var detailsSong by remember { mutableStateOf<SongItem?>(null) }
    var pendingListenTogetherSong by remember { mutableStateOf<SongItem?>(null) }
    var exportItem by remember { mutableStateOf<YTItem?>(null) }
    var albumToAdd by remember { mutableStateOf<AlbumItem?>(null) }
    var showSpeedDialSurpriseMenu by remember { mutableStateOf(false) }
    val editablePlaylists by database.dao().editablePlaylistsByCreateDateAsc().collectAsState(initial = emptyList())
    val authManager = remember { AuthManager() }
    val isLoggedIn = authManager.isLoggedIn
    var isRefreshing by remember { mutableStateOf(false) }
    val showTopRefreshIndicator = isRefreshing || uiState.isRefreshing
    val isTv = LocalIsTv.current
    var showFloatingActions by remember { mutableStateOf(true) }
    val fabNestedScrollConnection =
        remember {
            object : NestedScrollConnection {
                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (source == NestedScrollSource.UserInput) {
                        when {
                            available.y < -1f -> showFloatingActions = false
                            available.y > 1f -> showFloatingActions = true
                        }
                    }
                    return Offset.Zero
                }
            }
        }

    val selectedChip = uiState.selectedChip

    LaunchedEffect(Unit) {
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo
                .lastOrNull()
                ?.index
        }.collect { lastVisibleIndex ->
            val len = listState.layoutInfo.totalItemsCount
            if (lastVisibleIndex != null && lastVisibleIndex >= len - 3) {
                viewModel.loadMoreSections()
            }
        }
    }

    LaunchedEffect(uiState.isLoading, uiState.isRefreshing, uiState.hasNoHomeContent()) {
        if (!uiState.isLoading && !uiState.isRefreshing && !uiState.hasNoHomeContent()) {
            libraryViewModel.refreshAfterHomeLoaded()
        }
    }

    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val enablePullToRefresh = !isLandscape
    val systemNavigationInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomOverlayInset = maxOf(miniPlayerInset, systemNavigationInset)
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topAppBarHeight = 56.dp
    val topPadding = statusBarPadding + topAppBarHeight

    val initialTvFocusRequester = remember { FocusRequester() }
    RequestTvFocus(initialTvFocusRequester, uiState.isLoading)

    fun shuffleHomeContent() {
        val connection = playerConnection
        if (connection == null) {
            Toast.makeText(context, R.string.player_not_ready, Toast.LENGTH_SHORT).show()
            return
        }
        val songs = uiState.loadedHomeSongs().filter(isHomeItemEnabled).shuffled()
        if (songs.isEmpty()) {
            Toast.makeText(context, R.string.no_playable_items, Toast.LENGTH_SHORT).show()
            return
        }
        connection.playQueue(
            songs,
            0,
            queueTitle = resources.getString(R.string.shuffle),
        )
    }

    val homeContent: @Composable () -> Unit = {
        val sharedText = homeContentText()
        HomeContent(
            uiState = uiState,
            text = sharedText,
            onItemClick = { item ->
                val song = item as? SongItem ?: (item as? EpisodeItem)?.toSongItem()
                if (song != null && isInListenTogetherRoom && listenTogetherRole == ListenTogetherRoomRole.GUEST) {
                    pendingListenTogetherSong = song
                } else {
                    handleItemClick(
                        item,
                        onNavigateToAlbum,
                        onNavigateToArtist,
                        onNavigateToPlaylist,
                        onNavigateToPodcast,
                        playerConnection,
                        scope,
                        onNavigateToBrowse,
                    )
                }
            },
            onItemLongClick = { selectedMenuItem = it },
            onArtistClick = { artistId -> onNavigateToArtist(artistId) },
            isItemEnabled = isHomeItemEnabled,
            onShowSurpriseMenu = { showSpeedDialSurpriseMenu = true },
            isLandscape = isLandscape,
            listState = listState,
            contentPadding =
                androidx.compose.foundation.layout.PaddingValues(
                    top = topPadding,
                    bottom = bottomOverlayInset + 16.dp,
                ),
            modifier =
                androidx.compose.ui.Modifier
                    .fillMaxSize()
                    .focusGroup()
                    .focusRestorer(),
            header = {
                if (isTv) {
                    item(key = "tv_refresh") {
                        Button(
                            onClick = {
                                isRefreshing = true
                                viewModel.refresh { isRefreshing = false }
                            },
                            enabled = !showTopRefreshIndicator,
                            modifier =
                                Modifier
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .focusRequester(initialTvFocusRequester)
                                    .tvFocusHighlight(),
                        ) {
                            Text(stringResource(if (showTopRefreshIndicator) R.string.refreshing else R.string.refresh))
                        }
                    }
                }
                when {
                    uiState.isLoading -> {
                        item {
                            HomeScreenShimmer()
                        }
                    }

                    !isOffline && !uiState.error.isNullOrBlank() -> {
                        item {
                            Column(
                                modifier = Modifier.padding(16.dp),
                            ) {
                                Text(stringResource(R.string.error_occurred))
                                ErrorBox(uiState.error ?: stringResource(R.string.error_unknown))
                            }
                        }
                    }

                    else -> {
                        item {
                            ChipShelf(
                                options = uiState.chips,
                                selectedOption = selectedChip,
                                onSelectionChange = viewModel::toggleChip,
                                label = { it.title },
                            )
                        }
                    }
                }
            },
        )
    }

    pendingListenTogetherSong?.let { song ->
        AlertDialog(
            onDismissRequest = { pendingListenTogetherSong = null },
            title = { Text(stringResource(R.string.listen_together_guest_choice_title)) },
            text = { Text(stringResource(R.string.listen_together_guest_choice_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        listenTogetherManager?.suggestTrack(
                            TrackInfo(
                                id = song.id,
                                title = song.title,
                                artist = song.artists.joinToString(", ") { it.name },
                                album = song.album?.name,
                                duration = song.duration?.times(1000) ?: 0L,
                                thumbnail = song.thumbnail,
                            ),
                        )
                        pendingListenTogetherSong = null
                    },
                ) { Text(stringResource(R.string.listen_together_guest_queue)) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingListenTogetherSong = null
                        scope.launch {
                            listenTogetherManager?.leaveRoom()
                            while (listenTogetherManager?.isInRoom?.value == true) delay(25)
                            playSong(song, playerConnection, scope)
                        }
                    },
                ) { Text(stringResource(R.string.listen_together_guest_solo)) }
            },
        )
    }

    Box(
        modifier = Modifier.fillMaxSize().nestedScroll(fabNestedScrollConnection),
    ) {
        if (enablePullToRefresh) {
            val pullToRefreshState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = showTopRefreshIndicator,
                onRefresh = {
                    isRefreshing = true
                    viewModel.refresh { isRefreshing = false }
                },
                state = pullToRefreshState,
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        state = pullToRefreshState,
                        isRefreshing = showTopRefreshIndicator,
                        modifier =
                            Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = topPadding),
                    )
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                homeContent()
            }
        } else {
            homeContent()
        }

        if (!isTv) {
            AnimatedVisibility(
                visible = showFloatingActions,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(
                            end = 16.dp,
                            bottom = bottomOverlayInset + 16.dp,
                        ),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    SmallFloatingActionButton(
                        onClick = onNavigateToRecognition,
                        shape = RoundedCornerShape(8.dp),
                        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer,
                        contentColor = androidx.compose.material3.MaterialTheme.colorScheme.onPrimaryContainer,
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Outlined.Equalizer,
                            contentDescription = stringResource(R.string.recognize_music),
                        )
                    }
                    FloatingActionButton(
                        onClick = ::shuffleHomeContent,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(
                            imageVector = MetrolistIcons.Default.Shuffle,
                            contentDescription = stringResource(R.string.shuffle),
                        )
                    }
                }
            }
        }
    }

    fun share(
        url: String,
        chooserTitle: String,
    ) {
        val intent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, url)
            }
        context.startActivitySafely(
            Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }

    fun withCollectionSongs(
        item: YTItem,
        action: (List<SongItem>) -> Unit,
    ) {
        scope.launch {
            val songs =
                runCatching { loadMediaItemSongs(item) }.getOrElse {
                    Toast
                        .makeText(
                            context,
                            resources.getString(R.string.home_load_item_failed, item.title),
                            Toast.LENGTH_SHORT,
                        ).show()
                    return@launch
                }
            if (songs.isEmpty()) {
                Toast.makeText(context, R.string.no_playable_items, Toast.LENGTH_SHORT).show()
            } else {
                action(songs)
            }
        }
    }

    fun queueCollection(
        item: YTItem,
        playNext: Boolean,
    ) {
        withCollectionSongs(item) { songs ->
            val ordered = if (playNext) songs.asReversed() else songs
            ordered.forEach { playerConnection?.addToQueue(it, playNext) }
        }
    }

    selectedMenuItem?.let { item ->
        when (item) {
            is SongItem, is EpisodeItem -> {
                val song = item as? SongItem ?: (item as EpisodeItem).toSongItem()
                SongMenu(
                    song = song,
                    isLiked = SongLikeState.isLiked(song.id),
                    onDismiss = { selectedMenuItem = null },
                    onPlay = { playSong(song, playerConnection, scope) },
                    onStartRadio = { playerConnection?.startRadio(song) },
                    onPlayNext = { playerConnection?.addToQueue(song, playNext = true) },
                    onAddToQueue = { playerConnection?.addToQueue(song) },
                    onLike = { SongLikeState.toggleLike(song) },
                    onShare = {
                        share(
                            "https://music.youtube.com/watch?v=${song.id}",
                            resources.getString(R.string.share_song),
                        )
                    },
                    onGoToAlbum =
                        if (item is EpisodeItem) {
                            item.podcastId?.let { podcastId -> { onNavigateToPodcast(podcastId) } }
                        } else {
                            song.album?.id?.let { albumId -> { onNavigateToAlbum(albumId) } }
                        },
                    onGoToArtist =
                        song.artists
                            .firstOrNull()
                            ?.id
                            ?.let { artistId -> { onNavigateToArtist(artistId) } },
                    onShowInfo = { detailsSong = song },
                    onRefetch = {
                        scope.launch {
                            val refreshed = refetchSongMetadata(database, musicVideoResolver, song)
                            if (refreshed != null) {
                                imageLoader.evictArtworkCache(song.thumbnail)
                                imageLoader.evictArtworkCache(refreshed.thumbnail)
                                viewModel.updateSongMetadata(refreshed)
                            }
                            Toast
                                .makeText(
                                    context,
                                    if (refreshed != null) R.string.metadata_refreshed else R.string.no_newer_metadata,
                                    Toast.LENGTH_SHORT,
                                ).show()
                        }
                    },
                    onEdit = { title, artist ->
                        scope.launch {
                            editSongMetadata(database, song, title, artist)
                            Toast.makeText(context, R.string.song_updated, Toast.LENGTH_SHORT).show()
                        }
                    },
                )
            }

            is PlaylistItem -> {
                PlaylistMenu(
                    playlist = item,
                    onDismiss = { selectedMenuItem = null },
                    onPlay = { withCollectionSongs(item) { playerConnection?.playQueue(it, queueTitle = item.title) } },
                    onShuffle = {
                        withCollectionSongs(item) {
                            playerConnection?.playQueue(
                                it.shuffled(),
                                queueTitle = item.title,
                            )
                        }
                    },
                    onShare = {
                        share(
                            "https://music.youtube.com/playlist?list=${item.id.removePrefix("VL")}",
                            resources.getString(R.string.share_playlist),
                        )
                    },
                    onPlayNext = { queueCollection(item, playNext = true) },
                    onAddToQueue = { queueCollection(item, playNext = false) },
                    onExport = { exportItem = item },
                )
            }

            is AlbumItem -> {
                AlbumMenu(
                    album = item,
                    onDismiss = { selectedMenuItem = null },
                    onPlay = { withCollectionSongs(item) { playerConnection?.playQueue(it, queueTitle = item.title) } },
                    onShuffle = {
                        withCollectionSongs(item) {
                            playerConnection?.playQueue(
                                it.shuffled(),
                                queueTitle = item.title,
                            )
                        }
                    },
                    onShare = {
                        share(
                            "https://music.youtube.com/browse/${item.id}",
                            resources.getString(R.string.share_album),
                        )
                    },
                    onPlayNext = { queueCollection(item, playNext = true) },
                    onAddToQueue = { queueCollection(item, playNext = false) },
                    onAddToPlaylist = { albumToAdd = item },
                    onGoToArtist =
                        item.artists
                            .firstOrNull()
                            ?.id
                            ?.let { artistId -> { onNavigateToArtist(artistId) } },
                    onExport = { exportItem = item },
                )
            }

            is ArtistItem -> {
                ArtistMenu(
                    artist = item,
                    onDismiss = { selectedMenuItem = null },
                    onShuffle = {
                        withCollectionSongs(item) {
                            playerConnection?.playQueue(
                                it.shuffled(),
                                queueTitle = item.title,
                            )
                        }
                    },
                    onShare = {
                        share(
                            "https://music.youtube.com/channel/${item.id}",
                            resources.getString(R.string.share_artist),
                        )
                    },
                )
            }

            is PodcastItem -> {
                PodcastMenu(
                    podcast = item,
                    onDismiss = { selectedMenuItem = null },
                    onPlay = { withCollectionSongs(item) { playerConnection?.playQueue(it, queueTitle = item.title) } },
                    onShuffle = {
                        withCollectionSongs(item) {
                            playerConnection?.playQueue(
                                it.shuffled(),
                                queueTitle = item.title,
                            )
                        }
                    },
                    onShare = {
                        share(
                            "https://music.youtube.com/browse/${item.id}",
                            resources.getString(R.string.share_podcast),
                        )
                    },
                    onPlayNext = { queueCollection(item, playNext = true) },
                    onAddToQueue = { queueCollection(item, playNext = false) },
                )
            }

            else -> {
                selectedMenuItem = null
            }
        }
    }

    detailsSong?.let { song ->
        SongDetailsSheet(song = song, onDismiss = { detailsSong = null })
    }

    exportItem?.let { item ->
        CollectionExportDialog(
            title = item.title,
            onDismiss = { exportItem = null },
            loadSongs = { loadMediaItemSongs(item) },
        )
    }

    albumToAdd?.let { album ->
        AdaptiveModalBottomSheet(onDismissRequest = { albumToAdd = null }) {
            PlaylistChooser(
                playlists = editablePlaylists,
                onBack = { albumToAdd = null },
                onCreatePlaylist =
                    if (GlobalYouTubeRepository.instance.canManagePlaylists()) {
                        { name -> createEditablePlaylist(database, name) }
                    } else {
                        null
                    },
                onChoosePlaylist = { playlist ->
                    scope.launch {
                        val songs = runCatching { loadMediaItemSongs(album) }.getOrDefault(emptyList())
                        val added =
                            withContext(Dispatchers.IO) {
                                songs.count { song ->
                                    addSongToPlaylist(
                                        database,
                                        playlist,
                                        song,
                                    ) == AddSongToPlaylistResult.Added
                                }
                            }
                        Toast
                            .makeText(
                                context,
                                resources.getQuantityString(
                                    R.plurals.added_songs_to_playlist,
                                    added,
                                    added,
                                    playlist.title,
                                ),
                                Toast.LENGTH_SHORT,
                            ).show()
                        albumToAdd = null
                    }
                },
            )
        }
    }

    if (showSpeedDialSurpriseMenu) {
        HomeSpeedDialSurpriseMenu(
            isPinned = uiState.speedDialSurprisePinned,
            onDismiss = { showSpeedDialSurpriseMenu = false },
            onSetPinned = viewModel::setSpeedDialSurprisePinned,
        )
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun HomeSpeedDialSurpriseMenu(
    isPinned: Boolean,
    onDismiss: () -> Unit,
    onSetPinned: (Boolean) -> Unit,
) {
    AdaptiveModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                text = stringResource(R.string.shuffle),
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            ListItem(
                headlineContent = {
                    Text(stringResource(if (isPinned) R.string.unpin_from_speed_dial else R.string.pin_to_speed_dial))
                },
                leadingContent = { Icon(MetrolistIcons.Filled.PushPin, contentDescription = null) },
                modifier =
                    Modifier.clickable {
                        onSetPinned(!isPinned)
                        onDismiss()
                    },
            )
        }
    }
}
