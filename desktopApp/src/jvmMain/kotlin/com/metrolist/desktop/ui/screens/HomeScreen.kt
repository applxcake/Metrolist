package com.metrolist.desktop.ui.screens

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.BrowseState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.ui.components.ChipShelf
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.screens.HomeContent
import com.metrolist.shared.ui.screens.homeContentText
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun HomeScreen() {
    val uiState = HomeState.uiState
    val listState = rememberLazyListState()

    if (uiState.isLoading && uiState.hasNoHomeContent()) {
        LoadingScreen()
        return
    }

    LaunchedEffect(listState) {
        snapshotFlow {
            if (listState.firstVisibleItemIndex > 0) {
                Int.MAX_VALUE
            } else {
                listState.firstVisibleItemScrollOffset
            }
        }.collect { ArtistState.topBarScrollOffset = it }
    }

    LaunchedEffect(listState, uiState.continuation) {
        snapshotFlow {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= info.totalItemsCount - 3
        }.distinctUntilChanged().collect { nearEnd ->
            if (nearEnd) HomeState.loadMoreSections()
        }
    }

    HomeContent(
        uiState = uiState,
        text = homeContentText(),
        onItemClick = ::openHomeItem,
        onItemLongClick = {},
        onArtistClick = ArtistState::fetchArtistData,
        onAlbumClick = PlaylistAlbumState::fetchAlbumData,
        isLandscape = true,
        listState = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 32.dp),
        header = {
            if (uiState.chips.isNotEmpty()) {
                item(key = "chips") {
                    ChipShelf(
                        options = uiState.chips,
                        selectedOption = uiState.selectedChip,
                        onSelectionChange = HomeState::toggleChip,
                        label = { it.title },
                    )
                }
            }
        },
    )
}

private fun openHomeItem(item: YTItem) {
    when (item) {
        is SongItem -> PlayerState.playTrack(item)
        is AlbumItem -> PlaylistAlbumState.fetchAlbumData(item.id)
        is ArtistItem -> ArtistState.fetchArtistData(item.id)
        is PlaylistItem -> PlaylistAlbumState.fetchPlaylistData(item.id, item.thumbnail)
        is BrowseItem -> BrowseState.fetchBrowseData(item.id, item.params, item.title)
        is PodcastItem -> PodcastState.fetch(item.id)
        is EpisodeItem -> PlayerState.playTrack(item.toSongItem())
    }
}
