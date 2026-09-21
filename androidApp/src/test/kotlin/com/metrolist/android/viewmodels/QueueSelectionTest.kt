package com.metrolist.android.viewmodels

import com.metrolist.android.playback.queueSelectionTargetIndex
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueSelectionTest {
    @Test
    fun selectedSuggestionMovesDirectlyAfterCurrentTrack() {
        assertEquals(2, queueSelectionTargetIndex(index = 5, currentIndex = 1, isSuggested = true))
        assertEquals(2, queueSelectionTargetIndex(index = 2, currentIndex = 1, isSuggested = true))
        assertEquals(5, queueSelectionTargetIndex(index = 5, currentIndex = 1, isSuggested = false))
    }
}
