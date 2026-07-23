package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.extraction.models.PlayerConfig
import com.metrolist.shared.youtube.playback.PoTokenResult
import com.metrolist.shared.youtube.playback.TokenProvider
import com.metrolist.shared.youtube.strategy.ClientFallbackStrategy
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class PlayerClientDirectorTest {
    @Test
    fun requiredPoTokenClientIsSkippedWhenProviderHasNoToken() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond("{}", HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }
            val director =
                PlayerClientDirector(
                    innerTube = InnerTube(client, retryDelay = {}),
                    fallbackStrategy =
                        object : ClientFallbackStrategy {
                            override fun resolveClients(hints: ContentHints) = listOf(YouTubeClient.TVHTML5_SIMPLY)
                        },
                    tokenProvider = NoTokenProvider,
                )

            val batch =
                director.fetchPlayerResponses(
                    videoId = "video",
                    playerConfig = PlayerConfig("player.js", null, "visitor", null),
                    hints = ContentHints(),
                )

            assertEquals(0, requests)
            assertEquals(0, batch.playableResponses.size)
            client.close()
        }

    @Test
    fun unresolvedNUrlDoesNotStopClientFallback() =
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

            assertEquals(2, requests)
            assertEquals(2, batch.playableResponses.size)
            client.close()
        }

    @Test
    fun tokenizedRequestKeepsTheSessionSnapshotUsedToMintItsToken() =
        runBlocking {
            var requestCookie: String? = null
            var requestVisitor: String? = null
            val httpClient =
                HttpClient(
                    MockEngine { request ->
                        requestCookie = request.headers[HttpHeaders.Cookie]
                        requestVisitor = request.headers["X-Goog-Visitor-Id"]
                        respond(
                            PLAYER_RESPONSE,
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
            val tokenClient = YouTubeClient.TVHTML5_SIMPLY.copy(loginSupported = true)
            val director =
                PlayerClientDirector(
                    innerTube,
                    object : ClientFallbackStrategy {
                        override fun resolveClients(hints: ContentHints) = listOf(tokenClient)
                    },
                    tokenProvider,
                )

            director.fetchPlayerResponses(
                "video",
                PlayerConfig("player.js", null, "visitor-config", null),
                ContentHints(),
                acceptCipherOnlyResponse = true,
            )

            assertEquals("SAPISID=session-one", requestCookie)
            assertEquals("visitor-one", requestVisitor)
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
    }
}
