@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.delete
import com.metrolist.shared.generated.resources.done
import com.metrolist.shared.generated.resources.playback_pitch
import com.metrolist.shared.generated.resources.playback_speed
import com.metrolist.shared.generated.resources.playback_speed_value
import com.metrolist.shared.generated.resources.reset
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.tempo_pitch_delete_preset
import com.metrolist.shared.generated.resources.tempo_pitch_preset_name
import com.metrolist.shared.generated.resources.tempo_pitch_presets
import com.metrolist.shared.generated.resources.tempo_pitch_save_preset
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.formatPlaybackPitch
import com.metrolist.shared.utils.formatPlaybackSpeed
import com.metrolist.shared.utils.playbackPitchToSemitones
import com.metrolist.shared.utils.semitonesToPlaybackPitch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
fun TempoPitchControls(
    speed: Float,
    pitch: Float,
    onSpeedChange: (Float) -> Unit,
    onPitchChange: ((Float) -> Unit)?,
    speedEnabled: Boolean = true,
    varispeed: Boolean = false,
    onDone: () -> Unit,
) {
    val speedLabel = stringResource(Res.string.playback_speed)
    val pitchLabel = stringResource(Res.string.playback_pitch)
    val semitones = playbackPitchToSemitones(pitch)
    val linkPitchToSpeed = varispeed && speedEnabled && onPitchChange != null
    val applySpeed: (Float) -> Unit = { value ->
        val rounded = (value * 20).roundToInt() / 20f
        onSpeedChange(rounded)
        if (linkPitchToSpeed) onPitchChange(rounded)
    }
    val currentSpeed by rememberUpdatedState(speed)
    LaunchedEffect(linkPitchToSpeed) {
        if (linkPitchToSpeed) onPitchChange(currentSpeed)
    }
    val presets = Settings.shared.tempoPitchPresets
    var savingPreset by rememberSaveable { mutableStateOf(false) }
    var presetName by rememberSaveable { mutableStateOf("") }
    var deletingPresetId by rememberSaveable { mutableStateOf<String?>(null) }
    if (savingPreset) {
        AlertDialog(
            onDismissRequest = { savingPreset = false },
            title = { Text(stringResource(Res.string.tempo_pitch_save_preset)) },
            text = {
                OutlinedTextField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = { Text(stringResource(Res.string.tempo_pitch_preset_name)) },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = presetName.isNotBlank(),
                    onClick = {
                        Settings.shared.saveTempoPitchPreset(presetName, speed, pitch)
                        savingPreset = false
                    },
                ) { Text(stringResource(Res.string.save)) }
            },
            dismissButton = {
                TextButton(onClick = { savingPreset = false }) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
    presets.firstOrNull { it.id == deletingPresetId }?.let { preset ->
        AlertDialog(
            onDismissRequest = { deletingPresetId = null },
            text = { Text(stringResource(Res.string.tempo_pitch_delete_preset, preset.name)) },
            confirmButton = {
                TextButton(onClick = {
                    Settings.shared.deleteTempoPitchPreset(preset.id)
                    deletingPresetId = null
                }) { Text(stringResource(Res.string.delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deletingPresetId = null }) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Text(speedLabel)
        Text(stringResource(Res.string.playback_speed_value, formatPlaybackSpeed(speed)))
        val speedState = rememberSliderState(value = speed.coerceIn(0.5f, 2f), trackRange = 0.5f..2f, steps = 29)
        speedState.value = speed.coerceIn(0.5f, 2f)
        Slider(
            state = speedState,
            onValueChange = applySpeed,
            enabled = speedEnabled,
            modifier = Modifier.fillMaxWidth().semantics { contentDescription = speedLabel },
        )
        if (!varispeed && onPitchChange != null) {
            Spacer(Modifier.height(16.dp))
            Text(pitchLabel)
            Text(formatPlaybackPitch(semitones))
            val pitchState = rememberSliderState(value = semitones.toFloat(), trackRange = -12f..12f, steps = 23)
            pitchState.value = semitones.toFloat()
            Slider(
                state = pitchState,
                onValueChange = { onPitchChange(semitonesToPlaybackPitch(it.roundToInt())) },
                modifier = Modifier.fillMaxWidth().semantics { contentDescription = pitchLabel },
            )
        }
        TextButton(onClick = {
            presetName = ""
            savingPreset = true
        }) { Text(stringResource(Res.string.tempo_pitch_save_preset)) }
        if (presets.isNotEmpty()) {
            Text(stringResource(Res.string.tempo_pitch_presets))
            presets.forEach { preset ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { preset.apply(speedEnabled, varispeed, onSpeedChange, onPitchChange) },
                        enabled = preset.canApply(speedEnabled, varispeed, onPitchChange != null),
                        modifier = Modifier.weight(1f),
                    ) { Text(preset.name) }
                    TextButton(onClick = { deletingPresetId = preset.id }) { Text(stringResource(Res.string.delete)) }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(
                onClick = {
                    if (speedEnabled) applySpeed(1f)
                    if (!varispeed) onPitchChange?.invoke(1f)
                },
                shapes = ButtonDefaults.shapes(),
            ) { Text(stringResource(Res.string.reset)) }
            Spacer(Modifier.width(8.dp))
            Button(onClick = onDone, shapes = ButtonDefaults.shapes()) { Text(stringResource(Res.string.done)) }
        }
    }
}
