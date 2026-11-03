package com.metrolist.shared.ui.screens

import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.SortDirection
import com.metrolist.shared.settings.HiddenLibraryItem
import com.metrolist.shared.settings.moveLibraryItems
import com.metrolist.shared.viewmodels.libraryAccountKey
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class LibrarySortingTest {
    @Test
    fun manualTrackOrderRetainsCollectionOrder() {
        val first = SongItem("first", "First", null, emptyList(), null)
        val second = first.copy(id = "second", title = "Second")
        val playlists = listOf(playlist("a", "Alpha"), playlist("b", "Beta"))
        val items = playlists + listOf(first, second)
        val collectionOrder =
            moveLibraryItems(items, playlists, "", HiddenLibraryItem.from(playlists[0]).key, HiddenLibraryItem.from(playlists[1]).key)
        val trackOrder =
            moveLibraryItems(
                items,
                listOf(first, second),
                collectionOrder,
                HiddenLibraryItem.from(first).key,
                HiddenLibraryItem.from(second).key,
            )

        fun prepare(filter: LibraryFilter?) =
            prepareLibraryItems(items, filter, emptySet(), LibrarySortType.MANUAL, trackOrder, SortDirection.ASCENDING, "", emptyList())
        assertEquals(listOf(second, first), prepare(LibraryFilter.TRACKS))
        assertEquals(playlists.reversed(), prepare(null))
    }

    @Test
    fun accountCacheKeyIncludesTheSelectedYouTubeProfile() {
        assertNotEquals(
            libraryAccountKey("account", "", "0"),
            libraryAccountKey("account", "", "1"),
        )
    }

    private fun playlist(
        id: String,
        title: String,
    ) = PlaylistItem(id = id, title = title, thumbnail = null)
}
