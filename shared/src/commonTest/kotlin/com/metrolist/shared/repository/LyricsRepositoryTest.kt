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

class LyricsRepositoryTest {
    @Test
    fun providerResultsPreserveOrderAndSkipFailures() = runBlocking {
        val fetcher = FakeLyricsFetcher(
            mapOf(
                LyricsProvider.BETTERLYRICS to LyricsWithProvider(
                    MlxBuilder().meta("BetterLyrics").line(1_000, "Better").build(),
                    "BetterLyrics",
                ),
                LyricsProvider.LRCLIB to LyricsWithProvider("", "LrcLib"),
                LyricsProvider.YOUTUBE to LyricsWithProvider(
                    MlxBuilder().meta("YouTube Music").line(2_000, "YouTube").build(),
                    "YouTube Music",
                ),
            ),
            throwing = setOf(LyricsProvider.UNISON),
        )
        val client = HttpClient(MockEngine { error("Translation client must not be called") })
        try {
            val repository = LyricsRepository(fetcher, LyricsTranslationClient(client))
            val results = repository.getProviderResults(
                videoId = "video",
                title = "Title",
                artist = "Artist",
                duration = 180_000,
                preferredProviders = listOf(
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
        } finally {
            client.close()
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
