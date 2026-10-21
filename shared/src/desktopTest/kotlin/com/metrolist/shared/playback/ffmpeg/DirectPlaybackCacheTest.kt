package com.metrolist.shared.playback.ffmpeg

import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DirectPlaybackCacheTest {
    @Test
    fun clearingReleasesWaitersAndDiscardsCompleteAndPartialFiles() =
        runBlocking {
            val directory = Files.createTempDirectory("playback-tee-test").toFile()
            try {
                val complete = resource("clear-complete", 2048)
                val partial = resource("clear-partial", 2048)
                DirectPlaybackCache.begin(complete, directory, 8192)!!.record(0, ByteArray(2048), 2048)
                val capture = DirectPlaybackCache.begin(partial, directory, 8192)!!
                capture.record(0, ByteArray(1024), 2048)
                DirectPlaybackCache.clear()
                assertTrue(capture.finished.isCompleted)
                assertFalse(DirectPlaybackCache.copyComplete(complete, directory.resolve("bad.audio")))
                assertTrue(directory.listFiles().orEmpty().isEmpty())
            } finally {
                directory.deleteRecursively()
            }
        }

    @Test
    fun validatedPlaybackRangesAreReusedWithoutAnotherRequest() =
        runBlocking {
            val directory = Files.createTempDirectory("playback-tee-test").toFile()
            val bytes = ByteArray(4096) { (it % 251).toByte() }
            val resource = resource("complete", bytes.size.toLong())
            val capture = DirectPlaybackCache.begin(resource, directory, 8192)!!
            var requests = 0
            val client =
                OkHttpClient
                    .Builder()
                    .addInterceptor { chain ->
                        requests++
                        val range =
                            chain
                                .request()
                                .header("Range")!!
                                .removePrefix("bytes=")
                                .split('-')
                        val start = range[0].toInt()
                        val end = range[1].toInt()
                        Response
                            .Builder()
                            .request(chain.request())
                            .protocol(Protocol.HTTP_1_1)
                            .code(206)
                            .message("Partial Content")
                            .header("Content-Range", "bytes $start-$end/${bytes.size}")
                            .body(bytes.copyOfRange(start, end + 1).toResponseBody())
                            .build()
                    }.build()
            try {
                HttpRangeInputStream(client, resource.url, emptyMap(), bytes.size.toLong(), chunkSize = 1024, cacheCapture = capture).use {
                    // A tail probe followed by sequential playback must merge overlapping coverage.
                    it.readAtMediaPosition(3072, ByteArray(1024), 0, 1024)
                    assertContentEquals(bytes, it.readBytes())
                }
                DirectPlaybackCache.awaitCompletion(resource)
                val destination = directory.resolve("cached.audio")
                assertTrue(DirectPlaybackCache.copyComplete(resource, destination))
                assertContentEquals(bytes, destination.readBytes())
                assertTrue(requests <= 5)
                assertFalse(DirectPlaybackCache.copyComplete(resource, directory.resolve("second.audio")))
            } finally {
                capture.discard()
                directory.deleteRecursively()
            }
        }

    @Test
    fun holesAndChangedLengthsNeverPublish() =
        runBlocking {
            val directory = Files.createTempDirectory("playback-tee-test").toFile()
            try {
                for (changedSize in listOf(false, true)) {
                    val resource = resource("partial-$changedSize", 4096)
                    val capture = DirectPlaybackCache.begin(resource, directory, 8192)!!
                    capture.record(0, ByteArray(1024), 4096)
                    capture.record(2048, ByteArray(2048), if (changedSize) 5000 else 4096)
                    capture.close()
                    DirectPlaybackCache.awaitCompletion(resource)
                    assertFalse(DirectPlaybackCache.copyComplete(resource, directory.resolve("bad.audio")))
                }
                assertTrue(directory.listFiles().orEmpty().isEmpty())
            } finally {
                directory.deleteRecursively()
            }
        }

    @Test
    fun identityAndBudgetMustMatch() =
        runBlocking {
            val directory = Files.createTempDirectory("playback-tee-test").toFile()
            val resource = resource("identity", 2048)
            try {
                assertTrue(DirectPlaybackCache.begin(resource, directory, 1024) == null)
                val capture = DirectPlaybackCache.begin(resource, directory, 4096)!!
                capture.record(0, ByteArray(2048), 2048)
                assertFalse(DirectPlaybackCache.copyComplete(resource.copy(url = resource.url + "?other-format"), directory.resolve("bad")))
                assertTrue(DirectPlaybackCache.copyComplete(resource, directory.resolve("good")))
            } finally {
                directory.deleteRecursively()
            }
        }

    private fun resource(
        id: String,
        size: Long,
    ) = PlaybackResource(
        videoId = id,
        url = "https://media.example.test/$id",
        headers = emptyMap(),
        loudnessDb = null,
        expiresAt = null,
        contentLengthBytes = size,
        mimeType = "audio/mp4",
    )
}
