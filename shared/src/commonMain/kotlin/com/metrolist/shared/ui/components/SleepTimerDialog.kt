/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        stringResource(Res.string.sleep_timer_minutes, minutes),
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Slider(
                        value = minutes.toFloat(),
                        onValueChange = { minutes = it.roundToInt() },
                        valueRange = 5f..120f,
                        steps = 22,
                    )
                    OutlinedButton(
                        onClick = {
                            onStopAfterCurrentSong(fadeOut)
                            onDismiss()
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(Res.string.sleep_timer_end_current_song))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { fadeOut = !fadeOut },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = fadeOut, onCheckedChange = { fadeOut = it })
                        Spacer(Modifier.width(8.dp))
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
                ) {
                    Text(stringResource(Res.string.sleep_timer_cancel))
                }
            } else {
                Button(
                    onClick = {
                        onStart(minutes * 60 * 1000L, fadeOut)
                        onDismiss()
                    },
                ) {
                    Text(stringResource(Res.string.sleep_timer_start))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) }
        },
    )
}

fun formatSleepTimerRemaining(remainingMs: Long?): String {
    if (remainingMs == null) return "--:--"
    val totalSeconds = (remainingMs / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
    } else {
        "${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
    }
}
