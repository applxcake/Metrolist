package com.metrolist.shared.model

import com.metrolist.shared.constants.PlaylistSortType
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaylistPickerSortingTest {
    private val first = PlaylistItem("first", "alpha", null, songCount = "2", libraryAddedAt = 10, libraryUpdatedAt = 40)
    private val second = PlaylistItem("second", "Beta", null, songCount = "10", libraryAddedAt = 20, libraryUpdatedAt = 30)
    private val unknown = PlaylistItem("unknown", "Unknown", null)

    @Test
    fun everySortSupportsBothDirectionsAndKeepsMissingMetadataLast() {
        val source = listOf(unknown, second, first)
        for (sort in PlaylistSortType.entries) {
            val ascending = if (sort == PlaylistSortType.LAST_UPDATED) listOf(second, first) else listOf(first, second)
            val descending = if (sort == PlaylistSortType.NAME) (ascending + unknown).reversed() else ascending.reversed() + unknown
            assertEquals(ascending + unknown, source.sorted(sort, SortDirection.ASCENDING))
            assertEquals(descending, source.sorted(sort, SortDirection.DESCENDING))
        }
        assertEquals(listOf(unknown, second, first), source)
    }

    @Test
    fun refreshedChoicesUseTheSameSortAndKeepTiesStable() {
        val tied = first.copy(id = "tie", title = "ALPHA")
        val source = listOf(first, tied, second)
        val refreshed = source + unknown
        for (sort in PlaylistSortType.entries) {
            for (direction in SortDirection.entries) {
                val before = source.sorted(sort, direction)
                val after = refreshed.sorted(sort, direction)
                assertEquals(before, after.filterNot { it.id == unknown.id })
                assertEquals(listOf(first, tied), after.filter { it.id in setOf(first.id, tied.id) })
            }
        }
        assertEquals(emptyList(), emptyList<PlaylistItem>().sorted(PlaylistSortType.NAME, SortDirection.ASCENDING))
    }

    @Test
    fun refreshedNamesAndCountsRepositionChoicesWithoutChangingTheSelectedSort() {
        val original = listOf(second, first)
        assertEquals(listOf(first, second), original.sorted(PlaylistSortType.SONG_COUNT, SortDirection.ASCENDING))
        val updated = first.copy(title = "Zebra", songCount = "20")
        val newPlaylist = PlaylistItem("new", "Middle", null, songCount = "15")
        val refreshed = listOf(newPlaylist, updated, second)
        for (sort in listOf(PlaylistSortType.NAME, PlaylistSortType.SONG_COUNT)) {
            assertEquals(listOf(second, newPlaylist, updated), refreshed.sorted(sort, SortDirection.ASCENDING))
            assertEquals(listOf(updated, newPlaylist, second), refreshed.sorted(sort, SortDirection.DESCENDING))
        }
    }

    private fun List<PlaylistItem>.sorted(
        sort: PlaylistSortType,
        direction: SortDirection,
    ) = sortedForPlaylistPicker(
        sort,
        direction,
        name = { it.title },
        addedAt = { it.libraryAddedAt },
        lastUpdated = { it.libraryUpdatedAt },
        songCount = { it.songCount?.toIntOrNull() },
    )
}
