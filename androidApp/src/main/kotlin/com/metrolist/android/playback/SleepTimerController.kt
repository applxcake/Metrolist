package com.metrolist.android.playback

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingMs: Long? = null,
    val totalDurationMs: Long? = null,
    val stopAfterCurrentSong: Boolean = false,
    val fadeOut: Boolean = false,
)

interface SleepTimerPlayer {
    val isAvailable: Boolean
    val currentPositionMs: Long
    val durationMs: Long
    var pauseAtEndOfMediaItems: Boolean

    fun pause()

    fun cancelCrossfadeTransition()

    fun setSleepTimerGain(gain: Float)
}

class SleepTimerController(
    private val scope: CoroutineScope,
    private val player: SleepTimerPlayer,
    private val elapsedRealtimeMs: () -> Long = SystemClock::elapsedRealtime,
    private val updateIntervalMs: Long = 500L,
) {
    companion object {
        private const val FADE_DURATION_MS = 60_000L
    }

    private var timerJob: Job? = null
    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    val isStopAfterCurrentSong: Boolean
        get() = _state.value.stopAfterCurrentSong

    fun start(
        durationMs: Long,
        fadeOut: Boolean,
    ) {
        if (durationMs <= 0L) return
        cancel()
        val deadline = elapsedRealtimeMs() + durationMs
        _state.value = SleepTimerState(true, durationMs, durationMs, fadeOut = fadeOut)
        timerJob =
            scope.launch {
                while (isActive) {
                    val remainingMs = (deadline - elapsedRealtimeMs()).coerceAtLeast(0L)
                    _state.value = _state.value.copy(remainingMs = remainingMs)
                    updateFade(remainingMs)
                    if (remainingMs == 0L) {
                        player.pause()
                        finish()
                        break
                    }
                    delay(updateIntervalMs.coerceAtMost(remainingMs))
                }
            }
    }

    fun stopAfterCurrentSong(fadeOut: Boolean) {
        cancel()
        player.cancelCrossfadeTransition()
        if (!player.isAvailable) return
        val remainingMs = currentTrackRemainingMs()
        player.pauseAtEndOfMediaItems = true
        _state.value = SleepTimerState(true, remainingMs, remainingMs, true, fadeOut)
        timerJob =
            scope.launch {
                while (isActive && _state.value.stopAfterCurrentSong) {
                    val currentRemainingMs = currentTrackRemainingMs()
                    _state.value = _state.value.copy(remainingMs = currentRemainingMs)
                    updateFade(currentRemainingMs)
                    delay(updateIntervalMs)
                }
            }
    }

    fun cancel() {
        timerJob?.cancel()
        timerJob = null
        player.pauseAtEndOfMediaItems = false
        player.setSleepTimerGain(1f)
        _state.value = SleepTimerState()
    }

    fun onEndOfMediaItem() {
        if (isStopAfterCurrentSong) finish()
    }

    fun onDestroy() {
        cancel()
    }

    private fun finish() {
        timerJob?.cancel()
        timerJob = null
        player.pauseAtEndOfMediaItems = false
        player.setSleepTimerGain(1f)
        _state.value = SleepTimerState()
    }

    private fun currentTrackRemainingMs(): Long? {
        if (player.durationMs <= 0L) return null
        return (player.durationMs - player.currentPositionMs).coerceAtLeast(0L)
    }

    private fun updateFade(remainingMs: Long?) {
        val gain =
            if (_state.value.fadeOut && remainingMs != null && remainingMs <= FADE_DURATION_MS) {
                remainingMs.toFloat() / FADE_DURATION_MS
            } else {
                1f
            }
        player.setSleepTimerGain(gain)
    }
}

internal class ExoSleepTimerPlayer(
    private val player: ExoMusicPlayer,
) : SleepTimerPlayer {
    override val isAvailable: Boolean
        get() = player.exoPlayerInstance != null
    override val currentPositionMs: Long
        get() = player.currentPosition.value
    override val durationMs: Long
        get() = player.duration.value
    override var pauseAtEndOfMediaItems: Boolean
        get() = player.exoPlayerInstance?.pauseAtEndOfMediaItems == true
        set(value) {
            player.exoPlayerInstance?.pauseAtEndOfMediaItems = value
        }

    override fun pause() = player.pause()

    override fun cancelCrossfadeTransition() = player.cancelCrossfadeTransition()

    override fun setSleepTimerGain(gain: Float) = player.setSleepTimerGain(gain)
}
