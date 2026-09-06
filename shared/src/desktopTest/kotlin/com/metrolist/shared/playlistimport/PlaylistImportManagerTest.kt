package com.metrolist.shared.playlistimport

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaylistImportManagerTest {
    @Test
    fun parsesQuotedCsvAndYouTubeLinks() {
        val tracks =
            PlaylistImportManager.parseCsv(
                """
                Track name,Artist name,URL
"Song, One",Artist,https:  // music.youtube.com/watch?v=abcdefghijk
Song Two,"Artist Two",
                """.trimIndent(),
            )

        assertEquals("Song, One", tracks[0].title)
        assertEquals("abcdefghijk", tracks[0].videoId)
        assertEquals("Artist Two", tracks[1].artist)
    }

    @Test
    fun skipsRemoteMembershipScanForNewPlaylist() {
        assertEquals(false, PlaylistImportManager.shouldLoadRemotePlaylistSongs("new-id", "new-id"))
        assertEquals(true, PlaylistImportManager.shouldLoadRemotePlaylistSongs("existing-id", null))
        assertEquals(false, PlaylistImportManager.shouldLoadRemotePlaylistSongs(null, null))
    }

    @Test
    fun retriesTrackResolutionTwice() {
        assertEquals(true, PlaylistImportManager.shouldRetryTrackResolution(0))
        assertEquals(true, PlaylistImportManager.shouldRetryTrackResolution(1))
        assertEquals(false, PlaylistImportManager.shouldRetryTrackResolution(2))
    }

    @Test
    fun retriesRemoteMutationOnlyAfterAConclusiveMembershipCheck() {
        assertEquals(true, PlaylistImportManager.shouldRetryRemoteAdd(0, verificationSucceeded = true))
        assertEquals(true, PlaylistImportManager.shouldRetryRemoteAdd(1, verificationSucceeded = true))
        assertEquals(false, PlaylistImportManager.shouldRetryRemoteAdd(2, verificationSucceeded = true))
        assertEquals(false, PlaylistImportManager.shouldRetryRemoteAdd(0, verificationSucceeded = false))
    }

    @Test
    fun parsesPlaylistUrlAndBrowseId() {
        assertEquals("PL1234567890", PlaylistImportManager.parsePlaylistId("https://youtube.com/playlist?list=PL1234567890"))
        assertEquals("PL1234567890", PlaylistImportManager.parsePlaylistId("VLPL1234567890"))
    }
}
