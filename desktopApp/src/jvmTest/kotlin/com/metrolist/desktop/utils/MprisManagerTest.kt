package com.metrolist.desktop.utils

import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.utils.OsUtil
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.interfaces.Properties
import org.junit.Assume.assumeTrue
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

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
    fun acceptsOnlySupportedYoutubeWatchUris() {
        assertEquals("abcdefghijk", youtubeVideoId("https://music.youtube.com/watch?v=abcdefghijk"))
        assertEquals("abcdefghijk", youtubeVideoId("HTTPS://music.youtube.com/watch?v=abcdefghijk"))
        assertEquals("abcdefghijk", youtubeVideoId("https://youtu.be/abcdefghijk"))
        assertNull(youtubeVideoId("http://music.youtube.com/watch?v=abcdefghijk"))
        assertNull(youtubeVideoId("https://example.com/watch?v=abcdefghijk"))
        assertNull(youtubeVideoId("https://music.youtube.com/watch?v=short"))
    }

    @Test
    fun reportsControlCapabilitiesAsGuestAndTrackStateChange() {
        var guestLocked = false
        var hasTrack = true
        val player = MprisManager.MprisMediaPlayer({ guestLocked }, { hasTrack })
        listOf(false, true, false).forEach { locked ->
            guestLocked = locked
            assertEquals(!locked, player.Get("org.mpris.MediaPlayer2.Player", "CanControl"))
            listOf("CanGoNext", "CanGoPrevious", "CanPlay", "CanPause", "CanSeek").forEach { capability ->
                assertEquals(!locked, player.Get("org.mpris.MediaPlayer2.Player", capability), capability)
            }
        }

        hasTrack = false
        assertEquals(false, player.Get("org.mpris.MediaPlayer2.Player", "CanControl"))
    }

    @Test
    fun exportsPropertiesAndCapabilityChangesOnARealSessionBus() {
        assumeTrue(OsUtil.isLinux)
        val daemon =
            ProcessBuilder("dbus-daemon", "--session", "--nofork", "--nopidfile", "--print-address=1")
                .redirectErrorStream(true)
                .start()
        try {
            val address = daemon.inputStream.bufferedReader().readLine()
            assertTrue(address.isNotBlank())
            val name = "org.mpris.MediaPlayer2.metrolist.test${ProcessHandle.current().pid()}"
            val server = DBusConnectionBuilder.forAddress(address).withShared(false).build()
            try {
                server.requestBusName(name)
                var guestLocked = false
                var hasTrack = false
                val player = MprisManager.MprisMediaPlayer({ guestLocked }, { hasTrack })
                server.exportObject("/org/mpris/MediaPlayer2", player)
                val client = DBusConnectionBuilder.forAddress(address).withShared(false).build()
                try {
                    val fallbackName = requestMprisBusName(client, name)
                    assertEquals("$name.instance${ProcessHandle.current().pid()}", fallbackName)
                    val remote =
                        client.getRemoteObject(
                            name,
                            "/org/mpris/MediaPlayer2",
                            Properties::class.java,
                        )
                    assertEquals("Metrolist", remote.Get("org.mpris.MediaPlayer2", "Identity"))
                    assertEquals(false, remote.Get("org.mpris.MediaPlayer2.Player", "CanControl"))

                    val changes = LinkedBlockingQueue<Properties.PropertiesChanged>()
                    client.addSigHandler(Properties.PropertiesChanged::class.java) { changes.offer(it) }.use {
                        listOf(false, true, false).forEachIndexed { index, expected ->
                            when (index) {
                                1 -> hasTrack = true
                                2 -> guestLocked = true
                            }
                            sendMprisPropertyChanges(
                                server,
                                "org.mpris.MediaPlayer2.Player",
                                player.controlCapabilityProperties(),
                            )
                            val change = changes.poll(5, TimeUnit.SECONDS)
                            assertEquals("org.mpris.MediaPlayer2.Player", change?.interfaceName)
                            assertEquals(
                                setOf("CanControl", "CanPlay", "CanPause", "CanSeek", "CanGoNext", "CanGoPrevious"),
                                change?.propertiesChanged?.keys?.toSet(),
                            )
                            assertEquals(
                                change?.propertiesChanged?.values?.all { it.value == expected },
                                true,
                            )
                        }
                    }
                    client.releaseBusName(fallbackName)
                } finally {
                    client.disconnect()
                }
                server.unExportObject("/org/mpris/MediaPlayer2")
                server.releaseBusName(name)
            } finally {
                server.disconnect()
            }
        } finally {
            daemon.destroy()
            if (!daemon.waitFor(5, TimeUnit.SECONDS)) daemon.destroyForcibly()
        }
    }
}
