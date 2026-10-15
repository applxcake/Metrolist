package com.metrolist.shared.api.lyrics

import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.network.createHttpClient
import com.metrolist.shared.youtube.lyrics.InnerTubeLyricsApi
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

class LiveLyricsProviderParserTest {
    private data class Track(
        val id: String,
        val title: String,
        val artist: String,
        val durationMs: Long,
        val album: String? = null,
    )

    private data class ProviderCase(
        val provider: LyricsProvider,
        val label: String,
        val tracks: List<Track>,
        val fetch: suspend (Track) -> String?,
    )

    @Test
    fun liveProviderLyricsCanBeParsed() =
        runBlocking {
            if (!liveLyricsTestsEnabled()) return@runBlocking

            createHttpClient().use { httpClient ->
                val innerTube = InnerTube(httpClient)
                val youtubeLyricsApi = InnerTubeLyricsApi(innerTube)
                val betterLyricsProvider = BetterLyricsProvider(httpClient)
                val unisonLyricsProvider = UnisonProvider(httpClient)
                val lrcredLyricsProvider = LrcredLyricsProvider(httpClient)
                val simpMusicLyricsProvider = SimpMusicLyricsProvider(httpClient)
                val lrcLibLyricsProvider = LrcLibLyricsProvider(httpClient)
                val kuGouLyricsProvider = KuGouLyricsProvider(httpClient)
                val paxsenixLyricsProvider = PaxsenixLyricsProvider(httpClient)
                val lyricsPlusProvider = LyricsPlusProvider(httpClient)
                val youtubeSubtitleLyricsProvider = YouTubeSubtitleLyricsProvider(youtubeLyricsApi)
                val youtubeLyricsProvider = YouTubeLyricsProvider(youtubeLyricsApi)

                val providerCases =
                    listOf(
                        ProviderCase(
                            LyricsProvider.BETTERLYRICS,
                            "BetterLyrics",
                            betterLyricsTracks,
                        ) { betterLyricsProvider.getLyrics(it.title, it.artist, it.durationMs, it.album) },
                        ProviderCase(
                            LyricsProvider.LRCRED,
                            "lrc.red",
                            commonTracks,
                        ) { lrcredLyricsProvider.getLyrics(it.title, it.artist, it.durationMs, it.album, it.id) },
                        ProviderCase(
                            LyricsProvider.UNISON,
                            "Unison",
                            commonTracks,
                        ) { unisonLyricsProvider.getLyrics(it.title, it.artist, it.durationMs, it.album, it.id) },
                        ProviderCase(
                            LyricsProvider.SIMPMUSIC,
                            "SimpMusic",
                            youtubeTracks,
                        ) { simpMusicLyricsProvider.getLyrics(it.id, it.durationMs) },
                        ProviderCase(
                            LyricsProvider.LRCLIB,
                            "LrcLib",
                            commonTracks,
                        ) { lrcLibLyricsProvider.getLyrics(it.title, it.artist, it.durationMs, it.album) },
                        ProviderCase(
                            LyricsProvider.KUGOU,
                            "KuGou",
                            kugouTracks,
                        ) { kuGouLyricsProvider.getLyrics(it.title, it.artist, (it.durationMs / 1000).toInt(), it.album) },
                        ProviderCase(
                            LyricsProvider.PAXSENIX,
                            "Paxsenix",
                            commonTracks,
                        ) { paxsenixLyricsProvider.getLyrics(it.title, it.artist, it.durationMs, it.album) },
                        ProviderCase(
                            LyricsProvider.LYRICSPLUS,
                            "LyricsPlus",
                            commonTracks,
                        ) { lyricsPlusProvider.getLyrics(it.title, it.artist, it.durationMs, it.id) },
                        ProviderCase(
                            LyricsProvider.YOUTUBESUBTITLE,
                            "YouTube Subtitle",
                            youtubeTracks,
                        ) { youtubeSubtitleLyricsProvider.getLyrics(it.id).getOrElse { it -> error(it.message ?: "failed") } },
                        ProviderCase(
                            LyricsProvider.YOUTUBE,
                            "YouTube Music",
                            youtubeTracks,
                        ) { youtubeLyricsProvider.getLyrics(it.id) },
                    )

                assertEquals(
                    LyricsProvider.entries
                        .filter { it != LyricsProvider.AUTO && it != LyricsProvider.LYPRIO && it != LyricsProvider.ZEMER }
                        .toSet(),
                    providerCases.map { it.provider }.toSet(),
                    "Live parser coverage must include every concrete lyrics provider",
                )

                val failures = mutableListOf<String>()
                val unavailable = mutableListOf<String>()
                val parsedProviders = mutableListOf<String>()
                providerCases.forEach { providerCase ->
                    val parsed = fetchFirstParsedLyrics(providerCase, failures, unavailable)
                    if (parsed != null) {
                        parsedProviders += providerCase.label
                        assertParsedLyrics(providerCase.label, parsed)
                    }
                }

                println("Live lyrics providers parsed successfully: ${parsedProviders.joinToString(", ")}")
                if (unavailable.isNotEmpty()) {
                    println("Live lyrics providers unavailable during this run:\n${unavailable.joinToString("\n")}")
                }

                val parserFailures = failures.filter { it.startsWith(UNPARSED_PREFIX) }
                assertTrue(
                    parserFailures.isEmpty(),
                    "Every live lyrics provider that returned lyrics should parse correctly. Failures:\n${parserFailures.joinToString(
                        "\n",
                    )}",
                )
            }
        }

    private suspend fun fetchFirstParsedLyrics(
        providerCase: ProviderCase,
        failures: MutableList<String>,
        unavailable: MutableList<String>,
    ): List<LyricsEntry>? {
        for (track in providerCase.tracks) {
            val lyricsResult =
                runCatching {
                    withTimeout(PROVIDER_TIMEOUT_MS.milliseconds) {
                        providerCase.fetch(track)
                    }
                }
            if (lyricsResult.isFailure) {
                val error = lyricsResult.exceptionOrNull()
                val message = error?.message ?: error?.let { it::class.simpleName } ?: "unknown failure"
                unavailable += "${providerCase.label}: ${track.title} - $message"
                continue
            }
            val lyrics = lyricsResult.getOrNull()

            if (lyrics.isNullOrBlank()) {
                unavailable += "${providerCase.label}: ${track.title} - blank lyrics"
                continue
            }

            val parsed = LyricsUtils.parseLyrics(lyrics)
            if (parsed.isNotEmpty()) return parsed

            failures += "$UNPARSED_PREFIX ${providerCase.label}: ${track.title} returned ${lyrics.length} chars"
        }
        unavailable += "${providerCase.label}: no candidate returned lyrics"
        return null
    }

    private fun assertParsedLyrics(
        providerName: String,
        lyrics: List<LyricsEntry>,
    ) {
        assertFalse(lyrics.isEmpty(), "$providerName should parse at least one lyric entry")
        assertTrue(
            lyrics.zipWithNext().all { (current, next) -> current.time <= next.time },
            "$providerName parsed entries should be time sorted",
        )
        assertTrue(
            lyrics.any { it.text.isNotBlank() },
            "$providerName parsed entries should include visible lyric text",
        )

        lyrics.flatMap { it.words.orEmpty() }.forEach { word ->
            assertTrue(word.text.isNotBlank(), "$providerName word text should not be blank")
            assertTrue(word.endTime >= word.startTime, "$providerName word timing should be increasing")
        }
    }

    private fun liveLyricsTestsEnabled(): Boolean =
        System.getenv("RUN_LIVE_LYRICS_TESTS") == "true" ||
            System.getProperty("runLiveLyricsTests") == "true"

    private companion object {
        private const val PROVIDER_TIMEOUT_MS = 25_000L
        private const val UNPARSED_PREFIX = "UNPARSED:"

        private val betterLyricsTracks =
            listOf(
                Track(
                    id = "kPa7bsKwL-c",
                    title = "Die With A Smile",
                    artist = "Lady Gaga & Bruno Mars",
                    durationMs = 251_000,
                ),
                Track(
                    id = "dQw4w9WgXcQ",
                    title = "Never Gonna Give You Up",
                    artist = "Rick Astley",
                    durationMs = 213_000,
                    album = "Whenever You Need Somebody",
                ),
            )

        private val commonTracks =
            listOf(
                Track(
                    id = "JGwWNGJdvx8",
                    title = "Shape of You",
                    artist = "Ed Sheeran",
                    durationMs = 233_000,
                    album = "Divide",
                ),
                Track(
                    id = "4NRXx6U8ABQ",
                    title = "Blinding Lights",
                    artist = "The Weeknd",
                    durationMs = 200_000,
                    album = "After Hours",
                ),
                Track(
                    id = "dQw4w9WgXcQ",
                    title = "Never Gonna Give You Up",
                    artist = "Rick Astley",
                    durationMs = 213_000,
                    album = "Whenever You Need Somebody",
                ),
            )

        private val kugouTracks =
            listOf(
                Track(
                    id = "",
                    title = "演员",
                    artist = "薛之谦",
                    durationMs = 261_000,
                ),
                Track(
                    id = "",
                    title = "晴天",
                    artist = "周杰伦",
                    durationMs = 314_000,
                ),
            )

        private val youtubeTracks =
            listOf(
                Track(
                    id = "dQw4w9WgXcQ",
                    title = "Never Gonna Give You Up",
                    artist = "Rick Astley",
                    durationMs = 213_000,
                    album = "Whenever You Need Somebody",
                ),
                Track(
                    id = "JGwWNGJdvx8",
                    title = "Shape of You",
                    artist = "Ed Sheeran",
                    durationMs = 233_000,
                    album = "Divide",
                ),
                Track(
                    id = "4NRXx6U8ABQ",
                    title = "Blinding Lights",
                    artist = "The Weeknd",
                    durationMs = 200_000,
                    album = "After Hours",
                ),
            )
    }
}
