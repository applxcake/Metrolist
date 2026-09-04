package com.metrolist.android.viewmodels

import com.metrolist.shared.model.PlaylistItem
import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistViewModelTest {
    @Test
    fun remoteAndCachedCopiesOfPlaylistAreDeduplicated() {
        val cached = PlaylistItem(id = "VLPL123", title = "Playlist", thumbnail = null)
        val remote = PlaylistItem(id = "PL123", title = "Playlist", thumbnail = null)

        assertEquals(listOf(cached), deduplicatePlaylists(listOf(cached, remote)))
    }
}
