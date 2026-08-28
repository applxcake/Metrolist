package com.metrolist.android.ui.menu

import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.metrolist.android.R
import com.metrolist.android.playback.AudioCacheManager
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.ui.menu.loadMediaItemSongs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.compose.koinInject

internal class MediaDownloadAction(
    val isDownloaded: Boolean,
    val invoke: () -> Unit,
)

@Composable
internal fun rememberMediaDownloadAction(
    item: YTItem,
    onDownload: (() -> Unit)? = null,
    loadSongs: suspend () -> List<SongItem> = { loadMediaItemSongs(item) },
): MediaDownloadAction {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val database: MusicDatabase = koinInject()
    val downloadManager: SongDownloadManager = koinInject()
    val audioCacheManager: AudioCacheManager = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    var refreshKey by remember { mutableIntStateOf(0) }
    var downloadedIds by remember(item.id) { mutableStateOf(emptyList<String>()) }

    LaunchedEffect(item.id, refreshKey) {
        val songs = runCatching { loadSongs() }.getOrDefault(emptyList())
        downloadedIds =
            withContext(Dispatchers.IO) {
                songs.mapNotNull { song ->
                    song.id.takeIf { database.dao().cachedAudio(it)?.kind == KIND_DOWNLOAD }
                }
            }
    }

    return MediaDownloadAction(downloadedIds.isNotEmpty()) {
        if (downloadedIds.isNotEmpty()) {
            scope.launch {
                val removed = downloadedIds.count { audioCacheManager.removeDownload(it) }
                Toast
                    .makeText(
                        context,
                        resources.getQuantityString(R.plurals.removed_downloads, removed, removed),
                        Toast.LENGTH_SHORT,
                    ).show()
                refreshKey++
            }
        } else {
            requireDownloadNotifications {
                if (onDownload != null) {
                    onDownload()
                } else {
                    scope.launch {
                        val count = downloadManager.downloadAll(loadSongs())
                        Toast
                            .makeText(
                                context,
                                resources.getQuantityString(R.plurals.queued_downloads, count, count),
                                Toast.LENGTH_SHORT,
                            ).show()
                        refreshKey++
                    }
                }
            }
        }
    }
}
