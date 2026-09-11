package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MusicQueueTest {
    @Test
    fun singleItemShufflePublishesModeChange() {
        val queue = MusicQueue()
        queue.setQueue(listOf(song("only")))

        queue.toggleShuffle()

        assertTrue(queue.shuffleEnabled.value)
        assertEquals(listOf("only"), queue.items.value.map { it.id })
    }

    @Test
    fun replaceCurrentUpdatesDisplayedAndCanonicalQueues() {
        val queue = MusicQueue()
        val first = song("first")
        val second = song("second")
        val replacement = song("replacement")
        queue.setQueue(listOf(first, second), startIndex = 1)

        assertEquals(second, queue.replaceCurrent(replacement))

        assertEquals(replacement, queue.currentSong())
        assertEquals(listOf(first, replacement), queue.snapshot().originalItems)
    }

    @Test
    fun duplicatesArePreservedUnlessPreventionIsRequested() {
        val queue = MusicQueue()
        val song = song("same")
        queue.setQueue(listOf(song("current"), song), startIndex = 0)
        queue.addToQueue(song)
        assertEquals(listOf("current", "same", "same"), queue.items.value.map { it.id })

        queue.addToQueue(song, preventDuplicates = true)
        assertEquals(2, queue.items.value.size)
        assertEquals(listOf("current", "same"), queue.items.value.map { it.id })
    }

    @Test
    fun moveReordersWithoutChangingTheCurrentOccurrence() {
        val current = song("same").copy(title = "current")
        val duplicate = song("same").copy(title = "duplicate")
        val queue = MusicQueue()
        queue.setQueue(listOf(song("first"), current, duplicate), startIndex = 1)

        queue.move(0, 2)

        assertEquals(listOf("current", "duplicate", "first"), queue.items.value.map { it.title })
        assertEquals("current", queue.currentItem()?.title)
        assertEquals(0, queue.currentIndex.value)
    }

    @Test
    fun removeAndRestorePreservesDuplicateOccurrencesAndCurrentIndex() {
        val queue = MusicQueue()
        queue.setQueue(listOf(song("a"), song("same"), song("same"), song("b")), startIndex = 2)
        val removal = queue.removeAt(setOf(0, 2))!!

        assertEquals(listOf("same", "b"), queue.items.value.map { it.id })
        assertEquals(1, queue.currentIndex.value)

        queue.restore(removal)
        assertEquals(listOf("a", "same", "same", "b"), queue.items.value.map { it.id })
        assertEquals(2, queue.currentIndex.value)
    }

    @Test
    fun restoreKeepsPlaybackAdvanceMadeAfterRemoval() {
        val queue = MusicQueue()
        queue.setQueue(listOf(song("a"), song("b"), song("c"), song("d")), startIndex = 1)
        val removal = queue.removeAt(setOf(0))!!

        assertEquals("c", queue.getNext()!!.id)
        queue.restore(removal)

        assertEquals(listOf("a", "b", "c", "d"), queue.items.value.map { it.id })
        assertEquals("c", queue.currentItem()!!.id)
        assertEquals("d", queue.getNext()!!.id)
    }

    @Test
    fun removeAndRestoreWhileShuffledPreservesCanonicalOrder() {
        val queue = MusicQueue()
        val original = listOf(song("a"), song("b"), song("c"), song("d"))
        queue.setQueue(original, startIndex = 1)
        queue.toggleShuffle()

        val removal = queue.removeAt(setOf(queue.items.value.lastIndex))!!
        queue.restore(removal)
        queue.toggleShuffle()

        assertEquals(original.map { it.id }, queue.items.value.map { it.id })
    }

    @Test
    fun restoreAfterShuffleModeChangeKeepsTheCurrentItemAndCanonicalOrder() {
        val queue = MusicQueue()
        queue.setQueue(listOf(song("removed"), song("current")), startIndex = 0)
        queue.toggleShuffle()
        val removal = queue.removeAt(setOf(0))!!

        queue.toggleShuffle()
        queue.restore(removal)

        assertFalse(queue.isShuffled)
        assertEquals(listOf("removed", "current"), queue.items.value.map { it.id })
        assertEquals("current", queue.currentItem()?.id)
    }

    @Test
    fun snapshotPreservesDisplayedCanonicalOrderIndexShuffleAndDuplicates() {
        val queue = MusicQueue()
        val duplicate = song("same")
        queue.setQueue(listOf(song("a"), duplicate, duplicate, song("b")), startIndex = 2)
        queue.toggleShuffle()
        val snapshot = queue.snapshot()

        val restored = MusicQueue()
        restored.restore(snapshot)

        assertEquals(queue.items.value, restored.items.value)
        assertEquals(queue.currentIndex.value, restored.currentIndex.value)
        assertEquals(queue.snapshot().originalItems, restored.snapshot().originalItems)
        assertTrue(restored.isShuffled)
    }

    @Test
    fun emptyAndOutOfRangeSnapshotsAreSafe() {
        val queue = MusicQueue()
        queue.restore(MusicQueueSnapshot(currentIndex = 50, isShuffled = true))
        assertEquals(emptyList(), queue.items.value)
        assertEquals(-1, queue.currentIndex.value)
        assertTrue(queue.currentItem() == null)
        assertTrue(queue.getNext() == null)
        assertTrue(queue.getPrevious() == null)

        queue.restore(MusicQueueSnapshot(listOf(song("a")), listOf(song("a")), 50, false))
        assertEquals(0, queue.currentIndex.value)
        queue.restore(MusicQueueSnapshot(listOf(song("a")), listOf(song("a")), -50, false))
        assertEquals(-1, queue.currentIndex.value)
        assertFalse(queue.isShuffled)
    }

    @Test
    fun snapshotRoundTripKeepsExactOccurrenceOrder() {
        val first = song("same")
        val second = song("same").copy(title = "second")
        val queue = MusicQueue()
        queue.setQueue(listOf(first, second), startIndex = 1)
        val restored = MusicQueue().also { it.restore(queue.snapshot()) }

        assertEquals(listOf(first, second), restored.items.value)
        assertEquals("second", restored.currentItem()?.title)
    }

    @Test
    fun restoreFallsBackToDisplayedOrderWhenCanonicalOrderIsMissing() {
        val queue = MusicQueue()
        queue.restore(
            MusicQueueSnapshot(
                displayedItems = listOf(song("a"), song("b")),
                currentIndex = 1,
                isShuffled = true,
            ),
        )

        queue.toggleShuffle()

        assertEquals(listOf("a", "b"), queue.items.value.map { it.id })
        assertEquals(1, queue.currentIndex.value)
    }

    @Test
    fun restoreRejectsCanonicalOrderWithDifferentSongs() {
        val queue = MusicQueue()
        queue.restore(
            MusicQueueSnapshot(
                displayedItems = listOf(song("a"), song("b")),
                originalItems = listOf(song("a"), song("foreign")),
                currentIndex = 1,
                isShuffled = true,
            ),
        )

        queue.toggleShuffle()

        assertEquals(listOf("a", "b"), queue.items.value.map { it.id })
    }

    @Test
    fun playNextKeepsCanonicalOrderWhenShuffleIsToggled() {
        val queue = MusicQueue()
        queue.setQueue(listOf(song("a"), song("b")), startIndex = 0)

        queue.playNext(song("next"))
        queue.toggleShuffle()
        queue.toggleShuffle()

        assertEquals(listOf("a", "next", "b"), queue.items.value.map { it.id })
    }

    @Test
    fun removingAnotherSongKeepsTheExactDuplicateOccurrenceCurrent() {
        val first = song("same").copy(title = "first")
        val second = song("same").copy(title = "second")
        val queue = MusicQueue()
        queue.setQueue(listOf(first, song("remove"), second), startIndex = 2)

        queue.removeSongs(setOf("remove"))

        assertEquals("second", queue.currentItem()?.title)
        assertEquals(1, queue.currentIndex.value)
    }

    @Test
    fun removingDuplicateIdsWhileShuffledKeepsTheCurrentOccurrence() {
        val first = song("same").copy(title = "first")
        val second = song("same").copy(title = "second")
        val queue = MusicQueue()
        queue.setQueue(listOf(first, second, song("other")), startIndex = 1)
        queue.toggleShuffle()

        queue.removeSongs(setOf("same"), keepCurrent = true)
        queue.toggleShuffle()

        assertEquals(listOf("second", "other"), queue.items.value.map { it.title })
        assertEquals("second", queue.currentItem()?.title)
    }

    @Test
    fun learnedDurationRemainsOnPriorQueueSong() {
        val queue = MusicQueue()
        queue.setQueue(listOf(song("first"), song("second")), startIndex = 0)

        queue.updateCurrentDuration(183L)
        queue.getNext()

        assertEquals(
            183L,
            queue.items.value
                .first()
                .duration,
        )
        assertEquals(
            183L,
            queue
                .snapshot()
                .originalItems
                .first()
                .duration,
        )
    }

    @Test
    fun moveReordersItemsAndUpdatesCurrentIndex() {
        val queue = MusicQueue()
        val songs = listOf(song("a"), song("b"), song("c"), song("d"), song("e"))
        queue.setQueue(songs, startIndex = 2)

        queue.move(from = 4, to = 3)
        assertEquals(listOf("a", "b", "c", "e", "d"), queue.items.value.map { it.id })
        assertEquals(2, queue.currentIndex.value)
        assertEquals("c", queue.currentSong()?.id)

        queue.move(from = 0, to = 3)
        assertEquals(listOf("b", "c", "e", "a", "d"), queue.items.value.map { it.id })
        assertEquals(1, queue.currentIndex.value)
        assertEquals("c", queue.currentSong()?.id)

        queue.move(from = 1, to = 4)
        assertEquals(listOf("b", "e", "a", "d", "c"), queue.items.value.map { it.id })
        assertEquals(4, queue.currentIndex.value)
        assertEquals("c", queue.currentSong()?.id)
    }

    @Test
    fun replaceUpcomingQueueReplacesUpcomingOnlyAndPreservesHistory() {
        val queue = MusicQueue()
        val original = listOf(song("a"), song("b"), song("c"), song("d"))
        queue.setQueue(original, startIndex = 1)

        val newUpcoming = listOf(song("x"), song("y"))
        queue.replaceUpcomingQueue(newUpcoming)

        assertEquals(listOf("a", "b", "x", "y"), queue.items.value.map { it.id })
        assertEquals(1, queue.currentIndex.value)
        assertEquals("b", queue.currentSong()?.id)
        assertEquals(listOf("a", "b", "x", "y"), queue.snapshot().originalItems.map { it.id })
    }

    @Test
    fun moveWithUpdatedItemUpdatesMetadataAndPosition() {
        val queue = MusicQueue()
        val original = listOf(song("a"), song("b"), song("c"))
        queue.setQueue(original, startIndex = 0)

        val updatedC = song("c").copy(queueSourceTitle = "manual")
        queue.move(from = 2, to = 1, updatedItem = updatedC)

        assertEquals(listOf("a", "c", "b"), queue.items.value.map { it.id })
        assertEquals("manual", queue.items.value[1].queueSourceTitle)
        assertEquals(0, queue.currentIndex.value)
    }

    @Test
    fun addToQueueWithInsertIndexPlacesSongsAtTarget() {
        val queue = MusicQueue()
        val original = listOf(song("a"), song("b"), song("c"))
        queue.setQueue(original, startIndex = 0)

        val newSong = song("inserted")
        queue.addToQueue(listOf(newSong), insertIndex = 1)

        assertEquals(listOf("a", "inserted", "b", "c"), queue.items.value.map { it.id })
        assertEquals(0, queue.currentIndex.value)
    }

    private fun song(id: String) = SongItem(id, id, null, emptyList(), null)
}
