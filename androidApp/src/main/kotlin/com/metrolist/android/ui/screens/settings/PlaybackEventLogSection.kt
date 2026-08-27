package com.metrolist.android.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.metrolist.android.R
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.shared.youtube.playback.PlaybackEvent
import com.metrolist.shared.youtube.playback.PlaybackEventLevel
import com.metrolist.shared.youtube.playback.PlaybackEventLog
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PlaybackLogFilter {
    ALL,
    WARNINGS,
    ERRORS,
}

@Composable
fun PlaybackEventLogSection() {
    val context = LocalContext.current
    val events by PlaybackEventLog.events.collectAsState()
    val logClearedMessage = stringResource(R.string.devtools_playback_log_cleared)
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

    SettingsSubScreenGroup(
        title = stringResource(R.string.devtools_playback_log_title),
        description = stringResource(R.string.devtools_playback_log_description),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.devtools_playback_log_count, events.size),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilterChip(
                    selected = filter == PlaybackLogFilter.ALL,
                    onClick = { filter = PlaybackLogFilter.ALL },
                    label = { Text(stringResource(R.string.devtools_playback_log_filter_all)) },
                )
                FilterChip(
                    selected = filter == PlaybackLogFilter.WARNINGS,
                    onClick = { filter = PlaybackLogFilter.WARNINGS },
                    label = { Text(stringResource(R.string.devtools_playback_log_filter_warnings)) },
                )
                FilterChip(
                    selected = filter == PlaybackLogFilter.ERRORS,
                    onClick = { filter = PlaybackLogFilter.ERRORS },
                    label = { Text(stringResource(R.string.devtools_playback_log_filter_errors)) },
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = { exportPlaybackLog(context) },
                    enabled = events.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.devtools_playback_log_export))
                }
                OutlinedButton(
                    onClick = { copyPlaybackLog(context) },
                    enabled = events.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.copy))
                }
                OutlinedButton(
                    onClick = {
                        PlaybackEventLog.clear()
                        Toast.makeText(context, logClearedMessage, Toast.LENGTH_SHORT).show()
                    },
                    enabled = events.isNotEmpty(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(R.string.clear))
                }
            }
            Surface(
                modifier = Modifier.fillMaxWidth().height(360.dp),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
            ) {
                if (visible.isEmpty()) {
                    Text(
                        text = stringResource(R.string.devtools_playback_log_empty),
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
                            PlaybackEventRow(event)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlaybackEventRow(event: PlaybackEvent) {
    val color =
        when (event.level) {
            PlaybackEventLevel.ERROR -> MaterialTheme.colorScheme.error
            PlaybackEventLevel.WARN -> MaterialTheme.colorScheme.tertiary
            PlaybackEventLevel.INFO -> MaterialTheme.colorScheme.onSurface
            PlaybackEventLevel.DEBUG -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    val time =
        remember(event.timestampMs) {
            SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(event.timestampMs))
        }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "$time  ${event.level.name}  ${event.kind.name}",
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
        val detailsLimit = if (event.level >= PlaybackEventLevel.WARN) 16 else 8
        event.detailPreviewLines(detailsLimit).forEach { line ->
            Text(
                text = line.trimStart(),
                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun copyPlaybackLog(context: Context) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(
        ClipData.newPlainText(
            context.getString(R.string.devtools_playback_log_title),
            PlaybackEventLog.exportText(maxEvents = MAX_CLIPBOARD_EVENTS, maxChars = MAX_CLIPBOARD_CHARS),
        ),
    )
    Toast.makeText(context, context.getString(R.string.copied), Toast.LENGTH_SHORT).show()
}

private fun exportPlaybackLog(context: Context) {
    try {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val dir = File(context.cacheDir, "playback_logs").apply { mkdirs() }
        val file = File(dir, "metrolist-playback-$timestamp.txt")
        file.writeText(PlaybackEventLog.exportText())
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent =
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.devtools_playback_log_share_title))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        context.startActivitySafely(
            Intent.createChooser(shareIntent, context.getString(R.string.devtools_playback_log_share_title)),
        )
    } catch (_: Exception) {
        Toast.makeText(context, context.getString(R.string.devtools_playback_log_export_failed), Toast.LENGTH_SHORT).show()
    }
}

private const val MAX_CLIPBOARD_EVENTS = 300
private const val MAX_CLIPBOARD_CHARS = 300_000
