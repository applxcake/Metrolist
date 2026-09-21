package com.metrolist.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.about
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.artist_actions
import com.metrolist.shared.generated.resources.artist_photos_title
import com.metrolist.shared.generated.resources.artist_refresh
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.error_occurred
import com.metrolist.shared.generated.resources.error_unknown
import com.metrolist.shared.generated.resources.monthly_audience_short
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.radio
import com.metrolist.shared.generated.resources.recently_selected
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.see_all
import com.metrolist.shared.generated.resources.show_less
import com.metrolist.shared.generated.resources.show_more
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.subscribe
import com.metrolist.shared.generated.resources.subscribed
import com.metrolist.shared.generated.resources.unblock
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistPhoto
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.ui.components.ExpandableText
import com.metrolist.shared.ui.components.ExplicitBadge
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.SectionTitle
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.components.YTListItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.utils.carouselScroll
import com.metrolist.shared.utils.highResolutionArtworkUrl
import com.metrolist.shared.utils.isPullToRefreshSupported
import com.metrolist.shared.utils.monthlyAudienceText
import org.jetbrains.compose.resources.stringResource

@Composable
fun ArtistScreen(
    artist: ArtistItem?,
    sections: Map<String, List<YTItem>>,
    sectionBrowseIds: Map<String, Pair<String?, String?>> = emptyMap(),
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
    showMonthlyListeners: Boolean = true,
    showSubscriberCount: Boolean = true,
    description: String? = artist?.description,
    photos: List<ArtistPhoto> = emptyList(),
    selectedPhotoUrl: String? = null,
    onPhotoClick: (ArtistPhoto) -> Unit = {},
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
                sections = sections,
                sectionBrowseIds = sectionBrowseIds,
                onItemClick = onItemClick,
                onItemLongClick = onItemLongClick,
                onSectionClick = onSectionClick,
                onPlayItem = onPlayItem,
                isSongLiked = isSongLiked,
                onLikeSong = onLikeSong,
                onBackClick = onBackClick,
                onMenuClick = onMenuClick,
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
                showMonthlyListeners = showMonthlyListeners,
                showSubscriberCount = showSubscriberCount,
                description = description,
                photos = photos,
                selectedPhotoUrl = selectedPhotoUrl,
                onPhotoClick = onPhotoClick,
                headerVideoLayer = headerVideoLayer,
            )
        }
        overlay()
    }
}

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
        if (!hasContent && onBackClick != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBackClick) {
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
                        Button(onClick = onRefresh) { Text(stringResource(Res.string.retry)) }
                    }
                }

                else -> {
                    content()
                }
            }
        }

        if (isPullToRefreshSupported) {
            PullToRefreshBox(
                isRefreshing = isLoading,
                onRefresh = onRefresh,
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
    artist: ArtistItem,
    sections: Map<String, List<YTItem>>,
    sectionBrowseIds: Map<String, Pair<String?, String?>>,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onSectionClick: ((String, String?, String) -> Unit)?,
    onPlayItem: ((YTItem) -> Unit)? = null,
    isSongLiked: ((String) -> Boolean)? = null,
    onLikeSong: ((SongItem) -> Unit)? = null,
    onBackClick: (() -> Unit)?,
    onMenuClick: (() -> Unit)?,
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
    showMonthlyListeners: Boolean = true,
    showSubscriberCount: Boolean = true,
    description: String? = artist.description,
    photos: List<ArtistPhoto> = emptyList(),
    selectedPhotoUrl: String? = null,
    onPhotoClick: (ArtistPhoto) -> Unit = {},
    headerVideoLayer: (@Composable (Modifier) -> Unit)? = null,
) {
    var showAllPhotos by remember { mutableStateOf(false) }
    if (showAllPhotos) {
        ArtistPhotos(
            photos = photos,
            selectedPhotoUrl = selectedPhotoUrl,
            onPhotoClick = onPhotoClick,
            onBackClick = { showAllPhotos = false },
            modifier = modifier,
        )
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val isWide = maxWidth >= 960.dp
        val isMedium = maxWidth >= 600.dp && !isWide

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = contentPadding,
        ) {
            item(key = "artist_header") {
                ArtistHeader(
                    artist = artist,
                    isWide = isWide,
                    isMedium = isMedium,
                    isSubscribed = isSubscribed,
                    showSubscribe = showSubscribe,
                    showMonthlyListeners = showMonthlyListeners,
                    showSubscriberCount = showSubscriberCount,
                    onBackClick = onBackClick,
                    onMenuClick = onMenuClick,
                    onRefreshClick = onRefreshClick,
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
                sections = sections,
                sectionBrowseIds = sectionBrowseIds,
                onItemClick = onItemClick,
                onItemLongClick = onItemLongClick,
                onSectionClick = onSectionClick,
                onPlayItem = onPlayItem,
                isSongLiked = isSongLiked,
                onLikeSong = onLikeSong,
                isWide = isWide,
                isMedium = isMedium,
            )

            if (photos.isNotEmpty()) {
                item(key = "artist_photos") {
                    ArtistPhotoRow(
                        photos = photos,
                        selectedPhotoUrl = selectedPhotoUrl,
                        onPhotoClick = onPhotoClick,
                    )
                }
            }

            item(key = "artist_footer_space") { Spacer(Modifier.height(24.dp)) }
        }
    }
}

private fun LazyListScope.renderArtistSections(
    sections: Map<String, List<YTItem>>,
    sectionBrowseIds: Map<String, Pair<String?, String?>>,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onSectionClick: ((String, String?, String) -> Unit)?,
    onPlayItem: ((YTItem) -> Unit)?,
    isSongLiked: ((String) -> Boolean)? = null,
    onLikeSong: ((SongItem) -> Unit)? = null,
    isWide: Boolean = false,
    isMedium: Boolean = false,
) {
    sections.forEach { (title, items) ->
        if (items.isNotEmpty() && title != "header") {
            val browseTarget = sectionBrowseIds[title]
            val browseId = browseTarget?.first
            item(key = "section_$title") {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(modifier = Modifier.widthIn(max = 1400.dp).fillMaxWidth().padding(vertical = 16.dp)) {
                        SectionTitle(
                            title = title,
                            modifier = Modifier.padding(horizontal = if (isWide) 24.dp else 16.dp),
                            seeAllLabel = stringResource(Res.string.see_all),
                            showSeeAllLabel = false,
                            onClick =
                                if (browseId != null && onSectionClick != null) {
                                    { onSectionClick(browseId, browseTarget.second, title) }
                                } else {
                                    null
                                },
                            isWide = isWide || isMedium,
                        )
                        Spacer(Modifier.height(16.dp))

                        ArtistSectionContent(
                            items = items,
                            onItemClick = onItemClick,
                            onItemLongClick = onItemLongClick,
                            onPlayItem = onPlayItem,
                            isSongLiked = isSongLiked,
                            onLikeSong = onLikeSong,
                            isWide = isWide,
                            isMedium = isMedium,
                        )

                        Spacer(Modifier.height(if (isWide) 32.dp else 20.dp))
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
    showMonthlyListeners: Boolean,
    showSubscriberCount: Boolean,
    onBackClick: (() -> Unit)?,
    onMenuClick: (() -> Unit)?,
    onRefreshClick: (() -> Unit)?,
    onShuffleClick: () -> Unit,
    onMixClick: () -> Unit,
    onSubscribeClick: () -> Unit,
    onUnblockClick: () -> Unit,
    description: String?,
    windowInsets: WindowInsets,
    headerVideoLayer: (@Composable (Modifier) -> Unit)?,
) {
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
                    showMonthlyListeners = showMonthlyListeners,
                    showSubscriberCount = showSubscriberCount,
                    onShuffleClick = onShuffleClick,
                    onMixClick = onMixClick,
                    onSubscribeClick = onSubscribeClick,
                    onUnblockClick = onUnblockClick,
                    onMenuClick = onMenuClick,
                    modifier = Modifier.padding(horizontal = if (isWide) 32.dp else 20.dp, vertical = if (isWide) 24.dp else 16.dp),
                )
                if (!description.isNullOrBlank()) {
                    ArtistAbout(
                        description = description,
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = if (isWide) 32.dp else 20.dp, vertical = 8.dp),
                    )
                }
            }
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
    val imageAlignment = BiasAlignment(0f, -0.65f)
    val surface = MaterialTheme.colorScheme.surface
    Box(modifier) {
        AsyncImage(
            url = resolvedImageUrl,
            modifier = Modifier.fillMaxSize().blur(48.dp),
            contentScale = ContentScale.Crop,
            alignment = imageAlignment,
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
                url = resolvedImageUrl,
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
                ) {
                    Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back), tint = Color.White)
                }
            }
            Spacer(Modifier.weight(1f))
            if (onRefreshClick != null) {
                IconButton(
                    onClick = onRefreshClick,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.4f), CircleShape),
                ) {
                    Icon(MetrolistIcons.Outlined.Refresh, stringResource(Res.string.artist_refresh), tint = Color.White)
                }
            }
            if (onMenuClick != null) {
                IconButton(
                    onClick = onMenuClick,
                    modifier = Modifier.background(Color.Black.copy(alpha = 0.4f), CircleShape),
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

@Composable
private fun ArtistHeaderDetails(
    artist: ArtistItem,
    isWide: Boolean,
    isMedium: Boolean,
    isSubscribed: Boolean,
    showSubscribe: Boolean,
    showMonthlyListeners: Boolean,
    showSubscriberCount: Boolean,
    onShuffleClick: () -> Unit,
    onMixClick: () -> Unit,
    onSubscribeClick: () -> Unit,
    onUnblockClick: () -> Unit,
    onMenuClick: (() -> Unit)?,
    modifier: Modifier,
) {
    Column(modifier) {
        Text(
            text = artist.title,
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
            color = Color.White,
        )
        val monthlyAudience =
            artist.monthlyListeners
                ?.let { monthlyAudienceText(it, stringResource(Res.string.monthly_audience_short)) }
        if (showMonthlyListeners && monthlyAudience != null) {
            Text(monthlyAudience, style = MaterialTheme.typography.bodyLarge, color = Color.White.copy(alpha = 0.85f))
        }
        Spacer(Modifier.height(16.dp))
        val subscriberCount = artist.subscribers?.takeIf { showSubscriberCount && it.isNotBlank() }
        val buttonPadding = if (isWide) 20.dp else 14.dp
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (showSubscribe) {
                ArtistSubscribeButton(isSubscribed, subscriberCount, onSubscribeClick, buttonPadding)
            }
            ArtistShuffleButton(onShuffleClick, buttonPadding)
            ArtistRadioButton(onMixClick, buttonPadding)
            if (artist.isBlocked) {
                ArtistUnblockButton(onUnblockClick, buttonPadding)
            }
            if (isWide && onMenuClick != null) {
                FilledTonalIconButton(onClick = onMenuClick, modifier = Modifier.size(40.dp)) {
                    Icon(MetrolistIcons.Default.MoreVert, stringResource(Res.string.artist_actions), modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
private fun ArtistSubscribeButton(
    isSubscribed: Boolean,
    subscriberCount: String?,
    onClick: () -> Unit,
    horizontalPadding: Dp,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.height(40.dp).semantics { selected = isSubscribed },
        contentPadding = PaddingValues(horizontal = horizontalPadding),
    ) {
        Text(
            stringResource(if (isSubscribed) Res.string.subscribed else Res.string.subscribe),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
        if (subscriberCount != null) {
            Spacer(Modifier.width(4.dp))
            Text(subscriberCount, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun ArtistShuffleButton(
    onClick: () -> Unit,
    horizontalPadding: Dp,
) {
    Button(
        onClick = onClick,
        modifier = Modifier.height(40.dp),
        contentPadding = PaddingValues(horizontal = horizontalPadding),
    ) {
        Icon(MetrolistIcons.Default.Shuffle, null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(Res.string.shuffle), fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ArtistRadioButton(
    onClick: () -> Unit,
    horizontalPadding: Dp,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.height(40.dp),
        contentPadding = PaddingValues(horizontal = horizontalPadding),
    ) {
        Icon(MetrolistIcons.Outlined.Sensors, null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(Res.string.radio), fontWeight = FontWeight.Bold, maxLines = 1)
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
    ) {
        Icon(MetrolistIcons.Filled.Remove, null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(Res.string.unblock), fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
private fun ArtistSectionContent(
    items: List<YTItem>,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onPlayItem: ((YTItem) -> Unit)?,
    isSongLiked: ((String) -> Boolean)?,
    onLikeSong: ((SongItem) -> Unit)?,
    isWide: Boolean,
    isMedium: Boolean,
) {
    val isSpacious = isWide || isMedium
    val horizontalPadding = if (isWide) 24.dp else 16.dp
    val release = items.singleOrNull() as? AlbumItem
    if (release != null) {
        val imageSize = if (isSpacious) 180.dp else 148.dp
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPadding)
                    .clip(RoundedCornerShape(16.dp))
                    .combinedClickable(
                        onClick = { onItemClick(release) },
                        onLongClick = { onItemLongClick(release) },
                    ).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AsyncImage(
                release.thumbnail.orEmpty(),
                modifier = Modifier.size(imageSize),
                contentScale = ContentScale.Crop,
                shape = RoundedCornerShape(12.dp),
            )
            Column(Modifier.height(imageSize).weight(1f)) {
                Text(
                    release.title,
                    style = if (isSpacious) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                listOfNotNull(release.type, release.year).joinToString(" • ").takeIf(String::isNotBlank)?.let {
                    Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.weight(1f))
                if (onPlayItem != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = { onPlayItem(release) }) {
                            Icon(MetrolistIcons.Filled.PlayArrow, null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(Res.string.play))
                        }
                        IconButton(onClick = { onItemLongClick(release) }) {
                            Icon(MetrolistIcons.Default.MoreVert, stringResource(Res.string.more_options))
                        }
                    }
                }
            }
        }
    } else if (items.all { it is SongItem }) {
        Column(modifier = Modifier.padding(horizontal = horizontalPadding)) {
            items.forEach { item ->
                if (isWide) {
                    val song = item as SongItem
                    ArtistSongListItem(
                        song = song,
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
                    )
                }
            }
        }
    } else {
        val itemWidth =
            if (isWide) {
                210.dp
            } else if (isMedium) {
                160.dp
            } else {
                140.dp
            }
        val imageSize =
            if (isWide) {
                200.dp
            } else if (isMedium) {
                150.dp
            } else {
                130.dp
            }
        val rowState = rememberLazyListState()
        LazyRow(
            state = rowState,
            modifier = Modifier.fillMaxWidth().carouselScroll(rowState),
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(if (isWide) 16.dp else 12.dp),
        ) {
            itemsIndexed(items, key = { index, item -> "${item.id}_$index" }) { _, item ->
                Box(Modifier.width(itemWidth)) {
                    YTGridItem(
                        item = item,
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongClick(item) },
                        onShowMenu = onItemLongClick,
                        imageSize = imageSize,
                        clickableMetadata = isSpacious,
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistSongListItem(
    song: SongItem,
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
                .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            url = song.thumbnail,
            modifier = Modifier.size(40.dp),
            contentScale = ContentScale.Crop,
            shape = RoundedCornerShape(4.dp),
        )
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
        Text(
            text = song.artists.joinToString { it.name },
            modifier = Modifier.weight(0.7f).padding(horizontal = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = song.playCountText.orEmpty(),
            modifier = Modifier.weight(0.4f).padding(horizontal = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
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
            IconButton(onClick = onLikeClick, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = if (isLiked) MetrolistIcons.Filled.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(Res.string.action_like),
                    tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        IconButton(onClick = onMenuClick, modifier = Modifier.size(48.dp)) {
            Icon(
                MetrolistIcons.Default.MoreVert,
                stringResource(Res.string.artist_actions),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ArtistPhotoRow(
    photos: List<ArtistPhoto>,
    selectedPhotoUrl: String?,
    onPhotoClick: (ArtistPhoto) -> Unit,
) {
    Column(Modifier.fillMaxWidth().widthIn(max = 1400.dp).padding(bottom = 24.dp)) {
        SectionTitle(
            title = stringResource(Res.string.artist_photos_title),
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        val photoRowState = rememberLazyListState()
        LazyRow(
            state = photoRowState,
            modifier = Modifier.fillMaxWidth().carouselScroll(photoRowState),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(photos, key = { it.url }) { photo ->
                val selected = photo.url == selectedPhotoUrl
                Card(
                    onClick = { onPhotoClick(photo) },
                    modifier = Modifier.size(120.dp),
                    border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                ) {
                    Box(Modifier.fillMaxSize()) {
                        AsyncImage(photo.url, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        if (selected) {
                            Icon(
                                MetrolistIcons.Default.Check,
                                stringResource(Res.string.recently_selected),
                                tint = Color.White,
                                modifier =
                                    Modifier
                                        .align(
                                            Alignment.BottomEnd,
                                        ).padding(8.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistPhotos(
    photos: List<ArtistPhoto>,
    selectedPhotoUrl: String?,
    onPhotoClick: (ArtistPhoto) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier,
) {
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBackClick) {
                Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, stringResource(Res.string.back))
            }
            Text(
                stringResource(Res.string.artist_photos_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Adaptive(280.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(photos, key = { it.url }) { photo ->
                val selected = photo.url == selectedPhotoUrl
                Card(
                    onClick = { onPhotoClick(photo) },
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
                    border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Box(Modifier.fillMaxSize()) {
                        AsyncImage(photo.url, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        if (selected) {
                            Icon(
                                MetrolistIcons.Default.Check,
                                stringResource(Res.string.recently_selected),
                                tint = Color.White,
                                modifier =
                                    Modifier
                                        .align(
                                            Alignment.BottomEnd,
                                        ).padding(12.dp)
                                        .background(MaterialTheme.colorScheme.primary, CircleShape),
                            )
                        }
                    }
                }
            }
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
    var descriptionHeight by remember { mutableIntStateOf(0) }
    LaunchedEffect(descriptionExpanded, descriptionHeight) {
        if (descriptionExpanded) descriptionBringIntoViewRequester.bringIntoView()
    }
    Surface(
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
                        .bringIntoViewRequester(descriptionBringIntoViewRequester)
                        .onSizeChanged { descriptionHeight = it.height },
                initiallyExpanded = false,
                collapsedMaxLines = 3,
                showMoreText = stringResource(Res.string.show_more),
                showLessText = stringResource(Res.string.show_less),
                bodyColor = contentColor.copy(alpha = 0.82f),
                onExpandedChange = { descriptionExpanded = it },
            )
        }
    }
}
