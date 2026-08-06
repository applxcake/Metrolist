package com.metrolist.shared.spotifyimport

import meow.nyx.spotlib.PlaylistMeta
import meow.nyx.spotlib.TrackItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpotifyImportTest {
    @Test
    fun `session cookie parser returns only sp dc`() {
        assertEquals(
            "spotify-session-value",
            spotifySessionCookie("sp_t=device; sp_dc=spotify-session-value; other=value=with-equals"),
        )
        assertNull(spotifySessionCookie("sp_t=device; other=value"))
        assertNull(spotifySessionCookie("sp_dc="))
        assertNull(spotifySessionCookie(null))
    }

    @Test
    fun `spotify tracks become metadata import tracks`() {
        val tracks =
            SpotifyImportManager.tracksForImport(
                listOf(
                    TrackItem(
                        uri = "spotify:track:one",
                        name = "  Track title  ",
                        artists = listOf("Artist one", "Artist two"),
                    ),
                    TrackItem(uri = "spotify:track:blank", name = "  ", artists = listOf("Artist")),
                    TrackItem(uri = "spotify:episode:one", name = "Episode", type = "Episode"),
                    TrackItem(uri = "spotify:local:one", name = "Local song", isLocal = true),
                    TrackItem(uri = "spotify:track:blocked", name = "Blocked song", isPlayable = false),
                ),
            )

        assertEquals(
            listOf(SpotifyImportManager.ImportTrack("Track title", "Artist one, Artist two")),
            tracks,
        )
    }

    @Test
    fun `spotify playlist selection keeps account order and unique uris`() {
        val first = PlaylistMeta(uri = "spotify:playlist:first", name = "First")
        val second = PlaylistMeta(uri = "spotify:playlist:second", name = "Second")

        assertEquals(
            listOf(first, second),
            SpotifyImportManager.playlistsForImport(listOf(first, second, first.copy(name = "Duplicate"))),
        )
    }
}
