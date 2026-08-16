/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.metrolist.desktop.ui.components.ChipsRow
import com.metrolist.desktop.ui.components.NavigationTitle
import com.metrolist.desktop.ui.components.YTListItem
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.screens.SearchContent
import com.metrolist.shared.ui.screens.SearchContentText
import kotlinx.coroutines.flow.distinctUntilChanged
import org.jetbrains.compose.resources.stringResource

@Composable
private fun com.metrolist.shared.viewmodels.SearchViewModel.SearchUiState.toSharedText(): SearchContentText =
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
        track = "Track",
        album = "Album",
        artist = "Artist",
        playlist = "Playlist",
        podcast = "Podcast",
        episode = "Episode",
    )

@Composable
fun SearchResultsList(
    colorScheme: ColorScheme,
    onBack: () -> Unit,
) {
    val uiState = SearchState.uiState
    val lazyListState = rememberLazyListState()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(start = 24.dp, top = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilledTonalButton(
                onClick = onBack,
            ) {
                Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                Spacer(Modifier.padding(horizontal = 4.dp))
                Text("Back")
            }
        }

        SearchContent(
            uiState = uiState,
            text = uiState.toSharedText(),
            onItemClick = { item ->
                openSearchItem(item, emptyList())
            },
            onItemLongClick = { /* TODO */ },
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
            listState = lazyListState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(bottom = 32.dp),
        )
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
