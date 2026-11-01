@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalComposeUiApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ButtonGroupScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.VerticalSlider
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cast
import com.metrolist.shared.generated.resources.close_miniplayer
import com.metrolist.shared.generated.resources.device_connect_title
import com.metrolist.shared.generated.resources.exit_fullscreen
import com.metrolist.shared.generated.resources.fullscreen
import com.metrolist.shared.generated.resources.lyrics
import com.metrolist.shared.generated.resources.more_options
import com.metrolist.shared.generated.resources.open_miniplayer
import com.metrolist.shared.generated.resources.queue
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.generated.resources.sleep_timer
import com.metrolist.shared.generated.resources.subtitles
import com.metrolist.shared.generated.resources.video_viewer
import com.metrolist.shared.generated.resources.volume
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import kotlinx.coroutines.delay
import org.jetbrains.compose.resources.stringResource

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
    touchTarget: Dp,
    sectioned: Boolean,
) {
    val height = if (compact) 36.dp else touchTarget
    val iconSize = if (compact) 20.dp else 24.dp

    val queueAction =
        PlayerControlAction(
            MetrolistIcons.AutoMirrored.Filled.QueueMusic,
            stringResource(Res.string.queue),
            onQueueClick,
            isQueueActive,
        )
    val lyricsAction =
        onLyricsClick?.let {
            PlayerControlAction(
                MetrolistIcons.Default.Lyrics,
                stringResource(Res.string.lyrics),
                it,
                isLyricsActive,
            )
        }
    val miniplayerAction =
        onMiniplayerClick?.let {
            PlayerControlAction(
                MetrolistIcons.Filled.PictureInPicture,
                stringResource(if (showMiniplayer) Res.string.close_miniplayer else Res.string.open_miniplayer),
                it,
                showMiniplayer,
            )
        }
    val fullscreenAction =
        onFullscreenClick?.let {
            PlayerControlAction(
                if (isFullscreen) MetrolistIcons.Outlined.FullscreenExit else MetrolistIcons.Outlined.Fullscreen,
                stringResource(if (isFullscreen) Res.string.exit_fullscreen else Res.string.fullscreen),
                it,
                isFullscreen,
            )
        }
    val shuffleAction =
        onShuffleClick?.let {
            PlayerControlAction(
                MetrolistIcons.Outlined.Shuffle,
                stringResource(Res.string.shuffle),
                it,
                isShuffled,
            )
        }
    val repeatAction =
        onRepeatClick?.let {
            PlayerControlAction(
                if (repeatMode ==
                    RepeatMode.ONE
                ) {
                    MetrolistIcons.Outlined.RepeatOne
                } else {
                    MetrolistIcons.Outlined.Repeat
                },
                repeatContentDescription(repeatMode),
                it,
                repeatMode != RepeatMode.OFF,
            )
        }
    val sleepTimerAction =
        onSleepTimerClick?.let {
            PlayerControlAction(
                MetrolistIcons.Outlined.Bedtime,
                sleepTimerContentDescription ?: stringResource(Res.string.sleep_timer),
                it,
                isSleepTimerActive,
                text = sleepTimerDisplay,
            )
        }
    val deviceConnectAction =
        onDeviceConnectClick?.let {
            PlayerControlAction(
                MetrolistIcons.Outlined.Devices,
                stringResource(Res.string.device_connect_title),
                it,
                isDeviceConnectActive,
            )
        }
    val castAction =
        onCastClick
            ?.takeIf {
                Settings.shared.isPlayerCastButtonVisible
            }?.let { PlayerControlAction(MetrolistIcons.Outlined.Cast, stringResource(Res.string.cast), it, isCasting) }
    val videoAction =
        onVideoClick?.takeIf { Settings.shared.showPlayerVideoButton }?.let {
            PlayerControlAction(
                MetrolistIcons.Filled.Movie,
                stringResource(Res.string.video_viewer),
                it,
                isVideoActive,
            )
        }
    val subtitleAction =
        onSubtitleClick?.let {
            PlayerControlAction(MetrolistIcons.Default.ClosedCaption, stringResource(Res.string.subtitles), it, isSubtitleActive)
        }

    val primaryActions =
        if (sectioned) {
            listOfNotNull(shuffleAction, repeatAction, queueAction, lyricsAction)
        } else {
            listOfNotNull(queueAction, lyricsAction, miniplayerAction, fullscreenAction)
        }

    val overflowActions =
        if (sectioned) {
            listOfNotNull(
                sleepTimerAction,
                deviceConnectAction,
                castAction,
                videoAction,
                subtitleAction,
                miniplayerAction,
                fullscreenAction,
            )
        } else {
            listOfNotNull(
                shuffleAction,
                repeatAction,
                sleepTimerAction,
                deviceConnectAction,
                castAction,
                videoAction,
                subtitleAction,
            )
        }
    val volumeLabel = stringResource(Res.string.volume)
    val volumeHover = remember { MutableInteractionSource() }
    val popupHover = remember { MutableInteractionSource() }
    val sliderInteraction = remember { MutableInteractionSource() }
    val hovered by volumeHover.collectIsHoveredAsState()
    val popupHovered by popupHover.collectIsHoveredAsState()
    val dragging by sliderInteraction.collectIsDraggedAsState()
    var keyboardVolume by remember { mutableStateOf(false) }
    var showVolume by remember { mutableStateOf(false) }
    var previousVolume by remember { mutableStateOf(0.5f) }
    LaunchedEffect(hovered, popupHovered, dragging) {
        // Resting hover avoids opening a desktop popup while its anchor is moving.
        delay(if (hovered || popupHovered || dragging) 200 else 300)
        showVolume = hovered || popupHovered || dragging
    }
    val volumeAction =
        PlayerControlAction(
            when {
                volume > 0.66f -> MetrolistIcons.AutoMirrored.Filled.VolumeUp
                volume > 0f -> MetrolistIcons.AutoMirrored.Filled.VolumeDown
                else -> MetrolistIcons.AutoMirrored.Filled.VolumeOff
            },
            volumeLabel,
            {
                if (volume > 0f) {
                    previousVolume = volume
                    onVolumeChange(0f)
                } else {
                    onVolumeChange(previousVolume)
                }
            },
            false,
        )
    val sliderState = rememberSliderState(value = volume)
    sliderState.value = volume

    var showOverflowMenu by remember { mutableStateOf(false) }
    val menuContainerColor by animateColorAsState(
        targetValue =
            if (showOverflowMenu) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.secondaryContainer
            },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )
    val menuIconColor by animateColorAsState(
        targetValue =
            if (showOverflowMenu) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSecondaryContainer
            },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
    )

    val volumeButton: @Composable (Int, Int) -> Unit = { index, lastIndex ->
        val shapes =
            when (index) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }.withStaticCorners()
        Box {
            ToggleButton(
                checked = false,
                onCheckedChange = { volumeAction.onClick() },
                enabled = volumeAction.enabled,
                shapes = shapes,
                colors = FilledTonalToggleButtonDefaults.colors(),
                contentPadding = PaddingValues(0.dp),
                modifier =
                    Modifier
                        .height(height)
                        .width(height + 8.dp)
                        .onPreviewKeyEvent { event ->
                            if (event.key in
                                listOf(Key.DirectionUp, Key.DirectionDown, Key.Enter, Key.Spacebar)
                            ) {
                                if (event.type == KeyEventType.KeyDown) keyboardVolume = true
                                true
                            } else {
                                false
                            }
                        }.hoverable(
                            volumeHover,
                        ).onPointerEvent(PointerEventType.Scroll) { event ->
                            val delta =
                                event.changes
                                    .firstOrNull()
                                    ?.scrollDelta
                                    ?.y ?: 0f
                            onVolumeChange((volume - delta * 0.05f).coerceIn(0f, 1f))
                            event.changes.forEach { it.consume() }
                        },
            ) {
                Icon(
                    imageVector = volumeAction.icon,
                    contentDescription = volumeAction.contentDescription,
                    modifier = Modifier.size(iconSize),
                )
            }
            if (showVolume || keyboardVolume) {
                Popup(
                    popupPositionProvider = remember { VolumePopupPosition },
                    onDismissRequest = {
                        showVolume = false
                        keyboardVolume = false
                    },
                    properties = PopupProperties(focusable = keyboardVolume),
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.hoverable(popupHover),
                    ) {
                        VerticalSlider(
                            state = sliderState,
                            onValueChange = onVolumeChange,
                            topToBottom = false,
                            interactionSource = sliderInteraction,
                            modifier =
                                Modifier.padding(12.dp).height(200.dp).semantics {
                                    contentDescription = volumeLabel
                                },
                            track = { SliderDefaults.Track(sliderState = it, modifier = Modifier.width(32.dp)) },
                        )
                    }
                }
            }
        }
    }

    fun ButtonGroupScope.renderAction(
        index: Int,
        lastIndex: Int,
        action: PlayerControlAction,
    ) {
        customItem(
            buttonGroupContent = {
                ToggleButton(
                    checked = action.checked == true,
                    onCheckedChange = { action.onClick() },
                    enabled = action.enabled,
                    shapes =
                        when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        }.withStaticCorners(),
                    colors = FilledTonalToggleButtonDefaults.colors(),
                    contentPadding = PaddingValues(horizontal = if (action.text != null) 8.dp else 0.dp),
                    modifier =
                        Modifier
                            .height(height)
                            .then(
                                if (action.text != null) {
                                    Modifier.widthIn(min = height + 8.dp)
                                } else {
                                    Modifier.width(height + 8.dp)
                                },
                            ),
                ) {
                    if (action.text != null) {
                        Text(
                            action.text,
                            maxLines = 1,
                            modifier =
                                Modifier.semantics {
                                    contentDescription = action.contentDescription
                                },
                        )
                    } else {
                        Icon(action.icon, action.contentDescription, Modifier.size(iconSize))
                    }
                }
            },
            menuContent = { menu ->
                DropdownMenuItem(
                    text = { Text(action.contentDescription) },
                    leadingIcon = { Icon(action.icon, null) },
                    trailingIcon = {
                        when {
                            action.trailingText != null -> Text(action.trailingText)
                            action.checked == true -> Icon(MetrolistIcons.Default.Check, null)
                        }
                    },
                    onClick = {
                        action.onClick()
                        menu.dismiss()
                    },
                    enabled = action.enabled,
                )
            },
        )
    }

    val overflowMenuButton: @Composable () -> Unit = {
        Box {
            Surface(
                shape = CircleShape,
                color = menuContainerColor,
                modifier = Modifier.size(height),
            ) {
                IconButton(
                    onClick = { showOverflowMenu = !showOverflowMenu },
                    modifier = Modifier.fillMaxSize(),
                    shapes = IconButtonDefaults.shapes(),
                ) {
                    Icon(
                        imageVector = MetrolistIcons.Default.MoreVert,
                        contentDescription = stringResource(Res.string.more_options),
                        modifier = Modifier.size(iconSize),
                        tint = menuIconColor,
                    )
                }
            }
            DropdownMenu(
                expanded = showOverflowMenu,
                onDismissRequest = { showOverflowMenu = false },
            ) {
                overflowActions.forEach { action ->
                    DropdownMenuItem(
                        text = { Text(action.contentDescription) },
                        leadingIcon = { Icon(action.icon, null) },
                        trailingIcon = {
                            when {
                                action.trailingText != null -> Text(action.trailingText)
                                action.checked == true -> Icon(MetrolistIcons.Default.Check, null)
                            }
                        },
                        onClick = {
                            action.onClick()
                            showOverflowMenu = false
                        },
                        enabled = action.enabled,
                    )
                }
            }
        }
    }

    Row(
        modifier = modifier,
        horizontalArrangement = if (sectioned) Arrangement.Start else Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (sectioned) {
            if (primaryActions.isNotEmpty()) {
                ButtonGroup(
                    overflowIndicator = {},
                    expandedRatio = 1f,
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    modifier = Modifier.height(height),
                ) {
                    primaryActions.forEachIndexed { index, action ->
                        renderAction(index, primaryActions.lastIndex, action)
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            volumeButton(0, 0)
            if (overflowActions.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                overflowMenuButton()
            }
        } else {
            val connectedActions = primaryActions + volumeAction
            if (connectedActions.isNotEmpty()) {
                ButtonGroup(
                    overflowIndicator = {},
                    expandedRatio = 1f,
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    modifier = Modifier.height(height),
                ) {
                    connectedActions.forEachIndexed { index, action ->
                        if (action === volumeAction) {
                            customItem(
                                buttonGroupContent = {
                                    volumeButton(index, connectedActions.lastIndex)
                                },
                                menuContent = {},
                            )
                        } else {
                            renderAction(index, connectedActions.lastIndex, action)
                        }
                    }
                }
            }
            if (overflowActions.isNotEmpty()) {
                Spacer(Modifier.width(8.dp))
                overflowMenuButton()
            }
        }
    }
}

private object VolumePopupPosition : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset =
        IntOffset(
            (anchorBounds.left + (anchorBounds.width - popupContentSize.width) / 2).coerceIn(
                0,
                (windowSize.width - popupContentSize.width).coerceAtLeast(0),
            ),
            (anchorBounds.top - popupContentSize.height).coerceAtLeast(0),
        )
}
