@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import com.metrolist.shared.ui.icons.LyricsIcon
import com.metrolist.shared.ui.icons.MetrolistIcons
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButtonShapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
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
    val iconSize = if (compact) 20.dp else 24.dp
    val btnSize = if (compact) 32.dp else 40.dp
    val toggleShapes = expressivePlayerToggleShapes(compact)

    Row(
        modifier = modifier.height(btnSize),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        FilledTonalIconToggleButton(
            checked = isShuffled,
            onCheckedChange = { onShuffleClick?.invoke() },
            enabled = onShuffleClick != null,
            shapes = toggleShapes,
            modifier = Modifier.size(btnSize),
        ) {
            Icon(
                MetrolistIcons.Outlined.Shuffle,
                contentDescription = "Shuffle",
                modifier = Modifier.size(iconSize),
            )
        }

        val repeatIcon: ImageVector = when (repeatMode) {
            RepeatMode.ONE -> MetrolistIcons.Outlined.RepeatOne
            else -> MetrolistIcons.Outlined.Repeat
        }
        FilledTonalIconToggleButton(
            checked = repeatMode != RepeatMode.OFF,
            onCheckedChange = { onRepeatClick?.invoke() },
            enabled = onRepeatClick != null,
            shapes = toggleShapes,
            modifier = Modifier.size(btnSize),
        ) {
            Icon(
                repeatIcon,
                contentDescription = "Repeat",
                modifier = Modifier.size(iconSize),
            )
        }

        FilledTonalIconToggleButton(
            checked = isQueueActive,
            onCheckedChange = { onQueueClick() },
            shapes = toggleShapes,
            modifier = Modifier.size(btnSize),
        ) {
            Icon(
                MetrolistIcons.AutoMirrored.Filled.QueueMusic,
                contentDescription = "Queue",
                modifier = Modifier.size(iconSize),
            )
        }

        FilledTonalIconToggleButton(
            checked = isLyricsActive,
            onCheckedChange = { onLyricsClick() },
            shapes = toggleShapes,
            modifier = Modifier.size(btnSize),
        ) {
            Icon(
                LyricsIcon,
                contentDescription = "Lyrics",
                modifier = Modifier.size(iconSize),
            )
        }
    }
}

private fun expressivePlayerToggleShapes(compact: Boolean) =
    IconToggleButtonShapes(
        shape = RoundedCornerShape(if (compact) 14.dp else 20.dp),
        pressedShape = RoundedCornerShape(if (compact) 10.dp else 14.dp),
        checkedShape = RoundedCornerShape(if (compact) 18.dp else 24.dp),
    )
