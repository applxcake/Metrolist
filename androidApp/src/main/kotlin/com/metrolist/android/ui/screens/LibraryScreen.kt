/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */
package com.metrolist.android.ui

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.activity.compose.BackHandler
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.R
import com.metrolist.android.extensions.isInternetConnected
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.components.handleItemClick
import com.metrolist.android.ui.menu.AlbumMenu
import com.metrolist.android.ui.menu.ArtistMenu
import com.metrolist.android.ui.menu.CollectionExportDialog
import com.metrolist.android.ui.menu.PlaylistMenu
import com.metrolist.android.ui.menu.PodcastMenu
import com.metrolist.android.ui.menu.loadMediaItemSongs
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.android.viewmodels.LibraryViewModel
import com.metrolist.shared.constants.NavigationBarHeight
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.KIND_CACHE
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.HiddenLibraryItem
import com.metrolist.shared.settings.HiddenLibraryItems
import com.metrolist.shared.settings.LibraryContentSort
import com.metrolist.shared.settings.LibraryFilterType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.state.UploadNotificationState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.screens.LibraryAutoPlaylist
import com.metrolist.shared.ui.screens.LibraryContent
import com.metrolist.shared.ui.screens.LibraryContentText
import com.metrolist.shared.ui.screens.LibraryFilter
import com.metrolist.shared.ui.screens.LibrarySortType
import com.metrolist.shared.viewmodels.toSongItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.koin.androidx.compose.koinViewModel
import org.koin.compose.koinInject

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    androidx.compose.animation.ExperimentalSharedTransitionApi::class,
)
@Composable
fun LibraryScreen(
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    onNavigateToAutoPlaylist: ((String) -> Unit)? = null,
    topAppBarScrollBehavior: TopAppBarScrollBehavior? = null,
    scrollToTopEvents: Flow<Unit> = emptyFlow(),
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val playerConnection = LocalPlayerConnection.current
    val context = LocalContext.current
    val resources = LocalResources.current
    val database: MusicDatabase = koinInject()
    val scope = rememberCoroutineScope()
    val libraryGridState = rememberLazyGridState()
    val uiState by viewModel.uiState.collectAsState()

    LaunchedEffect(scrollToTopEvents) {
        scrollToTopEvents.collect { libraryGridState.scrollToItem(0) }
    }
    var selectedFilter by
        remember {
            mutableStateOf(
                when (Settings.shared.libraryFilter) {
                    LibraryFilterType.DEFAULT -> {
                        when (Settings.shared.defaultOpenTab) {
                            "ARTISTS" -> LibraryFilter.ARTISTS
                            "ALBUMS" -> LibraryFilter.ALBUMS
                            "PLAYLISTS" -> LibraryFilter.PLAYLISTS
                            else -> null
                        }
                    }

                    LibraryFilterType.ALL -> {
                        null
                    }

                    LibraryFilterType.PLAYLISTS -> {
                        LibraryFilter.PLAYLISTS
                    }

                    LibraryFilterType.OWNED -> {
                        LibraryFilter.OWNED
                    }

                    LibraryFilterType.ARTISTS -> {
                        LibraryFilter.ARTISTS
                    }

                    LibraryFilterType.ALBUMS -> {
                        LibraryFilter.ALBUMS
                    }

                    LibraryFilterType.PODCASTS -> {
                        LibraryFilter.PODCASTS
                    }
                },
            )
        }

    BackHandler(enabled = selectedFilter != null) {
        selectedFilter = null
        Settings.shared.libraryFilter = LibraryFilterType.ALL
    }
    var isGridView by remember { mutableStateOf(Settings.shared.libraryGridView) }
    var sortType by
        remember {
            mutableStateOf(
                when (Settings.shared.libraryContentSort) {
                    LibraryContentSort.RECENTLY_ADDED -> LibrarySortType.RECENTLY_ADDED
                    LibraryContentSort.NAME -> LibrarySortType.NAME
                    LibraryContentSort.LAST_UPDATED -> LibrarySortType.LAST_UPDATED
                },
            )
        }
    var hiddenItemVersion by remember { mutableStateOf(0) }
    var menuItem by remember { mutableStateOf<Pair<HiddenLibraryItem, YTItem?>?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var createName by remember { mutableStateOf("") }
    var playlistToRename by remember { mutableStateOf<PlaylistItem?>(null) }
    var renameName by remember { mutableStateOf("") }
    var playlistToDelete by remember { mutableStateOf<PlaylistItem?>(null) }
    var exportItem by remember { mutableStateOf<YTItem?>(null) }
    var autoPlaylistToExport by remember { mutableStateOf<LibraryAutoPlaylist?>(null) }
    var networkAvailable by remember { mutableStateOf(context.isInternetConnected()) }
    var observedOffline by remember { mutableStateOf(!networkAvailable) }
    val hiddenItemKeys = remember(hiddenItemVersion) { HiddenLibraryItems.keys() }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val miniPlayerInset = LocalMiniPlayerBottomInset.current
    val systemNavigationInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomInset =
        when {
            miniPlayerInset > 0.dp -> miniPlayerInset
            isLandscape -> systemNavigationInset
            else -> systemNavigationInset + NavigationBarHeight
        }
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topBarOffset =
        with(LocalDensity.current) {
            (topAppBarScrollBehavior?.state?.heightOffset ?: 0f).toDp()
        }
    // The shared TopAppBar is part of the parent Scaffold. Reserve its full 64.dp
    // height before the filters, then follow its collapse offset while scrolling.
    val topPadding = (statusBarPadding + 64.dp + topBarOffset).coerceAtLeast(statusBarPadding)
    val likedTitle = stringResource(R.string.liked)
    val favoriteSongsSubtitle = stringResource(R.string.library_favorite_songs)
    val downloadedTitle = stringResource(R.string.filter_downloaded)
    val offlineSongsSubtitle = stringResource(R.string.library_offline_songs)
    val topTitle = stringResource(R.string.my_top_100)
    val topSongsSubtitle = stringResource(R.string.library_top_songs)
    val cachedTitle = stringResource(R.string.cached_playlist)
    val cachedSongsSubtitle = stringResource(R.string.library_cached_songs)
    val uploadedTitle = stringResource(R.string.uploaded_playlist_name)
    val uploadedSongsSubtitle = stringResource(R.string.library_uploaded_songs)
    val newLabel = stringResource(R.string.new_label)
    val hasNewUploads by UploadNotificationState.hasNewUploads.collectAsState()
    val moreOptionsLabel = stringResource(R.string.more_options)
    val autoPlaylists =
        remember(
            likedTitle,
            favoriteSongsSubtitle,
            downloadedTitle,
            offlineSongsSubtitle,
            topTitle,
            topSongsSubtitle,
            cachedTitle,
            cachedSongsSubtitle,
            uploadedTitle,
            uploadedSongsSubtitle,
            hasNewUploads,
            newLabel,
        ) {
            buildList {
                if (Settings.shared.showLikedPlaylist) {
                    add(
                        LibraryAutoPlaylist("liked", likedTitle, favoriteSongsSubtitle, MetrolistIcons.Rounded.FavoriteBorder),
                    )
                }
                if (Settings.shared.showDownloadedPlaylist) {
                    add(
                        LibraryAutoPlaylist("downloaded", downloadedTitle, offlineSongsSubtitle, MetrolistIcons.Outlined.Download),
                    )
                }
                if (Settings.shared.showTopPlaylist) {
                    add(
                        LibraryAutoPlaylist("top50", topTitle, topSongsSubtitle, MetrolistIcons.AutoMirrored.Outlined.TrendingUp),
                    )
                }
                if (Settings.shared.showCachedPlaylist) {
                    add(
                        LibraryAutoPlaylist("cached", cachedTitle, cachedSongsSubtitle, MetrolistIcons.Outlined.Cached),
                    )
                }
                if (Settings.shared.showUploadedPlaylist) {
                    add(
                        LibraryAutoPlaylist(
                            "uploaded",
                            uploadedTitle,
                            uploadedSongsSubtitle,
                            MetrolistIcons.Outlined.CloudUpload,
                            badge = newLabel.takeIf { hasNewUploads },
                        ),
                    )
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

    fun withSongs(
        item: YTItem,
        action: (List<SongItem>) -> Unit,
    ) {
        scope.launch {
            val songs = runCatching { loadMediaItemSongs(item) }.getOrDefault(emptyList())
            if (songs.isNotEmpty()) action(songs)
        }
    }

    fun queue(
        item: YTItem,
        playNext: Boolean,
    ) {
        withSongs(item) { songs ->
            (if (playNext) songs.asReversed() else songs).forEach {
                playerConnection?.addToQueue(it, playNext)
            }
        }
    }

    suspend fun loadAutoPlaylistSongs(type: String): List<SongItem> {
        val songs =
            when (type) {
                "liked" -> {
                    SongLikeState.likedSongs.ifEmpty {
                        database
                            .dao()
                            .likedSongsByCreateDateAsc()
                            .first()
                            .map { it.toSongItem() }
                    }
                }

                "downloaded" -> {
                    database
                        .dao()
                        .downloadedSongsByCreateDateAsc()
                        .first()
                        .map { it.toSongItem() }
                }

                "cached" -> {
                    database.dao().cachedAudioByKind(KIND_CACHE).first().map { entry ->
                        SongItem(
                            id = entry.songId,
                            title = entry.title,
                            thumbnail = entry.thumbnailUrl,
                            artists =
                                entry.artist.split(',').mapNotNull { name ->
                                    name.trim().takeIf { it.isNotBlank() && it != "Unknown" }?.let { ArtistTiny(null, it) }
                                },
                            album = entry.album?.let { AlbumTiny(null, it) },
                        )
                    }
                }

                "top50" -> {
                    database
                        .dao()
                        .mostPlayedSongs(0L, limit = 100)
                        .first()
                        .map { it.toSongItem() }
                }

                "uploaded" -> {
                    runCatching {
                        GlobalYouTubeRepository.instance.getLibraryUploadSongs(limit = 500)
                    }.getOrElse {
                        database
                            .dao()
                            .uploadedSongsByNameAsc()
                            .first()
                            .map { it.toSongItem() }
                    }
                }

                else -> {
                    emptyList()
                }
            }
        return BlockedContent.filterSongs(songs)
    }

    fun withAutoPlaylistSongs(
        playlist: LibraryAutoPlaylist,
        action: (List<SongItem>) -> Unit,
    ) {
        scope.launch {
            val songs = runCatching { loadAutoPlaylistSongs(playlist.type) }.getOrDefault(emptyList())
            if (songs.isNotEmpty()) action(songs)
        }
    }

    fun queueAutoPlaylist(
        playlist: LibraryAutoPlaylist,
        playNext: Boolean,
    ) {
        withAutoPlaylistSongs(playlist) { songs ->
            (if (playNext) songs.asReversed() else songs).forEach {
                playerConnection?.addToQueue(it, playNext)
            }
        }
    }

    DisposableEffect(context) {
        val connectivityManager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val mainHandler = Handler(Looper.getMainLooper())

        fun publishCurrentState() {
            mainHandler.post { networkAvailable = context.isInternetConnected() }
        }
        val callback =
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = publishCurrentState()

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities,
                ) = publishCurrentState()

                override fun onLost(network: Network) = publishCurrentState()
            }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            connectivityManager.registerDefaultNetworkCallback(callback)
        } else {
            connectivityManager.registerNetworkCallback(
                NetworkRequest
                    .Builder()
                    .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                    .build(),
                callback,
            )
        }
        onDispose {
            connectivityManager.unregisterNetworkCallback(callback)
            mainHandler.removeCallbacksAndMessages(null)
        }
    }

    LaunchedEffect(networkAvailable) {
        if (!networkAvailable) {
            observedOffline = true
        } else if (observedOffline) {
            observedOffline = false
            viewModel.refresh(force = true)
        }
    }

    val content: @Composable () -> Unit = {
        if (selectedFilter == LibraryFilter.PODCASTS) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .padding(top = topPadding),
            ) {
                PodcastLibraryScreen(
                    onNavigateToPodcast = onNavigateToPodcast,
                    onNavigateToArtist = onNavigateToArtist,
                    onNavigateToAutoPlaylist = onNavigateToAutoPlaylist ?: {},
                )
            }
        } else {
            SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                LibraryContent(
                    text =
                        LibraryContentText(
                            filterLabels =
                                mapOf(
                                    LibraryFilter.PLAYLISTS to stringResource(R.string.playlists),
                                    LibraryFilter.OWNED to stringResource(R.string.library_filter_owned),
                                    LibraryFilter.ARTISTS to stringResource(R.string.artists),
                                    LibraryFilter.ALBUMS to stringResource(R.string.albums),
                                    LibraryFilter.PODCASTS to stringResource(R.string.podcasts),
                                ),
                            sortLabels =
                                mapOf(
                                    LibrarySortType.RECENTLY_ADDED to stringResource(R.string.sort_by_create_date),
                                    LibrarySortType.NAME to stringResource(R.string.sort_by_name),
                                    LibrarySortType.LAST_UPDATED to stringResource(R.string.library_sort_updated),
                                ),
                            empty = stringResource(R.string.library_empty),
                            sortOptions = stringResource(R.string.sort_options),
                            grid = stringResource(R.string.grid_view),
                            list = stringResource(R.string.list_view),
                            artist = stringResource(R.string.artist),
                            loading = stringResource(R.string.loading),
                        ),
                    items = uiState.items,
                    autoPlaylists = autoPlaylists,
                    hiddenItemKeys = hiddenItemKeys,
                    isLoading = uiState.isLoading,
                    isGridView = isGridView,
                    selectedFilter = selectedFilter,
                    sortType = sortType,
                    topPadding = topPadding,
                    compactGrid = !isLandscape,
                    onFilterChange = {
                        selectedFilter = it
                        Settings.shared.libraryFilter =
                            when (it) {
                                null -> LibraryFilterType.ALL
                                LibraryFilter.PLAYLISTS -> LibraryFilterType.PLAYLISTS
                                LibraryFilter.OWNED -> LibraryFilterType.OWNED
                                LibraryFilter.ARTISTS -> LibraryFilterType.ARTISTS
                                LibraryFilter.ALBUMS -> LibraryFilterType.ALBUMS
                                LibraryFilter.PODCASTS -> LibraryFilterType.PODCASTS
                            }
                    },
                    onGridViewChange = {
                        isGridView = it
                        Settings.shared.libraryGridView = it
                    },
                    onSortTypeChange = {
                        sortType = it
                        Settings.shared.libraryContentSort =
                            when (it) {
                                LibrarySortType.RECENTLY_ADDED -> LibraryContentSort.RECENTLY_ADDED
                                LibrarySortType.NAME -> LibraryContentSort.NAME
                                LibrarySortType.LAST_UPDATED -> LibraryContentSort.LAST_UPDATED
                            }
                    },
                    onItemClick = { item ->
                        handleItemClick(
                            item,
                            onNavigateToAlbum,
                            onNavigateToArtist,
                            onNavigateToPlaylist,
                            onNavigateToPodcast,
                            playerConnection,
                            scope,
                        )
                    },
                    onAutoPlaylistClick = {
                        if (it == "uploaded") UploadNotificationState.markSeen()
                        onNavigateToAutoPlaylist?.invoke(it)
                    },
                    itemContainer = { hiddenItem, item, onClick, itemContent ->
                        val shape = RoundedCornerShape(12.dp)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .clip(shape)
                                .combinedClickable(
                                    onClick = onClick,
                                    onLongClickLabel = moreOptionsLabel,
                                    onLongClick = { menuItem = hiddenItem to item },
                                ).padding(6.dp),
                        ) {
                            itemContent()
                        }
                    },
                    sharedTransitionScope = this,
                    bottomPadding = bottomInset,
                    extraBottomPadding = 0.dp,
                    scrollState = libraryGridState,
                )
            }
        }
    }

    menuItem?.let { (hiddenItem, item) ->
        val hideFromLibrary = {
            HiddenLibraryItems.hide(hiddenItem)
            hiddenItemVersion++
            Unit
        }
        val autoPlaylist = autoPlaylists.firstOrNull { item == null && it.type == hiddenItem.id }
        when {
            autoPlaylist != null -> {
                val playlistItem =
                    PlaylistItem(
                        id = "auto:${autoPlaylist.type}",
                        title = autoPlaylist.title,
                        thumbnail = null,
                        author = autoPlaylist.subtitle,
                    )
                PlaylistMenu(
                    playlist = playlistItem,
                    onDismiss = { menuItem = null },
                    onPlay = { withAutoPlaylistSongs(autoPlaylist) { playerConnection?.playQueue(it, queueTitle = autoPlaylist.title) } },
                    onShuffle = {
                        withAutoPlaylistSongs(
                            autoPlaylist,
                        ) { playerConnection?.playQueue(it.shuffled(), queueTitle = autoPlaylist.title) }
                    },
                    onPlayNext = { queueAutoPlaylist(autoPlaylist, playNext = true) },
                    onAddToQueue = { queueAutoPlaylist(autoPlaylist, playNext = false) },
                    onHideFromLibrary = hideFromLibrary,
                    onExport = { autoPlaylistToExport = autoPlaylist },
                    fallbackIcon = autoPlaylist.icon,
                    loadSongs = { loadAutoPlaylistSongs(autoPlaylist.type) },
                    showSpeedDialAction = false,
                    hideFromLibraryLabel = stringResource(R.string.hide_from_library),
                )
            }

            item is AlbumItem -> {
                AlbumMenu(
                    album = item,
                    onDismiss = { menuItem = null },
                    onPlay = { withSongs(item) { playerConnection?.playQueue(it, queueTitle = item.title) } },
                    onShuffle = { withSongs(item) { playerConnection?.playQueue(it.shuffled(), queueTitle = item.title) } },
                    onShare = { share("https://music.youtube.com/browse/${item.id}", resources.getString(R.string.share_album)) },
                    onPlayNext = { queue(item, playNext = true) },
                    onAddToQueue = { queue(item, playNext = false) },
                    onGoToArtist =
                        item.artists
                            .firstOrNull()
                            ?.id
                            ?.let { artistId -> { onNavigateToArtist(artistId) } },
                    onHideFromLibrary = hideFromLibrary,
                    onExport = { exportItem = item },
                )
            }

            item is ArtistItem -> {
                ArtistMenu(
                    artist = item,
                    onDismiss = { menuItem = null },
                    onShuffle = { withSongs(item) { playerConnection?.playQueue(it.shuffled(), queueTitle = item.title) } },
                    onShare = { share("https://music.youtube.com/channel/${item.id}", resources.getString(R.string.share_artist)) },
                    onHideFromLibrary = hideFromLibrary,
                )
            }

            item is PlaylistItem -> {
                PlaylistMenu(
                    playlist = item,
                    onDismiss = { menuItem = null },
                    onPlay = { withSongs(item) { playerConnection?.playQueue(it, queueTitle = item.title) } },
                    onShuffle = { withSongs(item) { playerConnection?.playQueue(it.shuffled(), queueTitle = item.title) } },
                    onShare =
                        item.takeUnless { it.id.startsWith("LP") }?.let {
                            { share("https://music.youtube.com/playlist?list=${item.id}", resources.getString(R.string.share_playlist)) }
                        },
                    onPlayNext = { queue(item, playNext = true) },
                    onAddToQueue = { queue(item, playNext = false) },
                    onRename =
                        item.takeIf { it.isEditable }?.let { playlist ->
                            {
                                renameName = playlist.title
                                playlistToRename = playlist
                            }
                        },
                    onDelete =
                        item.takeIf { it.isEditable }?.let { playlist ->
                            { playlistToDelete = playlist }
                        },
                    onHideFromLibrary = hideFromLibrary,
                    onExport = { exportItem = item },
                )
            }

            item is PodcastItem -> {
                PodcastMenu(
                    podcast = item,
                    onDismiss = { menuItem = null },
                    onPlay = { withSongs(item) { playerConnection?.playQueue(it, queueTitle = item.title) } },
                    onShuffle = { withSongs(item) { playerConnection?.playQueue(it.shuffled(), queueTitle = item.title) } },
                    onShare = { share("https://music.youtube.com/browse/${item.id}", resources.getString(R.string.share_podcast)) },
                    onPlayNext = { queue(item, playNext = true) },
                    onAddToQueue = { queue(item, playNext = false) },
                    onRemoveFromLibrary = hideFromLibrary,
                )
            }

            else -> {
                AdaptiveModalBottomSheet(onDismissRequest = { menuItem = null }) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 24.dp)) {
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.hide_from_library)) },
                            leadingContent = { Icon(MetrolistIcons.Filled.VisibilityOff, contentDescription = null) },
                            modifier =
                                Modifier
                                    .tvFocusHighlight(RoundedCornerShape(12.dp))
                                    .clickable {
                                        hideFromLibrary()
                                        menuItem = null
                                    }.padding(horizontal = 4.dp),
                            tonalElevation = 0.dp,
                        )
                    }
                }
            }
        }
    }

    exportItem?.let { item ->
        CollectionExportDialog(
            title = item.title,
            onDismiss = { exportItem = null },
            loadSongs = { loadMediaItemSongs(item) },
        )
    }

    autoPlaylistToExport?.let { playlist ->
        CollectionExportDialog(
            title = playlist.title,
            onDismiss = { autoPlaylistToExport = null },
            loadSongs = { loadAutoPlaylistSongs(playlist.type) },
        )
    }

    Box(Modifier.fillMaxSize()) {
        if (isLandscape) {
            Box(Modifier.fillMaxSize()) { content() }
        } else {
            val refreshState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = { if (networkAvailable) viewModel.refresh() },
                state = refreshState,
                indicator = {
                    PullToRefreshDefaults.LoadingIndicator(
                        state = refreshState,
                        isRefreshing = uiState.isRefreshing,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = topPadding),
                    )
                },
                modifier = Modifier.fillMaxSize(),
            ) { content() }
        }

        if (viewModel.canManagePlaylists) {
            ExtendedFloatingActionButton(
                onClick = { showCreateDialog = true },
                icon = { Icon(MetrolistIcons.Default.Add, contentDescription = null) },
                text = { Text(stringResource(R.string.new_playlist)) },
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 16.dp, bottom = bottomInset + 16.dp),
            )
        }
    }

    if (showCreateDialog) {
        PlaylistNameDialog(
            title = stringResource(R.string.create_playlist),
            confirmLabel = stringResource(R.string.create_playlist),
            value = createName,
            onValueChange = { createName = it },
            onDismiss = { showCreateDialog = false },
        ) {
            val name = createName
            showCreateDialog = false
            createName = ""
            viewModel.createPlaylist(name) { it.onSuccess(onNavigateToPlaylist) }
        }
    }
    playlistToRename?.let { playlist ->
        PlaylistNameDialog(
            title = stringResource(R.string.rename_playlist),
            confirmLabel = stringResource(R.string.rename),
            value = renameName,
            onValueChange = { renameName = it },
            onDismiss = { playlistToRename = null },
        ) {
            viewModel.renamePlaylist(playlist, renameName) {}
            playlistToRename = null
        }
    }
    playlistToDelete?.let { playlist ->
        AlertDialog(
            onDismissRequest = { playlistToDelete = null },
            title = { Text(stringResource(R.string.delete_playlist_question)) },
            text = { Text(stringResource(R.string.delete_playlist_youtube_message, playlist.title)) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deletePlaylist(playlist) {}
                    playlistToDelete = null
                }) { Text(stringResource(R.string.delete)) }
            },
            dismissButton = { TextButton(onClick = { playlistToDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun PlaylistNameDialog(
    title: String,
    confirmLabel: String,
    value: String,
    onValueChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(value, onValueChange, label = { Text(stringResource(R.string.playlist_name)) }, singleLine = true) },
        confirmButton = { TextButton(enabled = value.isNotBlank(), onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
