/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.youtube.extraction.models.toContentHints
import com.metrolist.shared.youtube.playback.AudioQuality
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import timber.log.Timber

class SongDownloadManager(
    private val audioCacheManager: AudioCacheManager,
) {
    private val semaphore = Semaphore(3)
    private val activeDownloads = mutableSetOf<String>()

    suspend fun download(song: SongItem): Boolean =
        withContext(Dispatchers.IO) {
            if (song.id.isBlank()) return@withContext false
            synchronized(activeDownloads) {
                if (!activeDownloads.add(song.id)) return@withContext true
            }

            try {
                semaphore.withPermit {
                    val resource = resolvePlaybackResource(song) ?: return@withPermit false
                    audioCacheManager.downloadSong(song, resource)
                    true
                }
            } catch (e: Exception) {
                Timber.tag(TAG).w(e, "download failed songId=%s", song.id)
                false
            } finally {
                synchronized(activeDownloads) {
                    activeDownloads.remove(song.id)
                }
            }
        }

    suspend fun downloadAll(songs: List<SongItem>): Int =
        withContext(Dispatchers.IO) {
            var completed = 0
            songs.distinctBy { it.id }.forEach { song ->
                if (download(song)) completed += 1
            }
            completed
        }

    suspend fun downloadAlbum(albumId: String): Int =
        withContext(Dispatchers.IO) {
            val songs = GlobalYouTubeRepository.instance.getAlbum(albumId)?.songs ?: emptyList()
            downloadAll(songs)
        }

    suspend fun downloadPlaylist(playlistId: String): Int =
        withContext(Dispatchers.IO) {
            val data = GlobalYouTubeRepository.instance.getPlaylist(playlistId)
            downloadAll(data.values.flatten().filterIsInstance<SongItem>())
        }

    private suspend fun resolvePlaybackResource(song: SongItem): PlaybackResource? {
        val resolver = GlobalYouTubeRepository.streamResolver
        if (resolver != null) {
            return resolver.resolve(song.id, song.toContentHints(), resolveAudioQuality())
        }

        return GlobalYouTubeRepository.instance.getStreamUrl(song.id)?.let { url ->
            PlaybackResource(
                videoId = song.id,
                url = url,
                headers = emptyMap(),
                loudnessDb = null,
                expiresAt = null,
            )
        }
    }

    private fun resolveAudioQuality(): AudioQuality =
        try {
            AudioQuality.valueOf(Settings.shared.audioQuality)
        } catch (_: Exception) {
            AudioQuality.AUTO
        }

    companion object {
        private const val TAG = "SongDownloadManager"
    }
}
