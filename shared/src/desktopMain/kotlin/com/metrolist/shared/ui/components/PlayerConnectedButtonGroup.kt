@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalComposeUiApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalToggleButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cast
import com.metrolist.shared.generated.resources.close_miniplayer
import com.metrolist.shared.generated.resources.device_connect_title
import com.metrolist.shared.generated.resources.exit_fullscreen
import com.metrolist.shared.generated.resources.fullscreen
import com.metrolist.shared.generated.resources.lyrics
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
    val leftActions =
        listOfNotNull(
            PlayerControlAction(
                MetrolistIcons.AutoMirrored.Filled.QueueMusic,
                stringResource(Res.string.queue),
                onQueueClick,
                isQueueActive,
            ),
            onSleepTimerClick?.let {
                PlayerControlAction(
                    MetrolistIcons.Outlined.Bedtime,
                    sleepTimerContentDescription ?: stringResource(Res.string.sleep_timer),
                    it,
                    isSleepTimerActive,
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
            onLyricsClick?.let {
                PlayerControlAction(
                    MetrolistIcons.Default.Lyrics,
                    stringResource(Res.string.lyrics),
                    it,
                    isLyricsActive,
                )
            },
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
            },
        )
    val rightActions =
        listOfNotNull(
            onDeviceConnectClick?.let {
                PlayerControlAction(
                    MetrolistIcons.Outlined.Devices,
                    stringResource(Res.string.device_connect_title),
                    it,
                    isDeviceConnectActive,
                )
            },
            onCastClick
                ?.takeIf {
                    Settings.shared.isPlayerCastButtonVisible
                }?.let { PlayerControlAction(MetrolistIcons.Outlined.Cast, stringResource(Res.string.cast), it, isCasting) },
            onVideoClick?.takeIf { Settings.shared.showPlayerVideoButton }?.let {
                PlayerControlAction(
                    MetrolistIcons.Filled.Movie,
                    stringResource(Res.string.video_viewer),
                    it,
                    isVideoActive,
                )
            },
            onSubtitleClick?.let {
                PlayerControlAction(MetrolistIcons.Default.ClosedCaption, stringResource(Res.string.subtitles), it, isSubtitleActive)
            },
            onMiniplayerClick?.let {
                PlayerControlAction(
                    MetrolistIcons.Filled.PictureInPicture,
                    stringResource(if (showMiniplayer) Res.string.close_miniplayer else Res.string.open_miniplayer),
                    it,
                    showMiniplayer,
                )
            },
            onFullscreenClick?.let {
                PlayerControlAction(
                    if (isFullscreen) MetrolistIcons.Outlined.FullscreenExit else MetrolistIcons.Outlined.Fullscreen,
                    stringResource(if (isFullscreen) Res.string.exit_fullscreen else Res.string.fullscreen),
                    it,
                    isFullscreen,
                )
            },
        )
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            val groups =
                if (sectioned) {
                    listOf(leftActions, rightActions)
                } else {
                    listOf(leftActions + rightActions)
                }
            groups.forEachIndexed { groupIndex, actions ->
                if (groupIndex > 0) Spacer(Modifier.weight(1f))
                ButtonGroup(
                    overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) },
                    expandedRatio = 1f,
                    horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                    modifier = Modifier.height(height).then(if (sectioned) Modifier else Modifier.weight(1f, fill = false)),
                ) {
                    actions.forEachIndexed { index, action ->
                        customItem(
                            buttonGroupContent = {
                                Box {
                                    ToggleButton(
                                        checked = action.checked == true,
                                        onCheckedChange = { action.onClick() },
                                        enabled = action.enabled,
                                        shapes =
                                            when (index) {
                                                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                                actions.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                            }.withStaticCorners(),
                                        colors = FilledTonalToggleButtonDefaults.colors(),
                                        contentPadding = PaddingValues(horizontal = if (action.text != null) 8.dp else 0.dp),
                                        modifier =
                                            Modifier
                                                .height(height)
                                                .then(
                                                    if (action.text !=
                                                        null
                                                    ) {
                                                        Modifier.widthIn(min = height + 8.dp)
                                                    } else {
                                                        Modifier.width(height + 8.dp)
                                                    },
                                                ),
                                    ) {
                                        if (action.text !=
                                            null
                                        ) {
                                            Text(
                                                action.text,
                                                maxLines = 1,
                                                modifier =
                                                    Modifier.semantics {
                                                        contentDescription =
                                                            action.contentDescription
                                                    },
                                            )
                                        } else {
                                            Icon(action.icon, action.contentDescription, Modifier.size(iconSize))
                                        }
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
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        PlayerVolumeControl(volume, onVolumeChange, height, iconSize)
    }
}

@Composable
private fun PlayerVolumeControl(
    volume: Float,
    onVolumeChange: (Float) -> Unit,
    buttonHeight: Dp,
    iconSize: Dp,
) {
    val volumeLabel = stringResource(Res.string.volume)
    val sliderState = rememberSliderState(value = volume)
    sliderState.value = volume
    Row(
        modifier =
            Modifier.width(128.dp).onPointerEvent(PointerEventType.Scroll) { event ->
                val delta =
                    event.changes
                        .firstOrNull()
                        ?.scrollDelta
                        ?.y ?: 0f
                onVolumeChange((volume - delta * 0.05f).coerceIn(0f, 1f))
                event.changes.forEach { it.consume() }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = {
                if (volume > 0f) {
                    Settings.shared.previousVolume = volume
                    onVolumeChange(0f)
                } else {
                    onVolumeChange(Settings.shared.previousVolume)
                }
            },
            modifier = Modifier.size(buttonHeight),
        ) {
            Icon(
                when {
                    volume > 0.66f -> MetrolistIcons.AutoMirrored.Filled.VolumeUp
                    volume > 0f -> MetrolistIcons.AutoMirrored.Filled.VolumeDown
                    else -> MetrolistIcons.AutoMirrored.Filled.VolumeOff
                },
                volumeLabel,
                Modifier.size(iconSize),
            )
        }
        Slider(
            state = sliderState,
            onValueChange = onVolumeChange,
            modifier = Modifier.weight(1f).semantics { contentDescription = volumeLabel },
            track = {
                // This overload shrinks end corners instead of dropping short track segments.
                SliderDefaults.Track(sliderState = it, trackCornerSize = Dp.Unspecified)
            },
        )
    }
}
