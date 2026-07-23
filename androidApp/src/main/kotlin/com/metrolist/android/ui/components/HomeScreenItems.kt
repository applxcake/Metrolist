@file:OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class,
)

package com.metrolist.android.ui.components

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.metrolist.android.R
import com.metrolist.android.playback.PlayerConnection
import com.metrolist.android.ui.tv.tvFocusHighlight
import com.metrolist.android.ui.utils.playSong
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.BrowseItem
import com.metrolist.shared.model.Chip
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.toSongItem
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.icons.SongStatusIcons
import com.metrolist.shared.viewmodels.HomeViewModel
import com.metrolist.shared.viewmodels.shouldShowSpeedDialSurprise
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@Composable
private fun Modifier.focusedItemBorder(shape: Shape): Modifier {
    var isFocused by remember { mutableStateOf(false) }
    return onFocusChanged { isFocused = it.isFocused }
        .border(
            width = if (isFocused) 2.dp else 0.dp,
            color = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
            shape = shape,
        )
}

val ListItemHeight = 48.dp
val ThumbnailCornerRadius = 4.dp
val LargeItemCornerRadius = 12.dp
private val TwoRowItemSize = 135.dp
private val OneRowItemSize = 115.dp

fun handleItemClick(
    item: YTItem,
    onNavigateToAlbum: (String) -> Unit,
    onNavigateToArtist: (String) -> Unit,
    onNavigateToPlaylist: (String) -> Unit,
    onNavigateToPodcast: (String) -> Unit,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope,
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
) {
    when (item) {
        is SongItem -> {
            playSong(item, playerConnection, scope)
        }

        is AlbumItem -> {
            onNavigateToAlbum(item.id)
        }

        is ArtistItem -> {
            onNavigateToArtist(item.id)
        }

        is PlaylistItem -> {
            onNavigateToPlaylist(item.id)
        }

        is PodcastItem -> {
            onNavigateToPodcast(item.id)
        }

        is EpisodeItem -> {
            playSong(item.toSongItem(), playerConnection, scope)
        }

        is BrowseItem -> {
            onNavigateToBrowse(item.id, item.params, item.title)
        }
    }
}

@Composable
fun ChipsRow(
    chips: List<Chip>,
    currentValue: Chip?,
    onValueUpdate: (Chip?) -> Unit,
    contentPadding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier =
            modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(MaterialTheme.colorScheme.surface),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(chips) { _, chip ->
            AnimatedChip(
                text = chip.title,
                selected = currentValue == chip,
                onClick = { onValueUpdate(if (currentValue == chip) null else chip) },
            )
        }
    }
}

@Composable
private fun AnimatedChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val backgroundColor by animateColorAsState(
        targetValue =
            if (selected) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(
                    alpha = 0.5f,
                )
            },
        animationSpec = tween(durationMillis = 200),
        label = "backgroundColor",
    )

    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
        animationSpec = tween(durationMillis = 200),
        label = "contentColor",
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50.dp),
        color = backgroundColor,
        modifier = Modifier.height(36.dp).tvFocusHighlight(RoundedCornerShape(50.dp)),
    ) {
        Box(
            modifier =
                Modifier.padding(
                    horizontal = 18.dp,
                    vertical = 0.dp,
                ),
            // Adjust vertical padding for fixed height
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor,
            )
        }
    }
}

@Composable
fun SectionTitle(
    title: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    thumbnailUrl: String? = null,
    isArtistEndpoint: Boolean = false,
    onClick: (() -> Unit)? = null,
    onPlayAllClick: (() -> Unit)? = null,
    // TODO: make the codebase not need 16.dp on section title so we dont need this horror
    onShuffleClick: (() -> Unit)? = null,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(48.dp)
                .then(
                    if (onClick != null) {
                        Modifier.tvFocusHighlight(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
                    } else {
                        Modifier
                    },
                ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (thumbnailUrl != null) {
            AsyncImage(
                url = thumbnailUrl,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(28.dp)
                        .clip(
                            if (isArtistEndpoint) {
                                CircleShape
                            } else {
                                RoundedCornerShape(
                                    ThumbnailCornerRadius,
                                )
                            },
                        ),
                contentScale = ContentScale.Crop,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        if (onClick != null) {
            Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.size(34.dp, 26.dp),
                    shape = RoundedCornerShape(100.dp),
                    color = MaterialTheme.colorScheme.primary,
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = MetrolistIcons.Outlined.ChevronRight,
                            contentDescription = stringResource(R.string.see_all),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        } else if (onShuffleClick != null) {
            IconButton(onClick = onShuffleClick, modifier = Modifier.size(48.dp)) {
                Surface(
                    modifier = Modifier.size(34.dp, 26.dp),
                    shape = RoundedCornerShape(100.dp),
                    color = MaterialTheme.colorScheme.primary,
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = MetrolistIcons.Default.Shuffle,
                            contentDescription = stringResource(R.string.shuffle),
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.onPrimary,
                        )
                    }
                }
            }
        } else if (onPlayAllClick != null) {
            IconButton(onClick = onPlayAllClick) {
                Icon(
                    MetrolistIcons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.play_all),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpeedDialGrid(
    items: List<YTItem>,
    pinnedIds: List<String>,
    surprisePinned: Boolean,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope,
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
    onShowMenu: ((SongItem) -> Unit)? = null,
    onShowSpeedDialMenu: ((YTItem) -> Unit)? = null,
    onShowSurpriseMenu: (() -> Unit)? = null,
    landscapeMaxItemSize: Dp = 136.dp,
    rightExitFocusRequester: FocusRequester? = null,
) {
    val showSurprise = shouldShowSpeedDialSurprise(items.size, surprisePinned)
    val surpriseIndex = minOf(8, items.size)
    val contentCount = items.size + if (showSurprise) 1 else 0
    val pagerState = rememberPagerState(pageCount = { (contentCount + 8) / 9 })
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    HorizontalPager(
        state = pagerState,
        pageSpacing = 16.dp,
        modifier = Modifier.focusGroup(),
    ) { page ->
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val itemGap = 6.dp
            val maxItemSize = if (isLandscape) landscapeMaxItemSize else maxWidth
            val itemSize = ((maxWidth - itemGap * 2) / 3).coerceAtMost(maxItemSize).coerceAtLeast(0.dp)
            val gridHeight = itemSize * 3 + itemGap * 2

            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(gridHeight),
                verticalArrangement = Arrangement.spacedBy(itemGap),
            ) {
                for (row in 0..2) {
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(itemGap),
                    ) {
                        for (col in 0..2) {
                            val index = col * 3 + row
                            val contentIndex = page * 9 + index
                            if (contentIndex < contentCount) {
                                val itemModifier =
                                    Modifier
                                        .size(itemSize)
                                        .then(
                                            if (col == 2 && rightExitFocusRequester != null) {
                                                Modifier.focusProperties { right = rightExitFocusRequester }
                                            } else {
                                                Modifier
                                            },
                                        )
                                if (showSurprise && contentIndex == surpriseIndex) {
                                    Dice(
                                        items,
                                        isPinned = surprisePinned,
                                        onShowMenu = onShowSurpriseMenu,
                                        modifier = itemModifier,
                                        playerConnection = playerConnection,
                                        scope = scope,
                                        onNavigateToAlbum = onNavigateToAlbum,
                                        onNavigateToArtist = onNavigateToArtist,
                                        onNavigateToPlaylist = onNavigateToPlaylist,
                                        onNavigateToPodcast = onNavigateToPodcast,
                                        onNavigateToBrowse = onNavigateToBrowse,
                                    )
                                } else {
                                    val itemIndex = if (!showSurprise || contentIndex < surpriseIndex) contentIndex else contentIndex - 1
                                    SpeedDialGridItem(
                                        item = items[itemIndex],
                                        isPinned = items[itemIndex].id in pinnedIds,
                                        modifier = itemModifier,
                                        playerConnection = playerConnection,
                                        scope = scope,
                                        onNavigateToAlbum = onNavigateToAlbum,
                                        onNavigateToArtist = onNavigateToArtist,
                                        onNavigateToPlaylist = onNavigateToPlaylist,
                                        onNavigateToPodcast = onNavigateToPodcast,
                                        onNavigateToBrowse = onNavigateToBrowse,
                                        onShowMenu = onShowMenu,
                                        onShowSpeedDialMenu = onShowSpeedDialMenu,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (pagerState.pageCount > 1) {
        Row(
            modifier =
                Modifier
                    .height(22.dp)
                    .fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(pagerState.pageCount) { iteration ->
                val isActive = pagerState.currentPage == iteration
                val color =
                    if (isActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                    }
                Box(
                    modifier =
                        Modifier
                            .padding(horizontal = 3.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(color)
                            .size(
                                width = if (isActive) 18.dp else 6.dp,
                                height = 6.dp,
                            ),
                )
            }
        }
    }
}

@Composable
fun SpeedDialGridItem(
    item: YTItem,
    isPinned: Boolean,
    modifier: Modifier = Modifier,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope,
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
    onShowMenu: ((SongItem) -> Unit)? = null,
    onShowSpeedDialMenu: ((YTItem) -> Unit)? = null,
) {
    val shape =
        when (item) {
            is PodcastItem -> CircleShape
            else -> RoundedCornerShape(LargeItemCornerRadius)
        }
    Box(
        modifier =
            modifier
                .clip(shape)
                .focusedItemBorder(shape)
                .combinedClickable(
                    onClick = {
                        handleItemClick(
                            item,
                            onNavigateToAlbum,
                            onNavigateToArtist,
                            onNavigateToPlaylist,
                            onNavigateToPodcast,
                            playerConnection,
                            scope,
                            onNavigateToBrowse,
                        )
                    },
                    onLongClick = {
                        if (onShowSpeedDialMenu != null) {
                            onShowSpeedDialMenu(item)
                        } else if (item is SongItem && onShowMenu != null) {
                            onShowMenu(item)
                        }
                    },
                ),
    ) {
        if (item.thumbnail != null) {
            AsyncImage(
                url = item.thumbnail,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors =
                                listOf(
                                    Color.Transparent,
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.55f),
                                ),
                        ),
                    ),
        )

        Row(
            modifier =
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(7.dp)
                    .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (item is SongItem) {
                SongStatusBadges(item)
            } else if (item is AlbumItem && item.isExplicit) {
                ExplicitBadge()
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }

        if (isPinned) {
            SpeedDialPinBadge(Modifier.align(Alignment.TopStart).padding(6.dp))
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
                imageVector = MetrolistIcons.Filled.PushPin,
                contentDescription = stringResource(R.string.pinned_to_speed_dial),
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
fun Dice(
    items: List<YTItem>,
    isPinned: Boolean,
    onShowMenu: (() -> Unit)?,
    modifier: Modifier = Modifier,
    playerConnection: PlayerConnection?,
    scope: CoroutineScope,
    onNavigateToAlbum: (String) -> Unit = {},
    onNavigateToArtist: (String) -> Unit = {},
    onNavigateToPlaylist: (String) -> Unit = {},
    onNavigateToPodcast: (String) -> Unit = {},
    onNavigateToBrowse: (String, String?, String) -> Unit = { _, _, _ -> },
) {
    var isRolling by remember { mutableStateOf(false) }
    var showRollLoading by remember { mutableStateOf(false) }
    var dotsVisible by remember { mutableStateOf(true) }
    var diceFace by remember { mutableStateOf(5) }
    val collapseProgress by animateFloatAsState(
        targetValue = if (isRolling && !showRollLoading) 1f else 0f,
        animationSpec = tween(durationMillis = 240),
        label = "diceCollapse",
    )

    // Animation state for dot appearance
    val animationProgress by animateFloatAsState(
        targetValue = if (dotsVisible) 1f else 0f,
        animationSpec =
            tween(
                durationMillis = 400,
                easing = androidx.compose.animation.core.FastOutSlowInEasing,
            ),
        label = "diceAnimation",
    )

    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .focusedItemBorder(RoundedCornerShape(12.dp))
                .combinedClickable(
                    onLongClick = { onShowMenu?.invoke() },
                    onClick = onClick@{
                        if (isRolling) return@onClick
                        val randomItem = items.randomOrNull() ?: return@onClick
                        val nextFace = (1..6).filter { it != diceFace }.random()
                        scope.launch {
                            isRolling = true
                            dotsVisible = false
                            delay(260.milliseconds)
                            showRollLoading = true
                            delay(650.milliseconds)
                            diceFace = nextFace
                            showRollLoading = false
                            dotsVisible = true
                            delay(220.milliseconds)
                            isRolling = false
                            handleItemClick(
                                randomItem,
                                onNavigateToAlbum,
                                onNavigateToArtist,
                                onNavigateToPlaylist,
                                onNavigateToPodcast,
                                playerConnection,
                                scope,
                                onNavigateToBrowse,
                            )
                        }
                    },
                ),
        contentAlignment = Alignment.Center,
    ) {
        if (isPinned) {
            SpeedDialPinBadge(Modifier.align(Alignment.TopStart).padding(6.dp))
        }
        AnimatedContent(
            targetState = showRollLoading,
            transitionSpec = {
                (
                    fadeIn(animationSpec = tween(250)) +
                        scaleIn(
                            initialScale = 0.92f,
                            animationSpec = tween(250),
                        )
                ).togetherWith(
                    fadeOut(animationSpec = tween(250)) +
                        scaleOut(
                            targetScale = 0.92f,
                            animationSpec = tween(250),
                        ),
                )
            },
            contentAlignment = Alignment.Center,
            label = "diceLoadingTransition",
        ) { loading ->
            if (loading) {
                ContainedLoadingIndicator(
                    modifier = Modifier.size(48.dp),
                    indicatorColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            } else {
                AnimatedDiceFace(
                    face = diceFace,
                    modifier = Modifier.fillMaxSize(),
                    dotColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    animationProgress = animationProgress,
                    collapseProgress = collapseProgress,
                )
            }
        }
    }
}

@Composable
private fun AnimatedDiceFace(
    face: Int,
    modifier: Modifier = Modifier,
    dotColor: Color,
    animationProgress: Float,
    collapseProgress: Float,
) {
    val dotPositions =
        remember(face) {
            when (face) {
                1 -> listOf(4)
                2 -> listOf(0, 8)
                3 -> listOf(0, 4, 8)
                4 -> listOf(0, 2, 6, 8)
                5 -> listOf(0, 2, 4, 6, 8)
                6 -> listOf(0, 2, 3, 5, 6, 8)
                else -> listOf(4)
            }
        }

    BoxWithConstraints(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        val size = minOf(maxWidth, maxHeight)
        val density = LocalDensity.current

        // Scaling factors based on the 123px design (123px container, 15px dots, 10px gaps)
        val dotSize = size * (15f / 123f)
        val gapSize = size * (10f / 123f)

        Column(
            verticalArrangement = Arrangement.spacedBy(gapSize),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            repeat(3) { row ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(gapSize),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    repeat(3) { col ->
                        val index = row * 3 + col
                        val hasDot = index in dotPositions
                        val centerOffsetX = (dotSize + gapSize) * (1 - col).toFloat()
                        val centerOffsetY = (dotSize + gapSize) * (1 - row).toFloat()
                        Box(
                            modifier = Modifier.size(dotSize),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (hasDot) {
                                val dotDelay = (dotPositions.indexOf(index) * 50).coerceAtMost(250)
                                val dotScale =
                                    ((animationProgress * 1000 - dotDelay) / 200f).coerceIn(0f, 1f)
                                Box(
                                    modifier =
                                        Modifier
                                            .graphicsLayer {
                                                translationX = with(density) { centerOffsetX.toPx() } * collapseProgress
                                                translationY = with(density) { centerOffsetY.toPx() } * collapseProgress
                                            }.fillMaxSize(dotScale)
                                            .clip(CircleShape)
                                            .background(dotColor),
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
fun QuickPicksHorizontalGrid(
    songs: List<SongItem>,
    gridState: LazyGridState,
    onPlaySong: (SongItem) -> Unit,
    onShowMenu: ((SongItem) -> Unit)? = null,
    rows: Int = 4,
) {
    val rowSpacing = 8.dp
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(ListItemHeight * rows + rowSpacing * (rows - 1).coerceAtLeast(0))
                .focusGroup(),
    ) {
        LazyHorizontalGrid(
            state = gridState,
            rows = GridCells.Fixed(rows),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(rowSpacing),
        ) {
            val distinctSongs = songs.distinctBy { it.id }
            items(
                count = distinctSongs.size,
                key = { distinctSongs[it].id },
            ) { index ->
                QuickPickSongItem(
                    song = distinctSongs[index],
                    onPlaySong = onPlaySong,
                    onShowMenu = onShowMenu,
                )
            }
        }
    }
}

@Composable
fun QuickPickSongItem(
    song: SongItem,
    onPlaySong: (SongItem) -> Unit,
    onShowMenu: ((SongItem) -> Unit)? = null,
) {
    Row(
        modifier =
            Modifier
                .width(305.dp)
                .height(ListItemHeight)
                .clip(RoundedCornerShape(ThumbnailCornerRadius))
                .focusedItemBorder(RoundedCornerShape(ThumbnailCornerRadius))
                .combinedClickable(
                    onClick = { onPlaySong(song) },
                    onLongClick = onShowMenu?.let { showMenu -> { showMenu(song) } },
                ).padding(0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (song.thumbnail != null) {
            AsyncImage(
                url = song.thumbnail,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                contentScale = ContentScale.Crop,
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            SongMetadataRow(song, textStyle = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
fun ForgottenFavoritesHorizontalGrid(
    songs: List<SongItem>,
    gridState: LazyGridState,
    onPlaySong: (SongItem) -> Unit,
    onShowMenu: ((SongItem) -> Unit)? = null,
) {
    val rows = minOf(4, songs.size)
    val rowSpacing = 8.dp
    val snapBehavior = rememberSnapFlingBehavior(lazyGridState = gridState)
    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(ListItemHeight * rows + rowSpacing * (rows - 1).coerceAtLeast(0))
                .focusGroup(),
    ) {
        LazyHorizontalGrid(
            state = gridState,
            rows = GridCells.Fixed(rows),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(rowSpacing),
            flingBehavior = snapBehavior,
        ) {
            val distinctSongs = songs.distinctBy { it.id }
            items(
                count = distinctSongs.size,
                key = { distinctSongs[it].id },
            ) { index ->
                QuickPickSongItem(
                    song = distinctSongs[index],
                    onPlaySong = onPlaySong,
                    onShowMenu = onShowMenu,
                )
            }
        }
    }
}

@Composable
fun ExplicitBadge(modifier: Modifier = Modifier) {
    Icon(
        imageVector = SongStatusIcons.Explicit,
        contentDescription = stringResource(R.string.explicit),
        tint = Color.Unspecified,
        modifier = modifier.size(10.dp),
    )
}

@Composable
fun SongMetadataRow(
    song: SongItem,
    modifier: Modifier = Modifier,
    textStyle: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodySmall,
    isDownloaded: Boolean = false,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SongStatusBadges(song, isDownloaded)
        Text(
            text =
                buildString {
                    append(song.artists.joinToString { it.name })
                    song.duration?.let { duration ->
                        if (isNotEmpty()) append(" · ")
                        append("${duration / 60}:${(duration % 60).toString().padStart(2, '0')}")
                    }
                },
            style = textStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun SongStatusBadges(
    song: SongItem,
    isDownloaded: Boolean = false,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (SongLikeState.isLiked(song.id)) {
            Icon(
                imageVector = SongStatusIcons.Liked,
                contentDescription = stringResource(R.string.song_liked),
                tint = Color.Unspecified,
                modifier = Modifier.size(11.dp, 10.dp),
            )
        }
        if (song.libraryRemoveToken != null) {
            Icon(
                imageVector = SongStatusIcons.Saved,
                contentDescription = stringResource(R.string.saved_to_library),
                tint = Color.Unspecified,
                modifier = Modifier.size(10.dp),
            )
        }
        if (isDownloaded) {
            Icon(
                imageVector = SongStatusIcons.Downloaded,
                contentDescription = stringResource(R.string.filter_downloaded),
                tint = Color.Unspecified,
                modifier = Modifier.size(11.dp),
            )
        }
        if (song.isExplicit) {
            ExplicitBadge()
        }
    }
}

@Composable
fun YtGridItem(
    item: YTItem,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    imageSize: Dp = 140.dp,
    imageShape: Shape? = null,
    subtitleOverride: String? = null,
    fillWidth: Boolean = false,
    useInternalClip: Boolean = true,
    onShowMenu: ((SongItem) -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val shape =
        imageShape
            ?: when (item) {
                is PodcastItem -> CircleShape
                else -> RoundedCornerShape(ThumbnailCornerRadius)
            }

    Column(
        modifier =
            modifier
                .clip(RoundedCornerShape(12.dp))
                .focusedItemBorder(RoundedCornerShape(12.dp))
                .then(
                    if (onClick != null || onLongClick != null) {
                        Modifier.combinedClickable(onClick = onClick ?: {}, onLongClick = onLongClick)
                    } else {
                        Modifier
                    },
                )
                .padding(4.dp),
    ) {
        Box {
            if (item.thumbnail != null) {
                val base = if (fillWidth) Modifier.fillMaxWidth().aspectRatio(1f) else Modifier.size(imageSize)
                val imageModifier = if (useInternalClip) base.clip(shape) else base

                AsyncImage(
                    url = item.thumbnail,
                    contentDescription = null,
                    modifier = imageModifier.shadow(8.dp, shape),
                    contentScale = ContentScale.Crop,
                )
            }

            // Three-dot menu button overlay for SongItems
            if (item is SongItem && onShowMenu != null) {
                IconButton(
                    onClick = { onShowMenu(item) },
                    modifier =
                        Modifier
                            .align(Alignment.TopEnd)
                            .padding(4.dp)
                            .size(28.dp),
                ) {
                    Icon(
                        MetrolistIcons.Default.MoreVert,
                        contentDescription = stringResource(R.string.more_options),
                        tint = Color.White,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
        }

        val subtitle =
            subtitleOverride
                ?: when (item) {
                    is SongItem -> item.artists.joinToString { it.name }
                    is AlbumItem -> item.artists.joinToString { it.name }
                    is ArtistItem -> stringResource(R.string.media_type_artist)
                    is PlaylistItem -> item.author ?: stringResource(R.string.media_type_playlist)
                    is PodcastItem -> stringResource(R.string.media_type_podcast)
                    is EpisodeItem -> stringResource(R.string.media_type_episode)
                    is BrowseItem -> item.subtitle ?: stringResource(R.string.media_type_browse)
                }

        if (item is SongItem) {
            SongMetadataRow(item, modifier = Modifier.fillMaxWidth())
        } else if (subtitle.isNotEmpty()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun KeepListeningGrid(
    items: List<YTItem>,
    onItemClick: (YTItem) -> Unit,
    onShowMenu: ((YTItem) -> Unit)? = null,
    height: Dp = 346.dp,
    firstItemFocusRequester: FocusRequester? = null,
) {
    KeepListeningStyleGrid(
        itemCount = items.size,
        title = { index -> items[index].title },
        subtitle = { index -> keepListeningSubtitle(items[index]) },
        song = { index -> items[index] as? SongItem },
        isExplicit = { index -> (items[index] as? AlbumItem)?.isExplicit == true },
        thumbnailUrl = { index -> items[index].thumbnail },
        height = height,
        firstItemFocusRequester = firstItemFocusRequester,
        onItemClick = { index -> onItemClick(items[index]) },
        onItemLongClick =
            onShowMenu?.let { showMenu ->
                { index ->
                    showMenu(items[index])
                }
            },
    )
}

@Composable
fun KeepListeningStyleGrid(
    itemCount: Int,
    title: (Int) -> String,
    subtitle: @Composable (Int) -> String,
    thumbnailUrl: (Int) -> String?,
    song: (Int) -> SongItem? = { null },
    isExplicit: (Int) -> Boolean = { false },
    modifier: Modifier = Modifier,
    height: Dp = 346.dp,
    firstItemFocusRequester: FocusRequester? = null,
    imageShape: @Composable (Int) -> Shape = { RoundedCornerShape(LargeItemCornerRadius) },
    onItemClick: (Int) -> Unit = {},
    onItemLongClick: ((Int) -> Unit)? = null,
) {
    LazyHorizontalGrid(
        rows = GridCells.Fixed(2),
        modifier =
            modifier
                .fillMaxWidth()
                .height(height)
                .focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(itemCount, key = { index -> "keep-listening-$index-${title(index)}" }) { index ->
            KeepListeningStyleGridItem(
                title = title(index),
                subtitle = subtitle(index),
                song = song(index),
                isExplicit = isExplicit(index),
                thumbnailUrl = thumbnailUrl(index),
                imageShape = imageShape(index),
                modifier =
                    Modifier
                        .then(
                            if (index == 0 && firstItemFocusRequester != null) {
                                Modifier.focusRequester(firstItemFocusRequester)
                            } else {
                                Modifier
                            },
                        ).width(TwoRowItemSize),
                onClick = { onItemClick(index) },
                onLongClick = onItemLongClick?.let { longClick -> { longClick(index) } },
            )
        }
    }
}

@Composable
private fun KeepListeningStyleGridItem(
    title: String,
    subtitle: String,
    song: SongItem?,
    isExplicit: Boolean,
    thumbnailUrl: String?,
    imageShape: Shape,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
) {
    Column(
        modifier =
            modifier
                .focusedItemBorder(imageShape)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onLongClick,
                ),
    ) {
        Box {
            AsyncImage(
                url = thumbnailUrl,
                contentDescription = title,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(TwoRowItemSize)
                        .clip(imageShape),
                contentScale = ContentScale.Crop,
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )

        if (song != null) {
            SongMetadataRow(song, modifier = Modifier.fillMaxWidth(), textStyle = MaterialTheme.typography.labelSmall)
        } else if (subtitle.isNotEmpty()) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isExplicit) ExplicitBadge()
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun keepListeningSubtitle(item: YTItem): String =
    buildString {
        append(
            when (item) {
                is SongItem -> item.artists.joinToString { it.name }
                is AlbumItem -> item.artists.joinToString { it.name }
                is ArtistItem -> stringResource(R.string.media_type_artist)
                is PlaylistItem -> item.author ?: stringResource(R.string.media_type_playlist)
                is PodcastItem -> stringResource(R.string.media_type_podcast)
                is EpisodeItem -> stringResource(R.string.media_type_episode)
                is BrowseItem -> item.subtitle ?: stringResource(R.string.media_type_browse)
            },
        )
        if (item is SongItem) {
            item.duration?.let { duration ->
                val minutes = duration / 60
                val secs = duration % 60
                append(" · $minutes:${secs.toString().padStart(2, '0')}")
            }
        }
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SquareImageCarousel(
    items: List<YTItem>,
    onItemClick: (YTItem) -> Unit,
    onShowMenu: ((YTItem) -> Unit)? = null,
) {
    SquareImageStyleCarousel(
        itemCount = items.size,
        title = { index -> items[index].title },
        subtitle = { index -> squareImageSubtitle(items[index]) },
        thumbnailUrl = { index -> items[index].thumbnail },
        isExplicit = { index ->
            val item = items[index]
            (item is SongItem && item.isExplicit) || (item is AlbumItem && item.isExplicit)
        },
        onItemClick = { index -> onItemClick(items[index]) },
        onItemLongClick = onShowMenu?.let { showMenu -> { index -> showMenu(items[index]) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SquareImageStyleCarousel(
    itemCount: Int,
    title: (Int) -> String,
    subtitle: @Composable (Int) -> String,
    thumbnailUrl: (Int) -> String?,
    modifier: Modifier = Modifier,
    imageShape: @Composable (Int) -> Shape = { RoundedCornerShape(LargeItemCornerRadius) },
    isExplicit: (Int) -> Boolean = { false },
    useMultiBrowseCarousel: Boolean = true,
    onItemClick: (Int) -> Unit = {},
    onItemLongClick: ((Int) -> Unit)? = null,
    enabled: Boolean = true,
) {
    if (!useMultiBrowseCarousel) {
        LazyRow(
            modifier = modifier.fillMaxWidth().height(190.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            contentPadding = PaddingValues(horizontal = 0.dp),
        ) {
            items(itemCount, key = { index -> "square-$index-${title(index)}" }) { index ->
                SquareImageStyleItem(
                    title = title(index),
                    subtitle = subtitle(index),
                    thumbnailUrl = thumbnailUrl(index),
                    imageShape = imageShape(index),
                    isExplicit = isExplicit(index),
                    modifier = Modifier.width(TwoRowItemSize),
                    onClick = { onItemClick(index) },
                    onLongClick = onItemLongClick?.let { longClick -> { longClick(index) } },
                    enabled = enabled,
                )
            }
        }
        return
    }

    M3MultiBrowseCarousel(
        itemCount = itemCount,
        preferredItemWidth = TwoRowItemSize,
        itemSpacing = 5.dp,
        contentPadding = PaddingValues(horizontal = 0.dp),
        modifier = modifier.fillMaxWidth().height(190.dp),
    ) { index ->
        SquareImageStyleItem(
            title = title(index),
            subtitle = subtitle(index),
            thumbnailUrl = thumbnailUrl(index),
            imageShape = imageShape(index),
            isExplicit = isExplicit(index),
            modifier =
                Modifier
                    .graphicsLayer {
                        alpha = if (carouselItemDrawInfo.size >= carouselItemDrawInfo.maxSize * 0.7f) 1f else 0f
                    },
            onClick = { onItemClick(index) },
            onLongClick = onItemLongClick?.let { longClick -> { longClick(index) } },
            enabled = enabled,
        )
    }
}

@Composable
private fun SquareImageStyleItem(
    title: String,
    subtitle: String,
    thumbnailUrl: String?,
    imageShape: Shape,
    isExplicit: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
    onLongClick: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    Column(
        modifier =
            modifier
                .focusedItemBorder(imageShape)
                .combinedClickable(
                    enabled = enabled,
                    onClick = onClick,
                    onLongClick = onLongClick,
                ),
    ) {
        AsyncImage(
            url = thumbnailUrl,
            contentDescription = title,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(imageShape),
            contentScale = ContentScale.Crop,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isExplicit) {
                Text(
                    text = "✱ ",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (subtitle.isNotEmpty()) {
            Text(
                text = subtitle,
                modifier = Modifier.padding(horizontal = 4.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun squareImageSubtitle(item: YTItem): String =
    when (item) {
        is SongItem -> item.artists.joinToString { it.name }
        is AlbumItem -> item.artists.joinToString { it.name }
        is ArtistItem -> stringResource(R.string.media_type_artist)
        is PlaylistItem -> item.author ?: stringResource(R.string.media_type_playlist)
        is PodcastItem -> stringResource(R.string.media_type_podcast)
        is EpisodeItem -> stringResource(R.string.media_type_episode)
        is BrowseItem -> item.subtitle ?: stringResource(R.string.media_type_browse)
    }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrackItemCarousel(
    items: List<YTItem>,
    onItemClick: (YTItem) -> Unit,
    onShowMenu: ((YTItem) -> Unit)? = null,
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        contentPadding = PaddingValues(horizontal = 1.dp),
        modifier = Modifier.fillMaxWidth().height(170.dp).focusGroup(),
    ) {
        itemsIndexed(items) { _, item ->
            Column(
                modifier =
                    Modifier
                        .width(OneRowItemSize)
                        .focusedItemBorder(RoundedCornerShape(LargeItemCornerRadius))
                        .combinedClickable(
                            onClick = { onItemClick(item) },
                            onLongClick = onShowMenu?.let { showMenu -> { showMenu(item) } },
                        ),
            ) {
                Box(modifier = Modifier.size(OneRowItemSize)) {
                    if (item.thumbnail != null) {
                        AsyncImage(
                            url = item.thumbnail,
                            contentDescription = item.title,
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(LargeItemCornerRadius)),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Box(
                            modifier =
                                Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(ThumbnailCornerRadius))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                        )
                    }
                }
                Column {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val isExplicit = (item is SongItem && item.isExplicit) || (item is AlbumItem && item.isExplicit)
                        if (isExplicit) {
                            Text(
                                text = "✱ ",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    val subtitle = squareImageSubtitle(item)
                    if (subtitle.isNotEmpty()) {
                        Text(
                            text = subtitle,
                            modifier = Modifier.padding(horizontal = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TiledTrackGrid(
    items: List<YTItem>,
    onItemClick: (YTItem) -> Unit,
    onShowMenu: ((YTItem) -> Unit)? = null,
    modifier: Modifier = Modifier,
    firstItemFocusRequester: FocusRequester? = null,
    rows: Int = 2,
    columns: Int = 3,
) {
    val visibleItems = items.take(rows * columns)
    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier =
            modifier
                .fillMaxWidth()
                .height(230.dp * rows)
                .focusGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        userScrollEnabled = false,
    ) {
        items(visibleItems.size) { index ->
            val item = visibleItems[index]
            YtGridItem(
                item = item,
                onClick = { onItemClick(item) },
                modifier =
                    Modifier
                        .then(
                            if (index == 0 &&
                                firstItemFocusRequester != null
                            ) {
                                Modifier.focusRequester(firstItemFocusRequester)
                            } else {
                                Modifier
                            },
                        ).fillMaxWidth(),
                fillWidth = true,
                onShowMenu = onShowMenu?.let { showMenu -> { song -> showMenu(song) } },
                onLongClick = onShowMenu?.let { showMenu -> { showMenu(item) } },
            )
        }
    }
}

@Composable
fun QuickPickVerticalItem(
    song: SongItem,
    onPlaySong: (SongItem) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(ListItemHeight)
                .clip(RoundedCornerShape(8.dp))
                .focusedItemBorder(RoundedCornerShape(8.dp))
                .clickable { onPlaySong(song) }
                .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (song.thumbnail != null) {
            AsyncImage(
                url = song.thumbnail,
                contentDescription = null,
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                contentScale = ContentScale.Crop,
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )

            Text(
                text =
                    buildString {
                        append(song.artists.joinToString { it.name })
                        song.duration?.let { duration ->
                            append(" · ")
                            val minutes = duration / 60
                            val secs = duration % 60
                            append("$minutes:${secs.toString().padStart(2, '0')}")
                        }
                    },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Track/Item card component for horizontal carousels.
 * 115px width, 115px thumbnail with 12px radius, title (14px medium),
 * artist/metadata (10px secondary), metadata icons for explicit/favorite/etc.
 */
@Composable
fun TrackItemCard(
    item: YTItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val thumbnailSize = 115.dp
    val thumbnailRadius = 12.dp

    Column(
        modifier =
            modifier
                .width(thumbnailSize)
                .height(180.dp) // Forced fixed height
                .focusedItemBorder(RoundedCornerShape(thumbnailRadius))
                .clickable(onClick = onClick),
    ) {
        val shape =
            when (item) {
                is PodcastItem -> CircleShape
                else -> RoundedCornerShape(thumbnailRadius)
            }

        Box(
            modifier = Modifier.size(thumbnailSize),
            contentAlignment = Alignment.BottomEnd,
        ) {
            if (item.thumbnail != null) {
                AsyncImage(
                    url = item.thumbnail,
                    contentDescription = item.title,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .clip(shape)
                            .shadow(8.dp, shape),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .clip(shape)
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )

            // Metadata icons
            when (item) {
                is SongItem -> {
                    SongStatusBadges(item)
                }

                is AlbumItem -> {
                    if (item.isExplicit) {
                        Icon(
                            SongStatusIcons.Explicit,
                            contentDescription = stringResource(R.string.explicit),
                            modifier = Modifier.size(10.dp),
                            tint = Color.Unspecified,
                        )
                    }
                }

                else -> {}
            }
        }

        val subtitle =
            when (item) {
                is SongItem -> item.artists.joinToString { it.name }
                is AlbumItem -> item.artists.joinToString { it.name }
                is ArtistItem -> stringResource(R.string.media_type_artist)
                is PlaylistItem -> item.author ?: stringResource(R.string.media_type_playlist)
                is PodcastItem -> item.author ?: stringResource(R.string.media_type_podcast)
                is EpisodeItem -> item.author?.name ?: stringResource(R.string.media_type_episode)
                is BrowseItem -> item.subtitle ?: stringResource(R.string.media_type_browse)
            }

        if (subtitle.isNotEmpty()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * SimilarTo section header with circular artist thumbnail,
 * "Similar to" label, artist name in primary color,
 * forward arrow button in primary container.
 */
@Composable
fun SimilarToSection(
    artist: ArtistItem,
    onNavigateToArtist: (String) -> Unit,
    onClick: (() -> Unit)? = null,
    onShowMenu: ((ArtistItem) -> Unit)? = null,
) {
    val clickAction = onClick ?: { onNavigateToArtist(artist.id) }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(72.dp) // Forced fixed height
                .combinedClickable(
                    onClick = clickAction,
                    onLongClick = onShowMenu?.let { showMenu -> { showMenu(artist) } },
                ).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Circular artist thumbnail
        if (artist.thumbnail != null) {
            AsyncImage(
                url = artist.thumbnail,
                contentDescription = artist.title,
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                contentScale = ContentScale.Crop,
            )
        } else {
            Box(
                modifier =
                    Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(ThumbnailCornerRadius))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MetrolistIcons.Outlined.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.similar_to),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = artist.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Forward arrow button in primary container
        Surface(
            onClick = clickAction,
            modifier = Modifier.size(40.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = MetrolistIcons.Outlined.ChevronRight,
                    contentDescription = stringResource(R.string.see_all),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

/**
 * Mood And Genres horizontal scrolling carousel with expressive shapes.
 * Shows 2-column label chips with varying corner radius.
 */
@Composable
fun MoodAndGenresCarousel(
    genres: List<HomeViewModel.Genre>,
    onGenreClick: (HomeViewModel.Genre) -> Unit,
) {
    val listState = rememberLazyListState()

    val rows = genres.chunked(2)
    val cornerRadius = listOf(12.dp, 5.dp, 8.dp, 16.dp, 4.dp, 14.dp)

    LazyRow(
        state = listState,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(120.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        itemsIndexed(rows) { rowIndex, rowGenres ->
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowGenres.forEachIndexed { colIndex, genre ->
                    val radiusIndex = (rowIndex * 2 + colIndex) % cornerRadius.size
                    val cornerRadius = cornerRadius[radiusIndex]

                    Surface(
                        onClick = { onGenreClick(genre) },
                        modifier =
                            Modifier
                                .width(160.dp)
                                .height(56.dp),
                        shape = RoundedCornerShape(cornerRadius),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.CenterStart,
                        ) {
                            Text(
                                text = genre.name,
                                modifier = Modifier.padding(horizontal = 16.dp),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NewReleaseItem(
    album: AlbumItem,
    onClick: () -> Unit,
    onPlayClick: () -> Unit,
    onShowMenu: ((AlbumItem) -> Unit)? = null,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = onShowMenu?.let { showMenu -> { showMenu(album) } },
                ),
    ) {
        if (album.thumbnail != null) {
            AsyncImage(
                url = album.thumbnail,
                contentDescription = null,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(ThumbnailCornerRadius)),
                contentScale = ContentScale.Crop,
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text =
                        stringResource(
                            R.string.artist_and_media_type,
                            album.artists.joinToString { it.name },
                            stringResource(R.string.media_type_album),
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            androidx.compose.material3.FilledIconButton(
                onClick = onPlayClick,
            ) {
                Icon(
                    imageVector = MetrolistIcons.Default.PlayArrow,
                    contentDescription = stringResource(R.string.play),
                )
            }
        }
    }
}
