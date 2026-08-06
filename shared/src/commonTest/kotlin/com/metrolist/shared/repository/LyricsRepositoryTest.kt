package com.metrolist.shared.repository

import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.api.lyrics.MlxBuilder
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsTimingKind
import com.metrolist.shared.model.LyricsWithProvider
import com.metrolist.shared.model.WordTimestamp
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class LyricsRepositoryTest {
    @Test
    fun automaticSelectionPrefersSyncQualityOverProviderOrder() =
        runBlocking {
            val plain = MlxBuilder().meta("Plain").unsyncedLine("Plain text").build()
            val lineSynced = MlxBuilder().meta("Line").line(1_000, "Line synced").build()
            val fetcher =
                FakeLyricsFetcher(
                    mapOf(
                        LyricsProvider.YOUTUBE to LyricsWithProvider(plain, "YouTube"),
                        LyricsProvider.LYRICSPLUS to LyricsWithProvider(lineSynced, "LyricsPlus"),
                    ),
                )
            val client = HttpClient(MockEngine { error("Translation client must not be called") })

            client.use {
                val result =
                    LyricsRepository(fetcher, LyricsTranslationClient(client)).getLyrics(
                        videoId = "video",
                        title = "Title",
                        artist = "Artist",
                        duration = 180_000,
                        preferredProviders = listOf(LyricsProvider.YOUTUBE, LyricsProvider.LYRICSPLUS),
                    )

                assertNotNull(result)
                assertEquals("LyricsPlus", result.provider)
            }
        }

    @Test
    fun providerResultsPreserveOrderAndSkipFailures() =
        runBlocking {
            val fetcher =
                FakeLyricsFetcher(
                    mapOf(
                        LyricsProvider.BETTERLYRICS to
                            LyricsWithProvider(
                                MlxBuilder().meta("BetterLyrics").line(1_000, "Better").build(),
                                "BetterLyrics",
                            ),
                        LyricsProvider.LRCLIB to LyricsWithProvider("", "LrcLib"),
                        LyricsProvider.YOUTUBE to
                            LyricsWithProvider(
                                MlxBuilder().meta("YouTube Music").line(2_000, "YouTube").build(),
                                "YouTube Music",
                            ),
                    ),
                    throwing = setOf(LyricsProvider.UNISON),
                )
            val client = HttpClient(MockEngine { error("Translation client must not be called") })
            client.use { client ->
                val repository = LyricsRepository(fetcher, LyricsTranslationClient(client))
                val results =
                    repository.getProviderResults(
                        videoId = "video",
                        title = "Title",
                        artist = "Artist",
                        duration = 180_000,
                        preferredProviders =
                            listOf(
                                LyricsProvider.AUTO,
                                LyricsProvider.BETTERLYRICS,
                                LyricsProvider.UNISON,
                                LyricsProvider.LRCLIB,
                                LyricsProvider.BETTERLYRICS,
                                LyricsProvider.YOUTUBE,
                            ),
                    )

                assertEquals(
                    listOf(LyricsProvider.BETTERLYRICS, LyricsProvider.YOUTUBE),
                    results.map { it.provider },
                )
                assertEquals(listOf("BetterLyrics", "YouTube Music"), results.map { it.providerName })
                assertEquals(listOf(LyricsTimingKind.LINE_SYNCED, LyricsTimingKind.LINE_SYNCED), results.map { it.timingKind })
            }
        }

    @Test
    fun timingKindRanksWordLineAndUnsyncedLyrics() {
        assertEquals(LyricsTimingKind.UNSYNCED, lyricsTimingKind(listOf(LyricsEntry(0, "Plain"))))
        assertEquals(LyricsTimingKind.LINE_SYNCED, lyricsTimingKind(listOf(LyricsEntry(1_000, "Line"))))
        assertEquals(
            LyricsTimingKind.WORD_SYNCED,
            lyricsTimingKind(
                listOf(
                    LyricsEntry(
                        time = 1_000,
                        text = "Word",
                        words = listOf(WordTimestamp("Word", 1.0, 1.5)),
                    ),
                ),
            ),
        )
    }

    @Test
    fun romanizeWordsPreservesWordTimestampsAndTiming() =
        runBlocking {
            val originalWords =
                listOf(
                    WordTimestamp("あ", 1.0, 1.2, hasTrailingSpace = false),
                    WordTimestamp("い", 1.2, 1.5, hasTrailingSpace = true),
                )
            val result =
                com.metrolist.shared.api.lyrics.romanizer.LyricsRomanizer.romanizeWords(
                    fullText = "あい",
                    line = "あい",
                    words = originalWords,
                    enabledLanguages = setOf("Japanese"),
                    cyrillicByLine = false,
                )
            kotlin.test.assertNotNull(result)
            assertEquals("ai", result.first)
            assertEquals(2, result.second.size)
            assertEquals("a", result.second[0].text)
            assertEquals(1.0, result.second[0].startTime)
            assertEquals(1.2, result.second[0].endTime)
            assertEquals("i", result.second[1].text)
        }

    @Test
    fun mlxParserParsesRomanLyricsSection() {
        val mlx =
            """
            [meta]
            mlx_version=1.0

            [lyrics]
            [00:10.000~00:12.000]<00:10.000>あ <00:11.000>い<00:12.000>

            [romanLyrics]
            [00:10.000~00:12.000]<00:10.000>a <00:11.000>i<00:12.000>
            """.trimIndent()

        val doc =
            com.metrolist.shared.api.lyrics.MlxParser
                .parse(mlx)
        assertEquals(1, doc.lines.size)
        val line = doc.lines.first()
        assertEquals("あ い", line.text)
        assertEquals("a i", line.romanizedText)
        assertEquals(2, line.romanizedWords?.size)
        assertEquals("a", line.romanizedWords?.get(0)?.text)
        assertEquals("i", line.romanizedWords?.get(1)?.text)
    }
}

private class FakeLyricsFetcher(
    private val results: Map<LyricsProvider, LyricsWithProvider?>,
    private val throwing: Set<LyricsProvider> = emptySet(),
) : LyricsFetcher {
    override suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String?,
        videoId: String?,
        provider: LyricsProvider,
    ): LyricsWithProvider? {
        if (provider in throwing) error("Provider failed")
        return results[provider]
    }
}
