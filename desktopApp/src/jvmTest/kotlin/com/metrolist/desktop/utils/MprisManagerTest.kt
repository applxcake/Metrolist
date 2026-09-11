package com.metrolist.desktop.utils

import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class MprisManagerTest {
    @Test
    fun publishesSongMetadata() {
        val player = MprisManager.MprisMediaPlayer()
        player.updateMetadata(
            SongItem(
                id = "song",
                title = "Song title",
                thumbnail = "https://example.com/art.jpg",
                artists = listOf(ArtistTiny("artist", "Artist name")),
                album = AlbumTiny("album", "Album name"),
                duration = 123,
            ),
        )

        val metadata = player.getMetadata()
        assertEquals("/com/metrolist/track/736f6e67", metadata.getValue("mpris:trackid").value.toString())
        assertEquals("Song title", metadata.getValue("xesam:title").value)
        assertEquals(listOf("Artist name"), (metadata.getValue("xesam:artist").value as Array<*>).toList())
        assertEquals("Album name", metadata.getValue("xesam:album").value)
        assertEquals("https://example.com/art.jpg", metadata.getValue("mpris:artUrl").value)
        assertEquals(123_000_000L, metadata.getValue("mpris:length").value)
    }

    @Test
    fun fillsMissingQuickPickDurationFromPlayback() {
        val song =
            SongItem(
                id = "song",
                title = "Song title",
                thumbnail = null,
                artists = listOf(ArtistTiny("artist", "Artist name")),
                album = null,
                duration = null,
            )

        assertEquals(210L, MprisManager.songWithPlaybackDuration(song, 210_999L)?.duration)
    }

    @Test
    fun reportsControlCapabilities() {
        val player = MprisManager.MprisMediaPlayer { true }
        assertEquals(true, player.Get("org.mpris.MediaPlayer2.Player", "CanControl"))
        assertEquals(true, player.Get("org.mpris.MediaPlayer2.Player", "CanGoNext"))
        assertEquals(true, player.Get("org.mpris.MediaPlayer2.Player", "CanGoPrevious"))
        assertEquals(true, player.Get("org.mpris.MediaPlayer2.Player", "CanPlay"))
        assertEquals(true, player.Get("org.mpris.MediaPlayer2.Player", "CanPause"))
        assertEquals(true, player.Get("org.mpris.MediaPlayer2.Player", "CanSeek"))
        assertFalse(MprisManager.MprisMediaPlayer { false }.Get("org.mpris.MediaPlayer2.Player", "CanSeek"))
    }
}
