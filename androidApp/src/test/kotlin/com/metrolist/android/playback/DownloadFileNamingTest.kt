package com.metrolist.android.playback

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadFileNamingTest {
    @Test
    fun sharedDownloadNamesAreReadableAndFilesystemSafe() {
        val song =
            SongItem(
                id = "video-id",
                title = "Title: Live?",
                thumbnail = null,
                artists = listOf(ArtistTiny(null, "Artist/Guest")),
                album = null,
            )

        assertEquals("Artist_Guest - Title_ Live_", downloadFileBaseName(song))
    }

    @Test
    fun opusTagsContainSongMetadata() {
        val packet = opusTagsPacket(OpusMetadata(title = "Title", artist = "Artist", album = "Album")).decodeToString()

        assertTrue(packet.startsWith("OpusTags"))
        assertTrue("TITLE=Title" in packet)
        assertTrue("ARTIST=Artist" in packet)
        assertTrue("ALBUM=Album" in packet)
    }
}
