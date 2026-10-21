package com.metrolist.desktop.storage

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.ffmpeg.DirectPlaybackCache
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.russhwolf.settings.PropertiesSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import java.util.Properties
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlaybackCachePromotionTest {
    @Test
    fun playbackCapturePublishesCacheAndSuppliesMatchingDownloadBytes() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(PropertiesSettings(Properties())))
            val id = "tee-${UUID.randomUUID()}"
            val bytes = ByteArray(4096) { (it % 251).toByte() }
            val resource =
                PlaybackResource(
                    id,
                    "https://invalid.example.test/must-not-fetch",
                    emptyMap(),
                    null,
                    null,
                    contentLengthBytes = bytes.size.toLong(),
                    itag = 140,
                    mimeType = "audio/mp4",
                    codecs = "mp4a.40.2",
                )
            val destination = File(SongCacheManager.cacheDir, "$id.download.tmp")
            val capture = DirectPlaybackCache.begin(resource, File(SongCacheManager.cacheDir, "playback-tee"), 8192)!!
            try {
                capture.record(0, bytes, bytes.size.toLong())
                SongCacheManager.cacheSong(SongItem(id, "Track", null, listOf(ArtistTiny("artist", "Artist")), null), resource)
                withTimeout(5000) {
                    while (!SongCacheManager.isSongCached(id)) delay(10)
                }
                assertFalse(SongCacheManager.copyCachedAudio(resource.copy(itag = 141), destination))
                assertTrue(SongCacheManager.copyCachedAudio(resource, destination))
                assertContentEquals(bytes, destination.readBytes())
                assertTrue(SongCacheManager.isSongCached(id))
            } finally {
                capture.close()
                SongCacheManager.removeSongFromCache(id)
                destination.delete()
                Settings.replaceSharedForTest(null)
            }
        }
}
