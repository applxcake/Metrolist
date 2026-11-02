package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_a_song
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun MediaPlaybackButtons(
    onPlayAllClick: () -> Unit,
    onShuffleClick: () -> Unit,
    playLabel: String,
    shuffleLabel: String,
    modifier: Modifier = Modifier,
    showPlayback: Boolean = true,
    onAddSong: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (onAddSong != null) {
            SmallFloatingActionButton(onClick = onAddSong) {
                Icon(MetrolistIcons.Default.Add, stringResource(Res.string.add_a_song))
            }
        }
        if (showPlayback) {
            SmallFloatingActionButton(onClick = onPlayAllClick) {
                Icon(MetrolistIcons.AutoMirrored.Filled.PlaylistPlay, playLabel)
            }
            ExtendedFloatingActionButton(
                onClick = onShuffleClick,
                icon = { Icon(MetrolistIcons.Default.Shuffle, null) },
                text = { Text(shuffleLabel) },
            )
        }
    }
}
