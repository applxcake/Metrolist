/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.playback.queues

import androidx.media3.common.MediaItem
import com.metrolist.music.extensions.toMediaItem
import com.metrolist.music.models.MediaMetadata
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import kotlinx.coroutines.Dispatchers.IO
import kotlinx.coroutines.withContext

/**
 * YouTube playlist queue implementation.
 *
 * Note: This is a stub implementation. The full implementation requires
 * integration with YouTube Music API from the shared module.
 */
class YouTubePlaylistQueue(
    private val playlistId: String,
    private val playlistTitle: String? = null,
    private val initialSongs: List<SongItem> = emptyList(),
    private val initialContinuation: String? = null,
    private val startIndex: Int = 0,
    override val preloadItem: MediaMetadata? = null,
) : Queue {
    private var continuation: String? = initialContinuation
    private var retryCount = 0
    private val maxRetries = 3

    override suspend fun getInitialStatus(): Queue.Status =
        withContext(IO) {
            if (initialSongs.isNotEmpty()) {
                Queue.Status(
                    title = playlistTitle,
                    items = initialSongs.map { it.toMediaItem() },
                    mediaItemIndex = startIndex,
                )
            } else {
                try {
                    val data = GlobalYouTubeRepository.instance.getPlaylist(playlistId)
                    val allItems = data.values.flatten()
                    val fetchedSongs = allItems.filterIsInstance<SongItem>()
                    Queue.Status(
                        title = playlistTitle,
                        items = fetchedSongs.map { it.toMediaItem() },
                        mediaItemIndex = startIndex,
                    )
                } catch (e: Exception) {
                    Queue.Status(
                        title = playlistTitle,
                        items = emptyList(),
                        mediaItemIndex = startIndex,
                    )
                }
            }
        }

    override fun hasNextPage(): Boolean = continuation != null

    override suspend fun nextPage(): List<MediaItem> {
        return withContext(IO) {
            val currentContinuation = continuation ?: return@withContext emptyList()
            var lastException: Throwable? = null

            for (attempt in 0..maxRetries) {
                try {
                    // TODO: Integrate with YouTubeMusicApi for playlist continuation
                    continuation = null
                    retryCount = 0
                    return@withContext emptyList()
                } catch (e: Exception) {
                    lastException = e
                    retryCount++
                    if (retryCount >= maxRetries) {
                        continuation = null
                    }
                }
            }
            throw lastException ?: Exception("Failed to get next page")
        }
    }
}
