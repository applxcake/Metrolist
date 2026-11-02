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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.artist_play_all
import com.metrolist.shared.generated.resources.radio
import com.metrolist.shared.generated.resources.shuffle
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.jetbrains.compose.resources.stringResource

@Composable
fun MediaPlaybackButtons(
    showShuffleLabel: Boolean,
    onPlayAllClick: () -> Unit,
    onShuffleClick: () -> Unit,
    onMixClick: (() -> Unit)? = null,
    playLabel: String = stringResource(Res.string.artist_play_all),
    shuffleLabel: String = stringResource(Res.string.shuffle),
    buttonHeight: Dp = 40.dp,
) {
    val labels = listOfNotNull(playLabel, shuffleLabel, onMixClick?.let { stringResource(Res.string.radio) })
    val icons = listOf(MetrolistIcons.AutoMirrored.Filled.PlaylistPlay, MetrolistIcons.Default.Shuffle, MetrolistIcons.Default.Radio)
    val callbacks = listOfNotNull(onPlayAllClick, onShuffleClick, onMixClick)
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
                        when (index) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            labels.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        }.withStaticCorners()
                    Button(
                        onClick = callbacks[index],
                        interactionSource = interactionSource,
                        modifier =
                            Modifier
                                .animateWidth(
                                    interactionSource,
                                    12.dp,
                                ).height(buttonHeight)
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
