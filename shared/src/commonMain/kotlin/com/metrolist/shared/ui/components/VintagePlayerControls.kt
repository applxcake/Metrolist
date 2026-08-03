/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.ui.icons.MetrolistIcons

data class VintagePlayerControlsText(
    val shuffle: String,
    val previous: String,
    val play: String,
    val pause: String,
    val next: String,
    val repeat: String,
    val repeatOff: String,
    val repeatOne: String,
    val repeatAll: String,
)

/**
 * Vintage player controls inspired by Navidrome/Navic player UI.
 * Features a row of 5 icon buttons: Shuffle, Previous, Play/Pause (large), Next, Repeat
 */
@Composable
fun VintagePlayerControls(
    text: VintagePlayerControlsText,
    isPlaying: Boolean,
    isShuffled: Boolean,
    onShuffleClick: () -> Unit,
    onSkipPrevious: () -> Unit,
    onTogglePlay: () -> Unit,
    onSkipNext: () -> Unit,
    repeatMode: RepeatMode,
    onRepeatClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    sideButtonColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale = remember { Animatable(1f) }

    val cornerRadius by animateDpAsState(
        targetValue = if (isPlaying) 20.dp else 36.dp, // 36dp is half of 72dp size
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "playPauseShape",
    )

    LaunchedEffect(isPressed) {
        if (!isPressed) {
            if (scale.value != 1f) {
                scale.animateTo(
                    targetValue = 1.2f,
                    animationSpec = tween(durationMillis = 100, easing = FastOutSlowInEasing),
                )
                scale.animateTo(
                    targetValue = 1f,
                    animationSpec =
                        spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow,
                        ),
                )
            }
        } else {
            scale.animateTo(0.95f)
        }
    }

    val hapticType =
        if (!isPlaying) {
            HapticFeedbackType.ToggleOn
        } else {
            HapticFeedbackType.ToggleOff
        }

    val repeatIcon =
        when (repeatMode) {
            RepeatMode.ONE -> MetrolistIcons.Rounded.RepeatOne
            else -> MetrolistIcons.Rounded.Repeat
        }
    val repeatEnabled = repeatMode != RepeatMode.OFF

    Column(
        modifier =
            modifier
                .fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp)
                    .padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconToggleButton(
                checked = isShuffled,
                onCheckedChange = { onShuffleClick() },
                enabled = enabled,
            ) {
                Icon(
                    imageVector = MetrolistIcons.Rounded.Shuffle,
                    contentDescription = text.shuffle,
                    modifier = Modifier.size(24.dp),
                    tint = if (isShuffled) containerColor else sideButtonColor.copy(alpha = 0.6f),
                )
            }

            // Previous button
            IconButton(
                onClick = { onSkipPrevious() },
                enabled = enabled,
                colors =
                    IconButtonDefaults.iconButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Rounded.SkipPrevious,
                    contentDescription = text.previous,
                    modifier = Modifier.size(32.dp),
                )
            }

            // Play/Pause button (larger, centered)
            FilledIconButton(
                onClick = {
                    haptic.performHapticFeedback(hapticType)
                    onTogglePlay()
                },
                modifier =
                    Modifier
                        .size(72.dp)
                        .scale(scale.value),
                shape = RoundedCornerShape(cornerRadius),
                colors =
                    IconButtonDefaults.filledIconButtonColors(
                        containerColor = containerColor,
                        contentColor = contentColor,
                    ),
                enabled = enabled,
                interactionSource = interactionSource,
            ) {
                Icon(
                    imageVector = if (isPlaying) MetrolistIcons.Rounded.Pause else MetrolistIcons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) text.pause else text.play,
                    modifier = Modifier.size(44.dp),
                )
            }

            // Next button
            IconButton(
                onClick = { onSkipNext() },
                enabled = enabled,
                colors =
                    IconButtonDefaults.iconButtonColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
            ) {
                Icon(
                    imageVector = MetrolistIcons.Rounded.SkipNext,
                    contentDescription = text.next,
                    modifier = Modifier.size(32.dp),
                )
            }

            // Repeat button
            IconButton(
                onClick = onRepeatClick,
                enabled = enabled,
                modifier =
                    Modifier.semantics {
                        stateDescription =
                            when (repeatMode) {
                                RepeatMode.OFF -> text.repeatOff
                                RepeatMode.ONE -> text.repeatOne
                                RepeatMode.ALL -> text.repeatAll
                            }
                    },
            ) {
                Icon(
                    imageVector = repeatIcon,
                    contentDescription = text.repeat,
                    modifier = Modifier.size(24.dp),
                    tint = if (repeatEnabled) containerColor else sideButtonColor.copy(alpha = 0.6f),
                )
            }
        }
    }
}
