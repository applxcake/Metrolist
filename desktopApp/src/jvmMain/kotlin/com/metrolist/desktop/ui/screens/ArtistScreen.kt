/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.desktop.generated.resources.Res
import com.metrolist.desktop.generated.resources.artist_subscribers
import com.metrolist.desktop.generated.resources.library_filter_albums
import com.metrolist.desktop.generated.resources.library_filter_playlists
import com.metrolist.desktop.generated.resources.new_releases
import com.metrolist.desktop.generated.resources.settings_content_show_monthly_listeners
import com.metrolist.desktop.state.ArtistState
import com.metrolist.desktop.state.AuthState
import com.metrolist.desktop.state.HomeState
import com.metrolist.desktop.state.PlayerState
import com.metrolist.desktop.state.PlaylistAlbumState
import com.metrolist.desktop.ui.components.ArtistBanner
import com.metrolist.desktop.ui.components.ArtistContextMenu
import com.metrolist.desktop.ui.components.ArtistSongListItem
import com.metrolist.desktop.ui.components.YTGridItem
import com.metrolist.desktop.ui.components.YTListItem
import com.metrolist.desktop.ui.components.cursorContextMenu
import com.metrolist.desktop.ui.components.rememberCursorContextMenuState
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistSource
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.SectionTitle
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.screens.ArtistContentText
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
private fun getArtistContentText(): ArtistContentText =
    ArtistContentText(
        subscribers = "subscribers",
        monthlyListeners = stringResource(Res.string.settings_content_show_monthly_listeners),
        monthlyAudience = "monthly audience",
        latestRelease = stringResource(Res.string.new_releases),
        topTracks = "Top tracks",
        albums = stringResource(Res.string.library_filter_albums),
        singles = "Singles",
        playlists = stringResource(Res.string.library_filter_playlists),
        similarArtists = "Similar artists",
        about = "About",
        shuffle = "Shuffle",
        playAll = "Play all",
        fansAlsoLike = "Fans also like",
        more = "MORE",
        showLess = "SHOW LESS",
    )

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ArtistScreen(colorScheme: ColorScheme) {
    if (ArtistState.artistSectionTitle != null) {
        ArtistSectionScreen(colorScheme)
        return
    }

    if (ArtistState.isArtistLoading) {
        LoadingScreen()
        return
    }

    val artistInfo = ArtistState.artistData["header"]?.firstOrNull() as? ArtistItem
    val artistId = artistInfo?.id ?: ArtistState.selectedArtistId ?: "unknown"
    val isSubscribed = ArtistState.artistIsSubscribed
    val hasSongs = ArtistState.artistData.entries.any { it.key != "header" && it.value.any { item -> item is SongItem } }
    var descriptionExpanded by remember { mutableStateOf(false) }
    var showAllPhotosFullScreen by remember { mutableStateOf(false) }
    var isPhotosExpanded by remember { mutableStateOf(false) }
    var topSongsExpanded by remember { mutableStateOf(false) }
    val lazyListState = HomeState.rememberListState("artist_$artistId")
    val artistMenu = rememberCursorContextMenuState()
    val text = getArtistContentText()
    val uriHandler = LocalUriHandler.current

    LaunchedEffect(lazyListState) {
        snapshotFlow {
            if (lazyListState.firstVisibleItemIndex > 0) {
                Int.MAX_VALUE
            } else {
                lazyListState.firstVisibleItemScrollOffset
            }
        }.collect { ArtistState.topBarScrollOffset = it }
    }

    if (showAllPhotosFullScreen) {
        ArtistPhotosFullScreen(
            onBack = { showAllPhotosFullScreen = false },
            colorScheme = colorScheme,
        )
    } else {
        BoxWithConstraints(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            val isWide = maxWidth > 840.dp

            LazyColumn(state = lazyListState, modifier = Modifier.fillMaxSize()) {
                item {
                    Box(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 440.dp)
                                .cursorContextMenu(artistMenu),
                    ) {
                        val cachedBanner = artistInfo?.id?.let { ArtistState.artistBannerCache[it] }
                        val bannerUrl =
                            cachedBanner
                                ?: when (ArtistState.artistBannerSource) {
                                    ArtistSource.YOUTUBE -> {
                                        artistInfo?.banner ?: artistInfo?.thumbnail
                                    }

                                    ArtistSource.LASTFM -> {
                                        val lastfmUrl = ArtistState.selectedLastFmPhotoUrl
                                        lastfmUrl ?: (artistInfo?.banner ?: artistInfo?.thumbnail)
                                    }

                                    ArtistSource.CUSTOM -> {
                                        artistInfo?.banner ?: artistInfo?.thumbnail
                                    }

                                    else -> {
                                        null
                                    }
                                }

                        Crossfade(
                            targetState = bannerUrl,
                            animationSpec = tween(durationMillis = 800),
                            modifier = Modifier.matchParentSize(),
                            label = "BannerCrossfade",
                        ) { url ->
                            // For YouTube banners, pass the lower-res thumbnail as the blurred
                            // background so the full 3840px image is only decoded once (foreground).
                            val bgUrl =
                                if (ArtistState.artistBannerSource == ArtistSource.YOUTUBE) {
                                    artistInfo?.thumbnail ?: url ?: ""
                                } else {
                                    url ?: ""
                                }
                            ArtistBanner(
                                imageUrl = url ?: "",
                                backgroundUrl = bgUrl,
                                modifier = Modifier.fillMaxSize(),
                                height = null,
                                maxContentWidth = 1400.dp,
                            )
                        }

                        // Smooth, gradual vertical fade from top vignette to theme background
                        Box(
                            modifier =
                                Modifier
                                    .matchParentSize()
                                    .background(
                                        Brush.verticalGradient(
                                            0.0f to Color.Black.copy(alpha = 0.25f),
                                            0.30f to Color.Transparent,
                                            0.60f to colorScheme.background.copy(alpha = 0.50f),
                                            0.85f to colorScheme.background.copy(alpha = 0.88f),
                                            1.0f to colorScheme.background,
                                        ),
                                    ),
                        )

                        IconButton(
                            onClick = { ArtistState.selectedArtistId = null },
                            colors =
                                IconButtonDefaults.iconButtonColors(
                                    containerColor = colorScheme.surface.copy(alpha = 0.5f),
                                    contentColor = Color.White,
                                ),
                            modifier =
                                Modifier
                                    .align(Alignment.TopStart)
                                    .padding(start = 12.dp, top = 12.dp),
                        ) {
                            Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, "Back", tint = Color.White)
                        }

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Spacer(Modifier.height(240.dp))

                            Column(
                                modifier =
                                    Modifier
                                        .widthIn(max = 1400.dp)
                                        .fillMaxWidth(),
                            ) {
                                Column(
                                    modifier =
                                        Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 32.dp, vertical = 24.dp),
                                ) {
                                    Text(
                                        text = artistInfo?.title ?: "Unknown Artist",
                                        style = MaterialTheme.typography.headlineLarge,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 44.sp,
                                        color = Color.White,
                                    )

                                    artistInfo?.monthlyListeners?.let { listeners ->
                                        Text(
                                            text = listeners,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = Color.White.copy(alpha = 0.85f),
                                        )
                                    }

                                    Spacer(Modifier.height(16.dp))

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        // Shuffle Button
                                        Button(
                                            onClick = { ArtistState.shuffleArtistSongs() },
                                            enabled = hasSongs,
                                            modifier = Modifier.height(40.dp),
                                            colors =
                                                ButtonDefaults.buttonColors(
                                                    containerColor = colorScheme.primary,
                                                    contentColor = colorScheme.onPrimary,
                                                ),
                                            contentPadding = PaddingValues(horizontal = 20.dp),
                                        ) {
                                            Icon(MetrolistIcons.Default.Shuffle, null, modifier = Modifier.size(20.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(text.shuffle, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        }

                                        // Radio Button
                                        FilledTonalButton(
                                            onClick = { ArtistState.startArtistRadio() },
                                            modifier = Modifier.height(40.dp),
                                            colors =
                                                ButtonDefaults.filledTonalButtonColors(
                                                    containerColor = colorScheme.secondaryContainer,
                                                    contentColor = colorScheme.onSecondaryContainer,
                                                ),
                                            contentPadding = PaddingValues(horizontal = 20.dp),
                                        ) {
                                            Icon(MetrolistIcons.Outlined.Sensors, null, modifier = Modifier.size(20.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(text.radio, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                        }

                                        if (AuthState.isSignedIn) {
                                            val subCount = artistInfo?.subscribers?.let { " $it" } ?: ""
                                            FilledTonalButton(
                                                onClick = { ArtistState.toggleArtistSubscription() },
                                                modifier = Modifier.height(40.dp),
                                                colors =
                                                    ButtonDefaults.filledTonalButtonColors(
                                                        containerColor = colorScheme.secondaryContainer,
                                                        contentColor = colorScheme.onSecondaryContainer,
                                                    ),
                                                contentPadding = PaddingValues(horizontal = 20.dp),
                                            ) {
                                                Text(
                                                    text = (if (isSubscribed) "Subscribed" else "Subscribe") + subCount,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }

                                        FilledTonalIconButton(
                                            onClick = artistMenu::open,
                                            modifier = Modifier.size(40.dp),
                                            colors =
                                                IconButtonDefaults.filledTonalIconButtonColors(
                                                    containerColor = colorScheme.secondaryContainer,
                                                    contentColor = colorScheme.onSecondaryContainer,
                                                ),
                                        ) {
                                            Icon(
                                                MetrolistIcons.Default.MoreVert,
                                                contentDescription = "Artist actions",
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }

                                // ── About Section (Last.fm description) ─────────────────────────
                                if (artistInfo?.description != null) {
                                    val desc = artistInfo.description ?: ""
                                    val isLong = desc.length > 180
                                    val linkifiedDescription = remember(desc) { linkifyDescription(desc, uriHandler::openUri) }
                                    Surface(
                                        modifier =
                                            Modifier
                                                .padding(horizontal = 32.dp, vertical = 8.dp)
                                                .fillMaxWidth(),
                                        shape = RoundedCornerShape(16.dp),
                                        color = colorScheme.surfaceContainerHigh.copy(alpha = 0.4f),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(20.dp),
                                        ) {
                                            Text(
                                                text = "About",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = colorScheme.onSurfaceVariant,
                                            )
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = linkifiedDescription,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = colorScheme.onSurfaceVariant,
                                                maxLines = if (descriptionExpanded) Int.MAX_VALUE else 3,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.animateContentSize(),
                                            )
                                            if (isLong) {
                                                TextButton(
                                                    onClick = { descriptionExpanded = !descriptionExpanded },
                                                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
                                                ) {
                                                    Text(
                                                        if (descriptionExpanded) "Show less" else "Show more",
                                                        style = MaterialTheme.typography.labelMedium,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (Settings.shared.showArtistPhotos && ArtistState.artistPhotos.isNotEmpty()) {
                    item {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Column(modifier = Modifier.widthIn(max = 1400.dp).padding(bottom = 24.dp)) {
                                SectionTitle(
                                    title = "Artist Photos",
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { isPhotosExpanded = !isPhotosExpanded },
                                    seeAllLabel = if (isPhotosExpanded && ArtistState.artistPhotos.size > 3) "Show All" else null,
                                    isWide = isWide,
                                )

                                AnimatedVisibility(
                                    visible = isPhotosExpanded,
                                    enter =
                                        expandVertically(
                                            animationSpec =
                                                spring(
                                                    dampingRatio = Spring.DampingRatioLowBouncy,
                                                    stiffness = Spring.StiffnessMediumLow,
                                                ),
                                        ) + fadeIn(animationSpec = tween(durationMillis = 250)),
                                    exit =
                                        shrinkVertically(
                                            animationSpec =
                                                spring(
                                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                                    stiffness = Spring.StiffnessMediumLow,
                                                ),
                                        ) + fadeOut(animationSpec = tween(durationMillis = 200)),
                                ) {
                                    LazyRow(
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        items(ArtistState.artistPhotos) { photo ->
                                            val showCheckmark =
                                                !ArtistState.lastFmPhotoAutoCycle && photo.url == ArtistState.recentlySelectedPhotoUrl

                                            Box(
                                                modifier =
                                                    Modifier
                                                        .size(120.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(colorScheme.surfaceVariant)
                                                        .clickable {
                                                            when (photo.source) {
                                                                "Last.fm" -> ArtistState.selectLastFmPhoto(photo.url)
                                                            }
                                                        },
                                            ) {
                                                AsyncImage(
                                                    url = photo.url,
                                                    modifier = Modifier.fillMaxSize(),
                                                )
                                                val overlayAlpha by animateFloatAsState(
                                                    targetValue = if (showCheckmark) 0.45f else 0f,
                                                    animationSpec = spring(stiffness = Spring.StiffnessHigh),
                                                    label = "PhotoOverlayAlpha",
                                                )
                                                val checkScale by animateFloatAsState(
                                                    targetValue = if (showCheckmark) 1f else 0.4f,
                                                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                                    label = "CheckmarkScale",
                                                )
                                                val checkAlpha by animateFloatAsState(
                                                    targetValue = if (showCheckmark) 1f else 0f,
                                                    animationSpec = tween(80),
                                                    label = "CheckmarkAlpha",
                                                )
                                                Box(
                                                    Modifier.fillMaxSize().background(Color.Black.copy(alpha = overlayAlpha)),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Box(
                                                        modifier =
                                                            Modifier
                                                                .size(36.dp)
                                                                .graphicsLayer {
                                                                    scaleX = checkScale
                                                                    scaleY = checkScale
                                                                    alpha = checkAlpha
                                                                }.clip(CircleShape)
                                                                .background(Color.White.copy(alpha = 0.92f)),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        Icon(
                                                            MetrolistIcons.Default.Check,
                                                            null,
                                                            tint = Color.Black,
                                                            modifier = Modifier.size(20.dp),
                                                        )
                                                    }
                                                }
                                                if (photo.source != "Last.fm") {
                                                    Text(
                                                        photo.source,
                                                        modifier =
                                                            Modifier
                                                                .align(Alignment.BottomStart)
                                                                .padding(4.dp)
                                                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                                                                .padding(horizontal = 4.dp, vertical = 2.dp),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = Color.White,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                ArtistState.artistData.forEach { (sectionTitle, sectionItems) ->
                    if (sectionTitle == "header") return@forEach
                    item(key = sectionTitle) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Column(modifier = Modifier.widthIn(max = 1400.dp).padding(vertical = 16.dp)) {
                                val browseLink = ArtistState.artistSectionBrowseIds[sectionTitle]
                                val isSongs = sectionTitle.lowercase().contains("song") || sectionTitle.lowercase().contains("track")
                                val onClick: (() -> Unit)? =
                                    when {
                                        browseLink?.first != null -> {
                                            {
                                                val linkFirst = browseLink.first
                                                if (linkFirst != null) {
                                                    ArtistState.fetchArtistSection(
                                                        sectionTitle,
                                                        linkFirst,
                                                        browseLink.second,
                                                    )
                                                }
                                            }
                                        }

                                        sectionTitle != "Songs" && sectionItems.size > 6 -> {
                                            {
                                                ArtistState.artistSectionTitle = sectionTitle
                                                ArtistState.artistSectionItems = sectionItems
                                                ArtistState.isArtistSectionLoading = false
                                            }
                                        }

                                        else -> {
                                            null
                                        }
                                    }

                                SectionTitle(
                                    title = sectionTitle,
                                    modifier = Modifier.padding(horizontal = 16.dp),
                                    onClick = onClick,
                                    seeAllLabel = "See all",
                                    isWide = isWide,
                                )

                                Spacer(Modifier.height(16.dp))

                                if (isSongs) {
                                    val displayItems = if (topSongsExpanded) sectionItems else sectionItems.take(5)
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 16.dp),
                                    ) {
                                        displayItems.forEach { item ->
                                            if (item is SongItem) {
                                                ArtistSongListItem(item, colorScheme, isCurrent = PlayerState.currentTrack?.id == item.id) {
                                                    PlayerState.playTrack(item)
                                                }
                                            } else {
                                                YTListItem(item, colorScheme) {
                                                    // ...
                                                }
                                            }
                                        }

                                        if (sectionItems.size > 5) {
                                            Surface(
                                                onClick = { topSongsExpanded = !topSongsExpanded },
                                                modifier = Modifier.padding(top = 8.dp).height(32.dp),
                                                shape = RoundedCornerShape(100.dp),
                                                color = Color.Transparent,
                                                border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.5f)),
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 16.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = if (topSongsExpanded) "Show less" else "Show all",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = colorScheme.onSurface,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    val focusScrollScope = rememberCoroutineScope()
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                        contentPadding = PaddingValues(horizontal = 16.dp),
                                    ) {
                                        items(sectionItems) { item ->
                                            val bringIntoViewRequester = remember { BringIntoViewRequester() }
                                            YTGridItem(
                                                item,
                                                colorScheme,
                                                Modifier
                                                    .width(230.dp)
                                                    .bringIntoViewRequester(bringIntoViewRequester)
                                                    .onFocusChanged {
                                                        if (it.hasFocus) focusScrollScope.launch { bringIntoViewRequester.bringIntoView() }
                                                    },
                                                imageShape = RoundedCornerShape(12.dp),
                                            ) {
                                                when (item) {
                                                    is SongItem -> {
                                                        PlayerState.playTrack(item)
                                                    }

                                                    is ArtistItem -> {
                                                        ArtistState.fetchArtistData(item.id)
                                                    }

                                                    is AlbumItem -> {
                                                        PlaylistAlbumState.fetchAlbumData(item.id)
                                                    }

                                                    is PlaylistItem -> {
                                                        PlaylistAlbumState.fetchPlaylistData(item.id)
                                                    }

                                                    else -> {}
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(32.dp)) }
            }
            artistInfo?.let { artist ->
                ArtistContextMenu(
                    artist = artist,
                    expanded = artistMenu.expanded,
                    offset = artistMenu.offset,
                    isSubscribed = isSubscribed,
                    onToggleSubscription = ArtistState::toggleArtistSubscription,
                    onDismiss = artistMenu::dismiss,
                )
            }
        }
    }
}

@Composable
fun ArtistPhotosFullScreen(
    onBack: () -> Unit,
    colorScheme: ColorScheme,
) {
    val artistId = (ArtistState.artistData["header"]?.firstOrNull() as? ArtistItem)?.id ?: ArtistState.selectedArtistId ?: "unknown"
    val gridState = HomeState.rememberGridState("artist_photos_$artistId")

    Column(modifier = Modifier.fillMaxSize().background(colorScheme.surface)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp).padding(top = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
            }
            Text(
                "Artist Photos",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onSurface,
                modifier = Modifier.padding(start = 8.dp),
            )
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 280.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(ArtistState.artistPhotos) { photo ->
                val showCheckmark = !ArtistState.lastFmPhotoAutoCycle && photo.url == ArtistState.recentlySelectedPhotoUrl

                Card(
                    modifier =
                        Modifier.fillMaxWidth().aspectRatio(16f / 9f).clickable {
                            when (photo.source) {
                                "Last.fm" -> ArtistState.selectLastFmPhoto(photo.url)
                            }
                            onBack()
                        },
                    colors =
                        CardDefaults.cardColors(
                            containerColor = if (showCheckmark) colorScheme.primaryContainer else colorScheme.surface,
                        ),
                    border = if (showCheckmark) BorderStroke(2.dp, colorScheme.primary) else null,
                    shape = RoundedCornerShape(12.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AsyncImage(
                            url = photo.url,
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
                            shape = RoundedCornerShape(12.dp),
                        )
                        Row(
                            modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (photo.source != "Last.fm") {
                                Text(
                                    photo.source,
                                    modifier =
                                        Modifier
                                            .background(
                                                Color.Black.copy(alpha = 0.7f),
                                                RoundedCornerShape(8.dp),
                                            ).padding(horizontal = 12.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                            if (showCheckmark) {
                                Icon(
                                    MetrolistIcons.Default.Check,
                                    "Recently selected",
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp).background(colorScheme.primary, CircleShape).padding(4.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ArtistSectionScreen(colorScheme: ColorScheme) {
    val sectionTitle = ArtistState.artistSectionTitle ?: return
    val items = ArtistState.artistSectionItems
    val loading = ArtistState.isArtistSectionLoading

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 60.dp, end = 16.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { ArtistState.clearArtistSection() }) {
                Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, "Back", tint = colorScheme.onSurface)
            }
            Spacer(Modifier.width(8.dp))
            Text(sectionTitle, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colorScheme.onSurface)
        }
        HorizontalDivider(color = colorScheme.surfaceVariant.copy(alpha = 0.5f))

        if (loading) {
            LoadingScreen()
        } else if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No items found", color = colorScheme.onSurfaceVariant)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 32.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(items) { item ->
                    YTListItem(item, colorScheme) {
                        when (item) {
                            is SongItem -> {
                                PlayerState.playTrack(item)
                            }

                            is ArtistItem -> {
                                ArtistState.clearArtistSection()
                                ArtistState.fetchArtistData(item.id)
                            }

                            is AlbumItem -> {
                                PlaylistAlbumState.fetchAlbumData(item.id)
                            }

                            is PlaylistItem -> {
                                PlaylistAlbumState.fetchPlaylistData(item.id)
                            }

                            else -> {}
                        }
                    }
                }
            }
        }
    }
}

private val DESKTOP_URL_REGEX = Regex("""(?:https?:)?//[^\s<>"')\]]+""")

private fun linkifyDescription(
    text: String,
    onOpenUrl: (String) -> Unit,
): AnnotatedString =
    buildAnnotatedString {
        var lastIndex = 0
        DESKTOP_URL_REGEX.findAll(text).forEach { match ->
            val matchStart = match.range.first
            val matchEnd = match.range.last + 1
            val url = normalizeDesktopUrl(text.substring(matchStart, matchEnd).trimEnd('.', ',', ';', ')', ']', '!', '?'))
            val label = desktopLinkLabel(url)
            val plainBeforeEnd = if (matchStart > 0 && text[matchStart - 1] == '(') matchStart - 1 else matchStart
            val plainAfterStart = if (matchEnd < text.length && text[matchEnd] == ')') matchEnd + 1 else matchEnd
            val plainText = text.substring(lastIndex, plainBeforeEnd)
            if (isCreativeCommonsUrl(url)) {
                val occ = findLicensePhraseStart(plainText)
                if (occ >= 0) {
                    if (occ > 0) append(plainText.substring(0, occ))
                    val linkText = plainText.substring(occ)
                    withLink(LinkAnnotation.Clickable(linkText) { onOpenUrl(url) }) {
                        withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(linkText) }
                    }
                } else {
                    if (plainBeforeEnd > lastIndex) append(plainText)
                    withLink(LinkAnnotation.Clickable(label) { onOpenUrl(url) }) {
                        withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(label) }
                    }
                }
            } else {
                val occ = findLastWord(plainText, label)
                if (occ >= 0) {
                    val wordEnd = occ + label.length
                    if (occ > 0) append(plainText.substring(0, occ))
                    val linkText = plainText.substring(occ, wordEnd)
                    withLink(LinkAnnotation.Clickable(linkText) { onOpenUrl(url) }) {
                        withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(linkText) }
                    }
                    if (wordEnd < plainText.length) append(plainText.substring(wordEnd))
                } else {
                    if (plainBeforeEnd > lastIndex) append(plainText)
                    withLink(LinkAnnotation.Clickable(label) { onOpenUrl(url) }) {
                        withStyle(SpanStyle(textDecoration = TextDecoration.Underline)) { append(label) }
                    }
                }
            }
            lastIndex = plainAfterStart
        }
        if (lastIndex < text.length) append(text.substring(lastIndex))
    }

private fun desktopLinkLabel(url: String): String =
    runCatching {
        val host =
            java.net
                .URI(url)
                .host
                ?.lowercase() ?: return url
        when {
            host.contains("wikipedia.org") -> "Wikipedia"
            host.contains("creativecommons.org") -> creativeCommonsLicenseLabel(url) ?: "Creative Commons"
            host.contains("last.fm") -> "Last.fm"
            host.contains("musicbrainz.org") -> "MusicBrainz"
            host.contains("discogs.com") -> "Discogs"
            host.contains("facebook.com") -> "Facebook"
            host.contains("instagram.com") -> "Instagram"
            host.contains("twitter.com") || host.contains("x.com") -> "X"
            host.contains("youtube.com") || host.contains("youtu.be") -> "YouTube"
            host.contains("tiktok.com") -> "TikTok"
            host.contains("spotify.com") -> "Spotify"
            else -> host.removePrefix("www.")
        }
    }.getOrDefault(url)

private fun normalizeDesktopUrl(url: String): String = if (url.startsWith("//")) "https:$url" else url

private fun isCreativeCommonsUrl(url: String): Boolean = url.contains("creativecommons.org", ignoreCase = true)

private fun findLicensePhraseStart(text: String): Int = Regex("(?i)(creative commons|\\bcc\\b)").find(text)?.range?.first ?: -1

private fun creativeCommonsLicenseLabel(url: String): String? {
    val match = Regex("""creativecommons\.org/(?:licenses|publicdomain)/([^/\s]+)(?:/([^/\s]+))?""").find(url) ?: return null
    val license = match.groupValues[1]
    val version = match.groupValues[2].takeIf { it.isNotBlank() } ?: return null
    return when (license) {
        "zero" -> "CC0 $version"
        else -> "CC " + license.split("-").joinToString("-") { it.uppercase() } + " $version"
    }
}

private fun findLastWord(
    text: String,
    word: String,
): Int {
    var idx = text.lastIndexOf(word, ignoreCase = true)
    while (idx >= 0) {
        val before = if (idx == 0) ' ' else text[idx - 1]
        val after = if (idx + word.length >= text.length) ' ' else text[idx + word.length]
        if (!before.isLetterOrDigit() && !after.isLetterOrDigit()) return idx
        idx = text.lastIndexOf(word, idx - 1, ignoreCase = true)
    }
    return -1
}
