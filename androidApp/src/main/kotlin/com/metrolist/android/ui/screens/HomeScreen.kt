/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.InsertChart
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.android.viewmodels.HomeViewModel
import com.metrolist.shared.auth.AuthManager
import com.metrolist.android.LocalMiniPlayerBottomInset
import com.metrolist.android.constants.NavigationBarHeight
import com.metrolist.android.playback.LocalPlayerConnection
import com.metrolist.android.playback.PlayerConnection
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
import com.metrolist.android.ui.components.TrackItemCarousel
import com.metrolist.android.ui.components.handleItemClick
import com.metrolist.android.ui.utils.playQueue
import com.metrolist.android.ui.utils.playSong
import com.metrolist.shared.model.PlaylistItem
import kotlinx.coroutines.CoroutineScope
import org.koin.androidx.compose.koinViewModel
import java.util.Calendar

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
    onNavigateToAccount: () -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    onNavigateToHistory: () -> Unit = {},
    onNavigateToStatistics: () -> Unit = {},
    onNavigateToListentogether: () -> Unit = {},
    viewModel: HomeViewModel = koinViewModel<HomeViewModel>()
) {
    val authManager = AuthManager()
    val accountName = authManager.accountName
    val accountThumbnail = authManager.accountThumbnail
    val uiState by viewModel.uiState.collectAsState()
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()

    val listState = rememberLazyListState()
    val quickPicksGridState = rememberLazyGridState()
    val forgottenFavoritesGridState = rememberLazyGridState()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val isLoggedIn = AuthManager().isLoggedIn
    var isRefreshing by remember { mutableStateOf(false) }

    val greeting =
        remember {
            if (Settings.shared.showHomeGreeting) {
                val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
                when (hour) {
                    in 5..11 -> "Good morning"
                    in 12..17 -> "Good afternoon"
                    else -> "Good evening"
                }
            } else {
                "Home"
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = greeting,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                        )

                        if (accountName.isNotEmpty() && Settings.shared.showHomeGreeting) {
                            Text(
                                text = accountName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    // History button
                    IconButton(onClick = onNavigateToHistory) {
                        Icon(
                            Icons.Outlined.History,
                            contentDescription = "History",
                        )
                    }

                    // Statistics button
                    IconButton(onClick = onNavigateToStatistics) {
                        Icon(
                            Icons.Outlined.InsertChart,
                            contentDescription = "Statistics",
                        )
                    }

                    // Listen Together button
                    IconButton(onClick = onNavigateToListentogether) {
                        Icon(
                            Icons.Outlined.Group,
                            contentDescription = "Listen Together",
                        )
                    }

                    // Profile button
                    IconButton(onClick = { onNavigateToAccount() }) {
                        Box(
                            modifier =
                                Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (accountName.isNotEmpty()) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (accountName.isNotEmpty() && accountThumbnail.isNotEmpty()) {
                                 AsyncImage(
                                     url = accountThumbnail,
                                     contentDescription = "Profile",
                                     modifier = Modifier.fillMaxSize(),
                                 )
                            } else {
                                Icon(
                                    Icons.Outlined.Person,
                                    contentDescription = "Profile",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surface,
                    ),
            )
        },
    ) { padding ->
        val miniPlayerInset = LocalMiniPlayerBottomInset.current
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                isRefreshing = true
                viewModel.refresh { isRefreshing = false }
            },
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(top = padding.calculateTopPadding()),
        ) {
            LazyColumn(
                state = listState,
                contentPadding =
                    PaddingValues(
                        bottom = padding.calculateBottomPadding() + NavigationBarHeight + miniPlayerInset,
                    ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier =
                    Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
            ) {
                when {
                    uiState.isLoading -> {
                        item {
                            Column(
                                modifier =
                                    Modifier
                                        .fillParentMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                ContainedLoadingIndicator()
                            }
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
                            Column(modifier = Modifier.height(56.dp)) {
                                ChipsRow(
                                    chips = uiState.chips,
                                    currentValue = selectedChip,
                                    onValueUpdate = { chip -> viewModel.toggleChip(chip) },
                                )
                            }
                        }

                        renderHomeContent(
                            uiState = uiState,
                            onNavigateToAlbum = onNavigateToAlbum,
                            onNavigateToArtist = onNavigateToArtist,
                            onNavigateToPlaylist = onNavigateToPlaylist,
                            onNavigateToPodcast = onNavigateToPodcast,
                            quickPicksGridState = quickPicksGridState,
                            forgottenFavoritesGridState = forgottenFavoritesGridState,
                            playerConnection = playerConnection,
                            scope = scope,
                            isLoggedIn = isLoggedIn,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
private fun LazyListScope.renderHomeContent(
    uiState: HomeViewModel.HomeUiState,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToPlaylist: (String) -> Unit,
    onNavigateToPodcast: (String) -> Unit,
    quickPicksGridState: LazyGridState,
    forgottenFavoritesGridState: LazyGridState,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope,
    isLoggedIn: Boolean,
) {
    fun playAll(
        items: List<com.metrolist.shared.model.YTItem>,
        title: String,
    ) {
        val songs = items.filterIsInstance<com.metrolist.shared.model.SongItem>()
        if (songs.isNotEmpty()) {
            playQueue(songs, 0, playerConnection, queueTitle = title)
        }
    }

    item(key = "speed_dial") {
        Column(modifier = Modifier.padding(horizontal = 12.dp)) {
            SectionTitle(title = "Speed dial")

            SpeedDialGrid(
                items = uiState.speedDialItems,
                playerConnection = playerConnection,
                scope = scope,
                onNavigateToAlbum = onNavigateToAlbum,
                onNavigateToArtist = onNavigateToArtist,
                onNavigateToPlaylist = onNavigateToPlaylist,
                onNavigateToPodcast = onNavigateToPodcast,
            )
        }
    }

    if (uiState.quickPicks.isNotEmpty()) {
        item(key = "quick_picks") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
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

    if (uiState.keepListening.isNotEmpty()) {
        item(key = "keep_listening") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionTitle(
                    title = "Keep listening",
                    onClick = { playAll(uiState.keepListening, "Keep listening") },
                )

                KeepListeningGrid(
                    items = uiState.keepListening.take(6),
                    onItemClick = { item: com.metrolist.shared.model.YTItem ->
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
                )
            }
        }
    }

    if (uiState.userPlaylists.isNotEmpty() && isLoggedIn) {
        item(key = "user_playlists") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionTitle(title = "Your YouTube library")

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
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionTitle(
                    title = "New releases",
                    onClick = { onNavigateToAlbum(uiState.newReleases.first().id) },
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
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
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
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionTitle(title = "Podcasts for you")

                SquareImageCarousel(
                    items = uiState.podcasts,
                    onItemClick = { item -> onNavigateToPodcast(item.id) },
                )
            }
        }
    }

    if (uiState.recapPlaylists.isNotEmpty()) {
        item(key = "recap") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionTitle(title = "Recap")

                SquareImageCarousel(
                    items = uiState.recapPlaylists,
                    onItemClick = { item -> onNavigateToPlaylist(item.id) },
                )
            }
        }
    }

    if (uiState.moodsAndGenres.isNotEmpty()) {
        item(key = "moods_and_genres") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionTitle(title = "Mood and genres")

                MoodAndGenresCarousel(
                    genres = uiState.moodsAndGenres,
                    onGenreClick = { genre ->
                        handleItemClick(
                            PlaylistItem(
                                id = genre.id,
                                thumbnail = genre.thumbnail,
                                title = genre.name,
                            ),
                            onNavigateToAlbum,
                            onNavigateToArtist,
                            onNavigateToPlaylist,
                            onNavigateToPodcast,
                            playerConnection,
                            scope,
                        )
                    },
                )
            }
        }
    }

    uiState.similarRecommendations.forEachIndexed { index, (artist, items) ->
        item(key = "similar_${index}_title") {
            SimilarToSection(
                artist = artist,
                onNavigateToArtist = onNavigateToArtist,
            )
        }
        item(key = "similar_${index}_items") {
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
                    )
                },
            )
        }
    }

    if (uiState.trending.isNotEmpty()) {
        item(key = "trending") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionTitle(
                    title = "Pop tube of the moment",
                    onClick = { playAll(uiState.trending, "Pop tube of the moment") },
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
                        )
                    },
                )
            }
        }
    }

    if (uiState.communityPlaylist.isNotEmpty()) {
        item(key = "community_playlists") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionTitle(
                    title = "From the community",
                    onClick = { playAll(uiState.communityPlaylist, "From the community") },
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
                        )
                    },
                )
            }
        }
    }

    uiState.sections.forEachIndexed { index, section ->
        item(key = "section_${index}_title") {
            Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                SectionTitle(
                    title = section.title,
                    label = section.subtitle,
                    onClick = { playAll(section.items, section.title) },
                )
            }
        }
        item(key = "section_${index}_items") {
            TrackItemCarousel(
                items = section.items,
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
            )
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
                ContainedLoadingIndicator()
            }
        }
    }
}
