package com.metrolist.desktop.storage

import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsWithProvider
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.youtube.playback.PlaybackResource
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import java.nio.file.DirectoryNotEmptyException
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DownloadStorageTest {
    @Test
    fun downloadLyricsUseTheSameMillisecondsAsPlayback() =
        runBlocking {
            val requests = mutableListOf<Long?>()
            val fetcher =
                object : LyricsFetcher {
                    override suspend fun getLyrics(
                        title: String,
                        artist: String,
                        duration: Long?,
                        album: String?,
                        videoId: String?,
                        provider: LyricsProvider,
                    ): LyricsWithProvider {
                        requests.add(duration)
                        return LyricsWithProvider("[00:01.00]Here comes the morning light", provider.name)
                    }
                }
            HttpClient(CIO).use { client ->
                val repository = LyricsRepository(fetcher, LyricsTranslationClient(client))
                val song = SongItem("song", "Song", null, emptyList(), null, duration = 240)
                val providers = listOf(LyricsProvider.LYPRIO)
                repository.prefetchDownloadLyrics(song, providers)
                repository.getLyrics(song.id, song.title, "", (song.duration ?: 0) * 1000L, preferredProviders = providers)
                assertEquals(listOf<Long?>(240_000L, 240_000L), requests)
                requests.clear()
                repository.prefetchDownloadLyrics(song.copy(duration = null), providers)
                assertEquals(listOf<Long?>(null), requests)
            }
        }

    @Test
    fun deletionPropagatesFailureAndAllowsRetryWithAlreadyMissingFiles() {
        val directory = Files.createTempDirectory("metrolist-delete-test").toFile()
        try {
            val thumbnail = directory.resolve("thumbnail").apply { writeText("image") }
            val blocked = directory.resolve("audio").apply { mkdir() }
            val child = blocked.resolve("busy").apply { writeText("data") }
            assertFailsWith<DirectoryNotEmptyException> { deleteDownloadFiles(listOf(thumbnail, blocked)) }
            assertFalse(thumbnail.exists())
            assertTrue(child.exists())
            child.delete()
            deleteDownloadFiles(listOf(thumbnail, blocked))
            assertFalse(blocked.exists())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun savedAudioMetadataRetainsLoudnessAndReadsOlderIndexes() {
        val cached =
            CachedSongEntry(
                "song",
                "Title",
                "Artist",
                "/audio",
                fileSize = 1000,
                cachedAt = 0,
                loudnessDb = 2.0,
                perceptualLoudnessDb = -17.0,
            )
        val download =
            DownloadedFile("song", "Title", "Artist", null, "/audio", null, null, 0, loudnessDb = 2.0, perceptualLoudnessDb = -17.0)
        val resources =
            listOf(
                Json.decodeFromString<CachedSongEntry>(Json.encodeToString(cached)).toPlaybackResource(),
                Json.decodeFromString<DownloadedFile>(Json.encodeToString(download)).toPlaybackResource(),
            )
        resources.forEach {
            assertEquals(2.0, it.loudnessDb)
            assertEquals(-17.0, it.perceptualLoudnessDb)
            assertEquals("/audio", it.url)
        }
        val oldCacheJson = Json.encodeToString(cached.copy(loudnessDb = null, perceptualLoudnessDb = null))
        val oldDownloadJson = Json.encodeToString(download.copy(loudnessDb = null, perceptualLoudnessDb = null))
        assertFalse(oldCacheJson.contains("loudnessDb"))
        assertFalse(oldDownloadJson.contains("loudnessDb"))
        assertEquals(null, Json.decodeFromString<CachedSongEntry>(oldCacheJson).toPlaybackResource().perceptualLoudnessDb)
        assertEquals(null, Json.decodeFromString<DownloadedFile>(oldDownloadJson).toPlaybackResource().perceptualLoudnessDb)
    }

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
    fun playlistDownloadStateRequiresEveryLoadedSongToFinish() {
        val songs =
            listOf(
                SongItem("first", "First", null, emptyList(), null),
                SongItem("second", "Second", null, emptyList(), null),
            )

        assertEquals(DownloadState.NOT_DOWNLOADED, playlistDownloadState(emptyList(), emptyMap()))
        assertEquals(DownloadState.NOT_DOWNLOADED, playlistDownloadState(songs, mapOf("first" to DownloadState.DOWNLOADED)))
        assertEquals(
            DownloadState.DOWNLOADING,
            playlistDownloadState(songs, mapOf("first" to DownloadState.DOWNLOADED, "second" to DownloadState.QUEUED)),
        )
        assertEquals(
            DownloadState.DOWNLOADED,
            playlistDownloadState(songs, mapOf("first" to DownloadState.DOWNLOADED, "second" to DownloadState.DOWNLOADED)),
        )
        assertEquals(
            75,
            playlistDownloadProgress(
                songs,
                mapOf("first" to DownloadState.DOWNLOADED, "second" to DownloadState.DOWNLOADING),
                mapOf("second" to 0.5f),
            ),
        )
    }

    @Test
    fun deletingDownloadsCancelsTheirTrackedEnrichmentJobs() {
        val active = Job()
        val enrichment = Job()
        val retained = Job()
        val activeJobs = mutableMapOf<String, Job>("delete" to active)
        val enrichmentJobs = mutableMapOf<String, Job>("delete" to enrichment, "keep" to retained)

        cancelDownloadJobs(setOf("delete"), activeJobs)
        cancelDownloadJobs(setOf("delete"), enrichmentJobs)

        assertTrue(active.isCancelled)
        assertTrue(enrichment.isCancelled)
        assertFalse(retained.isCancelled)
        assertEquals(setOf("keep"), enrichmentJobs.keys)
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
