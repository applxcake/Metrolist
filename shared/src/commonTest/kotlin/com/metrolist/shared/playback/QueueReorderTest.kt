package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class QueueReorderTest {
    @Test
    fun reversingDragCommitsTheDisplayedPosition() {
        val queue = queue()
        val originalKeys =
            queue.state.value.entries
                .map { it.key }
        val displayedKeys = originalKeys.toMutableList()
        val movingKey = originalKeys[1]

        displayedKeys.add(3, displayedKeys.removeAt(displayedKeys.indexOf(movingKey)))
        displayedKeys.add(2, displayedKeys.removeAt(displayedKeys.indexOf(movingKey)))
        val (from, to) = requireNotNull(pendingQueueReorder(originalKeys, displayedKeys, movingKey))
        queue.move(originalKeys.indexOf(from), originalKeys.indexOf(to))

        assertEquals(
            displayedKeys,
            queue.state.value.entries
                .map { it.key },
        )
        assertEquals(
            originalKeys[1],
            queue.state.value.entries[queue.currentIndex.value]
                .key,
        )
    }

    @Test
    fun returningToTheOriginalPositionDoesNotCommitAMove() {
        val queue = queue()
        val originalKeys =
            queue.state.value.entries
                .map { it.key }
        val displayedKeys = originalKeys.toMutableList()
        val movingKey = originalKeys[1]

        for (index in listOf(3, 2, 1)) {
            displayedKeys.add(index, displayedKeys.removeAt(displayedKeys.indexOf(movingKey)))
        }

        assertNull(pendingQueueReorder(originalKeys, displayedKeys, movingKey))
        assertEquals(originalKeys, displayedKeys)
        assertEquals(
            originalKeys,
            queue.state.value.entries
                .map { it.key },
        )
    }

    @Test
    fun draggingAcrossTheOriginalPositionKeepsDuplicateOccurrencesDistinct() {
        val queue = queue()
        val originalKeys =
            queue.state.value.entries
                .map { it.key }
        val displayedKeys = originalKeys.toMutableList()
        val movingKey = originalKeys[2]

        for (index in listOf(3, 0, 1)) {
            displayedKeys.add(index, displayedKeys.removeAt(displayedKeys.indexOf(movingKey)))
        }
        val (from, to) = requireNotNull(pendingQueueReorder(originalKeys, displayedKeys, movingKey))
        queue.move(originalKeys.indexOf(from), originalKeys.indexOf(to))

        assertEquals(
            displayedKeys,
            queue.state.value.entries
                .map { it.key },
        )
        assertEquals(
            originalKeys[1],
            queue.state.value.entries[queue.currentIndex.value]
                .key,
        )
    }

    private fun queue() =
        MusicQueue().apply {
            val duplicate = SongItem("duplicate", "Song", null, emptyList(), null)
            setQueue(List(4) { duplicate }, startIndex = 1)
        }
}
