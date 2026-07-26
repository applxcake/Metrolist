@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

data class PlayerControlAction(
    val icon: ImageVector,
    val contentDescription: String,
    val onClick: () -> Unit,
    val checked: Boolean? = null,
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

    val buttonWidth = 48.dp
    val buttonHeight = 48.dp
    val iconSize = if (compact) 20.dp else 22.dp

    val interactionSources =
        remember(actions.size) {
            List(actions.size) { MutableInteractionSource() }
        }

    ButtonGroup(
        overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
        expandedRatio = 1f,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.height(buttonHeight),
    ) {
        actions.forEachIndexed { index, action ->
            customItem(
                buttonGroupContent = {
                    val actionWidth = if (action.wide) 64.dp else buttonWidth

                    val shapes =
                        when {
                            actions.size == 1 && roundStart && roundEnd -> {
                                ToggleButtonDefaults.shapes()
                            }

                            index == 0 -> {
                                if (roundStart) {
                                    ButtonGroupDefaults.connectedLeadingButtonShapes()
                                } else {
                                    ButtonGroupDefaults.connectedMiddleButtonShapes()
                                }
                            }

                            index == actions.lastIndex -> {
                                if (roundEnd) {
                                    ButtonGroupDefaults.connectedTrailingButtonShapes()
                                } else {
                                    ButtonGroupDefaults.connectedMiddleButtonShapes()
                                }
                            }

                            else -> {
                                ButtonGroupDefaults.connectedMiddleButtonShapes()
                            }
                        }

                    ToggleButton(
                        checked = action.checked == true,
                        onCheckedChange = { action.onClick() },
                        enabled = action.enabled,
                        shapes = shapes,
                        contentPadding = PaddingValues(0.dp),
                        colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                        interactionSource = interactionSources[index],
                        modifier =
                            Modifier
                                .size(width = actionWidth, height = buttonHeight)
                                .then(
                                    if (action.checked == null) {
                                        Modifier.clearAndSetSemantics {
                                            contentDescription = action.contentDescription
                                            role = Role.Button
                                            onClick {
                                                action.onClick()
                                                true
                                            }
                                        }
                                    } else {
                                        Modifier.semantics { contentDescription = action.contentDescription }
                                    },
                                ),
                    ) {
                        if (action.progress != null) {
                            Box(contentAlignment = Alignment.Center) {
                                ContainedLoadingIndicator(
                                    progress = { action.progress.coerceIn(0f, 1f) },
                                    modifier = Modifier.size(iconSize + 6.dp),
                                    indicatorColor = LocalContentColor.current,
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
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        leadingIcon = { Icon(action.icon, contentDescription = null) },
                        text = { Text(action.contentDescription) },
                        onClick = {
                            action.onClick()
                            menuState.dismiss()
                        },
                    )
                },
            )
        }
    }
}

@Composable
fun PlayerPrimaryControls(
    isPlaying: Boolean,
    playText: String,
    pauseText: String,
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
    previousText: String = "Previous",
    nextText: String = "Next",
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
                    if (showLabels) 2.2f else 1.4f
                } else if (isPrevPressed || isNextPressed) {
                    if (showLabels) 1.3f else 0.8f
                } else {
                    if (showLabels) 1.9f else 1.2f
                }
            ) * compactFactor,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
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
    )

    val effectiveButtonHeight = buttonHeight
    val isCompact = effectiveButtonHeight < 52.dp
    val minPlayWidth =
        if (showLabels) {
            if (effectiveButtonHeight < 40.dp) {
                44.dp
            } else if (effectiveButtonHeight < 48.dp) {
                80.dp
            } else if (isCompact) {
                100.dp
            } else {
                160.dp
            }
        } else {
            if (effectiveButtonHeight < 40.dp) {
                44.dp
            } else if (effectiveButtonHeight < 48.dp) {
                64.dp
            } else {
                80.dp
            }
        }
    val sideShape = if (isCompact) RoundedCornerShape(24.dp) else RoundedCornerShape(48.dp)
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
            onClick = onSkipPrevious,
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
                    .height(effectiveButtonHeight)
                    .weight(backButtonWeight),
        ) {
            Icon(MetrolistIcons.Rounded.SkipPrevious, previousText, modifier = Modifier.size(iconSize))
        }

        Spacer(Modifier.width(if (isCompact) 6.dp else 8.dp))

        FilledTonalButton(
            onClick = onTogglePlay,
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
                    )
                }
            }
        }
        Spacer(Modifier.width(if (isCompact) 6.dp else 8.dp))

        FilledTonalButton(
            onClick = onSkipNext,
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
                    .height(effectiveButtonHeight)
                    .weight(nextButtonWeight),
        ) {
            Icon(MetrolistIcons.Rounded.SkipNext, nextText, modifier = Modifier.size(iconSize))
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
    val iconSize = if (compact) 20.dp else 22.dp
    val buttonHeight = 48.dp

    val actions =
        buildList {
            if (showLikeShare) {
                add(
                    PlayerControlAction(
                        icon = MetrolistIcons.Outlined.Share,
                        contentDescription = "Share",
                        onClick = onShareClick,
                    ),
                )
                add(
                    PlayerControlAction(
                        icon = if (isLiked) MetrolistIcons.Default.Favorite else MetrolistIcons.Outlined.FavoriteBorder,
                        contentDescription = "Like",
                        onClick = onLikeClick,
                        checked = isLiked,
                    ),
                )
            }
            add(
                PlayerControlAction(
                    icon = MetrolistIcons.Outlined.Shuffle,
                    contentDescription = "Shuffle",
                    onClick = onShuffleClick,
                    checked = isShuffled,
                ),
            )
            add(
                PlayerControlAction(
                    icon =
                        when (repeatMode) {
                            RepeatMode.ONE -> MetrolistIcons.Outlined.RepeatOne
                            else -> MetrolistIcons.Outlined.Repeat
                        },
                    contentDescription = "Repeat",
                    onClick = onRepeatClick,
                    checked = repeatMode != RepeatMode.OFF,
                ),
            )
            add(
                PlayerControlAction(
                    icon = MetrolistIcons.Outlined.MoreVert,
                    contentDescription = "More",
                    onClick = onMoreClick,
                ),
            )
        }

    if (actions.isEmpty()) return

    val interactionSources =
        remember(actions.size) {
            List(actions.size) { MutableInteractionSource() }
        }

    ButtonGroup(
        overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
        expandedRatio = 1f,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.height(buttonHeight),
    ) {
        actions.forEachIndexed { index, action ->
            customItem(
                buttonGroupContent = {
                    val shapes =
                        when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            actions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        }
                    ToggleButton(
                        checked = action.checked == true,
                        onCheckedChange = { action.onClick() },
                        enabled = action.enabled,
                        shapes = shapes,
                        contentPadding = PaddingValues(0.dp),
                        colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                        interactionSource = interactionSources[index],
                        modifier =
                            Modifier
                                .size(width = buttonHeight, height = buttonHeight)
                                .then(
                                    if (action.checked == null) {
                                        Modifier.clearAndSetSemantics {
                                            contentDescription = action.contentDescription
                                            role = Role.Button
                                            onClick {
                                                action.onClick()
                                                true
                                            }
                                        }
                                    } else {
                                        Modifier.semantics { contentDescription = action.contentDescription }
                                    },
                                ),
                    ) {
                        Icon(
                            imageVector = action.icon,
                            contentDescription = null,
                            modifier = Modifier.size(iconSize),
                        )
                    }
                },
                menuContent = { menuState ->
                    DropdownMenuItem(
                        leadingIcon = { Icon(action.icon, contentDescription = null) },
                        text = { Text(action.contentDescription) },
                        onClick = {
                            action.onClick()
                            menuState.dismiss()
                        },
                    )
                },
            )
        }
    }
}

@Composable
fun PlayerLikeShareButtons(
    isLiked: Boolean,
    onLikeClick: () -> Unit,
    onShareClick: () -> Unit,
    modifier: Modifier = Modifier,
    groupHeight: Dp = 34.dp,
    buttonWidth: Dp = groupHeight,
    iconSize: Dp = 16.dp,
) {
    var isCopied by remember { mutableStateOf(false) }
    var copyJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val coroutineScope = rememberCoroutineScope()

    val shareInteractionSource = remember { MutableInteractionSource() }
    val likeInteractionSource = remember { MutableInteractionSource() }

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

    ButtonGroup(
        overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
        expandedRatio = 1f,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier.height(groupHeight),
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
                    colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                    interactionSource = shareInteractionSource,
                    modifier =
                        Modifier
                            .size(width = buttonWidth, height = groupHeight)
                            .clearAndSetSemantics {
                                contentDescription = if (isCopied) "Link copied to clipboard" else "Share"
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
                    text = { Text(if (isCopied) "Copied!" else "Share") },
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
                    colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                    interactionSource = likeInteractionSource,
                    modifier =
                        Modifier
                            .size(width = buttonWidth, height = groupHeight)
                            .semantics { contentDescription = "Like" },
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
                    text = { Text("Like") },
                    onClick = {
                        onLikeClick()
                        menuState.dismiss()
                    },
                )
            },
        )
    }
}
