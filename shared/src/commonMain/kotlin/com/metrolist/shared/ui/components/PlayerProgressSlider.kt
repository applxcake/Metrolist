package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.SliderStyle
import com.metrolist.shared.ui.components.sliders.PlayerSliderTrack
import com.metrolist.shared.ui.components.sliders.SquigglySlider
import com.metrolist.shared.ui.components.sliders.WavySlider
import com.metrolist.shared.utils.formatDuration

@Composable
fun PlayerProgressSlider(
    positionMs: Float,
    durationMs: Long,
    isPlaying: Boolean,
    enabled: Boolean,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
    modifier: Modifier = Modifier,
    textColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
) {
    val duration = durationMs.coerceAtLeast(1L).toFloat()
    val fraction = (positionMs / duration).coerceIn(0f, 1f)
    val colors =
        SliderDefaults.colors(
            thumbColor = MaterialTheme.colorScheme.primary,
            activeTrackColor = MaterialTheme.colorScheme.primary,
            inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.24f),
        )
    val changeFraction: (Float) -> Unit = { onValueChange(it * duration) }
    val trackThickness =
        Settings.shared.sliderTrackThicknessDp
            .coerceIn(2f, 10f)
            .dp

    Column(modifier = modifier.fillMaxWidth()) {
        when (Settings.shared.sliderStyle) {
            SliderStyle.LINEAR, SliderStyle.SLIM -> {
                Slider(
                    value = fraction,
                    onValueChange = changeFraction,
                    onValueChangeFinished = onValueChangeFinished,
                    enabled = enabled,
                    colors = colors,
                    thumb = { Spacer(Modifier.size(0.dp)) },
                    track = {
                        PlayerSliderTrack(
                            sliderState = it,
                            colors = colors,
                            trackHeight = trackThickness,
                            bufferedFraction = fraction,
                            enabled = enabled,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SliderStyle.WAVY, SliderStyle.LINEAR_WAVY -> {
                WavySlider(
                    value = fraction,
                    onValueChange = changeFraction,
                    onValueChangeFinished = onValueChangeFinished,
                    enabled = enabled,
                    colors = colors,
                    isPlaying = isPlaying,
                    strokeWidth = trackThickness,
                    bufferedFraction = fraction,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SliderStyle.SQUIGGLY -> {
                SquigglySlider(
                    value = fraction,
                    onValueChange = changeFraction,
                    onValueChangeFinished = onValueChangeFinished,
                    enabled = enabled,
                    isPlaying = isPlaying,
                    strokeWidth = trackThickness,
                    colors = colors,
                    bufferedFraction = fraction,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SliderStyle.DEFAULT -> {
                val defaultColors =
                    SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                    )
                Slider(
                    value = fraction,
                    onValueChange = changeFraction,
                    onValueChangeFinished = onValueChangeFinished,
                    enabled = enabled,
                    colors = defaultColors,
                    track = {
                        PlayerSliderTrack(
                            sliderState = it,
                            colors = defaultColors,
                            trackHeight = trackThickness,
                            bufferedFraction = fraction,
                            enabled = enabled,
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                formatDuration(positionMs.toLong()),
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
            )
            Text(
                formatDuration(durationMs),
                style = MaterialTheme.typography.labelMedium,
                color = textColor,
            )
        }
    }
}
