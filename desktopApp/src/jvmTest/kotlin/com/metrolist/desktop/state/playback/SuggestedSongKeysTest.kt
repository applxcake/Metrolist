package com.metrolist.desktop.state.playback

import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SuggestedSongKeysTest {
    @Test
    fun replacementsNeverResolveAnOldSelectionToAnotherSong() {
        val keys = SuggestedSongKeys()
        val first = SongItem("first", "First", null, emptyList(), null)
        val second = first.copy(id = "second")
        val selected = keys.update(listOf(first)).keys.single()
        val replaced = keys.update(listOf(second))
        assertFalse(selected in replaced)
        assertTrue(replaced.keys.single() < 0)
        assertFalse(selected in keys.update(listOf(first)))
    }

    @Test
    fun reorderingPreservesIdentityAndDuplicateOccurrencesStayDistinct() {
        val keys = SuggestedSongKeys()
        val first = SongItem("first", "First", null, emptyList(), null)
        val second = first.copy(id = "second")
        val original = keys.update(listOf(first, second, first))
        val reordered = keys.update(listOf(second, first, first))
        assertEquals(3, reordered.size)
        assertEquals(original, reordered)
    }
}
