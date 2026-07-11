package com.metrolist.android.playback

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutomotiveMediaIdsTest {
    @Test
    fun encodedIdsRoundTripReservedCharacters() {
        val rawId = "VL:playlist/id+with=characters"

        assertEquals(rawId, AutomotiveMediaIds.songId(AutomotiveMediaIds.song(rawId)))
        assertEquals(rawId, AutomotiveMediaIds.albumId(AutomotiveMediaIds.album(rawId)))
        assertEquals(rawId, AutomotiveMediaIds.artistId(AutomotiveMediaIds.artist(rawId)))
        assertEquals(rawId, AutomotiveMediaIds.localPlaylistId(AutomotiveMediaIds.localPlaylist(rawId)))
        assertEquals(rawId, AutomotiveMediaIds.youtubePlaylistId(AutomotiveMediaIds.youtubePlaylist(rawId)))
        assertEquals(rawId, AutomotiveMediaIds.pinnedLocalPlaylistId(AutomotiveMediaIds.pinnedLocalPlaylist(rawId)))
        assertEquals(rawId, AutomotiveMediaIds.pinnedYoutubePlaylistId(AutomotiveMediaIds.pinnedYoutubePlaylist(rawId)))
        assertEquals(rawId, AutomotiveMediaIds.pinnedAutoPlaylistId(AutomotiveMediaIds.pinnedAutoPlaylist(rawId)))
    }

    @Test
    fun decoderRejectsWrongOrMalformedType() {
        assertNull(AutomotiveMediaIds.albumId(AutomotiveMediaIds.song("song")))
        assertNull(AutomotiveMediaIds.songId("auto:song:not-valid-base64!"))
    }

    @Test
    fun pagingHandlesBoundsAndOverflow() {
        val items = (0 until 10).toList()

        assertEquals(listOf(0, 1, 2), AutomotivePaging.page(items, page = 0, pageSize = 3))
        assertEquals(listOf(9), AutomotivePaging.page(items, page = 3, pageSize = 3))
        assertEquals(emptyList<Int>(), AutomotivePaging.page(items, page = 4, pageSize = 3))
        assertEquals(emptyList<Int>(), AutomotivePaging.page(items, page = Int.MAX_VALUE, pageSize = Int.MAX_VALUE))
        assertEquals(emptyList<Int>(), AutomotivePaging.page(items, page = -1, pageSize = 3))
        assertEquals(emptyList<Int>(), AutomotivePaging.page(items, page = 0, pageSize = 0))
    }
}
