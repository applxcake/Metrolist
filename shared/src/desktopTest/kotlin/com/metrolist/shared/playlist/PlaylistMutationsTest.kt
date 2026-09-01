package com.metrolist.shared.playlist

import com.metrolist.shared.db.entities.PlaylistEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaylistMutationsTest {
    @Test
    fun localPlaylistsNeverResolveToRemoteMutationIds() {
        assertNull(remotePlaylistId(PlaylistEntity(id = "LP123", name = "Local", isLocal = true), "LP123"))
        assertNull(remotePlaylistId(PlaylistEntity(id = "LP456", name = "Legacy local"), "LP456"))
        assertNull(remotePlaylistId(null, "LP789"))
    }

    @Test
    fun remotePlaylistsUseNormalizedBrowseIds() {
        val playlist = PlaylistEntity(name = "Remote", browseId = "VLPL123", isEditable = true)

        assertEquals("PL123", remotePlaylistId(playlist, playlist.id))
        assertEquals("PL456", remotePlaylistId(null, "VLPL456"))
    }
}
