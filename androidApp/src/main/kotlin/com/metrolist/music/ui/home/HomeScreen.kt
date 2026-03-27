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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.metrolist.android.HomeViewModel
import com.metrolist.music.playback.LocalPlayerConnection
import com.metrolist.music.playback.PlayerConnection
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val homePageData by viewModel.homePageData
    val isLoading by viewModel.isLoading
    val errorMessage by viewModel.errorMessage
    val selectedChip by viewModel.selectedChip
    val listState = rememberLazyListState()
    val playerConnection = LocalPlayerConnection.current

    // Track scroll position for visibility
    val showAppBar by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex <= 1
        }
    }

    val showFilterChips by remember {
        derivedStateOf {
            listState.firstVisibleItemIndex == 0 &&
                listState.firstVisibleItemScrollOffset < 100
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Main content
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    top = 120.dp,
                    bottom = 80.dp,
                    start = 16.dp,
                    end = 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            // Filter Chips Header
            item {
                if (homePageData.chips.isNotEmpty()) {
                    FilterChipsSection(
                        chips = homePageData.chips,
                        selectedChip = selectedChip,
                        onChipSelected = { viewModel.toggleChip(it) },
                    )
                }
            }

            // Loading state
            if (isLoading) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(200.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }

            // Error state
            errorMessage?.let { error ->
                item {
                    ErrorCard(
                        error = error,
                        onRetry = { viewModel.loadHome() },
                    )
                }
            }

            // Home sections
            items(homePageData.sections) { section ->
                HomeSectionItem(
                    section = section,
                    playerConnection = playerConnection,
                    onNavigateToAlbum = onNavigateToAlbum,
                    onNavigateToArtist = onNavigateToArtist,
                    onNavigateToPlaylist = onNavigateToPlaylist,
                )
            }

            // Bottom spacing
            item {
                Spacer(modifier = Modifier.height(80.dp))
            }
        }

        // AppBar with smooth animations
        AnimatedVisibility(
            visible = showAppBar,
            enter =
                slideInVertically(
                    initialOffsetY = { -it },
                    animationSpec =
                        spring(
                            stiffness = Spring.StiffnessMedium,
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                        ),
                ) +
                    fadeIn(
                        animationSpec =
                            spring(
                                stiffness = Spring.StiffnessMedium,
                                dampingRatio = Spring.DampingRatioNoBouncy,
                            ),
                    ),
            exit =
                slideOutVertically(
                    targetOffsetY = { -it },
                    animationSpec =
                        spring(
                            stiffness = Spring.StiffnessMedium,
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                        ),
                ) +
                    fadeOut(
                        animationSpec =
                            spring(
                                stiffness = Spring.StiffnessMedium,
                                dampingRatio = Spring.DampingRatioNoBouncy,
                            ),
                    ),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .background(
                            MaterialTheme.colorScheme.background.copy(alpha = 0.95f),
                        ),
            ) {
                TopAppBar(
                    title = {
                        Text(
                            text = getGreeting(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    },
                    actions = {
                        IconButton(onClick = { /* Open notifications */ }) {
                            Icon(Icons.Default.Notifications, contentDescription = "Notifications")
                        }
                        IconButton(onClick = { /* Open profile */ }) {
                            Icon(Icons.Default.Person, contentDescription = "Profile")
                        }
                    },
                    colors =
                        TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                        ),
                    modifier = Modifier.statusBarsPadding(),
                )

                // Filter Chips
                AnimatedVisibility(
                    visible = showFilterChips,
                    enter =
                        fadeIn(
                            animationSpec =
                                spring(
                                    stiffness = Spring.StiffnessMedium,
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                ),
                        ),
                    exit =
                        fadeOut(
                            animationSpec =
                                spring(
                                    stiffness = Spring.StiffnessMedium,
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                ),
                        ),
                ) {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        if (homePageData.chips.isNotEmpty()) {
                            FilterChipsSection(
                                chips = homePageData.chips,
                                selectedChip = selectedChip,
                                onChipSelected = { viewModel.toggleChip(it) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FilterChipsSection(
    chips: List<Chip>,
    selectedChip: Chip?,
    onChipSelected: (Chip?) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(chips) { chip ->
            val isSelected = chip.title == selectedChip?.title
            FilterChip(
                selected = isSelected,
                onClick = { onChipSelected(if (isSelected) null else chip) },
                label = { Text(chip.title) },
                colors =
                    FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
            )
        }
    }
}

@Composable
private fun HomeSectionItem(
    section: HomeSection,
    playerConnection: PlayerConnection?,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToPlaylist: (String) -> Unit,
) {
    when {
        section.isListStyle -> {
            SongsSection(
                section = section,
                playerConnection = playerConnection,
                onNavigateToAlbum = onNavigateToAlbum,
                onNavigateToArtist = onNavigateToArtist,
            )
        }

        section.items.all { it is SongItem } -> {
            SongsCarouselSection(
                section = section,
                playerConnection = playerConnection,
                onNavigateToAlbum = onNavigateToAlbum,
                onNavigateToArtist = onNavigateToArtist,
            )
        }

        section.items.all { it is AlbumItem } -> {
            AlbumsCarouselSection(
                section = section,
                onNavigateToAlbum = onNavigateToAlbum,
            )
        }

        section.items.all { it is ArtistItem } -> {
            ArtistsCarouselSection(
                section = section,
                onNavigateToArtist = onNavigateToArtist,
            )
        }

        section.items.all { it is PlaylistItem } -> {
            PlaylistsCarouselSection(
                section = section,
                onNavigateToPlaylist = onNavigateToPlaylist,
            )
        }

        else -> {
            MixedContentSection(
                section = section,
                playerConnection = playerConnection,
                onNavigateToAlbum = onNavigateToAlbum,
                onNavigateToArtist = onNavigateToArtist,
                onNavigateToPlaylist = onNavigateToPlaylist,
            )
        }
    }
}

@Composable
private fun SongsSection(
    section: HomeSection,
    playerConnection: PlayerConnection?,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
) {
    val songs = section.items.filterIsInstance<SongItem>()

    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = section.title,
            subtitle = section.subtitle,
            onSeeAll = section.browseId?.let { { /* Navigate to see all */ } },
        )

        Column {
            songs.take(5).forEach { song ->
                SongListItem(
                    song = song,
                    onClick = { playerConnection?.playSong(song) },
                    onMoreClick = { /* Show menu */ },
                )
            }
        }
    }
}

@Composable
private fun SongsCarouselSection(
    section: HomeSection,
    playerConnection: PlayerConnection?,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
) {
    val songs = section.items.filterIsInstance<SongItem>()

    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = section.title,
            subtitle = section.subtitle,
            onSeeAll = section.browseId?.let { { /* Navigate to see all */ } },
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(end = 16.dp),
        ) {
            items(songs) { song ->
                SongCard(
                    song = song,
                    onClick = { playerConnection?.playSong(song) },
                )
            }
        }
    }
}

@Composable
private fun AlbumsCarouselSection(
    section: HomeSection,
    onNavigateToAlbum: (String) -> Unit,
) {
    val albums = section.items.filterIsInstance<AlbumItem>()

    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = section.title,
            subtitle = section.subtitle,
            onSeeAll = section.browseId?.let { { /* Navigate to see all */ } },
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(end = 16.dp),
        ) {
            items(albums) { album ->
                AlbumCard(
                    album = album,
                    onClick = { onNavigateToAlbum(album.id) },
                )
            }
        }
    }
}

@Composable
private fun ArtistsCarouselSection(
    section: HomeSection,
    onNavigateToArtist: (String) -> Unit,
) {
    val artists = section.items.filterIsInstance<ArtistItem>()

    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = section.title,
            subtitle = section.subtitle,
            onSeeAll = section.browseId?.let { { /* Navigate to see all */ } },
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(end = 16.dp),
        ) {
            items(artists) { artist ->
                ArtistCard(
                    artist = artist,
                    onClick = { onNavigateToArtist(artist.id) },
                )
            }
        }
    }
}

@Composable
private fun PlaylistsCarouselSection(
    section: HomeSection,
    onNavigateToPlaylist: (String) -> Unit,
) {
    val playlists = section.items.filterIsInstance<PlaylistItem>()

    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = section.title,
            subtitle = section.subtitle,
            onSeeAll = section.browseId?.let { { /* Navigate to see all */ } },
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(end = 16.dp),
        ) {
            items(playlists) { playlist ->
                PlaylistCard(
                    playlist = playlist,
                    onClick = { onNavigateToPlaylist(playlist.id) },
                )
            }
        }
    }
}

@Composable
private fun MixedContentSection(
    section: HomeSection,
    playerConnection: PlayerConnection?,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToPlaylist: (String) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        SectionHeader(
            title = section.title,
            subtitle = section.subtitle,
            onSeeAll = section.browseId?.let { { /* Navigate to see all */ } },
        )

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(end = 16.dp),
        ) {
            items(section.items) { item ->
                when (item) {
                    is SongItem -> {
                        SongCard(
                            song = item,
                            onClick = { playerConnection?.playSong(item) },
                        )
                    }

                    is AlbumItem -> {
                        AlbumCard(
                            album = item,
                            onClick = { onNavigateToAlbum(item.id) },
                        )
                    }

                    is ArtistItem -> {
                        ArtistCard(
                            artist = item,
                            onClick = { onNavigateToArtist(item.id) },
                        )
                    }

                    is PlaylistItem -> {
                        PlaylistCard(
                            playlist = item,
                            onClick = { onNavigateToPlaylist(item.id) },
                        )
                    }

                    else -> {}
                }
            }
        }
    }
}

@Composable
private fun SongListItem(
    song: SongItem,
    onClick: () -> Unit,
    onMoreClick: () -> Unit,
) {
    ListItem(
        headlineContent = {
            Text(
                text = song.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = song.artists.joinToString { it.name },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        leadingContent = {
            AsyncImage(
                model = song.thumbnail,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop,
            )
        },
        trailingContent = {
            IconButton(onClick = onMoreClick) {
                Icon(Icons.Default.MoreVert, contentDescription = "More")
            }
        },
        modifier =
            Modifier
                .clickable(onClick = onClick)
                .padding(vertical = 2.dp),
        colors =
            ListItemDefaults.colors(
                containerColor = Color.Transparent,
            ),
    )
}

@Composable
private fun SongCard(
    song: SongItem,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.width(160.dp),
    ) {
        Card(
            onClick = onClick,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            shape = RoundedCornerShape(12.dp),
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = song.thumbnail,
                    contentDescription = song.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )

                // Play overlay
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(8.dp)
                            .size(40.dp)
                            .background(
                                MaterialTheme.colorScheme.primary,
                                CircleShape,
                            ).clickable(onClick = onClick),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Outlined.PlayArrow,
                        contentDescription = "Play",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = song.title,
            style = MaterialTheme.typography.bodyMedium,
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

@Composable
private fun AlbumCard(
    album: AlbumItem,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.width(160.dp),
    ) {
        Card(
            onClick = onClick,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            shape = RoundedCornerShape(12.dp),
        ) {
            AsyncImage(
                model = album.thumbnail,
                contentDescription = album.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = album.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        Text(
            text = album.artists.joinToString { it.name },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ArtistCard(
    artist: ArtistItem,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.width(120.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Card(
            onClick = onClick,
            modifier =
                Modifier
                    .size(120.dp),
            shape = CircleShape,
        ) {
            AsyncImage(
                model = artist.thumbnail,
                contentDescription = artist.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = artist.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )

        artist.subscribers?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PlaylistCard(
    playlist: PlaylistItem,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier.width(160.dp),
    ) {
        Card(
            onClick = onClick,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f),
            shape = RoundedCornerShape(12.dp),
        ) {
            AsyncImage(
                model = playlist.thumbnail,
                contentDescription = playlist.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = playlist.title,
            style = MaterialTheme.typography.bodyMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        playlist.author?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    subtitle: String? = null,
    onSeeAll: (() -> Unit)? = null,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )

            onSeeAll?.let {
                TextButton(onClick = it) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "See all",
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }

        subtitle?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ErrorCard(
    error: String,
    onRetry: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(16.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer,
            ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "Error loading content",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = error,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onRetry) {
                Text("Retry")
            }
        }
    }
}

private fun getGreeting(): String {
    val calendar = Calendar.getInstance()
    val hour = calendar.get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Good night"
    }
}

// Extension function to play a song
private fun PlayerConnection.playSong(song: SongItem) {
    // Fetch stream URL and play
    playSong(song, "") // URL will be fetched by MusicService
}
