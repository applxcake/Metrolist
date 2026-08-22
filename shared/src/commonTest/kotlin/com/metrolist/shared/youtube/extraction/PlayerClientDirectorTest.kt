package com.metrolist.shared.youtube.extraction

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.models.YouTubeClient
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.extraction.models.PlayerConfig
import com.metrolist.shared.youtube.playback.PoTokenResult
import com.metrolist.shared.youtube.playback.TokenProvider
import com.metrolist.shared.youtube.playback.TokenProviderCapabilities
import com.metrolist.shared.youtube.strategy.ClientFallbackStrategy
import com.metrolist.shared.youtube.strategy.ClientHealthScope
import com.metrolist.shared.youtube.strategy.ClientHealthTracker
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
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlayerClientDirectorTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun requiredPoTokenClientIsNotAcceptedWhenProviderHasNoToken() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond(
                            PLAYER_RESPONSE.replace("?n=challenge", ""),
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val healthTracker =
                ClientHealthTracker(
                    settings = Settings.shared,
                    persistenceEnabled = false,
                )
            val director =
                PlayerClientDirector(
                    innerTube = InnerTube(client, retryDelay = {}),
                    fallbackStrategy =
                        object : ClientFallbackStrategy {
                            val manifest = checkNotNull(PlaybackClientCatalog.findManifest("TVHTML5_SIMPLY"))

                            override fun resolveClients(hints: ContentHints) = listOf(manifest.client)

                            override fun selectClients(request: ClientSelectionRequest) =
                                ClientSelectionResult(listOf(SelectedClient(manifest.client, manifest)))
                        },
                    tokenProvider = NoTokenProvider,
                    clientHealthTracker = healthTracker,
                )

            val batch =
                director.fetchPlayerResponses(
                    videoId = "video",
                    playerConfig = PlayerConfig("player.js", null, "visitor", null),
                    hints = ContentHints(),
                )

            assertEquals(1, requests)
            assertEquals(0, batch.playableResponses.size)
            assertEquals(
                0,
                healthTracker
                    .health(
                        "TVHTML5_SIMPLY",
                        ClientHealthScope.from(ContentHints(), authenticated = false),
                    ).failures,
            )
            client.close()
        }

    @Test
    fun webSabrDoesNotAcceptPlayableResponseWithoutRequiredGvsToken() =
        runBlocking {
            var playerRequests = 0
            var tokenRequests = 0
            val httpClient =
                HttpClient(
                    MockEngine {
                        playerRequests++
                        respond(
                            WEB_SABR_PLAYER_RESPONSE,
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val manifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_SABR"))
            val tokenProvider =
                object : TokenProvider {
                    override val capabilities =
                        TokenProviderCapabilities(
                            providers = setOf(PoTokenProviderKind.WEBPAGE_ATTESTATION),
                            usesWebView = true,
                        )

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult? {
                        tokenRequests++
                        return null
                    }
                }
            val fallback =
                object : ClientFallbackStrategy {
                    override fun resolveClients(hints: ContentHints) = listOf(manifest.client)

                    override fun selectClients(request: ClientSelectionRequest) =
                        ClientSelectionResult(listOf(SelectedClient(manifest.client, manifest)))
                }
            val director =
                PlayerClientDirector(
                    innerTube = InnerTube(httpClient, retryDelay = {}),
                    fallbackStrategy = fallback,
                    tokenProvider = tokenProvider,
                )

            val batch =
                director.fetchPlayerResponses(
                    videoId = "video",
                    playerConfig = PlayerConfig("player.js", null, "visitor", null),
                    hints = ContentHints(playbackClientOverrideId = "WEB_SABR"),
                )

            assertEquals(0, playerRequests)
            assertEquals(1, tokenRequests)
            assertTrue(batch.playableResponses.isEmpty())
            httpClient.close()
        }

    @Test
    fun resolvableCipherResponseStopsClientFallback() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond(
                            content = PLAYER_RESPONSE.replace("challenge", "challenge-$requests"),
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val director =
                PlayerClientDirector(
                    innerTube = InnerTube(client, retryDelay = {}),
                    fallbackStrategy =
                        object : ClientFallbackStrategy {
                            override fun resolveClients(hints: ContentHints) =
                                listOf(YouTubeClient.VISIONOS, YouTubeClient.ANDROID_VR_1_61_48)
                        },
                    tokenProvider = NoTokenProvider,
                )

            val batch =
                director.fetchPlayerResponses(
                    videoId = "video",
                    playerConfig = PlayerConfig("player.js", null, "visitor", null),
                    hints = ContentHints(),
                    acceptCipherOnlyResponse = true,
                )

            assertEquals(1, requests)
            assertEquals(1, batch.playableResponses.size)
            client.close()
        }

    @Test
    fun higherRankedCipherResponseStopsBeforeSabrFallback() =
        runBlocking {
            var requests = 0
            val directManifest = checkNotNull(PlaybackClientCatalog.findManifest("TVHTML5_DOWNGRADED"))
            val sabrManifest = checkNotNull(PlaybackClientCatalog.findManifest("WEB_REMIX_SABR"))
            val client =
                HttpClient(
                    MockEngine { request ->
                        requests++
                        val response =
                            if (request.headers["X-YouTube-Client-Name"] == sabrManifest.client.clientId) {
                                WEB_SABR_PLAYER_RESPONSE
                            } else {
                                PLAYER_RESPONSE
                            }
                        respond(response, HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val director =
                PlayerClientDirector(
                    innerTube = InnerTube(client, retryDelay = {}),
                    fallbackStrategy =
                        object : ClientFallbackStrategy {
                            override fun resolveClients(hints: ContentHints) = listOf(directManifest.client, sabrManifest.client)

                            override fun selectClients(request: ClientSelectionRequest) =
                                ClientSelectionResult(
                                    listOf(
                                        SelectedClient(directManifest.client, directManifest, score = 100),
                                        SelectedClient(sabrManifest.client, sabrManifest, score = 50),
                                    ),
                                )
                        },
                    tokenProvider = NoTokenProvider,
                )

            val batch =
                director.fetchPlayerResponses(
                    videoId = "video",
                    playerConfig = PlayerConfig("player.js", null, "visitor", null),
                    hints = ContentHints(),
                    acceptCipherOnlyResponse = true,
                )

            assertEquals(1, requests)
            assertEquals(
                listOf(directManifest.client.clientName),
                batch.playableResponses.map { it.clientName },
            )
            client.close()
        }

    @Test
    fun sessionChangeCancelsTokenizedRequestBeforeItCanUseOldCredentials() =
        runBlocking {
            var requests = 0
            val httpClient =
                HttpClient(
                    MockEngine {
                        requests++
                        respond(
                            """{"playabilityStatus":{"status":"LOGIN_REQUIRED","reason":"Sign in"}}""",
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(httpClient, retryDelay = {})
            innerTube.cookie = "SAPISID=session-one"
            innerTube.visitorData = "visitor-one"
            val tokenProvider =
                object : TokenProvider {
                    override val capabilities =
                        TokenProviderCapabilities(
                            providers = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                            usesWebView = true,
                        )

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult {
                        assertEquals("visitor-one", visitorData)
                        assertEquals("SAPISID=session-one", cookie)
                        innerTube.cookie = "SAPISID=session-two"
                        innerTube.visitorData = "visitor-two"
                        return PoTokenResult("player-token", "stream-token", visitorData)
                    }
                }
            val tokenClient = YouTubeClient.WEB_REMIX.copy(requirePoToken = true)
            val director =
                PlayerClientDirector(
                    innerTube,
                    object : ClientFallbackStrategy {
                        override fun resolveClients(hints: ContentHints) = listOf(tokenClient)
                    },
                    tokenProvider,
                )

            assertFailsWith<CancellationException> {
                director.fetchPlayerResponses(
                    "video",
                    PlayerConfig("player.js", null, "visitor-config", null),
                    ContentHints(),
                    acceptCipherOnlyResponse = true,
                )
            }

            assertEquals(0, requests)
            httpClient.close()
        }

    @Test
    fun hlsOnlyResponseRemainsPlayableForLiveFallback() =
        runBlocking {
            val httpClient =
                HttpClient(
                    MockEngine {
                        respond(
                            HLS_PLAYER_RESPONSE,
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val director =
                PlayerClientDirector(
                    innerTube = InnerTube(httpClient, retryDelay = {}),
                    fallbackStrategy =
                        object : ClientFallbackStrategy {
                            override fun resolveClients(hints: ContentHints) = listOf(YouTubeClient.VISIONOS)
                        },
                    tokenProvider = NoTokenProvider,
                )

            val batch =
                director.fetchPlayerResponses(
                    videoId = "video",
                    playerConfig = PlayerConfig("player.js", null, "visitor", null),
                    hints = ContentHints(isLive = true),
                )

            assertEquals(1, batch.playableResponses.size)
            assertEquals(
                "https://example.test/live.m3u8",
                batch.playableResponses
                    .single()
                    .response.streamingData
                    ?.hlsManifestUrl,
            )
            httpClient.close()
        }

    @Test
    fun noCookieManifestMintsTokenWithoutCurrentLoginCookie() =
        runBlocking {
            var requestedCookie: String? = "not-called"
            val httpClient =
                HttpClient(
                    MockEngine {
                        respond(
                            PLAYER_RESPONSE.replace("?n=challenge", ""),
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val innerTube = InnerTube(httpClient, retryDelay = {})
            innerTube.cookie = "SAPISID=session"
            innerTube.visitorData = "visitor"
            val manifest = checkNotNull(PlaybackClientCatalog.findManifest("TVHTML5_SIMPLY"))
            val tokenProvider =
                object : TokenProvider {
                    override val capabilities =
                        TokenProviderCapabilities(
                            providers = setOf(PoTokenProviderKind.WEB_BOTGUARD),
                            usesWebView = true,
                        )

                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult {
                        requestedCookie = cookie
                        return PoTokenResult("player-token", "stream-token", visitorData)
                    }
                }
            val fallback =
                object : ClientFallbackStrategy {
                    override fun resolveClients(hints: ContentHints) = listOf(manifest.client)

                    override fun selectClients(request: ClientSelectionRequest) =
                        ClientSelectionResult(listOf(SelectedClient(manifest.client, manifest)))
                }
            val director = PlayerClientDirector(innerTube, fallback, tokenProvider)

            val batch =
                director.fetchPlayerResponses(
                    videoId = "video",
                    playerConfig = PlayerConfig("player.js", null, "visitor", null),
                    hints = ContentHints(),
                )

            assertTrue(batch.playableResponses.isNotEmpty())
            assertNull(requestedCookie)
            httpClient.close()
        }

    @Test
    fun embeddedPlayerReceivesEncryptedHostFlags() =
        runBlocking {
            var requestBody = ""
            var requestClientVersion: String? = null
            val httpClient =
                HttpClient(
                    MockEngine { request ->
                        requestBody = (request.body as TextContent).text
                        requestClientVersion = request.headers["X-YouTube-Client-Version"]
                        respond(
                            PLAYER_RESPONSE.replace("?n=challenge", ""),
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val director =
                PlayerClientDirector(
                    innerTube = InnerTube(httpClient, retryDelay = {}),
                    fallbackStrategy =
                        object : ClientFallbackStrategy {
                            override fun resolveClients(hints: ContentHints) = listOf(YouTubeClient.WEB_EMBEDDED_PLAYER)
                        },
                    tokenProvider = NoTokenProvider,
                )

            director.fetchPlayerResponses(
                videoId = "video",
                playerConfig = PlayerConfig("player.js", 20668, "visitor", "2.20991231.00.00", "host-flags"),
                hints = ContentHints(isAgeRestricted = true),
            )

            assertEquals(true, "\"encryptedHostFlags\":\"host-flags\"" in requestBody)
            assertEquals(true, "\"clientVersion\":\"2.20991231.00.00\"" in requestBody)
            assertEquals("2.20991231.00.00", requestClientVersion)
            httpClient.close()
        }

    @Test
    fun coldTokenlessFastPathDoesNotFetchVisitorDataFirst() =
        runBlocking {
            var requests = 0
            val httpClient =
                HttpClient(
                    MockEngine {
                        requests++
                        respond(
                            PLAYER_RESPONSE.replace("?n=challenge", ""),
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val director =
                PlayerClientDirector(
                    innerTube = InnerTube(httpClient, retryDelay = {}),
                    fallbackStrategy =
                        object : ClientFallbackStrategy {
                            override fun resolveClients(hints: ContentHints) = listOf(YouTubeClient.VISIONOS)
                        },
                    tokenProvider = NoTokenProvider,
                )

            director.fetchPlayerResponses(
                videoId = "video",
                playerConfig = PlayerConfig("player.js", null, null, null),
                hints = ContentHints(),
            )

            assertEquals(1, requests)
            httpClient.close()
        }

    @Test
    fun visitorDataFetchIsBoundedBeforeTokenFallback() =
        runBlocking {
            var tokenRequests = 0
            val httpClient =
                HttpClient(
                    MockEngine {
                        delay(75)
                        respond(
                            "no visitor data",
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val tokenProvider =
                object : TokenProvider {
                    override suspend fun getPoToken(
                        videoId: String,
                        visitorData: String,
                        cookie: String?,
                    ): PoTokenResult? {
                        tokenRequests++
                        return null
                    }
                }
            val director =
                PlayerClientDirector(
                    innerTube = InnerTube(httpClient, retryDelay = {}),
                    fallbackStrategy =
                        object : ClientFallbackStrategy {
                            override fun resolveClients(hints: ContentHints) = listOf(YouTubeClient.TVHTML5_SIMPLY)
                        },
                    tokenProvider = tokenProvider,
                    visitorDataFetchTimeoutMs = 25L,
                )

            val batch =
                director.fetchPlayerResponses(
                    videoId = "video",
                    playerConfig = PlayerConfig("player.js", null, null, null),
                    hints = ContentHints(),
                )

            assertEquals(0, tokenRequests)
            assertEquals(0, batch.playableResponses.size)
            delay(100)
            httpClient.close()
        }

    @Test
    fun stalledClientIsBoundedAndFallsThroughToTheNextProfile() =
        runBlocking {
            var requests = 0
            val httpClient =
                HttpClient(
                    MockEngine { request ->
                        requests++
                        if (request.headers["X-YouTube-Client-Name"] == YouTubeClient.VISIONOS.clientId) {
                            delay(100)
                        }
                        respond(
                            PLAYER_RESPONSE.replace("?n=challenge", ""),
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val director =
                PlayerClientDirector(
                    innerTube = InnerTube(httpClient, retryDelay = {}),
                    fallbackStrategy =
                        object : ClientFallbackStrategy {
                            override fun resolveClients(hints: ContentHints) =
                                listOf(YouTubeClient.VISIONOS, YouTubeClient.ANDROID_VR_1_65_10)
                        },
                    tokenProvider = NoTokenProvider,
                    playerRequestTimeoutMs = 25L,
                )

            val batch =
                director.fetchPlayerResponses(
                    videoId = "video",
                    playerConfig = PlayerConfig("player.js", null, null, null),
                    hints = ContentHints(),
                )

            assertEquals(2, requests)
            assertEquals(YouTubeClient.ANDROID_VR_1_65_10.clientName, batch.playableResponses.single().clientName)
            httpClient.close()
        }

    private object NoTokenProvider : TokenProvider {
        override suspend fun getPoToken(
            videoId: String,
            visitorData: String,
            cookie: String?,
        ): PoTokenResult? = null
    }

    private companion object {
        const val PLAYER_RESPONSE =
            """{"playabilityStatus":{"status":"OK"},"streamingData":{"adaptiveFormats":[{"itag":251,"url":"https://example.test/audio?n=challenge","mimeType":"audio/webm","bitrate":128000}]}}"""
        const val HLS_PLAYER_RESPONSE =
            """{"playabilityStatus":{"status":"OK"},"streamingData":{"hlsManifestUrl":"https://example.test/live.m3u8"}}"""
        const val WEB_SABR_PLAYER_RESPONSE =
            """{"playabilityStatus":{"status":"OK"},"streamingData":{"serverAbrStreamingUrl":"https://example.test/sabr","adaptiveFormats":[{"itag":140,"mimeType":"audio/mp4","bitrate":128000}]},"playerConfig":{"mediaCommonConfig":{"mediaUstreamerRequestConfig":{"videoPlaybackUstreamerConfig":"AQID"}}}}"""
    }
}
