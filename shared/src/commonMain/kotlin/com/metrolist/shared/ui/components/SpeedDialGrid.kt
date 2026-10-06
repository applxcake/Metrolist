package com.metrolist.shared.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.constants.ThumbnailCornerRadius
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.view_artist
import com.metrolist.shared.generated.resources.view_podcast
import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.EpisodeItem
import com.metrolist.shared.model.PodcastItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.utils.artistArtworkShape
import com.metrolist.shared.ui.utils.carouselScroll
import com.metrolist.shared.viewmodels.shouldShowSpeedDialSurprise
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpeedDialGrid(
    items: List<YTItem>,
    pinnedIds: List<String>,
    surprisePinned: Boolean,
    onItemClick: (YTItem) -> Unit,
    onShowSpeedDialMenu: ((YTItem) -> Unit)? = null,
    onShowSpeedDialSecondaryMenu: ((YTItem) -> Unit)? = null,
    onShowSurpriseMenu: (() -> Unit)? = null,
    onShowSurpriseSecondaryMenu: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    isLandscape: Boolean = false,
    landscapeMaxItemSize: Dp = 136.dp,
    gridState: LazyGridState,
    showSurprise: Boolean = true,
    surpriseAtEndOfFirstPage: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    currentSongId: String? = null,
    isPlaying: Boolean = false,
    isItemEnabled: (YTItem) -> Boolean = { true },
) {
    val enabledItems = items.filter(isItemEnabled)
    val showSurprise =
        showSurprise && enabledItems.isNotEmpty() && shouldShowSpeedDialSurprise(items.size, surprisePinned)
    val contentCount = items.size + if (showSurprise) 1 else 0
    val surpriseIndex = if (surpriseAtEndOfFirstPage) items.size.coerceAtMost(8) else 0
    val itemGap = 6.dp

    if (isLandscape) {
        val rows = 3
        val flingBehavior = rememberSnapFlingBehavior(gridState, SnapPosition.Start)
        val gridHeight = landscapeMaxItemSize * rows + itemGap * (rows - 1)

        LazyHorizontalGrid(
            rows = GridCells.Fixed(rows),
            state = gridState,
            flingBehavior = flingBehavior,
            modifier =
                modifier
                    .fillMaxWidth()
                    .height(gridHeight)
                    .clipToBounds()
                    .focusGroup()
                    .carouselScroll(gridState, flingBehavior),
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(itemGap),
            verticalArrangement = Arrangement.spacedBy(itemGap),
        ) {
            items(contentCount) { index ->
                val itemModifier = Modifier.size(landscapeMaxItemSize)
                if (showSurprise && index == surpriseIndex) {
                    Dice(
                        items = enabledItems,
                        isPinned = surprisePinned,
                        onShowMenu = onShowSurpriseMenu,
                        onShowSecondaryMenu = onShowSurpriseSecondaryMenu,
                        modifier = itemModifier,
                        onItemClick = onItemClick,
                    )
                } else {
                    val itemIndex = if (!showSurprise || index < surpriseIndex) index else index - 1
                    val item = items[itemIndex]
                    val enabled = isItemEnabled(item)
                    SpeedDialGridItem(
                        item = item,
                        isPinned = item.id in pinnedIds,
                        modifier = itemModifier,
                        onClick = { onItemClick(item) },
                        onShowMenu = onShowSpeedDialMenu?.takeIf { enabled }?.let { menu -> { menu(item) } },
                        onShowSecondaryMenu =
                            onShowSpeedDialSecondaryMenu?.takeIf { enabled }?.let { menu -> { menu(item) } },
                        isCurrent = item.id == currentSongId,
                        isPlaying = isPlaying,
                        enabled = enabled,
                    )
                }
            }
        }
    } else {
        val pagerState = rememberPagerState(pageCount = { (contentCount + 8) / 9 })
        val flingBehavior = PagerDefaults.flingBehavior(pagerState)
        Column(modifier = modifier) {
            HorizontalPager(
                state = pagerState,
                pageSpacing = 16.dp,
                flingBehavior = flingBehavior,
                modifier = Modifier.clipToBounds().focusGroup().carouselScroll(pagerState, flingBehavior),
            ) { page ->
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val itemSize = ((maxWidth - itemGap * 2) / 3).coerceAtLeast(0.dp)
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
                                        val itemModifier = Modifier.size(itemSize)
                                        if (showSurprise && contentIndex == surpriseIndex) {
                                            Dice(
                                                items = enabledItems,
                                                isPinned = surprisePinned,
                                                onShowMenu = onShowSurpriseMenu,
                                                onShowSecondaryMenu = onShowSurpriseSecondaryMenu,
                                                modifier = itemModifier,
                                                onItemClick = onItemClick,
                                            )
                                        } else {
                                            val itemIndex =
                                                if (!showSurprise ||
                                                    contentIndex < surpriseIndex
                                                ) {
                                                    contentIndex
                                                } else {
                                                    contentIndex - 1
                                                }
                                            val item = items[itemIndex]
                                            val enabled = isItemEnabled(item)
                                            SpeedDialGridItem(
                                                item = item,
                                                isPinned = item.id in pinnedIds,
                                                modifier = itemModifier,
                                                onClick = { onItemClick(item) },
                                                onShowMenu =
                                                    onShowSpeedDialMenu?.takeIf { enabled }?.let { menu -> { menu(item) } },
                                                onShowSecondaryMenu =
                                                    onShowSpeedDialSecondaryMenu
                                                        ?.takeIf { enabled }
                                                        ?.let { menu -> { menu(item) } },
                                                isCurrent = item.id == currentSongId,
                                                isPlaying = isPlaying,
                                                enabled = enabled,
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
                Spacer(Modifier.height(8.dp))
                SpeedDialPageIndicator(pagerState)
            }
        }
    }
}

@Composable
private fun SpeedDialPageIndicator(pagerState: PagerState) {
    Row(
        modifier = Modifier.height(22.dp).fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val selectedPage = pagerState.currentPage + pagerState.currentPageOffsetFraction
        repeat(pagerState.pageCount) { iteration ->
            val selection = (1f - abs(selectedPage - iteration)).coerceIn(0f, 1f)
            val color =
                if (selection > 0f) {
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
                        .size(width = 6.dp + 12.dp * selection, height = 6.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SpeedDialGridItem(
    item: YTItem,
    isPinned: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onShowMenu: (() -> Unit)? = null,
    onShowSecondaryMenu: (() -> Unit)? = null,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(ThumbnailCornerRadius)
    val artworkShape =
        when (item) {
            is ArtistItem -> artistArtworkShape(item.id)
            is PodcastItem -> CircleShape
            else -> shape
        }
    val profileContentDescription =
        when (item) {
            is ArtistItem -> Res.string.view_artist
            is PodcastItem -> Res.string.view_podcast
            else -> null
        }
    Box(
        modifier =
            modifier
                .graphicsLayer { alpha = if (enabled) 1f else 0.38f }
                .clip(shape)
                .focusedItemBorder(shape)
                .combinedClickable(
                    enabled = enabled,
                    onClick = onClick,
                    onLongClick = onShowMenu,
                ).onSecondaryClick(onShowSecondaryMenu),
    ) {
        if (item.thumbnail != null) {
            AsyncImage(
                url = item.thumbnail,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(artworkShape),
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

        if (item is SongItem || item is EpisodeItem) {
            SongThumbnailPlayOverlay(
                isActive = isCurrent,
                isPlaying = isPlaying,
                shape = artworkShape,
            )
        }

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
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            profileContentDescription?.let {
                Icon(
                    MetrolistIcons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = stringResource(it),
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
            }
        }

        if (isPinned) {
            SpeedDialPinBadge(Modifier.align(Alignment.TopEnd).padding(6.dp))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Dice(
    items: List<YTItem>,
    isPinned: Boolean,
    onShowMenu: (() -> Unit)?,
    onShowSecondaryMenu: (() -> Unit)?,
    onItemClick: (YTItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var isRolling by remember { mutableStateOf(false) }
    var showRollLoading by remember { mutableStateOf(false) }
    var dotsVisible by remember { mutableStateOf(true) }
    var diceFace by remember { mutableStateOf(5) }
    val collapseProgress by animateFloatAsState(
        targetValue = if (isRolling && !showRollLoading) 1f else 0f,
        animationSpec = tween(durationMillis = 240),
        label = "diceCollapse",
    )

    val animationProgress by animateFloatAsState(
        targetValue = if (dotsVisible) 1f else 0f,
        animationSpec =
            tween(
                durationMillis = 400,
                easing = FastOutSlowInEasing,
            ),
        label = "diceAnimation",
    )

    Box(
        modifier =
            modifier
                .clip(RoundedCornerShape(ThumbnailCornerRadius))
                .background(MaterialTheme.colorScheme.secondaryContainer)
                .focusedItemBorder(RoundedCornerShape(ThumbnailCornerRadius))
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
                            onItemClick(randomItem)
                        }
                    },
                ).onSecondaryClick(onShowSecondaryMenu),
        contentAlignment = Alignment.Center,
    ) {
        if (isPinned) {
            SpeedDialPinBadge(Modifier.align(Alignment.TopEnd).padding(6.dp))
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
                                val dotScale = ((animationProgress * 1000 - dotDelay) / 200f).coerceIn(0f, 1f)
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

private fun Modifier.onSecondaryClick(onClick: (() -> Unit)?): Modifier =
    if (onClick == null) {
        this
    } else {
        pointerInput(onClick) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) onClick()
                }
            }
        }
    }

@Composable
fun Modifier.focusedItemBorder(shape: Shape): Modifier {
    var isFocused by remember { mutableStateOf(false) }
    return onFocusChanged { isFocused = it.isFocused }
        .border(
            width = if (isFocused) 2.dp else 0.dp,
            color = if (isFocused) MaterialTheme.colorScheme.primary else Color.Transparent,
            shape = shape,
        )
}
