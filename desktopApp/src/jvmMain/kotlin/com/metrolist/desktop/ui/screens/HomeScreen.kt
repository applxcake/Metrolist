/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import com.metrolist.desktop.generated.resources.Res
import com.metrolist.desktop.generated.resources.your_youtube_library
import com.metrolist.desktop.generated.resources.most_viewed_videos
import com.metrolist.desktop.generated.resources.moods_and_genres
import com.metrolist.desktop.generated.resources.listen_again
import com.metrolist.desktop.generated.resources.forgotten_favorites
import com.metrolist.desktop.generated.resources.new_releases
import com.metrolist.desktop.generated.resources.similar_to
import com.metrolist.desktop.generated.resources.podcasts_for_you
import com.metrolist.desktop.generated.resources.charts
import com.metrolist.desktop.generated.resources.album_charts
import com.metrolist.desktop.generated.resources.editorial_playlists
import com.metrolist.desktop.generated.resources.recap_playlists
import com.metrolist.desktop.generated.resources.quick_picks
import com.metrolist.desktop.generated.resources.your_playlists
import com.metrolist.desktop.generated.resources.move_earlier
import com.metrolist.desktop.generated.resources.move_later
import com.metrolist.desktop.generated.resources.item_options
import com.metrolist.desktop.generated.resources.home_unavailable
import com.metrolist.desktop.generated.resources.pinned_to_video_picks
import com.metrolist.desktop.generated.resources.try_again
import com.metrolist.desktop.generated.resources.previous
import com.metrolist.desktop.generated.resources.next
import org.jetbrains.compose.resources.stringResource
import coil3.request.ImageRequest
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.BrowseState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.state.PodcastState
import com.metrolist.desktop.ui.components.AlbumContextMenu
import com.metrolist.desktop.ui.components.ArtistContextMenu
import com.metrolist.desktop.ui.components.ChipsRow
import com.metrolist.desktop.ui.components.EpisodeContextMenu
import com.metrolist.desktop.ui.components.NavigationTitle
import com.metrolist.desktop.ui.components.NavigationTitleWithCarousel
import com.metrolist.desktop.ui.components.PlaylistContextMenu
import com.metrolist.desktop.ui.components.PodcastContextMenu
import com.metrolist.desktop.ui.components.SongContextMenu
import com.metrolist.desktop.ui.components.YTGridItem
import com.metrolist.desktop.ui.components.YTListItem
import com.metrolist.desktop.ui.components.cursorContextMenu
import com.metrolist.desktop.ui.components.rememberCursorContextMenuState
import com.metrolist.desktop.ui.util.horizontalWheelScroll
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.HomeSection
import com.metrolist.shared.model.filterLocalizedAudioReleases
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.model.isNonMusicalVideo
import com.metrolist.shared.model.trackDedupKey
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.previewAspectRatio
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.viewmodels.HomeViewModel.HomeUiState
import com.metrolist.shared.viewmodels.UserPlaylist
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.NowPlayingBars
import com.metrolist.shared.ui.components.PlayerMenuAction
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.foundation.lazy.grid.itemsIndexed as gridItemsIndexed

private enum class HomeShelfStyle {
    CAROUSEL,
    SONG_GRID,
    SPEED_DIAL,
    MOOD_AND_GENRES,
    SONG_LIST,
    ALBUM_CAROUSEL,
    SIMILAR_TO,
}

private data class HomeShelf(
    val key: String,
    val title: String,
    val items: List<YTItem>,
    val style: HomeShelfStyle,
    val rows: Int? = null,
    val browseId: String? = null,
    val params: String? = null,
)

@Composable
fun HomeScreen(colorScheme: ColorScheme) {
    val uiState = HomeState.uiState
    val lazyListState = rememberLazyListState()
    val libraryTitle = stringResource(Res.string.your_youtube_library)
    val mostViewedVideosTitle = stringResource(Res.string.most_viewed_videos)
    val moodsAndGenresTitle = stringResource(Res.string.moods_and_genres)
    val listenAgainTitle = stringResource(Res.string.listen_again)
    val forgottenFavoritesTitle = stringResource(Res.string.forgotten_favorites)
    val newReleasesTitle = stringResource(Res.string.new_releases)
    val similarToTitle = stringResource(Res.string.similar_to)
    val podcastsForYouTitle = stringResource(Res.string.podcasts_for_you)

    val chartsTitle = stringResource(Res.string.charts)
    val albumChartsTitle = stringResource(Res.string.album_charts)
    val editorialPlaylistsTitle = stringResource(Res.string.editorial_playlists)
    val recapPlaylistsTitle = stringResource(Res.string.recap_playlists)
    val quickPicksTitle = stringResource(Res.string.quick_picks)
    val mostPlayedSongs = HomeState.mostPlayedSongsItems
    val mostViewedVideos = HomeState.mostViewedVideosItems

    val shelves = remember(
        uiState, libraryTitle, mostViewedVideosTitle,
        moodsAndGenresTitle, listenAgainTitle,
        forgottenFavoritesTitle, newReleasesTitle, similarToTitle, podcastsForYouTitle,
        chartsTitle, albumChartsTitle, editorialPlaylistsTitle, recapPlaylistsTitle, quickPicksTitle,
        mostPlayedSongs, mostViewedVideos,
    ) {
        buildHomeShelves(
            uiState, libraryTitle, mostViewedVideosTitle,
            moodsAndGenresTitle, listenAgainTitle,
            forgottenFavoritesTitle, newReleasesTitle, similarToTitle, podcastsForYouTitle,
            chartsTitle, albumChartsTitle, editorialPlaylistsTitle, recapPlaylistsTitle, quickPicksTitle,
        )
    }

    when {
        uiState.isLoading && uiState.hasNoHomeContent() -> {
            LoadingScreen()
        }

        uiState.error != null && uiState.hasNoHomeContent() -> {
            HomeError(uiState.error, colorScheme)
        }

        else -> {
            PreloadUpcomingArtwork(lazyListState, shelves)

            LaunchedEffect(lazyListState) {
                snapshotFlow {
                    if (lazyListState.firstVisibleItemIndex > 0) {
                        Int.MAX_VALUE
                    } else {
                        lazyListState.firstVisibleItemScrollOffset
                    }
                }.collect { ArtistState.topBarScrollOffset = it }
            }

            LaunchedEffect(lazyListState, uiState.continuation) {
                snapshotFlow {
                    val info = lazyListState.layoutInfo
                    val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
                    lastVisible >= info.totalItemsCount - 3
                }.distinctUntilChanged().collect { nearEnd ->
                    if (nearEnd) HomeState.loadMoreSections()
                }
            }

            LazyColumn(
                state = lazyListState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                if (uiState.chips.isNotEmpty()) {
                    item(key = "chips") {
                        ChipsRow(
                            chips = uiState.chips.map { it to it.title },
                            currentValue = uiState.selectedChip,
                            onValueUpdate = HomeState::toggleChip,
                        )
                    }
                }


                itemsIndexed(shelves, key = { _, shelf -> shelf.key }) { index, shelf ->
                    when (shelf.style) {
                        HomeShelfStyle.CAROUSEL -> CarouselSection(shelf, colorScheme, index)
                        HomeShelfStyle.SONG_GRID -> SongsGridSection(shelf, colorScheme, index)
                        HomeShelfStyle.SPEED_DIAL -> SpeedDialSection(shelf.title, shelf.items, shelf.key, colorScheme, shelf.rows ?: 1)
                        HomeShelfStyle.MOOD_AND_GENRES -> MoodAndGenresSection(shelf, colorScheme, index)
                        HomeShelfStyle.SONG_LIST -> SongListSection(shelf, colorScheme, index)
                        HomeShelfStyle.ALBUM_CAROUSEL -> AlbumCarouselSection(shelf, colorScheme, index)
                        HomeShelfStyle.SIMILAR_TO -> CarouselSection(shelf, colorScheme, index)
                    }
                }

                if (uiState.isLoadingMore) {
                    item(key = "loading_more") {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ContainedLoadingIndicator()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeError(
    message: String?,
    colorScheme: ColorScheme,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        androidx.compose.foundation.layout.Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(stringResource(Res.string.home_unavailable), style = MaterialTheme.typography.headlineSmall)
            Text(message.orEmpty(), color = colorScheme.onSurfaceVariant)
            FilledTonalButton(onClick = HomeState::refresh) { Text(stringResource(Res.string.try_again)) }
        }
    }
}

private fun buildHomeShelves(
    state: HomeUiState,
    libraryTitle: String,
    mostViewedVideosTitle: String,
    moodsAndGenresTitle: String,
    listenAgainTitle: String,
    forgottenFavoritesTitle: String,
    newReleasesTitle: String,
    similarToTitle: String,
    podcastsForYouTitle: String,
    chartsTitle: String,
    albumChartsTitle: String,
    editorialPlaylistsTitle: String,
    recapPlaylistsTitle: String,
    quickPicksTitle: String,
): List<HomeShelf> =
    buildList {
        val seenItemKeys = mutableSetOf<String>()
        fun addShelf(
            key: String,
            title: String,
            items: List<YTItem>,
            style: HomeShelfStyle,
            rows: Int? = null,
            section: HomeSection? = null,
        ) {
            val freshItems =
                items
                    .filter { seenItemKeys.add(it.homeDedupKey()) }
                    .distinctBy { it.homeDedupKey() }
            if (freshItems.isNotEmpty()) {
                add(HomeShelf(key, title, freshItems, style, rows, section?.browseId, section?.params))
            }
        }

        val sections = state.data?.filterNot { it.isCommunityPlaylistsSection() }.orEmpty()

        val allSongsFromApi = sections.flatMap { it.items }.filterIsInstance<SongItem>().distinctBy { it.id }
        val fallbackSongs = allSongsFromApi.filterNot { it.isVideoSong }
        val fallbackVideos = allSongsFromApi.filter { it.isVideoSong }.let {
            if (Settings.shared.hideNonMusicalVideos) it.filterNot { song -> song.isNonMusicalVideo } else it
        }

        val newReleaseSongItems =
            sections
                .mapNotNull { section ->
                    val browseId = section.browseId
                    if (browseId?.startsWith("FEmusic_new_releases") == true && !browseId.endsWith("_videos")) section else null
                }
                .orEmpty()
                .flatMap { it.items }
                .filterLocalizedAudioReleases()
                .filterIsInstance<SongItem>()

        addShelf(
            key = "keep_listening",
            title = listenAgainTitle,
            items = state.keepListening,
            style = HomeShelfStyle.SPEED_DIAL,
            rows = 2,
        )

        addShelf(
            key = "forgotten_favorites",
            title = forgottenFavoritesTitle,
            items = state.forgottenFavorites,
            style = HomeShelfStyle.SPEED_DIAL,
            rows = 2,
        )

        if (state.quickPicks.isNotEmpty() || state.trending.isNotEmpty()) {
            val mergedItems = (state.quickPicks + state.trending).distinctBy { it.id }
            if (mergedItems.isNotEmpty()) {
                addShelf(
                    key = "quick_picks_trending",
                    title = quickPicksTitle,
                    items = mergedItems,
                    style = HomeShelfStyle.SPEED_DIAL,
                    rows = 1,
                )
            }
        }

        if (newReleaseSongItems.isNotEmpty()) {
            val freshNewReleases = newReleaseSongItems.filter { seenItemKeys.add(it.homeDedupKey()) }
            if (freshNewReleases.isNotEmpty()) {
                add(
                    HomeShelf(
                        key = "new_releases",
                        title = newReleasesTitle,
                        items = freshNewReleases,
                        style = HomeShelfStyle.CAROUSEL,
                    ),
                )
            }
        }

        addShelf(
            key = "most_viewed_videos",
            title = mostViewedVideosTitle,
            items = HomeState.mostViewedVideosItems.ifEmpty { fallbackVideos },
            style = HomeShelfStyle.CAROUSEL,
            rows = 1,
        )

        val chartsSections = sections.filter { it.browseId?.startsWith("FEmusic_charts") == true }
        chartsSections.forEach { chartSection ->
            val chartItems = chartSection.items
            if (chartItems.filterIsInstance<SongItem>().all { it.isVideoSong }) return@forEach
            if (chartItems.isNotEmpty()) {
                addShelf(
                    key = "charts_${chartSection.browseId ?: chartSection.title}",
                    title = chartSection.title,
                    items = chartItems,
                    style = HomeShelfStyle.CAROUSEL,
                    rows = 1,
                    section = chartSection,
                )
            }
        }

        if (chartsSections.isEmpty() && state.trending.isNotEmpty() && !Settings.shared.hideNonMusicalVideos) {
            addShelf(
                key = "charts_trending",
                title = chartsTitle,
                items = state.trending,
                style = HomeShelfStyle.CAROUSEL,
                rows = 1,
            )
        }

        if (state.albumCharts.isNotEmpty()) {
            addShelf(
                key = "album_charts",
                title = albumChartsTitle,
                items = state.albumCharts,
                style = HomeShelfStyle.ALBUM_CAROUSEL,
            )
        }

        if (state.communityPlaylist.isNotEmpty() && !Settings.shared.hideNonMusicalVideos) {
            addShelf(
                key = "editorial_playlists",
                title = editorialPlaylistsTitle,
                items = state.communityPlaylist,
                style = HomeShelfStyle.CAROUSEL,
            )
        }

        if (state.recapPlaylists.isNotEmpty() && !Settings.shared.hideNonMusicalVideos) {
            addShelf(
                key = "recap_playlists",
                title = recapPlaylistsTitle,
                items = state.recapPlaylists,
                style = HomeShelfStyle.CAROUSEL,
            )
        }

        val liveSections = sections.filter { it.browseId?.startsWith("FEmusic_live") == true }
        liveSections.forEach { liveSection ->
            val liveItems = liveSection.items
            if (liveItems.isNotEmpty()) {
                addShelf(
                    key = "live_${liveSection.browseId ?: liveSection.title}",
                    title = liveSection.title,
                    items = liveItems,
                    style = HomeShelfStyle.SONG_GRID,
                    rows = 1,
                    section = liveSection,
                )
            }
        }

        if (state.similarRecommendations.isNotEmpty()) {
            state.similarRecommendations.forEachIndexed { index, recommendation ->
                val artistLabel = "$similarToTitle ${recommendation.artist.title}"
                addShelf(
                    key = "similar_${recommendation.artist.id}_$index",
                    title = artistLabel,
                    items = recommendation.items,
                    style = HomeShelfStyle.SONG_GRID,
                )
            }
        }

        if (state.podcasts.isNotEmpty() && !Settings.shared.hideNonMusicalVideos) {
            addShelf(
                key = "podcasts",
                title = podcastsForYouTitle,
                items = state.podcasts,
                style = HomeShelfStyle.SONG_GRID,
            )
        }

        state.sections
            .filter { Settings.shared.shouldShowHomeSection(it.title) }
            .filterNot { section ->
                section.browseId?.startsWith("FEmusic_charts") == true ||
                    section.browseId?.startsWith("FEmusic_moods_and_genres") == true ||
                    section.browseId?.startsWith("FEmusic_new_releases") == true ||
                    section.browseId?.startsWith("FEmusic_live") == true ||
                    section.browseId?.startsWith("FEmusic_trending") == true ||
                    section.browseId?.startsWith("FEmusic_community") == true ||
                    section.browseId?.startsWith("FEmusic_immersive") == true ||
                    section.browseId?.startsWith("FEmusic_listening_review") == true ||
                    section.browseId?.startsWith("FEmusic_library") == true ||
                    section.browseId?.startsWith("FEmusic_quickpicks") == true ||
                    section.browseId?.startsWith("FEmusic_listen_again") == true ||
                    section.browseId?.startsWith("FEmusic_forgotten_favorites") == true ||
                    section.browseId?.startsWith("FEmusic_similar") == true ||
                    section.items.all { it is PlaylistItem } ||
                    section.title.isBlank() ||
                    section.title.equals("Tracks", ignoreCase = true)
            }
            .forEachIndexed { index, section ->
                addShelf(
                    key = "section_${section.browseId ?: section.title}_$index",
                    title = localizedHomeSectionTitle(section, libraryTitle),
                    items = section.items,
                    style = HomeShelfStyle.SONG_GRID,
                    rows = null,
                    section = section,
                )
            }

        val allMoodItems = state.moodsAndGenres.map { genre ->
            BrowseItem(id = genre.id, title = genre.name, thumbnail = genre.thumbnail, params = genre.params)
        }
        if (allMoodItems.isNotEmpty()) {
            addShelf(
                key = "moods_all",
                title = moodsAndGenresTitle,
                items = allMoodItems,
                style = HomeShelfStyle.MOOD_AND_GENRES,
                rows = null,
                section = sections.firstOrNull { it.browseId?.startsWith("FEmusic_moods_and_genres") == true },
            )
        }
    }

private fun localizedHomeSectionTitle(
    section: HomeSection,
    libraryTitle: String,
): String =
    when {
        section.browseId?.startsWith("FEmusic_library_landing") == true -> libraryTitle
        else -> section.title
    }

/**
 * The home "community playlists" carousel carries no browseId (unlike every other home section),
 * so it is recognized structurally: a section of only user-created (VLPL) playlists.
 */
private fun HomeSection.isCommunityPlaylistsSection(): Boolean =
    browseId == null &&
        items.isNotEmpty() &&
        items.all { it is PlaylistItem && it.id.startsWith("VLPL") }

private fun YTItem.homeDedupKey(): String =
    when (this) {
        is SongItem -> trackDedupKey()
        is BrowseItem -> "browse:${id}:${params.orEmpty()}"
        else -> "item:$id"
    }

@Composable
private fun SpeedDialSection(
    title: String,
    items: List<YTItem>,
    gridKey: String,
    colorScheme: ColorScheme,
    rows: Int = 2,
) {
    val songs = remember(items) { items.filterIsInstance<SongItem>() }
    val gridState = HomeState.rememberGridState(gridKey)
    NavigationTitleWithCarousel(
        title = title,
        onPrevious = {
            gridState.animateScrollToItem((gridState.firstVisibleItemIndex - rows * 2).coerceAtLeast(0))
        },
        onNext = {
            gridState.animateScrollToItem((gridState.firstVisibleItemIndex + rows * 2).coerceAtMost(items.lastIndex))
        },
    )
    LazyHorizontalGrid(
        rows = GridCells.Fixed(rows),
        state = gridState,
        modifier = Modifier.fillMaxWidth().height(if (rows == 1) 160.dp else 328.dp).horizontalWheelScroll(gridState),
        contentPadding = PaddingValues(horizontal = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        gridItemsIndexed(items, key = { index, item -> "${gridKey}_${item.id}_$index" }) { _, item ->
            SpeedDialItem(item) { openHomeItem(item, songs) }
        }
    }
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun SpeedDialItem(
    item: YTItem,
    onClick: () -> Unit,
) {
    val contextMenu = rememberCursorContextMenuState()
    val pinnedIds = HomeState.uiState.speedDialPinnedIds
    val pinnedIndex = pinnedIds.indexOf(item.id)
    val currentTrack = PlayerState.currentTrack
    val isCurrentItem =
        remember(item.id, currentTrack?.id) {
            item.id == currentTrack?.id ||
                (item is PlaylistItem && item.id == PlaylistAlbumState.selectedPlaylistId) ||
                (item is AlbumItem && item.id == PlaylistAlbumState.selectedAlbumId)
        }

    val moveEarlierLabel = stringResource(Res.string.move_earlier)
    val moveLaterLabel = stringResource(Res.string.move_later)
    val itemOptionsLabel = stringResource(Res.string.item_options)
    val reorderActions =
        if (pinnedIndex >= 0) {
            listOf(
                PlayerMenuAction(
                    MetrolistIcons.Default.ChevronLeft,
                    moveEarlierLabel,
                    enabled = pinnedIndex > 0,
                ) {
                    HomeState.moveSpeedDialItemEarlier(item.id)
                    contextMenu.dismiss()
                },
                PlayerMenuAction(
                    MetrolistIcons.Default.ChevronRight,
                    moveLaterLabel,
                    enabled = pinnedIndex < pinnedIds.lastIndex,
                ) {
                    HomeState.moveSpeedDialItemLater(item.id)
                    contextMenu.dismiss()
                },
            )
        } else {
            emptyList()
        }
    val song = item as? SongItem
    val previewThumbnail = song?.previewThumbnailUrl ?: item.thumbnail
    val previewAspect = song?.previewAspectRatio ?: 1f
    Box(
        modifier =
            Modifier
                .width(156.dp)
                .aspectRatio(previewAspect)
                .clip(RoundedCornerShape(12.dp))
                .cursorContextMenu(contextMenu)
                .clickable(onClick = onClick),
    ) {
        AsyncImage(
            url = previewThumbnail,
            contentDescription = item.title,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            modifier =
                Modifier.fillMaxSize().background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Transparent, Color.Black.copy(alpha = 0.62f)),
                    ),
                ),
        )
        if (isCurrentItem) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.45f)),
                contentAlignment = Alignment.Center,
            ) {
                NowPlayingBars(PlayerState.isPlaying, Color.White, Modifier.size(28.dp))
            }
        }
        Text(
            text = item.title,
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(8.dp),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (pinnedIndex >= 0) {
            SpeedDialPinBadge(Modifier.align(Alignment.TopStart).padding(6.dp))
        }
        if (item is SongItem || item is AlbumItem || item is ArtistItem || item is PlaylistItem || item is PodcastItem ||
            item is EpisodeItem
        ) {
            Box(modifier = Modifier.align(Alignment.TopEnd)) {
                IconButton(
                    onClick = contextMenu::open,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        MetrolistIcons.Default.MoreVert,
                        contentDescription = itemOptionsLabel,
                        tint = Color.White,
                    )
                }
            }
        }
        when (item) {
            is SongItem -> {
                SongContextMenu(
                    item,
                    contextMenu.expanded,
                    contextMenu.offset,
                    additionalActions = reorderActions,
                    onDismiss = contextMenu::dismiss,
                )
            }

            is AlbumItem -> {
                AlbumContextMenu(
                    item,
                    expanded = contextMenu.expanded,
                    offset = contextMenu.offset,
                    additionalActions = reorderActions,
                    onDismiss = contextMenu::dismiss,
                )
            }

            is ArtistItem -> {
                ArtistContextMenu(
                    item,
                    contextMenu.expanded,
                    contextMenu.offset,
                    contextMenu::dismiss,
                    additionalActions = reorderActions,
                )
            }

            is PlaylistItem -> {
                PlaylistContextMenu(
                    item,
                    expanded = contextMenu.expanded,
                    offset = contextMenu.offset,
                    additionalActions = reorderActions,
                    onDismiss = contextMenu::dismiss,
                )
            }

            is PodcastItem -> {
                PodcastContextMenu(
                    item,
                    expanded = contextMenu.expanded,
                    offset = contextMenu.offset,
                    additionalActions = reorderActions,
                    onDismiss = contextMenu::dismiss,
                )
            }

            is EpisodeItem -> {
                EpisodeContextMenu(
                    item,
                    contextMenu.expanded,
                    contextMenu.offset,
                    contextMenu::dismiss,
                    additionalActions = reorderActions,
                )
            }

            else -> {}
        }
    }
}

@Composable
private fun SpeedDialPinBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.size(26.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        contentColor = MaterialTheme.colorScheme.primary,
        shadowElevation = 2.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                MetrolistIcons.Filled.PushPin,
                contentDescription = stringResource(Res.string.pinned_to_video_picks),
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun CarouselSection(
    shelf: HomeShelf,
    colorScheme: ColorScheme,
    index: Int,
) {
    val rowsCount = shelf.rows ?: 2
    val gridState = HomeState.rememberGridState("carousel_${shelf.key}_$index")
    val songs = remember(shelf.items) { shelf.items.filterIsInstance<SongItem>() }

    NavigationTitleWithCarousel(
        title = shelf.title,
        onClick =
            shelf.browseId?.let { browseId ->
                { BrowseState.fetchBrowseData(browseId, shelf.params, shelf.title) }
            },
        onPrevious = {
            gridState.animateScrollToItem((gridState.firstVisibleItemIndex - rowsCount * 2).coerceAtLeast(0))
        },
        onNext = {
            gridState.animateScrollToItem((gridState.firstVisibleItemIndex + rowsCount * 2).coerceAtMost(shelf.items.lastIndex))
        },
    )

    LazyHorizontalGrid(
        rows = GridCells.Fixed(rowsCount),
        state = gridState,
        modifier = Modifier.fillMaxWidth().height(if (rowsCount == 1) 228.dp else 470.dp).horizontalWheelScroll(gridState),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(horizontal = 32.dp),
    ) {
        gridItemsIndexed(shelf.items, key = { itemIndex, item -> "${shelf.key}_${item.id}_$itemIndex" }) { _, item ->
            val bringIntoViewRequester = remember { BringIntoViewRequester() }
            YTGridItem(
                item = item,
                colorScheme = colorScheme,
                modifier =
                    Modifier
                        .width(160.dp)
                        .bringIntoViewRequester(bringIntoViewRequester)
                        .onFocusChanged { if (it.hasFocus) {} },
                imageShape = RoundedCornerShape(12.dp),
            ) { openHomeItem(item, songs) }
        }
    }
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun SongsGridSection(
    shelf: HomeShelf,
    colorScheme: ColorScheme,
    index: Int,
) {
    val rows = shelf.rows ?: minOf(4, shelf.items.size).coerceAtLeast(1)
    val state = HomeState.rememberGridState("grid_${shelf.key}_$index")
    val songs = remember(shelf.items) { shelf.items.filterIsInstance<SongItem>() }

    NavigationTitleWithCarousel(
        title = shelf.title,
        onClick =
            shelf.browseId?.let { browseId ->
                { BrowseState.fetchBrowseData(browseId, shelf.params, shelf.title) }
            },
        onPrevious = {
            state.animateScrollToItem((state.firstVisibleItemIndex - rows * 2).coerceAtLeast(0))
        },
        onNext = {
            state.animateScrollToItem((state.firstVisibleItemIndex + rows * 2).coerceAtMost(shelf.items.lastIndex))
        },
    )
    LazyHorizontalGrid(
        rows = GridCells.Fixed(rows),
        state = state,
        modifier = Modifier.fillMaxWidth().height(68.dp * rows).horizontalWheelScroll(state),
        contentPadding = PaddingValues(horizontal = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        items(shelf.items, key = { "${shelf.key}_${it.id}" }) { item ->
            Box(Modifier.width(280.dp)) {
                YTListItem(item, colorScheme) { openHomeItem(item, songs) }
            }
        }
    }
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun MoodAndGenresSection(
    shelf: HomeShelf,
    colorScheme: ColorScheme,
    index: Int,
) {
    val browseItems = remember(shelf.items) { shelf.items.filterIsInstance<BrowseItem>() }
    val state = HomeState.rememberGridState("mood_${shelf.key}_$index")

    NavigationTitleWithCarousel(
        title = shelf.title,
        onClick =
            shelf.browseId?.let { browseId ->
                { BrowseState.fetchBrowseData(browseId, shelf.params, shelf.title) }
            },
        onPrevious = {
            state.animateScrollToItem((state.firstVisibleItemIndex - 8).coerceAtLeast(0))
        },
        onNext = {
            state.animateScrollToItem((state.firstVisibleItemIndex + 8).coerceAtMost(browseItems.lastIndex))
        },
    )

    LazyHorizontalGrid(
        rows = GridCells.Fixed(4),
        state = state,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(223.dp)
                .horizontalWheelScroll(state),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        contentPadding = PaddingValues(horizontal = 32.dp),
    ) {
        items(
            count = browseItems.size,
            key = { index -> "${shelf.key}_${browseItems[index].id}_${browseItems[index].params.orEmpty()}" },
        ) { index ->
            val genre = browseItems[index]
            val outerRadius = 12.dp
            val innerRadius = 5.dp
            val isEvenRow = (index / 4) % 2 == 0
            val shape =
                if (isEvenRow) {
                    RoundedCornerShape(
                        topStart = outerRadius,
                        topEnd = innerRadius,
                        bottomEnd = innerRadius,
                        bottomStart = outerRadius,
                    )
                } else {
                    RoundedCornerShape(
                        topStart = innerRadius,
                        topEnd = outerRadius,
                        bottomEnd = outerRadius,
                        bottomStart = innerRadius,
                    )
                }
            Surface(
                onClick = { openHomeItem(genre, emptyList()) },
                modifier =
                    Modifier
                        .width(185.dp)
                        .fillMaxHeight(),
                shape = shape,
                color = colorScheme.secondaryContainer,
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Text(
                        text = genre.title,
                        modifier = Modifier.padding(horizontal = 16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun SongListSection(
    shelf: HomeShelf,
    colorScheme: ColorScheme,
    index: Int,
) {
    val songs = remember(shelf.items) { shelf.items.filterIsInstance<SongItem>() }

    NavigationTitle(title = shelf.title)
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        shelf.items.take(10).forEach { item ->
            Box(Modifier.fillMaxWidth()) {
                YTListItem(item, colorScheme) { openHomeItem(item, songs) }
            }
        }
    }
    Spacer(Modifier.height(24.dp))
}

@Composable
private fun AlbumCarouselSection(
    shelf: HomeShelf,
    colorScheme: ColorScheme,
    index: Int,
) {
    val gridState = HomeState.rememberGridState("album_${shelf.key}_$index")

    NavigationTitleWithCarousel(
        title = shelf.title,
        onClick =
            shelf.browseId?.let { browseId ->
                { BrowseState.fetchBrowseData(browseId, shelf.params, shelf.title) }
            },
        onPrevious = {
            gridState.animateScrollToItem((gridState.firstVisibleItemIndex - 2).coerceAtLeast(0))
        },
        onNext = {
            gridState.animateScrollToItem((gridState.firstVisibleItemIndex + 2).coerceAtMost(shelf.items.lastIndex))
        },
    )

    LazyHorizontalGrid(
        rows = GridCells.Fixed(2),
        state = gridState,
        modifier = Modifier.fillMaxWidth().height(328.dp).horizontalWheelScroll(gridState),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(horizontal = 32.dp),
    ) {
        gridItemsIndexed(shelf.items, key = { itemIndex, item -> "${shelf.key}_${item.id}_$itemIndex" }) { _, item ->
            val bringIntoViewRequester = remember { BringIntoViewRequester() }
            YTGridItem(
                item = item,
                colorScheme = colorScheme,
                modifier =
                    Modifier
                        .width(160.dp)
                        .bringIntoViewRequester(bringIntoViewRequester)
                        .onFocusChanged { if (it.hasFocus) {} },
                imageShape = RoundedCornerShape(12.dp),
            ) { openHomeItem(item, emptyList()) }
        }
    }
    Spacer(Modifier.height(24.dp))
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

@Composable
private fun PreloadUpcomingArtwork(
    listState: LazyListState,
    shelves: List<HomeShelf>,
) {
    val context = LocalPlatformContext.current
    val imageLoader = SingletonImageLoader.get(context)
    LaunchedEffect(listState, shelves, imageLoader) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { firstVisible ->
                val shelfIndex = (firstVisible - 2).coerceAtLeast(0)
                shelves
                    .drop(shelfIndex + 1)
                    .take(2)
                    .flatMap { shelf -> shelf.items.mapNotNull(YTItem::thumbnail) }
                    .distinct()
                    .forEach { url ->
                        imageLoader.enqueue(
                            ImageRequest
                                .Builder(context)
                                .data(url)
                                .size(320, 320)
                                .build(),
                        )
                    }
            }
    }
}
