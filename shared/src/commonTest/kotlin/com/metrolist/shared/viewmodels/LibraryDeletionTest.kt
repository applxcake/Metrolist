package com.metrolist.shared.viewmodels

import com.metrolist.shared.model.PlaylistItem
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LibraryDeletionTest {
    @AfterTest
    fun tearDown() {
        LibraryDeletionTracker.clear()
    }

    @Test
    fun tracksDeletedPlaylistWithAndWithoutVLPrefix() {
        LibraryDeletionTracker.trackDeletedPlaylist("VLPL12345")
        assertTrue(LibraryDeletionTracker.isDeleted("playlist:PL12345"))

        val playlistItem = PlaylistItem(id = "PL12345", title = "Test Playlist", thumbnail = null)
        val playlistItemWithVL = PlaylistItem(id = "VLPL12345", title = "Test Playlist", thumbnail = null)
        val otherPlaylist = PlaylistItem(id = "PL99999", title = "Keep Playlist", thumbnail = null)

        assertTrue(LibraryDeletionTracker.isDeleted(playlistItem))
        assertTrue(LibraryDeletionTracker.isDeleted(playlistItemWithVL))
        assertFalse(LibraryDeletionTracker.isDeleted(otherPlaylist))

        val filtered = LibraryDeletionTracker.filterDeleted(listOf(playlistItem, otherPlaylist, playlistItemWithVL))
        assertEquals(listOf(otherPlaylist), filtered)
    }

    @Test
    fun mergeLibraryItemsExcludesDuplicates() {
        val local = listOf(PlaylistItem(id = "PL1", title = "Local Playlist", thumbnail = null))
        val remote =
            listOf(
                PlaylistItem(id = "PL1", title = "Remote Playlist", thumbnail = null),
                PlaylistItem(id = "PL2", title = "Remote 2", thumbnail = null),
            )

        val merged = mergeLibraryItems(local, remote)
        assertEquals(2, merged.size)
        assertEquals("PL1", merged[0].id)
        assertEquals("PL2", merged[1].id)
    }
}
