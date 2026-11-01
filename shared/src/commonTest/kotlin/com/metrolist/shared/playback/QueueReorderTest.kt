package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.moveSelection
import kotlin.test.Test
import kotlin.test.assertEquals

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
        queue.reorder(displayedKeys.map(originalKeys::indexOf))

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

        queue.reorder(displayedKeys.map(originalKeys::indexOf))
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
        queue.reorder(displayedKeys.map(originalKeys::indexOf))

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
    fun batchReorderPreservesDuplicateKeysCurrentOccurrenceShuffleAndUndo() {
        for (shuffled in listOf(false, true)) {
            val queue = queue()
            if (shuffled) queue.toggleShuffle()
            val before = queue.state.value
            val original = queue.snapshot().originalItems
            val order =
                before.entries.indices
                    .toList()
                    .moveSelection(0, 3, setOf(0, 2))
            queue.reorder(order)
            assertEquals(
                order.map { before.entries[it].key },
                queue.state.value.entries
                    .map { it.key },
            )
            assertEquals(
                before.entries[before.currentIndex].key,
                queue.state.value.entries[queue.currentIndex.value]
                    .key,
            )
            if (shuffled) assertEquals(original, queue.snapshot().originalItems)
            val committed = queue.state.value
            queue.reorder(listOf(0, 0, 1, 2))
            queue.reorder(listOf(0, 1, 2))
            assertEquals(committed, queue.state.value)
            val removed = requireNotNull(queue.removeAt(setOf(0)))
            queue.reorder(listOf(2, 0, 1))
            queue.restore(removed)
            assertEquals(4, queue.state.value.entries.size)
        }
    }

    private fun queue() =
        MusicQueue().apply {
            val duplicate = SongItem("duplicate", "Song", null, emptyList(), null)
            setQueue(List(4) { duplicate }, startIndex = 1)
        }
}
