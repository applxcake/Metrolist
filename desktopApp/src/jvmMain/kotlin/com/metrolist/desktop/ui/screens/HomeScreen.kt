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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.album_charts
import com.metrolist.shared.generated.resources.charts
import com.metrolist.shared.generated.resources.editorial_playlists
import com.metrolist.shared.generated.resources.forgotten_favorites
import com.metrolist.shared.generated.resources.home_footer_greeting
import com.metrolist.shared.generated.resources.home_unavailable
import com.metrolist.shared.generated.resources.jump_back_in
import com.metrolist.shared.generated.resources.loading
import com.metrolist.shared.generated.resources.made_for_you
import com.metrolist.shared.generated.resources.mood_and_genres
import com.metrolist.shared.generated.resources.new_releases
import com.metrolist.shared.generated.resources.play_all
import com.metrolist.shared.generated.resources.podcasts_for_you
import com.metrolist.shared.generated.resources.recap_playlists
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
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.ui.components.GenreCard
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.SectionTitle
import com.metrolist.shared.ui.components.SpeedDialGrid
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.components.YTListItem
import com.metrolist.shared.ui.screens.HomeContent
import com.metrolist.shared.ui.screens.HomeShelf
import com.metrolist.shared.ui.screens.HomeShelfStyle
import com.metrolist.shared.ui.screens.homeContentText
import kotlinx.coroutines.flow.distinctUntilChanged
import org.jetbrains.compose.resources.stringResource
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed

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

    val text = homeContentText()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 960.dp
        val isMedium = maxWidth >= 600.dp && !isWide

        HomeContent(
            uiState = uiState,
            text = text,
            onItemClick = { item -> openHomeItem(item, emptyList()) },
            onItemLongClick = { /* context menu handled by items? */ },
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
                            isMedium = isMedium,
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
                            onArtistClick = { artistId -> ArtistState.fetchArtistData(artistId) },
                            onAlbumClick = { albumId -> PlaylistAlbumState.fetchAlbumData(albumId) },
                            isWide = isWide,
                            isMedium = isMedium,
                        )
                        true
                    }
                }
            },
            header = {
                if (uiState.chips.isNotEmpty()) {
                    item(key = "chips") {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                            val chipsModifier =
                                when {
                                    isWide -> Modifier.widthIn(max = 1400.dp).fillMaxWidth()
                                    else -> Modifier.fillMaxWidth()
                                }
                            Box(modifier = chipsModifier) {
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
    onArtistClick: ((String) -> Unit)? = null,
    onAlbumClick: ((String) -> Unit)? = null,
    isWide: Boolean,
    isMedium: Boolean = false,
) {
    val horizontalPadding =
        when {
            isWide -> 24.dp
            isMedium -> 20.dp
            else -> 16.dp
        }
    val cardWidth =
        when {
            isWide -> 176.dp
            isMedium -> 144.dp
            else -> 128.dp
        }
    val imageSize = cardWidth

    Column(Modifier.fillMaxWidth()) {
        SectionTitle(
            title = shelf.title,
            isWide = isWide || isMedium,
            modifier = Modifier.padding(horizontal = horizontalPadding),
        )
        Spacer(Modifier.height(8.dp))

        when (shelf.style) {
            HomeShelfStyle.MOOD_AND_GENRES -> {
                val rowsCount = if (isWide) 3 else 2
                val verticalSpacing = if (isWide) 10.dp else 8.dp
                val genreWidth =
                    when {
                        isWide -> 280.dp
                        isMedium -> 210.dp
                        else -> 160.dp
                    }
                LazyHorizontalGrid(
                    rows = GridCells.Fixed(rowsCount),
                    modifier = Modifier.fillMaxWidth().height(52.dp * rowsCount + verticalSpacing * (rowsCount - 1)),
                    contentPadding = PaddingValues(horizontal = horizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(if (isWide) 12.dp else 8.dp),
                    verticalArrangement = Arrangement.spacedBy(verticalSpacing),
                ) {
                    gridItemsIndexed(shelf.items, key = { index, item -> item.homeKey(index) }) { _, item ->
                        GenreCard(
                            title = item.title,
                            onClick = { onItemClick(item) },
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.width(genreWidth),
                        )
                    }
                }
            }

            HomeShelfStyle.SONG_LIST -> {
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
                            clickableMetadata = isWide || isMedium,
                        )
                    }
                }
            }

            else -> {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = horizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(if (isWide) 16.dp else 12.dp),
                ) {
                    itemsIndexed(shelf.items, key = { index, item -> item.homeKey(index) }) { _, item ->
                        Box(Modifier.width(cardWidth)) {
                            YTGridItem(
                                item = item,
                                onClick = { onItemClick(item) },
                                onArtistClick = onArtistClick,
                                onAlbumClick = onAlbumClick,
                                imageSize = imageSize,
                                clickableMetadata = isWide || isMedium,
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
    isMedium: Boolean = false,
) {
    val horizontalPadding =
        when {
            isWide -> 24.dp
            isMedium -> 20.dp
            else -> 16.dp
        }

    Column(Modifier.fillMaxWidth()) {
        SectionTitle(
            title = shelf.title,
            isWide = isWide || isMedium,
            modifier = Modifier.padding(horizontal = horizontalPadding),
        )
        Spacer(Modifier.height(8.dp))
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val availableWidth = (maxWidth - horizontalPadding * 2).coerceAtLeast(0.dp)
            val gap = 6.dp
            val baseItemSize =
                when {
                    isWide -> 160.dp
                    isMedium -> 126.dp
                    else -> 110.dp
                }
            val columns = ((availableWidth + gap) / (baseItemSize + gap)).toInt().coerceIn(3, 9)
            val dynamicItemSize =
                if (columns > 0) {
                    (availableWidth - gap * (columns - 1)) / columns
                } else {
                    baseItemSize
                }

            SpeedDialGrid(
                items = shelf.items,
                pinnedIds = shelf.speedDialPinnedIds ?: emptyList(),
                surprisePinned = shelf.speedDialSurprisePinned ?: false,
                onItemClick = onItemClick,
                isLandscape = true,
                contentPadding = PaddingValues(horizontal = horizontalPadding),
                landscapeMaxItemSize = dynamicItemSize,
                showSurprise = false,
            )
        }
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
