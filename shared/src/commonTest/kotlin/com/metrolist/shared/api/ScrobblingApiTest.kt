package com.metrolist.shared.api

import com.metrolist.shared.api.lastfm.LastFM
import com.metrolist.shared.api.listenbrainz.ListenBrainz
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class ScrobblingApiTest {
    @BeforeTest
    fun initializeLastFm() {
        LastFM.initialize("api-key", "secret")
        LastFM.sessionKey = "session-key"
    }

    @Test
    fun lastFmTreatsHttpAndApiErrorsAsFailures() =
        runBlocking {
            val httpFailure = client("server error", HttpStatusCode.InternalServerError)
            val apiFailure = client("""{"error":9,"message":"Invalid session key"}""")

            assertTrue(LastFM.scrobble(httpFailure, "Artist", "Track", 1L).isFailure)
            assertTrue(LastFM.scrobble(apiFailure, "Artist", "Track", 1L).isFailure)
            assertEquals(
                ScrobbleFailureDisposition.RETRY,
                LastFM.scrobble(httpFailure, "Artist", "Track", 1L).exceptionOrNullAsApi().disposition,
            )
            assertEquals(
                ScrobbleFailureDisposition.AUTHENTICATION,
                LastFM.scrobble(apiFailure, "Artist", "Track", 1L).exceptionOrNullAsApi().disposition,
            )
        }

    @Test
    fun lastFmRejectsIgnoredScrobble() =
        runBlocking {
            val client = client("""{"scrobbles":{"@attr":{"accepted":"0","ignored":"1"}}}""")

            assertTrue(LastFM.scrobble(client, "Artist", "Track", 1L).isFailure)
        }

    @Test
    fun listenBrainzValidatesTokenAndSubmissionFailures() =
        runBlocking {
            val validClient =
                HttpClient(
                    MockEngine { request ->
                        assertEquals("Token token", request.headers[HttpHeaders.Authorization])
                        respond(
                            """{"code":200,"valid":true,"user_name":"listener"}""",
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                )
            val user = ListenBrainz.validateToken(validClient, "token").getOrThrow()
            assertEquals("listener", user.username)

            val failed =
                ListenBrainz.scrobble(
                    client("""{"error":"bad token"}""", HttpStatusCode.Unauthorized),
                    "bad",
                    "Artist",
                    "Track",
                    1L,
                )
            assertTrue(failed.isFailure)
        }

    @Test
    fun transientStatusesAndRetryAfterArePreserved() =
        runBlocking {
            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            """{"error":"timeout"}""",
                            HttpStatusCode.RequestTimeout,
                            headersOf(HttpHeaders.ContentType to listOf("application/json"), HttpHeaders.RetryAfter to listOf("7")),
                        )
                    },
                )

            val error = ListenBrainz.scrobble(client, "token", "Artist", "Track", 1L).exceptionOrNullAsApi()
            assertEquals(ScrobbleFailureDisposition.RETRY, error.disposition)
            assertEquals(7_000L, error.retryAfterMs)
        }

    @Test
    fun cancellationIsNotConvertedToFailure() =
        runBlocking {
            val client = HttpClient(MockEngine { throw CancellationException("cancelled") })
            assertFailsWith<CancellationException> {
                LastFM.scrobble(client, "Artist", "Track", 1L)
            }
            assertFailsWith<CancellationException> {
                ListenBrainz.scrobble(client, "token", "Artist", "Track", 1L)
            }
            Unit
        }

    @Test
    fun listenBrainzRequiresServerUsername() =
        runBlocking {
            assertTrue(ListenBrainz.validateToken(client("""{"valid":true}"""), "token").isFailure)
        }

    private fun client(
        body: String,
        status: HttpStatusCode = HttpStatusCode.OK,
    ) = HttpClient(
        MockEngine {
            respond(body, status, headersOf(HttpHeaders.ContentType, "application/json"))
        },
    )
}

private fun Result<*>.exceptionOrNullAsApi(): ScrobbleApiException =
    exceptionOrNull() as? ScrobbleApiException ?: error("Expected ScrobbleApiException")
