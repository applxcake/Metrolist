package com.metrolist.desktop.ui.screens.settings

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.AppState
import com.metrolist.desktop.utils.AppLogger
import com.metrolist.shared.youtube.playback.PlaybackEvent
import com.metrolist.shared.youtube.playback.PlaybackEventLevel
import com.metrolist.shared.youtube.playback.PlaybackEventLog
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class PlaybackLogFilter {
    ALL,
    WARNINGS,
    ERRORS,
}

@Composable
fun PlaybackEventLogSection(colorScheme: ColorScheme) {
    val events by PlaybackEventLog.events.collectAsState()
    var filter by remember { mutableStateOf(PlaybackLogFilter.ALL) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    val visible =
        remember(events, filter) {
            val filtered =
                when (filter) {
                    PlaybackLogFilter.ALL -> events
                    PlaybackLogFilter.WARNINGS -> events.filter { it.level >= PlaybackEventLevel.WARN }
                    PlaybackLogFilter.ERRORS -> events.filter { it.level == PlaybackEventLevel.ERROR }
                }
            filtered.asReversed().take(300)
        }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            "Playback event log",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            color = colorScheme.primary,
        )
        Text(
            "Always-on timeline of stream resolve, InnerTube clients, SABR, player state, and errors. Copy or export this when playback breaks.",
            style = MaterialTheme.typography.bodyMedium,
            color = colorScheme.onSurfaceVariant,
        )
        Text(
            "${events.size} events captured",
            style = MaterialTheme.typography.bodyMedium,
        )
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = filter == PlaybackLogFilter.ALL,
                onClick = { filter = PlaybackLogFilter.ALL },
                label = { Text("All") },
            )
            FilterChip(
                selected = filter == PlaybackLogFilter.WARNINGS,
                onClick = { filter = PlaybackLogFilter.WARNINGS },
                label = { Text("Warnings+") },
            )
            FilterChip(
                selected = filter == PlaybackLogFilter.ERRORS,
                onClick = { filter = PlaybackLogFilter.ERRORS },
                label = { Text("Errors") },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = {
                    statusMessage =
                        try {
                            val timestamp =
                                DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").format(
                                    java.time.LocalDateTime.now(),
                                )
                            val file = java.io.File(AppLogger.getLogDirectory(), "metrolist-playback-$timestamp.txt")
                            file.parentFile?.mkdirs()
                            file.writeText(PlaybackEventLog.exportText())
                            "Exported to ${file.absolutePath}"
                        } catch (error: Exception) {
                            "Export failed: ${error.message}"
                        }
                },
                enabled = events.isNotEmpty(),
            ) {
                Text("Export")
            }
            OutlinedButton(
                onClick = {
                    AppState.copyToClipboard(PlaybackEventLog.exportText())
                    statusMessage = "Copied playback log to clipboard"
                },
                enabled = events.isNotEmpty(),
            ) {
                Text("Copy")
            }
            OutlinedButton(
                onClick = {
                    PlaybackEventLog.clear()
                    statusMessage = "Playback log cleared"
                },
                enabled = events.isNotEmpty(),
            ) {
                Text("Clear")
            }
        }
        statusMessage?.let { message ->
            Text(message, style = MaterialTheme.typography.bodyMedium, color = colorScheme.onSurfaceVariant)
        }
        Surface(
            modifier = Modifier.fillMaxWidth().height(360.dp),
            shape = RoundedCornerShape(12.dp),
            color = colorScheme.surfaceContainerHighest,
        ) {
            if (visible.isEmpty()) {
                Text(
                    "No playback events recorded yet. Play a track to capture client, SABR, and player events.",
                    modifier = Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colorScheme.onSurfaceVariant,
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(visible, key = PlaybackEvent::id) { event ->
                        DesktopPlaybackEventRow(event, colorScheme)
                    }
                }
            }
        }
    }
}

@Composable
private fun DesktopPlaybackEventRow(
    event: PlaybackEvent,
    colorScheme: ColorScheme,
) {
    val color =
        when (event.level) {
            PlaybackEventLevel.ERROR -> colorScheme.error
            PlaybackEventLevel.WARN -> colorScheme.tertiary
            PlaybackEventLevel.INFO -> colorScheme.onSurface
            PlaybackEventLevel.DEBUG -> colorScheme.onSurfaceVariant
        }
    val time =
        remember(event.timestampMs) {
            DateTimeFormatter.ofPattern("HH:mm:ss.SSS").format(
                Instant.ofEpochMilli(event.timestampMs).atZone(ZoneId.systemDefault()),
            )
        }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            "$time  ${event.level.name}  ${event.kind.name}",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = color,
        )
        Text(
            event.message,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = colorScheme.onSurface,
        )
        val meta =
            listOfNotNull(
                event.videoId?.let { "videoId=$it" },
                event.clientName?.let { "client=$it" },
                event.profileId?.let { "profile=$it" },
            ).joinToString("  ")
        if (meta.isNotBlank()) {
            Text(
                meta,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = colorScheme.onSurfaceVariant,
            )
        }
        val detailsLimit = if (event.level >= PlaybackEventLevel.WARN) 16 else 8
        event.detailPreviewLines(detailsLimit).forEach { line ->
            Text(
                line.trimStart(),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = colorScheme.onSurfaceVariant,
            )
        }
    }
}
