package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.api.lyrics.MlxBuilder
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.model.LyricsTimingKind
import com.metrolist.shared.model.LyricsWithProvider
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class LyricsViewModelTest {
    private val clients = mutableListOf<HttpClient>()

    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        Settings.shared.lyricsRomanizationEnabled = false
        Settings.shared.lyricsAiTranslationEnabled = false
    }

    @AfterTest
    fun tearDown() {
        clients.forEach(HttpClient::close)
        Settings.replaceSharedForTest(null)
    }

    private val testSong =
        SongItem(
            id = "test_song_1",
            title = "Test Song",
            thumbnail = null,
            artists = emptyList(),
            album = null,
            duration = 180,
        )

    private fun createRepository(
        lrcContent: String =
            MlxBuilder()
                .meta("TestProvider")
                .line(5000L, "Hello world")
                .line(10000L, "Second line")
                .build(),
        onProvider: ((LyricsProvider) -> Unit)? = null,
        onQuery: ((String, String) -> Unit)? = null,
    ): LyricsRepository {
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
                    onProvider?.invoke(provider)
                    onQuery?.invoke(title, artist)
                    return LyricsWithProvider(lrcContent, provider.name)
                }
            }
        val client = HttpClient(MockEngine { respondOk() }).also { clients += it }
        return LyricsRepository(fetcher, LyricsTranslationClient(client))
    }

    @Test
    fun sourceSearchUsesEditedQueryAndKeepsSelectableResults() =
        runTest {
            val queries = mutableListOf<Pair<String, String>>()
            Settings.shared.lyricsProviderOrder = "LRCLIB,PAXSENIX"
            Settings.shared.lyricsEnabledProviders = "LRCLIB,PAXSENIX"
            val viewModel =
                LyricsViewModel(
                    createRepository(onQuery = { title, artist -> queries += title to artist }),
                    backgroundScope,
                    StandardTestDispatcher(testScheduler),
                )
            viewModel.loadLyrics(testSong)
            runCurrent()
            queries.clear()
            viewModel.loadProviderResults(testSong, "Edited title", "Edited artist")
            runCurrent()
            assertTrue(queries.isNotEmpty())
            assertTrue(queries.all { it == "Edited title" to "Edited artist" })
            val results = viewModel.uiState.value.providerResults
            assertTrue(results.isNotEmpty())
            viewModel.selectProviderResult(testSong, results.last())
            runCurrent()
            assertEquals(results.last().providerName, viewModel.uiState.value.provider)
            assertEquals(
                "Hello world",
                viewModel.uiState.value.lyrics
                    .first()
                    .text,
            )
        }

    @Test
    fun loadLyricsUsesEnabledProviderSettings() =
        runTest {
            val requestedProviders = mutableListOf<LyricsProvider>()
            Settings.shared.lyricsProviderOrder = "LRCLIB,LYPRIO"
            Settings.shared.lyricsEnabledProviders = "LRCLIB"
            val repository = createRepository(onProvider = requestedProviders::add)
            val viewModel = LyricsViewModel(repository, backgroundScope, StandardTestDispatcher(testScheduler))

            viewModel.loadLyrics(testSong)
            runCurrent()

            assertEquals(
                listOf(LyricsProvider.LRCLIB),
                requestedProviders,
            )
            assertEquals(LyricsProvider.LRCLIB.name, viewModel.uiState.value.provider)
        }

    @Test
    fun prefetchLyricsFollowsChangedPriorityAndStopsAtFirstResult() =
        runTest {
            val requestedProviders = mutableListOf<LyricsProvider>()
            Settings.shared.lyricsProviderOrder = "PAXSENIX,LYPRIO"
            Settings.shared.lyricsEnabledProviders = "PAXSENIX,LYPRIO"
            val viewModel =
                LyricsViewModel(
                    createRepository(onProvider = requestedProviders::add),
                    backgroundScope,
                    StandardTestDispatcher(testScheduler),
                )

            viewModel.prefetchLyrics(testSong)

            assertEquals(
                listOf(LyricsProvider.PAXSENIX),
                requestedProviders,
            )

            Settings.shared.lyricsProviderOrder = "LYPRIO,PAXSENIX"
            viewModel.prefetchLyrics(testSong)
            assertEquals(listOf(LyricsProvider.PAXSENIX, LyricsProvider.LYPRIO), requestedProviders)
        }

    @Test
    fun loadLyricsRemembersCustomQuery() =
        runTest {
            val viewModel = LyricsViewModel(createRepository(), backgroundScope, StandardTestDispatcher(testScheduler))

            viewModel.loadLyrics(testSong, customTitle = "Custom title", customArtist = "Custom artist")
            runCurrent()

            assertEquals("Custom title", viewModel.uiState.value.queryTitle)
            assertEquals("Custom artist", viewModel.uiState.value.queryArtist)
        }

    @Test
    fun loadLyricsKeepsLoadingWhenAnotherSongIsEdited() =
        runTest {
            val repository = createRepository()
            val viewModel = LyricsViewModel(repository, backgroundScope, StandardTestDispatcher(testScheduler))

            viewModel.loadLyrics(testSong)
            viewModel.saveCustomLyrics("previous_song", "Previous lyrics")
            runCurrent()

            val state = viewModel.uiState.value
            assertEquals("test_song_1", state.songId)
            assertFalse(state.isLoading)
            assertEquals(2, state.lyrics.size)
            assertEquals("Hello world", state.lyrics[0].text)
            assertEquals(5000L, state.lyrics[0].time)
            assertEquals("Second line", state.lyrics[1].text)
            assertEquals(10000L, state.lyrics[1].time)
        }

    @Test
    fun selectingProviderCancelsSourceScanAndAllowsNextLoad() =
        runTest {
            val sourceScanStarted = CompletableDeferred<Unit>()
            val sourceScanCancelled = CompletableDeferred<Unit>()
            val automaticLyrics = MlxBuilder().meta("Automatic").line(1_000L, "Automatic lyrics").build()
            val selectedLyrics = MlxBuilder().meta("Selected").line(2_000L, "Selected lyrics").build()
            val fetcher =
                object : LyricsFetcher {
                    override suspend fun getLyrics(
                        title: String,
                        artist: String,
                        duration: Long?,
                        album: String?,
                        videoId: String?,
                        provider: LyricsProvider,
                    ) = LyricsWithProvider(automaticLyrics, provider.name)

                    override suspend fun getLyricsResults(
                        title: String,
                        artist: String,
                        duration: Long?,
                        album: String?,
                        videoId: String?,
                        provider: LyricsProvider,
                    ): List<LyricsWithProvider> =
                        try {
                            sourceScanStarted.complete(Unit)
                            awaitCancellation()
                        } finally {
                            sourceScanCancelled.complete(Unit)
                        }
                }
            val client = HttpClient(MockEngine { respondOk() }).also { clients += it }
            val repository = LyricsRepository(fetcher, LyricsTranslationClient(client))
            val viewModel = LyricsViewModel(repository, backgroundScope, StandardTestDispatcher(testScheduler))

            viewModel.loadLyrics(testSong)
            runCurrent()
            viewModel.loadProviderResults(testSong)
            runCurrent()
            assertTrue(sourceScanStarted.isCompleted)

            viewModel.selectProviderResult(
                testSong,
                LyricsProviderResult(
                    provider = LyricsProvider.LRCLIB,
                    providerName = "LrcLib",
                    lyrics = selectedLyrics,
                    timingKind = LyricsTimingKind.LINE_SYNCED,
                ),
            )
            runCurrent()

            assertTrue(sourceScanCancelled.isCompleted)
            assertFalse(viewModel.uiState.value.isProviderResultsLoading)
            assertEquals(
                "Selected lyrics",
                viewModel.uiState.value.lyrics
                    .single()
                    .text,
            )

            val nextSong = testSong.copy(id = "test_song_2")
            viewModel.loadLyrics(nextSong)
            runCurrent()

            assertEquals(nextSong.id, viewModel.uiState.value.songId)
            assertEquals(
                "Automatic lyrics",
                viewModel.uiState.value.lyrics
                    .single()
                    .text,
            )
            assertFalse(viewModel.uiState.value.isLoading)
        }

    @Test
    fun updateLyricsOffset_updatesStateWithoutRangeLimit() =
        runTest {
            val repository = createRepository()
            val viewModel = LyricsViewModel(repository, backgroundScope, StandardTestDispatcher(testScheduler))

            viewModel.loadLyrics(testSong)
            viewModel.updateLyricsOffset("test_song_1", 250)
            runCurrent()
            assertEquals(250, viewModel.uiState.value.timingOffsetMs)

            viewModel.updateLyricsOffset("test_song_1", 9999)
            assertEquals(9999, viewModel.uiState.value.timingOffsetMs)

            viewModel.updateLyricsOffset("test_song_1", -5000)
            assertEquals(-5000, viewModel.uiState.value.timingOffsetMs)
        }

    @Test
    fun selectProviderResult_updatesStateWithSelectedProvider() =
        runTest {
            val repository = createRepository()
            val viewModel = LyricsViewModel(repository, backgroundScope, StandardTestDispatcher(testScheduler))

            val providerResult =
                LyricsProviderResult(
                    provider = LyricsProvider.LRCLIB,
                    providerName = "LRCLIB",
                    lyrics =
                        MlxBuilder()
                            .meta("LRCLIB")
                            .line(2000L, "Alternative lyrics line")
                            .build(),
                    timingKind = LyricsTimingKind.LINE_SYNCED,
                )

            viewModel.selectProviderResult(testSong, providerResult)
            runCurrent()

            val state = viewModel.uiState.value
            assertFalse(state.isLoading)
            assertEquals("LRCLIB", state.provider)
            assertEquals(1, state.lyrics.size)
            assertEquals("Alternative lyrics line", state.lyrics[0].text)
            assertEquals(2000L, state.lyrics[0].time)
        }

    @Test
    fun translationFailuresKeepOriginalLyricsAndDoNotLeakIntoAnotherSong() =
        runTest {
            Settings.shared.lyricsAiTranslationEnabled = true
            Settings.shared.lyricsAiProvider = "OpenRouter"
            Settings.shared.lyricsAiTargetLanguage = "fr"
            Settings.shared.lyricsAiApiKey = ""
            val viewModel = LyricsViewModel(createRepository(), backgroundScope, StandardTestDispatcher(testScheduler))

            viewModel.loadLyrics(testSong, forceAiTranslation = true)
            runCurrent()
            assertTrue(viewModel.uiState.value.translationFailed)
            assertEquals(
                "Hello world",
                viewModel.uiState.value.lyrics
                    .first()
                    .text,
            )
            assertFalse(viewModel.uiState.value.isLoading)

            Settings.shared.lyricsAiTranslationEnabled = false
            viewModel.loadLyrics(testSong.copy(id = "next"))
            assertFalse(viewModel.uiState.value.translationFailed)
            assertTrue(
                viewModel.uiState.value.lyrics
                    .isEmpty(),
            )
            runCurrent()
            assertFalse(viewModel.uiState.value.translationFailed)
            assertEquals("next", viewModel.uiState.value.songId)
            viewModel.clear()
            assertFalse(viewModel.uiState.value.translationFailed)
        }

    @Test
    fun cancelledTranslationDoesNotPublishFailure() =
        runTest {
            Settings.shared.lyricsAiTranslationEnabled = true
            Settings.shared.lyricsAiProvider = "OpenRouter"
            Settings.shared.lyricsAiTargetLanguage = "fr"
            Settings.shared.lyricsAiApiKey = "test-key"
            val translationStarted = CompletableDeferred<Unit>()
            val client =
                HttpClient(
                    MockEngine {
                        translationStarted.complete(Unit)
                        awaitCancellation()
                    },
                ).also { clients += it }
            val fetcher =
                object : LyricsFetcher {
                    override suspend fun getLyrics(
                        title: String,
                        artist: String,
                        duration: Long?,
                        album: String?,
                        videoId: String?,
                        provider: LyricsProvider,
                    ) = LyricsWithProvider(MlxBuilder().meta("TestProvider").line(1_000, "Hello world").build(), provider.name)
                }
            val viewModel =
                LyricsViewModel(
                    LyricsRepository(fetcher, LyricsTranslationClient(client)),
                    backgroundScope,
                    StandardTestDispatcher(testScheduler),
                )

            viewModel.loadLyrics(testSong, forceAiTranslation = true)
            runCurrent()
            translationStarted.await()
            viewModel.loadLyrics(testSong.copy(id = "next"), forceAiTranslation = true)
            assertFalse(viewModel.uiState.value.translationFailed)
            viewModel.clear()
            runCurrent()
            assertFalse(viewModel.uiState.value.translationFailed)
        }

    @Test
    fun clear_resetsState() =
        runTest {
            val repository = createRepository()
            val viewModel = LyricsViewModel(repository, backgroundScope, StandardTestDispatcher(testScheduler))

            viewModel.loadLyrics(testSong)
            runCurrent()

            viewModel.clear()
            val state = viewModel.uiState.value
            assertNull(state.songId)
            assertTrue(state.lyrics.isEmpty())
            assertNull(state.rawLyrics)
            assertFalse(state.isLoading)
        }
}
