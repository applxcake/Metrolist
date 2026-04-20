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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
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
import com.metrolist.music.ui.components.QuickPicksHorizontalGrid
import com.metrolist.music.ui.components.SectionTitle
import com.metrolist.music.ui.components.SpeedDialGrid
import com.metrolist.music.ui.components.YtGridItem
import com.metrolist.music.ui.components.handleItemClick
import com.metrolist.music.ui.utils.playQueue
import com.metrolist.music.ui.utils.playSong
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.PlaylistItem
import kotlinx.coroutines.CoroutineScope
import org.koin.compose.viewmodel.koinViewModel
import java.util.Calendar

@OptIn(
    ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class,
    ExperimentalMaterial3ExpressiveApi::class
)
@Composable
fun HomeScreen(
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToAccount: () -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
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
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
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

    LaunchedEffect(uiState.quickPicks) { quickPicksGridState.scrollToItem(0) }
    LaunchedEffect(uiState.forgottenFavorites) { forgottenFavoritesGridState.scrollToItem(0) }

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
            modifier = Modifier
                .fillMaxSize()
                .padding(top = padding.calculateTopPadding()),
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    bottom = padding.calculateBottomPadding() + NavigationBarHeight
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
                    !uiState.isLoading && uiState.error.isNullOrBlank() -> {
                        renderHomeSections(
                            uiState = uiState,
                            selectedChip = selectedChip,
                            viewModel = viewModel,
                            onNavigateToAlbum = onNavigateToAlbum,
                            onNavigateToArtist = onNavigateToArtist,
                            onNavigateToPlaylist = onNavigateToPlaylist,
                            onNavigateToPodcast = onNavigateToPodcast,
                            quickPicksGridState = quickPicksGridState,
                            forgottenFavoritesGridState = forgottenFavoritesGridState,
                            playerConnection = playerConnection,
                            scope = scope,
                            isLoggedIn = isLoggedIn
                        )
                    }

                    !uiState.error.isNullOrBlank() -> {
                        item {
                            Column(
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Text("An error occurred :(")
                                ErrorBox(uiState.error!!)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
private fun LazyListScope.renderHomeSections(
    uiState: HomeViewModel.HomeUiState,
    selectedChip: Chip?,
    viewModel: HomeViewModel,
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
    /* TODO: implement podcasts maybe? */

    item {
        ChipsRow(
            chips = uiState.chips,
            currentValue = selectedChip,
            onValueUpdate = { chip -> viewModel.toggleChip(chip) },
        )
    }

    if (uiState.quickPicks.isNotEmpty()) {
        item { SectionTitle(title = "Speed dial") }

        item {
            SpeedDialGrid(
                items = uiState.quickPicks,
                playerConnection = playerConnection,
                scope = scope,
                onNavigateToAlbum = onNavigateToAlbum,
                onNavigateToArtist = onNavigateToArtist,
                onNavigateToPlaylist = onNavigateToPlaylist,
                onNavigateToPodcast = onNavigateToPodcast,
            )
        }
    }

    uiState.keepListening.takeIf { it.isNotEmpty() }?.let { kl ->
        item { SectionTitle(title = "Keep listening") }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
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

    uiState.quickPicks.takeIf { it.isNotEmpty() }?.let { qp ->
        item {
            SectionTitle(
                title = "Quick picks",
                onPlayAllClick = { playQueue(qp, 0, playerConnection, queueTitle = "Quick picks") },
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

    /* TODO: make this a carousel */
    uiState.userPlaylists.takeIf { it.isNotEmpty() && isLoggedIn }?.let { ap ->
        item { SectionTitle(title = "Your YouTube library") }

        // Prevent duplicate "Liked Music" playlists
        val playlist = ap.filter { it.name !== "Liked Music" && !it.thumbnailUrl.isNullOrBlank() }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(playlist.distinctBy { it.id }) { _, item ->
                    YtGridItem(
                        item = PlaylistItem(
                            title = item.name,
                            thumbnail = item.thumbnailUrl,
                            id = item.id,
                            author = item.author,
                            songCount = item.songCount.toString()
                        ),
                        onClick = { onNavigateToPlaylist(item.id) },
                    )
                }
            }
        }
    }

    /* TODO: add a new releases section as shown on the figma riight here */

    uiState.forgottenFavorites.takeIf { it.isNotEmpty() }?.let { ff ->
        item {
            SectionTitle(
                title = "Forgotten favorites",
                onPlayAllClick = { playQueue(ff, 0, playerConnection, queueTitle = "Forgotten favorites") },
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

    /* TODO: add support for "Music channels you may like" aswell as on the view model */

    uiState.moodsAndGenres.takeIf { it.isNotEmpty() }?.let { mg ->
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
                                PlaylistItem(
                                    id = item.id,
                                    thumbnail = item.thumbnail,
                                    title = item.name
                                ),
                                onNavigateToAlbum,
                                onNavigateToArtist,
                                onNavigateToPlaylist,
                                onNavigateToPodcast,
                                playerConnection,
                                scope
                            )
                        },
                        label = { Text(item.name) },
                    )
                }
            }
        }
    }

    uiState.similarRecommendations.forEach { (artist, song) ->
        item {
            SectionTitle(
                title = artist.title,
                label = "Similar to",
                thumbnailUrl = artist.thumbnail,
                isArtistEndpoint = true,
                onClick = {
                    onNavigateToArtist(artist.id)
                },
            )
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(song) { _, item ->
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

    uiState.communityPlaylist.takeIf { it.isNotEmpty() }?.let { cp ->
        item { SectionTitle(title = "From the community") }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                itemsIndexed(cp) { _, cpi ->
                    YtGridItem(item = cpi, onClick = {
                        handleItemClick(
                            cpi,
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

    uiState.sections.forEach { section ->
        item { SectionTitle(title = section.title, label = section.subtitle) }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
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