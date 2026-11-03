@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.add_to_favorites
import com.metrolist.shared.generated.resources.remove_from_favorites
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun PlaylistHeaderActions(
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    playLabel: String,
    shuffleLabel: String,
    showPlayback: Boolean,
    isFavorite: Boolean,
    onFavorite: (() -> Unit)?,
    buttonHeight: Dp,
) {
    Layout(
        content = {
            if (onFavorite != null) {
                ToggleButton(
                    checked = isFavorite,
                    onCheckedChange = { onFavorite() },
                    modifier = Modifier.height(buttonHeight).width(48.dp),
                    shapes = ToggleButtonDefaults.shapesFor(buttonHeight).withStaticCorners(),
                    contentPadding = PaddingValues(0.dp),
                ) {
                    Icon(
                        if (isFavorite) MetrolistIcons.Filled.Favorite else MetrolistIcons.Default.FavoriteBorder,
                        stringResource(if (isFavorite) Res.string.remove_from_favorites else Res.string.add_to_favorites),
                        Modifier.size(20.dp),
                    )
                }
            } else {
                Spacer(Modifier)
            }
            if (showPlayback) {
                HeaderPlaybackButtons(false, onPlayAll, onShuffle, playLabel, shuffleLabel, buttonHeight)
                HeaderPlaybackButtons(true, onPlayAll, onShuffle, playLabel, shuffleLabel, buttonHeight)
            }
        },
    ) { measurables, constraints ->
        val buttonConstraints = Constraints(maxHeight = constraints.maxHeight)
        val trailing = measurables[0].measure(buttonConstraints)
        val gap = if (trailing.width > 0) 8.dp.roundToPx() else 0
        val availableWidth = (constraints.maxWidth - trailing.width - gap).coerceAtLeast(0)
        val playback =
            if (showPlayback) {
                val expanded = measurables[2].measure(buttonConstraints)
                val compact = measurables[1].measure(buttonConstraints.copy(maxWidth = availableWidth))
                if (expanded.width <= availableWidth) expanded else compact
            } else {
                null
            }
        val height = constraints.constrainHeight(maxOf(trailing.height, playback?.height ?: 0))
        layout(constraints.maxWidth, height) {
            playback?.placeRelative(0, (height - playback.height) / 2)
            trailing.placeRelative(constraints.maxWidth - trailing.width, (height - trailing.height) / 2)
        }
    }
}

@Composable
private fun HeaderPlaybackButtons(
    showShuffleLabel: Boolean,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    playLabel: String,
    shuffleLabel: String,
    buttonHeight: Dp,
) {
    val labels = listOf(playLabel, shuffleLabel)
    val icons = listOf(MetrolistIcons.AutoMirrored.Filled.PlaylistPlay, MetrolistIcons.Default.Shuffle)
    val callbacks = listOf(onPlayAll, onShuffle)
    ButtonGroup(
        overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) },
        expandedRatio = 1f,
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        labels.forEachIndexed { index, label ->
            customItem(
                buttonGroupContent = {
                    val interactionSource = remember { MutableInteractionSource() }
                    val showLabel = index == 1 && showShuffleLabel
                    val shapes =
                        if (index == 0) {
                            ButtonGroupDefaults.connectedLeadingButtonShapes()
                        } else {
                            ButtonGroupDefaults.connectedTrailingButtonShapes()
                        }.withStaticCorners()
                    Button(
                        onClick = callbacks[index],
                        interactionSource = interactionSource,
                        modifier =
                            Modifier
                                .animateWidth(interactionSource, 12.dp)
                                .height(buttonHeight)
                                .then(if (showLabel) Modifier else Modifier.width(48.dp)),
                        shapes = ButtonDefaults.shapes(shape = shapes.shape, pressedShape = shapes.pressedShape),
                        contentPadding = PaddingValues(horizontal = if (showLabel) 12.dp else 0.dp),
                    ) {
                        Icon(icons[index], if (showLabel) null else label, Modifier.size(20.dp))
                        if (showLabel) {
                            Spacer(Modifier.width(8.dp))
                            Text(label, maxLines = 1, softWrap = false)
                        }
                    }
                },
                menuContent = {
                    DropdownMenuItem(text = { Text(label) }, onClick = callbacks[index])
                },
            )
        }
    }
}
