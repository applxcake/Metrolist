@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.metrolist.shared.ui.statistics

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.app_name
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.preview
import com.metrolist.shared.generated.resources.statistics
import com.metrolist.shared.generated.resources.statistics_share
import com.metrolist.shared.generated.resources.statistics_share_failed
import com.metrolist.shared.generated.resources.statistics_top_albums
import com.metrolist.shared.generated.resources.statistics_top_artists
import com.metrolist.shared.generated.resources.statistics_top_tracks
import com.metrolist.shared.ui.components.AlertDialog
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.screens.StatisticsUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun StatisticsShareDialog(
    state: StatisticsUiState,
    period: String,
    summary: String,
    exportLabel: String,
    onExport: suspend (ImageBitmap) -> Boolean,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val measurer = rememberTextMeasurer(cacheSize = 0)
    val direction = LocalLayoutDirection.current
    val appName = stringResource(Res.string.app_name)
    val title = stringResource(Res.string.statistics)
    val sections =
        listOf(
            stringResource(Res.string.statistics_top_tracks) to state.tracks,
            stringResource(Res.string.statistics_top_albums) to state.albums,
            stringResource(Res.string.statistics_top_artists) to state.artists,
        )
    var bitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(state, period, summary, appName, title, sections, direction) {
        bitmap = null
        failed = false
        try {
            bitmap =
                withContext(Dispatchers.Default) {
                    renderStatisticsImage(appName, title, period, summary, sections, measurer, direction)
                }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            failed = true
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = !busy, dismissOnClickOutside = !busy),
        title = { Text(stringResource(Res.string.statistics_share)) },
        text = {
            Column {
                bitmap?.let { image ->
                    Image(image, stringResource(Res.string.preview), Modifier.fillMaxWidth().heightIn(max = 480.dp))
                }
                if ((bitmap == null && !failed) || busy) ContainedLoadingIndicator()
                if (failed) Text(stringResource(Res.string.statistics_share_failed), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(Res.string.cancel))
            }
        },
        confirmButton = {
            TextButton(
                enabled = bitmap != null && !busy,
                shapes = ButtonDefaults.shapes(),
                onClick = {
                    val image = bitmap ?: return@TextButton
                    busy = true
                    failed = false
                    scope.launch {
                        try {
                            if (onExport(image)) onDismiss()
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            failed = true
                        } finally {
                            busy = false
                        }
                    }
                },
            ) { Text(exportLabel) }
        },
    )
}
