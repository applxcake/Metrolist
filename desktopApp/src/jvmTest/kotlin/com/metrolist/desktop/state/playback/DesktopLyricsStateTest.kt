package com.metrolist.desktop.state.playback

import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.api.lyrics.MlxBuilder
import com.metrolist.shared.api.lyrics.MlxWord
import com.metrolist.shared.api.lyrics.YouTubeLyricsApi
import com.metrolist.shared.api.lyrics.YouTubeTranscriptCue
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
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.JsonObject
import java.util.Properties
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class DesktopLyricsStateTest {
    @Test
    fun lyricsPublishBeforeDictionaryPreparationAndKeepTheirTimelineAfterEnrichment() {
        val preparing = CompletableDeferred<Unit>()
        val releaseDictionary = CompletableDeferred<Unit>()
        withLyricsState(
            fetch = { LyricsWithProvider("[00:01]あい\n[00:02]うえ", "LRCLIB") },
            prepareJapaneseDictionary = {
                preparing.complete(Unit)
                releaseDictionary.await()
                false
            },
        ) {
            Settings.shared.lyricsRomanizationEnabled = true
            Settings.shared.lyricsRomanizeLanguages = "Japanese:true"
            state.fetchLyrics(song)
            preparing.await()
            val plain = state.currentLyricsEntries
            val raw = state.currentLyrics
            assertEquals(listOf("あい", "うえ"), plain.map { it.text })
            assertTrue(plain.all { it.romanizedText == null })
            assertFalse(state.isLyricsLoading)
            state.updateLyricsOffset(350)
            releaseDictionary.complete(Unit)
            awaitJobs()
            assertEquals("ai", state.currentLyricsEntries.first().romanizedText)
            assertEquals(plain.map { it.time }, state.currentLyricsEntries.map { it.time })
            assertEquals(1, LyricsUtils.findCurrentLineIndex(state.currentLyricsEntries, 2_500))
            assertEquals(raw, state.currentLyrics)
            assertEquals("LRCLIB", state.currentLyricsProvider)
            assertEquals(350, state.currentLyricsOffsetMs)
            assertFalse(state.isLyricsLoading)
        }
    }

    @Test
    fun translatedFallbackStaysVisibleWhilePreferredCandidatePreparesItsDictionary() {
        val releaseProvider = CompletableDeferred<Unit>()
        val preparing = CompletableDeferred<Unit>()
        val releaseDictionary = CompletableDeferred<Unit>()
        val fallback = MlxBuilder().line(1_000, "Original lyrics").build() + "\n[translatedLyrics]\n[00:01.000]Traduction"
        val replacement = "[00:03]あい"
        withLyricsState(
            fetch = { provider ->
                when (provider) {
                    LyricsProvider.LYPRIO -> {
                        releaseProvider.await()
                        LyricsWithProvider(replacement, "Lyprio")
                    }

                    LyricsProvider.LRCLIB -> {
                        LyricsWithProvider(fallback, "LRCLIB")
                    }

                    else -> {
                        error("Unexpected provider: $provider")
                    }
                }
            },
            prepareJapaneseDictionary = {
                preparing.complete(Unit)
                releaseDictionary.await()
                false
            },
        ) {
            try {
                Settings.shared.lyricsProviderOrder = "LYPRIO,LRCLIB"
                Settings.shared.lyricsEnabledProviders = "LYPRIO,LRCLIB"
                Settings.shared.lyricsRomanizationEnabled = true
                Settings.shared.lyricsRomanizeLanguages = "Japanese:true"
                state.fetchLyrics(song)
                while (state.currentLyrics != fallback) delay(1)
                val translated = state.currentLyricsEntries
                assertEquals("Traduction", translated.single().translatedText)

                releaseProvider.complete(Unit)
                preparing.await()
                assertEquals(translated, state.currentLyricsEntries)
                assertEquals(fallback, state.currentLyrics)
                assertEquals("LRCLIB", state.currentLyricsProvider)
                assertFalse(state.isLyricsLoading)

                releaseDictionary.complete(Unit)
                awaitJobs()
                assertEquals(replacement, state.currentLyrics)
                assertEquals("ai", state.currentLyricsEntries.single().romanizedText)
                assertEquals("Lyprio", state.currentLyricsProvider)
            } finally {
                releaseProvider.complete(Unit)
                releaseDictionary.complete(Unit)
            }
        }
    }

    @Test
    fun retimedFallbackStaysVisibleWhilePreferredCandidatePreparesItsDictionary() {
        val releaseProvider = CompletableDeferred<Unit>()
        val preparing = CompletableDeferred<Unit>()
        val releaseDictionary = CompletableDeferred<Unit>()
        val fallback = "[00:01]Fallback lyrics"
        val replacement = "[00:03]あい"
        withLyricsState(
            fetch = { provider ->
                when (provider) {
                    LyricsProvider.LYPRIO -> {
                        releaseProvider.await()
                        LyricsWithProvider(replacement, "Lyprio")
                    }

                    LyricsProvider.LRCLIB -> {
                        LyricsWithProvider(fallback, "LRCLIB")
                    }

                    else -> {
                        error("Unexpected provider: $provider")
                    }
                }
            },
            prepareJapaneseDictionary = {
                preparing.complete(Unit)
                releaseDictionary.await()
                false
            },
        ) {
            try {
                Settings.shared.lyricsProviderOrder = "LYPRIO,LRCLIB"
                Settings.shared.lyricsEnabledProviders = "LYPRIO,LRCLIB"
                Settings.shared.lyricsRomanizationEnabled = true
                Settings.shared.lyricsRomanizeLanguages = "Japanese:true"
                state.fetchLyrics(song)
                while (state.currentLyrics != fallback) delay(1)
                videoActive = true
                release.complete(Unit)
                state.retimeCurrentLyricsIfPossible()
                while (!state.mvLyricsRetimed) delay(1)
                val fallbackVideo = state.currentLyricsEntries
                assertEquals(13_000L, fallbackVideo.single().time)

                releaseProvider.complete(Unit)
                preparing.await()
                assertEquals(fallbackVideo, state.currentLyricsEntries)
                assertEquals(fallback, state.currentLyrics)
                assertEquals("LRCLIB", state.currentLyricsProvider)
                assertTrue(state.mvLyricsRetimed)
                assertFalse(state.isLyricsLoading)

                releaseDictionary.complete(Unit)
                awaitJobs()
                assertEquals(replacement, state.currentLyrics)
                assertEquals(27_000L, state.currentLyricsEntries.single().time)
                assertEquals("ai", state.currentLyricsEntries.single().romanizedText)
                assertEquals("Lyprio", state.currentLyricsProvider)
                assertTrue(state.mvLyricsRetimed)
            } finally {
                releaseProvider.complete(Unit)
                releaseDictionary.complete(Unit)
            }
        }
    }

    @Test
    fun dictionaryCompletionPreservesVideoTimingDuringBothAudioEnrichmentPasses() {
        val preparing = List(4) { CompletableDeferred<Unit>() }
        val releaseDictionary = List(4) { CompletableDeferred<Unit>() }
        val calls = AtomicInteger()
        withLyricsState(
            fetch = { LyricsWithProvider("[00:01]あい", "LRCLIB") },
            prepareJapaneseDictionary = {
                val index = calls.getAndIncrement()
                preparing.getOrNull(index)?.complete(Unit)
                releaseDictionary.getOrNull(index)?.await()
                false
            },
        ) {
            try {
                Settings.shared.lyricsRomanizationEnabled = true
                Settings.shared.lyricsRomanizeLanguages = "Japanese:true"
                state.fetchLyrics(song)
                preparing[0].await()
                assertEquals(1_000L, state.currentLyricsEntries.single().time)
                videoActive = true
                release.complete(Unit)
                releaseDictionary[1].complete(Unit)
                state.retimeCurrentLyricsIfPossible()
                while (!state.mvLyricsRetimed) delay(1)
                val video = state.currentLyricsEntries
                assertEquals(13_000L, video.single().time)

                // Pause the next pass so neither stale publication can be masked by another retime.
                for ((completed, next) in listOf(0 to 2, 2 to 3)) {
                    releaseDictionary[completed].complete(Unit)
                    preparing[next].await()
                    assertEquals(video, state.currentLyricsEntries)
                    assertEquals("LRCLIB", state.currentLyricsProvider)
                    assertTrue(state.mvLyricsRetimed)
                }
                releaseDictionary[3].complete(Unit)
                awaitJobs()
                assertEquals(25_000L, state.currentLyricsEntries.single().time)
                assertEquals("ai", state.currentLyricsEntries.single().romanizedText)
            } finally {
                releaseDictionary.forEach { it.complete(Unit) }
            }
        }
    }

    @Test
    fun lateDictionaryPreparationCannotReplaceANewerRequest() {
        val preparing = CompletableDeferred<Unit>()
        val releaseDictionary = CompletableDeferred<Unit>()
        var response = "[00:01]あい"
        withLyricsState(
            fetch = { LyricsWithProvider(response, "LRCLIB") },
            prepareJapaneseDictionary = {
                preparing.complete(Unit)
                withContext(NonCancellable) { releaseDictionary.await() }
                false
            },
        ) {
            try {
                Settings.shared.lyricsRomanizationEnabled = true
                Settings.shared.lyricsRomanizeLanguages = "Japanese:true"
                state.fetchLyrics(song)
                preparing.await()
                assertEquals("あい", state.currentLyricsEntries.single().text)
                response = "[00:02]New lyrics"
                state.fetchLyrics(song, skipCache = true)
                releaseDictionary.complete(Unit)
                awaitJobs()
                assertEquals("New lyrics", state.currentLyricsEntries.single().text)
                assertEquals(response, state.currentLyrics)
                assertFalse(state.isLyricsLoading)
            } finally {
                releaseDictionary.complete(Unit)
            }
        }
    }

    @Test
    fun preferredLyricsAreRomanizedWithoutFetchingFallbacks() {
        val early = MlxBuilder().line(10_000, "안녕").build()
        withLyricsState(
            fetch = { provider ->
                if (provider == LyricsProvider.LRCLIB) {
                    LyricsWithProvider(early, "LRCLIB")
                } else {
                    error("A lower-priority provider must not be fetched")
                }
            },
        ) {
            Settings.shared.lyricsProviderOrder = "LRCLIB,LYRICSPLUS"
            Settings.shared.lyricsEnabledProviders = "LRCLIB,LYRICSPLUS"
            Settings.shared.lyricsRomanizationEnabled = true
            Settings.shared.lyricsRomanizeLanguages = "Korean:true"
            state.fetchLyrics(song)
            awaitJobs()
            assertEquals("annyeong", state.currentLyricsEntries.single().romanizedText)
            assertFalse(state.isLyricsLoading)
        }
    }

    @Test
    fun storedOrderSelectsBetterLyricsAndReorderingReloadsTheSameSong() {
        val calls = mutableListOf<LyricsProvider>()
        val preferred = "[00:01]Original lyrics"
        val fallback = MlxBuilder().line(1_000, 2_000, words = listOf(MlxWord("Other lyrics", 1_000, 2_000))).build()
        withLyricsState(
            fetch = { provider ->
                calls += provider
                when (provider) {
                    LyricsProvider.BETTERLYRICS -> {
                        delay(100)
                        LyricsWithProvider(preferred, "BetterLyrics")
                    }

                    LyricsProvider.LRCLIB -> {
                        LyricsWithProvider(fallback, "LrcLib")
                    }

                    else -> {
                        error("Unexpected fallback: $provider")
                    }
                }
            },
        ) {
            Settings.shared.lyricsProviderOrder = "BETTERLYRICS,LRCLIB"
            Settings.shared.lyricsEnabledProviders = "BETTERLYRICS,LRCLIB"
            state.fetchLyrics(song)
            awaitJobs()
            assertEquals("BetterLyrics", state.currentLyricsProvider)
            assertEquals(preferred, state.currentLyrics)
            assertEquals(listOf(LyricsProvider.BETTERLYRICS), calls)
            state.fetchLyrics(song)
            awaitJobs()
            assertEquals(listOf(LyricsProvider.BETTERLYRICS), calls)
            Settings.shared.lyricsProviderOrder = "LRCLIB,BETTERLYRICS"
            state.fetchLyrics(song)
            awaitJobs()
            assertEquals("LrcLib", state.currentLyricsProvider)
            assertEquals(listOf(LyricsProvider.BETTERLYRICS, LyricsProvider.LRCLIB), calls)
        }
    }

    @Test
    fun songwriterLookupCannotHoldUpTranslation() {
        val pending = CompletableDeferred<Unit>()
        val api =
            object : YouTubeLyricsApi {
                override suspend fun browse(browseId: String): JsonObject {
                    pending.complete(Unit)
                    awaitCancellation()
                }

                override suspend fun watchNext(videoId: String): JsonObject = error("Unexpected request")

                override suspend fun player(videoId: String): JsonObject = error("Unexpected request")

                override suspend fun transcript(videoId: String): List<YouTubeTranscriptCue> = error("Unexpected request")

                override suspend fun getText(url: String): String = error("Unexpected request")
            }
        withLyricsState(
            fetch = { LyricsWithProvider(MlxBuilder().line(10_000, "안녕").build(), "LRCLIB") },
            api = api,
            client =
                HttpClient(
                    MockEngine {
                        respond("""{"choices":[{"message":{"content":"{\"lines\":[\"Bonjour\"]}"}}]}""")
                    },
                ),
        ) {
            Settings.shared.lyricsRomanizationEnabled = true
            Settings.shared.lyricsRomanizeLanguages = "Korean:true"
            Settings.shared.lyricsAiTranslationEnabled = true
            Settings.shared.lyricsAiActivationMode = "Always"
            Settings.shared.lyricsAiProvider = "OpenRouter"
            Settings.shared.lyricsAiApiKey = "test-key"
            Settings.shared.lyricsAiTargetLanguage = "fr"
            state.fetchLyrics(song)
            pending.await()
            while (state.currentLyricsEntries.single().translatedText != "Bonjour") delay(1)
            assertEquals("annyeong", state.currentLyricsEntries.single().romanizedText)
            assertFalse(state.isLyricsLoading)
            state.clearLyrics()
            awaitJobs()
            assertTrue(state.currentLyricsEntries.isEmpty())
        }
    }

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

    private fun withLyricsState(
        fetch: (suspend (LyricsProvider) -> LyricsWithProvider?)? = null,
        api: YouTubeLyricsApi? = null,
        client: HttpClient = HttpClient(),
        prepareJapaneseDictionary: suspend () -> Boolean = { error("Unexpected dictionary preparation") },
        block: suspend Fixture.() -> Unit,
    ) = runBlocking {
        Settings.replaceSharedForTest(
            Settings(PropertiesSettings(Properties())).apply {
                lyricsRomanizationEnabled = false
                lyricsAiTranslationEnabled = false
            },
        )
        val dispatcher = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
        Dispatchers.setMain(dispatcher)
        val job = SupervisorJob()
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
                ): LyricsWithProvider? = if (fetch != null) fetch(provider) else LyricsWithProvider(lyrics, "LRCLIB")
            }
        val fixture =
            Fixture(
                CoroutineScope(job + dispatcher),
                LyricsRepository(
                    fetcher,
                    LyricsTranslationClient(client),
                    youtubeLyricsApi = api,
                    prepareJapaneseDictionary = prepareJapaneseDictionary,
                ),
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
