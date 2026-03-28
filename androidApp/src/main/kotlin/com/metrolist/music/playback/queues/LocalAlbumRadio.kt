/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.playback.queues

import androidx.media3.common.MediaItem
import com.metrolist.music.extensions.toMediaItem
import com.metrolist.music.models.MediaMetadata
import com.metrolist.music.playback.queues.RadioEndpoint
import com.metrolist.shared.db.entities.AlbumWithSongs
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext

/**
 * Local album radio queue implementation.
 *
 * Note: This is a stub implementation. The full implementation requires
 * integration with YouTube Music API from the shared module for fetching
 * related songs.
 */
class LocalAlbumRadio(
    private val albumWithSongs: AlbumWithSongs,
    private val startIndex: Int = 0,
) : Queue {
    override val preloadItem: MediaMetadata? = null

    private var playlistId: String = ""
    private val endpoint: RadioEndpoint
        get() = RadioEndpoint(playlistId = playlistId)

    private var continuation: String? = null
    private var firstTimeLoaded: Boolean = false

    override suspend fun getInitialStatus(): Queue.Status =
        withContext(IO) {
            Queue.Status(
                title = albumWithSongs.album.title,
                items = albumWithSongs.songs.map { it.toMediaItem() },
                mediaItemIndex = startIndex,
            )
        }

    override fun hasNextPage(): Boolean = !firstTimeLoaded || continuation != null

    override suspend fun nextPage(): List<MediaItem> =
        withContext(IO) {
            if (!firstTimeLoaded) {
                // TODO: Integrate with YouTubeMusicApi to fetch album info and get playlistId
                firstTimeLoaded = true
                return@withContext emptyList()
            }
            // TODO: Integrate with YouTubeMusicApi for radio continuation
            emptyList()
        }
}
