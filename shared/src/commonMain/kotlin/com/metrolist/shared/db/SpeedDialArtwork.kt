package com.metrolist.shared.db

import com.metrolist.shared.model.PlaylistItem
import kotlinx.coroutines.CancellationException

internal suspend fun MusicDatabase.refreshSpeedDialArtwork(loadPlaylist: suspend (String) -> PlaylistItem?) {
    val dao = speedDialDao()
    dao.getAllOnce().filter { it.type == "PLAYLIST" && !it.id.startsWith("MPSP") }.forEach { pin ->
        try {
            val thumbnail = loadPlaylist(pin.id)?.thumbnail?.takeIf(String::isNotBlank)
            if (thumbnail != null && thumbnail != pin.thumbnailUrl) dao.updatePlaylistThumbnail(pin.id, thumbnail)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // Keep the saved artwork when a playlist is unavailable or the device is offline.
        }
    }
}
