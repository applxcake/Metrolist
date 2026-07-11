package com.metrolist.desktop.utils

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DownloadStorageTest {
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
