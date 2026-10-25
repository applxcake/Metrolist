package com.metrolist.android.playback

import com.metrolist.android.data.PlayHistoryRepository
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal class AndroidListeningHistory(
    private val player: AndroidPlaybackPlayer,
    private val scope: CoroutineScope,
    private val historyRepository: PlayHistoryRepository,
) {
    private var listeningSongId: String? = null
    private var lastListeningSong: SongItem? = null
    private var listeningPlayStartMs: Long = 0L
    private var listeningAccumulatedMs: Long = 0L
    private var listeningIsPlaying: Boolean = false

    private val reportingEnabledState = MutableStateFlow(true)
    val reportingEnabled = reportingEnabledState.asStateFlow()

    @Volatile
    var enabled = true
        private set

    fun setEnabled(value: Boolean) {
        if (enabled == value) return
        enabled = value
        reportingEnabledState.value = value
        if (!value) {
            listeningSongId = null
            lastListeningSong = null
            listeningAccumulatedMs = 0L
            listeningIsPlaying = false
        } else {
            val song = player.currentSong.value
            listeningSongId = song?.id
            lastListeningSong = song
            listeningPlayStartMs = System.currentTimeMillis()
            listeningAccumulatedMs = 0L
            listeningIsPlaying = player.isPlaying.value
        }
    }

    fun start() {
        scope.launch {
            player.isPlaying.collectLatest { isPlaying ->
                if (!enabled) return@collectLatest
                if (isPlaying && !listeningIsPlaying) {
                    listeningPlayStartMs = System.currentTimeMillis()
                    listeningIsPlaying = true
                } else if (!isPlaying && listeningIsPlaying) {
                    listeningAccumulatedMs += (System.currentTimeMillis() - listeningPlayStartMs).coerceAtLeast(0L)
                    listeningIsPlaying = false
                }
            }
        }
        scope.launch {
            player.currentSong.collectLatest { song ->
                if (!enabled) return@collectLatest
                val previous = lastListeningSong
                val previousSongId = listeningSongId
                val previousPlayTime =
                    if (previousSongId != null) {
                        var totalPlayTime = listeningAccumulatedMs
                        if (listeningIsPlaying) {
                            totalPlayTime += (System.currentTimeMillis() - listeningPlayStartMs).coerceAtLeast(0L)
                        }
                        totalPlayTime
                    } else {
                        null
                    }
                if (previous != null && previousSongId != null && previousPlayTime != null) {
                    scope.launch { recordLocalPlayIfQualified(previous, previousPlayTime) }
                }
                lastListeningSong = song
                listeningSongId = song?.id
                listeningAccumulatedMs = 0L
                listeningPlayStartMs = System.currentTimeMillis()
            }
        }
    }

    private suspend fun recordLocalPlayIfQualified(
        song: SongItem,
        playTimeMs: Long,
    ) {
        val minDurationMs = (Settings.shared.historyDuration * 1000).toLong()
        if (!enabled || playTimeMs < minDurationMs || Settings.shared.pauseListenHistory) return
        Logger.i(REPORTING_TAG, "local-history attempt")
        try {
            withContext(Dispatchers.IO) {
                historyRepository.recordLocalPlay(song, playTimeMs)
            }
            Logger.i(REPORTING_TAG, "local-history outcome=success")
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.w(REPORTING_TAG, "local-history outcome=failure type=${error::class.simpleName}")
            throw error
        }
    }
}
