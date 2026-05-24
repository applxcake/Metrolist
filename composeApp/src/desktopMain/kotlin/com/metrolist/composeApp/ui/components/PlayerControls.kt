@file:OptIn(ExperimentalComposeUiApi::class)

package com.metrolist.composeApp.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.composeApp.constants.RepeatMode
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.Check
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

@Composable
fun PlayerPrimaryControls(
    isPlaying: Boolean,
    onSkipPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    modifier: Modifier = Modifier,
    buttonHeight: Dp = 96.dp,
    showLabels: Boolean = true,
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
            else 1.8f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )
    val backButtonWeight by animateFloatAsState(
        targetValue =
            if (isPrevPressed) 0.65f
            else if (isPlayPausePressed) 0.35f
            else 0.45f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )
    val nextButtonWeight by animateFloatAsState(
        targetValue =
            if (isNextPressed) 0.65f
            else if (isPlayPausePressed) 0.35f
            else 0.45f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )

    val isCompact = buttonHeight < 56.dp
    val sideShape = if (isCompact) RoundedCornerShape(24.dp) else RoundedCornerShape(48.dp)
    val playShape = if (isCompact) {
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
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            modifier = Modifier
                .height(buttonHeight)
                .weight(backButtonWeight),
        ) {
            Icon(Icons.Rounded.SkipPrevious, null, modifier = Modifier.size(iconSize))
        }

        Spacer(Modifier.width(if (isCompact) 6.dp else 8.dp))

        FilledTonalButton(
            onClick = onTogglePlay,
            shape = playShape,
            interactionSource = playPauseInteractionSource,
            colors = ButtonDefaults.filledTonalButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            modifier = Modifier
                .height(buttonHeight)
                .widthIn(min = if (isCompact) 100.dp else 160.dp)
                .weight(playPauseWeight),
        ) {
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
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
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
            modifier = Modifier
                .height(buttonHeight)
                .weight(nextButtonWeight),
        ) {
            Icon(Icons.Rounded.SkipNext, null, modifier = Modifier.size(iconSize))
        }
    }
}

@Composable
fun PlayerConnectedButtonGroup(
    onQueueClick: () -> Unit,
    onVolumeClick: () -> Unit,
    onLyricsClick: () -> Unit,
    isLyricsActive: Boolean = false,
    isQueueActive: Boolean = false,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    volume: Float = 1f,
    onVolumeChange: (Float) -> Unit = {},
    onMiniplayerClick: (() -> Unit)? = null,
    showMiniplayer: Boolean = false,
    onFullscreenClick: (() -> Unit)? = null,
    isFullscreen: Boolean = false,
    onShuffleClick: (() -> Unit)? = null,
    isShuffled: Boolean = false,
    onRepeatClick: (() -> Unit)? = null,
    repeatMode: RepeatMode = RepeatMode.OFF,
) {
    val btnSize = if (compact) 36.dp else 42.dp
    val iconSize = if (compact) 20.dp else 24.dp
    val groupHeight = if (compact) 36.dp else 40.dp

    Row(
        modifier = modifier.height(groupHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (onMiniplayerClick != null) {
            Surface(
                shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 4.dp, bottomEnd = 4.dp),
                color = if (showMiniplayer) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                border = if (!showMiniplayer) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                modifier = Modifier.size(width = btnSize, height = groupHeight),
            ) {
                IconButton(
                    onClick = onMiniplayerClick,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Icon(
                        if (showMiniplayer) Icons.Filled.PictureInPicture else Icons.Outlined.PictureInPicture,
                        contentDescription = if (showMiniplayer) "Close Miniplayer" else "Open Miniplayer",
                        tint = if (showMiniplayer) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
        }

        Surface(
            shape = if (onMiniplayerClick == null) RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 4.dp, bottomEnd = 4.dp) else RoundedCornerShape(4.dp),
            color = if (isQueueActive) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            border = if (!isQueueActive) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
            modifier = Modifier.size(width = btnSize, height = groupHeight),
        ) {
            IconButton(
                onClick = onQueueClick,
                modifier = Modifier.fillMaxSize(),
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.QueueMusic,
                    contentDescription = "Queue",
                    tint = if (isQueueActive) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    modifier = Modifier.size(iconSize),
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(4.dp),
            color = if (isLyricsActive) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            border = if (!isLyricsActive) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
            modifier = Modifier.size(width = btnSize, height = groupHeight),
        ) {
            IconButton(
                onClick = onLyricsClick,
                modifier = Modifier.fillMaxSize(),
            ) {
                Icon(
                    Icons.Outlined.Lyrics,
                    contentDescription = "Lyrics",
                    tint = if (isLyricsActive) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    modifier = Modifier.size(iconSize),
                )
            }
        }

        VolumeButtonWithSlider(
            volume = volume,
            onVolumeChange = onVolumeChange,
            btnSize = btnSize,
            iconSize = iconSize,
            groupHeight = groupHeight,
        )

        if (onShuffleClick != null) {
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = if (isShuffled) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                border = if (!isShuffled) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                modifier = Modifier.size(width = btnSize, height = groupHeight),
            ) {
                IconButton(
                    onClick = onShuffleClick,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Icon(
                        Icons.Outlined.Shuffle,
                        contentDescription = "Shuffle",
                        tint = if (isShuffled) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
        }

        if (onRepeatClick != null) {
            val repeatIcon: ImageVector = when (repeatMode) {
                RepeatMode.ONE -> Icons.Outlined.RepeatOne
                else -> Icons.Outlined.Repeat
            }
            Surface(
                shape = if (onFullscreenClick == null) RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 20.dp, bottomEnd = 20.dp) else RoundedCornerShape(4.dp),
                color = if (repeatMode != RepeatMode.OFF) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                border = if (repeatMode == RepeatMode.OFF) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
                modifier = Modifier.size(width = btnSize, height = groupHeight),
            ) {
                IconButton(
                    onClick = onRepeatClick,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Icon(
                        repeatIcon,
                        contentDescription = "Repeat",
                        tint = if (repeatMode != RepeatMode.OFF) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
        }

        if (onFullscreenClick != null) {
            Surface(
                shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 20.dp, bottomEnd = 20.dp),
                color = Color.Transparent,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.size(width = btnSize, height = groupHeight),
            ) {
                IconButton(
                    onClick = onFullscreenClick,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    Icon(
                        if (isFullscreen) Icons.Outlined.FullscreenExit else Icons.Outlined.Fullscreen,
                        contentDescription = if (isFullscreen) "Exit fullscreen" else "Fullscreen",
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                        modifier = Modifier.size(iconSize),
                    )
                }
            }
        }
    }
}

@Composable
private fun VolumeButtonWithSlider(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    btnSize: Dp,
    iconSize: Dp,
    groupHeight: Dp,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val sliderInteractionSource = remember { MutableInteractionSource() }
    val isSliderHovered by sliderInteractionSource.collectIsHoveredAsState()

    var showSlider by remember { mutableStateOf(false) }
    var isInteracting by remember { mutableStateOf(false) }

    LaunchedEffect(isHovered, isSliderHovered) {
        if (isHovered || isSliderHovered) {
            showSlider = true
        } else {
            delay(150)
            showSlider = false
        }
    }

    LaunchedEffect(isInteracting) {
        if (isInteracting) {
            delay(2000)
            isInteracting = false
        }
    }

    val sliderHeight = 100.dp
    val sliderPadding = 8.dp
    val popupContentWidth = 48.dp
    val popupWidth = popupContentWidth + sliderPadding * 2
    val popupHeight = sliderHeight + sliderPadding * 2

    Box(
        modifier = Modifier.size(width = btnSize, height = groupHeight),
    ) {
        Surface(
            shape = RoundedCornerShape(4.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxSize()
                .hoverable(interactionSource)
                .onPointerEvent(PointerEventType.Scroll) { event ->
                    val delta = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                    if (delta != 0f) {
                        isInteracting = true
                        onVolumeChange((volume - delta * 0.05f).coerceIn(0f, 1f))
                    }
                },
        ) {
            IconButton(
                onClick = { },
                modifier = Modifier.fillMaxSize(),
            ) {
                val icon = when {
                    volume > 0.66f -> Icons.AutoMirrored.Filled.VolumeUp
                    volume > 0.33f -> Icons.AutoMirrored.Filled.VolumeDown
                    volume > 0f -> Icons.AutoMirrored.Filled.VolumeMute
                    else -> Icons.AutoMirrored.Filled.VolumeOff
                }
                Icon(
                    icon,
                    contentDescription = "Volume",
                    tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    modifier = Modifier.size(iconSize),
                )
            }
        }

        if (showSlider) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = -(popupHeight + 4.dp))
                    .requiredSize(width = popupWidth, height = popupHeight)
                    .shadow(8.dp, RoundedCornerShape(12.dp))
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        RoundedCornerShape(12.dp),
                    )
                    .hoverable(sliderInteractionSource),
                contentAlignment = Alignment.Center,
            ) {
                MetrolistVerticalVolumeSlider(
                    value = volume,
                    onVolumeChange = onVolumeChange,
                    modifier = Modifier.requiredSize(width = popupContentWidth, height = sliderHeight),
                    isInteracting = isInteracting,
                    onInteractionChange = { isInteracting = it },
                )
            }
        }
    }
}

@Composable
private fun MetrolistVerticalVolumeSlider(
    value: Float,
    onVolumeChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    isInteracting: Boolean = false,
    onInteractionChange: (Boolean) -> Unit = {},
    sliderHeight: Dp = 100.dp,
) {
    val trackWidth = 24.dp

    Box(
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .width(trackWidth)
                .fillMaxHeight()
                .align(Alignment.Center)
                .clip(RoundedCornerShape(trackWidth / 2))
                .background(accentColor.copy(alpha = 0.2f)),
        )

        Box(
            modifier = Modifier
                .width(trackWidth)
                .fillMaxHeight(value)
                .align(Alignment.BottomCenter)
                .clip(RoundedCornerShape(trackWidth / 2))
                .background(accentColor),
        )

        Box(
            modifier = Modifier
                .width(28.dp)
                .height(4.dp)
                .align(Alignment.Center)
                .offset(y = (sliderHeight / 2 - 2.dp) * (1f - 2f * value))
                .background(Color.White.copy(alpha = 0.8f), RoundedCornerShape(2.dp)),
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        onInteractionChange(true)
                        val newValue = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                        onVolumeChange(newValue.coerceIn(0f, 1f))
                    }
                }
                .onPointerEvent(PointerEventType.Scroll) { event ->
                    val delta = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                    if (delta != 0f) {
                        onInteractionChange(true)
                        onVolumeChange((value - delta * 0.05f).coerceIn(0f, 1f))
                    }
                },
        )

        AnimatedVisibility(
            visible = isInteracting,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 2.dp,
            ) {
                Text(
                    text = "${(value * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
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

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 0.dp else 2.dp),
    ) {
        if (showLikeShare) {
            IconButton(onClick = onLikeClick, modifier = Modifier.size(btnSize)) {
                Icon(
                    if (isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(iconSize),
                )
            }

            IconButton(onClick = onShareClick, modifier = Modifier.size(btnSize)) {
                Icon(
                    Icons.Outlined.Share,
                    contentDescription = "Share",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(iconSize),
                )
            }

            Spacer(Modifier.width(if (compact) 4.dp else 8.dp))
        }

        IconButton(onClick = onShuffleClick, modifier = Modifier.size(btnSize)) {
            Icon(
                Icons.Outlined.Shuffle,
                contentDescription = "Shuffle",
                tint = if (isShuffled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(iconSize),
            )
        }

        val repeatIcon: ImageVector = when (repeatMode) {
            RepeatMode.ONE -> Icons.Outlined.RepeatOne
            else -> Icons.Outlined.Repeat
        }
        IconButton(onClick = onRepeatClick, modifier = Modifier.size(btnSize)) {
            Icon(
                repeatIcon,
                contentDescription = "Repeat",
                tint = if (repeatMode != RepeatMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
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
                    Icons.Outlined.MoreVert,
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
    val btnSize = 36.dp
    val iconSize = 20.dp
    val groupHeight = 36.dp
    var showCopiedIndicator by remember { mutableStateOf(false) }

    LaunchedEffect(showCopiedIndicator) {
        if (showCopiedIndicator) {
            delay(2000)
            showCopiedIndicator = false
        }
    }

    Row(
        modifier = modifier.height(groupHeight),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                bottomStart = 20.dp,
                topEnd = 4.dp,
                bottomEnd = 4.dp
            ),
            color = if (isLiked) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            border = if (!isLiked) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
            modifier = Modifier.size(width = btnSize, height = groupHeight),
        ) {
            IconButton(
                onClick = onLikeClick,
                modifier = Modifier.fillMaxSize(),
            ) {
                Icon(
                    if (isLiked) Icons.Default.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = "Like",
                    tint = if (isLiked) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(iconSize),
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(
                topStart = 4.dp,
                bottomStart = 4.dp,
                topEnd = 20.dp,
                bottomEnd = 20.dp
            ),
            color = if (showCopiedIndicator) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
            border = if (!showCopiedIndicator) BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant) else null,
            modifier = Modifier.size(width = btnSize, height = groupHeight),
        ) {
            IconButton(
                onClick = {
                    onShareClick()
                    showCopiedIndicator = true
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                Icon(
                    if (showCopiedIndicator) Icons.Default.Check else Icons.Outlined.Share,
                    contentDescription = "Share",
                    tint = if (showCopiedIndicator) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(iconSize),
                )
            }
        }
    }
}
