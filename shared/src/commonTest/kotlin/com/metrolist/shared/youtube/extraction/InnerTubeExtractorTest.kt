package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.cipher.YouTubeCipherService
import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.extraction.models.PlayerConfig
import com.metrolist.shared.youtube.playback.AudioQuality
import com.metrolist.shared.youtube.playback.PoTokenResult
import com.metrolist.shared.youtube.playback.TokenProvider
import com.metrolist.shared.youtube.strategy.ClientFallbackStrategy
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class InnerTubeExtractorTest {
    @Test
    fun concurrentExtractionsSharePlayerConfigFetch() =
        runBlocking {
            val httpClient =
                HttpClient(
                    MockEngine {
                        respond(
                            content = PLAYABLE_PLAYER_RESPONSE,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                        )
                    },
                ) {
                    install(ContentNegotiation) {
                        json(Json { ignoreUnknownKeys = true })
                    }
                }
            val innerTube = InnerTube(httpClient).also { it.visitorData = "visitor-data" }
            val configParser = CountingConfigParser()
            val director =
                PlayerClientDirector(
                    innerTube = innerTube,
                    fallbackStrategy = SingleClientFallbackStrategy,
                    tokenProvider = NoOpTokenProvider,
                )
            val extractor =
                InnerTubeExtractor(
                    configParser = configParser,
                    clientDirector = director,
                    cipherService = YouTubeCipherService(httpClient),
                    innerTube = innerTube,
                )

            val streams =
                listOf("video-1", "video-2")
                    .map { videoId ->
                        async {
                            extractor.extract(
                                videoId = videoId,
                                hints = ContentHints(isExplicit = true),
                                excludedClients = emptySet(),
                                audioQuality = AudioQuality.AUTO,
                            )
                        }
                    }.awaitAll()

            streams.forEach(::assertNotNull)
            assertEquals(1, configParser.calls)
        }

    private class CountingConfigParser : YtConfigParser {
        var calls = 0

        override suspend fun fetchConfig(
            videoId: String,
            useLoginCookies: Boolean,
        ): PlayerConfig {
            calls++
            delay(50)
            return PlayerConfig(
                playerUrl = "https://example.test/player.js",
                signatureTimestamp = 123,
                visitorData = null,
                clientVersion = null,
            )
        }
    }

    private object NoOpTokenProvider : TokenProvider {
        override suspend fun getPoToken(
            videoId: String,
            visitorData: String,
            cookie: String?,
        ): PoTokenResult? = null
    }

    private object SingleClientFallbackStrategy : ClientFallbackStrategy {
        override fun resolveClients(hints: ContentHints): List<YouTubeClient> = listOf(YouTubeClient.VISIONOS)
    }

    private companion object {
        val PLAYABLE_PLAYER_RESPONSE =
            """
            {
              "playabilityStatus": {"status": "OK"},
              "streamingData": {
                "adaptiveFormats": [{
                  "itag": 251,
                  "url": "https://example.test/audio",
                  "mimeType": "audio/webm; codecs=\"opus\"",
                  "bitrate": 128000,
                  "audioSampleRate": "48000"
                }]
              }
            }
            """.trimIndent()
    }
}
