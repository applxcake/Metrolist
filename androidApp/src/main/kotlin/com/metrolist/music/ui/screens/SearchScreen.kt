/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 *
 * Interactive Search Screen - Complete stuff/app implementation with navigation and actions
 */

package com.metrolist.music.ui.screens

import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.android.ui.Navigator
import com.metrolist.android.ui.Screen
import com.metrolist.music.LocalMiniPlayerBottomInset
import com.metrolist.music.constants.NavigationBarHeight
import com.metrolist.music.playback.LocalPlayerConnection
import com.metrolist.music.ui.component.InteractiveAlbumItem
import com.metrolist.music.ui.component.InteractiveArtistItem
import com.metrolist.music.ui.component.InteractivePlaylistItem
import com.metrolist.music.ui.component.InteractiveSongItem
import com.metrolist.music.ui.component.SearchFilterChips
import com.metrolist.music.ui.utils.playSong
import com.metrolist.music.viewmodels.PlayerViewModel
import com.metrolist.music.viewmodels.SearchMode
import com.metrolist.music.viewmodels.SearchViewModel
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    navigator: Navigator,
    searchViewModel: SearchViewModel = koinViewModel(),
    playerViewModel: PlayerViewModel = koinViewModel(),
) {
    val query by searchViewModel.query.collectAsState()
    val searchMode by searchViewModel.searchMode.collectAsState()
    val isSearching by searchViewModel.isSearching.collectAsState()
    val isQuerySubmitted by searchViewModel.isQuerySubmitted.collectAsState()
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
    val playerConnection = LocalPlayerConnection.current
    val scope = rememberCoroutineScope()

    var selectedFilter by remember { mutableStateOf("ALL") }
    var showSongMenu by remember { mutableStateOf<SongItem?>(null) }
    var showAlbumMenu by remember { mutableStateOf<AlbumItem?>(null) }
    var showArtistMenu by remember { mutableStateOf<ArtistItem?>(null) }
    var showPlaylistMenu by remember { mutableStateOf<PlaylistItem?>(null) }

    val miniPlayerInset = LocalMiniPlayerBottomInset.current

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search") },
            )
        },
    ) { paddingValues ->
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(
                        PaddingValues(
                            top = paddingValues.calculateTopPadding(),
                            bottom = paddingValues.calculateBottomPadding() + NavigationBarHeight + miniPlayerInset,
                        ),
                    ),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = searchViewModel::onQueryChange,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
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
                            IconButton(onClick = { searchViewModel.onQueryChange("") }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }

                        IconButton(onClick = searchViewModel::toggleSearchMode) {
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
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { (searchViewModel::searchQuery)(query) }),
            )

            when {
                isSearching -> {
                    // Loading state
                    SearchLoadingState(
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                !isQuerySubmitted -> {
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
                                playSong(song, playerConnection, scope)
                            },
                            onSongMenuClick = { showSongMenu = it },
                            onAlbumClick = { album ->
                                navigator.navigate(Screen.Album(album.id))
                            },
                            onAlbumMenuClick = { showAlbumMenu = it },
                            onArtistClick = { artist ->
                                navigator.navigate(Screen.Artist(artist.id))
                            },
                            onArtistMenuClick = { showArtistMenu = it },
                            onPlaylistClick = { playlist ->
                                navigator.navigate(Screen.Playlist(playlist.id))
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SearchLoadingState(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        ContainedLoadingIndicator()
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
            MenuAction("Add to queue", Icons.Default.QueueMusic, onAddToQueue)
            MenuAction("Add to playlist", Icons.Default.PlaylistAdd, onAddToPlaylist)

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
            MenuAction("Add to queue", Icons.Default.QueueMusic, onAddToQueue)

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
