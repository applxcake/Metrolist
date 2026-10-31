package com.metrolist.android.playback

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.IOException
import java.nio.file.Files

class DownloadFileNamingTest {
    @Test
    fun collidingPublicNamesNeverOverwriteAnotherRecording() {
        val directory = Files.createTempDirectory("public-audio").toFile()
        try {
            val paths =
                listOf("abcdefgh001", "abcdefgh002", "abcdefgh003").map { id ->
                    val source = directory.resolve("$id.tmp").apply { writeText(id) }
                    moveAudioToDirectory(source, directory, "Artist - Title.mp3")
                }
            assertEquals(3, paths.toSet().size)
            assertEquals(listOf("abcdefgh001", "abcdefgh002", "abcdefgh003"), paths.map { File(it).readText() })
            val replacement = directory.resolve("replacement.tmp").apply { writeText("new") }
            moveAudioToDirectory(replacement, directory, "Artist - Title.mp3")
            assertEquals("abcdefgh001", File(paths.first()).readText())
            repeat(2) { index ->
                val source = directory.resolve("short-$index.tmp").apply { writeText(index.toString()) }
                assertEquals(index.toString(), File(moveAudioToDirectory(source, directory, "x.mp3")).readText())
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun publicAudioRemuxPreservesMetadataAndKeepsOriginalOnFailure() {
        val directory = Files.createTempDirectory("audio-remux").toFile()
        val metadata = OpusMetadata("Title", "Artist", "Album")
        try {
            for (name in listOf("cache.tmp", "download.tmp", "download.migrate.tmp")) {
                val source = directory.resolve(name).apply { writeText("webm") }
                val (stored, mime) =
                    prepareStoredAudio(source, "audio/webm; codecs=opus", true, metadata) { input, output, tags ->
                        assertEquals("webm", input.readText())
                        assertEquals(metadata, tags)
                        output.writeBytes(opusTagsPacket(tags))
                        true
                    }
                assertEquals("audio/ogg", mime)
                assertFalse(source.exists())
                assertTrue(stored.readText().contains("TITLE=Title"))
            }
            val source = directory.resolve("failure.tmp").apply { writeText("original") }
            val result =
                prepareStoredAudio(source, "audio/webm", true, metadata) { _, output, _ ->
                    output.writeText("partial")
                    false
                }
            assertEquals(source to "audio/webm", result)
            assertEquals("original", source.readText())
            assertFalse(directory.resolve("failure.opus.tmp").exists())
            for ((mime, publicStorage) in listOf("audio/mp4" to true, "audio/webm" to false)) {
                assertEquals(
                    source to mime,
                    prepareStoredAudio(source, mime, publicStorage, metadata) { _, _, _ ->
                        error("Private storage and non-WebM audio must not be remuxed")
                    },
                )
            }
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun requiredRemuxNeverReturnsWebmAndCleansPartialOutput() {
        val directory = Files.createTempDirectory("required-remux").toFile()
        val source = directory.resolve("cache.tmp").apply { writeText("original") }
        try {
            for (throws in listOf(false, true)) {
                assertThrows(IOException::class.java) {
                    prepareStoredAudio(
                        source,
                        "audio/webm",
                        true,
                        OpusMetadata("Title", "Artist", null),
                        requireRemux = true,
                    ) { _, output, _ ->
                        output.writeText("partial")
                        if (throws) throw IOException("Extraction failed")
                        false
                    }
                }
                assertEquals("original", source.readText())
                assertEquals(listOf(source), directory.listFiles()!!.toList())
            }
        } finally {
            directory.deleteRecursively()
        }
    }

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
