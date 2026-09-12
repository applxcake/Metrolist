package com.metrolist.desktop.utils

import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import kotlin.test.Test
import kotlin.test.assertEquals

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
    fun reportsControlCapabilitiesAsGuestLockChanges() {
        var guestLocked = false
        val player = MprisManager.MprisMediaPlayer { guestLocked }
        listOf(false, true, false).forEach { locked ->
            guestLocked = locked
            assertEquals(true, player.Get("org.mpris.MediaPlayer2.Player", "CanControl"))
            listOf("CanGoNext", "CanGoPrevious", "CanPlay", "CanPause", "CanSeek").forEach { capability ->
                assertEquals(!locked, player.Get("org.mpris.MediaPlayer2.Player", capability), capability)
            }
        }
    }
}
