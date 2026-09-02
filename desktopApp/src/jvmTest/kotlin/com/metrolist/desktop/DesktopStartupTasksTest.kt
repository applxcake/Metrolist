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
import org.junit.Test
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.koin.dsl.module

class DesktopStartupTasksTest {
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
