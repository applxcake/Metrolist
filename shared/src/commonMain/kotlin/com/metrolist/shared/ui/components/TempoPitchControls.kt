package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.playback_pitch
import com.metrolist.shared.generated.resources.playback_speed
import com.metrolist.shared.generated.resources.playback_speed_value
import com.metrolist.shared.generated.resources.reset
import com.metrolist.shared.utils.formatPlaybackSpeed
import org.jetbrains.compose.resources.stringResource
import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
fun TempoPitchControls(
    speed: Float,
    pitch: Float,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: (Float) -> Unit,
    speedEnabled: Boolean = true,
) {
    val speedLabel = stringResource(Res.string.playback_speed)
    val pitchLabel = stringResource(Res.string.playback_pitch)
    val semitones = (12 * log2(pitch)).roundToInt().coerceIn(-12, 12)
    Column {
        Text(speedLabel)
        Text(stringResource(Res.string.playback_speed_value, formatPlaybackSpeed(speed)))
        Slider(
            value = speed.coerceIn(0.5f, 2f),
            onValueChange = { onSpeedChange((it * 20).roundToInt() / 20f) },
            enabled = speedEnabled,
            valueRange = 0.5f..2f,
            steps = 29,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = speedLabel },
        )
        Text(pitchLabel)
        Text(if (semitones > 0) "+$semitones" else semitones.toString())
        Slider(
            value = semitones.toFloat(),
            onValueChange = { onPitchChange(2f.pow(it.roundToInt() / 12f)) },
            valueRange = -12f..12f,
            steps = 23,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = pitchLabel },
        )
        TextButton(onClick = {
            if (speedEnabled) onSpeedChange(1f)
            onPitchChange(1f)
        }) { Text(stringResource(Res.string.reset)) }
    }
}
