package com.metrolist.android.ui.menu

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.Playlist
import com.metrolist.shared.db.preserveKnownPlaylistEditability
import com.metrolist.shared.db.syncRemotePlaylists
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun rememberEditablePlaylists(database: MusicDatabase): List<Playlist> {
    val playlists by database.dao().editablePlaylistsByCreateDateAsc().collectAsState(initial = emptyList())
    LaunchedEffect(database) {
        withContext(Dispatchers.IO) {
            try {
                val result = GlobalYouTubeRepository.instance.getUserPlaylistsResult()
                val playlists =
                    database
                        .preserveKnownPlaylistEditability(result.items, result.unresolvedPlaylistEditabilityIds)
                        .filterIsInstance<PlaylistItem>()
                database.syncRemotePlaylists(playlists)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }
    return playlists
}
