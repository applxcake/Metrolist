package com.metrolist.desktop.ui.screens

import com.metrolist.desktop.utils.HistoryEntry
import kotlin.test.Test
import kotlin.test.assertEquals

class HistoryPresentationTest {
    @Test
    fun filtersMetadataAndSortsStableEntries() {
        val entries =
            listOf(
                HistoryEntry(1, "one", "Beta", "Second", "Album", null, null, 20, "LOCAL", null),
                HistoryEntry(2, "two", "Alpha", "First", null, null, null, 10, "LOCAL", null),
            )

        assertEquals(listOf(2L), presentDesktopHistory(entries, "first", DesktopHistorySortMode.NEWEST).map { it.id })
        assertEquals(listOf(2L, 1L), presentDesktopHistory(entries, "", DesktopHistorySortMode.TITLE).map { it.id })
    }
}
