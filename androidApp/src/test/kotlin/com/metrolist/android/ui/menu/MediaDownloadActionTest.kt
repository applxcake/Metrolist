package com.metrolist.android.ui.menu

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaDownloadActionTest {
    @Test
    fun collectionIsDownloadedOnlyWhenEverySongIsDownloaded() {
        assertFalse(areAllSongsDownloaded(emptySet(), emptySet()))
        assertFalse(areAllSongsDownloaded(setOf("one", "two"), setOf("one")))
        assertTrue(areAllSongsDownloaded(setOf("one", "two"), setOf("one", "two")))
    }
}
