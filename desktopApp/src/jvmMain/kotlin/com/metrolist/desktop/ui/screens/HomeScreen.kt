/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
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
import com.metrolist.shared.generated.resources.charts
import com.metrolist.shared.generated.resources.editorial_playlists
import com.metrolist.shared.generated.resources.forgotten_favorites
import com.metrolist.shared.generated.resources.home_unavailable
import com.metrolist.shared.generated.resources.jump_back_in
import com.metrolist.shared.generated.resources.keep_listening
import com.metrolist.shared.generated.resources.liked_songs
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.generated.resources.made_for_you
import com.metrolist.shared.generated.resources.mood_and_genres
import com.metrolist.shared.generated.resources.new_releases
import com.metrolist.shared.generated.resources.play_all
import com.metrolist.shared.generated.resources.podcasts_for_you
import com.metrolist.shared.generated.resources.quick_picks
import com.metrolist.shared.generated.resources.recap_playlists
import com.metrolist.shared.generated.resources.see_all
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.similar_to
import com.metrolist.shared.generated.resources.speed_dial
import com.metrolist.shared.generated.resources.try_again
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
import com.metrolist.shared.ui.components.GenreCard
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.ScrollableRowWithArrows
import com.metrolist.shared.ui.components.SectionTitle
import com.metrolist.shared.ui.components.SpeedDialGrid
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.components.YTListItem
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
            seeAll = stringResource(Res.string.see_all),
            shuffle = stringResource(Res.string.shuffle),
            playAll = stringResource(Res.string.play_all),
            keepListening = stringResource(Res.string.jump_back_in),
            quickPicks = stringResource(Res.string.made_for_you),
            forgottenFavorites = stringResource(Res.string.forgotten_favorites),
            loading = stringResource(Res.string.loading),
            tryAgain = stringResource(Res.string.try_again),
            homeUnavailable = stringResource(Res.string.home_unavailable),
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
                    HomeShelfStyle.SPEED_DIAL -> {
                        DesktopSpeedDialShelf(
                            shelf = shelf,
                            onItemClick = { item -> openHomeItem(item, emptyList()) },
                            isWide = isWide,
                        )
                        true
                    }

                    HomeShelfStyle.CAROUSEL,
                    HomeShelfStyle.ALBUM_CAROUSEL,
                    HomeShelfStyle.SIMILAR_TO,
                    HomeShelfStyle.SONG_GRID,
                    HomeShelfStyle.MOOD_AND_GENRES,
                    HomeShelfStyle.SONG_LIST,
                    -> {
                        DesktopSpotifyShelf(
                            shelf = shelf,
                            onItemClick = { item -> openHomeItem(item, emptyList()) },
                            onNavigateToBrowse = { id, params, title -> BrowseState.fetchBrowseData(id, params, title) },
                            onArtistClick = { artistId -> ArtistState.fetchArtistData(artistId) },
                            onAlbumClick = { albumId -> PlaylistAlbumState.fetchAlbumData(albumId) },
                            isWide = isWide,
                        )
                        true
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
private fun DesktopSpotifyShelf(
    shelf: HomeShelf,
    onItemClick: (YTItem) -> Unit,
    onNavigateToBrowse: (String, String?, String) -> Unit,
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    isWide: Boolean,
) {
    val horizontalPadding = if (isWide) 24.dp else 16.dp
    val cardWidth = if (isWide) 180.dp else 150.dp
    val imageSize = if (isWide) 180.dp else 150.dp
    val seeAllClick =
        shelf.browseId?.let { id -> { onNavigateToBrowse(id, shelf.params, shelf.title) } }

    when (shelf.style) {
        HomeShelfStyle.MOOD_AND_GENRES -> {
            Column(Modifier.fillMaxWidth()) {
                SectionTitle(
                    title = shelf.title,
                    isWide = isWide,
                    modifier = Modifier.padding(horizontal = horizontalPadding),
                    seeAllLabel = stringResource(Res.string.see_all),
                    onClick = seeAllClick,
                )
                Spacer(Modifier.height(8.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    maxItemsInEachRow = Int.MAX_VALUE,
                ) {
                    shelf.items.forEach { item ->
                        GenreCard(
                            title = item.title,
                            onClick = { onItemClick(item) },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.width(if (isWide) 300.dp else 180.dp),
                        )
                    }
                }
            }
        }

        HomeShelfStyle.SONG_LIST -> {
            Column(Modifier.fillMaxWidth()) {
                SectionTitle(
                    title = shelf.title,
                    isWide = isWide,
                    modifier = Modifier.padding(horizontal = horizontalPadding),
                    seeAllLabel = stringResource(Res.string.see_all),
                    onClick = seeAllClick,
                )
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    shelf.items.forEach { item ->
                        YTListItem(
                            item = item,
                            onClick = { onItemClick(item) },
                            onArtistClick = onArtistClick,
                            onAlbumClick = onAlbumClick,
                            clickableMetadata = isWide,
                        )
                    }
                }
            }
        }

        else -> {
            ScrollableRowWithArrows(
                title = shelf.title,
                isWide = isWide,
                seeAllLabel = stringResource(Res.string.see_all),
                onSeeAllClick = seeAllClick,
            ) { state ->
                LazyRow(
                    state = state,
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = horizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    itemsIndexed(shelf.items, key = { index, item -> item.homeKey(index) }) { _, item ->
                        Box(Modifier.width(cardWidth)) {
                            YTGridItem(
                                item = item,
                                onClick = { onItemClick(item) },
                                onArtistClick = onArtistClick,
                                onAlbumClick = onAlbumClick,
                                imageSize = imageSize,
                                clickableMetadata = isWide,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopSpeedDialShelf(
    shelf: HomeShelf,
    onItemClick: (YTItem) -> Unit,
    isWide: Boolean,
) {
    val gridState = rememberLazyGridState()

    Column(Modifier.fillMaxWidth()) {
        NavigationTitleWithCarousel(
            title = shelf.title,
            onClick = null,
            onPrevious = {
                val first = gridState.firstVisibleItemIndex
                val visible = gridState.layoutInfo.visibleItemsInfo.size
                val step = if (visible > 0) (visible / 3) * 3 else 9
                gridState.animateScrollToItem((first - step).coerceAtLeast(0))
            },
            onNext = {
                val first = gridState.firstVisibleItemIndex
                val visible = gridState.layoutInfo.visibleItemsInfo.size
                val step = if (visible > 0) (visible / 3) * 3 else 9
                gridState.animateScrollToItem(first + step)
            },
        )

        Spacer(Modifier.height(8.dp))

        SpeedDialGrid(
            items = shelf.items,
            pinnedIds = shelf.speedDialPinnedIds ?: emptyList(),
            surprisePinned = shelf.speedDialSurprisePinned ?: false,
            onItemClick = onItemClick,
            isLandscape = true,
            gridState = gridState,
            modifier = Modifier.padding(horizontal = if (isWide) 24.dp else 16.dp),
            landscapeMaxItemSize = if (isWide) 170.dp else 136.dp,
            showSurprise = false,
        )
    }
}

private fun YTItem.homeKey(index: Int): String =
    when (this) {
        is SongItem -> "song_${id}_$index"
        is BrowseItem -> "browse_${id}_${params.orEmpty()}_$index"
        else -> "item_${id}_$index"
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
