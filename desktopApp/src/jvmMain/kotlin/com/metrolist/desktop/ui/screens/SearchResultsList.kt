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
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.album
import com.metrolist.shared.generated.resources.albums
import com.metrolist.shared.generated.resources.artist
import com.metrolist.shared.generated.resources.artist_monthly_audience
import com.metrolist.shared.generated.resources.artists
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.clear
import com.metrolist.shared.generated.resources.clear_recent_from_searches_question
import com.metrolist.shared.generated.resources.clear_recent_searches_question
import com.metrolist.shared.generated.resources.delete
import com.metrolist.shared.generated.resources.delete_all_recent_from_searches_question
import com.metrolist.shared.generated.resources.delete_all_recent_searches_question
import com.metrolist.shared.generated.resources.episode
import com.metrolist.shared.generated.resources.filter_all
import com.metrolist.shared.generated.resources.filter_community_playlists
import com.metrolist.shared.generated.resources.filter_featured_playlists
import com.metrolist.shared.generated.resources.filter_videos
import com.metrolist.shared.generated.resources.mix
import com.metrolist.shared.generated.resources.more
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.playlist
import com.metrolist.shared.generated.resources.playlists
import com.metrolist.shared.generated.resources.podcast
import com.metrolist.shared.generated.resources.podcasts
import com.metrolist.shared.generated.resources.profiles
import com.metrolist.shared.generated.resources.recent_from_searches
import com.metrolist.shared.generated.resources.recent_searches
import com.metrolist.shared.generated.resources.recommended
import com.metrolist.shared.generated.resources.remove_from_recent_question
import com.metrolist.shared.generated.resources.remove_recent_search_action
import com.metrolist.shared.generated.resources.remove_recent_search_description
import com.metrolist.shared.generated.resources.remove_recent_search_item_action
import com.metrolist.shared.generated.resources.remove_recent_search_item_description
import com.metrolist.shared.generated.resources.remove_recent_search_question
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.search_clear_all
import com.metrolist.shared.generated.resources.search_no_results
import com.metrolist.shared.generated.resources.search_placeholder
import com.metrolist.shared.generated.resources.search_songs_artists_podcasts
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.songs
import com.metrolist.shared.generated.resources.suggestions
import com.metrolist.shared.generated.resources.top_results
import com.metrolist.shared.generated.resources.track
import com.metrolist.shared.generated.resources.use_suggestion
import com.metrolist.shared.generated.resources.voice_search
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
private fun SearchUiState.toSharedText(): SearchContentText {
    val clearText = stringResource(Res.string.clear)
    val removeRecentSearchDescFmt = stringResource(Res.string.remove_recent_search_description)
    val removeRecentItemDescFmt = stringResource(Res.string.remove_recent_search_item_description)
    return SearchContentText(
        search = stringResource(Res.string.search),
        suggestions = stringResource(Res.string.suggestions),
        recommended = stringResource(Res.string.recommended),
        recentSearches = stringResource(Res.string.recent_searches),
        recentFromSearches = stringResource(Res.string.recent_from_searches),
        clear = clearText,
        clearHistory = stringResource(Res.string.search_clear_all),
        useSearchText = stringResource(Res.string.more),
        startTypingToSearch = stringResource(Res.string.search_placeholder),
        noResultsFound = stringResource(Res.string.search_no_results),
        filterAll = stringResource(Res.string.filter_all),
        filterSongs = stringResource(Res.string.songs),
        filterAlbums = stringResource(Res.string.albums),
        filterArtists = stringResource(Res.string.artists),
        filterPlaylists = stringResource(Res.string.playlists),
        filterVideos = stringResource(Res.string.filter_videos),
        filterPodcasts = stringResource(Res.string.podcasts),
        filterFeaturedPlaylists = stringResource(Res.string.filter_featured_playlists),
        filterCommunityPlaylists = stringResource(Res.string.filter_community_playlists),
        filterProfiles = stringResource(Res.string.profiles),
        topResults = stringResource(Res.string.top_results),
        moreOptions = stringResource(Res.string.more_options),
        clearSection = { title -> "$clearText $title" },
        removeRecentSearchQuestion = stringResource(Res.string.remove_recent_search_question),
        removeRecentSearchDescription = { item -> String.format(removeRecentSearchDescFmt, item) },
        removeFromRecentQuestion = stringResource(Res.string.remove_from_recent_question),
        removeRecentItemDescription = { title -> String.format(removeRecentItemDescFmt, title) },
        clearRecentSearchesQuestion = stringResource(Res.string.clear_recent_searches_question),
        deleteAllRecentSearchesQuestion = stringResource(Res.string.delete_all_recent_searches_question),
        clearRecentFromSearchesQuestion = stringResource(Res.string.clear_recent_from_searches_question),
        deleteAllRecentFromSearchesQuestion = stringResource(Res.string.delete_all_recent_from_searches_question),
        removeRecentSearchAction = stringResource(Res.string.remove_recent_search_action),
        removeRecentSearchItemAction = stringResource(Res.string.remove_recent_search_item_action),
        delete = stringResource(Res.string.delete),
        cancel = stringResource(Res.string.cancel),
        useSuggestion = stringResource(Res.string.use_suggestion),
        shuffle = stringResource(Res.string.shuffle),
        mix = stringResource(Res.string.mix),
        track = stringResource(Res.string.track),
        album = stringResource(Res.string.album),
        artist = stringResource(Res.string.artist),
        playlist = stringResource(Res.string.playlist),
        podcast = stringResource(Res.string.podcast),
        episode = stringResource(Res.string.episode),
        monthlyAudience = stringResource(Res.string.artist_monthly_audience),
        play = stringResource(Res.string.play),
        save = stringResource(Res.string.save),
    )
}

@Composable
private fun SearchUiState.toSharedScreenText(): SearchScreenText =
    SearchScreenText(
        contentText = toSharedText(),
        searchPlaceholder = stringResource(Res.string.search_songs_artists_podcasts),
        back = stringResource(Res.string.back),
        clear = stringResource(Res.string.clear),
        microphoneContentDescription = stringResource(Res.string.voice_search),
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
