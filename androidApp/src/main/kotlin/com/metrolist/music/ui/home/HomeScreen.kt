/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.metrolist.android.HomeViewModel
import com.metrolist.music.ui.home.sections.KeepListeningSection
import com.metrolist.music.ui.home.sections.MoodAndGenresSection
import com.metrolist.music.ui.home.sections.NewReleasesSection
import com.metrolist.music.ui.home.sections.PodcastsSection
import com.metrolist.music.ui.home.sections.QuickPicksSection
import com.metrolist.music.ui.home.sections.RecapSection
import com.metrolist.music.ui.home.sections.SimilarToSection
import com.metrolist.music.ui.home.sections.TrendingSection
import com.metrolist.music.ui.home.sections.UserPlaylist
import com.metrolist.music.ui.home.sections.YourLibrarySection
import com.metrolist.shared.model.Chip
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HomeScreen(
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToLibrary: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsState()
    val listState = rememberLazyListState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var showProfileDialog by remember { mutableStateOf(false) }

    // Greeting based on time of day
    val greeting =
        remember {
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            when (hour) {
                in 5..11 -> "Good morning"
                in 12..17 -> "Good afternoon"
                else -> "Good evening"
            }
        }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text =
                            buildAnnotatedString {
                                append(greeting)
                                uiState.accountName?.let { name ->
                                    append(", ")
                                    withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                        append(name)
                                    }
                                }
                            },
                        style = MaterialTheme.typography.headlineMedium,
                    )
                },
                actions = {
                    IconButton(onClick = { /* Notifications */ }) {
                        Icon(Icons.Outlined.Notifications, contentDescription = "Notifications")
                    }
                    IconButton(onClick = { showProfileDialog = true }) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(
                                    if (uiState.accountName != null) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (uiState.accountName != null && !uiState.accountThumbnail.isNullOrEmpty()) {
                                AsyncImage(
                                    model = uiState.accountThumbnail,
                                    contentDescription = "Profile",
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(CircleShape)
                                )
                            } else {
                                Icon(
                                    Icons.Outlined.Person,
                                    contentDescription = "Profile",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
                colors =
                    TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
            )
        },
    ) { padding ->
        if (uiState.isLoading && uiState.sections.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = padding,
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                // Filter chips
                if (uiState.chips.isNotEmpty()) {
                    item {
                        FilterChipsRow(
                            chips = uiState.chips,
                            selectedChip = uiState.selectedChip,
                            onChipSelected = { viewModel.toggleChip(it) },
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }

                // Error message
                uiState.error?.let { error ->
                    item {
                        ErrorCard(
                            error = error,
                            onRetry = { viewModel.refresh() },
                        )
                    }
                }

                // Keep Listening section (recently played from database)
                if (uiState.recentlyPlayed.isNotEmpty()) {
                    item {
                        KeepListeningSection(
                            songs = uiState.recentlyPlayed,
                            onPlay = { song ->
                                // TODO: Play song via playerConnection
                            },
                        )
                    }
                }

                // Trending section
                if (uiState.trending.isNotEmpty()) {
                    item {
                        TrendingSection(
                            songs = uiState.trending,
                            onPlay = { song ->
                                // TODO: Play song via playerConnection
                            },
                        )
                    }
                }

                // Quick Picks section
                if (uiState.quickPicks.isNotEmpty()) {
                    item {
                        QuickPicksSection(
                            songs = uiState.quickPicks,
                            onPlay = { song ->
                                // TODO: Play song via playerConnection
                            },
                            onShuffle = {
                                val shuffled = uiState.quickPicks.shuffled()
                                if (shuffled.isNotEmpty()) {
                                    // TODO: Play shuffled queue via playerConnection
                                }
                            },
                        )
                    }
                }

                // Your Library section
                if (uiState.userPlaylists.isNotEmpty()) {
                    item {
                        YourLibrarySection(
                            playlists = uiState.userPlaylists,
                            onNavigate = { route ->
                                when (route) {
                                    "library" -> onNavigateToLibrary()
                                    "liked", "LM" -> onNavigateToPlaylist("LM")
                                    else -> onNavigateToPlaylist(route)
                                }
                            },
                        )
                    }
                }

                // New Releases section
                if (uiState.newReleases.isNotEmpty()) {
                    item {
                        NewReleasesSection(
                            albums = uiState.newReleases,
                            onPlayAlbum = { album ->
                                onNavigateToAlbum(album.id)
                            },
                        )
                    }
                }

                // Recap section
                if (uiState.recapPlaylists.isNotEmpty()) {
                    item {
                        RecapSection(
                            playlists = uiState.recapPlaylists,
                        )
                    }
                }

                // Podcasts section
                if (uiState.podcasts.isNotEmpty()) {
                    item {
                        PodcastsSection(
                            podcasts = uiState.podcasts,
                            onPodcastClick = { podcast ->
                                // TODO: Navigate to podcast
                            },
                        )
                    }
                }

                // Mood and Genres section
                if (uiState.moodsAndGenres.isNotEmpty()) {
                    item {
                        MoodAndGenresSection(
                            genres = uiState.moodsAndGenres,
                            onGenreClick = { genreId ->
                                // TODO: Navigate to genre
                            },
                        )
                    }
                }

                // Similar to sections
                items(
                    items = uiState.similarRecommendations,
                    key = { it.artist.id },
                ) { recommendation ->
                    SimilarToSection(
                        recommendation = recommendation,
                        onPlay = { song ->
                            // TODO: Play song via playerConnection
                        },
                        onSeeAll = {
                            onNavigateToArtist(recommendation.artist.id)
                        },
                    )
                }

                // Uncategorized sections (fallback)
                items(
                    items = uiState.sections,
                    key = { it.title },
                ) { section ->
                    GenericSection(
                        section = section,
                        onItemClick = { item ->
                            when (item) {
                                is com.metrolist.shared.model.SongItem -> {
                                    // TODO: Play song via playerConnection
                                }

                                is com.metrolist.shared.model.AlbumItem -> {
                                    onNavigateToAlbum(item.id)
                                }

                                is com.metrolist.shared.model.ArtistItem -> {
                                    onNavigateToArtist(item.id)
                                }

                                is com.metrolist.shared.model.PlaylistItem -> {
                                    onNavigateToPlaylist(item.id)
                                }

                                else -> {}
                            }
                        },
                    )
                }

                // Bottom spacing
                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }

    if (showProfileDialog) {
        Dialog(
            onDismissRequest = { showProfileDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(28.dp))
            ) {
                Column {
                    if (uiState.accountName != null && !uiState.accountThumbnail.isNullOrEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = uiState.accountThumbnail,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = uiState.accountName.orEmpty(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    ListItem(
                        headlineContent = { Text("Settings") },
                        leadingContent = {
                            Icon(Icons.Outlined.Settings, contentDescription = null)
                        },
                        modifier = Modifier.clickable {
                            showProfileDialog = false
                            onNavigateToSettings()
                        },
                    )
                    ListItem(
                        headlineContent = { Text("Account") },
                        leadingContent = {
                            Icon(Icons.Outlined.Person, contentDescription = null)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterChipsRow(
    chips: List<Chip>,
    selectedChip: Chip?,
    onChipSelected: (Chip?) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(chips) { chip ->
            val isSelected = chip.title == selectedChip?.title
            FilterChip(
                selected = isSelected,
                onClick = { onChipSelected(if (isSelected) null else chip) },
                label = { Text(chip.title) },
                leadingIcon =
                    if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else {
                        null
                    },
            )
        }
    }
}

@Composable
private fun ErrorCard(
    error: String,
    onRetry: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = "Error loading content",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.error,
        )
        Text(
            text = error,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        androidx.compose.material3.TextButton(onClick = onRetry) {
            Text("Retry")
        }
    }
}

@Composable
private fun GenericSection(
    section: com.metrolist.shared.model.HomeSection,
    onItemClick: (com.metrolist.shared.model.YTItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        com.metrolist.music.ui.components.primitives.SectionHeader(
            title = section.title,
            onSeeAll = section.browseId?.let { { /* Navigate */ } },
        )

        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(section.items) { item ->
                when (item) {
                    is com.metrolist.shared.model.SongItem -> {
                        com.metrolist.music.ui.home.sections.SongCard(
                            song = item,
                            onClick = { onItemClick(item) },
                        )
                    }

                    is com.metrolist.shared.model.AlbumItem -> {
                        com.metrolist.music.ui.home.sections.AlbumCard(
                            album = item,
                            onClick = { onItemClick(item) },
                        )
                    }

                    is com.metrolist.shared.model.ArtistItem -> {
                        com.metrolist.music.ui.home.sections.ArtistCard(
                            artist = item,
                            onClick = { onItemClick(item) },
                        )
                    }

                    is com.metrolist.shared.model.PlaylistItem -> {
                        com.metrolist.music.ui.home.sections.PlaylistCard(
                            playlist = item,
                            onClick = { onItemClick(item) },
                        )
                    }

                    else -> {}
                }
            }
        }
    }
}
