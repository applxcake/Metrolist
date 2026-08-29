package com.metrolist.shared.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.about
import com.metrolist.shared.generated.resources.artist_actions
import com.metrolist.shared.generated.resources.artist_monthly_audience
import com.metrolist.shared.generated.resources.artist_photos_title
import com.metrolist.shared.generated.resources.artist_refresh
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.error_occurred
import com.metrolist.shared.generated.resources.error_unknown
import com.metrolist.shared.generated.resources.genres
import com.metrolist.shared.generated.resources.play
import com.metrolist.shared.generated.resources.radio
import com.metrolist.shared.generated.resources.recently_selected
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.see_all
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.generated.resources.show_less
import com.metrolist.shared.generated.resources.show_more
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.subscribe
import com.metrolist.shared.generated.resources.subscribed
import com.metrolist.shared.generated.resources.subscribers
import com.metrolist.shared.generated.resources.total_views
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistPhoto
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.ui.components.ExpandableText
import com.metrolist.shared.ui.components.LoadingScreen
import com.metrolist.shared.ui.components.SectionTitle
import com.metrolist.shared.ui.components.YTGridItem
import com.metrolist.shared.ui.components.YTListItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun ArtistScreenLayout(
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
        PullToRefreshBox(
            isRefreshing = isLoading,
            onRefresh = onRefresh,
            modifier = Modifier.weight(1f),
        ) {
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
    }
}

@Composable
fun ArtistContent(
    artist: ArtistItem,
    sections: Map<String, List<YTItem>>,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onViewAllClick: (String) -> Unit,
    onPlayItem: ((YTItem) -> Unit)? = null,
    onBackClick: (() -> Unit)?,
    onMenuClick: () -> Unit,
    onShareClick: (() -> Unit)? = null,
    onShuffleClick: () -> Unit,
    onMixClick: () -> Unit,
    onRefreshClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    viewAllSectionTitles: Set<String> = sections.keys,
    isSubscribed: Boolean = false,
    showSubscribe: Boolean = false,
    onSubscribeClick: () -> Unit = {},
    showMonthlyListeners: Boolean = true,
    showSubscriberCount: Boolean = true,
    description: String? = artist.description,
    aboutImageUrl: String? = artist.banner ?: artist.thumbnail,
    genres: List<String> = emptyList(),
    photos: List<ArtistPhoto> = emptyList(),
    selectedPhotoUrl: String? = null,
    onPhotoClick: (ArtistPhoto) -> Unit = {},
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
                    onShareClick = onShareClick,
                    onRefreshClick = onRefreshClick,
                    onShuffleClick = onShuffleClick,
                    onMixClick = onMixClick,
                    onSubscribeClick = onSubscribeClick,
                )
            }

            renderArtistSections(
                sections = sections,
                viewAllSectionTitles = viewAllSectionTitles,
                onItemClick = onItemClick,
                onItemLongClick = onItemLongClick,
                onViewAllClick = onViewAllClick,
                onPlayItem = onPlayItem,
                isWide = isWide,
                isMedium = isMedium,
            )

            if (photos.isNotEmpty()) {
                item(key = "artist_photos") {
                    ArtistPhotoRow(
                        photos = photos,
                        selectedPhotoUrl = selectedPhotoUrl,
                        onPhotoClick = onPhotoClick,
                        onViewAllClick = { showAllPhotos = true },
                    )
                }
            }

            if (
                !description.isNullOrBlank() ||
                !artist.monthlyListeners.isNullOrBlank() ||
                !artist.subscribers.isNullOrBlank() ||
                !artist.viewCount.isNullOrBlank() ||
                genres.isNotEmpty()
            ) {
                item(key = "artist_about") {
                    ArtistAbout(
                        artist = artist,
                        description = description,
                        imageUrl = aboutImageUrl,
                        genres = genres,
                        isWide = isWide,
                    )
                }
            }

            item(key = "artist_footer_space") { Spacer(Modifier.height(24.dp)) }
        }
    }
}

fun LazyListScope.renderArtistSections(
    sections: Map<String, List<YTItem>>,
    viewAllSectionTitles: Set<String>,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onViewAllClick: (String) -> Unit,
    onPlayItem: ((YTItem) -> Unit)?,
    isWide: Boolean = false,
    isMedium: Boolean = false,
) {
    sections.forEach { (title, items) ->
        if (items.isNotEmpty() && title != "header") {
            item(key = "section_$title") {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(modifier = Modifier.widthIn(max = 1400.dp)) {
                        SectionTitle(
                            title = title,
                            modifier = Modifier.padding(horizontal = if (isWide) 24.dp else 16.dp),
                            onClick = if (title in viewAllSectionTitles) ({ onViewAllClick(title) }) else null,
                            seeAllLabel = stringResource(Res.string.see_all),
                            showSeeAllLabel = false,
                            isWide = isWide || isMedium,
                        )

                        ArtistSectionContent(
                            items = items,
                            onItemClick = onItemClick,
                            onItemLongClick = onItemLongClick,
                            onPlayItem = onPlayItem,
                            limitSongs = title in viewAllSectionTitles,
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
    onMenuClick: () -> Unit,
    onShareClick: (() -> Unit)?,
    onRefreshClick: (() -> Unit)?,
    onShuffleClick: () -> Unit,
    onMixClick: () -> Unit,
    onSubscribeClick: () -> Unit,
) {
    if (isWide) {
        Column(Modifier.fillMaxWidth()) {
            ArtistHeaderImage(
                imageUrl = artist.banner ?: artist.thumbnail,
                onBackClick = onBackClick,
                onMenuClick = onMenuClick,
                onShareClick = onShareClick,
                onRefreshClick = onRefreshClick,
                modifier = Modifier.fillMaxWidth().height(260.dp),
            )
            ArtistHeaderDetails(
                artist = artist,
                isWide = true,
                isSubscribed = isSubscribed,
                showSubscribe = showSubscribe,
                showMonthlyListeners = showMonthlyListeners,
                showSubscriberCount = showSubscriberCount,
                onShuffleClick = onShuffleClick,
                onMixClick = onMixClick,
                onSubscribeClick = onSubscribeClick,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 20.dp),
            )
        }
    } else if (isMedium) {
        Row(
            modifier = Modifier.fillMaxWidth().widthIn(max = 1400.dp).padding(horizontal = 16.dp, vertical = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtistHeaderImage(
                imageUrl = artist.thumbnail ?: artist.banner,
                onBackClick = onBackClick,
                onMenuClick = onMenuClick,
                onShareClick = onShareClick,
                onRefreshClick = onRefreshClick,
                modifier = Modifier.size(240.dp),
            )
            ArtistHeaderDetails(
                artist = artist,
                isWide = false,
                isSubscribed = isSubscribed,
                showSubscribe = showSubscribe,
                showMonthlyListeners = showMonthlyListeners,
                showSubscriberCount = showSubscriberCount,
                onShuffleClick = onShuffleClick,
                onMixClick = onMixClick,
                onSubscribeClick = onSubscribeClick,
                modifier = Modifier.weight(1f),
            )
        }
    } else {
        Column(Modifier.fillMaxWidth()) {
            ArtistHeaderImage(
                imageUrl = artist.banner ?: artist.thumbnail,
                onBackClick = onBackClick,
                onMenuClick = onMenuClick,
                onShareClick = onShareClick,
                onRefreshClick = onRefreshClick,
                modifier = Modifier.fillMaxWidth().aspectRatio(1f),
            )
            ArtistHeaderDetails(
                artist = artist,
                isWide = false,
                isSubscribed = isSubscribed,
                showSubscribe = showSubscribe,
                showMonthlyListeners = showMonthlyListeners,
                showSubscriberCount = showSubscriberCount,
                onShuffleClick = onShuffleClick,
                onMixClick = onMixClick,
                onSubscribeClick = onSubscribeClick,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
            )
        }
    }
}

@Composable
private fun ArtistHeaderImage(
    imageUrl: String?,
    onBackClick: (() -> Unit)?,
    onMenuClick: () -> Unit,
    onShareClick: (() -> Unit)?,
    onRefreshClick: (() -> Unit)?,
    modifier: Modifier,
) {
    Box(modifier.clip(RoundedCornerShape(20.dp))) {
        AsyncImage(
            url = imageUrl.orEmpty(),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.3f), Color.Transparent))),
        )
        Row(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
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
            IconButton(
                onClick = onShareClick ?: onMenuClick,
                modifier = Modifier.background(Color.Black.copy(alpha = 0.4f), CircleShape),
            ) {
                Icon(
                    if (onShareClick != null) MetrolistIcons.Outlined.Share else MetrolistIcons.Default.MoreVert,
                    stringResource(if (onShareClick != null) Res.string.share else Res.string.artist_actions),
                    tint = Color.White,
                )
            }
        }
    }
}

@Composable
private fun ArtistHeaderDetails(
    artist: ArtistItem,
    isWide: Boolean,
    isSubscribed: Boolean,
    showSubscribe: Boolean,
    showMonthlyListeners: Boolean,
    showSubscriberCount: Boolean,
    onShuffleClick: () -> Unit,
    onMixClick: () -> Unit,
    onSubscribeClick: () -> Unit,
    modifier: Modifier,
) {
    Column(modifier) {
        Text(
            text = artist.title,
            style = if (isWide) MaterialTheme.typography.displayMedium else MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (showMonthlyListeners && !artist.monthlyListeners.isNullOrBlank()) {
            Text(artist.monthlyListeners, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else if (showSubscriberCount && !artist.subscribers.isNullOrBlank()) {
            Text(artist.subscribers, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(16.dp))
        if (isWide) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (showSubscribe) {
                    ArtistSubscribeButton(isSubscribed, onSubscribeClick)
                }
                ArtistPlaybackButtons(onMixClick, onShuffleClick)
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (showSubscribe) {
                    ArtistSubscribeButton(isSubscribed, onSubscribeClick)
                }
                ArtistPlaybackButtons(onMixClick, onShuffleClick)
            }
        }
    }
}

@Composable
private fun ArtistSubscribeButton(
    isSubscribed: Boolean,
    onClick: () -> Unit,
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.semantics { selected = isSubscribed },
        contentPadding = PaddingValues(horizontal = 14.dp),
    ) {
        Text(stringResource(if (isSubscribed) Res.string.subscribed else Res.string.subscribe))
    }
}

@Composable
private fun ArtistPlaybackButtons(
    onMixClick: () -> Unit,
    onShuffleClick: () -> Unit,
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = onMixClick, contentPadding = PaddingValues(horizontal = 14.dp)) {
            Icon(MetrolistIcons.Outlined.Sensors, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(Res.string.radio), fontWeight = FontWeight.Bold)
        }
        Button(onClick = onShuffleClick, contentPadding = PaddingValues(horizontal = 14.dp)) {
            Icon(MetrolistIcons.Default.Shuffle, null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(Res.string.shuffle), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun ArtistSectionContent(
    items: List<YTItem>,
    onItemClick: (YTItem) -> Unit,
    onItemLongClick: (YTItem) -> Unit,
    onPlayItem: ((YTItem) -> Unit)?,
    limitSongs: Boolean,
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
                    .clickable { onItemClick(release) }
                    .padding(12.dp),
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
                    Button(onClick = { onPlayItem(release) }, modifier = Modifier.align(Alignment.End)) {
                        Icon(MetrolistIcons.Filled.PlayArrow, null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(Res.string.play))
                    }
                }
            }
        }
    } else if (items.all { it is SongItem }) {
        Column(modifier = Modifier.padding(horizontal = horizontalPadding)) {
            (if (limitSongs) items.take(5) else items).forEach { item ->
                YTListItem(
                    item = item,
                    onClick = { onItemClick(item) },
                    onShowMenu = { onItemLongClick(item) },
                    clickableMetadata = isSpacious,
                )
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
        LazyRow(
            contentPadding = PaddingValues(horizontal = horizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(if (isWide) 16.dp else 12.dp),
        ) {
            itemsIndexed(items, key = { index, item -> "${item.id}_$index" }) { _, item ->
                Box(Modifier.width(itemWidth)) {
                    YTGridItem(
                        item = item,
                        onClick = { onItemClick(item) },
                        onLongClick = { onItemLongClick(item) },
                        imageSize = imageSize,
                        clickableMetadata = isSpacious,
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistPhotoRow(
    photos: List<ArtistPhoto>,
    selectedPhotoUrl: String?,
    onPhotoClick: (ArtistPhoto) -> Unit,
    onViewAllClick: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().widthIn(max = 1400.dp).padding(bottom = 24.dp)) {
        SectionTitle(
            title = stringResource(Res.string.artist_photos_title),
            onClick = onViewAllClick,
            seeAllLabel = stringResource(Res.string.see_all),
            showSeeAllLabel = false,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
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
    artist: ArtistItem,
    description: String?,
    imageUrl: String?,
    genres: List<String>,
    isWide: Boolean,
) {
    Column(Modifier.fillMaxWidth().widthIn(max = 1400.dp).padding(horizontal = 16.dp)) {
        Text(
            stringResource(Res.string.about),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(12.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            if (isWide) {
                Row(
                    modifier = Modifier.height(IntrinsicSize.Min),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!imageUrl.isNullOrBlank()) {
                        AsyncImage(
                            imageUrl,
                            modifier = Modifier.width(420.dp).fillMaxHeight(),
                            contentScale = ContentScale.Crop,
                        )
                    }
                    ArtistAboutText(artist, description, genres, Modifier.weight(1f).padding(24.dp))
                }
            } else {
                Column {
                    if (!imageUrl.isNullOrBlank()) {
                        AsyncImage(imageUrl, modifier = Modifier.fillMaxWidth().height(250.dp), contentScale = ContentScale.Crop)
                    }
                    ArtistAboutText(artist, description, genres, Modifier.padding(16.dp))
                }
            }
        }
    }
}

@Composable
private fun ArtistAboutText(
    artist: ArtistItem,
    description: String?,
    genres: List<String>,
    modifier: Modifier,
) {
    val descriptionBringIntoViewRequester = remember { BringIntoViewRequester() }
    var descriptionExpanded by remember { mutableStateOf(false) }
    var descriptionHeight by remember { mutableIntStateOf(0) }
    LaunchedEffect(descriptionExpanded, descriptionHeight) {
        if (descriptionExpanded) descriptionBringIntoViewRequester.bringIntoView()
    }
    val metrics =
        listOfNotNull(
            artist.monthlyListeners?.takeIf(String::isNotBlank)?.let {
                it to stringResource(Res.string.artist_monthly_audience)
            },
            artist.subscribers?.takeIf(String::isNotBlank)?.let {
                it to stringResource(Res.string.subscribers)
            },
            artist.viewCount?.takeIf(String::isNotBlank)?.let {
                it to stringResource(Res.string.total_views)
            },
        )
    Column(modifier) {
        Text(
            artist.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
        if (metrics.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                metrics.forEach { (value, label) ->
                    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                        Text(
                            text = if (value.any(Char::isWhitespace)) value else "$value $label",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
        if (genres.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(stringResource(Res.string.genres), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                genres.distinct().forEach { genre ->
                    Surface(shape = RoundedCornerShape(100.dp), color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(
                            genre,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }
        }
        if (!description.isNullOrBlank()) {
            Spacer(Modifier.height(16.dp))
            ExpandableText(
                text = description,
                modifier =
                    Modifier
                        .bringIntoViewRequester(descriptionBringIntoViewRequester)
                        .onSizeChanged { descriptionHeight = it.height },
                collapsedMaxLines = 4,
                showMoreText = stringResource(Res.string.show_more),
                showLessText = stringResource(Res.string.show_less),
                onExpandedChange = { descriptionExpanded = it },
            )
        }
    }
}
