package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.metrolist.shared.ui.components.sliders.PlaybackProgressSlider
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
    Column(modifier = modifier.fillMaxWidth()) {
        PlaybackProgressSlider(
            value = fraction,
            onValueChange = { onValueChange(it * duration) },
            onValueChangeFinished = onValueChangeFinished,
            enabled = enabled,
            isPlaying = isPlaying,
        )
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
