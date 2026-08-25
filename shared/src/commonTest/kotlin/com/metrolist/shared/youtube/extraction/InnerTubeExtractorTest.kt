package com.metrolist.shared.youtube.extraction

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.extraction.models.PlayerConfig
import com.metrolist.shared.youtube.playback.AudioQuality
import com.metrolist.shared.youtube.playback.PoTokenResult
import com.metrolist.shared.youtube.playback.StreamResolveException
import com.metrolist.shared.youtube.playback.TokenProvider
import com.metrolist.shared.youtube.playback.TokenProviderCapabilities
import com.metrolist.shared.youtube.strategy.ClientFallbackStrategy
import com.metrolist.shared.youtube.strategy.ClientSelectionRequest
import com.metrolist.shared.youtube.strategy.ClientSelectionResult
import com.metrolist.shared.youtube.strategy.PlaybackClientCatalog
import com.metrolist.shared.youtube.strategy.PoTokenProviderKind
import com.metrolist.shared.youtube.strategy.SelectedClient
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class InnerTubeExtractorTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun androidVrAndIosUseBoundedMediaRanges() {
        assertTrue(requiresBoundedMediaRange("ANDROID_VR"))
        assertTrue(requiresBoundedMediaRange("IOS"))
        assertTrue(requiresBoundedMediaRange("TVHTML5_SIMPLY"))
        assertFalse(requiresBoundedMediaRange("WEB_REMIX"))
        assertTrue(usesChunkedMediaRanges("ANDROID_VR"))
        assertTrue(usesChunkedMediaRanges("TVHTML5_SIMPLY"))
        assertFalse(usesChunkedMediaRanges("IOS"))
        assertEquals(512L * 1_024L, mediaRangeChunkSize("ANDROID_VR"))
        assertEquals(1_024L * 1_024L, mediaRangeChunkSize("IOS"))
    }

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
    fun authenticatedExtractionReusesAnonymousPlayerMetadataWithoutLeakingVisitorData() =
        runBlocking {
            val playerRequestBodies = mutableListOf<String>()
            val httpClient =
                HttpClient(
                    MockEngine { request ->
                        playerRequestBodies += (request.body as io.ktor.http.content.TextContent).text
                        respond(
                            content = PLAYABLE_PLAYER_RESPONSE,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(httpClient).also { it.visitorData = "anonymous-session-visitor" }
            val configParser = ScopeTrackingConfigParser()
            val extractor =
                InnerTubeExtractor(
                    configParser = configParser,
                    clientDirector =
                        PlayerClientDirector(
                            innerTube = innerTube,
                            fallbackStrategy = SingleClientFallbackStrategy,
                            tokenProvider = TestTokenProvider,
                        ),
                    cipherService = YouTubeCipherService(httpClient),
                    innerTube = innerTube,
                )

            assertNotNull(
                extractor.extract(
                    videoId = "anonymous-video",
                    hints = ContentHints(isExplicit = true),
                    excludedClients = emptySet(),
                    audioQuality = AudioQuality.AUTO,
                ),
            )

            innerTube.cookie = "SAPISID=test-sapisid"
            innerTube.visitorData = "authenticated-session-visitor"
            assertNotNull(
                extractor.extract(
                    videoId = "authenticated-video",
                    hints = ContentHints(isExplicit = true),
                    excludedClients = emptySet(),
                    audioQuality = AudioQuality.AUTO,
                ),
            )

            assertEquals(listOf(false), configParser.loginCookieRequests)
            assertEquals(2, playerRequestBodies.size)
            assertTrue("authenticated-session-visitor" in playerRequestBodies.last())
            assertTrue("anonymous-page-visitor" !in playerRequestBodies.last())
            httpClient.close()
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
            assertEquals("https://example.test/video-2160p", stream.videoUrl)
            assertEquals(2160, stream.videoHeight)
            assertEquals(3840, stream.videoWidth)
            assertEquals("video/webm", stream.videoMimeType)
            assertEquals("vp9", stream.videoCodecs)
            assertEquals(313, stream.videoItag)
            assertEquals(10_000_000, stream.videoBitrate)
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
                    hints = ContentHints(playbackClientOverrideId = "WEB_SABR"),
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
        }

    @Test
    fun sabrPlayerResponseProducesSelectedVideoStream() =
        runBlocking {
            val (extractor, _) = buildExtractor(SABR_PLAYER_RESPONSE, SabrClientFallbackStrategy)

            val stream =
                extractor.extract(
                    videoId = "video-1",
                    hints = ContentHints(playbackClientOverrideId = "WEB_SABR", wantVideo = true),
                    excludedClients = emptySet(),
                    audioQuality = AudioQuality.AUTO,
                )

            assertNotNull(stream)
            assertEquals("sabr://video-1", stream.audioUrl)
            assertEquals("sabr-video://video-1", stream.videoUrl)
            assertEquals(160, stream.videoItag)
            assertEquals(144, stream.videoHeight)
            assertEquals(160, stream.sabrVideoBootstrap?.selectedVideoFormat?.itag)
            assertEquals(2_345, stream.sabrVideoBootstrap?.selectedVideoContentLengthBytes)
        }

    @Test
    fun sabrEndpointWithUnsolvableNReturnsNoPlayableStream() =
        runBlocking {
            assumeQuickJsAvailable()
            val httpClient =
                HttpClient(
                    MockEngine { request ->
                        if (request.method == HttpMethod.Post) {
                            respond(
                                content = SABR_PLAYER_RESPONSE_WITH_N,
                                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                            )
                        } else {
                            respond(
                                content = "not found",
                                status = HttpStatusCode.NotFound,
                                headers = headersOf(HttpHeaders.ContentType, ContentType.Text.Plain.toString()),
                            )
                        }
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(httpClient).also { it.visitorData = "visitor-data" }
            val extractor =
                InnerTubeExtractor(
                    configParser = CountingConfigParser(),
                    clientDirector =
                        PlayerClientDirector(
                            innerTube = innerTube,
                            fallbackStrategy = SabrClientFallbackStrategy,
                            tokenProvider = TestTokenProvider,
                        ),
                    cipherService = YouTubeCipherService(httpClient),
                    innerTube = innerTube,
                )

            val failure =
                assertFailsWith<StreamResolveException> {
                    extractor.extract(
                        videoId = "video-1",
                        hints = ContentHints(),
                        excludedClients = emptySet(),
                        audioQuality = AudioQuality.AUTO,
                    )
                }

            assertEquals(StreamResolveException.Reason.NO_PLAYABLE_STREAM, failure.reason)
        }

    @Test
    fun manualEmbeddedPlaybackUsesPerVideoEmbeddedConfig() =
        runBlocking {
            var requestBody = ""
            val httpClient =
                HttpClient(
                    MockEngine { request ->
                        requestBody = (request.body as io.ktor.http.content.TextContent).text
                        respond(
                            content = PLAYABLE_PLAYER_RESPONSE,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(httpClient)
            val configParser = EmbeddedConfigParser()
            val extractor =
                InnerTubeExtractor(
                    configParser = configParser,
                    clientDirector =
                        PlayerClientDirector(
                            innerTube = innerTube,
                            fallbackStrategy =
                                com.metrolist.shared.youtube.strategy
                                    .ContentAwareFallbackStrategy(),
                            tokenProvider = TestTokenProvider,
                        ),
                    cipherService = YouTubeCipherService(httpClient),
                    innerTube = innerTube,
                )

            val stream =
                extractor.extract(
                    videoId = "age-video",
                    hints =
                        ContentHints(
                            isAgeRestricted = true,
                            playbackClientOverrideId = "WEB_EMBEDDED_PLAYER",
                        ),
                    excludedClients = emptySet(),
                    audioQuality = AudioQuality.AUTO,
                )

            assertNotNull(stream)
            assertEquals("WEB_EMBEDDED_PLAYER__nopo", stream.profileId)
            assertEquals(1, configParser.embeddedCalls)
            assertEquals(0, configParser.regularCalls)
            assertTrue("\"encryptedHostFlags\":\"host-flags\"" in requestBody)
            httpClient.close()
        }

    @Test
    fun ageRestrictedPlaybackDoesNotAutomaticallyUseEmbeddedProfile() =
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
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(httpClient)
            val configParser = RegularAndEmbeddedConfigParser()
            val extractor =
                InnerTubeExtractor(
                    configParser = configParser,
                    clientDirector =
                        PlayerClientDirector(
                            innerTube = innerTube,
                            fallbackStrategy =
                                com.metrolist.shared.youtube.strategy
                                    .ContentAwareFallbackStrategy(),
                            tokenProvider = TestTokenProvider,
                        ),
                    cipherService = YouTubeCipherService(httpClient),
                    innerTube = innerTube,
                )

            val stream =
                extractor.extract(
                    videoId = "age-video",
                    hints = ContentHints(isAgeRestricted = true),
                    excludedClients = emptySet(),
                    audioQuality = AudioQuality.AUTO,
                )

            assertNotNull(stream)
            assertTrue(stream.profileId != "WEB_EMBEDDED_PLAYER__nopo")
            assertEquals(0, configParser.embeddedCalls)
            httpClient.close()
        }

    @Test
    fun manualEmbeddedProfileUsesEmbeddedConfig() =
        runBlocking {
            val requestedClientIds = mutableListOf<String?>()
            val httpClient =
                HttpClient(
                    MockEngine { request ->
                        requestedClientIds += request.headers["X-YouTube-Client-Name"]
                        respond(
                            content = PLAYABLE_PLAYER_RESPONSE,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(httpClient)
            val configParser = EmbeddedConfigParser()
            val extractor =
                InnerTubeExtractor(
                    configParser = configParser,
                    clientDirector =
                        PlayerClientDirector(
                            innerTube = innerTube,
                            fallbackStrategy =
                                com.metrolist.shared.youtube.strategy
                                    .ContentAwareFallbackStrategy(),
                            tokenProvider = WebTokenProvider,
                        ),
                    cipherService = YouTubeCipherService(httpClient),
                    innerTube = innerTube,
                )

            val stream =
                extractor.extract(
                    videoId = "embedded-video",
                    hints = ContentHints(playbackClientOverrideId = "WEB_EMBEDDED_PLAYER"),
                    excludedClients = emptySet(),
                    audioQuality = AudioQuality.AUTO,
                )

            assertNotNull(stream)
            assertEquals("WEB_EMBEDDED_PLAYER__nopo", stream.profileId)
            assertEquals(YouTubeClient.WEB_EMBEDDED_PLAYER.clientId, requestedClientIds.single())
            assertEquals(1, configParser.embeddedCalls)
            assertEquals(0, configParser.regularCalls)
            httpClient.close()
        }

    @Test
    fun unknownContentGetsFinalWebKidsFallback() =
        runBlocking {
            var webKidsRequests = 0
            val httpClient =
                HttpClient(
                    MockEngine { request ->
                        val isWebKids = request.headers["X-YouTube-Client-Name"] == YouTubeClient.WEB_KIDS.clientId
                        if (isWebKids) webKidsRequests++
                        respond(
                            content = if (isWebKids) PLAYABLE_PLAYER_RESPONSE else UNPLAYABLE_PLAYER_RESPONSE,
                            headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(httpClient, retryDelay = {}).also { it.visitorData = "visitor-data" }
            val extractor =
                InnerTubeExtractor(
                    configParser = CountingConfigParser(),
                    clientDirector =
                        PlayerClientDirector(
                            innerTube = innerTube,
                            fallbackStrategy =
                                com.metrolist.shared.youtube.strategy
                                    .ContentAwareFallbackStrategy(),
                            tokenProvider = TestTokenProvider,
                        ),
                    cipherService = YouTubeCipherService(httpClient),
                    innerTube = innerTube,
                )

            val stream =
                extractor.extract(
                    videoId = "unknown-kids-video",
                    hints = ContentHints(),
                    excludedClients = emptySet(),
                    audioQuality = AudioQuality.AUTO,
                )

            assertNotNull(stream)
            assertEquals("WEB_KIDS__nopo", stream.profileId)
            assertEquals(1, webKidsRequests)
            httpClient.close()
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

    private class EmbeddedConfigParser : YtConfigParser {
        var regularCalls = 0
        var embeddedCalls = 0

        override suspend fun fetchConfig(
            videoId: String,
            useLoginCookies: Boolean,
        ): PlayerConfig {
            regularCalls++
            error("Regular config should not be fetched for a manual embedded override")
        }

        override suspend fun fetchEmbeddedConfig(
            videoId: String,
            useLoginCookies: Boolean,
        ): PlayerConfig {
            embeddedCalls++
            return PlayerConfig(
                playerUrl = "https://example.test/embed-player.js",
                signatureTimestamp = 20668,
                visitorData = "visitor",
                clientVersion = "2.20260807.00.00",
                encryptedHostFlags = "host-flags",
            )
        }
    }

    private class RegularAndEmbeddedConfigParser : YtConfigParser {
        var regularCalls = 0
        var embeddedCalls = 0

        override suspend fun fetchConfig(
            videoId: String,
            useLoginCookies: Boolean,
        ): PlayerConfig {
            regularCalls++
            return PlayerConfig(
                playerUrl = "https://example.test/player.js",
                signatureTimestamp = 123,
                visitorData = "visitor",
                clientVersion = "2.20260807.00.00",
            )
        }

        override suspend fun fetchEmbeddedConfig(
            videoId: String,
            useLoginCookies: Boolean,
        ): PlayerConfig {
            embeddedCalls++
            error("Embedded config must not be fetched automatically")
        }
    }

    private class ScopeTrackingConfigParser : YtConfigParser {
        val loginCookieRequests = mutableListOf<Boolean>()

        override suspend fun fetchConfig(
            videoId: String,
            useLoginCookies: Boolean,
        ): PlayerConfig {
            loginCookieRequests += useLoginCookies
            return PlayerConfig(
                playerUrl = "https://example.test/player.js",
                signatureTimestamp = 123,
                visitorData = "anonymous-page-visitor",
                clientVersion = "2.20260807.00.00",
            )
        }
    }

    private object TestTokenProvider : TokenProvider {
        override val capabilities =
            TokenProviderCapabilities(
                providers = setOf(PoTokenProviderKind.ANDROID_DROIDGUARD, PoTokenProviderKind.WEBPAGE_ATTESTATION),
            )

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

    private object WebTokenProvider : TokenProvider {
        override val capabilities =
            TokenProviderCapabilities(
                providers = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                usesWebView = true,
            )

        override suspend fun getPoToken(
            videoId: String,
            visitorData: String,
            cookie: String?,
        ): PoTokenResult =
            PoTokenResult(
                playerRequestToken = "player-token",
                streamingDataToken = "stream-token",
                visitorData = visitorData,
            )
    }

    private object SingleClientFallbackStrategy : ClientFallbackStrategy {
        override fun resolveClients(hints: ContentHints): List<YouTubeClient> = listOf(YouTubeClient.VISIONOS)
    }

    private object SabrClientFallbackStrategy : ClientFallbackStrategy {
        override fun resolveClients(hints: ContentHints): List<YouTubeClient> = listOf(YouTubeClient.WEB_SABR)

        override fun selectClients(request: ClientSelectionRequest): ClientSelectionResult =
            ClientSelectionResult(
                candidates =
                    listOf(
                        SelectedClient(
                            client = YouTubeClient.WEB_SABR,
                            manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_SABR")),
                        ),
                    ),
            )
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

        const val UNPLAYABLE_PLAYER_RESPONSE =
            """{"playabilityStatus":{"status":"UNPLAYABLE","reason":"This video is unavailable"}}"""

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
                    "contentLength": 2345,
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

        val SABR_PLAYER_RESPONSE_WITH_N =
            """
            {
              "playabilityStatus": {"status": "OK"},
              "videoDetails": {"videoId": "video-1", "lengthSeconds": "60"},
              "streamingData": {
                "serverAbrStreamingUrl": "https://example.googlevideo.com/videoplayback?sabr=1&n=Qabc12XYZ",
                "adaptiveFormats": [
                  {
                    "itag": 140,
                    "mimeType": "audio/mp4; codecs=\"mp4a.40.2\"",
                    "bitrate": 129000,
                    "contentLength": 1234,
                    "lastModified": "100",
                    "approxDurationMs": "60000",
                    "audioSampleRate": "44100"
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
