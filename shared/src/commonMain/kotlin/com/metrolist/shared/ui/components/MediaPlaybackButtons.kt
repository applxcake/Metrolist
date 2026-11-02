@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MediumExtendedFloatingActionButton
import androidx.compose.material3.SmallExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_a_song
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun MediaPlaybackButtons(
    listState: LazyListState,
    onPlayAllClick: () -> Unit,
    onShuffleClick: () -> Unit,
    playLabel: String,
    shuffleLabel: String,
    modifier: Modifier = Modifier,
    showPlayback: Boolean = true,
    onAddSong: (() -> Unit)? = null,
) {
    // Collapse to icons while scrolling down; expand again at the top or when scrolling back up.
    val expanded by remember(listState) { derivedStateOf { !listState.canScrollBackward || listState.lastScrolledBackward } }
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (onAddSong != null) {
            val label = stringResource(Res.string.add_a_song)
            SmallExtendedFloatingActionButton(
                text = { Text(label) },
                icon = { Icon(MetrolistIcons.Default.Add, label) },
                onClick = onAddSong,
                expanded = expanded,
            )
        }
        if (showPlayback) {
            SmallExtendedFloatingActionButton(
                text = { Text(playLabel) },
                icon = { Icon(MetrolistIcons.AutoMirrored.Filled.PlaylistPlay, playLabel) },
                onClick = onPlayAllClick,
                expanded = expanded,
            )
            MediumExtendedFloatingActionButton(
                text = { Text(shuffleLabel) },
                icon = { Icon(MetrolistIcons.Default.Shuffle, shuffleLabel) },
                onClick = onShuffleClick,
                expanded = expanded,
            )
        }
    }
}
