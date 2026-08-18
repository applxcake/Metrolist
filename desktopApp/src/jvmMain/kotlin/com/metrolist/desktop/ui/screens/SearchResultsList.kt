/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.generated.resources.Res
import com.metrolist.desktop.generated.resources.cd_more
import com.metrolist.desktop.generated.resources.library_filter_albums
import com.metrolist.desktop.generated.resources.library_filter_artists
import com.metrolist.desktop.generated.resources.library_filter_playlists
import com.metrolist.desktop.generated.resources.library_filter_podcasts
import com.metrolist.desktop.generated.resources.recommended
import com.metrolist.desktop.generated.resources.search_clear
import com.metrolist.desktop.generated.resources.search_clear_all
import com.metrolist.desktop.generated.resources.search_label
import com.metrolist.desktop.generated.resources.search_placeholder
import com.metrolist.desktop.generated.resources.search_recent
import com.metrolist.desktop.generated.resources.search_suggestions
import com.metrolist.desktop.generated.resources.songs
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.state.SearchState
import com.metrolist.desktop.ui.components.AlbumContextMenu
import com.metrolist.desktop.ui.components.ArtistContextMenu
import com.metrolist.desktop.ui.components.EpisodeContextMenu
import com.metrolist.desktop.ui.components.PlaylistContextMenu
import com.metrolist.desktop.ui.components.PodcastContextMenu
import com.metrolist.desktop.ui.components.SongContextMenu
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.ui.screens.SearchContentText
import com.metrolist.shared.ui.screens.SearchScreen
import com.metrolist.shared.ui.screens.SearchScreenText
import com.metrolist.shared.viewmodels.SearchViewModel.SearchUiState
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
private fun SearchUiState.toSharedText(): SearchContentText =
    SearchContentText(
        search = stringResource(Res.string.search_label),
        suggestions = stringResource(Res.string.search_suggestions),
        recommended = stringResource(Res.string.recommended),
        recentSearches = stringResource(Res.string.search_recent),
        recentFromSearches = "Recent from searches",
        clear = stringResource(Res.string.search_clear),
        clearHistory = stringResource(Res.string.search_clear_all),
        useSearchText = stringResource(Res.string.cd_more),
        startTypingToSearch = stringResource(Res.string.search_placeholder),
        noResultsFound = "No results found",
        filterAll = "All",
        filterSongs = stringResource(Res.string.songs),
        filterAlbums = stringResource(Res.string.library_filter_albums),
        filterArtists = stringResource(Res.string.library_filter_artists),
        filterPlaylists = stringResource(Res.string.library_filter_playlists),
        filterVideos = "Videos",
        filterPodcasts = stringResource(Res.string.library_filter_podcasts),
        filterFeaturedPlaylists = "Featured playlists",
        filterCommunityPlaylists = "Community playlists",
        filterProfiles = "Profiles",
        topResults = "Top results",
        moreOptions = "More options",
        clearSection = { title -> "Clear $title" },
        removeRecentSearchQuestion = "Remove recent search?",
        removeRecentSearchDescription = { item -> "Remove \"$item\" from recent searches?" },
        removeFromRecentQuestion = "Remove from recent?",
        removeRecentItemDescription = { title -> "Remove \"$title\" from recent from searches?" },
        clearRecentSearchesQuestion = "Clear recent searches?",
        deleteAllRecentSearchesQuestion = "Delete all recent searches?",
        clearRecentFromSearchesQuestion = "Clear recent from searches?",
        deleteAllRecentFromSearchesQuestion = "Delete all songs from recent from searches?",
        removeRecentSearchAction = "Remove recent search",
        removeRecentSearchItemAction = "Remove from recent searches",
        delete = "Delete",
        cancel = "Cancel",
        useSuggestion = "Use suggestion",
        shuffle = "Shuffle",
        mix = "Mix",
        track = "Track",
        album = "Album",
        artist = "Artist",
        playlist = "Playlist",
        podcast = "Podcast",
        episode = "Episode",
        monthlyAudience = "monthly audience",
        play = "Play",
        save = "Save",
    )

@Composable
private fun SearchUiState.toSharedScreenText(): SearchScreenText =
    SearchScreenText(
        contentText = toSharedText(),
        searchPlaceholder = stringResource(Res.string.search_placeholder),
        back = "Back",
        clear = stringResource(Res.string.search_clear),
        microphoneContentDescription = "Voice search",
    )

@Composable
fun SearchResultsList(
    colorScheme: ColorScheme,
    onBack: () -> Unit,
) {
    val uiState = SearchState.uiState
    var selectedItemForMenu by remember { mutableStateOf<YTItem?>(null) }
    var menuOffset by remember { mutableStateOf(DpOffset.Zero) }
    val density = LocalDensity.current

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            if (event.type == PointerEventType.Press) {
                                val position = event.changes.first().position
                                menuOffset = with(density) { DpOffset(position.x.toDp(), position.y.toDp()) }
                            }
                        }
                    }
                },
    ) {
        SearchScreen(
            uiState = uiState,
            text = uiState.toSharedScreenText(),
            onQueryChange = { SearchState.onQueryChange(it) },
            onSearch = { SearchState.search(it) },
            onBack = onBack,
            onItemClick = { item ->
                openSearchItem(item, emptyList())
            },
            onItemLongClick = { item ->
                selectedItemForMenu = item
            },
            onHistoryItemClick = { query ->
                SearchState.search(query)
            },
            onHistoryItemInsert = { query ->
                SearchState.onQueryChange(query)
            },
            onClearHistory = {
                SearchState.clearSearchHistory()
            },
            onFilterSelected = { filter ->
                SearchState.updateSearchFilter(filter)
            },
            onLoadMore = {
                SearchState.loadMoreFilteredResults()
            },
            onArtistClick = { artistId ->
                ArtistState.fetchArtistData(artistId)
            },
            onAlbumClick = { albumId ->
                PlaylistAlbumState.fetchAlbumData(albumId)
            },
            onShuffleClick = { item ->
                if (item is ArtistItem) {
                    com.metrolist.desktop.state.AppState.scope.launch {
                        com.metrolist.shared.state.GlobalYouTubeRepository.instance
                            .getArtistSongs(
                                item.id,
                            ).shuffled()
                            .takeIf { it.isNotEmpty() }
                            ?.let {
                                PlayerState.playTrack(it.first(), it)
                            }
                    }
                }
            },
            onMixClick = { item ->
                if (item is ArtistItem) {
                    com.metrolist.desktop.state.AppState.scope.launch {
                        com.metrolist.shared.state.GlobalYouTubeRepository.instance
                            .startArtistRadio(
                                item.id,
                            ).takeIf { it.isNotEmpty() }
                            ?.let {
                                PlayerState.playTrack(it.first(), it)
                            }
                    }
                }
            },
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
            showSearchBar = false,
        )

        selectedItemForMenu?.let { item ->
            when (item) {
                is SongItem -> {
                    SongContextMenu(
                        song = item,
                        expanded = true,
                        offset = menuOffset,
                        onDismiss = { selectedItemForMenu = null },
                    )
                }

                is AlbumItem -> {
                    AlbumContextMenu(
                        album = item,
                        expanded = true,
                        offset = menuOffset,
                        onDismiss = { selectedItemForMenu = null },
                    )
                }

                is ArtistItem -> {
                    ArtistContextMenu(
                        artist = item,
                        expanded = true,
                        offset = menuOffset,
                        onDismiss = { selectedItemForMenu = null },
                    )
                }

                is PlaylistItem -> {
                    PlaylistContextMenu(
                        playlist = item,
                        expanded = true,
                        offset = menuOffset,
                        onDismiss = { selectedItemForMenu = null },
                    )
                }

                is PodcastItem -> {
                    PodcastContextMenu(
                        podcast = item,
                        expanded = true,
                        offset = menuOffset,
                        onDismiss = { selectedItemForMenu = null },
                    )
                }

                is EpisodeItem -> {
                    EpisodeContextMenu(
                        episode = item,
                        expanded = true,
                        offset = menuOffset,
                        onDismiss = { selectedItemForMenu = null },
                    )
                }

                else -> {
                    selectedItemForMenu = null
                }
            }
        }
    }
}

private fun openSearchItem(
    item: YTItem,
    songs: List<SongItem>,
) {
    when (item) {
        is SongItem -> PlayerState.playTrack(item, songs.ifEmpty { null })
        is EpisodeItem -> PlayerState.playTrack(item.toSongItem())
        is PodcastItem -> PodcastState.fetch(item.id)
        is AlbumItem -> PlaylistAlbumState.fetchAlbumData(item.id)
        is ArtistItem -> ArtistState.fetchArtistData(item.id)
        is PlaylistItem -> PlaylistAlbumState.fetchPlaylistData(item.id, item.thumbnail)
        else -> Unit
    }
}
