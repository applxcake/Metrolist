package com.metrolist.android.playlistimport

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistImportManagerTest {
    @Test
    fun parsesQuotedCsvAndYouTubeLinks() {
        val tracks =
            PlaylistImportManager.parseCsv(
                """
                Track name,Artist name,URL
"Song, One",Artist,https://music.youtube.com/watch?v=abcdefghijk
Song Two,"Artist Two",
                """.trimIndent(),
            )

        assertEquals("Song, One", tracks[0].title)
        assertEquals("abcdefghijk", tracks[0].videoId)
        assertEquals("Artist Two", tracks[1].artist)
    }

    @Test
    fun parsesPlaylistUrlAndBrowseId() {
        assertEquals("PL1234567890", PlaylistImportManager.parsePlaylistId("https://youtube.com/playlist?list=PL1234567890"))
        assertEquals("PL1234567890", PlaylistImportManager.parsePlaylistId("VLPL1234567890"))
    }
}
