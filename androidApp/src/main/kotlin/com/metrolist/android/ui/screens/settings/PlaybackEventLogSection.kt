package com.metrolist.android.ui.screens.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import com.metrolist.android.R
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.shared.youtube.playback.PlaybackEventLog
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.metrolist.shared.ui.settings.PlaybackEventLogSection as SharedPlaybackEventLogSection

@Composable
fun PlaybackEventLogSection() {
    val context = LocalContext.current
    val logClearedMessage = stringResource(R.string.devtools_playback_log_cleared)
    SharedPlaybackEventLogSection(
        formatTimestamp = ::formatPlaybackTimestamp,
        onExport = { exportPlaybackLog(context) },
        onCopy = { copyPlaybackLog(context) },
        onClear = {
            PlaybackEventLog.clear()
            Toast.makeText(context, logClearedMessage, Toast.LENGTH_SHORT).show()
        },
    )
}

private fun formatPlaybackTimestamp(timestampMs: Long): String =
    SimpleDateFormat("HH:mm:ss.SSS", Locale.getDefault()).format(Date(timestampMs))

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
