package com.metrolist.shared.repository

import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsWithProvider
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class LyricsProviderConcurrencyTest {
    private val providers =
        listOf(LyricsProvider.BETTERLYRICS, LyricsProvider.UNISON, LyricsProvider.LRCLIB, LyricsProvider.KUGOU, LyricsProvider.YOUTUBE)

    @Test
    fun sourceSearchOverlapsThreeProvidersAndPreservesOrderAfterFailure() =
        runTest {
            var active = 0
            var peak = 0
            val completed = mutableListOf<LyricsProvider>()
            val fetcher =
                fetcher { provider ->
                    active++
                    peak = maxOf(peak, active)
                    try {
                        delay(if (provider == providers.first()) 3_000 else 1_000)
                        completed += provider
                        if (provider == LyricsProvider.UNISON) error("Optional provider failed")
                        LyricsWithProvider("[00:01]Words from $provider", provider.name)
                    } finally {
                        active--
                    }
                }
            HttpClient(MockEngine { error("No network expected") }).use { client ->
                val repository =
                    LyricsRepository(
                        fetcher,
                        LyricsTranslationClient(client),
                        providerResultsDispatcher = StandardTestDispatcher(testScheduler),
                    )
                val results = repository.getProviderResults("video", "Song", "Artist", null, preferredProviders = providers)
                assertEquals(providers.filterNot { it == LyricsProvider.UNISON }, results.map { it.provider })
                assertEquals(providers.first(), completed.last())
                assertEquals(3, peak)
                assertEquals(0, active)
                assertEquals(3_000L, testScheduler.currentTime)
            }
        }

    @Test
    fun cancellationStopsActiveAndQueuedProviders() =
        runTest {
            var active = 0
            var started = 0
            val fetcher =
                fetcher { provider ->
                    started++
                    active++
                    try {
                        delay(10_000)
                        LyricsWithProvider("[00:01]Words from $provider", provider.name)
                    } finally {
                        active--
                    }
                }
            HttpClient(MockEngine { error("No network expected") }).use { client ->
                val repository =
                    LyricsRepository(
                        fetcher,
                        LyricsTranslationClient(client),
                        providerResultsDispatcher = StandardTestDispatcher(testScheduler),
                    )
                val search = async { repository.getProviderResults("video", "Song", "Artist", null, preferredProviders = providers) }
                runCurrent()
                assertEquals(3, active)
                search.cancelAndJoin()
                assertEquals(3, started)
                assertEquals(0, active)
                assertEquals(0L, testScheduler.currentTime)
            }
        }

    private fun fetcher(fetch: suspend (LyricsProvider) -> LyricsWithProvider) =
        object : LyricsFetcher {
            override suspend fun getLyrics(
                title: String,
                artist: String,
                duration: Long?,
                album: String?,
                videoId: String?,
                provider: LyricsProvider,
                isVideoContext: Boolean,
            ): LyricsWithProvider = fetch(provider)
        }
}
