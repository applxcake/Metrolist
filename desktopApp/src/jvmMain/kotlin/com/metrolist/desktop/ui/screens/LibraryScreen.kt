/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.AuthState
import com.metrolist.desktop.state.LibraryState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.UiState
import com.metrolist.desktop.ui.components.ChipsRow
import com.metrolist.desktop.ui.components.YTGridItem
import com.metrolist.desktop.ui.components.YTListItem
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.settings.LibraryViewType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.AlbumLikeState
import com.metrolist.shared.state.NavigationState
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons

enum class LibraryFilter {
    LIBRARY,
    PLAYLISTS,
    SONGS,
    ARTISTS,
    ALBUMS,
    PODCASTS,
}

enum class LibrarySortType {
    CREATE_DATE,
    NAME,
    LAST_UPDATED,
    SONG_COUNT,
    ARTIST,
}

private data class AutoPlaylist(
    val type: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val iconTint: @Composable () -> Color,
    val iconBackground: @Composable () -> Color,
    val route: String,
)

@Composable
fun LibraryScreen(
    sections: Map<String, List<YTItem>>,
    colorScheme: ColorScheme,
) {
    var currentFilter by remember { mutableStateOf(LibraryFilter.LIBRARY) }
    var viewType by remember { mutableStateOf(LibraryState.libraryViewType) }
    var sortType by remember { mutableStateOf(LibrarySortType.CREATE_DATE) }
    var searchQuery by remember { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        LibraryHeader(
            searchQuery = searchQuery,
            onSearchChange = { searchQuery = it },
            viewType = viewType,
            onViewTypeChange = {
                viewType = it
                LibraryState.updateLibraryViewType(it)
            },
            sortType = sortType,
            onSortTypeChange = { sortType = it },
            showSortMenu = showSortMenu,
            onShowSortMenuChange = { showSortMenu = it },
            colorScheme = colorScheme,
            currentFilter = currentFilter,
        )

        FilterChipsRow(
            currentFilter = currentFilter,
            onFilterChange = { currentFilter = it },
            colorScheme = colorScheme,
        )

        Spacer(Modifier.height(16.dp))

        LibraryContent(
            currentFilter = currentFilter,
            viewType = viewType,
            sortType = sortType,
            searchQuery = searchQuery,
            sections = sections,
            colorScheme = colorScheme,
        )
    }
}

@Composable
private fun LibraryHeader(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    viewType: LibraryViewType,
    onViewTypeChange: (LibraryViewType) -> Unit,
    sortType: LibrarySortType,
    onSortTypeChange: (LibrarySortType) -> Unit,
    showSortMenu: Boolean,
    onShowSortMenuChange: (Boolean) -> Unit,
    colorScheme: ColorScheme,
    currentFilter: LibraryFilter,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "Library",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = colorScheme.onSurface,
        )

        Spacer(Modifier.weight(1f))

        if (currentFilter != LibraryFilter.LIBRARY) {
            Box {
                Surface(
                    onClick = { onShowSortMenuChange(true) },
                    shape = RoundedCornerShape(20.dp),
                    color = colorScheme.surfaceContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            sortType.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = colorScheme.onSurface,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            MetrolistIcons.Outlined.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = colorScheme.onSurfaceVariant,
                        )
                    }
                }

                DropdownMenu(
                    expanded = showSortMenu,
                    onDismissRequest = { onShowSortMenuChange(false) },
                ) {
                    getSortOptionsForFilter(currentFilter).forEach { sort ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    sort.displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            },
                            onClick = {
                                onSortTypeChange(sort)
                                onShowSortMenuChange(false)
                            },
                            leadingIcon =
                                if (sortType == sort) {
                                    { Icon(MetrolistIcons.Default.Check, null, modifier = Modifier.size(16.dp)) }
                                } else {
                                    null
                                },
                        )
                    }
                }
            }

            Spacer(Modifier.width(8.dp))
        }

        Surface(
            color = colorScheme.surfaceContainer.copy(alpha = 0.6f),
            shape = RoundedCornerShape(20.dp),
        ) {
            Row(modifier = Modifier.padding(4.dp)) {
                ViewTypeButton(
                    selected = viewType == LibraryViewType.LIST,
                    onClick = { onViewTypeChange(LibraryViewType.LIST) },
                    icon = MetrolistIcons.AutoMirrored.Filled.List,
                    colorScheme = colorScheme,
                )
                ViewTypeButton(
                    selected = viewType == LibraryViewType.GRID,
                    onClick = { onViewTypeChange(LibraryViewType.GRID) },
                    icon = MetrolistIcons.Default.GridView,
                    colorScheme = colorScheme,
                )
            }
        }
    }
}

@Composable
private fun FilterChipsRow(
    currentFilter: LibraryFilter,
    onFilterChange: (LibraryFilter) -> Unit,
    colorScheme: ColorScheme,
) {
    ChipsRow(
        chips =
            listOf(
                LibraryFilter.LIBRARY to "Mix",
                LibraryFilter.PLAYLISTS to "Playlists",
                LibraryFilter.SONGS to "Songs",
                LibraryFilter.ARTISTS to "Artists",
                LibraryFilter.ALBUMS to "Albums",
            ),
        currentValue = currentFilter,
        onValueUpdate = onFilterChange,
        horizontalPadding = 16.dp,
    )
}

@Composable
private fun LibraryContent(
    currentFilter: LibraryFilter,
    viewType: LibraryViewType,
    sortType: LibrarySortType,
    searchQuery: String,
    sections: Map<String, List<YTItem>>,
    colorScheme: ColorScheme,
) {
    when (currentFilter) {
        LibraryFilter.LIBRARY -> LibraryMixContent(viewType, searchQuery, sections, colorScheme)
        LibraryFilter.PLAYLISTS -> LibraryPlaylistsContent(viewType, sortType, searchQuery, sections, colorScheme)
        LibraryFilter.SONGS -> LibrarySongsContent(viewType, sortType, searchQuery, sections, colorScheme)
        LibraryFilter.ARTISTS -> LibraryArtistsContent(viewType, sortType, searchQuery, sections, colorScheme)
        LibraryFilter.ALBUMS -> LibraryAlbumsContent(viewType, sortType, searchQuery, sections, colorScheme)
        LibraryFilter.PODCASTS -> LibraryPodcastsContent(viewType, sortType, searchQuery, sections, colorScheme)
    }
}

@Composable
private fun LibraryMixContent(
    viewType: LibraryViewType,
    searchQuery: String,
    sections: Map<String, List<YTItem>>,
    colorScheme: ColorScheme,
) {
    val autoPlaylists = getAutoPlaylists()
    // Filter out YTM auto playlists to avoid duplicates with local auto-playlist entries.
    val allItems =
        sections.values
            .flatten()
            .filterNot { item ->
                item is PlaylistItem && item.isHiddenLibraryPlaylist()
            }
    val filteredItems =
        if (searchQuery.isEmpty()) {
            allItems
        } else {
            allItems.filter { it.title.contains(searchQuery, ignoreCase = true) }
        }

    Box(modifier = Modifier.fillMaxSize()) {
        if (viewType == LibraryViewType.LIST) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                contentPadding = PaddingValues(bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(autoPlaylists, key = { it.type }) { playlist ->
                    AutoPlaylistListItem(
                        playlist = playlist,
                        colorScheme = colorScheme,
                    ) {
                        NavigationState.navigateTo(localPlaylist = playlist.type)
                        PlaylistAlbumState.selectedLocalPlaylist = playlist.type
                    }
                }

                if (sections.isEmpty()) {
                    item {
                        if (AuthState.isSignedIn) {
                            LoadingItem(colorScheme)
                        } else {
                            SignInItem(colorScheme)
                        }
                    }
                } else if (filteredItems.isEmpty() && searchQuery.isNotEmpty()) {
                    item {
                        EmptySearchItem(searchQuery, colorScheme)
                    }
                } else {
                    items(filteredItems.withStableKeys(), key = { it.first }) { (_, item) ->
                        YTListItem(item, colorScheme) {
                            if (item is SongItem) PlayerState.playTrack(item)
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 180.dp),
                modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
                contentPadding = PaddingValues(bottom = 100.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                items(autoPlaylists, key = { it.type }) { playlist ->
                    AutoPlaylistGridItem(
                        playlist = playlist,
                        colorScheme = colorScheme,
                    ) {
                        NavigationState.navigateTo(localPlaylist = playlist.type)
                        PlaylistAlbumState.selectedLocalPlaylist = playlist.type
                    }
                }

                if (sections.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        if (AuthState.isSignedIn) {
                            LoadingItem(colorScheme)
                        } else {
                            SignInItem(colorScheme)
                        }
                    }
                } else if (filteredItems.isEmpty() && searchQuery.isNotEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptySearchItem(searchQuery, colorScheme)
                    }
                } else {
                    items(filteredItems.withStableKeys(), key = { it.first }) { (_, item) ->
                        YTGridItem(item, colorScheme, Modifier.fillMaxWidth()) {
                            if (item is SongItem) PlayerState.playTrack(item)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryPlaylistsContent(
    viewType: LibraryViewType,
    sortType: LibrarySortType,
    searchQuery: String,
    sections: Map<String, List<YTItem>>,
    colorScheme: ColorScheme,
) {
    val autoPlaylists = getAutoPlaylists()
    // Filter out YTM auto playlists to avoid duplicates with local auto-playlist entries.
    val playlists =
        sections.values
            .flatten()
            .filterIsInstance<PlaylistItem>()
            .filterNot { it.isHiddenLibraryPlaylist() }
    val sortedPlaylists = sortPlaylists(playlists, sortType)
    val filteredPlaylists =
        if (searchQuery.isEmpty()) {
            sortedPlaylists
        } else {
            sortedPlaylists.filter { it.title.contains(searchQuery, ignoreCase = true) }
        }

    if (viewType == LibraryViewType.LIST) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            contentPadding = PaddingValues(bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(autoPlaylists, key = { it.type }) { playlist ->
                AutoPlaylistListItem(playlist, colorScheme) {
                    NavigationState.navigateTo(localPlaylist = playlist.type)
                    PlaylistAlbumState.selectedLocalPlaylist = playlist.type
                }
            }

            items(filteredPlaylists.withStableKeys(), key = { it.first }) { (_, playlist) ->
                YTListItem(playlist, colorScheme) {
                    PlaylistAlbumState.fetchPlaylistData(playlist.id, playlist.thumbnail)
                }
            }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 180.dp),
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            contentPadding = PaddingValues(bottom = 100.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            items(autoPlaylists, key = { it.type }) { playlist ->
                AutoPlaylistGridItem(playlist, colorScheme) {
                    PlaylistAlbumState.selectedLocalPlaylist = playlist.type
                }
            }

            items(filteredPlaylists.withStableKeys(), key = { it.first }) { (_, playlist) ->
                YTGridItem(playlist, colorScheme, Modifier.fillMaxWidth()) {
                    PlaylistAlbumState.fetchPlaylistData(playlist.id, playlist.thumbnail)
                }
            }
        }
    }
}

private fun PlaylistItem.isHiddenLibraryPlaylist(): Boolean =
    id.equals("LM", ignoreCase = true) ||
        id.equals("VLLM", ignoreCase = true) ||
        id.startsWith("LM:") ||
        id.equals("RDPN", ignoreCase = true) ||
        id.equals("VLRDPN", ignoreCase = true) ||
        id.equals("SE", ignoreCase = true) ||
        id.equals("VLSE", ignoreCase = true) ||
        title.equals("Liked Music", ignoreCase = true) ||
        title.equals("New Episodes", ignoreCase = true) ||
        title.equals("Episodes for Later", ignoreCase = true)

@Composable
private fun LibrarySongsContent(
    viewType: LibraryViewType,
    sortType: LibrarySortType,
    searchQuery: String,
    sections: Map<String, List<YTItem>>,
    colorScheme: ColorScheme,
) {
    val songs = sections.values.flatten().filterIsInstance<SongItem>()
    val sortedSongs = sortSongs(songs, sortType)
    val filteredSongs =
        if (searchQuery.isEmpty()) {
            sortedSongs
        } else {
            sortedSongs.filter { it.title.contains(searchQuery, ignoreCase = true) }
        }

    if (viewType == LibraryViewType.LIST) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            contentPadding = PaddingValues(bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(filteredSongs.withStableKeys(), key = { it.first }) { (_, song) ->
                YTListItem(song, colorScheme) { PlayerState.playTrack(song) }
            }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 180.dp),
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            contentPadding = PaddingValues(bottom = 100.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            items(filteredSongs.withStableKeys(), key = { it.first }) { (_, song) ->
                YTGridItem(song, colorScheme, Modifier.fillMaxWidth()) { PlayerState.playTrack(song) }
            }
        }
    }
}

@Composable
private fun LibraryArtistsContent(
    viewType: LibraryViewType,
    sortType: LibrarySortType,
    searchQuery: String,
    sections: Map<String, List<YTItem>>,
    colorScheme: ColorScheme,
) {
    val artists = sections.values.flatten().filterIsInstance<ArtistItem>()
    val sortedArtists = sortArtists(artists, sortType)
    val filteredArtists =
        if (searchQuery.isEmpty()) {
            sortedArtists
        } else {
            sortedArtists.filter { it.title.contains(searchQuery, ignoreCase = true) }
        }

    if (viewType == LibraryViewType.LIST) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            contentPadding = PaddingValues(bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(filteredArtists.withStableKeys(), key = { it.first }) { (_, artist) ->
                YTListItem(artist, colorScheme) {
                    ArtistState.fetchArtistData(artist.id)
                }
            }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 180.dp),
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            contentPadding = PaddingValues(bottom = 100.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            items(filteredArtists.withStableKeys(), key = { it.first }) { (_, artist) ->
                YTGridItem(artist, colorScheme, Modifier.fillMaxWidth()) {
                    ArtistState.fetchArtistData(artist.id)
                }
            }
        }
    }
}

@Composable
private fun LibraryAlbumsContent(
    viewType: LibraryViewType,
    sortType: LibrarySortType,
    searchQuery: String,
    sections: Map<String, List<YTItem>>,
    colorScheme: ColorScheme,
) {
    val likedAlbums = AlbumLikeState.getLikedAlbums()
    val albums = sections.values.flatten().filterIsInstance<AlbumItem>()

    val allAlbums = (likedAlbums + albums).distinctBy { it.id }
    val sortedAlbums = sortAlbums(allAlbums, sortType)
    val filteredAlbums =
        if (searchQuery.isEmpty()) {
            sortedAlbums
        } else {
            sortedAlbums.filter { it.title.contains(searchQuery, ignoreCase = true) }
        }

    if (viewType == LibraryViewType.LIST) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            contentPadding = PaddingValues(bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(filteredAlbums.withStableKeys(), key = { it.first }) { (_, album) ->
                AlbumListItem(
                    album = album,
                    isLiked = AlbumLikeState.isAlbumLiked(album.id),
                    colorScheme = colorScheme,
                ) {
                    val browseId = album.playlistId ?: album.id
                    PlaylistAlbumState.selectedAlbumIdSetter = browseId
                    PlaylistAlbumState.fetchAlbumData(browseId)
                }
            }
        }
    } else {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 180.dp),
            modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp),
            contentPadding = PaddingValues(bottom = 100.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            items(filteredAlbums.withStableKeys(), key = { it.first }) { (_, album) ->
                AlbumGridItem(
                    album = album,
                    isLiked = AlbumLikeState.isAlbumLiked(album.id),
                    colorScheme = colorScheme,
                ) {
                    val browseId = album.playlistId ?: album.id
                    PlaylistAlbumState.selectedAlbumIdSetter = browseId
                    PlaylistAlbumState.fetchAlbumData(browseId)
                }
            }
        }
    }
}

@Composable
private fun LibraryPodcastsContent(
    viewType: LibraryViewType,
    sortType: LibrarySortType,
    searchQuery: String,
    sections: Map<String, List<YTItem>>,
    colorScheme: ColorScheme,
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                MetrolistIcons.Outlined.Podcasts,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = colorScheme.onSurfaceVariant.copy(alpha = 0.3f),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                "Podcasts coming soon",
                style = MaterialTheme.typography.titleMedium,
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun AutoPlaylistListItem(
    playlist: AutoPlaylist,
    colorScheme: ColorScheme,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { onClick() }
                .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(playlist.iconBackground()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                playlist.icon,
                null,
                modifier = Modifier.size(28.dp),
                tint = playlist.iconTint(),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                playlist.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                playlist.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AutoPlaylistGridItem(
    playlist: AutoPlaylist,
    colorScheme: ColorScheme,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .width(160.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onClick() }
                .padding(bottom = 8.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(playlist.iconBackground()),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                playlist.icon,
                null,
                modifier = Modifier.size(56.dp),
                tint = playlist.iconTint(),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            playlist.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            playlist.subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AlbumListItem(
    album: AlbumItem,
    isLiked: Boolean,
    colorScheme: ColorScheme,
    onClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable { onClick() }
                .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.size(56.dp)) {
            com.metrolist.desktop.ui.components.AsyncImage(
                url = album.thumbnail ?: "",
                modifier =
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(8.dp)),
            )

            if (isLiked) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(16.dp)
                            .background(colorScheme.error, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        MetrolistIcons.Filled.Favorite,
                        contentDescription = "Liked",
                        modifier = Modifier.size(10.dp),
                        tint = Color.White,
                    )
                }
            }
        }

        Spacer(Modifier.width(16.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                album.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                album.artists.joinToString { it.name },
                style = MaterialTheme.typography.bodySmall,
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AlbumGridItem(
    album: AlbumItem,
    isLiked: Boolean,
    colorScheme: ColorScheme,
    onClick: () -> Unit,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onClick() }
                .padding(8.dp),
        horizontalAlignment = Alignment.Start,
    ) {
        Box(modifier = Modifier.fillMaxWidth().aspectRatio(1f)) {
            com.metrolist.desktop.ui.components.AsyncImage(
                url = album.thumbnail ?: "",
                modifier =
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp)),
            )

            if (isLiked) {
                Box(
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .size(20.dp)
                            .background(colorScheme.error, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        MetrolistIcons.Filled.Favorite,
                        contentDescription = "Liked",
                        modifier = Modifier.size(12.dp),
                        tint = Color.White,
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            album.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Text(
            album.artists.joinToString { it.name },
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun getAutoPlaylists(): List<AutoPlaylist> {
    val colorScheme = MaterialTheme.colorScheme
    return listOfNotNull(
        if (Settings.shared.showLikedPlaylist) {
            AutoPlaylist(
                type = "liked",
                title = "Liked Songs",
                subtitle = "${PlayerState.likedSongs.size} songs",
                icon = MetrolistIcons.Outlined.FavoriteBorder,
                // Match Android: use secondary container color for all auto-playlist thumbnails
                iconTint = { colorScheme.onSecondaryContainer },
                iconBackground = { colorScheme.secondaryContainer },
                route = "auto_playlist/liked",
            )
        } else {
            null
        },
        if (Settings.shared.showDownloadedPlaylist) {
            AutoPlaylist(
                type = "downloaded",
                title = "Downloaded",
                subtitle = "Offline songs",
                icon = MetrolistIcons.Outlined.Download,
                iconTint = { colorScheme.onSecondaryContainer },
                iconBackground = { colorScheme.secondaryContainer },
                route = "auto_playlist/downloaded",
            )
        } else {
            null
        },
        if (Settings.shared.showTopPlaylist) {
            AutoPlaylist(
                type = "top50",
                title = "My Top 50",
                subtitle = "${PlayerState.topSongs.size} songs",
                icon = MetrolistIcons.AutoMirrored.Outlined.TrendingUp,
                iconTint = { colorScheme.onSecondaryContainer },
                iconBackground = { colorScheme.secondaryContainer },
                route = "top_playlist/50",
            )
        } else {
            null
        },
        if (Settings.shared.showUploadedPlaylist) {
            AutoPlaylist(
                type = "uploaded",
                title = "Uploaded",
                subtitle = "Your uploaded songs",
                icon = MetrolistIcons.Outlined.CloudUpload,
                iconTint = { colorScheme.onSecondaryContainer },
                iconBackground = { colorScheme.secondaryContainer },
                route = "auto_playlist/uploaded",
            )
        } else {
            null
        },
        if (Settings.shared.showCachedPlaylist) {
            AutoPlaylist(
                type = "cached",
                title = "Cached",
                subtitle = "Cached songs",
                icon = MetrolistIcons.Outlined.Storage,
                iconTint = { colorScheme.onSecondaryContainer },
                iconBackground = { colorScheme.secondaryContainer },
                route = "cache_playlist/cached",
            )
        } else {
            null
        },
        if (Settings.shared.showLocalPlaylist) {
            AutoPlaylist(
                type = "device",
                title = "Device Files",
                subtitle = "Music on your PC",
                icon = MetrolistIcons.Outlined.LibraryMusic,
                iconTint = { colorScheme.onSecondaryContainer },
                iconBackground = { colorScheme.secondaryContainer },
                route = "auto_playlist/device",
            )
        } else {
            null
        },
    )
}

private fun getSortOptionsForFilter(filter: LibraryFilter): List<LibrarySortType> =
    when (filter) {
        LibraryFilter.PLAYLISTS -> {
            listOf(
                LibrarySortType.CREATE_DATE,
                LibrarySortType.NAME,
                LibrarySortType.LAST_UPDATED,
                LibrarySortType.SONG_COUNT,
            )
        }

        LibraryFilter.SONGS -> {
            listOf(
                LibrarySortType.CREATE_DATE,
                LibrarySortType.NAME,
                LibrarySortType.ARTIST,
            )
        }

        LibraryFilter.ARTISTS, LibraryFilter.ALBUMS -> {
            listOf(
                LibrarySortType.CREATE_DATE,
                LibrarySortType.NAME,
            )
        }

        else -> {
            listOf(LibrarySortType.CREATE_DATE, LibrarySortType.NAME)
        }
    }

private fun sortPlaylists(
    playlists: List<PlaylistItem>,
    sortType: LibrarySortType,
): List<PlaylistItem> =
    when (sortType) {
        LibrarySortType.NAME -> {
            playlists.sortedBy { it.title }
        }

        LibrarySortType.SONG_COUNT -> {
            playlists.sortedByDescending {
                it.songCount?.toIntOrNull() ?: 0
            }
        }

        LibrarySortType.LAST_UPDATED, LibrarySortType.CREATE_DATE -> {
            playlists.reversed()
        }

        else -> {
            playlists
        }
    }

private fun sortSongs(
    songs: List<SongItem>,
    sortType: LibrarySortType,
): List<SongItem> =
    when (sortType) {
        LibrarySortType.NAME -> songs.sortedBy { it.title }
        LibrarySortType.ARTIST -> songs.sortedBy { it.artists.firstOrNull()?.name ?: "" }
        LibrarySortType.CREATE_DATE -> songs.reversed()
        else -> songs
    }

private fun sortArtists(
    artists: List<ArtistItem>,
    sortType: LibrarySortType,
): List<ArtistItem> =
    when (sortType) {
        LibrarySortType.NAME -> artists.sortedBy { it.title }
        LibrarySortType.CREATE_DATE -> artists.reversed()
        else -> artists
    }

private fun sortAlbums(
    albums: List<AlbumItem>,
    sortType: LibrarySortType,
): List<AlbumItem> =
    when (sortType) {
        LibrarySortType.NAME -> albums.sortedBy { it.title }
        LibrarySortType.ARTIST -> albums.sortedBy { it.artists.firstOrNull()?.name ?: "" }
        LibrarySortType.CREATE_DATE -> albums.reversed()
        else -> albums
    }

private val LibrarySortType.displayName: String
    get() =
        when (this) {
            LibrarySortType.CREATE_DATE -> "Recently Added"
            LibrarySortType.NAME -> "Name"
            LibrarySortType.LAST_UPDATED -> "Recently Played"
            LibrarySortType.SONG_COUNT -> "Song Count"
            LibrarySortType.ARTIST -> "Artist"
        }

@Composable
private fun ViewTypeButton(
    selected: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    colorScheme: ColorScheme,
) {
    Surface(
        onClick = onClick,
        color = if (selected) colorScheme.primary else Color.Transparent,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.size(32.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                null,
                modifier = Modifier.size(18.dp),
                tint = if (selected) colorScheme.onPrimary else colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun LoadingItem(colorScheme: ColorScheme) {
    ContainedLoadingIndicator(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
    )
}

@Composable
private fun SignInItem(colorScheme: ColorScheme) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                MetrolistIcons.Outlined.AccountCircle,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            )
            Spacer(Modifier.height(12.dp))
            Text("Sign in to see your library", color = colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(12.dp))
            Button(onClick = { UiState.showSignIn = true }) {
                Text("Sign in")
            }
        }
    }
}

@Composable
private fun EmptySearchItem(
    query: String,
    colorScheme: ColorScheme,
) {
    Box(
        modifier = Modifier.fillMaxWidth().padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            "No items found for \"$query\"",
            style = MaterialTheme.typography.bodyLarge,
            color = colorScheme.onSurfaceVariant,
        )
    }
}
private fun <T : YTItem> List<T>.withStableKeys(): List<Pair<String, T>> {
    val occurrences = mutableMapOf<String, Int>()
    return map { item ->
        val identity = "${item::class.simpleName}_${item.id}"
        val occurrence = occurrences.getOrDefault(identity, 0)
        occurrences[identity] = occurrence + 1
        "${identity}_$occurrence" to item
    }
}
