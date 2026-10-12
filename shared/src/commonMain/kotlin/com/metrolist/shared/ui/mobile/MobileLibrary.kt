@file:Suppress("FunctionName")

package com.metrolist.shared.ui.mobile

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.collectionPlayCounts
import com.metrolist.shared.db.entities.CachedAudioEntity
import com.metrolist.shared.db.entities.KIND_CACHE
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.db.entities.PlaylistSongMap
import com.metrolist.shared.db.entities.toSongItem
import com.metrolist.shared.db.historySongStats
import com.metrolist.shared.db.visibleHistoryEvents
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.cached_playlist
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.episodes_for_later
import com.metrolist.shared.generated.resources.error
import com.metrolist.shared.generated.resources.filter_downloaded
import com.metrolist.shared.generated.resources.hide_from_library_local
import com.metrolist.shared.generated.resources.library_empty
import com.metrolist.shared.generated.resources.liked_songs
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.my_top_100
import com.metrolist.shared.generated.resources.new_playlist
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.podcasts
import com.metrolist.shared.generated.resources.remove
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.stored_remove_selected_message
import com.metrolist.shared.generated.resources.stored_remove_selected_title
import com.metrolist.shared.generated.resources.uploaded_playlist_name
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.CollectionMeta
import com.metrolist.shared.model.CollectionSort
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PlaylistSongSort
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.defaultDirection
import com.metrolist.shared.model.filterForPlaylistSearch
import com.metrolist.shared.model.playlistOccurrenceKey
import com.metrolist.shared.model.presentCollection
import com.metrolist.shared.model.sortedForLikedPlaylist
import com.metrolist.shared.playlist.removeSongFromLocalPlaylist
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.HiddenLibraryItems
import com.metrolist.shared.settings.LibraryContentSort
import com.metrolist.shared.settings.LibraryFilterType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.storage.isAvailableDownload
import com.metrolist.shared.ui.components.CollectionFilterBar
import com.metrolist.shared.ui.components.LibraryItemContainer
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.PlaylistOrderControls
import com.metrolist.shared.ui.components.SongListItem
import com.metrolist.shared.ui.components.SongSelectionControls
import com.metrolist.shared.ui.components.SongSwipeActions
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.NavigationBackHandler
import com.metrolist.shared.ui.playback.PlaybackController
import com.metrolist.shared.ui.screens.LibraryContent
import com.metrolist.shared.ui.screens.LibraryFilter
import com.metrolist.shared.ui.screens.LibrarySortType
import com.metrolist.shared.ui.screens.PlaylistContent
import com.metrolist.shared.ui.screens.collectionFilterBarText
import com.metrolist.shared.ui.screens.libraryAutoPlaylists
import com.metrolist.shared.ui.screens.libraryContentText
import com.metrolist.shared.ui.screens.playlistContentText
import com.metrolist.shared.ui.screens.playlistOrderControlsText
import com.metrolist.shared.ui.theme.MdSpacing
import com.metrolist.shared.viewmodels.LibraryViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import com.metrolist.shared.model.toSongItem as episodeToSongItem

@OptIn(
    ExperimentalComposeUiApi::class,
    ExperimentalFoundationApi::class,
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalSharedTransitionApi::class,
)
@Composable
internal fun MobileLibrary(
    viewModel: LibraryViewModel,
    onItemClick: (YTItem) -> Unit,
    onAutoPlaylistClick: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    onItemLongClick: ((YTItem) -> Unit)? = null,
    onCreatePlaylist: (() -> Unit)? = null,
    onPlayAlbum: ((AlbumItem) -> Unit)? = null,
) {
    val uiState by viewModel.uiState.collectAsState()
    val hiddenVersion by HiddenLibraryItems.version.collectAsState()
    var selectedFilter by remember {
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

    NavigationBackHandler(enabled = selectedFilter != null) {
        selectedFilter = null
        Settings.shared.libraryFilter = LibraryFilterType.ALL
    }

    var isGridView by remember { mutableStateOf(Settings.shared.libraryGridView) }
    var sortType by remember {
        mutableStateOf(
            when (Settings.shared.libraryContentSort) {
                LibraryContentSort.RECENTLY_ADDED -> LibrarySortType.RECENTLY_ADDED
                LibraryContentSort.NAME -> LibrarySortType.NAME
                LibraryContentSort.LAST_UPDATED -> LibrarySortType.LAST_UPDATED
                LibraryContentSort.ARTIST -> LibrarySortType.ARTIST
                LibraryContentSort.YEAR -> LibrarySortType.YEAR
                LibraryContentSort.SONG_COUNT -> LibrarySortType.SONG_COUNT
                LibraryContentSort.LENGTH -> LibrarySortType.LENGTH
                LibraryContentSort.PLAYTIME -> LibrarySortType.PLAYTIME
                LibraryContentSort.MANUAL -> LibrarySortType.MANUAL
            },
        )
    }
    var manualOrder by remember { mutableStateOf(Settings.shared.libraryManualOrder) }
    val autoPlaylists = libraryAutoPlaylists()

    @Suppress("UNUSED_EXPRESSION")
    hiddenVersion
    var userRefreshing by remember { mutableStateOf(false) }
    val isLoadingNow by rememberUpdatedState(uiState.isLoading)
    // Show the indicator only for a refresh the user requested by pulling, not for automatic loads.
    LaunchedEffect(userRefreshing) {
        if (!userRefreshing) return@LaunchedEffect
        withTimeoutOrNull(1_500L) { snapshotFlow { isLoadingNow }.first { it } }
        snapshotFlow { isLoadingNow }.first { !it }
        userRefreshing = false
    }
    val pullToRefreshState = rememberPullToRefreshState()
    var showCreatePlaylist by remember { mutableStateOf(true) }
    val createPlaylistScrollConnection =
        remember {
            object : NestedScrollConnection {
                override fun onPreScroll(
                    available: Offset,
                    source: NestedScrollSource,
                ): Offset {
                    if (source == NestedScrollSource.UserInput) {
                        when {
                            available.y < -1f -> showCreatePlaylist = false
                            available.y > 1f -> showCreatePlaylist = true
                        }
                    }
                    return Offset.Zero
                }
            }
        }
    Box(modifier = modifier.fillMaxSize().nestedScroll(createPlaylistScrollConnection)) {
        PullToRefreshBox(
            isRefreshing = userRefreshing,
            onRefresh = {
                userRefreshing = true
                if (!isLoadingNow) viewModel.refresh()
            },
            state = pullToRefreshState,
            indicator = {
                PullToRefreshDefaults.LoadingIndicator(
                    state = pullToRefreshState,
                    isRefreshing = userRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                LibraryContent(
                    text = libraryContentText(),
                    items = uiState.items,
                    autoPlaylists = autoPlaylists,
                    hiddenItemKeys = HiddenLibraryItems.keys(),
                    isLoading = uiState.isLoading,
                    isGridView = isGridView,
                    selectedFilter = selectedFilter,
                    sortType = sortType,
                    manualOrder = manualOrder,
                    topPadding = MdSpacing.xs + MdSpacing.xxs,
                    compactGrid = true,
                    onFilterChange = { filter ->
                        selectedFilter = filter
                        Settings.shared.libraryFilter =
                            when (filter) {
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
                                LibrarySortType.ARTIST -> LibraryContentSort.ARTIST
                                LibrarySortType.YEAR -> LibraryContentSort.YEAR
                                LibrarySortType.SONG_COUNT -> LibraryContentSort.SONG_COUNT
                                LibrarySortType.LENGTH -> LibraryContentSort.LENGTH
                                LibrarySortType.PLAYTIME -> LibraryContentSort.PLAYTIME
                                LibrarySortType.MANUAL -> LibraryContentSort.MANUAL
                            }
                    },
                    onManualOrderChange = {
                        manualOrder = it
                        Settings.shared.libraryManualOrder = it
                    },
                    onItemClick = onItemClick,
                    onAutoPlaylistClick = { type ->
                        autoPlaylists.firstOrNull { it.type == type }?.let { onAutoPlaylistClick(type, it.title) }
                    },
                    itemContainer = { hiddenItem, ytItem, onClick, content ->
                        var autoMenuExpanded by remember { mutableStateOf(false) }
                        val onMenuClick: (() -> Unit)? =
                            if (ytItem == null) {
                                { autoMenuExpanded = true }
                            } else {
                                onItemLongClick?.let { callback -> { callback(ytItem) } }
                            }
                        Box {
                            LibraryItemContainer(
                                isGridView = isGridView,
                                onMenuClick = onMenuClick,
                                modifier = Modifier.combinedClickable(onClick = onClick, onLongClick = onMenuClick),
                                content = content,
                            )
                            DropdownMenu(expanded = autoMenuExpanded, onDismissRequest = { autoMenuExpanded = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(Res.string.hide_from_library_local)) },
                                    onClick = {
                                        HiddenLibraryItems.hide(hiddenItem)
                                        autoMenuExpanded = false
                                    },
                                )
                            }
                        }
                    },
                    scrollState = rememberLazyGridState(),
                    onPlayAlbum = onPlayAlbum,
                    sharedTransitionScope = this,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        if (onCreatePlaylist != null) {
            AnimatedVisibility(
                visible = showCreatePlaylist,
                enter = fadeIn() + slideInVertically { it / 2 },
                exit = fadeOut() + slideOutVertically { it / 2 },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
            ) {
                ExtendedFloatingActionButton(
                    onClick = onCreatePlaylist,
                    icon = { Icon(MetrolistIcons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(Res.string.new_playlist)) },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MobileSongCollectionScreen(
    type: String,
    title: String,
    localPlaylistId: String?,
    database: MusicDatabase,
    playbackController: PlaybackController,
    onBack: () -> Unit,
    onMoreOptions: (PlaylistItem) -> Unit,
    onSongMenu: (SongItem, (() -> Unit)?) -> Unit,
    onDownload: (List<SongItem>) -> Unit,
    onRemoveDownloads: (List<String>) -> Unit,
    onAddToPlaylist: (List<SongItem>) -> Unit,
    onSwipeFeedback: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    val isStoredCollection = localPlaylistId == null && type in setOf("downloaded", "cached")
    var collectionEntries by remember(type) { mutableStateOf<List<CachedAudioEntity>>(emptyList()) }
    var collectionQuery by remember(type) { mutableStateOf("") }
    var collectionSort by remember(type) { mutableStateOf(CollectionSort.NEWEST) }
    var collectionDirection by remember(type) { mutableStateOf(SortDirection.DESCENDING) }
    val playCounts by remember(database) { database.collectionPlayCounts() }.collectAsState(emptyMap())
    val metadata =
        remember(collectionEntries, playCounts) {
            collectionEntries.associate {
                it.songId to
                    CollectionMeta(it.cachedAt, it.fileSize, it.lastAccessedAt, playCounts[it.songId] ?: 0)
            }
        }
    var localPlaylistSongs by remember(localPlaylistId) {
        mutableStateOf<List<Pair<SongItem, PlaylistSongMap>>>(emptyList())
    }
    var loadedSongs by remember(type, localPlaylistId) { mutableStateOf<List<SongItem>>(emptyList()) }
    var isLoading by remember(type, localPlaylistId) { mutableStateOf(true) }
    var loadError by remember(type, localPlaylistId) { mutableStateOf(false) }
    var retryGeneration by remember(type, localPlaylistId) { mutableIntStateOf(0) }
    var likedSort by remember { mutableStateOf(Settings.shared.playlistSongSort) }
    var likedSortDirection by remember { mutableStateOf(Settings.shared.playlistSongSortDirection) }
    var likedReorderMode by remember(type, localPlaylistId) { mutableStateOf(false) }
    var selectionMode by remember(localPlaylistId ?: type) { mutableStateOf(false) }
    var selectedKeys by remember(localPlaylistId ?: type) { mutableStateOf(emptySet<String>()) }
    var selectionQuery by remember(localPlaylistId ?: type) { mutableStateOf("") }
    var confirmRemoveSelected by remember(type) { mutableStateOf(false) }
    val playbackState by playbackController.state.collectAsState()
    val blockedVersion by BlockedContent.version.collectAsState()
    val blocked = remember(blockedVersion) { BlockedContent.snapshot() }

    LaunchedEffect(type, localPlaylistId, database, retryGeneration) {
        isLoading = true
        loadError = false
        loadedSongs =
            try {
                val loaded =
                    if (localPlaylistId != null) {
                        database
                            .dao()
                            .playlistSongs(localPlaylistId)
                            .collect { entries ->
                                localPlaylistSongs = entries.map { it.song.toSongItem() to it.map }
                                isLoading = false
                            }
                        return@LaunchedEffect
                    } else {
                        when (type) {
                            "liked" -> {
                                SongLikeState.likedSongsFlow.collect {
                                    loadedSongs = it
                                    isLoading = false
                                }
                                return@LaunchedEffect
                            }

                            "downloaded" -> {
                                database.dao().cachedAudioByKind(KIND_DOWNLOAD).collect { entries ->
                                    collectionEntries = entries
                                    loadedSongs =
                                        entries.filter(::isAvailableDownload).map { entry ->
                                            SongItem(
                                                id = entry.songId,
                                                title = entry.title,
                                                thumbnail = entry.thumbnailUrl,
                                                artists =
                                                    entry.artist.split(",").mapNotNull { name ->
                                                        name.trim().takeIf { it.isNotBlank() && it != "Unknown" }?.let {
                                                            ArtistTiny(id = null, name = it)
                                                        }
                                                    },
                                                album = null,
                                                duration = null,
                                            )
                                        }
                                    isLoading = false
                                }
                                return@LaunchedEffect
                            }

                            "top100" -> {
                                database.dao().events().visibleHistoryEvents().collect { events ->
                                    loadedSongs = historySongStats(events).take(100).map { it.first.toSongItem() }
                                    isLoading = false
                                }
                                return@LaunchedEffect
                            }

                            "cached" -> {
                                database.dao().cachedAudioByKind(KIND_CACHE).collect { entries ->
                                    collectionEntries = entries
                                    loadedSongs =
                                        entries.map { entry ->
                                            SongItem(
                                                id = entry.songId,
                                                title = entry.title,
                                                thumbnail = entry.thumbnailUrl,
                                                artists =
                                                    entry.artist.split(",").mapNotNull { name ->
                                                        name.trim().takeIf { it.isNotBlank() && it != "Unknown" }?.let {
                                                            ArtistTiny(id = null, name = it)
                                                        }
                                                    },
                                                album = null,
                                                duration = null,
                                            )
                                        }
                                    isLoading = false
                                }
                                return@LaunchedEffect
                            }

                            "uploaded" -> {
                                GlobalYouTubeRepository.instance.getLibraryUploadSongs(limit = 500)
                            }

                            "podcasts" -> {
                                val remoteEpisodes =
                                    runCatching {
                                        GlobalYouTubeRepository.instance.getNewPodcastEpisodes()
                                    }.getOrDefault(emptyList())
                                if (remoteEpisodes.isNotEmpty()) {
                                    remoteEpisodes
                                } else {
                                    database
                                        .dao()
                                        .savedPodcastEpisodesByCreateDateAsc()
                                        .first()
                                        .map { it.toSongItem() }
                                }
                            }

                            "SE" -> {
                                val remoteEpisodes =
                                    runCatching {
                                        GlobalYouTubeRepository.instance.getSavedEpisodes(limit = null)
                                    }.getOrDefault(emptyList())
                                if (remoteEpisodes.isNotEmpty()) {
                                    remoteEpisodes.map { it.episodeToSongItem() }
                                } else {
                                    database
                                        .dao()
                                        .savedPodcastEpisodesByCreateDateAsc()
                                        .first()
                                        .map { it.toSongItem() }
                                }
                            }

                            else -> {
                                emptyList()
                            }
                        }
                    }
                loaded
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                loadError = true
                emptyList()
            }
        isLoading = false
    }

    val playlistEntries = remember(localPlaylistSongs, blocked) { localPlaylistSongs.filterNot { blocked.isBlocked(it.first) } }
    val baseSongs =
        remember(localPlaylistId, playlistEntries, loadedSongs, blocked) {
            if (localPlaylistId != null) playlistEntries.map { it.first } else loadedSongs.filterNot(blocked::isBlocked)
        }
    val isLikedCollection = localPlaylistId == null && type == "liked"
    val songs =
        remember(
            baseSongs,
            isLikedCollection,
            likedSort,
            likedSortDirection,
            likedReorderMode,
            isStoredCollection,
            metadata,
            collectionQuery,
            collectionSort,
            collectionDirection,
        ) {
            if (isStoredCollection) {
                baseSongs.presentCollection(collectionQuery, collectionSort, collectionDirection) { metadata[it.id] }
            } else if (isLikedCollection && !likedReorderMode) {
                baseSongs.sortedForLikedPlaylist(likedSort, likedSortDirection)
            } else {
                baseSongs
            }
        }
    val errorText = stringResource(Res.string.error)
    val retryText = stringResource(Res.string.retry)
    val defaultLikedTitle = stringResource(Res.string.liked_songs)
    val defaultDownloadedTitle = stringResource(Res.string.filter_downloaded)
    val defaultTopTitle = stringResource(Res.string.my_top_100)
    val defaultCachedTitle = stringResource(Res.string.cached_playlist)
    val defaultUploadedTitle = stringResource(Res.string.uploaded_playlist_name)
    val defaultPodcastsTitle = stringResource(Res.string.podcasts)
    val defaultSeTitle = stringResource(Res.string.episodes_for_later)
    val resolvedTitle =
        title.ifBlank {
            when (type) {
                "liked" -> defaultLikedTitle
                "downloaded" -> defaultDownloadedTitle
                "top100" -> defaultTopTitle
                "cached" -> defaultCachedTitle
                "uploaded" -> defaultUploadedTitle
                "podcasts" -> defaultPodcastsTitle
                "SE" -> defaultSeTitle
                else -> title
            }
        }

    when {
        isLoading -> {
            LoadingScreen(modifier.fillMaxSize())
        }

        loadError -> {
            Column(
                modifier = modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(errorText)
                Button(onClick = { retryGeneration++ }, modifier = Modifier.padding(top = 12.dp)) {
                    Text(retryText)
                }
            }
        }

        else -> {
            val playlist =
                remember(type, localPlaylistId, resolvedTitle, songs) {
                    PlaylistItem(
                        id = localPlaylistId ?: type,
                        title = resolvedTitle,
                        thumbnail = songs.firstOrNull()?.thumbnail,
                        author = null,
                        songCount = "${songs.size}",
                    )
                }
            val fallbackIcon =
                when (type) {
                    "liked" -> MetrolistIcons.Filled.Favorite
                    "downloaded" -> MetrolistIcons.Outlined.Download
                    "top100" -> MetrolistIcons.AutoMirrored.Outlined.TrendingUp
                    "cached" -> MetrolistIcons.Outlined.Cached
                    "uploaded" -> MetrolistIcons.Outlined.Backup
                    "podcasts" -> MetrolistIcons.Filled.Podcasts
                    "SE" -> MetrolistIcons.AutoMirrored.Outlined.QueueMusic
                    else -> MetrolistIcons.AutoMirrored.Rounded.QueueMusic
                }

            val displayedSongs = songs.filterForPlaylistSearch(selectionQuery)

            fun key(song: SongItem) = song.playlistOccurrenceKey(songs.indexOfFirst { it === song }.coerceAtLeast(0))
            val selectedSongs = displayedSongs.filter { key(it) in selectedKeys }
            val displayedKeys = displayedSongs.mapTo(mutableSetOf(), ::key)

            fun openSongMenu(song: SongItem) {
                val mapping = playlistEntries.firstOrNull { it.first === song }?.second
                onSongMenu(
                    song,
                    mapping?.let { selected ->
                        {
                            scope.launch { removeSongFromLocalPlaylist(database, selected).onFailure { loadError = true } }
                            Unit
                        }
                    },
                )
            }
            PlaylistContent(
                trackContainer = { song, _, content ->
                    SongSwipeActions(song, onSwipeFeedback, enabled = !likedReorderMode, content = content)
                },
                playlist = playlist,
                songs = displayedSongs,
                searchQuery = selectionQuery,
                onSearchQueryChange = { selectionQuery = it },
                text = playlistContentText(),
                onPlayAll = {
                    if (songs.isNotEmpty()) playbackController.play(songs.first(), songs)
                },
                onShuffle = {
                    if (songs.isNotEmpty()) {
                        val shuffled = songs.shuffled()
                        playbackController.play(shuffled.first(), shuffled)
                    }
                },
                onMoreOptions =
                    when {
                        localPlaylistId != null -> {
                            { onMoreOptions(playlist.copy(isLocal = true)) }
                        }

                        isLikedCollection -> {
                            { onMoreOptions(playlist.copy(id = "LM")) }
                        }

                        else -> {
                            null
                        }
                    },
                onTrackClick = { song, index ->
                    if (selectionMode) {
                        val songKey = key(song)
                        selectedKeys = if (songKey in selectedKeys) selectedKeys - songKey else selectedKeys + songKey
                    } else {
                        playbackController.playQueue(displayedSongs, index)
                    }
                },
                onTrackLongClick = { song ->
                    selectionMode = true
                    selectedKeys = selectedKeys + key(song)
                },
                selectionControls = {
                    if (selectionMode) {
                        SongSelectionControls(
                            selectedCount = selectedSongs.size,
                            allSelected = displayedKeys.isNotEmpty() && selectedKeys.containsAll(displayedKeys),
                            onDone = {
                                selectionMode = false
                                selectedKeys = emptySet()
                            },
                            onSelectAll = {
                                selectedKeys =
                                    if (selectedKeys.containsAll(displayedKeys)) {
                                        selectedKeys - displayedKeys
                                    } else {
                                        selectedKeys +
                                            displayedKeys
                                    }
                            },
                            onPlayNext = { playbackController.playNext(selectedSongs) },
                            onAddToQueue = { playbackController.addToQueue(selectedSongs) },
                            onDownload = { onDownload(selectedSongs) },
                            onAddToPlaylist = { onAddToPlaylist(selectedSongs) },
                            onRemove =
                                when {
                                    isLikedCollection -> {
                                        { selectedSongs.forEach { SongLikeState.removeLike(it.id) } }
                                    }

                                    localPlaylistId != null -> {
                                        {
                                            val keys = selectedSongs.mapTo(mutableSetOf(), ::key)
                                            val mappings = playlistEntries.filter { key(it.first) in keys }.map { it.second }
                                            selectedKeys = emptySet()
                                            selectionMode = false
                                            scope.launch {
                                                for (mapping in mappings) {
                                                    if (removeSongFromLocalPlaylist(database, mapping).isFailure) {
                                                        loadError = true
                                                        break
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    else -> {
                                        null
                                    }
                                },
                        )
                    }
                },
                trackTrailingContent = { song, _ ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selectionMode) {
                            Checkbox(checked = key(song) in selectedKeys, onCheckedChange = {
                                val songKey = key(song)
                                selectedKeys = if (songKey in selectedKeys) selectedKeys - songKey else selectedKeys + songKey
                            })
                        }
                        IconButton(onClick = { openSongMenu(song) }) {
                            Icon(MetrolistIcons.Default.MoreVert, stringResource(Res.string.more_options))
                        }
                    }
                },
                onTrackMenuClick = { song, _ -> openSongMenu(song) },
                reorderMode = likedReorderMode,
                onReorder = { fromIndex, toIndex ->
                    val from = songs.getOrNull(fromIndex)
                    val to = songs.getOrNull(toIndex)
                    if (from != null && to != null) SongLikeState.moveLike(from.id, to.id)
                },
                orderControls =
                    if (isStoredCollection) {
                        {
                            CollectionFilterBar(
                                text = collectionFilterBarText(),
                                query = collectionQuery,
                                onQueryChange = { collectionQuery = it },
                                sort = collectionSort,
                                onSortChange = {
                                    collectionSort = it
                                    collectionDirection = it.defaultDirection
                                },
                                sortDirection = collectionDirection,
                                onSortDirectionChange = { collectionDirection = it },
                                selectedCount = selectedSongs.size,
                                selectAllEnabled = displayedKeys.isNotEmpty(),
                                allDisplayedSelected = displayedKeys.isNotEmpty() && selectedKeys.containsAll(displayedKeys),
                                onSelectAll = {
                                    selectionMode = true
                                    selectedKeys =
                                        if (selectedKeys.containsAll(displayedKeys)) {
                                            selectedKeys - displayedKeys
                                        } else {
                                            selectedKeys +
                                                displayedKeys
                                        }
                                },
                                onRemoveSelected = if (type == "downloaded") ({ confirmRemoveSelected = true }) else null,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    } else if (isLikedCollection) {
                        {
                            PlaylistOrderControls(
                                text = playlistOrderControlsText(),
                                sort = likedSort,
                                sortDirection = likedSortDirection,
                                reorderMode = likedReorderMode,
                                canReorder = true,
                                reorderEnabled =
                                    likedSort == PlaylistSongSort.ORIGINAL ||
                                        (likedSort == PlaylistSongSort.DATE_ADDED && likedSortDirection == SortDirection.ASCENDING),
                                onSortChange = {
                                    likedSort = it
                                    Settings.shared.playlistSongSort = it
                                },
                                onSortDirectionChange = {
                                    likedSortDirection = it
                                    Settings.shared.playlistSongSortDirection = it
                                },
                                onReorderModeChange = {
                                    likedReorderMode = it
                                    selectionMode = false
                                    selectedKeys = emptySet()
                                },
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    } else {
                        null
                    },
                onBackClick = onBack,
                fallbackIcon = fallbackIcon,
                currentSongId = playbackState.currentSong?.id,
                isPlaying = playbackState.isPlaying,
                modifier = modifier.fillMaxSize(),
            )
            if (confirmRemoveSelected) {
                AlertDialog(
                    onDismissRequest = { confirmRemoveSelected = false },
                    title = {
                        Text(
                            pluralStringResource(Res.plurals.stored_remove_selected_title, selectedSongs.size, selectedSongs.size),
                        )
                    },
                    text = { Text(stringResource(Res.string.stored_remove_selected_message)) },
                    confirmButton = {
                        TextButton(onClick = {
                            confirmRemoveSelected = false
                            onRemoveDownloads(selectedSongs.map(SongItem::id))
                            selectionMode = false
                            selectedKeys = emptySet()
                        }) { Text(stringResource(Res.string.remove), color = MaterialTheme.colorScheme.error) }
                    },
                    dismissButton = {
                        TextButton(onClick = { confirmRemoveSelected = false }) { Text(stringResource(Res.string.cancel)) }
                    },
                )
            }
        }
    }
}
