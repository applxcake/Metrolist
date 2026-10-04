package com.metrolist.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class LocalPlaylistArtworkTest {
    @Test
    fun artworkFollowsFirstFourDistinctAvailableSongCoversOnlyForLocalPlaylists() {
        val songs =
            listOf(null, "", " ", "a", "a", "b", "c", "d", "e").mapIndexed { index, thumbnail ->
                SongItem(id = "$index", title = "$index", thumbnail = thumbnail, artists = emptyList(), album = null)
            }
        val local = PlaylistItem(id = "LPtest", title = "Local", thumbnail = null, isLocal = true)
        val illustrated = local.withLocalArtwork(songs)
        assertEquals(listOf("a", "b", "c", "d"), illustrated.artworkThumbnails)
        assertEquals(listOf("e", "d", "c", "b"), illustrated.withLocalArtwork(songs.reversed()).artworkThumbnails)
        assertEquals(emptyList(), illustrated.withLocalArtwork(emptyList()).artworkThumbnails)
        val remote = local.copy(id = "PLremote", thumbnail = "remote-cover", isLocal = false)
        assertSame(remote, remote.withLocalArtwork(songs))
    }
}
