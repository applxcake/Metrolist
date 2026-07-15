@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import com.metrolist.shared.ui.icons.LyricsIcon
import com.metrolist.shared.ui.icons.MetrolistIcons
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
    PlayerControlStrip(
        actions = listOfNotNull(
            onShuffleClick?.let { PlayerControlAction(MetrolistIcons.Outlined.Shuffle, "Shuffle", it, isShuffled) },
            onRepeatClick?.let {
                PlayerControlAction(
                    if (repeatMode == RepeatMode.ONE) MetrolistIcons.Outlined.RepeatOne else MetrolistIcons.Outlined.Repeat,
                    "Repeat",
                    it,
                    repeatMode != RepeatMode.OFF,
                )
            },
            PlayerControlAction(MetrolistIcons.AutoMirrored.Filled.QueueMusic, "Queue", onQueueClick, isQueueActive),
            PlayerControlAction(LyricsIcon, "Lyrics", onLyricsClick, isLyricsActive),
        ),
        modifier = modifier,
        compact = compact,
    )
}
