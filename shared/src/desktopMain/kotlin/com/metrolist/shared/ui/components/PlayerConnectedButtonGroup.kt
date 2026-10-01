@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.active
import com.metrolist.shared.generated.resources.cast
import com.metrolist.shared.generated.resources.close_miniplayer
import com.metrolist.shared.generated.resources.device_connect_title
import com.metrolist.shared.generated.resources.exit_fullscreen
import com.metrolist.shared.generated.resources.fullscreen
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.menu_repeat
import com.metrolist.shared.generated.resources.menu_repeat_all
import com.metrolist.shared.generated.resources.menu_repeat_one
import com.metrolist.shared.generated.resources.open_miniplayer
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.sleep_timer
import com.metrolist.shared.generated.resources.subtitles
import com.metrolist.shared.generated.resources.video_viewer
import com.metrolist.shared.generated.resources.volume
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalComposeUiApi::class)
@Composable
actual fun PlayerConnectedButtonGroup(
    onQueueClick: () -> Unit,
    onLyricsClick: (() -> Unit)?,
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
    onSleepTimerClick: (() -> Unit)?,
    isSleepTimerActive: Boolean,
    sleepTimerDisplay: String?,
    sleepTimerContentDescription: String?,
    onVideoClick: (() -> Unit)?,
    isVideoActive: Boolean,
    onSubtitleClick: (() -> Unit)?,
    isSubtitleActive: Boolean,
    onCastClick: (() -> Unit)?,
    isCasting: Boolean,
    onDeviceConnectClick: (() -> Unit)?,
    isDeviceConnectActive: Boolean,
    @Suppress("UNUSED_PARAMETER") touchTarget: Dp,
) {
    val iconSize = if (compact) 20.dp else 24.dp
    val groupHeight = if (compact) 36.dp else 40.dp

    val volumeInteractionSource = remember { MutableInteractionSource() }
    val isHovered by volumeInteractionSource.collectIsHoveredAsState()
    val sliderInteractionSource = remember { MutableInteractionSource() }
    val isSliderHovered by sliderInteractionSource.collectIsHoveredAsState()

    var showSlider by remember { mutableStateOf(false) }
    var isInteracting by remember { mutableStateOf(false) }
    var previousVolume by remember { mutableStateOf(0.5f) }

    LaunchedEffect(isHovered, isSliderHovered) {
        if (isHovered || isSliderHovered) {
            // Require a resting hover: side panels opening or closing slide these controls under a still cursor,
            // and creating then disposing the popup within one frame crashes the desktop renderer.
            if (!showSlider) delay(200.milliseconds)
            showSlider = true
        } else {
            delay(150.milliseconds)
            showSlider = false
        }
    }

    LaunchedEffect(isInteracting) {
        if (isInteracting) {
            delay(2000.milliseconds)
            isInteracting = false
        }
    }

    val sliderHeight = 100.dp
    val sliderPadding = 8.dp
    val popupContentWidth = 48.dp
    val popupWidth = popupContentWidth + sliderPadding * 2
    val popupHeight = sliderHeight + sliderPadding * 2

    val volumeIcon =
        when {
            volume > 0.66f -> MetrolistIcons.AutoMirrored.Filled.VolumeUp
            volume > 0.33f -> MetrolistIcons.AutoMirrored.Filled.VolumeDown
            volume > 0f -> MetrolistIcons.AutoMirrored.Filled.VolumeMute
            else -> MetrolistIcons.AutoMirrored.Filled.VolumeOff
        }

    val actions =
        listOfNotNull(
            PlayerControlAction(
                MetrolistIcons.AutoMirrored.Filled.QueueMusic,
                stringResource(Res.string.queue),
                onQueueClick,
                isQueueActive,
            ),
            onLyricsClick?.let {
                PlayerControlAction(MetrolistIcons.Default.Lyrics, stringResource(Res.string.lyrics), it, isLyricsActive)
            },
            onCastClick?.let { PlayerControlAction(MetrolistIcons.Outlined.Cast, stringResource(Res.string.cast), it, isCasting) },
            onDeviceConnectClick?.let {
                PlayerControlAction(
                    if (isDeviceConnectActive) MetrolistIcons.Filled.Devices else MetrolistIcons.Outlined.Devices,
                    stringResource(Res.string.device_connect_title),
                    it,
                    isDeviceConnectActive,
                )
            },
            onVideoClick?.let {
                PlayerControlAction(MetrolistIcons.Filled.Movie, stringResource(Res.string.video_viewer), it, isVideoActive)
            },
            onSubtitleClick?.let {
                PlayerControlAction(MetrolistIcons.Default.ClosedCaption, stringResource(Res.string.subtitles), it, isSubtitleActive)
            },
            onSleepTimerClick?.let {
                PlayerControlAction(
                    icon = MetrolistIcons.Outlined.Bedtime,
                    contentDescription = sleepTimerContentDescription ?: stringResource(Res.string.sleep_timer),
                    onClick = it,
                    checked = isSleepTimerActive,
                    text = sleepTimerDisplay,
                )
            },
            onShuffleClick?.let {
                PlayerControlAction(
                    MetrolistIcons.Outlined.Shuffle,
                    stringResource(Res.string.shuffle),
                    it,
                    isShuffled,
                )
            },
            onRepeatClick?.let {
                PlayerControlAction(
                    icon = if (repeatMode == RepeatMode.ONE) MetrolistIcons.Outlined.RepeatOne else MetrolistIcons.Outlined.Repeat,
                    contentDescription = stringResource(Res.string.menu_repeat),
                    onClick = it,
                    checked = repeatMode != RepeatMode.OFF,
                    trailingText =
                        if (repeatMode == RepeatMode.ONE) {
                            stringResource(Res.string.menu_repeat_one)
                        } else if (repeatMode == RepeatMode.ALL) {
                            stringResource(Res.string.menu_repeat_all)
                        } else {
                            null
                        },
                )
            },
            onMiniplayerClick?.let {
                PlayerControlAction(
                    MetrolistIcons.Filled.PictureInPicture,
                    if (showMiniplayer) stringResource(Res.string.close_miniplayer) else stringResource(Res.string.open_miniplayer),
                    it,
                    showMiniplayer,
                )
            },
            onFullscreenClick?.let {
                PlayerControlAction(
                    if (isFullscreen) MetrolistIcons.Outlined.FullscreenExit else MetrolistIcons.Outlined.Fullscreen,
                    if (isFullscreen) stringResource(Res.string.exit_fullscreen) else stringResource(Res.string.fullscreen),
                    it,
                    isFullscreen,
                )
            },
        )

    ButtonGroup(
        overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
        expandedRatio = 1f,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        modifier =
            modifier
                .height(groupHeight)
                .animateContentSize(animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f)),
    ) {
        customItem(
            buttonGroupContent = {
                Box(Modifier.fillMaxSize()) {
                    ToggleButton(
                        checked = volume > 0f,
                        onCheckedChange = {
                            if (volume > 0f) {
                                previousVolume = volume
                                onVolumeChange(0f)
                            } else {
                                onVolumeChange(previousVolume)
                            }
                        },
                        shapes = ButtonGroupDefaults.connectedLeadingButtonShapes(),
                        contentPadding = PaddingValues(0.dp),
                        colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .hoverable(volumeInteractionSource)
                                .onPointerEvent(PointerEventType.Scroll) { event ->
                                    val delta =
                                        event.changes
                                            .firstOrNull()
                                            ?.scrollDelta
                                            ?.y ?: 0f
                                    if (delta != 0f) {
                                        isInteracting = true
                                        onVolumeChange((volume - delta * 0.05f).coerceIn(0f, 1f))
                                    }
                                },
                    ) {
                        Icon(
                            volumeIcon,
                            contentDescription = stringResource(Res.string.volume),
                            modifier = Modifier.size(iconSize),
                        )
                    }

                    if (showSlider) {
                        val positionProvider =
                            remember {
                                object : PopupPositionProvider {
                                    override fun calculatePosition(
                                        anchorBounds: androidx.compose.ui.unit.IntRect,
                                        windowSize: androidx.compose.ui.unit.IntSize,
                                        layoutDirection: androidx.compose.ui.unit.LayoutDirection,
                                        popupContentSize: androidx.compose.ui.unit.IntSize,
                                    ): IntOffset {
                                        val x = anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2
                                        val y = anchorBounds.top - popupContentSize.height - 8
                                        return IntOffset(x, y)
                                    }
                                }
                            }

                        Popup(
                            popupPositionProvider = positionProvider,
                            onDismissRequest = { showSlider = false },
                            properties = PopupProperties(focusable = false),
                        ) {
                            AnimatedVisibility(
                                visible = showSlider,
                                enter =
                                    fadeIn(animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f)) +
                                        scaleIn(initialScale = 0.8f, animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f)),
                                exit =
                                    fadeOut(animationSpec = spring(dampingRatio = 0.7f, stiffness = 600f)) +
                                        scaleOut(targetScale = 0.8f, animationSpec = spring(dampingRatio = 0.7f, stiffness = 600f)),
                            ) {
                                Box(
                                    modifier =
                                        Modifier
                                            .requiredSize(width = popupWidth, height = popupHeight)
                                            .shadow(8.dp, RoundedCornerShape(12.dp))
                                            .background(
                                                MaterialTheme.colorScheme.surfaceContainerHigh,
                                                RoundedCornerShape(12.dp),
                                            ).hoverable(sliderInteractionSource),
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
                }
            },
            menuContent = {
                val isVolumeOn = volume > 0f
                val activeColor = MaterialTheme.colorScheme.primary
                val defaultColor = MaterialTheme.colorScheme.onSurface
                DropdownMenuItem(
                    modifier =
                        Modifier
                            .widthIn(min = 180.dp)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    leadingIcon = {
                        Icon(
                            volumeIcon,
                            contentDescription = null,
                            tint = if (isVolumeOn) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    text = {
                        Text(
                            stringResource(Res.string.volume),
                            color = if (isVolumeOn) activeColor else defaultColor,
                            fontWeight =
                                if (isVolumeOn) {
                                    androidx.compose.ui.text.font.FontWeight.SemiBold
                                } else {
                                    androidx.compose.ui.text.font.FontWeight.Normal
                                },
                        )
                    },
                    trailingIcon =
                        if (isVolumeOn) {
                            {
                                Text(
                                    "${(volume * 100).roundToInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = activeColor,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                )
                            }
                        } else {
                            null
                        },
                    onClick = { if (volume > 0f) onVolumeChange(0f) else onVolumeChange(0.5f) },
                )
            },
        )

        actions.forEachIndexed { index, action ->
            customItem(
                buttonGroupContent = {
                    val shapes =
                        when (index) {
                            actions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        }
                    val iconInteractionSource = remember { MutableInteractionSource() }

                    ToggleButton(
                        checked = action.checked == true,
                        onCheckedChange = { action.onClick() },
                        enabled = action.enabled,
                        shapes = shapes,
                        interactionSource = iconInteractionSource,
                        contentPadding =
                            if (action.text != null) {
                                PaddingValues(horizontal = 8.dp)
                            } else {
                                PaddingValues(0.dp)
                            },
                        colors = ToggleButtonDefaults.tonalToggleButtonColors(),
                        modifier =
                            if (action.text != null) {
                                Modifier.widthIn(min = groupHeight + 2.dp)
                            } else {
                                Modifier.width(groupHeight + 2.dp)
                            },
                    ) {
                        if (action.text != null) {
                            Text(
                                text = action.text,
                                modifier = Modifier.semantics { contentDescription = action.contentDescription },
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                            )
                        } else {
                            Icon(
                                imageVector = action.icon,
                                contentDescription = action.contentDescription,
                                modifier = Modifier.size(iconSize),
                            )
                        }
                    }
                },
                menuContent = {
                    val isChecked = action.checked == true
                    val activeColor = MaterialTheme.colorScheme.primary
                    val defaultColor = MaterialTheme.colorScheme.onSurface
                    DropdownMenuItem(
                        modifier =
                            Modifier
                                .widthIn(min = 180.dp)
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(8.dp)),
                        leadingIcon = {
                            Icon(
                                action.icon,
                                contentDescription = null,
                                tint = if (isChecked) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        text = {
                            Text(
                                action.contentDescription,
                                color = if (isChecked) activeColor else defaultColor,
                                fontWeight =
                                    if (isChecked) {
                                        androidx.compose.ui.text.font.FontWeight.SemiBold
                                    } else {
                                        androidx.compose.ui.text.font.FontWeight.Normal
                                    },
                            )
                        },
                        trailingIcon =
                            if (isChecked || action.trailingText != null) {
                                @Composable {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        if (action.trailingText != null) {
                                            Text(
                                                action.trailingText,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = activeColor,
                                                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                                            )
                                        }
                                        if (isChecked) {
                                            Icon(
                                                MetrolistIcons.Default.Check,
                                                contentDescription = stringResource(Res.string.active),
                                                tint = activeColor,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            } else {
                                null
                            },
                        onClick = { action.onClick() },
                    )
                },
            )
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
    val thumbWidth = 28.dp
    val thumbHeight = 4.dp
    val sliderPadding = 2.dp

    Box(
        modifier = modifier,
    ) {
        Box(
            modifier =
                Modifier
                    .width(trackWidth)
                    .fillMaxHeight()
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(trackWidth / 2))
                    .background(accentColor.copy(alpha = 0.2f)),
        )

        Box(
            modifier =
                Modifier
                    .width(trackWidth)
                    .fillMaxHeight(value)
                    .align(Alignment.BottomCenter)
                    .clip(
                        RoundedCornerShape(
                            bottomStart = trackWidth / 2,
                            bottomEnd = trackWidth / 2,
                        ),
                    ).background(accentColor),
        )

        Box(
            modifier =
                Modifier
                    .width(thumbWidth)
                    .height(thumbHeight)
                    .align(Alignment.Center)
                    .offset(y = (sliderHeight / 2 - sliderPadding) * (1f - 2f * value))
                    .background(Color.White.copy(alpha = 0.8f), RoundedCornerShape(2.dp)),
        )

        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            change.consume()
                            onInteractionChange(true)
                            val newValue =
                                1f - (change.position.y / size.height).coerceIn(0f, 1f)
                            onVolumeChange(newValue.coerceIn(0f, 1f))
                        }
                    }.onPointerEvent(PointerEventType.Scroll) { event ->
                        val delta =
                            event.changes
                                .firstOrNull()
                                ?.scrollDelta
                                ?.y ?: 0f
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
