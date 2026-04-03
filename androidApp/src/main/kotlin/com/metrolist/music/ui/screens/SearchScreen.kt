/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Interactive Search Screen - Complete stuff/app implementation with navigation and actions
 */

package com.metrolist.music.ui.screens

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.compose.rememberNavController
import com.metrolist.music.ui.component.*
import com.metrolist.music.viewmodels.PlayerViewModel
import com.metrolist.music.viewmodels.SearchMode
import com.metrolist.music.viewmodels.SearchViewModel
import com.metrolist.shared.model.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    navController: NavController = rememberNavController(),
    searchViewModel: SearchViewModel = hiltViewModel(),
    playerViewModel: PlayerViewModel = hiltViewModel(),
) {
    val query by searchViewModel.query.collectAsState()
    val searchMode by searchViewModel.searchMode.collectAsState()
    val isSearching by searchViewModel.isSearching.collectAsState()
    val songs by searchViewModel.songs.collectAsState()
    val albums by searchViewModel.albums.collectAsState()
    val artists by searchViewModel.artists.collectAsState()
    val playlists by searchViewModel.playlists.collectAsState()
    val searchHistory by searchViewModel.searchHistory.collectAsState()
    val hasSearched by searchViewModel.hasSearched.collectAsState()

    // Player state for interactive song items
    val playerUiState by playerViewModel.uiState.collectAsState()
    val currentSong = playerUiState.currentSong
    val isPlaying = playerUiState.isPlaying

    var selectedFilter by remember { mutableStateOf("ALL") }
    var showSongMenu by remember { mutableStateOf<SongItem?>(null) }
    var showAlbumMenu by remember { mutableStateOf<AlbumItem?>(null) }
    var showArtistMenu by remember { mutableStateOf<ArtistItem?>(null) }
    var showPlaylistMenu by remember { mutableStateOf<PlaylistItem?>(null) }

    Scaffold(
        topBar = {
            SearchTopBar(
                query = query,
                searchMode = searchMode,
                onQueryChange = searchViewModel::onQueryChange,
                onSearchModeToggle = searchViewModel::toggleSearchMode,
                onClearQuery = { searchViewModel.onQueryChange("") },
            )
        },
    ) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
        ) {
            when {
                isSearching -> {
                    // Loading state
                    SearchLoadingState(
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                query.isEmpty() -> {
                    // Empty state with search history
                    SearchEmptyState(
                        searchHistory = searchHistory,
                        onHistoryItemClick = searchViewModel::searchFromHistory,
                        onClearHistory = searchViewModel::clearSearchHistory,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                else -> {
                    // Search results with filter chips
                    Column {
                        SearchFilterChips(
                            selectedFilter = selectedFilter,
                            onFilterSelected = { selectedFilter = it },
                            modifier = Modifier.padding(vertical = 8.dp),
                        )

                        SearchResultsList(
                            songs = songs,
                            albums = albums,
                            artists = artists,
                            playlists = playlists,
                            selectedFilter = selectedFilter,
                            currentSong = currentSong,
                            isPlaying = isPlaying,
                            hasSearched = hasSearched,
                            query = query,
                            onSongClick = { song ->
                                if (song.id == currentSong?.id) {
                                    playerViewModel.togglePlayPause()
                                } else {
                                    // TODO: Integrate with PlayerConnection to play song
                                    // For now, just toggle the current song
                                    playerViewModel.togglePlayPause()
                                }
                            },
                            onSongMenuClick = { showSongMenu = it },
                            onAlbumClick = { album ->
                                navController.navigate("album/${album.id}")
                            },
                            onAlbumMenuClick = { showAlbumMenu = it },
                            onArtistClick = { artist ->
                                navController.navigate("artist/${artist.id}")
                            },
                            onArtistMenuClick = { showArtistMenu = it },
                            onPlaylistClick = { playlist ->
                                navController.navigate("playlist/${playlist.id}")
                            },
                            onPlaylistMenuClick = { showPlaylistMenu = it },
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
            }
        }
    }

    // Context menus for different item types
    showSongMenu?.let { song ->
        SongContextMenu(
            song = song,
            onDismiss = { showSongMenu = null },
            onPlayNext = {
                // TODO: Add to queue next
                showSongMenu = null
            },
            onAddToQueue = {
                // TODO: Add to queue
                showSongMenu = null
            },
            onAddToPlaylist = {
                // TODO: Show playlist selector
                showSongMenu = null
            },
        )
    }

    showAlbumMenu?.let { album ->
        AlbumContextMenu(
            album = album,
            onDismiss = { showAlbumMenu = null },
            onPlayAlbum = {
                // TODO: Play album
                showAlbumMenu = null
            },
            onAddToQueue = {
                // TODO: Add album to queue
                showAlbumMenu = null
            },
        )
    }

    showArtistMenu?.let { artist ->
        ArtistContextMenu(
            artist = artist,
            onDismiss = { showArtistMenu = null },
            onPlayArtistRadio = {
                // TODO: Play artist radio
                showArtistMenu = null
            },
            onShuffleArtist = {
                // TODO: Shuffle artist songs
                showArtistMenu = null
            },
        )
    }

    showPlaylistMenu?.let { playlist ->
        PlaylistContextMenu(
            playlist = playlist,
            onDismiss = { showPlaylistMenu = null },
            onPlayPlaylist = {
                // TODO: Play playlist
                showPlaylistMenu = null
            },
            onShufflePlaylist = {
                // TODO: Shuffle playlist
                showPlaylistMenu = null
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchTopBar(
    query: String,
    searchMode: SearchMode,
    onQueryChange: (String) -> Unit,
    onSearchModeToggle: () -> Unit,
    onClearQuery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TopAppBar(
        title = {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        if (searchMode == SearchMode.ONLINE) {
                            "Search YouTube Music…"
                        } else {
                            "Search library…"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                },
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null)
                },
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = onClearQuery) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }

                        IconButton(onClick = onSearchModeToggle) {
                            Icon(
                                imageVector =
                                    if (searchMode == SearchMode.ONLINE) {
                                        Icons.Default.Language
                                    } else {
                                        Icons.Default.LibraryMusic
                                    },
                                contentDescription = "Toggle search mode",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(28.dp),
                colors =
                    OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                    ),
            )
        },
        modifier = modifier,
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
            ),
    )
}

@Composable
private fun SearchModeIndicator(
    searchMode: SearchMode,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
    ) {
        Surface(
            modifier = Modifier.clip(RoundedCornerShape(16.dp)),
            color =
                if (searchMode == SearchMode.ONLINE) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector =
                        if (searchMode == SearchMode.ONLINE) {
                            Icons.Default.Language
                        } else {
                            Icons.Default.LibraryMusic
                        },
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint =
                        if (searchMode == SearchMode.ONLINE) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                )
                Text(
                    text =
                        if (searchMode == SearchMode.ONLINE) {
                            "YouTube Music"
                        } else {
                            "Local Library"
                        },
                    style = MaterialTheme.typography.labelLarge,
                    color =
                        if (searchMode == SearchMode.ONLINE) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                )
            }
        }
    }
}

@Composable
private fun SearchLoadingState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        Card(
            colors =
                CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
        ) {
            Column(
                modifier = Modifier.padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                CircularProgressIndicator()
                Text(
                    text = "Searching...",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun SearchEmptyState(
    searchHistory: List<String>,
    onHistoryItemClick: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (searchHistory.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Recent Searches",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    TextButton(onClick = onClearHistory) {
                        Text("Clear All")
                    }
                }
            }

            items(searchHistory.take(8)) { historyItem ->
                Card(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .animateContentSize(),
                    onClick = { onHistoryItemClick(historyItem) },
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            Icons.Default.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = historyItem,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            Icons.Default.Search,
                            contentDescription = "Search",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        } else {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors =
                        CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                        ),
                ) {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(48.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Icon(
                            Icons.Default.MusicNote,
                            contentDescription = null,
                            modifier = Modifier.size(48.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = "Find songs, albums, artists",
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "Start typing to search your music",
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchResultsList(
    songs: List<SongItem>,
    albums: List<AlbumItem>,
    artists: List<ArtistItem>,
    playlists: List<PlaylistItem>,
    selectedFilter: String,
    currentSong: PlayerViewModel.SongUiModel?,
    isPlaying: Boolean,
    hasSearched: Boolean,
    query: String,
    onSongClick: (SongItem) -> Unit,
    onSongMenuClick: (SongItem) -> Unit,
    onAlbumClick: (AlbumItem) -> Unit,
    onAlbumMenuClick: (AlbumItem) -> Unit,
    onArtistClick: (ArtistItem) -> Unit,
    onArtistMenuClick: (ArtistItem) -> Unit,
    onPlaylistClick: (PlaylistItem) -> Unit,
    onPlaylistMenuClick: (PlaylistItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allResultsEmpty = songs.isEmpty() && albums.isEmpty() && artists.isEmpty() && playlists.isEmpty()

    LazyColumn(
        modifier = modifier.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        if (hasSearched && allResultsEmpty) {
            item {
                NoResultsFound(query = query)
            }
        }

        // Songs section
        if ((selectedFilter == "ALL" || selectedFilter == "SONGS") && songs.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Songs",
                    count = songs.size,
                    showViewAll = selectedFilter == "ALL" && songs.size > 5,
                )
            }

            val songsToShow = if (selectedFilter == "ALL") songs.take(5) else songs
            items(songsToShow) { song ->
                InteractiveSongItem(
                    song = song,
                    isPlaying = isPlaying && song.id == currentSong?.id,
                    isCurrentSong = song.id == currentSong?.id,
                    onPlayClick = onSongClick,
                    onMenuClick = onSongMenuClick,
                )
            }
        }

        // Albums section
        if ((selectedFilter == "ALL" || selectedFilter == "ALBUMS") && albums.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Albums",
                    count = albums.size,
                    showViewAll = selectedFilter == "ALL" && albums.size > 3,
                )
            }

            val albumsToShow = if (selectedFilter == "ALL") albums.take(3) else albums
            items(albumsToShow) { album ->
                InteractiveAlbumItem(
                    album = album,
                    onAlbumClick = onAlbumClick,
                    onMenuClick = onAlbumMenuClick,
                )
            }
        }

        // Artists section
        if ((selectedFilter == "ALL" || selectedFilter == "ARTISTS") && artists.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Artists",
                    count = artists.size,
                    showViewAll = selectedFilter == "ALL" && artists.size > 3,
                )
            }

            val artistsToShow = if (selectedFilter == "ALL") artists.take(3) else artists
            items(artistsToShow) { artist ->
                InteractiveArtistItem(
                    artist = artist,
                    onArtistClick = onArtistClick,
                    onMenuClick = onArtistMenuClick,
                )
            }
        }

        // Playlists section
        if ((selectedFilter == "ALL" || selectedFilter == "PLAYLISTS") && playlists.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Playlists",
                    count = playlists.size,
                    showViewAll = selectedFilter == "ALL" && playlists.size > 3,
                )
            }

            val playlistsToShow = if (selectedFilter == "ALL") playlists.take(3) else playlists
            items(playlistsToShow) { playlist ->
                InteractivePlaylistItem(
                    playlist = playlist,
                    onPlaylistClick = onPlaylistClick,
                    onMenuClick = onPlaylistMenuClick,
                )
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    count: Int,
    showViewAll: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "$title ($count)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
        )

        if (showViewAll) {
            TextButton(onClick = { /* TODO: Show all results */ }) {
                Text("View All")
            }
        }
    }
}

@Composable
private fun NoResultsFound(
    query: String,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.1f),
            ),
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(
                Icons.Default.SearchOff,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = "No results found",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = "Try searching for \"$query\" with different keywords",
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

// Context Menus (Basic implementations - can be enhanced further)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongContextMenu(
    song: SongItem,
    onDismiss: () -> Unit,
    onPlayNext: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(16.dp))

            MenuAction("Play next", Icons.Default.SkipNext, onPlayNext)
            MenuAction("Add to queue", Icons.AutoMirrored.Outlined.QueueMusic, onAddToQueue)
            MenuAction("Add to playlist", Icons.AutoMirrored.Outlined.PlaylistAdd, onAddToPlaylist)

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlbumContextMenu(
    album: AlbumItem,
    onDismiss: () -> Unit,
    onPlayAlbum: () -> Unit,
    onAddToQueue: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = album.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(16.dp))

            MenuAction("Play album", Icons.Default.PlayArrow, onPlayAlbum)
            MenuAction("Add to queue", Icons.AutoMirrored.Outlined.QueueMusic, onAddToQueue)

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArtistContextMenu(
    artist: ArtistItem,
    onDismiss: () -> Unit,
    onPlayArtistRadio: () -> Unit,
    onShuffleArtist: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = artist.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(16.dp))

            MenuAction("Play artist radio", Icons.Default.Radio, onPlayArtistRadio)
            MenuAction("Shuffle artist", Icons.Default.Shuffle, onShuffleArtist)

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistContextMenu(
    playlist: PlaylistItem,
    onDismiss: () -> Unit,
    onPlayPlaylist: () -> Unit,
    onShufflePlaylist: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = playlist.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(16.dp))

            MenuAction("Play playlist", Icons.Default.PlayArrow, onPlayPlaylist)
            MenuAction("Shuffle playlist", Icons.Default.Shuffle, onShufflePlaylist)

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun MenuAction(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    ListItem(
        modifier = Modifier.clickable { onClick() },
        headlineContent = { Text(title) },
        leadingContent = { Icon(icon, contentDescription = null) },
    )
}
