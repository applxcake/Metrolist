package com.metrolist.shared.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryManualOrderTest {
    private val album = HiddenLibraryItemKey(HiddenLibraryItemType.ALBUM, "album")
    private val artist = HiddenLibraryItemKey(HiddenLibraryItemType.ARTIST, "artist")
    private val playlist = HiddenLibraryItemKey(HiddenLibraryItemType.PLAYLIST, "playlist")

    @Test
    fun normalizesStoredOrderAndAppendsNewItems() {
        val order = normalizedLibraryOrder(listOf(album, artist, playlist), "PLAYLIST:playlist\nALBUM:missing\nARTIST:artist")

        assertEquals(listOf(playlist, artist, album), order)
    }

    @Test
    fun swappingFilteredNeighborsPreservesGlobalPositions() {
        val swapped = swapLibraryOrder(listOf(album, artist, playlist), "", album, playlist)

        assertEquals(listOf(playlist, artist, album), normalizedLibraryOrder(listOf(album, artist, playlist), swapped))
    }
}
