@file:OptIn(ExperimentalCoroutinesApi::class, ExperimentalForeignApi::class)

package com.metrolist.shared.storage

import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

class IosPlaybackCacheTest {
    @Test
    fun preloadsShareCaptureButOldCompletionsCannotPublishAfterClear() =
        runTest {
            Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
            Settings.replaceSharedForTest(Settings(MapSettings()).apply { songCacheEnabled = true })
            val client = HttpClient(MockEngine) { engine { addHandler { error("Asset creation must not transfer audio") } } }
            val cache = IosPlaybackCache(client, backgroundScope)
            try {
                cache.initialize()
                val resource =
                    PlaybackResource(
                        "song",
                        "https://rr1.googlevideo.com/videoplayback?cpn=first",
                        emptyMap(),
                        null,
                        null,
                        contentLengthBytes = 4096,
                        itag = 140,
                        mimeType = "audio/mp4",
                        codecs = "mp4a.40.2",
                    )
                val first = checkNotNull(cache.acquire(resource))
                val preloadResource = resource.copy(url = "https://rr1.googlevideo.com/videoplayback?cpn=preload")
                assertSame(first, cache.acquire(preloadResource))
                assertEquals(2, first.users)
                cache.release(first)
                cache.invalidate()
                assertNull(cache.acquireForPublication(resource))
                val nextResource = resource.copy(url = "https://rr1.googlevideo.com/videoplayback?cpn=next")
                val next = checkNotNull(cache.acquire(nextResource))
                assertNull(cache.acquireForPublication(preloadResource))
                assertSame(next, cache.acquireForPublication(nextResource))
                cache.release(next)
                cache.release(next)
                cache.release(first)
            } finally {
                cache.close()
                client.close()
                Settings.replaceSharedForTest(null)
                Dispatchers.resetMain()
            }
        }

    @Test
    fun admissionCreditsWrittenBytesAndReclaimsUnusedCapturesBeforeRecheckingSpace() =
        runTest {
            Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
            Settings.replaceSharedForTest(Settings(MapSettings()).apply { songCacheEnabled = true })
            val audio = ByteArray(10 * 1024)
            val client =
                HttpClient(MockEngine) {
                    engine { addHandler { respond(audio, headers = headersOf(HttpHeaders.ContentLength, audio.size.toString())) } }
                }
            var free = IosPlaybackCache.DISK_RESERVE_BYTES + 14 * 1024L
            var evictedPath: String? = null
            var changes = 0
            val files = NSFileManager.defaultManager
            val cache =
                IosPlaybackCache(client, backgroundScope, onFilesChanged = { changes++ }, availableSpace = { _ ->
                    if (evictedPath?.let { !files.fileExistsAtPath(it) } == true) {
                        free += 10 * 1024L
                        evictedPath = null
                    }
                    free
                })
            val destination = "${NSTemporaryDirectory()}/${NSUUID.UUID().UUIDString}"
            try {
                cache.initialize()
                val resource =
                    PlaybackResource(
                        "first",
                        "https://rr1.googlevideo.com/videoplayback",
                        emptyMap(),
                        null,
                        null,
                        contentLengthBytes = audio.size.toLong(),
                        mimeType = "audio/mp4",
                    )
                val first = assertNotNull(cache.acquire(resource))
                withContext(Dispatchers.Default) { first.copyCompleted(destination) }
                val firstPath = cache.directory + "/" + files.contentsOfDirectoryAtPath(cache.directory, null).orEmpty().single()
                cache.release(first)
                assertTrue(changes > 0)
                assertEquals(0L, first.pendingBytes)
                val secondResource = resource.copy(videoId = "second", contentLengthBytes = 5 * 1024L)
                val second = assertNotNull(cache.acquire(secondResource))
                // The retained file already reduced free space; its written bytes must not be reserved again.
                assertSame(first, cache.acquire(resource))
                cache.release(first)
                assertEquals(1, second.users)
                evictedPath = firstPath
                free = IosPlaybackCache.DISK_RESERVE_BYTES + 6 * 1024L
                val third = assertNotNull(cache.acquire(resource.copy(videoId = "third", contentLengthBytes = 5 * 1024L)))
                assertFalse(files.fileExistsAtPath(firstPath))
                assertSame(second, cache.acquire(secondResource))
                cache.release(second)
                cache.release(second)
                cache.release(third)
            } finally {
                cache.close()
                files.removeItemAtPath(destination, null)
                client.close()
                Settings.replaceSharedForTest(null)
                Dispatchers.resetMain()
            }
        }
}
