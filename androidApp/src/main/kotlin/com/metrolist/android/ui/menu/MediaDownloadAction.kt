package com.metrolist.android.ui.menu

import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.metrolist.android.playback.AudioCacheManager
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.android.ui.download.rememberDownloadPermissionGate
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.cancel
import com.metrolist.shared.generated.resources.queued_downloads
import com.metrolist.shared.generated.resources.remove
import com.metrolist.shared.generated.resources.removed_downloads
import com.metrolist.shared.generated.resources.stored_remove_selected_message
import com.metrolist.shared.generated.resources.stored_remove_selected_title
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.ui.menu.loadMediaItemSongs
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

internal class MediaDownloadAction(
    val isDownloaded: Boolean,
    val invoke: () -> Unit,
    val isConfirming: () -> Boolean,
    val confirmationDialog: @Composable (onConfirmed: () -> Unit) -> Unit,
)

@Composable
internal fun rememberMediaDownloadAction(
    item: YTItem,
    onDownload: (() -> Unit)? = null,
    loadSongs: suspend () -> List<SongItem> = { loadMediaItemSongs(item) },
): MediaDownloadAction {
    val context = LocalContext.current
    val scope = LocalLifecycleOwner.current.lifecycleScope
    val database: MusicDatabase = koinInject()
    val downloadManager: SongDownloadManager = koinInject()
    val audioCacheManager: AudioCacheManager = koinInject()
    val requireDownloadNotifications = rememberDownloadPermissionGate()
    var refreshKey by remember { mutableIntStateOf(0) }

    val downloadedIds by remember(item.id) {
        database.dao().cachedAudioByKind(KIND_DOWNLOAD).map { entries ->
            entries.mapTo(mutableSetOf()) { it.songId }
        }
    }.collectAsState(initial = emptySet())

    val cachedSongIds by remember(item.id) {
        if (item is PlaylistItem) {
            database.dao().playlistSongs(item.id).map { songs ->
                songs.mapTo(mutableSetOf()) { it.map.songId }
            }
        } else {
            flowOf<Set<String>>(emptySet())
        }
    }.collectAsState(initial = emptySet())

    var songIds by remember(item.id) { mutableStateOf(emptySet<String>()) }
    var pendingRemovalIds by remember(item.id) { mutableStateOf<Set<String>?>(null) }

    LaunchedEffect(item.id, refreshKey) {
        val songs = runCatching { loadSongs() }.getOrDefault(emptyList())
        songIds = songs.mapTo(mutableSetOf()) { it.id }
    }

    val effectiveSongIds = songIds.ifEmpty { cachedSongIds }
    val allDownloaded = areAllSongsDownloaded(effectiveSongIds, downloadedIds)

    fun remove(ids: Set<String>) {
        if (item is PlaylistItem) downloadManager.stopTrackingPlaylist(item.id)
        scope.launch {
            val removed = removeMediaDownloads(ids, downloadedIds, audioCacheManager::removeDownload)
            Toast
                .makeText(
                    context,
                    getPluralString(Res.plurals.removed_downloads, removed, removed),
                    Toast.LENGTH_SHORT,
                ).show()
            refreshKey++
        }
    }

    return MediaDownloadAction(
        isDownloaded = allDownloaded,
        invoke = {
            if (allDownloaded) {
                val ids = effectiveSongIds intersect downloadedIds
                if (item is SongItem) remove(ids) else pendingRemovalIds = ids
            } else {
                requireDownloadNotifications {
                    if (item is PlaylistItem) downloadManager.trackPlaylist(item.id)
                    if (onDownload != null) {
                        onDownload()
                    } else {
                        scope.launch {
                            val count = downloadManager.downloadAll(loadSongs())
                            Toast
                                .makeText(
                                    context,
                                    getPluralString(Res.plurals.queued_downloads, count, count),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            refreshKey++
                        }
                    }
                }
            }
        },
        isConfirming = { pendingRemovalIds != null },
        confirmationDialog = { onConfirmed ->
            pendingRemovalIds?.let { ids ->
                AlertDialog(
                    onDismissRequest = { pendingRemovalIds = null },
                    title = { Text(pluralStringResource(Res.plurals.stored_remove_selected_title, ids.size, ids.size)) },
                    text = { Text(stringResource(Res.string.stored_remove_selected_message)) },
                    confirmButton = {
                        TextButton(onClick = {
                            pendingRemovalIds = null
                            remove(ids)
                            onConfirmed()
                        }) { Text(stringResource(Res.string.remove)) }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingRemovalIds = null }) { Text(stringResource(Res.string.cancel)) }
                    },
                )
            }
        },
    )
}

internal fun areAllSongsDownloaded(
    songIds: Set<String>,
    downloadedIds: Set<String>,
): Boolean = songIds.isNotEmpty() && downloadedIds.containsAll(songIds)

internal suspend fun removeMediaDownloads(
    songIds: Set<String>,
    downloadedIds: Set<String>,
    removeDownload: suspend (String) -> Boolean,
): Int = songIds.count { it in downloadedIds && removeDownload(it) }
