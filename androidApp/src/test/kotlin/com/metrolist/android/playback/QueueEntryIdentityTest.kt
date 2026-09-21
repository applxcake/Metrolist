package com.metrolist.android.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QueueEntryIdentityTest {
    @Test
    fun removedOccurrenceCannotRetargetShiftedDuplicate() {
        val duplicate = SongItem("duplicate", "Track", null, emptyList(), null)
        val queue = MusicQueue().apply { setQueue(listOf(duplicate, duplicate)) }
        val removedKey =
            queue.state.value.entries
                .first()
                .key

        assertEquals(0, queueEntryIndex(queue.state.value, removedKey))
        queue.removeAt(setOf(0))

        assertNull(queueEntryIndex(queue.state.value, removedKey))
        assertEquals(listOf("duplicate"), queue.items.value.map { it.id })
    }

    @Test
    fun duplicateOccurrencesResolveTogetherOrRejectTheStaleSelection() {
        val duplicate = SongItem("duplicate", "Track", null, emptyList(), null)
        val queue = MusicQueue().apply { setQueue(listOf(duplicate, duplicate, duplicate.copy(id = "other"))) }
        val keys =
            queue.state.value.entries
                .map { it.key }

        assertEquals(setOf(0, 1), queueEntryIndices(queue.state.value, setOf(keys[0], keys[1])))

        queue.removeAt(setOf(0))

        assertNull(queueEntryIndices(queue.state.value, setOf(keys[0], keys[1])))
    }
}
