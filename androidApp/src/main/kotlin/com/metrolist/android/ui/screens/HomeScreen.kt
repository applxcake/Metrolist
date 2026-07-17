/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens

import android.content.res.Configuration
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.Text
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.LocalIsTv
import com.metrolist.android.constants.NavigationBarHeight
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.PlayerConnection
import com.metrolist.android.ui.component.AdaptiveModalBottomSheet
import com.metrolist.android.ui.component.shimmer.HomeScreenShimmer
import com.metrolist.android.ui.components.ChipsRow
import com.metrolist.android.ui.components.ErrorBox
import com.metrolist.android.ui.components.ForgottenFavoritesHorizontalGrid
import com.metrolist.android.ui.components.KeepListeningGrid
import com.metrolist.android.ui.components.MoodAndGenresCarousel
import com.metrolist.android.ui.components.NewReleaseItem
import com.metrolist.android.ui.components.QuickPicksHorizontalGrid
import com.metrolist.android.ui.components.SectionTitle
import com.metrolist.android.ui.components.SimilarToSection
import com.metrolist.android.ui.components.SpeedDialGrid
import com.metrolist.android.ui.components.SquareImageCarousel
import com.metrolist.android.ui.components.TiledTrackGrid
import com.metrolist.android.ui.components.TrackItemCarousel
import com.metrolist.android.ui.components.handleItemClick
import com.metrolist.android.ui.menu.SongMenu
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.ui.tv.RequestTvFocus
import com.metrolist.android.ui.utils.playQueue
import com.metrolist.android.ui.utils.playSong
import com.metrolist.android.viewmodels.HomeViewModel
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.android.viewmodels.LibraryViewModel
import com.metrolist.shared.auth.AuthManager
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.CoroutineScope
import org.koin.androidx.compose.koinViewModel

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
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
    onNavigateToHomeSection: (String, String) -> Unit = { _, _ -> },
    viewModel: HomeViewModel = koinViewModel<HomeViewModel>(),
    libraryViewModel: LibraryViewModel = koinViewModel<LibraryViewModel>(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()

    val listState = rememberLazyListState()
    val quickPicksGridState = rememberLazyGridState()
    val forgottenFavoritesGridState = rememberLazyGridState()
    var selectedMenuSong by remember { mutableStateOf<SongItem?>(null) }
    var selectedSpeedDialItem by remember { mutableStateOf<YTItem?>(null) }
    var showSpeedDialSurpriseMenu by remember { mutableStateOf(false) }
    val authManager = remember { AuthManager() }
    val isLoggedIn = authManager.isLoggedIn
    var isRefreshing by remember { mutableStateOf(false) }
    val showTopRefreshIndicator = isRefreshing || uiState.isRefreshing
    val isTv = LocalIsTv.current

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
    val navigationBottomPadding = if (isLandscape || miniPlayerInset > 0.dp) 0.dp else NavigationBarHeight
    val statusBarPadding = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val topAppBarHeight = 64.dp
    val topPadding = statusBarPadding + topAppBarHeight

    val tiledSectionFocusRequester = remember { FocusRequester() }
    val initialTvFocusRequester = remember { FocusRequester() }
    RequestTvFocus(initialTvFocusRequester, uiState.isLoading)
    val homeContent: @Composable () -> Unit = {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(
                top = topPadding,
                bottom = navigationBottomPadding + miniPlayerInset + 16.dp,
            ),
            modifier = Modifier.fillMaxSize().focusGroup().focusRestorer()
        ) {
            if (isTv) {
                item(key = "tv_refresh") {
                    Button(
                        onClick = {
                            isRefreshing = true
                            viewModel.refresh { isRefreshing = false }
                        },
                        enabled = !showTopRefreshIndicator,
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .focusRequester(initialTvFocusRequester)
                            .tvFocusHighlight(),
                    ) {
                        Text(if (showTopRefreshIndicator) "Refreshing" else "Refresh")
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
                            Text("An error occurred :(")
                            ErrorBox(uiState.error ?: "Unknown error")
                        }
                    }
                }

                else -> {
                    item {
                        ChipsRow(
                            chips = uiState.chips,
                            currentValue = selectedChip,
                            onValueUpdate = { chip -> viewModel.toggleChip(chip) },
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }

                    renderHomeContent(
                        uiState = uiState,
                        onNavigateToAlbum = onNavigateToAlbum,
                        onNavigateToArtist = onNavigateToArtist,
                        onNavigateToPlaylist = onNavigateToPlaylist,
                        onNavigateToPodcast = onNavigateToPodcast,
                        onNavigateToBrowse = onNavigateToBrowse,
                        onNavigateToHomeSection = onNavigateToHomeSection,
                        quickPicksGridState = quickPicksGridState,
                        forgottenFavoritesGridState = forgottenFavoritesGridState,
                        playerConnection = playerConnection,
                        scope = scope,
                        isLoggedIn = isLoggedIn,
                        isLandscape = isLandscape,
                        tiledSectionFocusRequester = tiledSectionFocusRequester,
                        onShowMenu = { selectedMenuSong = it },
                        onShowSpeedDialMenu = { item ->
                            if (
                                item is SongItem ||
                                item is AlbumItem ||
                                item is ArtistItem ||
                                item is PlaylistItem ||
                                item is PodcastItem
                            ) {
                                selectedSpeedDialItem = item
                            }
                        },
                        onShowSpeedDialSurpriseMenu = { showSpeedDialSurpriseMenu = true },
                    )
                }
            }
        }
    }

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
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = topPadding),
                ) {
                    if (showTopRefreshIndicator) {
                        CircularProgressIndicator()
                    } else {
                        PullToRefreshDefaults.Indicator(
                            state = pullToRefreshState,
                            isRefreshing = false,
                        )
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) {
            homeContent()
        }
    } else {
        homeContent()
    }

    // Song context menu
    val contextForShare = androidx.compose.ui.platform.LocalContext.current
    selectedMenuSong?.let { song ->
        SongMenu(
            song = song,
            isLiked = false,
            onDismiss = { selectedMenuSong = null },
            onPlayNext = {
                playerConnection?.addToQueue(song, playNext = true)
                selectedMenuSong = null
            },
            onAddToQueue = {
                playerConnection?.addToQueue(song)
                selectedMenuSong = null
            },
            onShare = {
                val shareIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(android.content.Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=${song.id}")
                }
                val chooser = android.content.Intent.createChooser(shareIntent, "Share Song")
                chooser.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                contextForShare.startActivitySafely(chooser)
                selectedMenuSong = null
            },
            onGoToAlbum = { song.album?.id?.let { onNavigateToAlbum(it) }; selectedMenuSong = null },
            onGoToArtist = { song.artists.firstOrNull()?.id?.let { onNavigateToArtist(it) }; selectedMenuSong = null },
        )
    }

    selectedSpeedDialItem?.let { item ->
        HomeSpeedDialItemMenu(
            item = item,
            pinnedIds = uiState.speedDialPinnedIds,
            onDismiss = { selectedSpeedDialItem = null },
            onPin = { viewModel.pinSpeedDialItem(item) },
            onUnpin = { viewModel.unpinSpeedDialItem(item.id) },
            onMoveEarlier = { viewModel.moveSpeedDialItemEarlier(item.id) },
            onMoveLater = { viewModel.moveSpeedDialItemLater(item.id) },
        )
    }

    if (showSpeedDialSurpriseMenu) {
        HomeSpeedDialSurpriseMenu(
            isPinned = uiState.speedDialSurprisePinned,
            onDismiss = { showSpeedDialSurpriseMenu = false },
            onSetPinned = viewModel::setSpeedDialSurprisePinned,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun LazyListScope.renderHomeContent(
    uiState: HomeViewModel.HomeUiState,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToPlaylist: (String) -> Unit,
    onNavigateToPodcast: (String) -> Unit,
    onNavigateToBrowse: (String, String?, String) -> Unit,
    onNavigateToHomeSection: (String, String) -> Unit,
    quickPicksGridState: LazyGridState,
    forgottenFavoritesGridState: LazyGridState,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope,
    isLoggedIn: Boolean,
    isLandscape: Boolean,
    tiledSectionFocusRequester: FocusRequester,
    onShowMenu: ((SongItem) -> Unit)? = null,
    onShowSpeedDialMenu: (YTItem) -> Unit,
    onShowSpeedDialSurpriseMenu: () -> Unit,
) {
    fun openBrowseSectionOrCached(
        key: String,
        title: String,
        browseIdPrefix: String,
    ) {
        val section = uiState.data?.firstOrNull { it.browseId?.startsWith(browseIdPrefix) == true }
        val browseId = section?.browseId
        if (browseId != null) {
            onNavigateToBrowse(browseId, section.params, section.title)
        } else {
            onNavigateToHomeSection(key, title)
        }
    }

    val keepListeningItems = uiState.keepListening.take(6)
    val tiledSectionIndex = if (isLandscape) uiState.sections.indexOfFirst { it.items.isNotEmpty() }.takeIf { it >= 0 } else null
    val tiledSection = tiledSectionIndex?.let { uiState.sections[it] }

    fun onHomeItemClick(item: YTItem) {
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

    item(key = "speed_dial") {
        if (isLandscape && (keepListeningItems.isNotEmpty() || tiledSection != null)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, top = 10.dp, end = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    SectionTitle(title = "Speed dial")

                    SpeedDialGrid(
                        items = uiState.speedDialItems,
                        pinnedIds = uiState.speedDialPinnedIds,
                        surprisePinned = uiState.speedDialSurprisePinned,
                        playerConnection = playerConnection,
                        scope = scope,
                        onNavigateToAlbum = onNavigateToAlbum,
                        onNavigateToArtist = onNavigateToArtist,
                        onNavigateToPlaylist = onNavigateToPlaylist,
                        onNavigateToPodcast = onNavigateToPodcast,
                        onNavigateToBrowse = onNavigateToBrowse,
                        onShowMenu = onShowMenu,
                        onShowSpeedDialMenu = onShowSpeedDialMenu,
                        onShowSurpriseMenu = onShowSpeedDialSurpriseMenu,
                        landscapeMaxItemSize = 144.dp,
                        rightExitFocusRequester = tiledSectionFocusRequester,
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    if (keepListeningItems.isNotEmpty()) {
                        SectionTitle(
                            title = "Keep listening",
                            onClick = { openBrowseSectionOrCached("keep_listening", "Keep listening", "FEmusic_listen_again") },
                        )

                        KeepListeningGrid(
                            items = keepListeningItems,
                            onItemClick = ::onHomeItemClick,
                            onShowMenu = onShowMenu,
                            height = 386.dp,
                            firstItemFocusRequester = tiledSectionFocusRequester,
                        )
                    } else if (tiledSection != null) {
                        HomeTrackSection(
                            title = tiledSection.title,
                            items = tiledSection.items,
                            onTitleClick = { openHomeSection(tiledSection, tiledSectionIndex, onNavigateToBrowse, onNavigateToHomeSection) },
                            onItemClick = ::onHomeItemClick,
                            onShowMenu = onShowMenu,
                            firstItemFocusRequester = tiledSectionFocusRequester,
                            useGrid = true,
                        )
                    }
                }
            }
        } else {
            Column(modifier = Modifier.padding(start = 12.dp, top = 10.dp, end = 12.dp)) {
                SectionTitle(title = "Speed dial")

                SpeedDialGrid(
                    items = uiState.speedDialItems,
                    pinnedIds = uiState.speedDialPinnedIds,
                    surprisePinned = uiState.speedDialSurprisePinned,
                    playerConnection = playerConnection,
                    scope = scope,
                    onNavigateToAlbum = onNavigateToAlbum,
                    onNavigateToArtist = onNavigateToArtist,
                    onNavigateToPlaylist = onNavigateToPlaylist,
                    onNavigateToPodcast = onNavigateToPodcast,
                    onNavigateToBrowse = onNavigateToBrowse,
                    onShowMenu = onShowMenu,
                    onShowSpeedDialMenu = onShowSpeedDialMenu,
                    onShowSurpriseMenu = onShowSpeedDialSurpriseMenu,
                )
            }
        }
    }

    if (keepListeningItems.isNotEmpty() && !isLandscape) {
        item(key = "keep_listening") {
            Column(modifier = Modifier.padding(start = 16.dp, top = 23.dp, end = 16.dp)) {
                SectionTitle(
                    title = "Keep listening",
                    onClick = { openBrowseSectionOrCached("keep_listening", "Keep listening", "FEmusic_listen_again") },
                )

                KeepListeningGrid(
                    items = keepListeningItems,
                    onItemClick = ::onHomeItemClick,
                    onShowMenu = onShowMenu,
                )
            }
        }
    }

    if (uiState.quickPicks.isNotEmpty()) {
        item(key = "quick_picks") {
            Column(modifier = Modifier.padding(start = 16.dp, top = 23.dp, end = 16.dp)) {
                SectionTitle(
                    title = "Quick picks",
                    onShuffleClick = {
                        playQueue(
                            uiState.quickPicks.shuffled(),
                            0,
                            playerConnection,
                            queueTitle = "Quick picks",
                        )
                    },
                )

                QuickPicksHorizontalGrid(
                    songs = uiState.quickPicks,
                    gridState = quickPicksGridState,
                    onPlaySong = { song ->
                        playSong(song, playerConnection, scope)
                    },
                )
            }
        }
    }

    if (uiState.userPlaylists.isNotEmpty() && isLoggedIn) {
        item(key = "user_playlists") {
            Column(modifier = Modifier.padding(start = 16.dp, top = 23.dp, end = 16.dp)) {
                SectionTitle(
                    title = "Your YouTube library",
                    onClick = { openBrowseSectionOrCached("user_playlists", "Your YouTube library", "FEmusic_library_landing") },
                )

                SquareImageCarousel(
                    items =
                        uiState.userPlaylists.distinctBy { it.id }.map { item ->
                            val subtitle =
                                when {
                                    item.isAutoPlaylist -> "Auto playlist${item.songCount?.let { " · $it tracks" } ?: ""}"
                                    item.author != null -> "${item.author}${item.songCount?.let { " · $it tracks" } ?: ""}"
                                    else -> item.songCount?.let { "$it tracks" } ?: ""
                                }

                            val thumbnail =
                                item.thumbnailUrl ?: when (item.name) {
                                    "Liked Music" -> "https://music.youtube.com/placeholder/liked_music"
                                    else -> null
                                }

                            PlaylistItem(
                                title = item.name,
                                thumbnail = thumbnail,
                                id = item.id,
                                author = subtitle,
                                songCount = item.songCount?.toString(),
                            )
                        },
                    onItemClick = { item -> onNavigateToPlaylist(item.id) },
                )
            }
        }
    }

    if (uiState.newReleases.isNotEmpty()) {
        item(key = "new_releases") {
            Column(modifier = Modifier.padding(start = 16.dp, top = 23.dp, end = 16.dp)) {
                SectionTitle(
                    title = "New releases",
                    onClick = { openBrowseSectionOrCached("new_releases", "New releases", "FEmusic_new_releases") },
                )

                NewReleaseItem(
                    album = uiState.newReleases.first(),
                    onClick = { onNavigateToAlbum(uiState.newReleases.first().id) },
                    onPlayClick = {
                        uiState.newReleases.first().playlistId?.let { playlistId ->
                            onNavigateToPlaylist(playlistId)
                        } ?: onNavigateToAlbum(uiState.newReleases.first().id)
                    },
                )
            }
        }
    }

    if (uiState.forgottenFavorites.isNotEmpty()) {
        item(key = "forgotten_favorites") {
            Column(modifier = Modifier.padding(start = 16.dp, top = 23.dp, end = 16.dp)) {
                SectionTitle(
                    title = "Forgotten favorites",
                    onShuffleClick = {
                        val shuffled = uiState.forgottenFavorites.shuffled()
                        playQueue(
                            shuffled,
                            0,
                            playerConnection,
                            queueTitle = "Forgotten favorites",
                        )
                    },
                )

                ForgottenFavoritesHorizontalGrid(
                    songs = uiState.forgottenFavorites,
                    gridState = forgottenFavoritesGridState,
                    onPlaySong = { song ->
                        playSong(song, playerConnection, scope)
                    },
                )
            }
        }
    }

    if (uiState.podcasts.isNotEmpty()) {
        item(key = "podcasts") {
            Column(modifier = Modifier.padding(start = 16.dp, top = 23.dp, end = 16.dp)) {
                SectionTitle(
                    title = "Podcasts for you",
                    onClick = { openBrowseSectionOrCached("podcasts", "Podcasts for you", "FEmusic_immersive") },
                )

                SquareImageCarousel(
                    items = uiState.podcasts,
                    onItemClick = { item -> onNavigateToPodcast(item.id) },
                )
            }
        }
    }

    if (uiState.recapPlaylists.isNotEmpty()) {
        item(key = "recap") {
            Column(modifier = Modifier.padding(start = 16.dp, top = 23.dp, end = 16.dp)) {
                SectionTitle(
                    title = "Recap",
                    onClick = { onNavigateToHomeSection("recap", "Recap") },
                )

                SquareImageCarousel(
                    items = uiState.recapPlaylists,
                    onItemClick = { item -> onNavigateToPlaylist(item.id) },
                )
            }
        }
    }

    if (uiState.moodsAndGenres.isNotEmpty()) {
        item(key = "moods_and_genres") {
            Column(modifier = Modifier.padding(start = 16.dp, top = 23.dp, end = 16.dp)) {
                SectionTitle(title = "Mood and genres")

                MoodAndGenresCarousel(
                    genres = uiState.moodsAndGenres,
                    onGenreClick = { genre -> onNavigateToBrowse(genre.id, genre.params, genre.name) },
                )
            }
        }
    }

    uiState.similarRecommendations.forEachIndexed { index, (artist, items) ->
        item(key = "similar_${index}_title") {
            Column(modifier = Modifier.padding(start = 16.dp, top = 23.dp, end = 16.dp)) {
                SimilarToSection(
                    artist = artist,
                    onNavigateToArtist = onNavigateToArtist,
                    onClick = { onNavigateToHomeSection("similar:$index", "Similar to ${artist.title}") },
                )
            }
        }
        item(key = "similar_${index}_items") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                TrackItemCarousel(
                    items = items,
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
                    onShowMenu = onShowMenu,
                )
            }
        }
    }

    if (uiState.trending.isNotEmpty()) {
        item(key = "trending") {
            Column(modifier = Modifier.padding(start = 16.dp, top = 23.dp, end = 16.dp)) {
                SectionTitle(
                    title = "Pop tube of the moment",
                    onClick = { openBrowseSectionOrCached("trending", "Pop tube of the moment", "FEmusic_charts") },
                )

                TrackItemCarousel(
                    items = uiState.trending,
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
                    onShowMenu = onShowMenu,
                )
            }
        }
    }

    if (uiState.communityPlaylist.isNotEmpty()) {
        item(key = "community") {
            Column(modifier = Modifier.padding(start = 16.dp, top = 23.dp, end = 16.dp)) {
                SectionTitle(
                    title = "Community playlists",
                    onClick = { openBrowseSectionOrCached("community", "Community playlists", "FEmusic_community") },
                )

                TrackItemCarousel(
                    items = uiState.communityPlaylist,
                    onItemClick = { cpi ->
                        handleItemClick(
                            cpi,
                            onNavigateToAlbum,
                            onNavigateToArtist,
                            onNavigateToPlaylist,
                            onNavigateToPodcast,
                            playerConnection,
                            scope,
                            onNavigateToBrowse,
                        )
                    },
                    onShowMenu = onShowMenu,
                )
            }
        }
    }

    uiState.sections.forEachIndexed { index, section ->
        if (index == tiledSectionIndex) return@forEachIndexed
        if (section.items.isNotEmpty()) {
            item(key = "section_${index}") {
                Column(modifier = Modifier.padding(start = 16.dp, top = 23.dp, end = 16.dp)) {
                    HomeTrackSection(
                        title = section.title,
                        items = section.items,
                        onTitleClick = { openHomeSection(section, index, onNavigateToBrowse, onNavigateToHomeSection) },
                        onItemClick = ::onHomeItemClick,
                        onShowMenu = onShowMenu,
                    )
                }
            }
        }
    }

    if (uiState.isLoadingMore) {
        item(key = "loading_more") {
            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        }
    }
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun HomeSpeedDialItemMenu(
    item: YTItem,
    pinnedIds: List<String>,
    onDismiss: () -> Unit,
    onPin: () -> Unit,
    onUnpin: () -> Unit,
    onMoveEarlier: () -> Unit,
    onMoveLater: () -> Unit,
) {
    val pinnedIndex = pinnedIds.indexOf(item.id)
    AdaptiveModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            Text(
                text = item.title,
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            if (pinnedIndex == -1) {
                ListItem(
                    headlineContent = { Text("Pin to Speed Dial") },
                    leadingContent = { Icon(MetrolistIcons.Filled.PushPin, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onPin()
                        onDismiss()
                    },
                )
            } else {
                ListItem(
                    headlineContent = { Text("Unpin from Speed Dial") },
                    leadingContent = { Icon(MetrolistIcons.Filled.PushPin, contentDescription = null) },
                    modifier = Modifier.clickable {
                        onUnpin()
                        onDismiss()
                    },
                )
                ListItem(
                    headlineContent = { Text("Move earlier") },
                    leadingContent = { Icon(MetrolistIcons.Default.ChevronLeft, contentDescription = null) },
                    modifier = Modifier.clickable(enabled = pinnedIndex > 0) {
                        onMoveEarlier()
                        onDismiss()
                    },
                )
                ListItem(
                    headlineContent = { Text("Move later") },
                    leadingContent = { Icon(MetrolistIcons.Default.ChevronRight, contentDescription = null) },
                    modifier = Modifier.clickable(enabled = pinnedIndex < pinnedIds.lastIndex) {
                        onMoveLater()
                        onDismiss()
                    },
                )
            }
            Box(Modifier.padding(bottom = 16.dp))
        }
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
                text = "Shuffle",
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
            ListItem(
                headlineContent = { Text(if (isPinned) "Unpin from Speed Dial" else "Pin to Speed Dial") },
                leadingContent = { Icon(MetrolistIcons.Filled.PushPin, contentDescription = null) },
                modifier = Modifier.clickable {
                    onSetPinned(!isPinned)
                    onDismiss()
                },
            )
        }
    }
}

private fun openHomeSection(
    section: HomeSection,
    index: Int,
    onNavigateToBrowse: (String, String?, String) -> Unit,
    onNavigateToHomeSection: (String, String) -> Unit,
) {
    val browseId = section.browseId
    if (browseId != null) {
        onNavigateToBrowse(browseId, section.params, section.title)
    } else {
        onNavigateToHomeSection("section:$index", section.title)
    }
}

@Composable
private fun HomeTrackSection(
    title: String,
    items: List<YTItem>,
    onTitleClick: () -> Unit,
    onItemClick: (YTItem) -> Unit,
    onShowMenu: ((SongItem) -> Unit)? = null,
    firstItemFocusRequester: FocusRequester? = null,
    useGrid: Boolean = false,
) {
    SectionTitle(
        title = title,
        onClick = onTitleClick,
    )
    if (useGrid) {
        TiledTrackGrid(
            items = items,
            onItemClick = onItemClick,
            onShowMenu = onShowMenu,
            firstItemFocusRequester = firstItemFocusRequester,
        )
    } else {
        TrackItemCarousel(
            items = items,
            onItemClick = onItemClick,
            onShowMenu = onShowMenu,
        )
    }
}
