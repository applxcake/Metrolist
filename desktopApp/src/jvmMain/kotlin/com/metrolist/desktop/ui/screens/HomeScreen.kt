/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.BrowseState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.ui.components.ChipsRow
import com.metrolist.desktop.ui.components.NavigationTitleWithCarousel
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.album_charts
import com.metrolist.shared.generated.resources.browse
import com.metrolist.shared.generated.resources.charts
import com.metrolist.shared.generated.resources.editorial_playlists
import com.metrolist.shared.generated.resources.mood_and_genres
import com.metrolist.shared.generated.resources.new_releases
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.podcasts_for_you
import com.metrolist.shared.generated.resources.recap_playlists
import com.metrolist.shared.generated.resources.similar_to
import com.metrolist.shared.generated.resources.speed_dial
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.previewAspectRatio
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.screens.HomeContent
import com.metrolist.shared.ui.screens.HomeContentText
import com.metrolist.shared.ui.screens.HomeShelf
import com.metrolist.shared.ui.screens.HomeShelfStyle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun HomeScreen(colorScheme: ColorScheme) {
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

    val text =
        HomeContentText(
            moodsAndGenres = stringResource(Res.string.mood_and_genres),
            speedDial = stringResource(Res.string.speed_dial),
            newReleases = stringResource(Res.string.new_releases),
            similarTo = stringResource(Res.string.similar_to),
            podcastsForYou = stringResource(Res.string.podcasts_for_you),
            charts = stringResource(Res.string.charts),
            albumCharts = stringResource(Res.string.album_charts),
            editorialPlaylists = stringResource(Res.string.editorial_playlists),
            recapPlaylists = stringResource(Res.string.recap_playlists),
            browse = stringResource(Res.string.browse),
            seeAll = stringResource(Res.string.next), // Desktop uses "Next" for see all carousel?
            shuffle = "Shuffle", // TODO: localize
            playAll = "Play all",
        )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth > 840.dp

        HomeContent(
            uiState = uiState,
            text = text,
            onItemClick = { item -> openHomeItem(item, emptyList()) },
            onItemLongClick = { /* context menu handled by items? */ },
            onNavigateToBrowse = { id, params, title -> BrowseState.fetchBrowseData(id, params, title) },
            onNavigateToHomeSection = { _, _ -> },
            onArtistClick = { artistId -> ArtistState.fetchArtistData(artistId) },
            onAlbumClick = { albumId -> PlaylistAlbumState.fetchAlbumData(albumId) },
            isLandscape = true,
            listState = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp),
            shelfContent = { shelf ->
                when (shelf.style) {
                    HomeShelfStyle.CAROUSEL,
                    HomeShelfStyle.ALBUM_CAROUSEL,
                    HomeShelfStyle.SIMILAR_TO,
                    -> {
                        DesktopCarouselShelf(
                            shelf = shelf,
                            colorScheme = colorScheme,
                            onItemClick = { item -> openHomeItem(item, emptyList()) },
                            onNavigateToBrowse = { id, params, title -> BrowseState.fetchBrowseData(id, params, title) },
                            onArtistClick = { artistId -> ArtistState.fetchArtistData(artistId) },
                            onAlbumClick = { albumId -> PlaylistAlbumState.fetchAlbumData(albumId) },
                        )
                        true
                    }

                    else -> {
                        false
                    }
                }
            },
            header = {
                if (uiState.chips.isNotEmpty()) {
                    item(key = "chips") {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                            Box(modifier = if (isWide) Modifier.widthIn(max = 1400.dp).fillMaxWidth() else Modifier.fillMaxWidth()) {
                                ChipsRow(
                                    chips = uiState.chips.map { it to it.title },
                                    currentValue = uiState.selectedChip,
                                    onValueUpdate = HomeState::toggleChip,
                                )
                            }
                        }
                    }
                }
            },
        )
    }
}

@Composable
private fun DesktopCarouselShelf(
    shelf: HomeShelf,
    colorScheme: ColorScheme,
    onItemClick: (YTItem) -> Unit,
    onNavigateToBrowse: (String, String?, String) -> Unit,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
) {
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val visibleItemCount = remember { 4 }

    Column(Modifier.fillMaxWidth()) {
        NavigationTitleWithCarousel(
            title = shelf.title,
            onClick =
                shelf.browseId?.let { browseId ->
                    { onNavigateToBrowse(browseId, shelf.params, shelf.title) }
                },
            onPrevious = {
                scope.launch {
                    listState.animateScrollToItem(
                        (listState.firstVisibleItemIndex - visibleItemCount).coerceAtLeast(0),
                    )
                }
            },
            onNext = {
                scope.launch {
                    listState.animateScrollToItem(
                        (listState.firstVisibleItemIndex + visibleItemCount).coerceAtMost(shelf.items.size - 1),
                    )
                }
            },
        )

        Spacer(Modifier.height(8.dp))

        LazyRow(
            state = listState,
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(shelf.items, key = { index, item -> "${shelf.key}_${item.id}_$index" }) { _, item: YTItem ->
                val aspectRatio = (item as? SongItem)?.previewAspectRatio ?: 1f
                val itemWidth = if (aspectRatio != 1f) 410.dp else 240.dp
                val imageSize = 230.dp

                Box(Modifier.width(itemWidth)) {
                    YTGridItem(
                        item = item,
                        onClick = { onItemClick(item) },
                        onArtistClick = onArtistClick,
                        onAlbumClick = onAlbumClick,
                        imageSize = imageSize,
                        clickableMetadata = true,
                    )
                }
            }
        }
    }
}

private fun openHomeItem(
    item: YTItem,
    songs: List<SongItem>,
) {
    when (item) {
        is SongItem -> PlayerState.playTrack(item, songs.ifEmpty { null })
        is AlbumItem -> PlaylistAlbumState.fetchAlbumData(item.id)
        is ArtistItem -> ArtistState.fetchArtistData(item.id)
        is PlaylistItem -> PlaylistAlbumState.fetchPlaylistData(item.id, item.thumbnail)
        is BrowseItem -> BrowseState.fetchBrowseData(item.id, item.params, item.title)
        is PodcastItem -> PodcastState.fetch(item.id)
        is EpisodeItem -> PlayerState.playTrack(item.toSongItem())
    }
}
