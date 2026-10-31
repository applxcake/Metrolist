/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.equalizer

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.metrolist.shared.equalizer.AudioSpectrumMeter
import com.metrolist.shared.equalizer.AutoEqCatalog
import com.metrolist.shared.equalizer.AutoEqEntry
import com.metrolist.shared.equalizer.AutoEqModel
import com.metrolist.shared.equalizer.EqualizerPreset
import com.metrolist.shared.equalizer.EqualizerProfile
import com.metrolist.shared.equalizer.EqualizerProfiles
import com.metrolist.shared.equalizer.FilterType
import com.metrolist.shared.equalizer.MAX_AUDIO_BOOST_DB
import com.metrolist.shared.equalizer.MAX_EQUALIZER_BAND_GAIN_DB
import com.metrolist.shared.equalizer.MIN_AUDIO_PREAMP_DB
import com.metrolist.shared.equalizer.MIN_EQUALIZER_BAND_GAIN_DB
import com.metrolist.shared.equalizer.ParametricEqBand
import com.metrolist.shared.equalizer.ParametricEqualizer
import com.metrolist.shared.equalizer.searchAutoEqModels
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.adjust_audio_equalizer
import com.metrolist.shared.generated.resources.audio_boost
import com.metrolist.shared.generated.resources.back
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.delete
import com.metrolist.shared.generated.resources.eq_wizard
import com.metrolist.shared.generated.resources.equalizer
import com.metrolist.shared.generated.resources.equalizer_autoeq_unavailable
import com.metrolist.shared.generated.resources.equalizer_band_gain
import com.metrolist.shared.generated.resources.equalizer_create_custom
import com.metrolist.shared.generated.resources.equalizer_invalid_profile
import com.metrolist.shared.generated.resources.equalizer_profile_count
import com.metrolist.shared.generated.resources.equalizer_stream_unavailable
import com.metrolist.shared.generated.resources.equalizer_usage_warning
import com.metrolist.shared.generated.resources.import_from_file
import com.metrolist.shared.generated.resources.import_profile
import com.metrolist.shared.generated.resources.loudness_value
import com.metrolist.shared.generated.resources.metroeq_custom_profile
import com.metrolist.shared.generated.resources.metroeq_delete_profile_confirm
import com.metrolist.shared.generated.resources.metroeq_discard_changes
import com.metrolist.shared.generated.resources.metroeq_frequency_value
import com.metrolist.shared.generated.resources.metroeq_peak_reduction
import com.metrolist.shared.generated.resources.metroeq_preset_bass
import com.metrolist.shared.generated.resources.metroeq_preset_flat
import com.metrolist.shared.generated.resources.metroeq_preset_rock
import com.metrolist.shared.generated.resources.metroeq_preset_treble
import com.metrolist.shared.generated.resources.metroeq_preset_v_shape
import com.metrolist.shared.generated.resources.metroeq_preset_vocal
import com.metrolist.shared.generated.resources.metroeq_presets
import com.metrolist.shared.generated.resources.metroeq_profile_name
import com.metrolist.shared.generated.resources.metroeq_profiles
import com.metrolist.shared.generated.resources.metroeq_q_value
import com.metrolist.shared.generated.resources.metroeq_save_as
import com.metrolist.shared.generated.resources.metroeq_switch_profile_confirm
import com.metrolist.shared.generated.resources.metroeq_unsaved_changes
import com.metrolist.shared.generated.resources.reset
import com.metrolist.shared.generated.resources.retry
import com.metrolist.shared.generated.resources.sample_rate_value
import com.metrolist.shared.generated.resources.save
import com.metrolist.shared.generated.resources.saved
import com.metrolist.shared.generated.resources.search
import com.metrolist.shared.generated.resources.wizard_multiple_variants
import com.metrolist.shared.generated.resources.wizard_no_models
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.components.ExpressiveSwitch
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.navigation.NavigationBackHandler
import com.metrolist.shared.ui.utils.DragScrollableColumn
import com.metrolist.shared.ui.utils.verticalScrollWithDrag
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.round
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MetroEqScreen(
    rememberProfilePicker: (@Composable (onPicked: (fileName: String, content: String) -> Unit) -> () -> Unit)? = null,
    allowAutoEqSearch: Boolean = true,
    isAudioProcessingAvailable: Boolean = true,
) {
    var searchingAutoEq by remember { mutableStateOf(false) }
    var importError by remember { mutableStateOf<StringResource?>(null) }
    val pickFile =
        rememberProfilePicker?.invoke { fileName, content ->
            importError =
                runCatching { EqualizerProfiles.importText(fileName, content) }
                    .fold({ null }, { Res.string.equalizer_invalid_profile })
        }
    Column(Modifier.fillMaxSize()) {
        if (!isAudioProcessingAvailable) {
            Text(
                stringResource(Res.string.equalizer_stream_unavailable),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                color = MaterialTheme.colorScheme.error,
            )
        }
        AnimatedContent(targetState = searchingAutoEq, modifier = Modifier.weight(1f)) { autoEq ->
            if (autoEq) {
                AutoEqPage(onBack = { searchingAutoEq = false }, onDismiss = { searchingAutoEq = false })
            } else {
                ProfilesPage(
                    error = importError,
                    onImportFile = pickFile,
                    onSearchAutoEq =
                        if (allowAutoEqSearch) {
                            { searchingAutoEq = true }
                        } else {
                            null
                        },
                )
            }
        }
    }
}

@Composable
private fun ProfilesPage(
    error: StringResource?,
    onImportFile: (() -> Unit)?,
    onSearchAutoEq: (() -> Unit)?,
) {
    DisposableEffect(Unit) {
        AudioSpectrumMeter.addConsumer()
        onDispose { AudioSpectrumMeter.removeConsumer() }
    }
    val profiles = EqualizerProfiles.profiles
    val activeProfile = EqualizerProfiles.activeProfile
    val activeId = activeProfile?.id
    val preset = EqualizerPreset.entries.firstOrNull { it.profileId == activeId }
    val currentTitle = if (preset != null) presetName(preset) else activeProfile?.name
    val customProfileName = stringResource(Res.string.metroeq_custom_profile)
    val equalizerLabel = stringResource(Res.string.equalizer)
    var profileName by remember(activeId, currentTitle) { mutableStateOf(currentTitle ?: customProfileName) }
    var selectedBand by remember(activeId) { mutableIntStateOf(0) }
    val focusManager = LocalFocusManager.current
    var deletingProfile by remember { mutableStateOf<EqualizerProfile?>(null) }
    var pendingProfileChange by remember { mutableStateOf<(() -> Unit)?>(null) }
    val hasUnsavedChanges = EqualizerProfiles.hasUnsavedChanges || profileName != (currentTitle ?: customProfileName)

    fun changeProfile(action: () -> Unit) {
        if (hasUnsavedChanges) pendingProfileChange = action else action()
    }

    deletingProfile?.let { profile ->
        AlertDialog(
            onDismissRequest = { deletingProfile = null },
            title = { Text(stringResource(Res.string.delete)) },
            text = { Text(stringResource(Res.string.metroeq_delete_profile_confirm, profile.name)) },
            confirmButton = {
                TextButton(onClick = {
                    EqualizerProfiles.delete(profile.id)
                    deletingProfile = null
                }) {
                    Text(stringResource(Res.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingProfile = null }) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
    pendingProfileChange?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingProfileChange = null },
            title = { Text(stringResource(Res.string.metroeq_unsaved_changes)) },
            text = { Text(stringResource(Res.string.metroeq_switch_profile_confirm)) },
            confirmButton = {
                TextButton(enabled = profileName.isNotBlank(), onClick = {
                    EqualizerProfiles.saveCurrent(profileName)
                    pendingProfileChange = null
                    action()
                }) { Text(stringResource(Res.string.save)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        pendingProfileChange = null
                        action()
                    }) {
                        Text(stringResource(Res.string.metroeq_discard_changes))
                    }
                    TextButton(onClick = { pendingProfileChange = null }) { Text(stringResource(Res.string.cancel)) }
                }
            },
        )
    }
    Column(
        Modifier.fillMaxSize().verticalScrollWithDrag(rememberScrollState()).padding(vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            stringResource(Res.string.equalizer_usage_warning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(Res.string.equalizer),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                    )
                    ExpressiveSwitch(
                        checked = EqualizerProfiles.isEnabled,
                        onCheckedChange = { enabled ->
                            // Without a profile there are no bands to tune, so start a flat custom one.
                            if (enabled && activeProfile == null) {
                                EqualizerProfiles.createCustom(customProfileName)
                            } else {
                                EqualizerProfiles.setEnabled(enabled)
                            }
                        },
                        modifier = Modifier.semantics { contentDescription = equalizerLabel },
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        var selectingProfile by remember { mutableStateOf(false) }
                        FilledTonalButton(onClick = { selectingProfile = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(currentTitle ?: stringResource(Res.string.metroeq_presets), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        DropdownMenu(expanded = selectingProfile, onDismissRequest = { selectingProfile = false }) {
                            Text(
                                stringResource(Res.string.metroeq_presets),
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.labelLarge,
                            )
                            EqualizerPreset.entries.forEach { choice ->
                                val title = presetName(choice)
                                DropdownMenuItem(
                                    text = { Text(title) },
                                    onClick = {
                                        selectingProfile = false
                                        changeProfile { EqualizerProfiles.activatePreset(choice, title) }
                                    },
                                )
                            }
                            if (profiles.isNotEmpty()) {
                                Text(
                                    stringResource(Res.string.metroeq_profiles),
                                    modifier = Modifier.padding(16.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                                profiles.forEach { profile ->
                                    DropdownMenuItem(
                                        text = { Text(profile.name) },
                                        onClick = {
                                            selectingProfile = false
                                            changeProfile { EqualizerProfiles.setActive(profile.id) }
                                        },
                                    )
                                }
                            }
                        }
                    }
                    IconButton(
                        onClick = { changeProfile { EqualizerProfiles.createCustom(customProfileName) } },
                        shapes = IconButtonDefaults.shapes(),
                    ) {
                        Icon(MetrolistIcons.Filled.Add, stringResource(Res.string.equalizer_create_custom))
                    }
                }
                if (onImportFile != null || onSearchAutoEq != null) {
                    Box {
                        var importing by remember { mutableStateOf(false) }
                        TextButton(onClick = { importing = true }, shapes = ButtonDefaults.shapes()) {
                            Text(stringResource(Res.string.import_profile))
                        }
                        DropdownMenu(expanded = importing, onDismissRequest = { importing = false }) {
                            onSearchAutoEq?.let { search ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(Res.string.eq_wizard)) },
                                    onClick = {
                                        importing = false
                                        changeProfile(search)
                                    },
                                )
                            }
                            onImportFile?.let { import ->
                                DropdownMenuItem(
                                    text = { Text(stringResource(Res.string.import_from_file)) },
                                    onClick = {
                                        importing = false
                                        changeProfile(import)
                                    },
                                )
                            }
                        }
                    }
                }
                error?.let {
                    Text(stringResource(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        EqualizerGraph(EqualizerProfiles.configuration.profile, selectedBand) { selectedBand = it }
        activeProfile?.let { BandControls(it, selectedBand) { selectedBand = it } }
        PreampControl()
        Surface(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = profileName,
                    onValueChange = { profileName = it },
                    label = { Text(stringResource(Res.string.metroeq_profile_name)) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    stringResource(
                        if (hasUnsavedChanges) {
                            Res.string.metroeq_unsaved_changes
                        } else {
                            Res.string.saved
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.height(24.dp),
                )
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Button(
                        onClick = {
                            EqualizerProfiles.saveCurrent(profileName)
                            focusManager.clearFocus()
                        },
                        enabled = profileName.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.save)) }
                    FilledTonalButton(
                        onClick = {
                            EqualizerProfiles.saveCurrent(profileName, saveAs = true)
                            focusManager.clearFocus()
                        },
                        enabled = profileName.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        shapes = ButtonDefaults.shapes(),
                    ) { Text(stringResource(Res.string.metroeq_save_as)) }
                    if (activeProfile != null && profiles.any { it.id == activeId }) {
                        IconButton(onClick = { deletingProfile = activeProfile }, shapes = IconButtonDefaults.shapes()) {
                            Icon(MetrolistIcons.Outlined.Delete, stringResource(Res.string.delete))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun presetName(preset: EqualizerPreset): String =
    stringResource(
        when (preset) {
            EqualizerPreset.FLAT -> Res.string.metroeq_preset_flat
            EqualizerPreset.BASS -> Res.string.metroeq_preset_bass
            EqualizerPreset.TREBLE -> Res.string.metroeq_preset_treble
            EqualizerPreset.VOCAL -> Res.string.metroeq_preset_vocal
            EqualizerPreset.ROCK -> Res.string.metroeq_preset_rock
            EqualizerPreset.V_SHAPE -> Res.string.metroeq_preset_v_shape
        },
    )

private fun editBand(
    index: Int,
    change: (ParametricEqBand) -> ParametricEqBand,
) {
    val profile = EqualizerProfiles.activeProfile ?: return
    val old = profile.bands.getOrNull(index) ?: return
    val updated = change(old)
    if (updated == old) return
    EqualizerProfiles.editCurrent(profile.copy(bands = profile.bands.toMutableList().apply { this[index] = updated }))
}

private fun formatFrequency(frequency: Double): String =
    if (frequency == frequency.toLong().toDouble()) frequency.toLong().toString() else frequency.toString()

@Composable
private fun BandControls(
    profile: EqualizerProfile,
    selectedBand: Int,
    onSelectedBand: (Int) -> Unit,
) {
    var rate by remember { mutableIntStateOf(AudioSpectrumMeter.sampleRate) }
    LaunchedEffect(Unit) {
        while (true) {
            rate = AudioSpectrumMeter.sampleRate
            delay(1000)
        }
    }
    val maxFrequency = minOf(20_000.0, rate * 0.475)
    val span = ln(maxFrequency / 20.0)
    val enabled = EqualizerProfiles.isEnabled
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.equalizer),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = EqualizerProfiles::resetAllBands, enabled = enabled, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(Res.string.reset))
                }
            }
            profile.bands.forEachIndexed { index, band ->
                val gainable = band.filterType == FilterType.PK || band.filterType == FilterType.LSC || band.filterType == FilterType.HSC
                val label =
                    if (gainable) {
                        stringResource(Res.string.equalizer_band_gain, formatFrequency(band.frequency), band.gain.toString())
                    } else {
                        stringResource(Res.string.metroeq_frequency_value, formatFrequency(band.frequency))
                    }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        label,
                        modifier = Modifier.weight(1f).clickable { onSelectedBand(index) },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (selectedBand == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                    TextButton(onClick = { EqualizerProfiles.resetBand(index) }, enabled = enabled, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(Res.string.reset))
                    }
                    ExpressiveSwitch(
                        checked = band.enabled,
                        onCheckedChange = { checked -> editBand(index) { it.copy(enabled = checked) } },
                        enabled = enabled,
                        modifier = Modifier.semantics { contentDescription = label },
                    )
                }
                if (gainable) {
                    val gainState =
                        rememberSliderState(
                            value =
                                band.gain.toFloat().coerceIn(
                                    MIN_EQUALIZER_BAND_GAIN_DB.toFloat(),
                                    MAX_EQUALIZER_BAND_GAIN_DB.toFloat(),
                                ),
                            trackRange = MIN_EQUALIZER_BAND_GAIN_DB.toFloat()..MAX_EQUALIZER_BAND_GAIN_DB.toFloat(),
                            steps = ((MAX_EQUALIZER_BAND_GAIN_DB - MIN_EQUALIZER_BAND_GAIN_DB) * 2).toInt() - 1,
                        )
                    gainState.value =
                        band.gain.toFloat().coerceIn(
                            MIN_EQUALIZER_BAND_GAIN_DB.toFloat(),
                            MAX_EQUALIZER_BAND_GAIN_DB.toFloat(),
                        )
                    Slider(
                        state = gainState,
                        onValueChange = { value -> editBand(index) { it.copy(gain = (round(value * 2) / 2).toDouble()) } },
                        enabled = enabled && band.enabled,
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = label },
                    )
                }
                if (selectedBand == index) {
                    val frequencyLabel = stringResource(Res.string.metroeq_frequency_value, formatFrequency(band.frequency))
                    Text(frequencyLabel, style = MaterialTheme.typography.labelMedium)
                    val frequencyState =
                        rememberSliderState(value = (ln(band.frequency.coerceIn(20.0, maxFrequency) / 20.0) / span).toFloat())
                    frequencyState.value = (ln(band.frequency.coerceIn(20.0, maxFrequency) / 20.0) / span).toFloat()
                    Slider(
                        state = frequencyState,
                        onValueChange = { fraction ->
                            val frequency = 20.0 * exp(fraction * span)
                            val step =
                                when {
                                    frequency < 1000.0 -> 1.0
                                    frequency < 10_000.0 -> 10.0
                                    else -> 100.0
                                }
                            editBand(index) { it.copy(frequency = (round(frequency / step) * step).coerceIn(20.0, maxFrequency)) }
                        },
                        enabled = enabled && band.enabled,
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = frequencyLabel },
                    )
                    val qLabel = stringResource(Res.string.metroeq_q_value, band.q.toString())
                    Text(qLabel, style = MaterialTheme.typography.labelMedium)
                    val qState = rememberSliderState(value = band.q.toFloat().coerceIn(0.1f, 20f), trackRange = 0.1f..20f)
                    qState.value = band.q.toFloat().coerceIn(0.1f, 20f)
                    Slider(
                        state = qState,
                        onValueChange = { value -> editBand(index) { it.copy(q = round(value * 20) / 20.0) } },
                        enabled = enabled && band.enabled,
                        modifier = Modifier.fillMaxWidth().semantics { contentDescription = qLabel },
                    )
                }
            }
        }
    }
}

@Composable
private fun EqualizerGraph(
    profile: EqualizerProfile?,
    selectedBand: Int,
    onSelectedBand: (Int) -> Unit,
) {
    var rate by remember { mutableIntStateOf(AudioSpectrumMeter.sampleRate) }
    var levels by remember { mutableStateOf(AudioSpectrumMeter.snapshotLevels()) }
    val latestProfile by rememberUpdatedState(profile)
    val latestOnSelectedBand by rememberUpdatedState(onSelectedBand)
    val preamp =
        EqualizerProfiles.configuration.preampDb
            .coerceIn(MIN_AUDIO_PREAMP_DB, MAX_AUDIO_BOOST_DB)
            .toFloat()
    val maxFrequency = minOf(20_000.0, rate * 0.475)
    val logarithmicSpan = ln(maxFrequency / 20.0)
    val preview = remember(profile, rate) { ParametricEqualizer(rate, 1).apply { update(profile) } }
    val response =
        remember(profile, rate, preamp) {
            List(160) { index ->
                val fraction = index / 159.0
                fraction to (preview.responseDb(20.0 * exp(fraction * logarithmicSpan)) + preamp)
            }
        }
    // Holding the scale during a drag keeps the gesture's sensitivity and the axis labels stable.
    var dragRange by remember { mutableStateOf<Double?>(null) }
    val range =
        dragRange ?: maxOf(
            MAX_AUDIO_BOOST_DB,
            ceil(response.maxOf { abs(it.second) } / MAX_AUDIO_BOOST_DB) * MAX_AUDIO_BOOST_DB,
        ).coerceAtMost(96.0)
    val currentRange by rememberUpdatedState(range)
    val currentSpan by rememberUpdatedState(logarithmicSpan)
    val currentMaxFrequency by rememberUpdatedState(maxFrequency)
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val gainLabels = listOf(range, 0.0, -range).map { stringResource(Res.string.loudness_value, it.toInt().toString()) }
    val density = LocalDensity.current
    // Insets keep the axis labels clear of the large rounded corners.
    val labelInset = with(density) { 16.dp.toPx() }
    val left = labelInset + gainLabels.maxOf { textMeasurer.measure(it, labelStyle).size.width }.toFloat() + with(density) { 8.dp.toPx() }
    val currentLeft by rememberUpdatedState(left)
    val right = with(density) { 16.dp.toPx() }
    val top = with(density) { 20.dp.toPx() }
    val bottom = with(density) { 32.dp.toPx() }
    val frequencies = listOf(100, 1000, 10000).filter { it < maxFrequency }
    val frequencyLabels = frequencies.map { stringResource(Res.string.sample_rate_value, it) }
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val backgroundColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val graphDescription = stringResource(Res.string.adjust_audio_equalizer)

    LaunchedEffect(Unit) {
        while (true) {
            rate = AudioSpectrumMeter.sampleRate
            levels = withContext(Dispatchers.Default) { AudioSpectrumMeter.levels() }
            delay(33)
        }
    }

    fun editableBand(index: Int): Boolean {
        val band = latestProfile?.bands?.getOrNull(index) ?: return false
        return band.enabled && band.frequency in 20.0..currentMaxFrequency &&
            (band.filterType == FilterType.PK || band.filterType == FilterType.LSC || band.filterType == FilterType.HSC)
    }

    fun nearestBand(
        x: Float,
        width: Int,
    ): Int? {
        val current = latestProfile ?: return null
        return current.bands.indices.filter(::editableBand).minByOrNull { index ->
            val frequency = current.bands[index].frequency
            abs(currentLeft + ln(frequency / 20.0) / currentSpan * (width - currentLeft - right).coerceAtLeast(1f) - x)
        }
    }

    val gestures =
        if (profile == null) {
            Modifier
        } else {
            Modifier
                .pointerInput(profile.id, top, bottom) {
                    detectTapGestures { position -> nearestBand(position.x, size.width)?.let(latestOnSelectedBand) }
                }.pointerInput(profile.id, top, bottom) {
                    var dragGain: Double? = null
                    var dragBand: Int? = null
                    detectDragGestures(
                        onDragEnd = { dragRange = null },
                        onDragCancel = { dragRange = null },
                        onDragStart = { position ->
                            dragRange = currentRange
                            dragGain = null
                            dragBand = null
                            nearestBand(position.x, size.width)?.let {
                                latestOnSelectedBand(it)
                                dragBand = it
                                dragGain = latestProfile?.bands?.getOrNull(it)?.gain
                            }
                        },
                        onDrag = { change, drag ->
                            val index = dragBand ?: return@detectDragGestures
                            val band = latestProfile?.bands?.getOrNull(index)
                            val previousGain = dragGain
                            if (band != null && previousGain != null && editableBand(index)) {
                                change.consume()
                                val sensitivity = if (band.filterType == FilterType.PK) 1.0 else 0.5
                                val nextGain =
                                    (previousGain - drag.y * 2 * currentRange / ((size.height - top - bottom) * sensitivity))
                                        .coerceIn(MIN_EQUALIZER_BAND_GAIN_DB, MAX_EQUALIZER_BAND_GAIN_DB)
                                dragGain = nextGain
                                editBand(index) { it.copy(gain = round(nextGain * 2) / 2) }
                            }
                        },
                    )
                }
        }

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(224.dp)
                .clip(MaterialTheme.shapes.large)
                .background(backgroundColor)
                .semantics { contentDescription = graphDescription }
                .then(gestures),
        ) {
            val width = (size.width - left - right).coerceAtLeast(1f)
            val height = size.height - top - bottom

            fun x(frequency: Double) = left + (ln(frequency / 20.0) / logarithmicSpan * width).toFloat()

            fun y(db: Double) = top + ((range - db.coerceIn(-range, range)) / (range * 2) * height).toFloat()
            frequencies.forEachIndexed { index, frequency ->
                val px = x(frequency.toDouble())
                drawLine(gridColor, Offset(px, top), Offset(px, top + height))
                val label = textMeasurer.measure(frequencyLabels[index], labelStyle)
                drawText(
                    label,
                    topLeft =
                        Offset(
                            (px - label.size.width / 2).coerceIn(
                                left,
                                maxOf(left, size.width - label.size.width - labelInset),
                            ),
                            top + height + 4.dp.toPx(),
                        ),
                )
            }
            listOf(range, 0.0, -range).forEachIndexed { index, gain ->
                val py = y(gain)
                drawLine(gridColor, Offset(left, py), Offset(left + width, py), if (gain == 0.0) 2.dp.toPx() else 1.dp.toPx())
                val label = textMeasurer.measure(gainLabels[index], labelStyle)
                drawText(label, topLeft = Offset(labelInset, py - label.size.height / 2))
            }
            clipRect(left, top, left + width, top + height) {
                val barWidth = width / 24
                levels.forEachIndexed { index, level ->
                    val px = x(AudioSpectrumMeter.frequencies[index])
                    drawRect(
                        lineColor.copy(alpha = 0.12f),
                        Offset(px - barWidth / 2, top + height * (1 - level)),
                        Size(
                            barWidth,
                            height * level,
                        ),
                    )
                }
                val path = Path()
                response.forEachIndexed { index, (fraction, db) ->
                    val px = left + (fraction * width).toFloat()
                    if (index == 0) path.moveTo(px, y(db)) else path.lineTo(px, y(db))
                }
                drawPath(path, lineColor, style = Stroke(2.5.dp.toPx()))
                profile?.bands?.forEachIndexed { index, band ->
                    if (editableBand(index) && band.frequency in 20.0..maxFrequency) {
                        val point = Offset(x(band.frequency), y(preview.responseDb(band.frequency) + preamp))
                        drawCircle(backgroundColor, 6.dp.toPx(), point)
                        drawCircle(lineColor, 6.dp.toPx(), point, style = if (index == selectedBand) Fill else Stroke(2.dp.toPx()))
                    }
                }
            }
        }
    }
}

@Composable
private fun PreampControl() {
    val preamp =
        EqualizerProfiles.selectedConfiguration.preampDb
            .coerceIn(MIN_AUDIO_PREAMP_DB, MAX_AUDIO_BOOST_DB)
            .toFloat()
    var reduction by remember { mutableFloatStateOf(AudioSpectrumMeter.gainReductionDb) }
    LaunchedEffect(Unit) {
        while (true) {
            // Peak hold with a 3 dB/s release keeps the label from flickering between frames.
            reduction = maxOf(AudioSpectrumMeter.gainReductionDb, reduction - 0.1f)
            delay(33)
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                stringResource(Res.string.audio_boost),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            val boostLabel = stringResource(Res.string.audio_boost)
            val boostValue = stringResource(Res.string.loudness_value, (round(preamp * 2) / 2).toString())
            Text(boostValue, style = MaterialTheme.typography.labelLarge)
            val preampState =
                rememberSliderState(
                    value = preamp,
                    trackRange = MIN_AUDIO_PREAMP_DB.toFloat()..MAX_AUDIO_BOOST_DB.toFloat(),
                    steps = ((MAX_AUDIO_BOOST_DB - MIN_AUDIO_PREAMP_DB) * 2).toInt() - 1,
                )
            preampState.value = preamp
            Slider(
                state = preampState,
                onValueChange = { EqualizerProfiles.setPreamp(it.toDouble()) },
                enabled = EqualizerProfiles.isEnabled,
                modifier =
                    Modifier.semantics {
                        contentDescription = boostLabel
                        stateDescription = boostValue
                    },
            )
            Box(Modifier.fillMaxWidth().height(24.dp)) {
                if (reduction >= 0.5f) {
                    Text(
                        stringResource(Res.string.metroeq_peak_reduction, (-reduction).roundToInt().toString()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoEqPage(
    onBack: () -> Unit,
    onDismiss: () -> Unit,
) {
    var models by remember { mutableStateOf<List<AutoEqModel>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var model by remember { mutableStateOf<AutoEqModel?>(null) }
    var loadingEntry by remember { mutableStateOf<AutoEqEntry?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(attempt) {
        failed = false
        try {
            models = AutoEqCatalog.models()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    val results = remember(models, query) { models?.let { searchAutoEqModels(it, query) } }
    val goBack = { if (model != null) model = null else onBack() }
    NavigationBackHandler(onBack = goBack)

    fun add(entry: AutoEqEntry) {
        if (loadingEntry != null) return
        loadingEntry = entry
        failed = false
        scope.launch {
            try {
                val profile = AutoEqCatalog.load(entry)
                val nameTaken = EqualizerProfiles.profiles.any { it.name == profile.name && it.id != profile.id }
                EqualizerProfiles.add(if (nameTaken) profile.copy(name = "${profile.name} · ${entry.source}") else profile)
                onBack()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed = true
            } finally {
                loadingEntry = null
            }
        }
    }

    Column(Modifier.padding(vertical = 24.dp)) {
        val shownModel = model
        DialogHeader(
            title = shownModel?.name ?: stringResource(Res.string.eq_wizard),
            subtitle =
                (shownModel?.entries?.size ?: models?.sumOf { it.entries.size })?.let {
                    pluralStringResource(Res.plurals.equalizer_profile_count, it, it)
                },
            onBack = goBack,
            onDismiss = onDismiss,
        )
        if (shownModel == null) {
            TextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                enabled = models != null,
                placeholder = { Text(stringResource(Res.string.search)) },
                leadingIcon = { Icon(MetrolistIcons.Outlined.Search, contentDescription = null) },
                trailingIcon =
                    if (query.isEmpty()) {
                        null
                    } else {
                        {
                            IconButton(onClick = { query = "" }) {
                                Icon(MetrolistIcons.Outlined.Close, contentDescription = stringResource(Res.string.close))
                            }
                        }
                    },
                shape = CircleShape,
                colors =
                    TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        disabledIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    ),
                modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 8.dp),
            )
        }
        Box(Modifier.fillMaxWidth().height(360.dp)) {
            when {
                models == null && failed -> {
                    AutoEqError(onRetry = { attempt++ })
                }

                results == null -> {
                    SkeletonRows()
                }

                shownModel != null -> {
                    DragScrollableColumn(Modifier.padding(top = 8.dp)) {
                        items(shownModel.entries, key = { it.path }) { entry ->
                            // The header already names the model, so lead with who measured it.
                            val variant =
                                entry.name
                                    .removePrefix(shownModel.name)
                                    .trim()
                                    .removeSurrounding("(", ")")
                            AutoEqRow(
                                title = entry.source,
                                supporting = listOfNotNull(variant.ifEmpty { null }, entry.rig).joinToString(" ·\u00a0").ifEmpty { null },
                                loading = loadingEntry == entry,
                                showChevron = false,
                            ) { add(entry) }
                        }
                    }
                }

                results.isEmpty() -> {
                    Text(
                        stringResource(Res.string.wizard_no_models),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }

                else -> {
                    DragScrollableColumn {
                        items(results, key = { it.name }) { item ->
                            val single = item.entries.singleOrNull()
                            AutoEqRow(
                                title = item.name,
                                supporting = single?.describe() ?: stringResource(Res.string.wizard_multiple_variants),
                                loading = single != null && loadingEntry == single,
                                showChevron = single == null,
                            ) { if (single != null) add(single) else model = item }
                        }
                    }
                }
            }
        }
        if (failed && models != null) {
            Text(
                stringResource(Res.string.equalizer_autoeq_unavailable),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
            )
        }
    }
}

private fun AutoEqEntry.describe() = listOfNotNull(source, rig).joinToString(" ·\u00a0")

@Composable
private fun AutoEqRow(
    title: String,
    supporting: String?,
    loading: Boolean,
    showChevron: Boolean,
    onClick: () -> Unit,
) {
    ListItem(
        supportingContent = supporting?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
        trailingContent =
            when {
                loading -> {
                    { CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 3.dp) }
                }

                showChevron -> {
                    { Icon(MetrolistIcons.Outlined.ChevronRight, contentDescription = null) }
                }

                else -> {
                    null
                }
            },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick).padding(horizontal = 8.dp),
    ) { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun SkeletonRows() {
    val color = MaterialTheme.colorScheme.surfaceContainerHighest
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(28.dp)) {
        repeat(5) { index ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(Modifier.fillMaxWidth(0.45f + (index % 3) * 0.15f).height(16.dp).background(color, MaterialTheme.shapes.extraSmall))
                Box(Modifier.fillMaxWidth(0.3f).height(12.dp).background(color, MaterialTheme.shapes.extraSmall))
            }
        }
    }
}

@Composable
private fun AutoEqError(onRetry: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(
            stringResource(Res.string.equalizer_autoeq_unavailable),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FilledTonalButton(onClick = onRetry) { Text(stringResource(Res.string.retry)) }
    }
}

@Composable
private fun DialogHeader(
    title: String,
    subtitle: String?,
    onBack: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = if (onBack == null) 24.dp else 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        onBack?.let {
            IconButton(onClick = it) {
                Icon(MetrolistIcons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.back))
            }
        }
        Column(Modifier.weight(1f).padding(start = if (onBack == null) 0.dp else 4.dp)) {
            Text(title, style = MaterialTheme.typography.headlineSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            subtitle?.let {
                Text(it, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        IconButton(onClick = onDismiss) {
            Icon(MetrolistIcons.Outlined.Close, contentDescription = stringResource(Res.string.close))
        }
    }
}
