@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.action_like
import com.metrolist.shared.generated.resources.collapse
import com.metrolist.shared.generated.resources.copied
import com.metrolist.shared.generated.resources.expand
import com.metrolist.shared.generated.resources.link_copied_to_clipboard
import com.metrolist.shared.generated.resources.more_lyrics_options
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.next
import com.metrolist.shared.generated.resources.previous
import com.metrolist.shared.generated.resources.share
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.milliseconds

data class PlayerControlAction(
    val icon: ImageVector,
    val contentDescription: String,
    val onClick: () -> Unit,
    val checked: Boolean? = null,
    val enabled: Boolean = true,
    val text: String? = null,
    val wide: Boolean = false,
    val trailingText: String? = null,
)

@Composable
fun PlayerPrimaryControls(
    isPlaying: Boolean,
    isLoading: Boolean = false,
    playText: String,
    pauseText: String,
    onSkipPrevious: (() -> Unit)?,
    onTogglePlay: () -> Unit,
    onSkipNext: (() -> Unit)?,
    modifier: Modifier = Modifier,
    buttonHeight: Dp = 96.dp,
    sideButtonHeight: Dp? = null,
    showLabels: Boolean = true,
    sideButtonContainerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    sideButtonContentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    centerButtonContainerColor: Color = MaterialTheme.colorScheme.primary,
    centerButtonContentColor: Color = MaterialTheme.colorScheme.onPrimary,
    useRoundedRect: Boolean = false,
    playPauseFocusRequester: FocusRequester? = null,
    previousText: String = stringResource(Res.string.previous),
    nextText: String = stringResource(Res.string.next),
) {
    val prevInteractionSource = remember { MutableInteractionSource() }
    val nextInteractionSource = remember { MutableInteractionSource() }
    val playPauseInteractionSource = remember { MutableInteractionSource() }

    val isPrevPressed by prevInteractionSource.collectIsPressedAsState()
    val isNextPressed by nextInteractionSource.collectIsPressedAsState()
    val isPlayPausePressed by playPauseInteractionSource.collectIsPressedAsState()

    val compactFactor = if (buttonHeight < 48.dp) 0.55f else 1f
    val playPauseWeight by animateFloatAsState(
        targetValue =
            (
                if (isPlayPausePressed) {
                    2.2f
                } else if (isPrevPressed || isNextPressed) {
                    1.3f
                } else {
                    1.9f
                }
            ) * compactFactor,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "playPauseWeight",
    )
    val backButtonWeight by animateFloatAsState(
        targetValue =
            if (isPrevPressed) {
                0.9f
            } else if (isPlayPausePressed) {
                0.4f
            } else if (isNextPressed) {
                0.5f
            } else {
                0.6f
            },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "backButtonWeight",
    )
    val nextButtonWeight by animateFloatAsState(
        targetValue =
            if (isNextPressed) {
                0.9f
            } else if (isPlayPausePressed) {
                0.4f
            } else if (isPrevPressed) {
                0.5f
            } else {
                0.6f
            },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "nextButtonWeight",
    )

    val effectiveButtonHeight = buttonHeight
    val effectiveSideButtonHeight = sideButtonHeight ?: buttonHeight
    val isCompact = effectiveButtonHeight < 52.dp
    val minPlayWidth =
        if (effectiveButtonHeight < 40.dp) {
            44.dp
        } else if (effectiveButtonHeight < 48.dp) {
            80.dp
        } else if (isCompact) {
            100.dp
        } else {
            160.dp
        }
    val sideShape = RoundedCornerShape(effectiveSideButtonHeight / 2)
    val playShape =
        if (useRoundedRect) {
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
            onClick = { onSkipPrevious?.invoke() },
            enabled = onSkipPrevious != null,
            shape = sideShape,
            interactionSource = prevInteractionSource,
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = sideButtonContainerColor,
                    contentColor = sideButtonContentColor,
                ),
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            modifier =
                Modifier
                    .height(effectiveSideButtonHeight)
                    .weight(backButtonWeight),
        ) {
            Icon(MetrolistIcons.Rounded.SkipPrevious, previousText, modifier = Modifier.size(iconSize))
        }

        Spacer(Modifier.width(if (isCompact) 6.dp else 8.dp))

        FilledTonalButton(
            onClick = onTogglePlay,
            enabled = !isLoading,
            shape = playShape,
            interactionSource = playPauseInteractionSource,
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = centerButtonContainerColor,
                    contentColor = centerButtonContentColor,
                ),
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            modifier =
                Modifier
                    .height(effectiveButtonHeight)
                    .widthIn(min = minPlayWidth)
                    .weight(playPauseWeight)
                    .then(
                        if (playPauseFocusRequester != null) {
                            Modifier.focusRequester(playPauseFocusRequester)
                        } else {
                            Modifier
                        },
                    ),
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(if (isCompact) 20.dp else 28.dp),
                    color = centerButtonContentColor,
                    trackColor = centerButtonContentColor.copy(alpha = 0.24f),
                )
            } else {
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                        if (showLabels) {
                            null
                        } else if (isPlaying) {
                            pauseText
                        } else {
                            playText
                        },
                        modifier = Modifier.size(if (isCompact) 20.dp else 28.dp),
                    )
                    if (showLabels) {
                        Spacer(Modifier.width(if (isCompact) 6.dp else 10.dp))
                        Text(
                            if (isPlaying) pauseText else playText,
                            style = if (isCompact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.width(if (isCompact) 6.dp else 8.dp))

        FilledTonalButton(
            onClick = { onSkipNext?.invoke() },
            enabled = onSkipNext != null,
            shape = sideShape,
            interactionSource = nextInteractionSource,
            colors =
                ButtonDefaults.filledTonalButtonColors(
                    containerColor = sideButtonContainerColor,
                    contentColor = sideButtonContentColor,
                ),
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            modifier =
                Modifier
                    .height(effectiveSideButtonHeight)
                    .weight(nextButtonWeight),
        ) {
            Icon(MetrolistIcons.Rounded.SkipNext, nextText, modifier = Modifier.size(iconSize))
        }
    }
}

@Composable
fun PlayerLikeShareButtons(
    isLiked: Boolean,
    onLikeClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier,
    groupHeight: Dp = 36.dp,
    buttonWidth: Dp = groupHeight,
    iconSize: Dp = 18.dp,
    onMoreClick: (() -> Unit)? = null,
    isMoreActive: Boolean = false,
) {
    var isCopied by remember { mutableStateOf(false) }
    var copyJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val coroutineScope = rememberCoroutineScope()

    val shareInteractionSource = remember { MutableInteractionSource() }
    val likeInteractionSource = remember { MutableInteractionSource() }

    val linkCopiedDesc = stringResource(Res.string.link_copied_to_clipboard)
    val shareDesc = stringResource(Res.string.share)
    val likeDesc = stringResource(Res.string.action_like)
    val moreDesc = stringResource(Res.string.more_options)

    val handleShareClick = {
        onShareClick()
        isCopied = true
        copyJob?.cancel()
        copyJob =
            coroutineScope.launch {
                delay(800.milliseconds)
                isCopied = false
            }
    }

    val buttonColors =
        ToggleButtonDefaults.toggleButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    val likeButtonColors =
        ToggleButtonDefaults.toggleButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            checkedContainerColor = MaterialTheme.colorScheme.primary,
            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
        )

    Row(
        modifier = modifier.height(groupHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ButtonGroup(
            overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
            expandedRatio = 1f,
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(groupHeight),
        ) {
            customItem(
                buttonGroupContent = {
                    ToggleButton(
                        checked = isCopied,
                        onCheckedChange = { handleShareClick() },
                        shapes =
                            ButtonGroupDefaults.connectedLeadingButtonShapes(
                                checkedShape = ButtonGroupDefaults.connectedLeadingButtonShape,
                            ),
                        contentPadding = PaddingValues(0.dp),
                        colors = buttonColors,
                        interactionSource = shareInteractionSource,
                        modifier =
                            Modifier
                                .size(width = buttonWidth, height = groupHeight)
                                .clearAndSetSemantics {
                                    contentDescription = if (isCopied) linkCopiedDesc else shareDesc
                                    role = Role.Button
                                    onClick {
                                        handleShareClick()
                                        true
                                    }
                                },
                    ) {
                        Icon(
                            if (isCopied) MetrolistIcons.Default.Check else MetrolistIcons.Outlined.Share,
                            contentDescription = null,
                            modifier = Modifier.size(iconSize),
                        )
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                if (isCopied) MetrolistIcons.Default.Check else MetrolistIcons.Outlined.Share,
                                contentDescription = null,
                            )
                        },
                        text = { Text(if (isCopied) stringResource(Res.string.copied) else stringResource(Res.string.share)) },
                        onClick = {
                            handleShareClick()
                            menuState.dismiss()
                        },
                    )
                },
            )
            customItem(
                buttonGroupContent = {
                    ToggleButton(
                        checked = isLiked,
                        onCheckedChange = { onLikeClick() },
                        shapes =
                            ButtonGroupDefaults.connectedTrailingButtonShapes(
                                checkedShape = ButtonGroupDefaults.connectedTrailingButtonShape,
                            ),
                        contentPadding = PaddingValues(0.dp),
                        colors = likeButtonColors,
                        interactionSource = likeInteractionSource,
                        modifier =
                            Modifier
                                .size(width = buttonWidth, height = groupHeight)
                                .semantics { contentDescription = likeDesc },
                    ) {
                        Icon(
                            if (isLiked) MetrolistIcons.Default.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            modifier = Modifier.size(iconSize),
                        )
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                if (isLiked) MetrolistIcons.Default.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                                contentDescription = null,
                            )
                        },
                        text = { Text(stringResource(Res.string.action_like)) },
                        onClick = {
                            onLikeClick()
                            menuState.dismiss()
                        },
                    )
                },
            )
        }

        if (onMoreClick != null) {
            Spacer(Modifier.width(8.dp))
            ToggleButton(
                checked = isMoreActive,
                onCheckedChange = { onMoreClick() },
                shapes =
                    ButtonGroupDefaults.connectedLeadingButtonShapes(
                        shape = CircleShape,
                        pressedShape = CircleShape,
                        checkedShape = CircleShape,
                    ),
                contentPadding = PaddingValues(0.dp),
                colors = buttonColors,
                modifier =
                    Modifier
                        .size(buttonWidth, groupHeight)
                        .semantics { contentDescription = moreDesc },
            ) {
                Icon(
                    MetrolistIcons.Default.MoreVert,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}

@Composable
fun PlayerLyricsActionButtons(
    isLyricsExpanded: Boolean,
    onToggleLyricsExpanded: () -> Unit,
    onShowLyricsMenu: () -> Unit,
    modifier: Modifier = Modifier,
    groupHeight: Dp = 40.dp,
    buttonWidth: Dp = 48.dp,
    iconSize: Dp = 20.dp,
) {
    val expandDesc = stringResource(Res.string.expand)
    val collapseDesc = stringResource(Res.string.collapse)
    val moreOptionsDesc = stringResource(Res.string.more_lyrics_options)

    val expandInteractionSource = remember { MutableInteractionSource() }
    val menuInteractionSource = remember { MutableInteractionSource() }

    val buttonColors =
        ToggleButtonDefaults.toggleButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
            checkedContainerColor = MaterialTheme.colorScheme.primary,
            checkedContentColor = MaterialTheme.colorScheme.onPrimary,
        )

    Row(
        modifier = modifier.height(groupHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ButtonGroup(
            overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
            expandedRatio = 1f,
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.height(groupHeight),
        ) {
            customItem(
                buttonGroupContent = {
                    ToggleButton(
                        checked = isLyricsExpanded,
                        onCheckedChange = { onToggleLyricsExpanded() },
                        shapes =
                            ButtonGroupDefaults.connectedLeadingButtonShapes(
                                checkedShape = ButtonGroupDefaults.connectedLeadingButtonShape,
                            ),
                        contentPadding = PaddingValues(0.dp),
                        colors = buttonColors,
                        interactionSource = expandInteractionSource,
                        modifier =
                            Modifier
                                .size(width = buttonWidth, height = groupHeight)
                                .semantics {
                                    contentDescription = if (isLyricsExpanded) collapseDesc else expandDesc
                                },
                    ) {
                        Icon(
                            if (isLyricsExpanded) MetrolistIcons.Outlined.FullscreenExit else MetrolistIcons.Outlined.Fullscreen,
                            contentDescription = null,
                            modifier = Modifier.size(iconSize),
                        )
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                if (isLyricsExpanded) MetrolistIcons.Outlined.FullscreenExit else MetrolistIcons.Outlined.Fullscreen,
                                contentDescription = null,
                            )
                        },
                        text = { Text(if (isLyricsExpanded) collapseDesc else expandDesc) },
                        onClick = {
                            onToggleLyricsExpanded()
                            menuState.dismiss()
                        },
                    )
                },
            )
            customItem(
                buttonGroupContent = {
                    ToggleButton(
                        checked = false,
                        onCheckedChange = { onShowLyricsMenu() },
                        shapes =
                            ButtonGroupDefaults.connectedTrailingButtonShapes(
                                checkedShape = ButtonGroupDefaults.connectedTrailingButtonShape,
                            ),
                        contentPadding = PaddingValues(0.dp),
                        colors = buttonColors,
                        interactionSource = menuInteractionSource,
                        modifier =
                            Modifier
                                .size(width = buttonWidth, height = groupHeight)
                                .semantics { contentDescription = moreOptionsDesc },
                    ) {
                        Icon(
                            MetrolistIcons.Default.MoreHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(iconSize),
                        )
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(MetrolistIcons.Default.MoreHoriz, contentDescription = null)
                        },
                        text = { Text(moreOptionsDesc) },
                        onClick = {
                            onShowLyricsMenu()
                            menuState.dismiss()
                        },
                    )
                },
            )
        }
    }
}
