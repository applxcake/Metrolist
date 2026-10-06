package com.metrolist.android.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.metrolist.android.R
import com.metrolist.android.playback.DownloadQueueState
import com.metrolist.android.playback.DownloadRequest
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.playback.isRunnable
import com.metrolist.android.ui.screens.settings.SettingsSubScreen
import com.metrolist.android.ui.utils.formatFileSize
import com.metrolist.shared.ui.icons.MetrolistIcons
import org.koin.compose.koinInject
import java.text.NumberFormat

@Composable
fun DownloadsScreen(onNavigateBack: () -> Unit) {
    val manager: SongDownloadManager = koinInject()
    val requests by manager.requests.collectAsStateWithLifecycle()
    val visible = requests.filterNot { it.state == DownloadQueueState.CANCELLED }
    SettingsSubScreen(
        title = stringResource(R.string.downloads),
        onNavigateBack = onNavigateBack,
        contentScrollable = false,
        actions = {
            if (visible.any { it.state.isRunnable }) {
                IconButton(onClick = manager::pauseAll) {
                    Icon(MetrolistIcons.Filled.Pause, stringResource(R.string.download_pause_all))
                }
            }
            if (visible.any { it.state == DownloadQueueState.PAUSED }) {
                IconButton(onClick = manager::resumeAll) {
                    Icon(MetrolistIcons.Filled.PlayArrow, stringResource(R.string.download_resume_all))
                }
            }
            if (visible.any { it.state.isRunnable || it.state == DownloadQueueState.PAUSED }) {
                IconButton(onClick = manager::cancelAll) {
                    Icon(MetrolistIcons.Default.Close, stringResource(R.string.download_cancel_all))
                }
            }
        },
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (visible.isEmpty()) {
                item { Text(stringResource(R.string.nothing_to_show), modifier = Modifier.padding(16.dp)) }
            }
            items(visible, key = { it.song.id }) { request ->
                DownloadRow(request, manager)
            }
        }
    }
}

@Composable
private fun DownloadRow(
    request: DownloadRequest,
    manager: SongDownloadManager,
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(request.song.title, style = MaterialTheme.typography.titleMedium)
            Text(request.song.artists.joinToString { it.name }, style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(
                    when (request.state) {
                        DownloadQueueState.RUNNING -> R.string.downloading
                        DownloadQueueState.QUEUED -> R.string.queued
                        DownloadQueueState.PAUSED -> R.string.download_notification_paused
                        DownloadQueueState.FAILED -> R.string.error
                        DownloadQueueState.COMPLETED -> R.string.downloads_completed
                        DownloadQueueState.CANCELLED -> R.string.cancel
                    },
                ),
                color =
                    if (request.state ==
                        DownloadQueueState.FAILED
                    ) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
            )
            if (request.state == DownloadQueueState.RUNNING || request.state == DownloadQueueState.PAUSED) {
                val progress = request.totalBytes?.takeIf { it > 0 }?.let { (request.downloadedBytes.toFloat() / it).coerceIn(0f, 1f) }
                if (progress == null && request.state == DownloadQueueState.RUNNING) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                } else if (progress != null) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(formatFileSize(request.downloadedBytes), style = MaterialTheme.typography.bodySmall)
                    if (progress !=
                        null
                    ) {
                        Text(NumberFormat.getPercentInstance().format(progress), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                when (request.state) {
                    DownloadQueueState.RUNNING, DownloadQueueState.QUEUED -> {
                        TextButton(onClick = { manager.pause(request.song.id) }) { Text(stringResource(R.string.pause)) }
                    }

                    DownloadQueueState.PAUSED -> {
                        TextButton(onClick = { manager.resume(request.song.id) }) { Text(stringResource(R.string.continue_action)) }
                    }

                    DownloadQueueState.FAILED -> {
                        TextButton(onClick = { manager.retryFailed(request.song.id) }) { Text(stringResource(R.string.retry)) }
                    }

                    else -> {}
                }
                if (request.state != DownloadQueueState.COMPLETED) {
                    TextButton(onClick = { manager.cancel(request.song) }) { Text(stringResource(R.string.cancel)) }
                }
            }
        }
    }
}
