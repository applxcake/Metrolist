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
import kotlin.test.assertContentEquals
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
                    tokenProvider = TestTokenProvider,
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

    @Test
    fun wantVideoHintsReturnVideoFieldsInExtractedStream() =
        runBlocking {
            val (extractor, _) = buildExtractor(PLAYABLE_PLAYER_RESPONSE_WITH_VIDEO)

            val stream =
                extractor.extract(
                    videoId = "video-1",
                    hints = ContentHints(isExplicit = true, wantVideo = true),
                    excludedClients = emptySet(),
                    audioQuality = AudioQuality.AUTO,
                )

            assertNotNull(stream)
            assertEquals("https://example.test/audio", stream.audioUrl)
            assertEquals("https://example.test/video-1080p", stream.videoUrl)
            assertEquals(1080, stream.videoHeight)
            assertEquals(1920, stream.videoWidth)
            assertEquals("video/webm", stream.videoMimeType)
            assertEquals("vp9", stream.videoCodecs)
            assertEquals(248, stream.videoItag)
            assertEquals(2_000_000, stream.videoBitrate)
        }

    @Test
    fun wantVideoFalseLeavesVideoFieldsNull() =
        runBlocking {
            val (extractor, _) = buildExtractor(PLAYABLE_PLAYER_RESPONSE_WITH_VIDEO)

            val stream =
                extractor.extract(
                    videoId = "video-1",
                    hints = ContentHints(isExplicit = true, wantVideo = false),
                    excludedClients = emptySet(),
                    audioQuality = AudioQuality.AUTO,
                )

            assertNotNull(stream)
            assertEquals("https://example.test/audio", stream.audioUrl)
            assertEquals(null, stream.videoUrl)
            assertEquals(null, stream.videoHeight)
            assertEquals(null, stream.videoItag)
        }

    @Test
    fun sabrPlayerResponseProducesSabrBootstrap() =
        runBlocking {
            val (extractor, _) = buildExtractor(SABR_PLAYER_RESPONSE, SabrClientFallbackStrategy)

            val stream =
                extractor.extract(
                    videoId = "video-1",
                    hints = ContentHints(playbackClientOverrideId = "ANDROID_SABR"),
                    excludedClients = emptySet(),
                    audioQuality = AudioQuality.AUTO,
                )

            assertNotNull(stream)
            assertEquals("sabr://video-1", stream.audioUrl)
            assertEquals(140, stream.itag)
            assertEquals(1_234, stream.contentLengthBytes)
            assertEquals(140, stream.sabrBootstrap?.audioFormat?.itag)
            assertEquals(100, stream.sabrBootstrap?.audioFormat?.lastModified)
            assertEquals(60_000, stream.sabrBootstrap?.durationMs)
            assertContentEquals(byteArrayOf(1, 2, 3), stream.sabrBootstrap?.poToken)
            assertEquals("https://example.googlevideo.com/videoplayback?sabr=1", stream.sabrBootstrap?.serverAbrStreamingUrl)
        }

    private fun buildExtractor(
        responseBody: String,
        fallbackStrategy: ClientFallbackStrategy = SingleClientFallbackStrategy,
    ): Pair<InnerTubeExtractor, CountingConfigParser> {
        val httpClient =
            HttpClient(
                MockEngine {
                    respond(
                        content = responseBody,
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
                fallbackStrategy = fallbackStrategy,
                tokenProvider = TestTokenProvider,
            )
        val extractor =
            InnerTubeExtractor(
                configParser = configParser,
                clientDirector = director,
                cipherService = YouTubeCipherService(httpClient),
                innerTube = innerTube,
            )
        return extractor to configParser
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

    private object TestTokenProvider : TokenProvider {
        override suspend fun getPoToken(
            videoId: String,
            visitorData: String,
            cookie: String?,
        ): PoTokenResult =
            PoTokenResult(
                playerRequestToken = "player-token",
                streamingDataToken = "AQID",
                visitorData = visitorData,
            )
    }

    private object SingleClientFallbackStrategy : ClientFallbackStrategy {
        override fun resolveClients(hints: ContentHints): List<YouTubeClient> = listOf(YouTubeClient.VISIONOS)
    }

    private object SabrClientFallbackStrategy : ClientFallbackStrategy {
        override fun resolveClients(hints: ContentHints): List<YouTubeClient> = listOf(YouTubeClient.ANDROID_SABR)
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

        val PLAYABLE_PLAYER_RESPONSE_WITH_VIDEO =
            """
            {
              "playabilityStatus": {"status": "OK"},
              "streamingData": {
                "adaptiveFormats": [
                  {
                    "itag": 251,
                    "url": "https://example.test/audio",
                    "mimeType": "audio/webm; codecs=\"opus\"",
                    "bitrate": 128000,
                    "audioSampleRate": "48000"
                  },
                  {
                    "itag": 248,
                    "url": "https://example.test/video-1080p",
                    "mimeType": "video/webm; codecs=\"vp9\"",
                    "bitrate": 2000000,
                    "width": 1920,
                    "height": 1080
                  },
                  {
                    "itag": 313,
                    "url": "https://example.test/video-2160p",
                    "mimeType": "video/webm; codecs=\"vp9\"",
                    "bitrate": 10000000,
                    "width": 3840,
                    "height": 2160
                  }
                ]
              }
            }
            """.trimIndent()

        val SABR_PLAYER_RESPONSE =
            """
            {
              "playabilityStatus": {"status": "OK"},
              "videoDetails": {"videoId": "video-1", "lengthSeconds": "60"},
              "streamingData": {
                "serverAbrStreamingUrl": "https://example.googlevideo.com/videoplayback?sabr=1",
                "adaptiveFormats": [
                  {
                    "itag": 140,
                    "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"",
                    "bitrate": 129000,
                    "contentLength": 1234,
                    "lastModified": "100",
                    "approxDurationMs": "60000",
                    "audioSampleRate": "44100"
                  },
                  {
                    "itag": 160,
                    "mimeType": "video/mp4; codecs=\"avc1.4d400c\"",
                    "bitrate": 110000,
                    "width": 256,
                    "height": 144,
                    "lastModified": "200"
                  }
                ]
              },
              "playerConfig": {
                "mediaCommonConfig": {
                  "mediaUstreamerRequestConfig": {
                    "videoPlaybackUstreamerConfig": "AQID"
                  }
                }
              }
            }
            """.trimIndent()
    }
}
