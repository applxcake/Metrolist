package com.metrolist.desktop.state

import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaybackQueuePolicyTest {
    private val first = song("first")
    private val second = song("second")

    @Test
    fun repeatOneAtEndReplaysCurrentTrackBeforeConsideringQueue() {
        val decision = decidePlaybackQueueTransition(RepeatMode.ONE, true, second, listOf(first, second), 1)

        assertEquals(PlaybackQueueDecision(PlaybackQueueAction.REPLAY_CURRENT, second), decision)
    }

    @Test
    fun failedRepeatOneAttemptFallsBackToNextTrack() {
        val decision =
            decidePlaybackQueueTransition(
                RepeatMode.ONE,
                fromEof = true,
                currentTrack = second,
                queueItems = listOf(first, second, song("third")),
                currentIndex = 1,
                repeatCurrentAttempted = true,
            )

        assertEquals(PlaybackQueueAction.PLAY_NEXT, decision.action)
        assertEquals("third", decision.song?.id)
    }

    @Test
    fun repeatAllRestartsWhenThereIsNoNextTrack() {
        val decision = decidePlaybackQueueTransition(RepeatMode.ALL, true, second, listOf(first, second), 1)

        assertEquals(PlaybackQueueDecision(PlaybackQueueAction.RESTART_QUEUE, first), decision)
    }

    @Test
    fun endOfQueueWithoutRepeatRequestsAutoplay() {
        val decision = decidePlaybackQueueTransition(RepeatMode.OFF, true, second, listOf(first, second), 1)

        assertEquals(PlaybackQueueDecision(PlaybackQueueAction.AUTOPLAY), decision)
    }

    @Test
    fun manualSkipAtEndStopsWithoutAutoplay() {
        val decision = decidePlaybackQueueTransition(RepeatMode.OFF, false, second, listOf(first, second), 1)

        assertEquals(PlaybackQueueDecision(PlaybackQueueAction.STOP), decision)
    }

    private fun song(id: String) = SongItem(id, id, null, emptyList(), null)
}
