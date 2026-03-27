/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.playback.queues

import androidx.media3.common.MediaItem
import com.metrolist.music.extensions.toMediaItem
import com.metrolist.music.models.MediaMetadata
import com.metrolist.music.playback.queues.RadioEndpoint
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext

/**
 * YouTube album radio queue implementation.
 *
 * Note: This is a stub implementation. The full implementation requires
 * integration with YouTube Music API from the shared module.
 */
class YouTubeAlbumRadio(
    private var playlistId: String,
) : Queue {
    override val preloadItem: MediaMetadata? = null

    private val endpoint: RadioEndpoint
        get() = RadioEndpoint(playlistId = playlistId)

    private var albumSongCount = 0
    private var continuation: String? = null
    private var firstTimeLoaded: Boolean = false

    override suspend fun getInitialStatus(): Queue.Status =
        withContext(IO) {
            // TODO: Integrate with YouTubeMusicApi to fetch album songs
            Queue.Status(
                title = "",
                items = emptyList(),
                mediaItemIndex = 0,
            )
        }

    override fun hasNextPage(): Boolean = !firstTimeLoaded || continuation != null

    override suspend fun nextPage(): List<MediaItem> =
        withContext(IO) {
            // TODO: Integrate with YouTubeMusicApi for radio continuation
            if (!firstTimeLoaded) {
                firstTimeLoaded = true
            }
            emptyList()
        }
}
