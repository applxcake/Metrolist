@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)

package com.metrolist.shared.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.carousel.HorizontalCenteredHeroCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.about
import com.metrolist.shared.generated.resources.artist_monthly_audience
import com.metrolist.shared.generated.resources.artist_photo_content_description
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.could_not_load_info
import com.metrolist.shared.generated.resources.genres
import com.metrolist.shared.generated.resources.lastfm_link_text
import com.metrolist.shared.generated.resources.lastfm_profile_hint
import com.metrolist.shared.generated.resources.no_bio_hint
import com.metrolist.shared.generated.resources.no_bio_title
import com.metrolist.shared.generated.resources.show_less
import com.metrolist.shared.generated.resources.show_more
import com.metrolist.shared.generated.resources.subscribers
import com.metrolist.shared.generated.resources.total_views
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.ExpandableText
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.utils.carouselScroll
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.utils.monthlyListenersCount
import com.metrolist.shared.viewmodels.AboutArtistViewModel
import com.metrolist.shared.viewmodels.ArtistPhoto
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun AboutArtistContent(
    artistName: String,
    info: ArtistItem?,
    uiState: AboutArtistViewModel.AboutArtistUiState,
    photoActions: ArtistPhotoActions,
    onBackClick: () -> Unit,
) {
    val galleryPhotos =
        uiState.lastFmData
            ?.photos
            .orEmpty()
            .ifEmpty { listOfNotNull(info?.thumbnail?.takeIf(String::isNotBlank)?.let(::ArtistPhoto)) }
    val galleryState = rememberCarouselState { galleryPhotos.size }
    val context = LocalPlatformContext.current
    val imageLoader = SingletonImageLoader.get(context)
    val scope = rememberCoroutineScope()
    // The viewer opens on viewerStart; whichever photo it shows on close morphs back into its thumbnail.
    var viewerOpen by rememberSaveable { mutableStateOf(false) }
    var viewerStart by rememberSaveable { mutableIntStateOf(0) }
    var viewerPreview by remember { mutableStateOf<ArtistPhotoPreview?>(null) }

    // Gallery input waits until the viewer is fully closed, so nothing moves under a running morph.
    val viewerVisibility = remember { MutableTransitionState(false) }
    // A restored viewer waits here until the gallery reloads; ArtistPhotoViewer needs at least one photo.
    viewerVisibility.targetState = viewerOpen && galleryPhotos.isNotEmpty()
    val galleryInteractive = viewerVisibility.isIdle && !viewerVisibility.currentState
    var viewerPhotoUrl by rememberSaveable { mutableStateOf<String?>(null) }
    var viewerLastPage by rememberSaveable { mutableIntStateOf(0) }
    val viewerPage = artistPhotoIndex(galleryPhotos, viewerPhotoUrl, viewerLastPage)
    var hadGalleryPhotos by remember { mutableStateOf(galleryPhotos.isNotEmpty()) }
    LaunchedEffect(galleryPhotos) {
        if (galleryPhotos.isEmpty() && hadGalleryPhotos) viewerOpen = false
        hadGalleryPhotos = galleryPhotos.isNotEmpty()
    }
    var photoJob by remember { mutableStateOf<Job?>(null) }

    fun openPhoto(index: Int) {
        if (!galleryInteractive || photoJob?.isActive == true) return
        photoJob =
            scope.launch {
                // Start the morph from a fully visible thumbnail, not a peeking neighbour.
                if (galleryPhotos.size > 1 && galleryState.currentItem != index) galleryState.animateScrollToItem(index)
                viewerPreview = artistPhotoPreview(imageLoader, context, galleryPhotos[index].url)
                viewerStart = index
                viewerLastPage = index
                viewerPhotoUrl = galleryPhotos[index].url
                viewerOpen = true
            }
    }

    fun closePhoto() {
        if (!viewerOpen || photoJob?.isActive == true) return
        photoJob =
            scope.launch {
                // Settle the carousel on the viewer's photo before the morph starts, so it lands on its thumbnail.
                if (galleryPhotos.size > 1) galleryState.scrollToItem(viewerPage ?: 0)
                viewerOpen = false
            }
    }

    SharedTransitionLayout {
        Box(Modifier.fillMaxSize()) {
            Scaffold(
                topBar = {
                    TopAppBar(
                        title = {
                            Text(
                                text = artistName,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        navigationIcon = {
                            IconButton(onClick = onBackClick) {
                                Icon(
                                    imageVector = MetrolistIcons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(Res.string.back),
                                )
                            }
                        },
                        colors =
                            TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                    )
                },
            ) { padding ->
                when {
                    uiState.isLoading && uiState.lastFmData == null -> {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            ContainedLoadingIndicator()
                        }
                    }

                    uiState.hasError && uiState.lastFmData == null -> {
                        LazyColumn(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .padding(padding),
                            contentPadding = PaddingValues(bottom = 32.dp),
                        ) {
                            val heroImage = info?.thumbnail
                            if (!heroImage.isNullOrBlank()) {
                                item(key = "hero") {
                                    AsyncImage(
                                        url = heroImage,
                                        contentDescription = null,
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .height(300.dp)
                                                .padding(horizontal = 16.dp)
                                                .clip(RoundedCornerShape(16.dp)),
                                        contentScale = ContentScale.Crop,
                                    )
                                }
                            }

                            item(key = "error") {
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp)
                                            .padding(top = 24.dp),
                                ) {
                                    Text(
                                        text = artistName,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Spacer(Modifier.height(16.dp))
                                    LastfmHintCard(
                                        title = stringResource(Res.string.could_not_load_info),
                                        bodyText = stringResource(Res.string.lastfm_profile_hint),
                                        artistName = artistName,
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        val tags = uiState.lastFmData?.tags.orEmpty()

                        val lastFmSummary = uiState.lastFmData?.summary
                        val description = info?.description?.takeIf { it.isNotBlank() } ?: lastFmSummary
                        val listenerCount = monthlyListenersCount(info?.monthlyListeners)
                        LaunchedEffect(galleryPhotos, imageLoader, context) {
                            if (galleryPhotos.size <= 1) return@LaunchedEffect
                            val prefetched = mutableSetOf<String>()
                            snapshotFlow {
                                val startIndex = galleryState.currentItem + 1
                                startIndex to galleryPhotos.drop(startIndex).take(GALLERY_PREFETCH_COUNT).map(ArtistPhoto::url)
                            }.distinctUntilChanged()
                                .collectLatest { (startIndex, urls) ->
                                    val newUrls = urls.filter(prefetched::add)
                                    Logger.d(
                                        TAG,
                                        "carousel item=${startIndex - 1} preloading start=$startIndex count=${newUrls.size}",
                                    )
                                    newUrls.forEach { url ->
                                        imageLoader.enqueue(artistPhotoRequest(context, url))
                                    }
                                }
                        }

                        @Composable
                        fun Gallery(heightLimit: Dp) {
                            val navigating = isNavTransitionRunning()
                            val cardGradient by navGradientStrength(settled = 0f)

                            @Composable
                            fun GalleryPhoto(index: Int) {
                                val photo = galleryPhotos.getOrNull(index) ?: return
                                val photoDescription = stringResource(Res.string.artist_photo_content_description, artistName)
                                // The whole gallery hides behind the open viewer, so swiping there never toggles a thumbnail.
                                AnimatedVisibility(visible = !viewerOpen, enter = fadeIn(), exit = fadeOut()) {
                                    ArtistPhotoImage(
                                        url = photo.url,
                                        contentDescription = photoDescription,
                                        modifier =
                                            Modifier
                                                .fillMaxSize()
                                                .sharedElement(
                                                    rememberSharedContentState(artistPhotoSharedKey(photo.url)),
                                                    animatedVisibilityScope = this,
                                                    boundsTransform = ArtistPhotoBoundsTransform,
                                                ).clip(MaterialTheme.shapes.large)
                                                .clickable(enabled = galleryInteractive) { openPhoto(index) },
                                    )
                                }
                            }
                            if (galleryPhotos.size == 1) {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    Box(
                                        Modifier
                                            .padding(horizontal = 16.dp)
                                            .widthIn(max = minOf(GALLERY_MAX_WIDTH, heightLimit * GALLERY_RATIO))
                                            .fillMaxWidth()
                                            .aspectRatio(GALLERY_RATIO),
                                    ) {
                                        Box(
                                            Modifier
                                                .artistPhotoNavTransition(galleryPhotos[0].url, MaterialTheme.shapes.large)
                                                .fillMaxSize(),
                                        ) {
                                            GalleryPhoto(0)
                                            if (navigating) {
                                                ArtistAboutPhoto(
                                                    url = galleryPhotos[0].url,
                                                    gradient = { cardGradient },
                                                    modifier = Modifier.fillMaxSize().clip(MaterialTheme.shapes.large),
                                                )
                                            }
                                        }
                                    }
                                }
                            } else {
                                // Carousel items are laid out at one size, then translated and masked in a layer that shared
                                // elements can't see. A stand-in at the hero's on-screen bounds takes the morph instead. It stays
                                // composed but invisible at rest, because a shared element needs bounds before leaving.
                                var galleryCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
                                var heroBounds by remember { mutableStateOf<Rect?>(null) }
                                BoxWithConstraints(
                                    modifier =
                                        Modifier
                                            .padding(top = 8.dp)
                                            .fillMaxWidth()
                                            .onPlaced { galleryCoordinates = it },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    // The hero item spans the width left after the padding and both peeking neighbours. The carousel
                                    // itself shrinks to fit, because a capped item width would break currentItem tracking.
                                    val peekWidth = 32.dp + (CAROUSEL_SMALL_ITEM + CAROUSEL_SPACING) * 2
                                    val focusedWidth = minOf(minOf(maxWidth, GALLERY_MAX_WIDTH) - peekWidth, heightLimit * GALLERY_RATIO)
                                    val carouselWidth = focusedWidth + peekWidth
                                    HorizontalCenteredHeroCarousel(
                                        state = galleryState,
                                        minSmallItemWidth = CAROUSEL_SMALL_ITEM,
                                        maxSmallItemWidth = CAROUSEL_SMALL_ITEM,
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        itemSpacing = CAROUSEL_SPACING,
                                        userScrollEnabled = galleryInteractive,
                                        modifier =
                                            Modifier
                                                .width(carouselWidth)
                                                .height(focusedWidth / GALLERY_RATIO)
                                                .carouselScroll(galleryState),
                                    ) { index ->
                                        val isHero = index == galleryState.currentItem
                                        Box(
                                            Modifier
                                                .fillMaxSize()
                                                .graphicsLayer { alpha = if (isHero && navigating && heroBounds != null) 0f else 1f }
                                                .maskClip(MaterialTheme.shapes.large)
                                                .onGloballyPositioned { item ->
                                                    val gallery = galleryCoordinates?.takeIf { it.isAttached }
                                                    if (isHero && gallery != null) {
                                                        val itemBounds = gallery.localBoundingBoxOf(item, clipBounds = false)
                                                        heroBounds = carouselItemDrawInfo.maskRect.translate(itemBounds.topLeft)
                                                    }
                                                },
                                        ) {
                                            GalleryPhoto(index)
                                        }
                                    }
                                    heroBounds?.takeUnless(Rect::isEmpty)?.let { bounds ->
                                        val url = galleryPhotos.getOrNull(galleryState.currentItem)?.url ?: return@let
                                        ArtistAboutPhoto(
                                            url = url,
                                            gradient = { cardGradient },
                                            modifier =
                                                Modifier
                                                    .align(Alignment.TopStart)
                                                    .absoluteOffset { bounds.topLeft.round() }
                                                    .artistPhotoNavTransition(url, MaterialTheme.shapes.large)
                                                    .size(with(LocalDensity.current) { bounds.size.toDpSize() })
                                                    .graphicsLayer { alpha = if (navigating) 1f else 0f }
                                                    .clip(MaterialTheme.shapes.large),
                                        )
                                    }
                                }
                            }
                        }

                        fun LazyListScope.details() {
                            val subscribers = info?.subscribers
                            val hasListeners = !listenerCount.isNullOrBlank()
                            val hasSubscribers = !subscribers.isNullOrBlank()
                            if (hasListeners || hasSubscribers) {
                                item(key = "stats") {
                                    Row(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp)
                                                .padding(top = 24.dp),
                                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                                    ) {
                                        if (hasListeners) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = listenerCount.orEmpty(),
                                                    style = MaterialTheme.typography.headlineMedium,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = stringResource(Res.string.artist_monthly_audience),
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        if (hasSubscribers) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = subscribers.orEmpty(),
                                                    style = MaterialTheme.typography.headlineMedium,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                                Text(
                                                    text = stringResource(Res.string.subscribers),
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (!description.isNullOrBlank()) {
                                item(key = "description") {
                                    Column(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp)
                                                .padding(top = 24.dp),
                                    ) {
                                        Text(
                                            text = stringResource(Res.string.about),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        ExpandableText(
                                            text = description,
                                            collapsedMaxLines = 6,
                                            showMoreText = stringResource(Res.string.show_more),
                                            showLessText = stringResource(Res.string.show_less),
                                        )
                                    }
                                }
                            }

                            if (tags.isNotEmpty()) {
                                item(key = "tags") {
                                    Column(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp)
                                                .padding(top = 24.dp),
                                    ) {
                                        Text(
                                            text = stringResource(Res.string.genres),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            items(tags) { tag ->
                                                Surface(
                                                    shape = RoundedCornerShape(100.dp),
                                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                                ) {
                                                    Text(
                                                        text = tag,
                                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            val viewCount = info?.viewCount
                            if (!viewCount.isNullOrBlank()) {
                                item(key = "views") {
                                    Column(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp)
                                                .padding(top = 24.dp),
                                    ) {
                                        Text(
                                            text = stringResource(Res.string.total_views),
                                            style = MaterialTheme.typography.titleLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Spacer(Modifier.height(12.dp))
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Icon(
                                                imageVector = MetrolistIcons.Outlined.Info,
                                                contentDescription = null,
                                                modifier = Modifier.size(20.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = viewCount,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }

                            if (description.isNullOrBlank() && !uiState.isLoading) {
                                item(key = "no_bio_hint") {
                                    Column(
                                        modifier =
                                            Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp)
                                                .padding(top = 16.dp),
                                    ) {
                                        LastfmHintCard(
                                            title = stringResource(Res.string.no_bio_title),
                                            bodyText = stringResource(Res.string.no_bio_hint),
                                            artistName = artistName,
                                        )
                                    }
                                }
                            }
                        }

                        BoxWithConstraints(
                            modifier = Modifier.fillMaxSize().padding(padding),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            if (maxWidth >= WIDE_LAYOUT_WIDTH) {
                                val availableHeight = maxHeight
                                // The gallery stays put beside the details, which scroll on their own.
                                Row(Modifier.widthIn(max = 1400.dp).fillMaxSize()) {
                                    Column(Modifier.width(GALLERY_MAX_WIDTH).padding(vertical = 16.dp)) {
                                        if (galleryPhotos.isNotEmpty()) Gallery(availableHeight - 32.dp)
                                    }
                                    LazyColumn(
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                        contentPadding = PaddingValues(bottom = 32.dp),
                                        userScrollEnabled = galleryInteractive,
                                    ) { details() }
                                }
                            } else {
                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(bottom = 32.dp),
                                    userScrollEnabled = galleryInteractive,
                                ) {
                                    if (galleryPhotos.isNotEmpty()) item(key = "gallery") { Gallery(Dp.Infinity) }
                                    details()
                                }
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(visibleState = viewerVisibility, enter = EnterTransition.None, exit = ExitTransition.None) {
                ArtistPhotoViewer(
                    photos = galleryPhotos,
                    initialIndex = viewerPage ?: viewerStart,
                    initialPreview = viewerPreview,
                    artistName = artistName,
                    actions = photoActions,
                    visibilityScope = this,
                    onPageChange = { index ->
                        viewerLastPage = index
                        viewerPhotoUrl = galleryPhotos.getOrNull(index)?.url
                    },
                    onDismiss = ::closePhoto,
                )
            }
        }
    }
}

private const val TAG = "AboutArtist"
private const val GALLERY_PREFETCH_COUNT = 10
private val GALLERY_MAX_WIDTH = 520.dp
private val WIDE_LAYOUT_WIDTH = 960.dp
private val CAROUSEL_SMALL_ITEM = 32.dp
private val CAROUSEL_SPACING = 12.dp

@Composable
private fun LastfmHintCard(
    title: String,
    bodyText: String,
    artistName: String,
) {
    val uriHandler = LocalUriHandler.current
    val lastfmUrl = LastFM.artistPageUrl(artistName)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = bodyText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(
                onClick = {
                    runCatching { uriHandler.openUri(lastfmUrl) }
                        .onFailure { Logger.w(TAG, "unable to open Last.fm profile", it) }
                },
                modifier = Modifier.align(Alignment.End),
            ) {
                Text(stringResource(Res.string.lastfm_link_text))
            }
        }
    }
}
