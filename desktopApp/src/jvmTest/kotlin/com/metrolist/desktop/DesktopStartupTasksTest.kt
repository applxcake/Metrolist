package com.metrolist.desktop

import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.metrolist.shared.youtube.playback.StreamResolver
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class DesktopStartupTasksTest {
    @Test
    fun visitorSaveReturnsToCallerAfterSignInWhileFetchWasSuspended() =
        runBlocking {
            val response = CompletableDeferred<String>()
            val started = CompletableDeferred<Unit>()
            val callerThread = Thread.currentThread()
            var signedIn = false
            var guestSaved = false
            val job =
                launchVisitorDataFetch(
                    shouldFetch = true,
                    fetch = {
                        started.complete(Unit)
                        response.await()
                    },
                    save = {
                        assertEquals(callerThread, Thread.currentThread())
                        if (!signedIn) guestSaved = true
                    },
                )!!
            started.await()
            signedIn = true
            response.complete("visitor")
            job.join()
            assertFalse(guestSaved)
        }

    @Test
    fun terminationWatchdogIsIndependentOfBlockingCleanup() {
        val cleanupStarted = CountDownLatch(1)
        val releaseCleanup = CountDownLatch(1)
        val cleanupFinished = CountDownLatch(1)
        val forceTerminated = CountDownLatch(1)

        try {
            runBoundedShutdown(
                timeoutMillis = 25L,
                beginShutdown = {
                    cleanupStarted.countDown()
                    try {
                        releaseCleanup.await()
                    } finally {
                        cleanupFinished.countDown()
                    }
                },
                terminate = { error("cleanup did not block") },
                forceTerminate = forceTerminated::countDown,
            )

            assertTrue(cleanupStarted.await(2L, TimeUnit.SECONDS))
            assertTrue(forceTerminated.await(2L, TimeUnit.SECONDS))
        } finally {
            releaseCleanup.countDown()
            assertTrue(cleanupFinished.await(2L, TimeUnit.SECONDS))
        }
    }

    @Test
    fun terminationWatchdogForcesBlockedGracefulTermination() {
        val terminationStarted = CountDownLatch(1)
        val releaseTermination = CountDownLatch(1)
        val terminationFinished = CountDownLatch(1)
        val forceTerminatedWhileBlocked = CountDownLatch(1)

        try {
            runBoundedShutdown(
                timeoutMillis = 1_000L,
                beginShutdown = { terminate -> terminate() },
                terminate = {
                    terminationStarted.countDown()
                    try {
                        releaseTermination.await()
                    } finally {
                        terminationFinished.countDown()
                    }
                },
                forceTerminate = {
                    if (terminationStarted.count == 0L && releaseTermination.count > 0L) {
                        forceTerminatedWhileBlocked.countDown()
                    }
                },
            )

            assertTrue(terminationStarted.await(2L, TimeUnit.SECONDS))
            assertTrue(forceTerminatedWhileBlocked.await(2L, TimeUnit.SECONDS))
        } finally {
            releaseTermination.countDown()
            assertTrue(terminationFinished.await(2L, TimeUnit.SECONDS))
        }
    }

    @Test
    fun visitorFetchDoesNotBlockStartup() =
        runBlocking {
            val response = CompletableDeferred<String>()
            var saved: String? = null

            val job =
                launchVisitorDataFetch(
                    shouldFetch = true,
                    dispatcher = Dispatchers.Unconfined,
                    fetch = { response.await() },
                    save = { saved = it },
                )

            assertFalse(job!!.isCompleted)
            response.complete("visitor")
            job.join()
            assertEquals("visitor", saved)
        }

    @Test
    fun visitorFetchIsSkippedForAnExistingSession() =
        runBlocking {
            val job =
                launchVisitorDataFetch(
                    shouldFetch = false,
                    dispatcher = Dispatchers.Unconfined,
                    fetch = { error("should not run") },
                    save = {},
                )

            assertNull(job)
        }

    @Test
    fun streamResolverSafeWhenKoinNotStarted() {
        stopKoin()
        assertNull(GlobalYouTubeRepository.streamResolver)
    }

    @Test
    fun streamResolverAvailableWhenKoinStarted() {
        stopKoin()
        val dummyResolver =
            object : StreamResolver {
                override suspend fun resolve(
                    videoId: String,
                    hints: ContentHints,
                    audioQuality: AudioQuality,
                    sourceSong: SongItem?,
                ): PlaybackResource = error("stub")

                override suspend fun refresh(
                    videoId: String,
                    hints: ContentHints,
                    audioQuality: AudioQuality,
                    sourceSong: SongItem?,
                ): PlaybackResource = error("stub")
            }
        startKoin {
            modules(
                module {
                    single<StreamResolver> { dummyResolver }
                },
            )
        }
        try {
            assertEquals(dummyResolver, GlobalYouTubeRepository.streamResolver)
        } finally {
            stopKoin()
        }
    }
}
