package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.outlined.Lyrics
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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

    Row(
        modifier = modifier.height(btnSize),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconButton(onClick = onShuffleClick ?: {}, modifier = Modifier.size(btnSize)) {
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
        IconButton(onClick = onRepeatClick ?: {}, modifier = Modifier.size(btnSize)) {
            Icon(
                repeatIcon,
                contentDescription = "Repeat",
                tint = if (repeatMode != RepeatMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(iconSize),
            )
        }

        IconButton(onClick = onQueueClick, modifier = Modifier.size(btnSize)) {
            Icon(
                Icons.AutoMirrored.Outlined.QueueMusic,
                contentDescription = "Queue",
                tint = if (isQueueActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(iconSize),
            )
        }

        IconButton(onClick = onLyricsClick, modifier = Modifier.size(btnSize)) {
            Icon(
                Icons.Outlined.Lyrics,
                contentDescription = "Lyrics",
                tint = if (isLyricsActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
