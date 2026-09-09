package com.metrolist.android.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueUndoTest {
    @Test
    fun exactUndoRejectsDifferentSessionRevisionOrStandaloneQueue() {
        val song = SongItem("duplicate", "Track", null, emptyList(), null)
        val queue =
            MusicQueue().apply {
                setQueue(listOf(song, song), startIndex = 1)
                toggleShuffle()
            }
        val before = queue.snapshot()
        val removal = checkNotNull(queue.removeAt(setOf(1)))
        val after = queue.snapshot()
        val undo = QueueUndo(removal, before, after, "session", 4L)
        assertTrue(undo.isCurrent(after, "session", 4L))
        assertFalse(undo.isCurrent(after, "session", 5L))
        assertFalse(undo.isCurrent(after.copy(currentIndex = -1), "session", 4L))
        assertFalse(undo.isCurrent(after, "other", 4L))
        assertFalse(undo.isCurrent(after, null, null))
        val standalone = undo.copy(sessionId = null, queueRevision = null)
        assertTrue(standalone.isCurrent(after, null, null))
        assertFalse(standalone.isCurrent(before, null, null))
    }
}
