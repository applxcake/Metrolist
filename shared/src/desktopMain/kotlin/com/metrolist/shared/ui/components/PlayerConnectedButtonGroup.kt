@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import com.metrolist.shared.ui.icons.MetrolistIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import com.metrolist.shared.ui.icons.LyricsIcon
import com.metrolist.shared.ui.icons.PictureInPictureIcon
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButtonShapes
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

@OptIn(ExperimentalComposeUiApi::class)
@Composable
actual fun PlayerConnectedButtonGroup(
    onQueueClick: () -> Unit,
    onVolumeClick: () -> Unit,
    onLyricsClick: () -> Unit,
    isLyricsActive: Boolean,
    isQueueActive: Boolean,
    modifier: Modifier,
    compact: Boolean,
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    onMiniplayerClick: (() -> Unit)?,
    showMiniplayer: Boolean,
    onFullscreenClick: (() -> Unit)?,
    isFullscreen: Boolean,
    onShuffleClick: (() -> Unit)?,
    isShuffled: Boolean,
    onRepeatClick: (() -> Unit)?,
    repeatMode: RepeatMode,
) {
    val btnSize = if (compact) 36.dp else 42.dp
    val iconSize = if (compact) 20.dp else 24.dp
    val groupHeight = if (compact) 36.dp else 40.dp
    val startShape = RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 4.dp, bottomEnd = 4.dp)
    val middleShape = RoundedCornerShape(4.dp)
    val endShape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 20.dp, bottomEnd = 20.dp)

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
            shape = startShape,
        )

        PlayerConnectedToggleButton(
            checked = isQueueActive,
            onClick = onQueueClick,
            icon = MetrolistIcons.AutoMirrored.Filled.QueueMusic,
            contentDescription = "Queue",
            btnSize = btnSize,
            groupHeight = groupHeight,
            iconSize = iconSize,
            shape = middleShape,
        )

        PlayerConnectedToggleButton(
            checked = isLyricsActive,
            onClick = onLyricsClick,
            icon = LyricsIcon,
            contentDescription = "Lyrics",
            btnSize = btnSize,
            groupHeight = groupHeight,
            iconSize = iconSize,
            shape = middleShape,
        )

        if (onMiniplayerClick != null) {
            PlayerConnectedToggleButton(
                checked = showMiniplayer,
                onClick = onMiniplayerClick,
                icon = PictureInPictureIcon,
                contentDescription = if (showMiniplayer) "Close Miniplayer" else "Open Miniplayer",
                btnSize = btnSize,
                groupHeight = groupHeight,
                iconSize = iconSize,
                shape = middleShape,
            )
        }

        if (onShuffleClick != null) {
            PlayerConnectedToggleButton(
                checked = isShuffled,
                onClick = onShuffleClick,
                icon = MetrolistIcons.Outlined.Shuffle,
                contentDescription = "Shuffle",
                btnSize = btnSize,
                groupHeight = groupHeight,
                iconSize = iconSize,
                shape = middleShape,
            )
        }

        if (onRepeatClick != null) {
            val repeatIcon: ImageVector = when (repeatMode) {
                RepeatMode.ONE -> MetrolistIcons.Outlined.RepeatOne
                else -> MetrolistIcons.Outlined.Repeat
            }
            PlayerConnectedToggleButton(
                checked = repeatMode != RepeatMode.OFF,
                onClick = onRepeatClick,
                icon = repeatIcon,
                contentDescription = "Repeat",
                btnSize = btnSize,
                groupHeight = groupHeight,
                iconSize = iconSize,
                shape = if (onFullscreenClick == null) endShape else middleShape,
            )
        }

        if (onFullscreenClick != null) {
            PlayerConnectedToggleButton(
                checked = isFullscreen,
                onClick = onFullscreenClick,
                icon = if (isFullscreen) MetrolistIcons.Outlined.FullscreenExit else MetrolistIcons.Outlined.Fullscreen,
                contentDescription = if (isFullscreen) "Exit fullscreen" else "Fullscreen",
                btnSize = btnSize,
                groupHeight = groupHeight,
                iconSize = iconSize,
                shape = endShape,
            )
        }
    }
}

@Composable
private fun PlayerConnectedToggleButton(
    checked: Boolean,
    onClick: () -> Unit,
    icon: ImageVector,
    contentDescription: String,
    btnSize: Dp,
    groupHeight: Dp,
    iconSize: Dp,
    shape: RoundedCornerShape,
) {
    FilledTonalIconToggleButton(
        checked = checked,
        onCheckedChange = { onClick() },
        shapes = expressiveConnectedToggleShapes(shape),
        modifier = Modifier.size(width = btnSize, height = groupHeight),
    ) {
        Icon(
            icon,
            contentDescription = contentDescription,
            modifier = Modifier.size(iconSize),
        )
    }
}

private fun expressiveConnectedToggleShapes(shape: RoundedCornerShape) =
    IconToggleButtonShapes(
        shape = shape,
        pressedShape = RoundedCornerShape(12.dp),
        checkedShape = shape,
    )

@OptIn(ExperimentalComposeUiApi::class)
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
    var previousVolume by remember { mutableStateOf(0.5f) }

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
        FilledTonalIconToggleButton(
            checked = volume > 0f,
            onCheckedChange = {
                if (volume > 0f) {
                    previousVolume = volume
                    onVolumeChange(0f)
                } else {
                    onVolumeChange(previousVolume)
                }
            },
            shapes = expressiveConnectedToggleShapes(shape),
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
            val icon = when {
                volume > 0.66f -> MetrolistIcons.AutoMirrored.Filled.VolumeUp
                volume > 0.33f -> MetrolistIcons.AutoMirrored.Filled.VolumeDown
                volume > 0f -> MetrolistIcons.AutoMirrored.Filled.VolumeMute
                else -> MetrolistIcons.AutoMirrored.Filled.VolumeOff
            }
            Icon(
                icon,
                contentDescription = "Volume",
                modifier = Modifier.size(iconSize),
            )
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

@OptIn(ExperimentalComposeUiApi::class)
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
                .clip(RoundedCornerShape(bottomStart = trackWidth / 2, bottomEnd = trackWidth / 2))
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
