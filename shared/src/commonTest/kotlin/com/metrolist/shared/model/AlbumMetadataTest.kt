package com.metrolist.shared.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AlbumMetadataTest {
    @Test
    fun durationRequiresAnAuthoritativeTotalOrEveryTrack() {
        val album = AlbumItem("album", "Album", null, emptyList(), songCount = 2)
        val song = SongItem("song", "Song", null, emptyList(), null, duration = 120)
        assertNull(albumTotalDuration(album, listOf(song)))
        assertNull(albumTotalDuration(album, listOf(song, song.copy(duration = null))))
        assertNull(albumTotalDuration(album, listOf(song, song.copy(duration = -1))))
        assertEquals(240L, albumTotalDuration(album, listOf(song, song)))
        assertEquals(300L, albumTotalDuration(album.copy(duration = 300), listOf(song)))
        assertNull(albumTotalDuration(album.copy(songCount = null), listOf(song)))
    }
}
