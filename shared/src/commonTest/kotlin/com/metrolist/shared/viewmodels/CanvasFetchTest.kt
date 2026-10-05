package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.artwork.CanvasContentSource
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CanvasFetchTest {
    @Test
    fun sourcesPublishIndependentlyAndOneFailureDoesNotDiscardTheOther() =
        runTest {
            val apple = CompletableDeferred<String?>()
            val published = mutableMapOf<CanvasContentSource, String?>()
            val job =
                async {
                    loadCanvasSources(
                        spotify = { "spotify.mp4" },
                        apple = { apple.await() },
                        onResult = { source, url -> published[source] = url },
                    )
                }
            runCurrent()
            assertEquals(mapOf<CanvasContentSource, String?>(CanvasContentSource.SPOTIFY_CANVAS to "spotify.mp4"), published)
            assertFalse(job.isCompleted)
            apple.completeExceptionally(IllegalStateException("Unavailable artwork"))
            assertEquals("spotify.mp4" to null, job.await())
            assertTrue(CanvasContentSource.APPLE_MUSIC in published)
        }

    @Test
    fun cancellingSourcesDoesNotPublishUnavailableResults() =
        runTest {
            var published = false
            val wait = CompletableDeferred<String?>()
            val job = async { loadCanvasSources({ wait.await() }, { wait.await() }) { _, _ -> published = true } }
            runCurrent()
            job.cancel()
            runCurrent()
            assertFalse(published)
        }

    @Test
    fun switchingSongsCancelsThePreviousCanvasBeforeItCanPublish() =
        runTest {
            val result = CompletableDeferred<Unit>()
            var published = false
            val request =
                launchCanvasFetch {
                    result.await()
                    published = true
                }
            runCurrent()
            request.cancel()
            result.complete(Unit)
            runCurrent()
            assertTrue(request.isCancelled)
            assertFalse(published)
        }

    @Test
    fun lookupFailureDoesNotCancelThePlayerScope() =
        runTest {
            val request = launchCanvasFetch { error("Test lookup failed") }
            request.join()
            assertFalse(request.isCancelled)
            var nextSongLoaded = false
            launchCanvasFetch { nextSongLoaded = true }.join()
            assertTrue(nextSongLoaded)
        }
}
