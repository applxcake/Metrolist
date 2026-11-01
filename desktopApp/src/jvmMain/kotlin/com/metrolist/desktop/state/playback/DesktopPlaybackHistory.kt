package com.metrolist.desktop.state.playback

import com.metrolist.desktop.history.HistoryRepository
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Qualifies completed listening time independently of queue changes and RPC reporting. */
internal class DesktopPlaybackHistory(
    private val nowMs: () -> Long = System::currentTimeMillis,
    private val record: suspend (SongItem, Long) -> Unit = { song, playTimeMs ->
        HistoryRepository.recordPlay(song, playTimeMs = playTimeMs)
    },
) {
    var currentSongId: String? = null
        private set
    var currentSong: SongItem? = null
        private set
    private var startedAtMs = 0L
    private var playedMs = 0L
    private var playing = false

    fun elapsedMs(): Long? =
        currentSongId?.let {
            playedMs + if (playing) (nowMs() - startedAtMs).coerceAtLeast(0L) else 0L
        }

    fun onPlayingChanged(isPlaying: Boolean) {
        if (playing == isPlaying) return
        if (isPlaying) {
            playing = true
            startedAtMs = nowMs()
        } else {
            if (playing) playedMs += (nowMs() - startedAtMs).coerceAtLeast(0L)
            playing = false
        }
    }

    fun reset(
        songId: String?,
        song: SongItem?,
    ) {
        currentSongId = songId
        currentSong = song
        startedAtMs = 0L
        playedMs = 0L
        playing = false
    }

    fun updateMetadata(song: SongItem) {
        if (song.id == currentSongId) currentSong = song
    }

    fun restart(
        song: SongItem,
        isPlaying: Boolean,
    ): Pair<SongItem, Long>? {
        val previous = currentSong?.let { it to (elapsedMs() ?: 0L) }
        reset(song.id, song)
        onPlayingChanged(isPlaying)
        return previous
    }

    suspend fun recordPreviousSong(
        song: SongItem?,
        elapsedMs: Long,
        reportingEnabled: Boolean,
        minDurationMs: Long,
        pauseHistory: Boolean,
    ) {
        val playedSong = song ?: return
        if (!reportingEnabled || elapsedMs < minDurationMs || pauseHistory) return
        Logger.i("DeviceConnectReporting", "local-history attempt")
        try {
            withContext(Dispatchers.IO) { record(playedSong, elapsedMs) }
            Logger.i("DeviceConnectReporting", "local-history outcome=success")
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Logger.w("DeviceConnectReporting", "local-history outcome=failure type=${error::class.simpleName}")
            throw error
        }
    }
}
