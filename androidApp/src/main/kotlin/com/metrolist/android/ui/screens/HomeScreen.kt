/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens

import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalIsTv
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.PlayerConnection
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.component.shimmer.HomeScreenShimmer
import com.metrolist.android.ui.components.ErrorBox
import com.metrolist.android.ui.components.ForgottenFavoritesHorizontalGrid
import com.metrolist.android.ui.components.KeepListeningGrid
import com.metrolist.android.ui.components.LastFmSection
import com.metrolist.android.ui.components.MoodAndGenresCarousel
import com.metrolist.android.ui.components.NewReleaseItem
import com.metrolist.android.ui.components.QuickPicksHorizontalGrid
import com.metrolist.android.ui.components.SectionTitle
import com.metrolist.android.ui.components.SimilarToSection
import com.metrolist.android.ui.components.SquareImageCarousel
import com.metrolist.android.ui.components.TrackItemCarousel
import com.metrolist.android.ui.components.handleItemClick
import com.metrolist.android.ui.menu.AlbumMenu
import com.metrolist.android.ui.menu.ArtistMenu
import com.metrolist.android.ui.menu.CollectionExportDialog
import com.metrolist.android.ui.menu.PlaylistChooser
import com.metrolist.android.ui.menu.PlaylistMenu
import com.metrolist.android.ui.menu.PodcastMenu
import com.metrolist.android.ui.menu.SongDetailsSheet
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.ui.menu.editSongMetadata
import com.metrolist.android.ui.menu.loadMediaItemSongs
import com.metrolist.android.ui.menu.refetchSongMetadata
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
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.constants.NavigationBarHeight
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.ChipShelf
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.Screen
import com.metrolist.shared.ui.screens.HomeContentText
import com.metrolist.shared.ui.screens.HomeShelf
import com.metrolist.shared.ui.screens.HomeShelfBuilder
import com.metrolist.shared.ui.screens.HomeShelfStyle
import com.metrolist.shared.ui.screens.renderHomeShelves
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@Composable
fun HomeViewModel.HomeUiState.toSharedText(): HomeContentText =
    HomeContentText(
        moodsAndGenres = stringResource(R.string.mood_and_genres),
        speedDial = stringResource(R.string.speed_dial),
        newReleases = stringResource(R.string.new_releases),
        similarTo = stringResource(R.string.similar_to),
        podcastsForYou = stringResource(R.string.podcasts_for_you),
        charts = stringResource(R.string.most_viewed_videos),
        albumCharts = stringResource(R.string.albums),
        editorialPlaylists = stringResource(R.string.filter_featured_playlists),
        recapPlaylists = stringResource(R.string.recap),
        seeAll = stringResource(R.string.see_all),
        shuffle = stringResource(R.string.shuffle),
        playAll = stringResource(R.string.play),
        keepListening = stringResource(R.string.keep_listening),
        quickPicks = stringResource(R.string.quick_picks),
        forgottenFavorites = stringResource(R.string.forgotten_favorites),
        loading = stringResource(R.string.loading),
        tryAgain = stringResource(R.string.retry),
        homeUnavailable = stringResource(R.string.home_unavailable),
    )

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
    onNavigateToHomeSection: (String, String) -> Unit = { _, _ -> },
    scrollToTopEvents: Flow<Unit> = emptyFlow(),
    viewModel: HomeViewModel = koinViewModel<HomeViewModel>(),
    libraryViewModel: LibraryViewModel = koinViewModel<LibraryViewModel>(),
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val uiState by viewModel.uiState.collectAsState()
    val playerConnection = LocalPlayerConnection.current
    val database: MusicDatabase = koinInject()
    val scope = rememberCoroutineScope()

    val listState = rememberLazyListState()
    val quickPicksGridState = rememberLazyGridState()
    val forgottenFavoritesGridState = rememberLazyGridState()

    LaunchedEffect(scrollToTopEvents) {
        scrollToTopEvents.collect { listState.scrollToItem(0) }
    }

    var selectedMenuItem by remember { mutableStateOf<YTItem?>(null) }
    var detailsSong by remember { mutableStateOf<SongItem?>(null) }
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
    var isShuffling by remember { mutableStateOf(false) }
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
    val navigationBottomPadding =
        when {
            miniPlayerInset > 0.dp -> 0.dp
            isLandscape -> systemNavigationInset
            else -> NavigationBarHeight + systemNavigationInset
        }
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topAppBarHeight = 56.dp
    val topPadding = statusBarPadding + topAppBarHeight

    val tiledSectionFocusRequester = remember { FocusRequester() }
    val initialTvFocusRequester = remember { FocusRequester() }
    RequestTvFocus(initialTvFocusRequester, uiState.isLoading)

    fun shuffleHomeContent() {
        val connection = playerConnection
        if (connection == null) {
            Toast.makeText(context, R.string.player_not_ready, Toast.LENGTH_SHORT).show()
            return
        }
        if (isShuffling) return

        val sourceItems =
            buildList<YTItem> {
                addAll(uiState.quickPicks)
                addAll(uiState.trending)
                addAll(uiState.keepListening)
                addAll(uiState.forgottenFavorites)
                addAll(uiState.albumCharts)
                addAll(uiState.newReleases)
                addAll(uiState.communityPlaylist)
                addAll(uiState.recapPlaylists)
                addAll(uiState.podcasts)
                addAll(uiState.speedDialItems)
                addAll(uiState.sections.flatMap { section -> section.items })
                addAll(uiState.data.orEmpty().flatMap { section -> section.items })
            }.distinctBy { it::class to it.id }

        val directSongs =
            sourceItems
                .filterIsInstance<SongItem>()
                .distinctBy(SongItem::id)
                .shuffled()

        val collectionItems = sourceItems.filterNot { it is SongItem }
        if (directSongs.isEmpty() && collectionItems.isEmpty()) {
            Toast.makeText(context, R.string.no_playable_items, Toast.LENGTH_SHORT).show()
            return
        }

        // Start with songs already present in Home immediately. This avoids making the
        // button appear unresponsive while album/playlist/artist pages are fetched.
        if (directSongs.isNotEmpty()) {
            connection.playQueue(
                directSongs,
                0,
                queueTitle = resources.getString(R.string.shuffle),
            )
        }

        isShuffling = true
        scope.launch {
            try {
                val loadedCollectionSongs =
                    collectionItems
                        .map { item ->
                            async(Dispatchers.IO) {
                                runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
                            }
                        }.awaitAll()
                        .flatten()
                        .distinctBy(SongItem::id)
                        .filterNot { song -> directSongs.any { it.id == song.id } }
                        .shuffled()

                when {
                    directSongs.isEmpty() && loadedCollectionSongs.isNotEmpty() -> {
                        connection.playQueue(
                            loadedCollectionSongs,
                            0,
                            queueTitle = resources.getString(R.string.shuffle),
                        )
                    }

                    directSongs.isNotEmpty() -> {
                        loadedCollectionSongs.forEach { song -> connection.addToQueue(song) }
                    }

                    else -> {
                        Toast.makeText(context, R.string.no_playable_items, Toast.LENGTH_SHORT).show()
                    }
                }
            } finally {
                isShuffling = false
            }
        }
    }

    val homeContent: @Composable () -> Unit = {
        val sharedText = uiState.toSharedText()
        com.metrolist.shared.ui.screens.HomeContent(
            uiState = uiState,
            text = sharedText,
            onItemClick = { item ->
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
            },
            onItemLongClick = { selectedMenuItem = it },
            onNavigateToBrowse = onNavigateToBrowse,
            onNavigateToHomeSection = onNavigateToHomeSection,
            onArtistClick = { artistId -> onNavigateToArtist(artistId) },
            onShowSurpriseMenu = { showSpeedDialSurpriseMenu = true },
            isLandscape = isLandscape,
            listState = listState,
            contentPadding =
                androidx.compose.foundation.layout.PaddingValues(
                    top = topPadding,
                    bottom = navigationBottomPadding + miniPlayerInset + 16.dp,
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

                    !uiState.error.isNullOrBlank() -> {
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
                            bottom = navigationBottomPadding + miniPlayerInset + 16.dp,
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
                        onClick = { if (!isShuffling) shuffleHomeContent() },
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
                    Toast.makeText(context, resources.getString(R.string.home_load_item_failed, item.title), Toast.LENGTH_SHORT).show()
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
                    onShare = { share("https://music.youtube.com/watch?v=${song.id}", resources.getString(R.string.share_song)) },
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
                            val refreshed = refetchSongMetadata(database, song)
                            Toast
                                .makeText(
                                    context,
                                    if (refreshed) R.string.metadata_refreshed else R.string.no_newer_metadata,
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
                    onShuffle = { withCollectionSongs(item) { playerConnection?.playQueue(it.shuffled(), queueTitle = item.title) } },
                    onShare = { share("https://music.youtube.com/playlist?list=${item.id}", resources.getString(R.string.share_playlist)) },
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
                    onShuffle = { withCollectionSongs(item) { playerConnection?.playQueue(it.shuffled(), queueTitle = item.title) } },
                    onShare = { share("https://music.youtube.com/browse/${item.id}", resources.getString(R.string.share_album)) },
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
                    onShuffle = { withCollectionSongs(item) { playerConnection?.playQueue(it.shuffled(), queueTitle = item.title) } },
                    onShare = { share("https://music.youtube.com/channel/${item.id}", resources.getString(R.string.share_artist)) },
                )
            }

            is PodcastItem -> {
                PodcastMenu(
                    podcast = item,
                    onDismiss = { selectedMenuItem = null },
                    onPlay = { withCollectionSongs(item) { playerConnection?.playQueue(it, queueTitle = item.title) } },
                    onShuffle = { withCollectionSongs(item) { playerConnection?.playQueue(it.shuffled(), queueTitle = item.title) } },
                    onShare = { share("https://music.youtube.com/browse/${item.id}", resources.getString(R.string.share_podcast)) },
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
                                songs.count { song -> addSongToPlaylist(database, playlist, song) == AddSongToPlaylistResult.Added }
                            }
                        Toast
                            .makeText(
                                context,
                                resources.getQuantityString(R.plurals.added_songs_to_playlist, added, added, playlist.title),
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
