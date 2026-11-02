@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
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
import com.metrolist.shared.model.previewAspectRatio
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.settings.displayName
import com.metrolist.shared.settings.displayTitle
import com.metrolist.shared.ui.components.BlurredArtworkBackground
import com.metrolist.shared.ui.components.CarouselControls
import com.metrolist.shared.ui.components.ExpandableText
import com.metrolist.shared.ui.components.ExplicitBadge
import com.metrolist.shared.ui.components.FittingText
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.LocalDownloadedSongIds
import com.metrolist.shared.ui.components.RefreshIndicator
import com.metrolist.shared.ui.components.SectionTitle
import com.metrolist.shared.ui.components.SongThumbnailPlayingIndicator
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.components.YTListItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.components.squareArtworkSlot
import com.metrolist.shared.ui.components.withStaticCorners
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.SongStatusIcons
import com.metrolist.shared.ui.menu.onSecondaryClick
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
    showSubscribe: Boolean = false,
    onSubscribeClick: () -> Unit = {},
    onUnblockClick: () -> Unit = {},
    description: String? = artist?.description,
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
                showSubscribe = showSubscribe,
                onSubscribeClick = onSubscribeClick,
                onUnblockClick = onUnblockClick,
                description = description,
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
    showSubscribe: Boolean = false,
    onSubscribeClick: () -> Unit = {},
    onUnblockClick: () -> Unit = {},
    description: String? = artist.description,
    headerVideoLayer: (@Composable (Modifier) -> Unit)? = null,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val isWide = maxWidth >= 960.dp
        val isMedium = maxWidth >= 600.dp && !isWide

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
                    isSubscribed = isSubscribed,
                    showSubscribe = showSubscribe,
                    onBackClick = onBackClick,
                    onMenuClick = onMenuClick,
                    onRefreshClick = onRefreshClick,
                    onPlayAllClick = onPlayAllClick,
                    onShuffleClick = onShuffleClick,
                    onMixClick = onMixClick,
                    onSubscribeClick = onSubscribeClick,
                    onUnblockClick = onUnblockClick,
                    description = description,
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
                onItemLongClick = onItemLongClick,
                onSectionClick = onSectionClick,
                onPlayItem = onPlayItem,
                isSongLiked = isSongLiked,
                onLikeSong = onLikeSong,
                isWide = isWide,
                isMedium = isMedium,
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
    onItemLongClick: (YTItem) -> Unit,
    onSectionClick: ((String, String?, String) -> Unit)?,
    onPlayItem: ((YTItem) -> Unit)?,
    isSongLiked: ((String) -> Boolean)? = null,
    onLikeSong: ((SongItem) -> Unit)? = null,
    isWide: Boolean = false,
    isMedium: Boolean = false,
) {
    val topTracksSection = ArtistPageResult(sections, sectionBrowseIds).topTracksSection
    sections.forEach { (title, items) ->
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
                            items = items,
                            currentSongId = currentSongId,
                            isPlaying = isPlaying,
                            isLatestRelease = title == "latest_release",
                            songRows = if (title == topTracksSection) 5 else 4,
                            onItemsVisible = onItemsVisible,
                            continuationContent =
                                if (title in loadableSections && sectionContinuation != null) {
                                    { sectionContinuation(title) }
                                } else {
                                    null
                                },
                            onItemClick = onItemClick,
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
}

@Composable
private fun ArtistHeader(
    artist: ArtistItem,
    isWide: Boolean,
    isMedium: Boolean,
    isSubscribed: Boolean,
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
                onMenuClick = if (isWide) null else onMenuClick,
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
                        isSubscribed = isSubscribed,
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
    isSubscribed: Boolean,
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
        val monthlyAudience =
            artist.monthlyListeners
                ?.let { monthlyAudienceText(it, stringResource(Res.string.monthly_audience_short)) }
        if (monthlyAudience != null) {
            Text(monthlyAudience, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(16.dp))
        val subscriberCount = artist.subscribers?.takeIf { it.isNotBlank() }
        val buttonPadding = if (isWide) 20.dp else 14.dp
        Layout(
            modifier = Modifier.fillMaxWidth(),
            content = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (showSubscribe) {
                        ArtistSubscribeButton(
                            isSubscribed,
                            subscriberCount,
                            onSubscribeClick,
                            buttonPadding,
                            Modifier.weight(1f, fill = false),
                        )
                    }
                    if (artist.isBlocked) {
                        ArtistUnblockButton(onUnblockClick, buttonPadding)
                    }
                    if (isWide && onMenuClick != null) {
                        FilledTonalIconButton(
                            onClick = onMenuClick,
                            modifier = Modifier.size(40.dp),
                            shapes = IconButtonDefaults.shapes(),
                        ) {
                            Icon(
                                MetrolistIcons.Default.MoreVert,
                                stringResource(Res.string.artist_actions),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
                ArtistPlaybackButtons(false, onPlayAllClick, onShuffleClick, onMixClick)
                ArtistPlaybackButtons(true, onPlayAllClick, onShuffleClick, onMixClick)
            },
        ) { measurables, constraints ->
            val buttonConstraints = Constraints(maxHeight = constraints.maxHeight)
            val compact = measurables[1].measure(buttonConstraints)
            val gap = 8.dp.roundToPx()
            // Reserve the compact group before measuring long subscription labels and counts.
            val leading =
                measurables[0].measure(
                    buttonConstraints.copy(maxWidth = (constraints.maxWidth - compact.width - gap).coerceAtLeast(0)),
                )
            val expanded = measurables[2].measure(buttonConstraints)
            val availableWidth = constraints.maxWidth - leading.width - if (leading.width > 0) gap else 0
            val playback = if (expanded.width <= availableWidth) expanded else compact
            val height = constraints.constrainHeight(maxOf(leading.height, playback.height))
            layout(constraints.maxWidth, height) {
                leading.placeRelative(0, (height - leading.height) / 2)
                playback.placeRelative(constraints.maxWidth - playback.width, (height - playback.height) / 2)
            }
        }
    }
}

@Composable
private fun ArtistPlaybackButtons(
    showShuffleLabel: Boolean,
    onPlayAllClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onMixClick: () -> Unit,
) {
    val labels = listOf(stringResource(Res.string.artist_play_all), stringResource(Res.string.shuffle), stringResource(Res.string.radio))
    val icons = listOf(MetrolistIcons.AutoMirrored.Filled.PlaylistPlay, MetrolistIcons.Default.Shuffle, MetrolistIcons.Default.Radio)
    val callbacks = listOf(onPlayAllClick, onShuffleClick, onMixClick)
    ButtonGroup(
        overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) },
        expandedRatio = 1f,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            customItem(
                buttonGroupContent = {
                    val showLabel = index == 1 && showShuffleLabel
                    val shapes =
                        when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            1 -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                            else -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        }.withStaticCorners()
                    Button(
                        onClick = callbacks[index],
                        modifier = Modifier.height(40.dp).then(if (showLabel) Modifier else Modifier.width(48.dp)),
                        shapes = ButtonDefaults.shapes(shape = shapes.shape, pressedShape = shapes.pressedShape),
                        contentPadding = PaddingValues(horizontal = if (showLabel) 12.dp else 0.dp),
                    ) {
                        Icon(icons[index], if (showLabel) null else label, Modifier.size(20.dp))
                        if (showLabel) {
                            Spacer(Modifier.width(8.dp))
                            Text(label, maxLines = 1, softWrap = false)
                        }
                    }
                },
                menuContent = {
                    DropdownMenuItem(text = { Text(label) }, onClick = callbacks[index])
                },
            )
        }
    }
}

@Composable
private fun ArtistSubscribeButton(
    isSubscribed: Boolean,
    subscriberCount: String?,
    onClick: () -> Unit,
    horizontalPadding: Dp,
    modifier: Modifier = Modifier,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.height(40.dp).semantics { selected = isSubscribed },
        contentPadding = PaddingValues(horizontal = horizontalPadding),
        shapes = ButtonDefaults.shapes(),
    ) {
        Text(
            stringResource(if (isSubscribed) Res.string.subscribed else Res.string.subscribe),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        if (subscriberCount != null) {
            Spacer(Modifier.width(4.dp))
            Text(subscriberCount, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
        modifier = Modifier.height(40.dp),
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
    items: List<YTItem>,
    currentSongId: String?,
    isPlaying: Boolean,
    isLatestRelease: Boolean,
    songRows: Int,
    onItemsVisible: ((List<YTItem>) -> Unit)?,
    continuationContent: (@Composable () -> Unit)?,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onPlayItem: ((YTItem) -> Unit)?,
    isSongLiked: ((String) -> Boolean)?,
    onLikeSong: ((SongItem) -> Unit)?,
    isWide: Boolean,
    isMedium: Boolean,
) {
    val isSpacious = isWide || isMedium
    val scope = rememberCoroutineScope()
    val horizontalPadding = if (isWide) 24.dp else 16.dp
    val showReleaseType =
        items
            .filterIsInstance<AlbumItem>()
            .mapNotNull { it.type }
            .distinct()
            .size > 1
    val release = (items.singleOrNull() as? AlbumItem)?.takeIf { isLatestRelease }
    if (release != null) {
        val imageSize = if (isSpacious) 180.dp else 135.dp
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding)
                    .clip(RoundedCornerShape(uiEnhanced(8.dp, 16.dp)))
                    .combinedClickable(
                        onClick = { onItemClick(release) },
                        onLongClick = { onItemLongClick(release) },
                    ).onSecondaryClick { onItemLongClick(release) },
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AsyncImage(
                release.thumbnail.orEmpty(),
                modifier = Modifier.size(imageSize),
                contentScale = ContentScale.Crop,
                shape = RoundedCornerShape(uiEnhanced(6.dp, 12.dp)),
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
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (onPlayItem != null) {
                        Button(onClick = { onPlayItem(release) }, shapes = ButtonDefaults.shapes()) {
                            Icon(MetrolistIcons.Filled.PlayArrow, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(Res.string.play))
                        }
                    }
                    IconButton(onClick = { onItemLongClick(release) }, shapes = IconButtonDefaults.shapes()) {
                        Icon(MetrolistIcons.Default.MoreVert, stringResource(Res.string.more_options))
                    }
                }
            }
        }
    } else if (items.all { it is SongItem }) {
        val pages = remember(items, songRows) { items.chunked(songRows) }
        val pagerState = rememberPagerState { pages.size + if (continuationContent != null) 1 else 0 }
        val flingBehavior = PagerDefaults.flingBehavior(pagerState)
        CarouselControls(
            state = pagerState,
            onPrevious = { scope.launch { pagerState.animateScrollToPage((pagerState.currentPage - 1).coerceAtLeast(0)) } },
            onNext = {
                scope.launch {
                    pagerState.animateScrollToPage(
                        (pagerState.currentPage + 1).coerceAtMost(pagerState.pageCount - 1),
                    )
                }
            },
            onScrollFinished = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage) } },
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.heightIn(min = 56.dp * songRows).carouselScroll(pagerState, flingBehavior),
                contentPadding = PaddingValues(horizontal = horizontalPadding),
                pageSpacing = 8.dp,
                flingBehavior = flingBehavior,
                verticalAlignment = Alignment.Top,
            ) { page ->
                if (page == pages.size) {
                    Box(Modifier.fillMaxWidth().height(56.dp * songRows), contentAlignment = Alignment.Center) {
                        continuationContent?.invoke()
                    }
                } else {
                    LaunchedEffect(pages[page].map { it.id to (it as? SongItem)?.duration }) { onItemsVisible?.invoke(pages[page]) }
                    Column {
                        pages[page].forEach { item ->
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
            }
        }
    } else {
        val imageSize =
            if (isWide) {
                200.dp
            } else if (isMedium) {
                150.dp
            } else {
                currentGridThumbnailHeight()
            }
        val rowState = rememberLazyListState()
        CarouselControls(
            state = rowState,
            onPrevious = {
                scope.launch {
                    rowState.animateScrollBy(
                        -rowState.layoutInfo.viewportSize.width
                            .toFloat(),
                    )
                }
            },
            onNext = {
                scope.launch {
                    rowState.animateScrollBy(
                        rowState.layoutInfo.viewportSize.width
                            .toFloat(),
                    )
                }
            },
        ) {
            LazyRow(
                state = rowState,
                modifier = Modifier.fillMaxWidth().carouselScroll(rowState),
                contentPadding = PaddingValues(horizontal = horizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(if (isWide) 16.dp else GridTileSpacing),
            ) {
                itemsIndexed(items, key = { index, item -> "${item.id}_$index" }) { _, item ->
                    if (item is SongItem) {
                        LaunchedEffect(item.id, item.duration) { onItemsVisible?.invoke(listOf(item)) }
                    }
                    Box(Modifier.width(imageSize)) {
                        YTGridItem(
                            item = item,
                            onClick = { onItemClick(item) },
                            onLongClick = { onItemLongClick(item) },
                            onShowMenu = onItemLongClick.takeIf { item is AlbumItem },
                            imageSize = imageSize,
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
