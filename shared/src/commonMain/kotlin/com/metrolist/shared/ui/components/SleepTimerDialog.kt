/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.close
import com.metrolist.shared.generated.resources.sleep_timer
import com.metrolist.shared.generated.resources.sleep_timer_cancel
import com.metrolist.shared.generated.resources.sleep_timer_end_current_song
import com.metrolist.shared.generated.resources.sleep_timer_fade_out
import com.metrolist.shared.generated.resources.sleep_timer_fade_out_enabled
import com.metrolist.shared.generated.resources.sleep_timer_minutes
import com.metrolist.shared.generated.resources.sleep_timer_remaining
import com.metrolist.shared.generated.resources.sleep_timer_start
import com.metrolist.shared.playback.SleepTimerState
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.playback.retainPlaybackKeyFocus
import com.metrolist.shared.ui.theme.MdSpacing
import com.metrolist.shared.utils.formatDuration
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
fun SleepTimerDialog(
    state: SleepTimerState,
    onDismiss: () -> Unit,
    onStart: (durationMs: Long, fadeOut: Boolean) -> Unit,
    onStopAfterCurrentSong: (fadeOut: Boolean) -> Unit,
    onCancelTimer: () -> Unit,
) {
    var minutes by remember { mutableIntStateOf(30) }
    var fadeOut by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(MetrolistIcons.Outlined.Bedtime, contentDescription = null) },
        title = { Text(stringResource(Res.string.sleep_timer)) },
        text = {
            if (state.isActive) {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.xs),
                ) {
                    Text(
                        if (state.stopAfterCurrentSong) {
                            stringResource(Res.string.sleep_timer_end_current_song)
                        } else {
                            stringResource(Res.string.sleep_timer_remaining, formatSleepTimerRemaining(state.remainingMs))
                        },
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    if (state.fadeOut) Text(stringResource(Res.string.sleep_timer_fade_out_enabled))
                }
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(MdSpacing.sm),
                ) {
                    Text(
                        stringResource(Res.string.sleep_timer_minutes, minutes),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    val sliderState = rememberSliderState(value = minutes.toFloat(), trackRange = 5f..120f, steps = 22)
                    sliderState.value = minutes.toFloat()
                    Slider(
                        modifier = Modifier.retainPlaybackKeyFocus(),
                        state = sliderState,
                        onValueChange = { minutes = it.roundToInt() },
                    )
                    OutlinedButton(
                        onClick = {
                            onStopAfterCurrentSong(fadeOut)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shapes = ButtonDefaults.shapes(),
                    ) {
                        Text(stringResource(Res.string.sleep_timer_end_current_song))
                    }
                    Row(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = fadeOut,
                                    role = Role.Checkbox,
                                    onValueChange = { fadeOut = it },
                                ).minimumInteractiveComponentSize(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = fadeOut, onCheckedChange = null)
                        Spacer(Modifier.width(MdSpacing.xs))
                        Text(stringResource(Res.string.sleep_timer_fade_out), style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            if (state.isActive) {
                Button(
                    onClick = {
                        onCancelTimer()
                        onDismiss()
                    },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(Res.string.sleep_timer_cancel))
                }
            } else {
                Button(
                    onClick = {
                        onStart(minutes * 60 * 1000L, fadeOut)
                        onDismiss()
                    },
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(stringResource(Res.string.sleep_timer_start))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(if (state.isActive) Res.string.close else Res.string.cancel))
            }
        },
    )
}

fun formatSleepTimerRemaining(remainingMs: Long?): String = remainingMs?.let { formatDuration(it, hideLeadingZeroUnits = true) } ?: "--:--"
