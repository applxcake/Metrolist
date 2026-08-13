package com.metrolist.android.ui.player

import com.metrolist.android.utils.formatQueueDuration
import com.metrolist.android.utils.formatQueueTime
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueDurationTest {
    @Test
    fun distinguishesUnknownDurationFromZeroLengthPlayback() {
        assertEquals("--:--", formatQueueTime(null))
        assertEquals("--:--", formatQueueTime(-1L))
        assertEquals("0:00", formatQueueTime(0L))
        assertEquals("3:07", formatQueueTime(187_000L))
    }

    @Test
    fun doesNotPresentAnUnknownOrPartialQueueDurationAsATotal() {
        assertEquals("--:--", formatQueueDuration(null))
        assertEquals("1:02:03", formatQueueDuration(3_723_000L))
    }

    @Test
    fun durationUpdatesPreservePendingReorder() {
        val first = track("first", "--:--")
        val second = track("second", "--:--")
        val incoming = listOf(track("first", "1:00"), track("second", "2:00"))

        val reconciled = reconcileReorderedTracks(listOf(second, first), incoming, hasPendingReorder = true)

        assertEquals(listOf("second", "first"), reconciled.map { it.id })
        assertEquals(listOf("2:00", "1:00"), reconciled.map { it.duration })
    }

    private fun track(
        id: String,
        duration: String,
    ) = QueueTrack(
        id = id,
        title = id,
        artist = "artist",
        thumbnailUrl = null,
        duration = duration,
        isExplicit = false,
        isLiked = false,
        isSaved = false,
        isActive = false,
        isPlaying = false,
    )
}
