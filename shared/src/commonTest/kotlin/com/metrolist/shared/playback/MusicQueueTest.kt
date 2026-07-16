package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals

class MusicQueueTest {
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

    private fun song(id: String) = SongItem(id, id, null, emptyList(), null)
}
