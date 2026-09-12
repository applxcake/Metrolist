package com.metrolist.android.playback

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import com.metrolist.shared.playback.SleepTimerController as CommonSleepTimerController
import com.metrolist.shared.playback.SleepTimerPlayer as CommonSleepTimerPlayer
import com.metrolist.shared.playback.SleepTimerState as CommonSleepTimerState

typealias SleepTimerState = CommonSleepTimerState
typealias SleepTimerPlayer = CommonSleepTimerPlayer

class SleepTimerController(
    scope: CoroutineScope,
    player: SleepTimerPlayer,
    elapsedRealtimeMs: () -> Long = SystemClock::elapsedRealtime,
    updateIntervalMs: Long = 500L,
) : CommonSleepTimerController(
        scope = scope,
        player = player,
        elapsedRealtimeMs = elapsedRealtimeMs,
        updateIntervalMs = updateIntervalMs,
    )

internal class MusicSleepTimerPlayer(
    private val player: AndroidPlaybackPlayer,
) : SleepTimerPlayer {
    override val isAvailable: Boolean
        get() = true
    override val currentPositionMs: Long
        get() = player.currentPosition.value
    override val durationMs: Long
        get() = player.duration.value
    override var pauseAtEndOfMediaItems: Boolean
        get() = false
        set(value) {}

    override fun pause() = player.pause()

    override fun cancelCrossfadeTransition() {
        // The active backend owns any renderer-specific transition state.
    }

    override fun setSleepTimerGain(gain: Float) {
        player.setVolume((gain * 100).toInt())
    }
}
