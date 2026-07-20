@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import com.metrolist.shared.ui.icons.LyricsIcon
import com.metrolist.shared.ui.icons.MetrolistIcons
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.RepeatMode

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
    val iconSize = if (compact) 20.dp else 22.dp

    val actions = listOfNotNull(
        onShuffleClick?.let {
            PlayerControlAction(MetrolistIcons.Outlined.Shuffle, "Shuffle", it, isShuffled)
        },
        onRepeatClick?.let {
            PlayerControlAction(
                if (repeatMode == RepeatMode.ONE) MetrolistIcons.Outlined.RepeatOne else MetrolistIcons.Outlined.Repeat,
                "Repeat", it, repeatMode != RepeatMode.OFF,
            )
        },
        PlayerControlAction(MetrolistIcons.AutoMirrored.Filled.QueueMusic, "Queue", onQueueClick, isQueueActive),
        PlayerControlAction(LyricsIcon, "Lyrics", onLyricsClick, isLyricsActive),
    )

    if (actions.isEmpty()) return

    ButtonGroup(
        overflowIndicator = { menuState -> ButtonGroupDefaults.OverflowIndicator(menuState) },
        expandedRatio = 1f,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        modifier = modifier,
    ) {
        actions.forEachIndexed { index, action ->
            customItem(
                buttonGroupContent = {
                    val shapes = when (index) {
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
                    ) {
                        Icon(
                            imageVector = action.icon,
                            contentDescription = action.contentDescription,
                            modifier = Modifier.size(iconSize),
                        )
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
