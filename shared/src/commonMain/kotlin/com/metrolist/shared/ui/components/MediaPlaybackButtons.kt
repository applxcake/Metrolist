@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MediumExtendedFloatingActionButton
import androidx.compose.material3.SmallExtendedFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_a_song
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

private const val FAB_SCALE = 0.8f
private val FabToggleDistance = 48.dp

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
    hidden: Boolean = false,
) {
    var expanded by remember { mutableStateOf(true) }
    val threshold = with(LocalDensity.current) { FabToggleDistance.toPx() }
    // Toggle only after a sustained scroll in one direction so small back-and-forth scrolls don't flip the FABs.
    LaunchedEffect(listState, threshold) {
        var previous = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
        var travelled = 0f
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }.collect { current ->
            val delta =
                if (current.first == previous.first) {
                    (current.second - previous.second).toFloat()
                } else {
                    (current.first - previous.first) * threshold
                }
            previous = current
            if (delta != 0f && (delta > 0f) != (travelled > 0f)) travelled = 0f
            travelled += delta
            when {
                !listState.canScrollBackward -> expanded = true
                travelled > threshold -> expanded = false
                travelled < -threshold -> expanded = true
            }
        }
    }
    // Slide away near the end of the list instead of reserving bottom padding for the FABs.
    val nearEnd by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            listState.canScrollBackward && (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 2
        }
    }
    AnimatedVisibility(
        visible = !nearEnd && !hidden,
        modifier = modifier,
        enter = slideInHorizontally { it * 2 } + fadeIn(),
        exit = slideOutHorizontally { it * 2 } + fadeOut(),
    ) {
        MediaPlaybackFabs(expanded, onPlayAllClick, onShuffleClick, playLabel, shuffleLabel, showPlayback, onAddSong)
    }
}

@Composable
private fun MediaPlaybackFabs(
    expanded: Boolean,
    onPlayAllClick: () -> Unit,
    onShuffleClick: () -> Unit,
    playLabel: String,
    shuffleLabel: String,
    showPlayback: Boolean,
    onAddSong: (() -> Unit)?,
) {
    Column(
        modifier =
            Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                val width = (placeable.width * FAB_SCALE).roundToInt()
                val height = (placeable.height * FAB_SCALE).roundToInt()
                layout(width, height) {
                    placeable.placeWithLayer(width - placeable.width, height - placeable.height) {
                        scaleX = FAB_SCALE
                        scaleY = FAB_SCALE
                        transformOrigin = TransformOrigin(1f, 1f)
                    }
                }
            },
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
