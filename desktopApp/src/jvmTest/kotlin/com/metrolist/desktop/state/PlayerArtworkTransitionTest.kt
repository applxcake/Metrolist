/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PlayerArtworkTransitionTest {
    private fun testSong(
        id: String,
        thumbnail: String? = "https://thumb/$id",
        albumId: String? = null,
    ) = SongItem(
        id = id,
        title = id,
        artists = emptyList(),
        album = albumId?.let { AlbumTiny(id = it, name = "Album $it") },
        thumbnail = thumbnail,
    )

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
    fun `same song on another release refreshes both artwork sources`() {
        val retained =
            retainedArtworkUrls(
                previousSongId = "song",
                nextSongId = "song",
                previousAlbumId = "original",
                nextAlbumId = "deluxe",
                appleMusicArtworkUrl = "static",
                animatedCoverUrl = "animated",
                appleMusicArtworkEnabled = true,
                animatedCoversEnabled = true,
            )

        assertNull(retained.appleMusicArtworkUrl)
        assertNull(retained.animatedCoverUrl)
    }

    @Test
    fun `album metadata enrichment refreshes artwork for the same song`() {
        val retained =
            retainedArtworkUrls(
                previousSongId = "song",
                nextSongId = "song",
                previousAlbumId = null,
                nextAlbumId = "correct-album",
                appleMusicArtworkUrl = "wrong-static",
                animatedCoverUrl = "wrong-animated",
                appleMusicArtworkEnabled = true,
                animatedCoversEnabled = true,
            )

        assertNull(retained.appleMusicArtworkUrl)
        assertNull(retained.animatedCoverUrl)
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

    @Test
    fun `resolvedCurrentArtworkUrl returns Apple Music artwork only when song ID matches`() {
        val song = testSong(id = "song-1", thumbnail = "https://thumb/1")

        assertEquals(
            "https://apple/1",
            resolvedCurrentArtworkUrl(
                currentTrack = song,
                appleMusicArtworkUrl = "https://apple/1",
                appleMusicArtworkSongId = "song-1",
            ),
        )

        assertEquals(
            "https://thumb/1",
            resolvedCurrentArtworkUrl(
                currentTrack = song,
                appleMusicArtworkUrl = "https://apple/old",
                appleMusicArtworkSongId = "song-old",
            ),
        )

        assertEquals(
            "https://thumb/1",
            resolvedCurrentArtworkUrl(
                currentTrack = song,
                appleMusicArtworkUrl = null,
                appleMusicArtworkSongId = null,
            ),
        )

        assertNull(
            resolvedCurrentArtworkUrl(
                currentTrack = null,
                appleMusicArtworkUrl = "https://apple/1",
                appleMusicArtworkSongId = "song-1",
            ),
        )
    }

    @Test
    fun `resolvedAnimatedCoverUrl matches song id or album id`() {
        val songWithAlbum = testSong(id = "song-1", albumId = "album-1")
        val songWithoutAlbum = testSong(id = "song-2", albumId = null)

        assertEquals(
            "https://anim/song",
            resolvedAnimatedCoverUrl(
                currentTrack = songWithAlbum,
                animatedCoverUrl = "https://anim/song",
                animatedCoverSongId = "song-1",
                animatedCoverAlbumId = null,
            ),
        )

        assertEquals(
            "https://anim/album",
            resolvedAnimatedCoverUrl(
                currentTrack = songWithAlbum,
                animatedCoverUrl = "https://anim/album",
                animatedCoverSongId = "other-song",
                animatedCoverAlbumId = "album-1",
            ),
        )

        assertNull(
            resolvedAnimatedCoverUrl(
                currentTrack = songWithAlbum,
                animatedCoverUrl = "https://anim/old",
                animatedCoverSongId = "old-song",
                animatedCoverAlbumId = "old-album",
            ),
        )

        assertNull(
            resolvedAnimatedCoverUrl(
                currentTrack = songWithoutAlbum,
                animatedCoverUrl = "https://anim/album",
                animatedCoverSongId = "other-song",
                animatedCoverAlbumId = "album-1",
            ),
        )

        assertNull(
            resolvedAnimatedCoverUrl(
                currentTrack = null,
                animatedCoverUrl = "https://anim/1",
                animatedCoverSongId = "song-1",
                animatedCoverAlbumId = "album-1",
            ),
        )
    }
}
