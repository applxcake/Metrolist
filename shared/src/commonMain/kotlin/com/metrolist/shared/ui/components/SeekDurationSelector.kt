@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun SeekDurationSelector(
    value: Int,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapValues = listOf(5, 10, 15, 20, 25, 30)
    Column(modifier = modifier) {
        Text(
            text = "Seek forward/backward by ${value}s",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Slider(
            value = value.toFloat(),
            onValueChange = { snapped ->
                val closest = snapValues.minByOrNull { kotlin.math.abs(it - snapped.toInt()) } ?: value
                if (closest != value) onValueChange(closest)
            },
            valueRange = 5f..30f,
            steps = 4,
            modifier = Modifier.padding(horizontal = 16.dp),
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.primary,
                activeTrackColor = MaterialTheme.colorScheme.primary,
                inactiveTrackColor = MaterialTheme.colorScheme.outline,
            ),
        )
    }
}
