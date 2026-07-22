package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.PlaylistItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LibraryCacheTest {
    @Test
    fun refreshTtlExpiresAfterFiveMinutes() {
        assertFalse(shouldRefreshLibrary(299_999L, 1L))
        assertTrue(shouldRefreshLibrary(300_001L, 1L))
        assertTrue(shouldRefreshLibrary(1L, 0L))
    }

    @Test
    fun remoteItemsReplaceMatchingLocalItemsWithoutDroppingLocalOnlyItems() {
        val local = listOf(playlist("VLone", "Old"), playlist("two", "Local only"))
        val remote = listOf(playlist("one", "Fresh"))

        assertEquals(listOf("Fresh", "Local only"), mergeLibraryItems(local, remote).map { it.title })
    }

    private fun playlist(
        id: String,
        title: String,
    ) = PlaylistItem(id, title, null)
}
