package com.metrolist.shared.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.auto_download_on_like
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.clear_all_downloads
import com.metrolist.shared.generated.resources.clear_all_downloads_dialog
import com.metrolist.shared.generated.resources.clear_song_cache
import com.metrolist.shared.generated.resources.clear_song_cache_dialog
import com.metrolist.shared.generated.resources.current_usage_with_values
import com.metrolist.shared.generated.resources.default_app_storage
import com.metrolist.shared.generated.resources.disable
import com.metrolist.shared.generated.resources.downloads_storage
import com.metrolist.shared.generated.resources.enable_song_cache
import com.metrolist.shared.generated.resources.enable_song_cache_desc
import com.metrolist.shared.generated.resources.limit_with_value
import com.metrolist.shared.generated.resources.settings_storage_used
import com.metrolist.shared.generated.resources.song_cache
import com.metrolist.shared.generated.resources.storage_in_total
import com.metrolist.shared.generated.resources.unlimited
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.storage.IosAudioDownloadManager
import com.metrolist.shared.storage.IosStorageUsage
import com.metrolist.shared.utils.formatFileSize
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Suppress("FunctionName")
@Composable
fun IosStorageSettingsPage(
    manager: IosAudioDownloadManager,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var usage by remember { mutableStateOf(IosStorageUsage(0L, 0L)) }
    var maxCacheMb by remember { mutableIntStateOf(Settings.shared.maxSongCacheSize) }
    var cacheEnabled by remember { mutableStateOf(Settings.shared.songCacheEnabled) }
    var autoDownloadOnLike by remember { mutableStateOf(Settings.shared.autoDownloadOnLike) }
    var showClearCacheDialog by remember { mutableStateOf(false) }
    var showClearDownloadsDialog by remember { mutableStateOf(false) }
    val cacheLimits = remember { listOf(0, 128, 256, 512, 1024, 2048, 4096, 8192, -1) }

    suspend fun refreshUsage() {
        usage = manager.storageUsage()
    }

    LaunchedEffect(manager) {
        while (true) {
            refreshUsage()
            delay(2_000)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.downloads_storage), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(Res.string.default_app_storage),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(Res.string.settings_storage_used, formatFileSize(usage.downloadBytes)),
                style = MaterialTheme.typography.bodyMedium,
            )
            Button(onClick = { showClearDownloadsDialog = true }) {
                Text(stringResource(Res.string.clear_all_downloads))
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(Res.string.song_cache), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(Res.string.settings_storage_used, formatFileSize(usage.cacheBytes)),
                style = MaterialTheme.typography.bodyMedium,
            )
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(Res.string.enable_song_cache))
                    Text(
                        stringResource(Res.string.enable_song_cache_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = cacheEnabled,
                    onCheckedChange = {
                        cacheEnabled = it
                        Settings.shared.songCacheEnabled = it
                    },
                )
            }
            val cacheLimit =
                when (maxCacheMb) {
                    -1 -> stringResource(Res.string.unlimited)
                    0 -> stringResource(Res.string.disable)
                    else -> formatFileSize(maxCacheMb.toLong() * 1_048_576L)
                }
            Text(stringResource(Res.string.limit_with_value, cacheLimit), style = MaterialTheme.typography.bodyMedium)
            Text(
                stringResource(Res.string.current_usage_with_values, formatFileSize(usage.cacheBytes), cacheLimit),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val selectedLimit = cacheLimits.indexOf(maxCacheMb).coerceAtLeast(0)
            Slider(
                value = selectedLimit.toFloat(),
                onValueChange = { value ->
                    val next = cacheLimits[value.roundToInt().coerceIn(cacheLimits.indices)]
                    maxCacheMb = next
                    Settings.shared.maxSongCacheSize = next
                },
                onValueChangeFinished = { scope.launch { manager.enforceCacheLimit() } },
                valueRange = 0f..(cacheLimits.lastIndex).toFloat(),
                steps = cacheLimits.size - 2,
            )
            Button(onClick = { showClearCacheDialog = true }) {
                Text(stringResource(Res.string.clear_song_cache))
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.auto_download_on_like), modifier = Modifier.weight(1f))
            Switch(
                checked = autoDownloadOnLike,
                onCheckedChange = {
                    autoDownloadOnLike = it
                    Settings.shared.autoDownloadOnLike = it
                },
            )
        }

        Text(
            stringResource(Res.string.storage_in_total, formatFileSize(usage.totalBytes)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    if (showClearCacheDialog) {
        AlertDialog(
            onDismissRequest = { showClearCacheDialog = false },
            title = { Text(stringResource(Res.string.clear_song_cache)) },
            text = { Text(stringResource(Res.string.clear_song_cache_dialog)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearCacheDialog = false
                        scope.launch {
                            manager.clearCache()
                            refreshUsage()
                        }
                    },
                ) { Text(stringResource(Res.string.clear_song_cache)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearCacheDialog = false }) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }

    if (showClearDownloadsDialog) {
        AlertDialog(
            onDismissRequest = { showClearDownloadsDialog = false },
            title = { Text(stringResource(Res.string.clear_all_downloads)) },
            text = { Text(stringResource(Res.string.clear_all_downloads_dialog)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDownloadsDialog = false
                        scope.launch {
                            manager.clearDownloads()
                            refreshUsage()
                        }
                    },
                ) { Text(stringResource(Res.string.clear_all_downloads)) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDownloadsDialog = false }) { Text(stringResource(Res.string.cancel)) }
            },
        )
    }
}
