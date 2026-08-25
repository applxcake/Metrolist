package com.metrolist.shared.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

@Composable
fun GenreCard(
    title: String,
    onClick: () -> Unit,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        shape = shape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        tonalElevation = 1.dp,
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = title,
                modifier = Modifier.padding(horizontal = 16.dp),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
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
    seeAllLabel: String? = null,
    shuffleLabel: String? = null,
    playAllLabel: String? = null,
    onClick: (() -> Unit)? = null,
    onPlayAllClick: (() -> Unit)? = null,
    onShuffleClick: (() -> Unit)? = null,
    isWide: Boolean = false,
) {
    val titleStyle = if (isWide) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall
    val rowHeight = if (isWide) 56.dp else 48.dp

    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .height(rowHeight)
                .then(
                    if (onClick != null) {
                        Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick)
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
                        .size(if (isWide) 40.dp else 28.dp)
                        .clip(
                            if (isArtistEndpoint) CircleShape else RoundedCornerShape(4.dp),
                        ),
            )
            Spacer(modifier = Modifier.width(if (isWide) 12.dp else 8.dp))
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
                style = titleStyle,
                fontWeight = if (isWide) FontWeight.Bold else FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        if (onClick != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (seeAllLabel != null) {
                    Text(
                        text = seeAllLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                SectionActionButton(
                    icon = MetrolistIcons.Outlined.ChevronRight,
                    contentDescription = seeAllLabel,
                    onClick = onClick,
                    isWide = isWide,
                )
            }
        } else if (onShuffleClick != null) {
            SectionActionButton(
                icon = MetrolistIcons.Default.Shuffle,
                contentDescription = shuffleLabel,
                onClick = onShuffleClick,
                isWide = isWide,
            )
        } else if (onPlayAllClick != null) {
            IconButton(onClick = onPlayAllClick, modifier = if (isWide) Modifier.size(48.dp) else Modifier) {
                Icon(
                    MetrolistIcons.Default.PlayArrow,
                    contentDescription = playAllLabel,
                    modifier = if (isWide) Modifier.size(32.dp) else Modifier,
                )
            }
        }
    }
}

@Composable
private fun SectionActionButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    isWide: Boolean = false,
) {
    val boxSize = if (isWide) 56.dp else 48.dp
    val surfaceSize = if (isWide) Modifier.size(40.dp, 30.dp) else Modifier.size(34.dp, 26.dp)
    val iconSize = if (isWide) 22.dp else 18.dp

    Box(
        modifier = Modifier.size(boxSize),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = surfaceSize,
            shape = RoundedCornerShape(100.dp),
            color = MaterialTheme.colorScheme.primary,
            onClick = onClick,
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

/**
 * Section header with a connected previous/next [ButtonGroup] (the same style used
 * by the speed dial) plus an optional localized "See all" affordance. The arrows are
 * always enabled and step through the content the way the speed dial does.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun SectionHeaderWithCarousel(
    title: String,
    isWide: Boolean,
    modifier: Modifier = Modifier,
    seeAllLabel: String? = null,
    onSeeAllClick: (() -> Unit)? = null,
    onPrevious: suspend () -> Unit = {},
    onNext: suspend () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val horizontalPadding = if (isWide) 24.dp else 16.dp
    val height = if (isWide) 56.dp else 48.dp
    val titleStyle = if (isWide) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.headlineSmall

    Row(
        modifier = modifier.fillMaxWidth().height(height).padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .then(if (onSeeAllClick != null) Modifier.clickable(onClick = onSeeAllClick) else Modifier)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = titleStyle,
                fontWeight = if (isWide) FontWeight.Bold else FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (onSeeAllClick != null && seeAllLabel != null) {
                Spacer(Modifier.width(8.dp))
                Text(
                    text = seeAllLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(
                    MetrolistIcons.Outlined.ChevronRight,
                    contentDescription = seeAllLabel,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(if (isWide) 22.dp else 18.dp),
                )
            }
        }

        Spacer(Modifier.weight(1f))

        ButtonGroup(
            overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
            expandedRatio = 1f,
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(32.dp),
        ) {
            customItem(
                buttonGroupContent = {
                    ToggleButton(
                        checked = false,
                        onCheckedChange = { scope.launch { onPrevious() } },
                        shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                        contentPadding = PaddingValues(0.dp),
                        colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Icon(
                            MetrolistIcons.Default.ChevronLeft,
                            contentDescription = stringResource(Res.string.previous),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        leadingIcon = { Icon(MetrolistIcons.Default.ChevronLeft, contentDescription = null) },
                        text = { Text(stringResource(Res.string.previous)) },
                        onClick = {
                            scope.launch { onPrevious() }
                            menuState.dismiss()
                        },
                    )
                },
            )
            customItem(
                buttonGroupContent = {
                    ToggleButton(
                        checked = false,
                        onCheckedChange = { scope.launch { onNext() } },
                        shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                        contentPadding = PaddingValues(0.dp),
                        colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        Icon(
                            MetrolistIcons.Default.ChevronRight,
                            contentDescription = stringResource(Res.string.next),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        leadingIcon = { Icon(MetrolistIcons.Default.ChevronRight, contentDescription = null) },
                        text = { Text(stringResource(Res.string.next)) },
                        onClick = {
                            scope.launch { onNext() }
                            menuState.dismiss()
                        },
                    )
                },
            )
        }
        Spacer(Modifier.width(if (isWide) 8.dp else 4.dp))
    }
}

@Composable
public fun ScrollableRowWithArrows(
    title: String,
    isWide: Boolean,
    modifier: Modifier = Modifier,
    seeAllLabel: String? = null,
    onSeeAllClick: (() -> Unit)? = null,
    content: @Composable (LazyListState) -> Unit,
) {
    val state = rememberLazyListState()
    Column(modifier.fillMaxWidth()) {
        SectionHeaderWithCarousel(
            title = title,
            isWide = isWide,
            seeAllLabel = seeAllLabel,
            onSeeAllClick = onSeeAllClick,
            onPrevious = { scrollLazy(state, -1) },
            onNext = { scrollLazy(state, 1) },
        )
        Spacer(Modifier.height(if (isWide) 14.dp else 8.dp))
        content(state)
    }
}

@Composable
public fun ScrollableGridWithArrows(
    title: String,
    isWide: Boolean,
    modifier: Modifier = Modifier,
    seeAllLabel: String? = null,
    onSeeAllClick: (() -> Unit)? = null,
    content: @Composable (LazyGridState) -> Unit,
) {
    val state = rememberLazyGridState()
    Column(modifier.fillMaxWidth()) {
        SectionHeaderWithCarousel(
            title = title,
            isWide = isWide,
            seeAllLabel = seeAllLabel,
            onSeeAllClick = onSeeAllClick,
            onPrevious = { scrollGrid(state, -1) },
            onNext = { scrollGrid(state, 1) },
        )
        Spacer(Modifier.height(if (isWide) 14.dp else 8.dp))
        content(state)
    }
}

internal suspend fun scrollLazy(
    state: LazyListState,
    direction: Int,
) {
    val visible = state.layoutInfo.visibleItemsInfo.size
    val step = if (visible > 0) (visible / 3) * 3 else 9
    val target = (state.firstVisibleItemIndex + direction * step).coerceIn(0, (state.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
    state.animateScrollToItem(target)
}

internal suspend fun scrollGrid(
    state: LazyGridState,
    direction: Int,
) {
    val visible = state.layoutInfo.visibleItemsInfo.size
    val step = if (visible > 0) (visible / 3) * 3 else 9
    val target = (state.firstVisibleItemIndex + direction * step).coerceIn(0, (state.layoutInfo.totalItemsCount - 1).coerceAtLeast(0))
    state.animateScrollToItem(target)
}
