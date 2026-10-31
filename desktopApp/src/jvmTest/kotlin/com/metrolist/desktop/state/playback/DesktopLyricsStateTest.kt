package com.metrolist.desktop.state.playback

import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.api.lyrics.MlxBuilder
import com.metrolist.shared.api.musicvideo.CounterpartPositionMap
import com.metrolist.shared.api.musicvideo.CounterpartSegment
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsWithProvider
import com.metrolist.shared.model.MUSIC_VIDEO_TYPE_OMV
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.PropertiesSettings
import io.ktor.client.HttpClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.util.Properties
import java.util.concurrent.Executors
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopLyricsStateTest {
    @Test
    fun closingVideoCancelsStandaloneRetimingBeforeItPublishes() =
        withLyricsState {
            state.fetchLyrics(song)
            awaitJobs()
            videoActive = true
            state.retimeCurrentLyricsIfPossible()
            val pending = requested.await()
            videoActive = false
            state.restoreOriginalLyricsIfRetimed()
            assertTrue(pending.isCancelled)
            release.complete(Unit)
            awaitJobs()
            assertAudioLyrics()
        }

    @Test
    fun closingVideoRejectsLateFetchTimeRetiming() =
        withLyricsState {
            videoActive = true
            state.fetchLyrics(song)
            requested.await()
            videoActive = false
            state.restoreOriginalLyricsIfRetimed()
            release.complete(Unit)
            awaitJobs()
            assertAudioLyrics()
            assertFalse(state.isLyricsLoading)
        }

    @Test
    fun reopeningVideoCannotReviveRetimingFromThePreviousMode() =
        withLyricsState {
            videoActive = true
            state.fetchLyrics(song)
            val oldFetch = requested.await()
            videoActive = false
            state.restoreOriginalLyricsIfRetimed()
            videoActive = true
            state.retimeCurrentLyricsIfPossible()
            scope.coroutineContext.job.children
                .filter { it != oldFetch }
                .toList()
                .joinAll()
            assertEquals(25_000L, state.currentLyricsEntries.single().time)
            release.complete(Unit)
            awaitJobs()
            assertEquals(25_000L, state.currentLyricsEntries.single().time)
            assertTrue(state.mvLyricsRetimed)
        }

    @Test
    fun completedRetimingRestoresAudioAndCanBeAppliedAgain() =
        withLyricsState {
            release.complete(Unit)
            videoActive = true
            state.fetchLyrics(song)
            awaitJobs()
            assertEquals(13_000L, state.currentLyricsEntries.single().time)
            assertTrue(state.mvLyricsRetimed)
            videoActive = false
            state.restoreOriginalLyricsIfRetimed()
            awaitJobs()
            assertAudioLyrics()
            videoActive = true
            state.retimeCurrentLyricsIfPossible()
            awaitJobs()
            assertEquals(25_000L, state.currentLyricsEntries.single().time)
            assertTrue(state.mvLyricsRetimed)
        }

    @Test
    fun reopeningVideoCancelsPendingAudioRestoration() =
        withLyricsState {
            release.complete(Unit)
            videoActive = true
            state.fetchLyrics(song)
            awaitJobs()
            videoActive = false
            state.restoreOriginalLyricsIfRetimed()
            videoActive = true
            state.retimeCurrentLyricsIfPossible()
            awaitJobs()
            assertEquals(13_000L, state.currentLyricsEntries.single().time)
            assertTrue(state.mvLyricsRetimed)
        }

    @Test
    fun hidingANativeVideoKeepsItsVideoTimeline() =
        withLyricsState {
            song = song.copy(musicVideoType = MUSIC_VIDEO_TYPE_OMV)
            videoActive = true
            state.fetchLyrics(song)
            requested.await()
            videoActive = false
            state.restoreOriginalLyricsIfRetimed()
            release.complete(Unit)
            awaitJobs()
            assertEquals(13_000L, state.currentLyricsEntries.single().time)
            assertTrue(state.mvLyricsRetimed)
        }

    private class Fixture(
        val scope: CoroutineScope,
        repository: LyricsRepository,
    ) {
        var song = SongItem("song", "Song", null, emptyList(), null)
        var videoActive = false
        val requested = CompletableDeferred<Job>()
        val release = CompletableDeferred<Unit>()
        private var resolutions = 0
        val state =
            DesktopLyricsState(
                scope = scope,
                currentTrack = { song },
                videoActive = { videoActive },
                counterpartVideoId = { "video" },
                resolveCounterpart = {
                    val first = resolutions++ == 0
                    if (first) {
                        requested.complete(currentCoroutineContext().job)
                        // Emulate a provider that finishes even after cancellation.
                        withContext(NonCancellable) { release.await() }
                    }
                    "video" to CounterpartPositionMap(listOf(CounterpartSegment(0, if (first) 12_000 else 24_000, 180_000)))
                },
                repository = { repository },
            )

        suspend fun awaitJobs() {
            scope.coroutineContext.job.children
                .toList()
                .joinAll()
        }

        fun assertAudioLyrics() {
            assertEquals(1_000L, state.currentLyricsEntries.single().time)
            assertFalse(state.mvLyricsRetimed)
        }
    }

    private fun withLyricsState(block: suspend Fixture.() -> Unit) =
        runBlocking {
            Settings.replaceSharedForTest(
                Settings(PropertiesSettings(Properties())).apply {
                    lyricsRomanizationEnabled = false
                    lyricsAiTranslationEnabled = false
                },
            )
            val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
            Dispatchers.setMain(dispatcher)
            val job = SupervisorJob()
            val client = HttpClient()
            val lyrics = MlxBuilder().song(songwriters = listOf("Writer")).line(1_000, "Audio lyrics").build()
            val fetcher =
                object : LyricsFetcher {
                    override suspend fun getLyrics(
                        title: String,
                        artist: String,
                        duration: Long?,
                        album: String?,
                        videoId: String?,
                        provider: LyricsProvider,
                        isVideoContext: Boolean,
                    ) = LyricsWithProvider(lyrics, "LRCLIB")
                }
            val fixture =
                Fixture(
                    CoroutineScope(job + dispatcher),
                    LyricsRepository(fetcher, LyricsTranslationClient(client)),
                )
            try {
                withTimeout(10_000) { withContext(dispatcher) { fixture.block() } }
            } finally {
                fixture.release.complete(Unit)
                job.cancelAndJoin()
                client.close()
                Dispatchers.resetMain()
                dispatcher.close()
                Settings.replaceSharedForTest(null)
            }
        }
}
