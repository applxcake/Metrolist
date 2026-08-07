@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.ui.icons.MetrolistIcons
// import com.metrolist.shared.ui.components.ContainedLoadingIndicator

@Composable
actual fun PlayerConnectedButtonGroup(
    onQueueClick: () -> Unit,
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
    onSleepTimerClick: (() -> Unit)?,
    isSleepTimerActive: Boolean,
    sleepTimerProgress: Float?,
    sleepTimerContentDescription: String?,
    onVideoClick: (() -> Unit)?,
    isVideoActive: Boolean,
    touchTarget: Dp,
) {
    val iconSize = if (compact) 20.dp else 24.dp
    val buttonHeight = touchTarget
    val buttonWidth = touchTarget + 2.dp

    val actions =
        listOfNotNull(
            PlayerControlAction(
                icon = MetrolistIcons.AutoMirrored.Rounded.QueueMusic,
                contentDescription = "Queue",
                onClick = onQueueClick,
                checked = isQueueActive,
            ),
            onSleepTimerClick?.let {
                PlayerControlAction(
                    icon = MetrolistIcons.Default.Bedtime,
                    contentDescription = sleepTimerContentDescription ?: "Sleep Timer",
                    onClick = it,
                    checked = isSleepTimerActive,
                    progress = sleepTimerProgress,
                )
            },
            onShuffleClick?.let {
                PlayerControlAction(
                    icon = MetrolistIcons.Default.Shuffle,
                    contentDescription = "Shuffle",
                    onClick = it,
                    checked = isShuffled,
                )
            },
            PlayerControlAction(
                icon = MetrolistIcons.Default.Lyrics,
                contentDescription = "Lyrics",
                onClick = onLyricsClick,
                checked = isLyricsActive,
            ),
            onRepeatClick?.let {
                PlayerControlAction(
                    icon = if (repeatMode == RepeatMode.ONE) MetrolistIcons.Default.RepeatOne else MetrolistIcons.Default.Repeat,
                    contentDescription = "Repeat",
                    onClick = it,
                    checked = repeatMode != RepeatMode.OFF,
                )
            },
        )

    if (actions.isEmpty()) return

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
                        modifier = Modifier.width(buttonWidth),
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
                    DropdownMenuItem(
                        leadingIcon = { Icon(action.icon, contentDescription = null) },
                        text = { Text(action.contentDescription) },
                        onClick = { action.onClick() },
                    )
                },
            )
        }
    }
}
