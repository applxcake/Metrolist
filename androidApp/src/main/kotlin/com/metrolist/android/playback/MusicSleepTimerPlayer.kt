package com.metrolist.android.playback

import com.metrolist.shared.playback.SleepTimerPlayer

internal class MusicSleepTimerPlayer(
    private val player: AndroidPlaybackPlayer,
    private val cancelCrossfade: () -> Unit,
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

    override fun cancelCrossfadeTransition() = cancelCrossfade()

    override fun setSleepTimerGain(gain: Float) = player.setSleepTimerGain(gain)
}
