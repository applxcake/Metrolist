package com.metrolist.android.ui.menu

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.metrolist.android.R
import com.metrolist.android.ui.component.Material3MenuGroup
import com.metrolist.android.ui.component.Material3MenuItemData
import com.metrolist.android.utils.startActivitySafely
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.utils.csvCell
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun CollectionExportDialog(
    title: String,
    onDismiss: () -> Unit,
    loadSongs: suspend () -> List<SongItem>,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var format by remember { mutableStateOf(ExportFormat.CSV) }
    var exporting by remember { mutableStateOf(false) }

    val saveLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(format.mimeType)) { uri ->
            if (uri == null) return@rememberLauncherForActivityResult
            scope.launch {
                exporting = true
                val success =
                    runCatching {
                        val songs = loadSongs()
                        val text = withContext(Dispatchers.Default) { format.render(songs) }
                        withContext(Dispatchers.IO) {
                            context.contentResolver
                                .openOutputStream(uri)
                                ?.bufferedWriter()
                                ?.use { it.write(text) }
                                ?: error("Could not open export file")
                        }
                    }.isSuccess
                exporting = false
                Toast
                    .makeText(
                        context,
                        resources.getString(if (success) R.string.export_saved else R.string.export_failed),
                        Toast.LENGTH_SHORT,
                    ).show()
                if (success) onDismiss()
            }
        }

    fun shareExport() {
        scope.launch {
            exporting = true
            val text = runCatching { format.render(loadSongs()) }.getOrNull()
            exporting = false
            if (text == null) {
                Toast.makeText(context, resources.getString(R.string.export_failed), Toast.LENGTH_SHORT).show()
                return@launch
            }
            val intent =
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, title)
                    putExtra(Intent.EXTRA_TEXT, text)
                }
            context.startActivitySafely(
                Intent.createChooser(intent, resources.getString(R.string.share_export)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
            )
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.export_collection, title)) },
        text = {
            Material3MenuGroup(
                items =
                    ExportFormat.entries.map { option ->
                        Material3MenuItemData(
                            title = { Text(stringResource(option.labelRes)) },
                            description = { Text(stringResource(option.descriptionRes)) },
                            trailingContent = {
                                RadioButton(selected = format == option, onClick = null)
                            },
                            onClick = { format = option },
                        )
                    },
            )
        },
        confirmButton = {
            Row {
                TextButton(enabled = !exporting, onClick = ::shareExport) { Text(stringResource(R.string.share)) }
                Spacer(Modifier.width(4.dp))
                TextButton(
                    enabled = !exporting,
                    onClick = {
                        saveLauncher.launch("${title.toSafeFilename()}.${format.extension}")
                    },
                ) { Text(stringResource(R.string.save)) }
            }
        },
        dismissButton = { TextButton(enabled = !exporting, onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

private enum class ExportFormat(
    val labelRes: Int,
    val descriptionRes: Int,
    val extension: String,
    val mimeType: String,
) {
    CSV(R.string.export_format_csv, R.string.export_format_csv_description, "csv", "text/csv"),
    M3U(R.string.export_format_m3u, R.string.export_format_m3u_description, "m3u", "audio/x-mpegurl"),
    ;

    fun render(songs: List<SongItem>): String =
        when (this) {
            CSV -> {
                buildString {
                    appendLine("Title,Artist,Album,URL")
                    songs.forEach { song ->
                        appendLine(
                            listOf(
                                song.title,
                                song.artists.joinToString(", ") { it.name },
                                song.album?.name.orEmpty(),
                                "https://music.youtube.com/watch?v=${song.id}",
                            ).joinToString(",", transform = ::csvCell),
                        )
                    }
                }
            }

            M3U -> {
                buildString {
                    appendLine("#EXTM3U")
                    songs.forEach { song ->
                        appendLine("#EXTINF:${song.duration ?: -1},${song.artists.joinToString(", ") { it.name }} - ${song.title}")
                        appendLine("https://music.youtube.com/watch?v=${song.id}")
                    }
                }
            }
        }
}

private fun String.toSafeFilename(): String = replace(Regex("[^A-Za-z0-9._ -]"), "_").trim().ifBlank { "playlist" }
