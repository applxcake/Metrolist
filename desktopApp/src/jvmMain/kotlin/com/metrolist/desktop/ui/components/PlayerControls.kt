@file:OptIn(ExperimentalComposeUiApi::class)

package com.metrolist.desktop.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeMute
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.PictureInPicture
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Shuffle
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.RepeatMode
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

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
        VolumeButtonWithSlider(
            volume = volume,
            onVolumeChange = onVolumeChange,
            btnSize = btnSize,
            iconSize = iconSize,
            groupHeight = groupHeight,
            shape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 4.dp, bottomEnd = 4.dp),
        )

        Surface(
            shape = RoundedCornerShape(4.dp),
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

        if (onMiniplayerClick != null) {
            Surface(
                shape = RoundedCornerShape(4.dp),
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
    shape: RoundedCornerShape = RoundedCornerShape(4.dp),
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
            shape = shape,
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
