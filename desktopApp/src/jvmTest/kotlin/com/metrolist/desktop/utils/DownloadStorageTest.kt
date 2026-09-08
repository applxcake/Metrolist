package com.metrolist.desktop.utils

import com.metrolist.shared.youtube.playback.PlaybackResource
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DownloadStorageTest {
    @Test
    fun audioFileNamesAreHumanReadableAndCrossPlatformSafe() {
        assertEquals(
            "Song _ Name by Artist_ Name",
            DownloadManager.buildAudioBaseName("Song / Name", "Artist: Name", "videoId"),
        )
        assertEquals("_CON", DownloadManager.buildAudioBaseName("CON", "", "videoId"))
        assertEquals("videoId", DownloadManager.buildAudioBaseName("", "", "videoId"))
    }

    @Test
    fun songIdsAllowOnlySafeFileNameCharacters() {
        assertTrue(DownloadManager.isValidSongId("dQw4w9WgXcQ"))
        assertTrue(DownloadManager.isValidSongId("LM_track-1"))
        assertFalse(DownloadManager.isValidSongId("../outside"))
        assertFalse(DownloadManager.isValidSongId("folder/song"))
        assertFalse(DownloadManager.isValidSongId("folder\\song"))
        assertFalse(DownloadManager.isValidSongId(""))
    }

    @Test
    fun manifestsAreNotTreatedAsDownloadableMediaFiles() {
        val resource = PlaybackResource("video", "https://example.com/audio", emptyMap(), null, null)
        assertTrue(resource.isDirectFile)
        assertFalse(resource.copy(mimeType = "application/x-mpegURL").isDirectFile)
        assertFalse(resource.copy(mimeType = "application/vnd.apple.mpegurl").isDirectFile)
        assertFalse(resource.copy(mimeType = "application/dash+xml").isDirectFile)
        assertFalse(resource.copy(url = "https://example.com/live.m3u8?token=value").isDirectFile)
        assertFalse(resource.copy(url = "https://example.com/stream.mpd?token=value").isDirectFile)
    }

    @Test
    fun byteRangesRequireExactBoundedContentRange() {
        assertEquals(HttpByteRange(0, 0, 100), parseHttpByteRange("bytes 0-0/100"))
        assertEquals(HttpByteRange(10, 19, 100), parseHttpByteRange("bytes 10-19/100"))
        assertEquals(null, parseHttpByteRange("bytes 10-100/100"))
        assertEquals(null, parseHttpByteRange("garbage"))
    }

    @Test
    fun macArtworkAcceptsOnlyTrustedHttpsHosts() {
        assertTrue(isTrustedMacArtworkUrl("https://i.ytimg.com/vi/id/default.jpg"))
        assertTrue(isTrustedMacArtworkUrl("https://lh3.googleusercontent.com/image"))
        assertFalse(isTrustedMacArtworkUrl("http://i.ytimg.com/image"))
        assertFalse(isTrustedMacArtworkUrl("https://ytimg.com.attacker.invalid/image"))
        assertFalse(isTrustedMacArtworkUrl("file:///tmp/image.png"))
    }

    @Test
    fun promotionReplacesDestinationAndRemovesTempFile() {
        val directory = Files.createTempDirectory("metrolist-download-test").toFile()
        try {
            val temp = directory.resolve("track.tmp").apply { writeBytes(ByteArray(2048) { 1 }) }
            val destination = directory.resolve("track.audio").apply { writeBytes(byteArrayOf(9)) }

            assertTrue(DownloadManager.promoteTempFile(temp, destination, minimumBytes = 1024))
            assertFalse(temp.exists())
            assertContentEquals(ByteArray(2048) { 1 }, destination.readBytes())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun promotionRejectsIncompleteTempFile() {
        val directory = Files.createTempDirectory("metrolist-download-test").toFile()
        try {
            val temp = directory.resolve("track.tmp").apply { writeBytes(ByteArray(32)) }
            val destination = directory.resolve("track.audio")

            assertFalse(DownloadManager.promoteTempFile(temp, destination, minimumBytes = 1024))
            assertFalse(destination.exists())
        } finally {
            directory.deleteRecursively()
        }
    }
}
