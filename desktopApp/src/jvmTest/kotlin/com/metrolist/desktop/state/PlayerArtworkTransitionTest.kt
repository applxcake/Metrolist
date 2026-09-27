package com.metrolist.desktop.state

import com.metrolist.desktop.state.playback.resolvedAnimatedCoverUrl
import com.metrolist.desktop.state.playback.retainedAnimatedCoverUrl
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PlayerArtworkTransitionTest {
    private fun testSong(
        id: String,
        albumId: String? = null,
    ) = SongItem(
        id = id,
        title = id,
        artists = emptyList(),
        thumbnail = null,
        album = albumId?.let { AlbumTiny(id = it, name = "Album $it") },
    )

    @Test
    fun `retains animated cover only for the same song and release`() {
        assertEquals(
            "animated",
            retainedAnimatedCoverUrl(
                previousSongId = "song",
                nextSongId = "song",
                previousAlbumId = "album",
                nextAlbumId = "album",
                animatedCoverUrl = "animated",
                animatedCoversEnabled = true,
            ),
        )
        assertNull(
            retainedAnimatedCoverUrl(
                previousSongId = "song-1",
                nextSongId = "song-2",
                previousAlbumId = "album",
                nextAlbumId = "album",
                animatedCoverUrl = "animated",
                animatedCoversEnabled = true,
            ),
        )
        assertNull(
            retainedAnimatedCoverUrl(
                previousSongId = "song",
                nextSongId = "song",
                previousAlbumId = "album",
                nextAlbumId = "deluxe",
                animatedCoverUrl = "animated",
                animatedCoversEnabled = true,
            ),
        )
    }

    @Test
    fun `disabled animated covers retain nothing`() {
        assertNull(
            retainedAnimatedCoverUrl(
                previousSongId = "song",
                nextSongId = "song",
                previousAlbumId = "album",
                nextAlbumId = "album",
                animatedCoverUrl = "animated",
                animatedCoversEnabled = false,
            ),
        )
    }

    @Test
    fun `resolved animated cover requires the current song`() {
        val song = testSong(id = "song-1", albumId = "album-1")

        assertEquals(
            "https://anim/song",
            resolvedAnimatedCoverUrl(
                currentTrack = song,
                animatedCoverUrl = "https://anim/song",
                animatedCoverSongId = "song-1",
            ),
        )
        assertNull(
            resolvedAnimatedCoverUrl(
                currentTrack = song,
                animatedCoverUrl = "https://anim/old",
                animatedCoverSongId = "old-song",
            ),
        )
        assertNull(
            resolvedAnimatedCoverUrl(
                currentTrack = null,
                animatedCoverUrl = "https://anim/song",
                animatedCoverSongId = "song-1",
            ),
        )
    }
}
