package com.metrolist.shared.viewmodels

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class PlayerQueueFlagsTest {
    @Test
    fun advancingQueueOnlyChangesSuggestionFlagsAndPreservesDuplicateEntries() {
        val items = listOf(item("a"), item("a"), item("b"))
        val initial = updateQueueFlags(items, listOf(false, true, true), 0, setOf("b"))
        assertSame(items[0], initial[0])
        assertEquals(listOf(false, true, true), initial.map { it.isSuggested })
        assertEquals(listOf(false, false, true), initial.map { it.isLiked })
        val next = updateQueueFlags(initial, listOf(false, true, true), 1, setOf("b"))
        assertSame(initial[0], next[0])
        assertSame(initial[2], next[2])
        assertEquals(listOf(false, false, true), next.map { it.isSuggested })
        val liked = updateQueueFlags(next, listOf(false, true, true), 1, setOf("a", "b"))
        assertEquals(listOf(true, true, true), liked.map { it.isLiked })
        assertSame(next[2], liked[2])
        assertSame(liked, updateQueueFlags(liked, listOf(false, true, true), 1, setOf("a", "b")))
    }

    private fun item(id: String) = PlayerViewModel.QueueItemUiModel(id, id, "artist", null, null)
}
