@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilledTonalToggleButton
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.constants.GridTileSpacing
import com.metrolist.shared.constants.currentGridThumbnailHeight
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.about
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.album_type
import com.metrolist.shared.generated.resources.artist_actions
import com.metrolist.shared.generated.resources.artist_latest_release
import com.metrolist.shared.generated.resources.artist_play_all
import com.metrolist.shared.generated.resources.artist_refresh
import com.metrolist.shared.generated.resources.artist_subscriber_count
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.downloaded
import com.metrolist.shared.generated.resources.error_occurred
import com.metrolist.shared.generated.resources.error_unknown
import com.metrolist.shared.generated.resources.monthly_audience_short
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.radio
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.see_all
import com.metrolist.shared.generated.resources.show_less
import com.metrolist.shared.generated.resources.show_more
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.song_count
import com.metrolist.shared.generated.resources.songs
import com.metrolist.shared.generated.resources.subscribe
import com.metrolist.shared.generated.resources.subscribed
import com.metrolist.shared.generated.resources.top_tracks
import com.metrolist.shared.generated.resources.unblock
import com.metrolist.shared.generated.resources.unlike
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistPageResult
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.isVideoShelf
import com.metrolist.shared.model.previewAspectRatio
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.settings.displayTitle
import com.metrolist.shared.ui.components.BlurredArtworkBackground
import com.metrolist.shared.ui.components.ExpandableText
import com.metrolist.shared.ui.components.ExplicitBadge
import com.metrolist.shared.ui.components.FittingText
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.LocalDownloadedSongIds
import com.metrolist.shared.ui.components.RefreshIndicator
import com.metrolist.shared.ui.components.SectionTitle
import com.metrolist.shared.ui.components.SongThumbnailPlayingIndicator
import com.metrolist.shared.ui.components.SubscribeConfetti
import com.metrolist.shared.ui.components.VideoShelf
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.components.YTListItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.squareArtworkSlot
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.SongStatusIcons
import com.metrolist.shared.ui.menu.artworkMenuActions
import com.metrolist.shared.ui.menu.onSecondaryClick
import com.metrolist.shared.ui.navigation.AlbumArtworkSource
import com.metrolist.shared.ui.theme.uiEnhanced
import com.metrolist.shared.ui.utils.DragScrollableColumn
import com.metrolist.shared.ui.utils.carouselScroll
import com.metrolist.shared.ui.utils.desktopArrowScroll
import com.metrolist.shared.utils.formatDuration
import com.metrolist.shared.utils.highResolutionArtworkUrl
import com.metrolist.shared.utils.isPullToRefreshSupported
import com.metrolist.shared.utils.monthlyAudienceText
import com.metrolist.shared.utils.withoutPlaybackCountLabel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun ArtistScreen(
    artist: ArtistItem?,
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    onItemsVisible: ((List<YTItem>) -> Unit)? = null,
    sections: Map<String, List<YTItem>>,
    sectionBrowseIds: Map<String, Pair<String?, String?>> = emptyMap(),
    loadableSections: Set<String> = emptySet(),
    sectionContinuation: (@Composable (String) -> Unit)? = null,
    isLoading: Boolean,
    errorMessage: String?,
    onRefresh: () -> Unit,
    onItemClick: (YTItem) -> Unit,
    onAlbumArtworkClick: ((AlbumItem, String) -> Unit)? = null,
    onItemLongClick: (YTItem) -> Unit,
    onSectionClick: ((String, String?, String) -> Unit)? = null,
    onPlayItem: ((YTItem) -> Unit)? = null,
    isSongLiked: ((String) -> Boolean)? = null,
    onLikeSong: ((SongItem) -> Unit)? = null,
    onBackClick: (() -> Unit)?,
    onMenuClick: (() -> Unit)? = null,
    onPlayAllClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onMixClick: () -> Unit,
    onRefreshClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    listState: LazyListState? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    headerWindowInsets: WindowInsets = WindowInsets.statusBars,
    isSubscribed: Boolean = false,
    subscribeSuccessCount: Int = 0,
    showSubscribe: Boolean = false,
    onSubscribeClick: () -> Unit = {},
    onUnblockClick: () -> Unit = {},
    description: String? = artist?.description,
    aboutImageUrl: String? = artist?.banner ?: artist?.thumbnail,
    onAboutClick: (() -> Unit)? = null,
    headerVideoLayer: (@Composable (Modifier) -> Unit)? = null,
    overlay: @Composable () -> Unit = {},
) {
    Box(modifier.fillMaxSize()) {
        ArtistScreenLayout(
            isLoading = isLoading,
            hasContent = artist != null,
            errorMessage = errorMessage,
            onRefresh = onRefresh,
            onBackClick = onBackClick,
        ) {
            val loadedArtist = artist ?: return@ArtistScreenLayout
            ArtistScreenContent(
                artist = loadedArtist,
                currentSongId = currentSongId,
                isPlaying = isPlaying,
                onItemsVisible = onItemsVisible,
                sections = sections,
                sectionBrowseIds = sectionBrowseIds,
                loadableSections = loadableSections,
                sectionContinuation = sectionContinuation,
                onItemClick = onItemClick,
                onAlbumArtworkClick = onAlbumArtworkClick,
                onItemLongClick = onItemLongClick,
                onSectionClick = onSectionClick,
                onPlayItem = onPlayItem,
                isSongLiked = isSongLiked,
                onLikeSong = onLikeSong,
                onBackClick = onBackClick,
                onMenuClick = onMenuClick,
                onPlayAllClick = onPlayAllClick,
                onShuffleClick = onShuffleClick,
                onMixClick = onMixClick,
                onRefreshClick = onRefreshClick,
                listState = listState ?: rememberLazyListState(),
                contentPadding = contentPadding,
                headerWindowInsets = headerWindowInsets,
                isSubscribed = isSubscribed,
                subscribeSuccessCount = subscribeSuccessCount,
                showSubscribe = showSubscribe,
                onSubscribeClick = onSubscribeClick,
                onUnblockClick = onUnblockClick,
                description = description,
                aboutImageUrl = aboutImageUrl,
                onAboutClick = onAboutClick,
                headerVideoLayer = headerVideoLayer,
            )
        }
        overlay()
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArtistScreenLayout(
    isLoading: Boolean,
    hasContent: Boolean,
    errorMessage: String?,
    onRefresh: () -> Unit,
    onBackClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier.fillMaxSize()) {
        if (hasContent && errorMessage != null) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).windowInsetsPadding(WindowInsets.statusBars),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(errorMessage, color = MaterialTheme.colorScheme.error, modifier = Modifier.weight(1f))
                TextButton(onClick = onRefresh, enabled = !isLoading, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.retry))
                }
            }
        }
        if (!hasContent && onBackClick != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBackClick, shapes = IconButtonDefaults.shapes()) {
                    Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                }
            }
        }
        val layoutBody = @Composable {
            when {
                isLoading && !hasContent -> {
                    LoadingScreen()
                }

                !hasContent -> {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Text(stringResource(Res.string.error_occurred), color = MaterialTheme.colorScheme.error)
                        Text(errorMessage?.takeIf(String::isNotBlank) ?: stringResource(Res.string.error_unknown))
                        Button(onClick = onRefresh, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.retry)) }
                    }
                }

                else -> {
                    content()
                }
            }
        }

        if (isPullToRefreshSupported) {
            var userRefreshing by remember { mutableStateOf(false) }
            val isLoadingNow by rememberUpdatedState(isLoading && hasContent)
            // Show the indicator only for a refresh the user requested by pulling, not for automatic loads.
            LaunchedEffect(userRefreshing) {
                if (!userRefreshing) return@LaunchedEffect
                withTimeoutOrNull(1_500L) { snapshotFlow { isLoadingNow }.first { it } }
                snapshotFlow { isLoadingNow }.first { !it }
                userRefreshing = false
            }
            val refreshState = rememberPullToRefreshState()
            PullToRefreshBox(
                isRefreshing = userRefreshing,
                onRefresh = {
                    userRefreshing = true
                    if (!isLoadingNow) onRefresh()
                },
                state = refreshState,
                indicator = {
                    Box(Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.statusBars)) {
                        RefreshIndicator(
                            state = refreshState,
                            isRefreshing = userRefreshing,
                        )
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                layoutBody()
            }
        } else {
            Box(Modifier.weight(1f)) {
                layoutBody()
            }
        }
    }
}

@Composable
private fun ArtistScreenContent(
    currentSongId: String?,
    isPlaying: Boolean,
    onItemsVisible: ((List<YTItem>) -> Unit)?,
    artist: ArtistItem,
    sections: Map<String, List<YTItem>>,
    sectionBrowseIds: Map<String, Pair<String?, String?>>,
    loadableSections: Set<String>,
    sectionContinuation: (@Composable (String) -> Unit)?,
    onItemClick: (YTItem) -> Unit,
    onAlbumArtworkClick: ((AlbumItem, String) -> Unit)? = null,
    onItemLongClick: (YTItem) -> Unit,
    onSectionClick: ((String, String?, String) -> Unit)?,
    onPlayItem: ((YTItem) -> Unit)? = null,
    isSongLiked: ((String) -> Boolean)? = null,
    onLikeSong: ((SongItem) -> Unit)? = null,
    onBackClick: (() -> Unit)?,
    onMenuClick: (() -> Unit)?,
    onPlayAllClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onMixClick: () -> Unit,
    onRefreshClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    headerWindowInsets: WindowInsets = WindowInsets.statusBars,
    isSubscribed: Boolean = false,
    subscribeSuccessCount: Int = 0,
    showSubscribe: Boolean = false,
    onSubscribeClick: () -> Unit = {},
    onUnblockClick: () -> Unit = {},
    description: String? = artist.description,
    aboutImageUrl: String? = artist.banner ?: artist.thumbnail,
    onAboutClick: (() -> Unit)? = null,
    headerVideoLayer: (@Composable (Modifier) -> Unit)? = null,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val isWide = maxWidth >= 960.dp
        val isMedium = maxWidth >= 600.dp && !isWide
        val actionSize =
            when {
                maxWidth >= 840.dp -> ArtistActionSize.Expanded
                maxWidth >= 600.dp -> ArtistActionSize.Medium
                else -> ArtistActionSize.Compact
            }

        DragScrollableColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().desktopArrowScroll(listState),
            contentPadding = contentPadding,
        ) {
            item(key = "artist_header") {
                ArtistHeader(
                    artist = artist,
                    isWide = isWide,
                    isMedium = isMedium,
                    actionSize = actionSize,
                    isSubscribed = isSubscribed,
                    subscribeSuccessCount = subscribeSuccessCount,
                    showSubscribe = showSubscribe,
                    onBackClick = onBackClick,
                    onMenuClick = onMenuClick,
                    onRefreshClick = onRefreshClick,
                    onPlayAllClick = onPlayAllClick,
                    onShuffleClick = onShuffleClick,
                    onMixClick = onMixClick,
                    onSubscribeClick = onSubscribeClick,
                    onUnblockClick = onUnblockClick,
                    description = description.takeIf { onAboutClick == null },
                    windowInsets = headerWindowInsets,
                    headerVideoLayer = headerVideoLayer,
                )
            }

            renderArtistSections(
                currentSongId = currentSongId,
                isPlaying = isPlaying,
                onItemsVisible = onItemsVisible,
                sections = sections,
                sectionBrowseIds = sectionBrowseIds,
                loadableSections = loadableSections,
                sectionContinuation = sectionContinuation,
                onItemClick = onItemClick,
                onAlbumArtworkClick = onAlbumArtworkClick,
                onItemLongClick = onItemLongClick,
                onSectionClick = onSectionClick,
                onPlayItem = onPlayItem,
                isSongLiked = isSongLiked,
                onLikeSong = onLikeSong,
                isWide = isWide,
                isMedium = isMedium,
                about =
                    onAboutClick?.let { onClick ->
                        {
                            item(key = "artist_about") {
                                ArtistAboutCard(
                                    artist = artist,
                                    description = description,
                                    imageUrl = aboutImageUrl,
                                    isWide = isWide,
                                    descriptionLines = if (isWide || isMedium) 2 else 4,
                                    onClick = onClick,
                                )
                            }
                        }
                    },
            )

            item(key = "artist_footer_space") { Spacer(Modifier.height(24.dp)) }
        }
        val density = LocalDensity.current
        val backButtonBottom = with(density) { 60.dp.roundToPx() } + headerWindowInsets.getTop(density)
        val showAppBar by remember(listState, backButtonBottom) {
            derivedStateOf {
                listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset >= backButtonBottom
            }
        }
        if (showAppBar && onBackClick != null) {
            TopAppBar(
                title = { Text(artist.displayTitle, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBackClick, shapes = IconButtonDefaults.shapes()) {
                        Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
                    }
                },
                windowInsets = headerWindowInsets,
            )
        }
    }
}

private fun LazyListScope.renderArtistSections(
    currentSongId: String?,
    isPlaying: Boolean,
    onItemsVisible: ((List<YTItem>) -> Unit)?,
    sections: Map<String, List<YTItem>>,
    sectionBrowseIds: Map<String, Pair<String?, String?>>,
    loadableSections: Set<String>,
    sectionContinuation: (@Composable (String) -> Unit)?,
    onItemClick: (YTItem) -> Unit,
    onAlbumArtworkClick: ((AlbumItem, String) -> Unit)? = null,
    onItemLongClick: (YTItem) -> Unit,
    onSectionClick: ((String, String?, String) -> Unit)?,
    onPlayItem: ((YTItem) -> Unit)?,
    isSongLiked: ((String) -> Boolean)? = null,
    onLikeSong: ((SongItem) -> Unit)? = null,
    isWide: Boolean = false,
    isMedium: Boolean = false,
    about: (LazyListScope.() -> Unit)? = null,
) {
    val page = ArtistPageResult(sections, sectionBrowseIds)
    val topTracksSection = page.topTracksSection
    val videoSections = page.videoSections
    // "From your library" opens the library-artist page (MPLA browse ID); About sits above it, or last without it.
    val aboutBefore = page.librarySection
    sections.forEach { (title, items) ->
        if (title == aboutBefore) about?.invoke(this)
        if (items.isNotEmpty() && title != "header") {
            val browseTarget = sectionBrowseIds[title]
            val browseId = browseTarget?.first
            item(key = "section_$title") {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(modifier = Modifier.widthIn(max = 1400.dp).fillMaxWidth().padding(top = 15.dp)) {
                        val sectionTitle =
                            when {
                                title == "latest_release" -> stringResource(Res.string.artist_latest_release)
                                title == topTracksSection -> stringResource(Res.string.top_tracks)
                                else -> title
                            }
                        SectionTitle(
                            title = sectionTitle,
                            modifier = Modifier.padding(horizontal = if (isWide) 24.dp else 16.dp),
                            seeAllLabel = stringResource(Res.string.see_all),
                            showSeeAllLabel = false,
                            onClick =
                                if (browseId != null && onSectionClick != null) {
                                    { onSectionClick(browseId, browseTarget.second, sectionTitle) }
                                } else {
                                    null
                                },
                            isWide = isWide || isMedium,
                        )
                        Spacer(Modifier.height(10.dp))

                        ArtistSectionContent(
                            sectionKey = title,
                            items = items,
                            currentSongId = currentSongId,
                            isPlaying = isPlaying,
                            isLatestRelease = title == "latest_release",
                            songRows = if (title == topTracksSection) 5 else 4,
                            isTopTracks = title == topTracksSection,
                            isLibrary = title == page.librarySection,
                            isVideo = title in videoSections,
                            onItemsVisible = onItemsVisible,
                            continuationContent =
                                if (title in loadableSections && sectionContinuation != null) {
                                    { sectionContinuation(title) }
                                } else {
                                    null
                                },
                            onItemClick = onItemClick,
                            onAlbumArtworkClick = onAlbumArtworkClick,
                            onItemLongClick = onItemLongClick,
                            onPlayItem = onPlayItem,
                            isSongLiked = isSongLiked,
                            onLikeSong = onLikeSong,
                            isWide = isWide,
                            isMedium = isMedium,
                        )
                    }
                }
            }
        }
    }
    if (aboutBefore == null) about?.invoke(this)
}

@Composable
private fun ArtistHeader(
    artist: ArtistItem,
    isWide: Boolean,
    isMedium: Boolean,
    actionSize: ArtistActionSize,
    isSubscribed: Boolean,
    subscribeSuccessCount: Int,
    showSubscribe: Boolean,
    onBackClick: (() -> Unit)?,
    onMenuClick: (() -> Unit)?,
    onRefreshClick: (() -> Unit)?,
    onPlayAllClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onMixClick: () -> Unit,
    onSubscribeClick: () -> Unit,
    onUnblockClick: () -> Unit,
    description: String?,
    windowInsets: WindowInsets,
    headerVideoLayer: (@Composable (Modifier) -> Unit)?,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier.fillMaxWidth(),
        ) {
            ArtistHeaderImage(
                imageUrl = artist.banner ?: artist.thumbnail,
                onBackClick = onBackClick,
                // The action row carries the menu once it is wide enough.
                onMenuClick = if (actionSize == ArtistActionSize.Compact) onMenuClick else null,
                onRefreshClick = onRefreshClick,
                windowInsets = windowInsets,
                headerVideoLayer = headerVideoLayer,
                modifier = Modifier.matchParentSize(),
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(
                    Modifier.height(
                        when {
                            isWide -> 260.dp
                            isMedium -> 360.dp
                            else -> 220.dp
                        },
                    ),
                )
                Column(Modifier.widthIn(max = 1400.dp).fillMaxWidth()) {
                    ArtistHeaderDetails(
                        artist = artist,
                        isWide = isWide,
                        isMedium = isMedium,
                        actionSize = actionSize,
                        isSubscribed = isSubscribed,
                        subscribeSuccessCount = subscribeSuccessCount,
                        showSubscribe = showSubscribe,
                        onPlayAllClick = onPlayAllClick,
                        onShuffleClick = onShuffleClick,
                        onMixClick = onMixClick,
                        onSubscribeClick = onSubscribeClick,
                        onUnblockClick = onUnblockClick,
                        onMenuClick = onMenuClick,
                        modifier = Modifier.padding(horizontal = if (isWide) 32.dp else 20.dp, vertical = if (isWide) 24.dp else 16.dp),
                    )
                }
            }
        }
        if (!description.isNullOrBlank()) {
            ArtistAbout(
                description = description,
                modifier =
                    Modifier
                        .widthIn(max = 1400.dp)
                        .fillMaxWidth()
                        .padding(horizontal = if (isWide) 32.dp else 20.dp, vertical = 8.dp),
            )
        }
    }
}

@Composable
private fun ArtistHeaderImage(
    imageUrl: String?,
    onBackClick: (() -> Unit)?,
    onMenuClick: (() -> Unit)?,
    onRefreshClick: (() -> Unit)?,
    windowInsets: WindowInsets,
    headerVideoLayer: (@Composable (Modifier) -> Unit)?,
    modifier: Modifier,
) {
    val resolvedImageUrl = remember(imageUrl) { imageUrl?.let(::highResolutionArtworkUrl) }
    var currentUrl by remember { mutableStateOf(resolvedImageUrl) }
    var previousUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(resolvedImageUrl) {
        if (resolvedImageUrl != currentUrl) {
            previousUrl = currentUrl
            currentUrl = resolvedImageUrl
        }
    }

    val imageAlignment = BiasAlignment(0f, -0.65f)
    val surface = MaterialTheme.colorScheme.surface
    Box(modifier) {
        BlurredArtworkBackground(
            url = currentUrl,
            modifier = Modifier.fillMaxSize(),
            blurRadiusPx = with(LocalDensity.current) { 48.dp.toPx() },
            verticalBias = -0.65f,
        )
        Box(
            modifier =
                Modifier
                    .align(Alignment.Center)
                    .widthIn(max = 1400.dp)
                    .fillMaxHeight()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush =
                                Brush.horizontalGradient(
                                    0f to Color.Black,
                                    0.12f to Color.Transparent,
                                    0.88f to Color.Transparent,
                                    1f to Color.Black,
                                ),
                            blendMode = BlendMode.DstOut,
                        )
                    },
        ) {
            AsyncImage(
                url = currentUrl,
                previewUrl = previousUrl,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                alignment = imageAlignment,
            )
        }
        headerVideoLayer?.invoke(Modifier.matchParentSize())
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Color.Black.copy(alpha = 0.6f),
                        0.15f to Color.Transparent,
                        0.85f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.6f),
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.25f),
                        0.3f to Color.Transparent,
                        0.6f to surface.copy(alpha = 0.5f),
                        0.85f to surface.copy(alpha = 0.88f),
                        1f to surface,
                    ),
                ),
        )
        Row(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(windowInsets)
                    .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBackClick != null) {
                IconButton(
                    onClick = onBackClick,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.4f), CircleShape),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back), tint = Color.White)
                }
            }
            Spacer(Modifier.weight(1f))
            if (onRefreshClick != null) {
                IconButton(
                    onClick = onRefreshClick,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.4f), CircleShape),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(MetrolistIcons.Outlined.Refresh, stringResource(Res.string.artist_refresh), tint = Color.White)
                }
            }
            if (onMenuClick != null) {
                IconButton(
                    onClick = onMenuClick,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.4f), CircleShape),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        MetrolistIcons.Default.MoreVert,
                        stringResource(Res.string.artist_actions),
                        tint = Color.White,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArtistHeaderDetails(
    artist: ArtistItem,
    isWide: Boolean,
    isMedium: Boolean,
    actionSize: ArtistActionSize,
    isSubscribed: Boolean,
    subscribeSuccessCount: Int,
    showSubscribe: Boolean,
    onPlayAllClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onMixClick: () -> Unit,
    onSubscribeClick: () -> Unit,
    onUnblockClick: () -> Unit,
    onMenuClick: (() -> Unit)?,
    modifier: Modifier,
) {
    Column(modifier) {
        Text(
            text = artist.displayTitle,
            style = MaterialTheme.typography.headlineLarge,
            fontSize =
                if (isWide) {
                    44.sp
                } else if (isMedium) {
                    32.sp
                } else {
                    26.sp
                },
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        artist.subscribers?.takeIf { it.isNotBlank() }?.let { count ->
            Text(
                stringResource(Res.string.artist_subscriber_count, count),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val monthlyAudience =
            artist.monthlyListeners
                ?.let { monthlyAudienceText(it, stringResource(Res.string.monthly_audience_short)) }
        if (monthlyAudience != null) {
            Text(monthlyAudience, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(16.dp))
        ArtistActionRow(
            size = actionSize,
            artist = artist,
            isSubscribed = isSubscribed,
            subscribeSuccessCount = subscribeSuccessCount,
            showSubscribe = showSubscribe,
            unblockPadding = if (isWide) 20.dp else 14.dp,
            onPlayAllClick = onPlayAllClick,
            onShuffleClick = onShuffleClick,
            onMixClick = onMixClick,
            onSubscribeClick = onSubscribeClick,
            onUnblockClick = onUnblockClick,
            onMenuClick = onMenuClick,
        )
    }
}

private enum class ArtistActionSize { Compact, Medium, Expanded }

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ArtistActionRow(
    size: ArtistActionSize,
    artist: ArtistItem,
    isSubscribed: Boolean,
    subscribeSuccessCount: Int,
    showSubscribe: Boolean,
    unblockPadding: Dp,
    onPlayAllClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onMixClick: () -> Unit,
    onSubscribeClick: () -> Unit,
    onUnblockClick: () -> Unit,
    onMenuClick: (() -> Unit)?,
) {
    val compact = size == ArtistActionSize.Compact
    val rowHeight = 48.dp
    val subscribeLabel = stringResource(if (isSubscribed) Res.string.subscribed else Res.string.subscribe)
    val radioLabel = stringResource(Res.string.radio)
    val shuffleLabel = stringResource(Res.string.shuffle)
    val textStyle = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val tonalColors = FilledTonalToggleButtonDefaults.colors()
    val subscribeColor by animateColorAsState(
        if (isSubscribed) MaterialTheme.colorScheme.primary else tonalColors.containerColor,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
    val subscribeContentColor by animateColorAsState(
        if (isSubscribed) MaterialTheme.colorScheme.onPrimary else tonalColors.contentColor,
        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
    )
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        fun labelWidth(text: String): Dp =
            with(density) {
                textMeasurer
                    .measure(text, textStyle)
                    .size.width
                    .toDp()
            }
        val menuWidth = if (!compact && onMenuClick != null) 56.dp else 0.dp
        val connectedGap = 4.dp
        // Leave room for press expansion without shrinking the separation below 16 dp.
        val minimumSeparation = 28.dp
        val subscribeWidth =
            if (showSubscribe) {
                (labelWidth(subscribeLabel) + 24.dp).coerceAtMost(
                    (maxWidth - menuWidth - 160.dp - minimumSeparation - connectedGap * 4).coerceAtLeast(48.dp),
                )
            } else {
                0.dp
            }
        val groupSpacing = connectedGap * if (showSubscribe) 4 else 2
        val playbackWidth = maxWidth - menuWidth - subscribeWidth - groupSpacing - if (showSubscribe) minimumSeparation else 0.dp
        val radioLabelWidth = labelWidth(radioLabel) + 56.dp
        val shuffleWidth = rowHeight
        val labelRadio = playbackWidth >= radioLabelWidth * 2 + 16.dp + shuffleWidth
        val radioWidth = if (labelRadio) radioLabelWidth else rowHeight
        val playWidth = (playbackWidth - radioWidth - shuffleWidth).coerceIn(64.dp, maxOf(160.dp, radioWidth + 16.dp))
        val separation = maxWidth - menuWidth - subscribeWidth - radioWidth - shuffleWidth - playWidth - groupSpacing
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ButtonGroup(
                    overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) },
                    modifier = Modifier.weight(1f),
                    expandedRatio = 1f,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showSubscribe) {
                        customItem(
                            buttonGroupContent = {
                                val interactionSource = remember { MutableInteractionSource() }
                                Box(Modifier.animateWidth(interactionSource, 12.dp).width(subscribeWidth).height(rowHeight)) {
                                    FilledTonalToggleButton(
                                        checked = isSubscribed,
                                        onCheckedChange = { onSubscribeClick() },
                                        interactionSource = interactionSource,
                                        modifier = Modifier.fillMaxSize(),
                                        shapes =
                                            FilledTonalToggleButtonDefaults.shapesFor(rowHeight).copy(
                                                shape = MaterialTheme.shapes.small,
                                                checkedShape = MaterialTheme.shapes.medium,
                                            ),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                        colors =
                                            tonalColors.copy(
                                                containerColor = subscribeColor,
                                                contentColor = subscribeContentColor,
                                                checkedContainerColor = subscribeColor,
                                                checkedContentColor = subscribeContentColor,
                                            ),
                                    ) {
                                        Text(subscribeLabel, style = textStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    SubscribeConfetti(subscribeSuccessCount, Modifier.matchParentSize())
                                }
                            },
                            menuContent = { DropdownMenuItem(text = { Text(subscribeLabel) }, onClick = onSubscribeClick) },
                        )
                    }
                    if (showSubscribe) {
                        customItem(
                            buttonGroupContent = { Spacer(Modifier.width(separation)) },
                            menuContent = {},
                        )
                    }
                    listOf(radioLabel, shuffleLabel).forEachIndexed { index, label ->
                        val onClick = if (index == 0) onMixClick else onShuffleClick
                        val showLabel = index == 0 && labelRadio
                        customItem(
                            buttonGroupContent = {
                                val interactionSource = remember { MutableInteractionSource() }
                                val shapes =
                                    if (index == 0) {
                                        ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    } else {
                                        ButtonGroupDefaults.connectedMiddleButtonShapes()
                                    }
                                FilledTonalButton(
                                    onClick = onClick,
                                    interactionSource = interactionSource,
                                    modifier =
                                        Modifier
                                            .animateWidth(interactionSource, 12.dp)
                                            .width(if (index == 0) radioWidth else shuffleWidth)
                                            .height(rowHeight),
                                    shapes = ButtonDefaults.shapes(shape = shapes.shape, pressedShape = shapes.pressedShape),
                                    contentPadding = PaddingValues(horizontal = if (showLabel) 12.dp else 0.dp),
                                ) {
                                    Icon(
                                        if (index == 0) MetrolistIcons.Outlined.Sensors else MetrolistIcons.Default.Shuffle,
                                        if (showLabel) null else label,
                                        Modifier.size(24.dp),
                                    )
                                    if (showLabel) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(label, style = textStyle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                }
                            },
                            menuContent = { DropdownMenuItem(text = { Text(label) }, onClick = onClick) },
                        )
                    }
                    customItem(
                        buttonGroupContent = {
                            val interactionSource = remember { MutableInteractionSource() }
                            val shapes = ButtonGroupDefaults.connectedTrailingButtonShapes()
                            Button(
                                onClick = onPlayAllClick,
                                interactionSource = interactionSource,
                                modifier = Modifier.animateWidth(interactionSource, 12.dp).width(playWidth).height(rowHeight),
                                shapes = ButtonDefaults.shapes(shape = shapes.shape, pressedShape = shapes.pressedShape),
                                contentPadding = PaddingValues(0.dp),
                            ) {
                                Icon(MetrolistIcons.Default.PlayArrow, stringResource(Res.string.artist_play_all), Modifier.size(32.dp))
                            }
                        },
                        menuContent = {
                            DropdownMenuItem(text = { Text(stringResource(Res.string.artist_play_all)) }, onClick = onPlayAllClick)
                        },
                    )
                }
                if (!compact && onMenuClick != null) {
                    FilledTonalIconButton(
                        onClick = onMenuClick,
                        modifier = Modifier.size(rowHeight),
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(MetrolistIcons.Default.MoreVert, stringResource(Res.string.artist_actions), modifier = Modifier.size(24.dp))
                    }
                }
            }
            if (artist.isBlocked) {
                ArtistUnblockButton(onUnblockClick, unblockPadding)
            }
        }
    }
}

@Composable
private fun ArtistUnblockButton(
    onClick: () -> Unit,
    horizontalPadding: Dp,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.height(48.dp),
        contentPadding = PaddingValues(horizontal = horizontalPadding),
        shapes = ButtonDefaults.shapes(),
    ) {
        Icon(MetrolistIcons.Filled.Remove, null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(Res.string.unblock), fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ArtistSectionContent(
    sectionKey: String,
    items: List<YTItem>,
    currentSongId: String?,
    isPlaying: Boolean,
    isLatestRelease: Boolean,
    songRows: Int,
    isTopTracks: Boolean,
    isLibrary: Boolean,
    isVideo: Boolean,
    onItemsVisible: ((List<YTItem>) -> Unit)?,
    continuationContent: (@Composable () -> Unit)?,
    onItemClick: (YTItem) -> Unit,
    onAlbumArtworkClick: ((AlbumItem, String) -> Unit)? = null,
    onItemLongClick: (YTItem) -> Unit,
    onPlayItem: ((YTItem) -> Unit)?,
    isSongLiked: ((String) -> Boolean)?,
    onLikeSong: ((SongItem) -> Unit)?,
    isWide: Boolean,
    isMedium: Boolean,
) {
    val isSpacious = isWide || isMedium
    val horizontalPadding = if (isWide) 24.dp else 16.dp
    val showReleaseType =
        items
            .filterIsInstance<AlbumItem>()
            .mapNotNull { it.type }
            .distinct()
            .size > 1
    val release = (items.singleOrNull() as? AlbumItem)?.takeIf { isLatestRelease }
    if (release != null) {
        val menuLabel = stringResource(Res.string.more_options)
        val imageSize = if (isSpacious) 180.dp else 135.dp
        val token = "artist:$sectionKey:0"
        val artworkSource =
            AlbumArtworkSource(release, token) {
                onAlbumArtworkClick?.invoke(release, token) ?: onItemClick(release)
            }
        Surface(
            modifier = if (isWide) Modifier.padding(horizontal = 24.dp).fillMaxWidth() else artistCardModifier(false),
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .artworkMenuActions({ onItemLongClick(release) }, menuLabel)
                        .combinedClickable(
                            onClick = {
                                artworkSource.select()
                            },
                            onLongClick = { onItemLongClick(release) },
                            onLongClickLabel = menuLabel,
                        ).padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                AsyncImage(
                    release.thumbnail.orEmpty(),
                    modifier = artworkSource.modifier(uiEnhanced(6.dp, 12.dp)).size(imageSize),
                    contentScale = ContentScale.Crop,
                )
                Column(Modifier.height(imageSize).weight(1f)) {
                    Text(
                        release.title,
                        style = if (isSpacious) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (release.isExplicit) ExplicitBadge()
                        listOfNotNull(release.type, release.year).joinToString(" • ").takeIf(String::isNotBlank)?.let {
                            Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(Modifier.weight(1f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (isWide) Arrangement.Start else Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (onPlayItem != null) {
                            Button(onClick = { onPlayItem(release) }, shapes = ButtonDefaults.shapes()) {
                                Icon(MetrolistIcons.Filled.PlayArrow, null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(Res.string.play))
                            }
                        }
                    }
                }
            }
        }
    } else if (items.isVideoShelf(allowUntypedSongs = isVideo)) {
        VideoShelf(
            items = items,
            onItemClick = onItemClick,
            onItemLongClick = onItemLongClick,
            isWide = isSpacious,
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            currentSongId = currentSongId,
            isPlaying = isPlaying,
            onItemsVisible = onItemsVisible,
            continuationContent = continuationContent,
        )
    } else if (isLibrary) {
        val carouselState = rememberCarouselState { items.size + if (continuationContent != null) 1 else 0 }
        HorizontalMultiBrowseCarousel(
            state = carouselState,
            preferredItemWidth = if (isSpacious) 200.dp else 160.dp,
            itemSpacing = 12.dp,
            contentPadding = PaddingValues(0.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = horizontalPadding).carouselScroll(carouselState),
        ) { index ->
            if (index == items.size) {
                Box(Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                    continuationContent?.invoke()
                }
            } else {
                val item = items[index]
                if (item is SongItem) {
                    LaunchedEffect(item.id, item.duration) { onItemsVisible?.invoke(listOf(item)) }
                }
                YTGridItem(
                    item = item,
                    onClick = { onItemClick(item) },
                    onLongClick = { onItemLongClick(item) },
                    fillWidth = true,
                    squareArtwork = true,
                    artworkModifier = Modifier.maskClip(MaterialTheme.shapes.large),
                    carouselItemDrawInfo = carouselItemDrawInfo,
                    isCurrent = item.id == currentSongId,
                    isPlaying = isPlaying,
                    clickableMetadata = isSpacious,
                )
            }
        }
    } else if (!isVideo && items.all { it is SongItem }) {
        @Composable
        fun SongRows(songs: List<YTItem>) {
            LaunchedEffect(songs.map { it.id to (it as? SongItem)?.duration }) { onItemsVisible?.invoke(songs) }
            Column {
                songs.forEach { item ->
                    if (isWide) {
                        val song = item as SongItem
                        ArtistSongListItem(
                            song = song,
                            isCurrent = song.id == currentSongId,
                            isPlaying = isPlaying,
                            isLiked = isSongLiked?.invoke(song.id) == true,
                            onClick = { onItemClick(song) },
                            onLikeClick = onLikeSong?.let { onLike -> { onLike(song) } },
                            onMenuClick = { onItemLongClick(song) },
                        )
                    } else {
                        YTListItem(
                            item = item,
                            onClick = { onItemClick(item) },
                            onShowMenu = { onItemLongClick(item) },
                            clickableMetadata = isSpacious,
                            compactSongSubtitle = true,
                            isCurrent = item.id == currentSongId,
                            isPlaying = isPlaying,
                        )
                    }
                }
            }
        }
        if (isTopTracks) {
            Column(Modifier.fillMaxWidth().padding(horizontal = horizontalPadding)) {
                SongRows(items.take(5))
            }
        } else {
            val pages = remember(items, songRows) { items.chunked(songRows) }
            val pagerState = rememberPagerState { pages.size + if (continuationContent != null) 1 else 0 }
            val flingBehavior = PagerDefaults.flingBehavior(pagerState)
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.heightIn(min = 56.dp * songRows).carouselScroll(pagerState, flingBehavior),
                contentPadding = PaddingValues(horizontal = horizontalPadding),
                pageSpacing = if (isWide) horizontalPadding else 8.dp,
                flingBehavior = flingBehavior,
                verticalAlignment = Alignment.Top,
            ) { page ->
                if (page == pages.size) {
                    Box(Modifier.fillMaxWidth().height(56.dp * songRows), contentAlignment = Alignment.Center) {
                        continuationContent?.invoke()
                    }
                } else {
                    SongRows(pages[page])
                }
            }
        }
    } else {
        val imageSize =
            if (isVideo) {
                if (isSpacious) 320.dp else 280.dp
            } else if (isWide) {
                200.dp
            } else if (isMedium) {
                150.dp
            } else {
                currentGridThumbnailHeight()
            }
        val rowState = rememberLazyListState()
        LazyRow(
            state = rowState,
            modifier = Modifier.fillMaxWidth().carouselScroll(rowState),
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(if (isWide) 16.dp else GridTileSpacing),
        ) {
            itemsIndexed(items, key = { index, item -> "${item.id}_$index" }) { index, item ->
                if (item is SongItem) {
                    LaunchedEffect(item.id, item.duration) { onItemsVisible?.invoke(listOf(item)) }
                }
                val token = "artist:$sectionKey:$index"
                val artworkSource =
                    (item as? AlbumItem)?.let { album ->
                        AlbumArtworkSource(album, token) { onAlbumArtworkClick?.invoke(album, token) ?: onItemClick(album) }
                    }
                Box(Modifier.width(imageSize)) {
                    YTGridItem(
                        item = item,
                        onClick = {
                            if (artworkSource != null) artworkSource.select() else onItemClick(item)
                        },
                        artwork = artworkSource,
                        onLongClick = { onItemLongClick(item) },
                        onShowMenu = onItemLongClick.takeIf { item is AlbumItem },
                        imageSize = imageSize,
                        artworkAspectRatio = if (isVideo) 16f / 9f else null,
                        contentPadding = 0.dp,
                        isCurrent = item is SongItem && item.id == currentSongId,
                        isPlaying = isPlaying,
                        subtitleOverride =
                            when (item) {
                                is AlbumItem -> {
                                    listOfNotNull(
                                        item.type.takeIf { showReleaseType },
                                        item.year,
                                        item.songCount?.takeIf { it > 1 }?.let { pluralStringResource(Res.plurals.song_count, it, it) },
                                    ).joinToString(" • ")
                                }

                                is PlaylistItem -> {
                                    val count = item.songCount?.substringBefore(' ')?.toIntOrNull()
                                    when {
                                        count == null -> item.songCount.orEmpty()
                                        count > 1 -> pluralStringResource(Res.plurals.song_count, count, count)
                                        else -> ""
                                    }
                                }

                                else -> {
                                    null
                                }
                            },
                        clickableMetadata = isSpacious,
                    )
                }
            }
            if (continuationContent != null) {
                item(key = "continuation") {
                    Box(Modifier.width(imageSize).height(imageSize), contentAlignment = Alignment.Center) {
                        continuationContent()
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistSongListItem(
    song: SongItem,
    isCurrent: Boolean,
    isPlaying: Boolean,
    isLiked: Boolean,
    onClick: () -> Unit,
    onLikeClick: (() -> Unit)?,
    onMenuClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onClick)
                .onSecondaryClick(onMenuClick)
                .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.squareArtworkSlot(40.dp, song.previewAspectRatio).clip(RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(url = song.previewThumbnailUrl, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            SongThumbnailPlayingIndicator(
                isActive = isCurrent,
                isPlaying = isPlaying,
                shape = RoundedCornerShape(4.dp),
            )
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (song.isExplicit) ExplicitBadge(Modifier.padding(top = 2.dp))
        }
        if (song.id in LocalDownloadedSongIds.current) {
            Icon(
                imageVector = SongStatusIcons.Downloaded,
                contentDescription = stringResource(Res.string.downloaded),
                tint = Color.Unspecified,
                modifier = Modifier.size(11.dp).padding(horizontal = 8.dp),
            )
        }
        Text(
            text =
                listOfNotNull(
                    song.artists.joinToString { it.displayName },
                    song.duration?.let { formatDuration(it * 1000) },
                ).joinToString(" • "),
            modifier = Modifier.weight(0.7f).padding(horizontal = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        FittingText(
            text = song.playCountText.orEmpty(),
            compactText = song.playCountText?.withoutPlaybackCountLabel().orEmpty(),
            modifier = Modifier.weight(0.4f).padding(horizontal = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = song.album?.name.orEmpty(),
            modifier = Modifier.weight(0.8f).padding(horizontal = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (onLikeClick != null) {
            IconButton(onClick = onLikeClick, modifier = Modifier.size(48.dp), shapes = IconButtonDefaults.shapes()) {
                Icon(
                    imageVector = if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(if (isLiked) Res.string.unlike else Res.string.action_like),
                    tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        IconButton(onClick = onMenuClick, modifier = Modifier.size(48.dp), shapes = IconButtonDefaults.shapes()) {
            Icon(
                MetrolistIcons.Default.MoreVert,
                stringResource(Res.string.artist_actions),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Single-item cards stay readable on wide layouts instead of stretching across the page. */
private fun artistCardModifier(isWide: Boolean): Modifier =
    if (isWide) {
        Modifier.padding(horizontal = 24.dp).widthIn(max = 720.dp).fillMaxWidth()
    } else {
        Modifier.fillMaxWidth().padding(horizontal = 16.dp)
    }

@Composable
private fun ArtistAboutCard(
    artist: ArtistItem,
    description: String?,
    imageUrl: String?,
    isWide: Boolean,
    descriptionLines: Int,
    onClick: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(modifier = Modifier.widthIn(max = 1400.dp).fillMaxWidth().padding(top = 15.dp)) {
            SectionTitle(
                title = stringResource(Res.string.about),
                modifier = Modifier.padding(horizontal = if (isWide) 24.dp else 16.dp),
                isWide = isWide,
            )
            Spacer(Modifier.height(10.dp))
            Surface(
                onClick = onClick,
                modifier = artistCardModifier(isWide),
                shape = RoundedCornerShape(28.dp),
                color = if (imageUrl.isNullOrBlank()) MaterialTheme.colorScheme.surfaceContainer else Color.Transparent,
            ) {
                Box(contentAlignment = Alignment.BottomStart) {
                    if (!imageUrl.isNullOrBlank()) {
                        ArtistAboutPhoto(
                            url = imageUrl,
                            modifier = Modifier.fillMaxWidth().height(420.dp),
                            alignment = BiasAlignment(0f, -0.44f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(20.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        ArtistAboutCardText(artist, description, descriptionLines, Modifier.weight(1f))
                        Icon(
                            MetrolistIcons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.padding(bottom = 2.dp).size(28.dp),
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistAboutCardText(
    artist: ArtistItem,
    description: String?,
    descriptionLines: Int,
    modifier: Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            artist.displayTitle,
            style = MaterialTheme.typography.headlineMedium,
            fontSize = 30.sp,
            lineHeight = 33.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val monthlyAudience =
            artist.monthlyListeners
                ?.let { monthlyAudienceText(it, stringResource(Res.string.monthly_audience_short)) }
        if (monthlyAudience != null) {
            Text(monthlyAudience, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }
        if (!description.isNullOrBlank()) {
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                fontSize = 15.sp,
                lineHeight = 22.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = descriptionLines,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ArtistAbout(
    description: String,
    modifier: Modifier,
) {
    val cardColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f)
    val contentColor = MaterialTheme.colorScheme.onSurface
    val descriptionBringIntoViewRequester = remember { BringIntoViewRequester() }
    var descriptionExpanded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Surface(
        onClick = { descriptionExpanded = !descriptionExpanded },
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = cardColor,
        contentColor = contentColor,
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Text(
                stringResource(Res.string.about),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = contentColor.copy(alpha = 0.85f),
            )
            Spacer(Modifier.height(6.dp))
            ExpandableText(
                text = description,
                modifier =
                    Modifier
                        .bringIntoViewRequester(descriptionBringIntoViewRequester),
                initiallyExpanded = descriptionExpanded,
                collapsedMaxLines = 3,
                showMoreText = stringResource(Res.string.show_more),
                showLessText = stringResource(Res.string.show_less),
                bodyColor = contentColor.copy(alpha = 0.82f),
                onExpandedChange = { descriptionExpanded = it },
                onExpansionFinished = { scope.launch { descriptionBringIntoViewRequester.bringIntoView() } },
            )
        }
    }
}

@Composable
private fun ArtistAboutPhoto(
    url: String,
    modifier: Modifier = Modifier,
    alignment: Alignment = Alignment.Center,
) {
    val surface = MaterialTheme.colorScheme.surface
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainer)) {
        BlurredArtworkBackground(
            url = url,
            modifier =
                Modifier.matchParentSize().graphicsLayer {
                    alpha = 0.55f
                    colorFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(1.3f) })
                },
            blurRadiusPx = with(LocalDensity.current) { 48.dp.toPx() },
        )
        AsyncImage(
            url = url,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier =
                Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush =
                                Brush.verticalGradient(
                                    0.35f to Color.Black,
                                    0.7f to Color.Black.copy(alpha = 0.35f),
                                    1f to Color.Black.copy(alpha = 0f),
                                ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
            alignment = alignment,
        )
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(0.62f)
                .background(
                    Brush.verticalGradient(
                        0f to surface.copy(alpha = 0f),
                        0.45f to surface.copy(alpha = 0.72f),
                        1f to surface.copy(alpha = 0.92f),
                    ),
                ),
        )
    }
}
