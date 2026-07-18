@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import com.metrolist.shared.ui.icons.MetrolistIcons
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.IconToggleButtonShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.RepeatMode

data class PlayerControlAction(
    val icon: ImageVector,
    val contentDescription: String,
    val onClick: () -> Unit,
    val checked: Boolean = false,
    val enabled: Boolean = true,
    val text: String? = null,
    val wide: Boolean = false,
    val progress: Float? = null,
)

@Composable
fun PlayerControlStrip(
    actions: List<PlayerControlAction>,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    roundStart: Boolean = true,
    roundEnd: Boolean = true,
) {
    if (actions.isEmpty()) return

    val buttonWidth = if (compact) 36.dp else 42.dp
    val buttonHeight = if (compact) 36.dp else 40.dp
    val iconSize = if (compact) 20.dp else 22.dp

    Row(
        modifier = modifier.height(buttonHeight),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        actions.forEachIndexed { index, action ->
            val actionWidth = if (action.wide) 64.dp else buttonWidth
            val shape = when {
                actions.size == 1 && roundStart && roundEnd -> RoundedCornerShape(20.dp)
                index == 0 && roundStart -> RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 4.dp, bottomEnd = 4.dp)
                index == actions.lastIndex && roundEnd -> RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 20.dp, bottomEnd = 20.dp)
                else -> RoundedCornerShape(4.dp)
            }
            FilledTonalIconToggleButton(
                checked = action.checked,
                onCheckedChange = { action.onClick() },
                enabled = action.enabled,
                shapes = expressiveSegmentIconToggleShapes(shape),
                modifier =
                    Modifier
                        .size(width = actionWidth, height = buttonHeight)
                        .semantics { contentDescription = action.contentDescription },
            ) {
                if (action.progress != null) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { action.progress.coerceIn(0f, 1f) },
                            modifier = Modifier.size(iconSize + 6.dp),
                            color = LocalContentColor.current,
                            strokeWidth = 2.dp,
                        )
                        Icon(
                            imageVector = action.icon,
                            contentDescription = null,
                            modifier = Modifier.size(iconSize - 4.dp),
                        )
                    }
                } else if (action.text != null) {
                    Text(
                        text = action.text,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                } else {
                    Icon(
                        imageVector = action.icon,
                        contentDescription = null,
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
        }
    }
}

@Composable
fun PlayerPrimaryControls(
    isPlaying: Boolean,
    onSkipPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier,
    buttonHeight: Dp = 96.dp,
    showLabels: Boolean = true,
    sideButtonContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    sideButtonContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    centerButtonContainerColor: Color = MaterialTheme.colorScheme.primary,
    centerButtonContentColor: Color = MaterialTheme.colorScheme.onPrimary,
    useRoundedRect: Boolean = false,
    playPauseFocusRequester: FocusRequester? = null,
) {
    val prevInteractionSource = remember { MutableInteractionSource() }
    val nextInteractionSource = remember { MutableInteractionSource() }
    val playPauseInteractionSource = remember { MutableInteractionSource() }

    val isPrevPressed by prevInteractionSource.collectIsPressedAsState()
    val isNextPressed by nextInteractionSource.collectIsPressedAsState()
    val isPlayPausePressed by playPauseInteractionSource.collectIsPressedAsState()

    val playPauseWeight by animateFloatAsState(
        targetValue =
            if (isPlayPausePressed) 2.2f
            else if (isPrevPressed || isNextPressed) 1.2f
            else 1.9f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )
    val backButtonWeight by animateFloatAsState(
        targetValue =
            if (isPrevPressed) 0.8f
            else if (isPlayPausePressed) 0.4f
            else 0.6f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )
    val nextButtonWeight by animateFloatAsState(
        targetValue =
            if (isNextPressed) 0.8f
            else if (isPlayPausePressed) 0.4f
            else 0.6f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )

    val isCompact = buttonHeight < 56.dp
    val sideShape = if (isCompact) RoundedCornerShape(24.dp) else RoundedCornerShape(48.dp)
    val playShape = if (useRoundedRect) {
        RoundedCornerShape(16.dp)
    } else if (isCompact) {
        if (isPlaying) RoundedCornerShape(14.dp) else RoundedCornerShape(28.dp)
    } else {
        if (isPlaying) RoundedCornerShape(20.dp) else RoundedCornerShape(48.dp)
    }
    val iconSize = if (isCompact) 20.dp else 24.dp

    Row(
        modifier = modifier.wrapContentWidth(Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        FilledTonalButton(
            onClick = onSkipPrevious,
            shape = sideShape,
            interactionSource = prevInteractionSource,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = sideButtonContainerColor,
                contentColor = sideButtonContentColor,
            ),
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            modifier = Modifier
                .height(buttonHeight)
                .weight(backButtonWeight),
        ) {
            Icon(MetrolistIcons.Rounded.SkipPrevious, null, modifier = Modifier.size(iconSize))
        }

        Spacer(Modifier.width(if (isCompact) 6.dp else 8.dp))

        FilledTonalButton(
            onClick = onTogglePlay,
            shape = playShape,
            interactionSource = playPauseInteractionSource,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = centerButtonContainerColor,
                contentColor = centerButtonContentColor,
            ),
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            modifier = Modifier
                .height(buttonHeight)
                .widthIn(min = if (isCompact) 100.dp else 160.dp)
                .weight(playPauseWeight)
                .then(
                    if (playPauseFocusRequester != null) {
                        Modifier.focusRequester(playPauseFocusRequester)
                    } else {
                        Modifier
                    },
                ),
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                    null,
                    modifier = Modifier.size(if (isCompact) 20.dp else 28.dp),
                )
                if (showLabels) {
                    Spacer(Modifier.width(if (isCompact) 6.dp else 10.dp))
                    Text(
                        if (isPlaying) "Pause" else "Play",
                        style = if (isCompact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                    )
                }
            }
        }
        Spacer(Modifier.width(if (isCompact) 6.dp else 8.dp))

        FilledTonalButton(
            onClick = onSkipNext,
            shape = sideShape,
            interactionSource = nextInteractionSource,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = sideButtonContainerColor,
                contentColor = sideButtonContentColor,
            ),
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            modifier = Modifier
                .height(buttonHeight)
                .weight(nextButtonWeight),
        ) {
            Icon(MetrolistIcons.Rounded.SkipNext, null, modifier = Modifier.size(iconSize))
        }
    }
}

@Composable
fun PlayerUtilityControls(
    isLiked: Boolean,
    onLikeClick: () -> Unit,
    onShareClick: () -> Unit,
    isShuffled: Boolean,
    onShuffleClick: () -> Unit,
    repeatMode: RepeatMode,
    onRepeatClick: () -> Unit,
    onMoreClick: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showLikeShare: Boolean = true,
) {
    val iconSize = if (compact) 18.dp else 20.dp
    val btnSize = if (compact) 32.dp else 40.dp
    val toggleShapes = expressiveRoundIconToggleShapes(compact)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 2.dp),
    ) {
        if (showLikeShare) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 20.dp,
                    bottomStart = 20.dp,
                    topEnd = 4.dp,
                    bottomEnd = 4.dp
                ),
                color = Color.Transparent,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(width = btnSize, height = btnSize),
            ) {
                IconButton(
                    onClick = onShareClick,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Icon(
                        MetrolistIcons.Outlined.Share,
                        contentDescription = "Share",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(iconSize),
                    )
                }
            }

            FilledTonalIconToggleButton(
                checked = isLiked,
                onCheckedChange = { onLikeClick() },
                shapes = expressiveSegmentIconToggleShapes(
                    RoundedCornerShape(
                        topStart = 4.dp,
                        bottomStart = 4.dp,
                        topEnd = 20.dp,
                        bottomEnd = 20.dp
                    ),
                ),
                modifier = Modifier.size(width = btnSize, height = btnSize),
            ) {
                Icon(
                    if (isLiked) MetrolistIcons.Default.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                    contentDescription = "Like",
                    modifier = Modifier.size(iconSize),
                )
            }

            Spacer(Modifier.width(if (compact) 4.dp else 8.dp))
        }

        IconToggleButton(
            checked = isShuffled,
            onCheckedChange = { onShuffleClick() },
            shapes = toggleShapes,
            modifier = Modifier.size(btnSize),
        ) {
            Icon(
                MetrolistIcons.Outlined.Shuffle,
                contentDescription = "Shuffle",
                modifier = Modifier.size(iconSize),
            )
        }

        val repeatIcon: ImageVector = when (repeatMode) {
            RepeatMode.ONE -> MetrolistIcons.Outlined.RepeatOne
            else -> MetrolistIcons.Outlined.Repeat
        }
        IconToggleButton(
            checked = repeatMode != RepeatMode.OFF,
            onCheckedChange = { onRepeatClick() },
            shapes = toggleShapes,
            modifier = Modifier.size(btnSize),
        ) {
            Icon(
                repeatIcon,
                contentDescription = "Repeat",
                modifier = Modifier.size(iconSize),
            )
        }

        Spacer(Modifier.width(if (compact) 4.dp else 8.dp))

        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(btnSize),
        ) {
            IconButton(
                onClick = onMoreClick,
                modifier = Modifier.fillMaxSize(),
            ) {
                Icon(
                    MetrolistIcons.Outlined.MoreVert,
                    contentDescription = "More",
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(if (compact) 20.dp else 24.dp),
                )
            }
        }
    }
}

@Composable
fun PlayerLikeShareButtons(
    isLiked: Boolean,
    onLikeClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val iconSize = 20.dp
    val groupHeight = 36.dp

    ButtonGroup(
        overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
        expandedRatio = 1f,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        modifier = modifier.height(groupHeight),
    ) {
        customItem(
            buttonGroupContent = {
                ToggleButton(
                    checked = false,
                    onCheckedChange = { onShareClick() },
                    shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                    contentPadding = PaddingValues(0.dp),
                    colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                ) {
                    Icon(
                        MetrolistIcons.Outlined.Share,
                        contentDescription = "Share",
                        modifier = Modifier.size(iconSize),
                    )
                }
            },
            menuContent = {
                DropdownMenuItem(
                    leadingIcon = { Icon(MetrolistIcons.Outlined.Share, contentDescription = null) },
                    text = { Text("Share") },
                    onClick = { onShareClick() },
                )
            },
        )
        customItem(
            buttonGroupContent = {
                ToggleButton(
                    checked = isLiked,
                    onCheckedChange = { onLikeClick() },
                    shapes = ButtonGroupDefaults.connectedTrailingButtonShapes(),
                    contentPadding = PaddingValues(0.dp),
                    colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                ) {
                    Icon(
                        if (isLiked) MetrolistIcons.Default.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                        contentDescription = "Like",
                        modifier = Modifier.size(iconSize),
                    )
                }
            },
            menuContent = {
                DropdownMenuItem(
                    leadingIcon = {
                        Icon(
                            if (isLiked) MetrolistIcons.Default.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                            contentDescription = null,
                        )
                    },
                    text = { Text("Like") },
                    onClick = { onLikeClick() },
                )
            },
        )
    }
}

private fun expressiveRoundIconToggleShapes(compact: Boolean) =
    IconToggleButtonShapes(
        shape = RoundedCornerShape(if (compact) 14.dp else 20.dp),
        pressedShape = RoundedCornerShape(if (compact) 10.dp else 14.dp),
        checkedShape = RoundedCornerShape(if (compact) 18.dp else 24.dp),
    )

private fun expressiveSegmentIconToggleShapes(shape: RoundedCornerShape) =
    IconToggleButtonShapes(
        shape = shape,
        pressedShape = RoundedCornerShape(12.dp),
        checkedShape = shape,
    )
