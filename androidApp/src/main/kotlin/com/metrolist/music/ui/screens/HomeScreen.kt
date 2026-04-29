/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.screens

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
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Notifications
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.metrolist.android.HomeViewModel
import com.metrolist.android.auth.AuthManager
import com.metrolist.music.constants.NavigationBarHeight
import com.metrolist.music.playback.LocalPlayerConnection
import com.metrolist.music.playback.PlayerConnection
import com.metrolist.music.ui.components.ChipsRow
import com.metrolist.music.ui.components.ErrorBox
import com.metrolist.music.ui.components.ForgottenFavoritesHorizontalGrid
import com.metrolist.music.ui.components.MoodAndGenresCarousel
import com.metrolist.music.ui.components.NewReleaseItem
import com.metrolist.music.ui.components.QuickPicksHorizontalGrid
import com.metrolist.music.ui.components.SectionTitle
import com.metrolist.music.ui.components.SimilarToSection
import com.metrolist.music.ui.components.SpeedDialGrid
import com.metrolist.music.ui.components.SquareImageCarousel
import com.metrolist.music.ui.components.TrackItemCarousel
import com.metrolist.music.ui.components.handleItemClick
import com.metrolist.music.ui.utils.playQueue
import com.metrolist.music.ui.utils.playSong
import com.metrolist.shared.model.PlaylistItem
import kotlinx.coroutines.CoroutineScope
import org.koin.compose.viewmodel.koinViewModel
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
    viewModel: HomeViewModel = koinViewModel(),
) {

    val authManager = AuthManager(LocalContext.current)
    val accountName by authManager.accountName.collectAsState(initial = "")
    val accountThumbnail by authManager.accountThumbnail.collectAsState(initial = "")
    val uiState by viewModel.uiState.collectAsState()
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()

    val listState = rememberLazyListState()
    val quickPicksGridState = rememberLazyGridState()
    val forgottenFavoritesGridState = rememberLazyGridState()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val isLoggedIn = AuthManager(LocalContext.current).isLoggedIn.collectAsState(false).value
    var isRefreshing by remember { mutableStateOf(false) }

    val greeting =
        remember {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            when (hour) {
                in 5..11 -> "Good morning"
                in 12..17 -> "Good afternoon"
                else -> "Good evening"
            }
        }

    val selectedChip = uiState.selectedChip

    LaunchedEffect(Unit) {
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index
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

                        if (accountName.isNotEmpty()) {
                            Text(
                                text = accountName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { /* TODO: make this work */ }) {
                        Icon(
                            Icons.Outlined.Notifications,
                            contentDescription = "Notifications",
                        )
                    }

                    IconButton(onClick = onNavigateToHistory) {
                        Icon(
                            Icons.Outlined.History,
                            contentDescription = "History",
                        )
                    }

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
                                    model = accountThumbnail,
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
                        bottom = padding.calculateBottomPadding() + NavigationBarHeight,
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
                                ErrorBox(uiState.error!!)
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
    fun playAll(items: List<com.metrolist.shared.model.YTItem>, title: String) {
        val songs = items.filterIsInstance<com.metrolist.shared.model.SongItem>()
        if (songs.isNotEmpty()) {
            playQueue(songs, 0, playerConnection, queueTitle = title)
        }
    }

    item {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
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

            uiState.quickPicks.takeIf { it.isNotEmpty() }?.let { qp ->
                SectionTitle(
                    title = "Quick picks",
                    onShuffleClick = {
                        playQueue(
                            qp.shuffled(),
                            0,
                            playerConnection,
                            queueTitle = "Quick picks"
                        )
                    },
                )

                QuickPicksHorizontalGrid(
                    songs = qp,
                    gridState = quickPicksGridState,
                    onPlaySong = { song ->
                        playSong(song, playerConnection, scope)
                    },
                )
            }

            uiState.keepListening.takeIf { it.isNotEmpty() }?.let { kl ->
                SectionTitle(
                    title = "Keep listening",
                    onClick = { playAll(kl, "Keep listening") },
                )

                SquareImageCarousel(
                    items = kl,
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

            uiState.userPlaylists.takeIf { it.isNotEmpty() && isLoggedIn }?.let { ap ->
                SectionTitle(title = "Your YouTube library")

                SquareImageCarousel(
                    items = ap.distinctBy { it.id }.map { item ->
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

            uiState.newReleases.takeIf { it.isNotEmpty() }?.let { nr ->
                SectionTitle(
                    title = "New releases",
                    onClick = { onNavigateToAlbum(nr.first().id) },
                )

                NewReleaseItem(
                    album = nr.first(),
                    onClick = { onNavigateToAlbum(nr.first().id) },
                    onPlayClick = {
                        nr.first().playlistId?.let { playlistId ->
                            onNavigateToPlaylist(playlistId)
                        } ?: onNavigateToAlbum(nr.first().id)
                    },
                )
            }

            uiState.forgottenFavorites.takeIf { it.isNotEmpty() }?.let { ff ->
                SectionTitle(
                    title = "Forgotten favorites",
                    onShuffleClick = {
                        val shuffled = ff.shuffled()
                        playQueue(
                            shuffled,
                            0,
                            playerConnection,
                            queueTitle = "Forgotten favorites"
                        )
                    },
                )

                ForgottenFavoritesHorizontalGrid(
                    songs = ff,
                    gridState = forgottenFavoritesGridState,
                    onPlaySong = { song ->
                        playSong(song, playerConnection, scope)
                    },
                )
            }

            uiState.podcasts.takeIf { it.isNotEmpty() }?.let { pc ->
                SectionTitle(title = "Podcasts for you")

                SquareImageCarousel(
                    items = pc,
                    onItemClick = { item -> onNavigateToPodcast(item.id) },
                )
            }

            uiState.recapPlaylists.takeIf { it.isNotEmpty() }?.let { rp ->
                SectionTitle(title = "Recap")

                SquareImageCarousel(
                    items = rp,
                    onItemClick = { item -> onNavigateToPlaylist(item.id) },
                )
            }

            uiState.moodsAndGenres.takeIf { it.isNotEmpty() }?.let { mg ->
                SectionTitle(title = "Mood and genres")

                MoodAndGenresCarousel(
                    genres = mg,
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

            uiState.similarRecommendations.forEach { (artist, items) ->
                SimilarToSection(
                    artist = artist,
                    onNavigateToArtist = onNavigateToArtist,
                )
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

            uiState.trending.takeIf { it.isNotEmpty() }?.let { tr ->
                SectionTitle(
                    title = "Pop tube of the moment",
                    onClick = { playAll(tr, "Pop tube of the moment") },
                )

                TrackItemCarousel(
                    items = tr,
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

            uiState.communityPlaylist.takeIf { it.isNotEmpty() }?.let { cp ->
                SectionTitle(
                    title = "From the community",
                    onClick = { playAll(cp, "From the community") },
                )

                TrackItemCarousel(
                    items = cp,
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

            uiState.sections.forEach { section ->
                SectionTitle(
                    title = section.title,
                    label = section.subtitle,
                    onClick = { playAll(section.items, section.title) },
                )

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

            if (uiState.isLoadingMore) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ContainedLoadingIndicator()
                }
            }

        }
    }
}
