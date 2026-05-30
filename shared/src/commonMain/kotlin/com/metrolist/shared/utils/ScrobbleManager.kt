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
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.min

class ScrobbleManager(
    private val scope: CoroutineScope,
    var minSongDuration: Int = 30,
    var scrobbleDelayPercent: Float = 0.5f,
    var scrobbleDelaySeconds: Int = 180,
) {
    private var scrobbleJob: Job? = null
    private var scrobbleRemainingMillis: Long = 0L
    private var scrobbleTimerStartedAt: Long = 0L
    private var songStartedAt: Long = 0L
    private var songStarted = false
    var useNowPlaying = true

    fun onSongStart(song: SongItem?) {
        if (song == null) return
        songStartedAt = currentTimeMillis() / 1000
        songStarted = true
        startScrobbleTimer(song)
        if (useNowPlaying && Settings.shared.lastFmEnabled && LastFM.sessionKey != null) {
            updateNowPlaying(song)
        }
    }

    fun onSongResume(song: SongItem) {
        resumeScrobbleTimer(song)
    }

    fun onSongPause() {
        pauseScrobbleTimer()
    }

    fun onSongStop() {
        stopScrobbleTimer()
        songStarted = false
    }

    private fun startScrobbleTimer(song: SongItem) {
        scrobbleJob?.cancel()
        val duration = song.duration ?: 0L

        if (duration <= minSongDuration) return

        val threshold = duration * 1000L * scrobbleDelayPercent
        scrobbleRemainingMillis = min(threshold.toLong(), scrobbleDelaySeconds * 1000L)

        if (scrobbleRemainingMillis <= 0) {
            scrobbleSong(song)
            return
        }
        scrobbleTimerStartedAt = currentTimeMillis()
        scrobbleJob =
            scope.launch {
                delay(scrobbleRemainingMillis)
                scrobbleSong(song)
                scrobbleJob = null
            }
    }

    private fun pauseScrobbleTimer() {
        scrobbleJob?.cancel()
        if (scrobbleTimerStartedAt != 0L) {
            val elapsed = currentTimeMillis() - scrobbleTimerStartedAt
            scrobbleRemainingMillis -= elapsed
            if (scrobbleRemainingMillis < 0) scrobbleRemainingMillis = 0
            scrobbleTimerStartedAt = 0L
        }
    }

    private fun resumeScrobbleTimer(song: SongItem) {
        if (scrobbleRemainingMillis <= 0) return
        scrobbleJob?.cancel()
        scrobbleTimerStartedAt = currentTimeMillis()
        scrobbleJob =
            scope.launch {
                delay(scrobbleRemainingMillis)
                scrobbleSong(song)
                scrobbleJob = null
            }
    }

    private fun stopScrobbleTimer() {
        scrobbleJob?.cancel()
        scrobbleJob = null
        scrobbleRemainingMillis = 0
    }

    private fun scrobbleSong(song: SongItem) {
        if (!Settings.shared.lastFmEnabled || LastFM.sessionKey == null) return

        scope.launch(Dispatchers.IO) {
            LastFM.scrobble(
                httpClient = GlobalInnerTube.client,
                artist = song.artists.joinToString { it.name },
                track = song.title,
                timestamp = songStartedAt,
                album = song.album?.name ?: song.title,
            )
        }
    }

    private fun updateNowPlaying(song: SongItem) {
        if (!Settings.shared.lastFmEnabled || LastFM.sessionKey == null) return

        scope.launch(Dispatchers.IO) {
            LastFM.updateNowPlaying(
                httpClient = GlobalInnerTube.client,
                artist = song.artists.joinToString { it.name },
                track = song.title,
                album = song.album?.name ?: song.title,
            )
        }
    }

    fun onPlayerStateChanged(
        isPlaying: Boolean,
        song: SongItem?,
    ) {
        if (song == null) {
            onSongStop()
            return
        }
        if (isPlaying) {
            if (!songStarted) {
                onSongStart(song)
            } else {
                onSongResume(song)
            }
        } else {
            onSongPause()
        }
    }

    private fun currentTimeMillis(): Long {
        // This should probably be in PlatformUtils.kt but for now let's define it here
        // or use Clock from kotlinx-datetime if available
        return com.metrolist.shared.utils.PlatformUtils.currentTimeMillis()
    }
}
