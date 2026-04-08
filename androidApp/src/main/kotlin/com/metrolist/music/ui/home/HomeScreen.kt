/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.metrolist.music.playback.LocalPlayerConnection
import com.metrolist.music.playback.PlayerConnection
import com.metrolist.music.ui.components.ChipsRow
import com.metrolist.music.ui.components.CommunityPlaylistCard
import com.metrolist.music.ui.components.DailyDiscoverCarousel
import com.metrolist.music.ui.components.ForgottenFavoritesHorizontalGrid
import com.metrolist.music.ui.components.QuickPicksHorizontalGrid
import com.metrolist.music.ui.components.SectionTitle
import com.metrolist.music.ui.components.SpeedDialGrid
import com.metrolist.music.ui.components.YtGridItem
import com.metrolist.music.ui.components.handleItemClick
import com.metrolist.music.ui.utils.playQueue
import com.metrolist.music.ui.utils.playSong
import com.metrolist.music.viewmodels.CommunityPlaylistItem
import com.metrolist.music.viewmodels.DailyDiscoverItem
import com.metrolist.music.viewmodels.HomeViewModel
import com.metrolist.music.viewmodels.SimilarRecommendation
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.HomePageData
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import kotlinx.coroutines.CoroutineScope
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun HomeScreen(
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToAccount: () -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    accountName: String? = null,
    accountThumbnail: String? = null,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val quickPicks by viewModel.quickPicks.collectAsState()
    val dailyDiscover by viewModel.dailyDiscover.collectAsState()
    val forgottenFavorites by viewModel.forgottenFavorites.collectAsState()
    val keepListening by viewModel.keepListening.collectAsState()
    val similarRecommendations by viewModel.similarRecommendations.collectAsState()
    val accountPlaylists by viewModel.accountPlaylists.collectAsState()
    val communityPlaylists by viewModel.communityPlaylists.collectAsState()
    val homePageData by viewModel.homePageData.collectAsState()
    val moodAndGenres by viewModel.moodAndGenres.collectAsState()
    val allSpeedDialItems by viewModel.allSpeedDialItems.collectAsState()
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()

    val listState = rememberLazyListState()
    val quickPicksGridState = rememberLazyGridState()
    val forgottenFavoritesGridState = rememberLazyGridState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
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

    LaunchedEffect(quickPicks) { quickPicksGridState.scrollToItem(0) }
    LaunchedEffect(forgottenFavorites) { forgottenFavoritesGridState.scrollToItem(0) }

    Scaffold(
        topBar = {
            TopAppBar(
                windowInsets = TopAppBarDefaults.windowInsets.add(
                    WindowInsets(
                        top = 8.dp,
                        bottom = 8.dp
                    )
                ),
                title = {
                    Column {
                        Text(
                            text = greeting,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                        )

                        if (!accountName.isNullOrEmpty()) {
                            Text(
                                text = accountName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { }) {
                        Icon(
                            Icons.Outlined.Notifications,
                            contentDescription = "Notifications",
                        )
                    }

                    IconButton(onClick = { onNavigateToAccount() }) {
                        Box(
                            modifier =
                                Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (!accountName.isNullOrEmpty()) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                    ),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (!accountName.isNullOrEmpty() && !accountThumbnail.isNullOrEmpty()) {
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
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    ),
            )
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                isRefreshing = true
                viewModel.refreshContent { isRefreshing = false }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    bottom = padding.calculateBottomPadding()
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
            ) {
                when {
                    uiState.isLoading -> {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillParentMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularWavyProgressIndicator()
                            }
                        }
                    }

                    /* TODO: implement recap playlists and also new releases (it's already in the view model) */
                    !uiState.isLoading -> {
                        renderHomeSections(
                            uiState = uiState,
                            homePageData = homePageData,
                            selectedChip = selectedChip,
                            viewModel = viewModel,
                            speedDialItems = allSpeedDialItems,
                            quickPicks = quickPicks,
                            communityPlaylists = communityPlaylists,
                            dailyDiscover = dailyDiscover,
                            keepListening = keepListening,
                            accountPlaylists = accountPlaylists,
                            forgottenFavorites = forgottenFavorites,
                            similarRecommendations = similarRecommendations,
                            homePageSections = homePageData?.sections ?: emptyList(),
                            moodAndGenres = moodAndGenres,
                            onNavigateToAlbum = onNavigateToAlbum,
                            onNavigateToArtist = onNavigateToArtist,
                            onNavigateToPlaylist = onNavigateToPlaylist,
                            onNavigateToPodcast = onNavigateToPodcast,
                            quickPicksGridState = quickPicksGridState,
                            forgottenFavoritesGridState = forgottenFavoritesGridState,
                            playerConnection = playerConnection,
                            scope = scope,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun androidx.compose.foundation.lazy.LazyListScope.renderHomeSections(
    uiState: HomeViewModel.HomeUiState,
    homePageData: HomePageData?,
    selectedChip: Chip?,
    viewModel: HomeViewModel,
    speedDialItems: List<YTItem>,
    quickPicks: List<SongItem>?,
    communityPlaylists: List<CommunityPlaylistItem>?,
    dailyDiscover: List<DailyDiscoverItem>?,
    keepListening: List<YTItem>?,
    accountPlaylists: List<PlaylistItem>?,
    forgottenFavorites: List<SongItem>?,
    similarRecommendations: List<SimilarRecommendation>?,
    homePageSections: List<HomeSection>,
    moodAndGenres: List<YTItem>?,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToPlaylist: (String) -> Unit,
    onNavigateToPodcast: (String) -> Unit,
    quickPicksGridState: LazyGridState,
    forgottenFavoritesGridState: LazyGridState,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope,
) {
    if (uiState.filters.isNotEmpty()) {
        item {
            ChipsRow(
                chips = homePageData?.chips ?: emptyList(),
                currentValue = selectedChip,
                onValueUpdate = { chip -> viewModel.selectChip(chip) },
            )
        }
    }

    if (speedDialItems.isNotEmpty()) {
        item { SectionTitle(title = "Speed dial") }

        item {
            SpeedDialGrid(
                items = speedDialItems,
                playerConnection = playerConnection,
                scope = scope,
                onNavigateToAlbum = onNavigateToAlbum,
                onNavigateToArtist = onNavigateToArtist,
                onNavigateToPlaylist = onNavigateToPlaylist,
                onNavigateToPodcast = onNavigateToPodcast,
            )
        }
    }

    quickPicks?.takeIf { it.isNotEmpty() }?.let { qp ->
        item {
            SectionTitle(
                title = "Quick picks",
                onPlayAllClick = { playQueue(qp, 0, playerConnection) },
            )
        }

        item {
            QuickPicksHorizontalGrid(
                songs = qp,
                gridState = quickPicksGridState,
                onPlaySong = { song ->
                    playSong(song, playerConnection, scope)
                },
            )
        }
    }

    communityPlaylists?.takeIf { it.isNotEmpty() }?.let { cp ->
        item { SectionTitle(title = "From the community") }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                itemsIndexed(cp) { _, cpi ->
                    CommunityPlaylistCard(
                        item = cpi,
                        onClick = { onNavigateToPlaylist(cpi.playlist.id) },
                    )
                }
            }
        }
    }


    keepListening?.takeIf { it.isNotEmpty() }?.let { kl ->
        item { SectionTitle(title = "Keep listening") }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(kl) { _, item ->
                    YtGridItem(
                        item = item,
                        onClick = {
                            handleItemClick(
                                item,
                                onNavigateToAlbum,
                                onNavigateToArtist,
                                onNavigateToPlaylist,
                                onNavigateToPodcast,
                                playerConnection,
                                scope
                            )
                        },
                    )
                }
            }
        }
    }

    accountPlaylists?.takeIf { it.isNotEmpty() }?.let { ap ->
        item { SectionTitle(title = "Your YouTube Playlists", label = "Account") }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(ap.distinctBy { it.id }) { _, item ->
                    YtGridItem(
                        item = item,
                        onClick = { onNavigateToPlaylist(item.id) },
                    )
                }
            }
        }
    }

    dailyDiscover?.takeIf { it.isNotEmpty() }?.let { dd ->
        item {
            DailyDiscoverCarousel(items = dd, onPlaySong = { song ->
                playSong(song, playerConnection, scope)
            })
        }
    }

    forgottenFavorites?.takeIf { it.isNotEmpty() }?.let { ff ->
        item {
            SectionTitle(
                title = "Forgotten favorites",
                onPlayAllClick = { playQueue(ff, 0, playerConnection) },
            )
        }
        item {
            ForgottenFavoritesHorizontalGrid(
                songs = ff,
                gridState = forgottenFavoritesGridState,
                onPlaySong = { song ->
                    playSong(song, playerConnection, scope)
                },
            )
        }
    }

    moodAndGenres?.takeIf { it.isNotEmpty() }?.let { mg ->
        item { SectionTitle(title = "Mood and genres") }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(mg) { _, item ->
                    FilterChip(
                        selected = false,
                        onClick = {
                            handleItemClick(
                                item,
                                onNavigateToAlbum,
                                onNavigateToArtist,
                                onNavigateToPlaylist,
                                onNavigateToPodcast,
                                playerConnection,
                                scope
                            )
                        },
                        label = { Text(item.title) },
                    )
                }
            }
        }
    }

    similarRecommendations?.forEach { rec ->
        item {
            SectionTitle(
                title = rec.title.title,
                label = "Similar to",
                thumbnailUrl = rec.title.thumbnail,
                isArtistEndpoint = rec.title is ArtistItem,
                onClick = {
                    when (rec.title) {
                        is AlbumItem -> {
                            onNavigateToAlbum(rec.title.id)
                        }

                        is ArtistItem -> {
                            onNavigateToArtist(rec.title.id)
                        }

                        else -> {}
                    }
                },
            )
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                itemsIndexed(rec.items) { _, item ->
                    YtGridItem(item = item, onClick = {
                        handleItemClick(
                            item,
                            onNavigateToAlbum,
                            onNavigateToArtist,
                            onNavigateToPlaylist,
                            onNavigateToPodcast,
                            playerConnection,
                            scope
                        )
                    })
                }
            }
        }
    }

    homePageSections.forEach { section ->
        // Filter out certain sections in order to prevent duplicates (e.g. there might be 2 "Quick Picks" sections)
        if (!section.title.contains("([Qq]uick\\s?picks?|made\\sfor\\syou|for\\syou)".toRegex())) {
            item { SectionTitle(title = section.title, label = section.subtitle) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(section.items) { _, item ->
                        YtGridItem(
                            item = item,
                            onClick = {
                                handleItemClick(
                                    item,
                                    onNavigateToAlbum,
                                    onNavigateToArtist,
                                    onNavigateToPlaylist,
                                    onNavigateToPodcast,
                                    playerConnection,
                                    scope
                                )
                            },
                        )
                    }
                }
            }
        }
    }
}