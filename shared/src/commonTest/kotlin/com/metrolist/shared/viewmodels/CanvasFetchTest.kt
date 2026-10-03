package com.metrolist.shared.viewmodels

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CanvasFetchTest {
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
