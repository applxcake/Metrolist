/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PlayerArtworkTransitionTest {
    @Test
    fun `same album retains animated cover but refreshes static artwork`() {
        val retained =
            retainedArtworkUrls(
                previousSongId = "song-1",
                nextSongId = "song-2",
                previousAlbumId = "album",
                nextAlbumId = "album",
                appleMusicArtworkUrl = "static",
                animatedCoverUrl = "animated",
                appleMusicArtworkEnabled = true,
                animatedCoversEnabled = true,
            )

        assertNull(retained.appleMusicArtworkUrl)
        assertEquals("animated", retained.animatedCoverUrl)
    }

    @Test
    fun `same song retains both artwork sources`() {
        val retained =
            retainedArtworkUrls(
                previousSongId = "song",
                nextSongId = "song",
                previousAlbumId = "album",
                nextAlbumId = "album",
                appleMusicArtworkUrl = "static",
                animatedCoverUrl = "animated",
                appleMusicArtworkEnabled = true,
                animatedCoversEnabled = true,
            )

        assertEquals("static", retained.appleMusicArtworkUrl)
        assertEquals("animated", retained.animatedCoverUrl)
    }

    @Test
    fun `disabled sources and unrelated tracks retain nothing`() {
        val disabled =
            retainedArtworkUrls(
                previousSongId = "song",
                nextSongId = "song",
                previousAlbumId = "album",
                nextAlbumId = "album",
                appleMusicArtworkUrl = "static",
                animatedCoverUrl = "animated",
                appleMusicArtworkEnabled = false,
                animatedCoversEnabled = false,
            )
        val unrelated =
            retainedArtworkUrls(
                previousSongId = "song-1",
                nextSongId = "song-2",
                previousAlbumId = "album-1",
                nextAlbumId = "album-2",
                appleMusicArtworkUrl = "static",
                animatedCoverUrl = "animated",
                appleMusicArtworkEnabled = true,
                animatedCoversEnabled = true,
            )

        assertNull(disabled.appleMusicArtworkUrl)
        assertNull(disabled.animatedCoverUrl)
        assertNull(unrelated.appleMusicArtworkUrl)
        assertNull(unrelated.animatedCoverUrl)
    }
}
