/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.utils

import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalInnerTube
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min

class ScrobbleManager(
    private val scope: CoroutineScope,
) {
    var minSongDuration: Int by Settings.shared::lastFmMinDuration
    var scrobbleDelayPercent: Float by Settings.shared::lastFmDelayPercent
    var scrobbleDelaySeconds: Int by Settings.shared::lastFmMaxDelay
    private var scrobbleJob: Job? = null
    private var totalPlayedMs: Long = 0L
    private var lastUpdateMs: Long = 0L
    private var currentSong: SongItem? = null
    private var isScrobbled = false
    private var songStartedAtTimestamp: Long = 0L
    
    var useNowPlaying = true

    fun onSongStart(song: SongItem?) {
        if (song == null) return
        if (currentSong?.id == song.id) return
        
        onSongStop()
        
        currentSong = song
        totalPlayedMs = 0L
        lastUpdateMs = getCurrentTimeMillis()
        isScrobbled = false
        songStartedAtTimestamp = getCurrentTimeMillis() / 1000
        
        if (useNowPlaying && Settings.shared.lastFmEnabled && LastFM.sessionKey != null) {
            updateNowPlaying(song)
        }
        
        startTicker()
    }

    fun onSongResume(song: SongItem) {
        if (currentSong?.id != song.id) {
            onSongStart(song)
            return
        }
        lastUpdateMs = getCurrentTimeMillis()
        startTicker()
    }

    fun onSongPause() {
        updatePlayedTime()
        scrobbleJob?.cancel()
    }

    fun onSongStop() {
        updatePlayedTime()
        checkScrobble()
        scrobbleJob?.cancel()
        scrobbleJob = null
        currentSong = null
        lastUpdateMs = 0L
    }

    private fun startTicker() {
        scrobbleJob?.cancel()
        scrobbleJob = scope.launch {
            while (true) {
                delay(1000)
                updatePlayedTime()
                checkScrobble()
                if (isScrobbled) break
            }
        }
    }

    private fun updatePlayedTime() {
        if (lastUpdateMs == 0L) return
        val now = getCurrentTimeMillis()
        totalPlayedMs += (now - lastUpdateMs).coerceAtLeast(0L)
        lastUpdateMs = now
    }

    private fun checkScrobble() {
        val song = currentSong ?: return
        if (isScrobbled) return
        
        val duration = song.duration ?: 0L
        if (duration < minSongDuration) return

        val thresholdMs = min(
            (duration * 1000 * scrobbleDelayPercent).toLong(),
            scrobbleDelaySeconds * 1000L
        )

        if (totalPlayedMs >= thresholdMs) {
            scrobbleSong(song)
        }
    }

    private fun scrobbleSong(song: SongItem) {
        if (!Settings.shared.lastFmEnabled || LastFM.sessionKey == null || isScrobbled) return
        isScrobbled = true
        
        val artist = song.artists.joinToString { it.name }
        val track = song.title
        val album = song.album?.name
        // YouTube Music SongItem's AlbumTiny doesn't have an artists list.
        // We use the first artist of the track as a proxy for album artist.
        val albumArtist = song.artists.firstOrNull()?.name
        val duration = song.duration
        val timestamp = songStartedAtTimestamp

        scope.launch(Dispatchers.IO) {
            try {
                LastFM.scrobble(
                    httpClient = GlobalInnerTube.client,
                    artist = artist,
                    track = track,
                    timestamp = timestamp,
                    album = album,
                    albumArtist = albumArtist,
                    duration = duration,
                )
                println("[ScrobbleManager] Scrobbled: ${song.title}")
            } catch (e: Exception) {
                println("[ScrobbleManager] Failed to scrobble: ${e.message}. Queuing for retry.")
                // In a real project, we'd have a common interface for persistence.
                // For now, let's try to find if we can use a platform-specific injector or just a global callback.
                onScrobbleFailed(track, artist, album, albumArtist, duration, timestamp)
            }
        }
    }

    // Callback to be implemented by platforms to handle persistence
    var onScrobbleFailed: (String, String, String?, String?, Long?, Long) -> Unit = { _, _, _, _, _, _ -> }

    private fun updateNowPlaying(song: SongItem) {
        if (!Settings.shared.lastFmEnabled || LastFM.sessionKey == null) return
        
        scope.launch(Dispatchers.IO) {
            try {
                LastFM.updateNowPlaying(
                    httpClient = GlobalInnerTube.client,
                    artist = song.artists.joinToString { it.name },
                    track = song.title,
                    album = song.album?.name,
                    albumArtist = song.artists.firstOrNull()?.name,
                    duration = song.duration,
                )
                println("[ScrobbleManager] Updated Now Playing: ${song.title}")
            } catch (e: Exception) {
                println("[ScrobbleManager] Failed to update now playing: ${e.message}")
            }
        }
    }

    fun onPlayerStateChanged(isPlaying: Boolean, song: SongItem?) {
        if (song == null) {
            onSongStop()
            return
        }
        
        if (isPlaying) {
            if (currentSong?.id != song.id) {
                onSongStart(song)
            } else {
                onSongResume(song)
            }
        } else {
            if (currentSong?.id == song.id) {
                onSongPause()
            } else {
                onSongStop()
            }
        }
    }
}
