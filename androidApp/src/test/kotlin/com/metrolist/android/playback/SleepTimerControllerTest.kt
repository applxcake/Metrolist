package com.metrolist.android.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerControllerTest {
    @Test
    fun startTimerPublishesStateAndReplacesPreviousTimer() {
        val player = FakeSleepTimerPlayer()
        val controller = controller(player)

        controller.start(10_000L, fadeOut = true)
        controller.start(20_000L, fadeOut = false)

        assertEquals(SleepTimerState(true, 20_000L, 20_000L, fadeOut = false), controller.state.value)
        assertEquals(1f, player.gain)
    }

    @Test
    fun elapsedTimerPausesAndCompletesAtDeadline() {
        val player = FakeSleepTimerPlayer()
        var now = 0L
        val controller =
            SleepTimerController(
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
                player = player,
                elapsedRealtimeMs = {
                    now += 10_000L
                    now
                },
            )

        controller.start(10_000L, fadeOut = false)

        assertTrue(player.paused)
        assertEquals(SleepTimerState(), controller.state.value)
    }

    @Test
    fun stopAfterCurrentSongCancelsCrossfadeAndSetsPauseAtEnd() {
        val player = FakeSleepTimerPlayer(durationMs = 120_000L, currentPositionMs = 90_000L)
        val controller = controller(player)

        controller.stopAfterCurrentSong(fadeOut = true)

        assertTrue(player.crossfadeCancelled)
        assertTrue(player.pauseAtEndOfMediaItems)
        assertEquals(30_000L, controller.state.value.remainingMs)
        assertTrue(controller.state.value.stopAfterCurrentSong)
        assertEquals(0.5f, player.gain, 0.0001f)
    }

    @Test
    fun endOfMediaFinishesStopAfterCurrentSongAndRestoresGain() {
        val player = FakeSleepTimerPlayer(durationMs = 60_000L, currentPositionMs = 1_000L)
        val controller = controller(player)
        controller.stopAfterCurrentSong(fadeOut = true)

        player.gain = 0.25f
        controller.onEndOfMediaItem()

        assertEquals(SleepTimerState(), controller.state.value)
        assertTrue(player.paused)
        assertFalse(player.pauseAtEndOfMediaItems)
        assertEquals(1f, player.gain)
    }

    @Test
    fun cancelClearsTimerAndRestoresPlayerPolicy() {
        val player = FakeSleepTimerPlayer()
        val controller = controller(player)
        controller.stopAfterCurrentSong(fadeOut = true)
        player.gain = 0.5f

        controller.cancel()

        assertEquals(SleepTimerState(), controller.state.value)
        assertFalse(player.pauseAtEndOfMediaItems)
        assertEquals(1f, player.gain)
    }

    @Test
    fun destroyUsesSameCleanupAsCancellation() {
        val player = FakeSleepTimerPlayer()
        val controller = controller(player)
        controller.start(10_000L, fadeOut = true)

        controller.onDestroy()

        assertEquals(SleepTimerState(), controller.state.value)
        assertEquals(1f, player.gain)
    }

    private fun controller(player: FakeSleepTimerPlayer) =
        SleepTimerController(
            scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
            player = player,
            elapsedRealtimeMs = { 0L },
        )

    private class FakeSleepTimerPlayer(
        override val isAvailable: Boolean = true,
        override val durationMs: Long = 0L,
        override val currentPositionMs: Long = 0L,
    ) : SleepTimerPlayer {
        override var pauseAtEndOfMediaItems = false
        var gain = 1f
        var crossfadeCancelled = false
        var paused = false

        override fun pause() {
            paused = true
        }

        override fun cancelCrossfadeTransition() {
            crossfadeCancelled = true
        }

        override fun setSleepTimerGain(gain: Float) {
            this.gain = gain
        }
    }
}
