/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.metrolist.music.R
import com.metrolist.music.playback.LocalPlayerConnection
import com.metrolist.music.playback.PlayerConnection
import com.metrolist.music.ui.utils.playQueue
import com.metrolist.music.ui.utils.playSong
import com.metrolist.music.viewmodels.CommunityPlaylistItem
import com.metrolist.music.viewmodels.DailyDiscoverItem
import com.metrolist.music.viewmodels.HomeViewModel
import com.metrolist.music.viewmodels.SimilarRecommendation
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import kotlinx.coroutines.CoroutineScope
import java.util.Calendar

private val ListItemHeight = 64.dp
private val ThumbnailCornerRadius = 8.dp

private fun handleItemClick(
    item: YTItem,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToPlaylist: (String) -> Unit,
    onNavigateToPodcast: (String) -> Unit,
) {
    when (item) {
        is AlbumItem -> {
            onNavigateToAlbum(item.id)
        }

        is ArtistItem -> {
            onNavigateToArtist(item.id)
        }

        is PlaylistItem -> {
            onNavigateToPlaylist(item.id)
        }

        is PodcastItem -> {
            onNavigateToPodcast(item.id)
        }

        is EpisodeItem -> {
            onNavigateToPodcast(item.id)
        }

        else -> {}
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToLibrary: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onNavigateToAccount: () -> Unit = {},
    onNavigateToIntegrations: () -> Unit = {},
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
    val savedPodcastShows by viewModel.savedPodcastShows.collectAsState()
    val episodesForLater by viewModel.episodesForLater.collectAsState()
    val allSpeedDialItems by viewModel.allSpeedDialItems.collectAsState()
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()

    val listState = rememberLazyListState()
    val quickPicksGridState = rememberLazyGridState()
    val forgottenFavoritesGridState = rememberLazyGridState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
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

    /* TODO: figure out how to keep the topappbar when scrolling while also changing the background of both the appbar and the system status bar */
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = greeting,
                            style = MaterialTheme.typography.headlineMedium,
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
                        scrolledContainerColor = MaterialTheme.colorScheme.surface,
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
            modifier = Modifier.fillMaxSize(),
        ) {
            if (uiState.isLoading && homePageData == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) { CircularProgressIndicator() }
            } else {
                LazyColumn(
                    state = listState,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .nestedScroll(scrollBehavior.nestedScrollConnection),
                    contentPadding = padding,
                ) {
                    // Chips row
                    if (uiState.filters.isNotEmpty()) {
                        item {
                            ChipsRow(
                                chips = homePageData?.chips ?: emptyList(),
                                currentValue = selectedChip,
                                onValueUpdate = { chip -> viewModel.selectChip(chip) },
                            )
                        }
                    }

                    if (selectedChip?.title?.contains("Podcast", ignoreCase = true) == true) {
                        if (savedPodcastShows.isNotEmpty()) {
                            item { SectionTitle(title = "Your Shows") }
                            item {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    itemsIndexed(savedPodcastShows) { _, podcast ->
                                        YtGridItem(
                                            item = podcast,
                                            onClick = { onNavigateToPodcast(podcast.id) },
                                        )
                                    }
                                }
                            }
                        }
                        if (episodesForLater.isNotEmpty()) {
                            item { SectionTitle(title = "Episodes for Later") }
                            item {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    itemsIndexed(episodesForLater) { _, ep ->
                                        YtGridItem(
                                            item = ep,
                                            onClick = { onNavigateToPodcast(ep.id) },
                                        )
                                    }
                                }
                            }
                        }

                        homePageData?.sections?.forEach { section ->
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
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    } else if (selectedChip == null) {
                        renderHomeSections(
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
                    } else {
                        homePageData?.sections?.forEachIndexed { _, section ->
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
                                                )
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item { Spacer(modifier = Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun androidx.compose.foundation.lazy.LazyListScope.renderHomeSections(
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
    if (speedDialItems.isNotEmpty()) {
        item {
            SpeedDialGrid(
                items = speedDialItems,
                playerConnection = playerConnection,
                scope = scope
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

    dailyDiscover?.takeIf { it.isNotEmpty() }?.let { dd ->
        item {
            DailyDiscoverCarousel(items = dd, onPlaySong = { song ->
                playSong(song, playerConnection, scope)
            })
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
                        when (item) {
                            is AlbumItem -> {
                                onNavigateToAlbum(item.id)
                            }

                            is ArtistItem -> {
                                onNavigateToArtist(item.id)
                            }

                            is PlaylistItem -> {
                                onNavigateToPlaylist(item.id)
                            }

                            is SongItem -> {
                                playSong(item, playerConnection, scope)
                            }

                            else -> {}
                        }
                    })
                }
            }
        }
    }

    homePageSections.forEach { section ->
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
                            )
                        },
                    )
                }
            }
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
                            )
                        },
                        label = { Text(item.title) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChipsRow(
    chips: List<Chip>,
    currentValue: Chip?,
    onValueUpdate: (Chip?) -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            FilterChip(
                selected = currentValue == null,
                onClick = { onValueUpdate(null) },
                label = { Text("All") },
                leadingIcon =
                    if (currentValue == null) {
                        { Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }
                    } else {
                        null
                    },
            )
        }
        itemsIndexed(chips) { _, chip ->
            FilterChip(
                selected = currentValue == chip,
                onClick = { onValueUpdate(if (currentValue == chip) null else chip) },
                label = { Text(chip.title) },
                leadingIcon =
                    if (currentValue == chip) {
                        { Icon(Icons.Default.Check, null, Modifier.size(18.dp)) }
                    } else {
                        null
                    },
            )
        }
    }
}

@Composable
private fun SectionTitle(
    title: String,
    label: String? = null,
    thumbnailUrl: String? = null,
    isArtistEndpoint: Boolean = false,
    onClick: (() -> Unit)? = null,
    onPlayAllClick: (() -> Unit)? = null,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(enabled = onClick != null, onClick = onClick ?: {})
                .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (thumbnailUrl != null) {
            AsyncImage(
                model = thumbnailUrl,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(32.dp)
                        .clip(
                            if (isArtistEndpoint) {
                                CircleShape
                            } else {
                                RoundedCornerShape(
                                    ThumbnailCornerRadius,
                                )
                            },
                        ),
                contentScale = ContentScale.Crop,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            if (label != null) {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (onPlayAllClick != null) {
            IconButton(onClick = onPlayAllClick) {
                Icon(
                    Icons.Default.PlayArrow,
                    contentDescription = "Play all",
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SpeedDialGrid(
    items: List<YTItem>,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope
) {
    val pagerState = rememberPagerState(pageCount = { (items.size + 8) / 9 })

    Column {
        HorizontalPager(
            state = pagerState,
            contentPadding = PaddingValues(horizontal = 12.dp),
            pageSpacing = 16.dp,
        ) { page ->
            val pageStartIndex = page * 9
            val pageItems = items.drop(pageStartIndex).take(9)

            LazyHorizontalGrid(
                modifier = Modifier.height(350.dp),
                rows = GridCells.Fixed(3),
            ) {
                items(pageItems.size) { count ->
                    if (count == 8 && page == 0) {
                        Dice(
                            items, modifier =
                                Modifier
                                    .weight(1f)
                                    .width(120.dp)
                                    .padding(4.dp),
                            playerConnection = playerConnection,
                            scope = scope
                        )
                    } else {
                        SpeedDialGridItem(
                            item = pageItems[count],
                            modifier =
                                Modifier
                                    .weight(1f)
                                    .width(120.dp)
                                    .padding(4.dp),
                            playerConnection = playerConnection,
                            scope = scope
                        )
                    }
                }
            }
        }

        if (pagerState.pageCount > 1) {
            Row(
                modifier =
                    Modifier
                        .height(24.dp)
                        .fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(pagerState.pageCount) { iteration ->
                    val color =
                        if (pagerState.currentPage ==
                            iteration
                        ) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(
                                alpha = 0.5f,
                            )
                        }
                    Box(
                        modifier =
                            Modifier
                                .padding(4.dp)
                                .clip(CircleShape)
                                .background(color)
                                .size(8.dp),
                    )
                }
            }
        }

    }
}

@Composable
private fun SpeedDialGridItem(
    item: YTItem,
    modifier: Modifier = Modifier,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope
) {
    val shape =
        when (item) {
            is ArtistItem -> CircleShape
            is PodcastItem -> CircleShape
            else -> RoundedCornerShape(ThumbnailCornerRadius)
        }
    Box(
        modifier =
            modifier
                .aspectRatio(1f)
                .clip(shape)
                .clickable {
                    /* TODO: open details screen onLongClick somehow */
                    playSong(item as SongItem, playerConnection, scope)
                },
    ) {
        if (item.thumbnail != null) {
            AsyncImage(
                model = item.thumbnail,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors =
                                listOf(
                                    Color.Black.copy(alpha = 0.3f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.7f),
                                ),
                        ),
                    ),
        )

        Text(
            text = item.title,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp),
        )
    }
}

@Composable
private fun Dice(
    items: List<YTItem>,
    modifier: Modifier = Modifier,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(ThumbnailCornerRadius))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .clickable {
                playSong(items.random() as SongItem, playerConnection, scope)
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.dice),
            modifier = Modifier.size(128.dp),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
}

@Composable
private fun QuickPicksHorizontalGrid(
    songs: List<SongItem>,
    gridState: LazyGridState,
    onPlaySong: (SongItem) -> Unit,
) {
    val rows = 4

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(ListItemHeight * rows),
    ) {
        LazyHorizontalGrid(
            state = gridState,
            rows = GridCells.Fixed(rows),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val distinctSongs = songs.distinctBy { it.id }
            items(
                count = distinctSongs.size,
                key = { distinctSongs[it].id },
            ) { index ->
                QuickPickSongItem(
                    song = distinctSongs[index],
                    onPlaySong = onPlaySong,
                )
            }
        }
    }
}

@Composable
private fun QuickPickSongItem(
    song: SongItem,
    onPlaySong: (SongItem) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .width(280.dp)
                .height(ListItemHeight)
                .clip(RoundedCornerShape(8.dp))
                .clickable { onPlaySong(song) }
                .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f))
                .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (song.thumbnail != null) {
            AsyncImage(
                model = song.thumbnail,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                contentScale = ContentScale.Crop,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = song.artists.joinToString { it.name },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ForgottenFavoritesHorizontalGrid(
    songs: List<SongItem>,
    gridState: LazyGridState,
    onPlaySong: (SongItem) -> Unit,
) {
    val rows = minOf(4, songs.size)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(ListItemHeight * rows),
    ) {
        LazyHorizontalGrid(
            state = gridState,
            rows = GridCells.Fixed(rows),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val distinctSongs = songs.distinctBy { it.id }
            items(
                count = distinctSongs.size,
                key = { distinctSongs[it].id },
            ) { index ->
                QuickPickSongItem(
                    song = distinctSongs[index],
                    onPlaySong = onPlaySong,
                )
            }
        }
    }
}

@Composable
private fun DailyDiscoverCarousel(
    items: List<DailyDiscoverItem>,
    onPlaySong: (SongItem) -> Unit,
) {
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(340.dp)
                .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column {
            items.forEach { item ->
                DailyDiscoverCard(
                    dailyDiscover = item,
                    modifier = Modifier.padding(vertical = 4.dp),
                    onPlaySong = onPlaySong,
                )
            }
        }
    }
}

@Composable
private fun DailyDiscoverCard(
    dailyDiscover: DailyDiscoverItem,
    modifier: Modifier = Modifier,
    onPlaySong: (SongItem) -> Unit,
) {
    Surface(
        modifier =
            modifier
                .fillMaxWidth()
                .height(150.dp)
                .clip(RoundedCornerShape(16.dp))
                .clickable { onPlaySong(dailyDiscover.seed) },
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (dailyDiscover.seed.thumbnail != null) {
                AsyncImage(
                    model = dailyDiscover.seed.thumbnail,
                    contentDescription = null,
                    modifier =
                        Modifier
                            .size(80.dp)
                            .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                    contentScale = ContentScale.Crop,
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dailyDiscover.seed.title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = "Because you liked this",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (dailyDiscover.recommendation.thumbnail != null) {
                    AsyncImage(
                        model = dailyDiscover.recommendation.thumbnail,
                        contentDescription = null,
                        modifier =
                            Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                        contentScale = ContentScale.Crop,
                    )
                }

                Text(
                    text = dailyDiscover.recommendation.title,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CommunityPlaylistCard(
    item: CommunityPlaylistItem,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        modifier =
            Modifier
                .width(200.dp)
                .height(240.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            if (item.playlist.thumbnail != null) {
                AsyncImage(
                    model = item.playlist.thumbnail,
                    contentDescription = null,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    contentScale = ContentScale.Crop,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = item.playlist.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text = item.playlist.author ?: "Community Playlist",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun YtGridItem(
    item: YTItem,
    onClick: () -> Unit,
) {
    val shape =
        when (item) {
            is ArtistItem -> CircleShape
            is PodcastItem -> CircleShape
            else -> RoundedCornerShape(ThumbnailCornerRadius)
        }
    Column(
        modifier =
            Modifier
                .width(140.dp)
                .clickable(onClick = onClick),
    ) {
        if (item.thumbnail != null) {
            AsyncImage(
                model = item.thumbnail,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(140.dp)
                        .clip(shape),
                contentScale = ContentScale.Crop,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = item.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        val subtitle =
            when (item) {
                is SongItem -> item.artists.joinToString { it.name }
                is AlbumItem -> "Album"
                is ArtistItem -> "Artist"
                is PlaylistItem -> item.author ?: "Playlist"
                is PodcastItem -> "Podcast"
                is EpisodeItem -> "Episode"
            }

        if (subtitle.isNotEmpty()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
