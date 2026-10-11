package com.metrolist.shared.ui.settings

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
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.clear
import com.metrolist.shared.generated.resources.copy
import com.metrolist.shared.generated.resources.devtools_playback_log_count
import com.metrolist.shared.generated.resources.devtools_playback_log_description
import com.metrolist.shared.generated.resources.devtools_playback_log_empty
import com.metrolist.shared.generated.resources.devtools_playback_log_filter_all
import com.metrolist.shared.generated.resources.devtools_playback_log_filter_errors
import com.metrolist.shared.generated.resources.devtools_playback_log_filter_warnings
import com.metrolist.shared.generated.resources.devtools_playback_log_title
import com.metrolist.shared.generated.resources.export_logs
import com.metrolist.shared.youtube.playback.PlaybackEvent
import com.metrolist.shared.youtube.playback.PlaybackEventLevel
import com.metrolist.shared.youtube.playback.PlaybackEventLog
import org.jetbrains.compose.resources.stringResource

private enum class PlaybackLogFilter {
    ALL,
    WARNINGS,
    ERRORS,
}

@Composable
fun PlaybackEventLogSection(
    formatTimestamp: (Long) -> String,
    onExport: (() -> Unit)? = null,
    onCopy: () -> Unit,
    onClear: () -> Unit,
    statusMessage: String? = null,
    modifier: Modifier = Modifier,
) {
    val events by PlaybackEventLog.events.collectAsState()
    var filter by remember { mutableStateOf(PlaybackLogFilter.ALL) }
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

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = stringResource(Res.string.devtools_playback_log_title),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, top = 24.dp, end = 32.dp, bottom = 4.dp),
        )
        Text(
            text = stringResource(Res.string.devtools_playback_log_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 24.dp, bottom = 12.dp),
        )
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(Res.string.devtools_playback_log_count, events.size),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = filter == PlaybackLogFilter.ALL,
                    onClick = { filter = PlaybackLogFilter.ALL },
                    label = { Text(stringResource(Res.string.devtools_playback_log_filter_all)) },
                )
                FilterChip(
                    selected = filter == PlaybackLogFilter.WARNINGS,
                    onClick = { filter = PlaybackLogFilter.WARNINGS },
                    label = { Text(stringResource(Res.string.devtools_playback_log_filter_warnings)) },
                )
                FilterChip(
                    selected = filter == PlaybackLogFilter.ERRORS,
                    onClick = { filter = PlaybackLogFilter.ERRORS },
                    label = { Text(stringResource(Res.string.devtools_playback_log_filter_errors)) },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onExport != null) {
                    Button(
                        onClick = onExport,
                        enabled = events.isNotEmpty(),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(Res.string.export_logs))
                    }
                }
                OutlinedButton(
                    onClick = onCopy,
                    enabled = events.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(Res.string.copy))
                }
                OutlinedButton(
                    onClick = onClear,
                    enabled = events.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(Res.string.clear))
                }
            }
            statusMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth().height(360.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                if (visible.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.devtools_playback_log_empty),
                        modifier = Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        items(visible, key = PlaybackEvent::id) { event ->
                            PlaybackEventRow(event, formatTimestamp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaybackEventRow(
    event: PlaybackEvent,
    formatTimestamp: (Long) -> String,
) {
    val color =
        when (event.level) {
            PlaybackEventLevel.ERROR -> MaterialTheme.colorScheme.error
            PlaybackEventLevel.WARN -> MaterialTheme.colorScheme.tertiary
            PlaybackEventLevel.INFO -> MaterialTheme.colorScheme.onSurface
            PlaybackEventLevel.DEBUG -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "${formatTimestamp(event.timestampMs)}  ${event.level.name}  ${event.kind.name}",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = color,
        )
        Text(
            text = event.message,
            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurface,
        )
        val meta =
            listOfNotNull(
                event.videoId?.let { "videoId=$it" },
                event.clientName?.let { "client=$it" },
                event.profileId?.let { "profile=$it" },
            ).joinToString("  ")
        if (meta.isNotBlank()) {
            Text(
                text = meta,
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        val detailsLimit =
            if (event.level >= PlaybackEventLevel.WARN) {
                16
            } else {
                8
            }
        event.detailPreviewLines(detailsLimit).forEach { line ->
            Text(
                text = line.trimStart(),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
