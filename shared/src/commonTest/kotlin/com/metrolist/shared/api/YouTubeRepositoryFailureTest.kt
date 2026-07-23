package com.metrolist.shared.api

import com.metrolist.shared.api.innertube.InnerTube
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class YouTubeRepositoryFailureTest {
    @Test
    fun episodeSaveRejectsHttpFailure() =
        runBlocking {
            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            "{}",
                            HttpStatusCode.ServiceUnavailable,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }

            assertFalse(YouTubeRepository(InnerTube(client, retryDelay = {})).saveEpisode("episode"))
            client.close()
        }

    @Test
    fun repositoryDoesNotSwallowCancellation() {
        assertFailsWith<CancellationException> {
            runBlocking {
                val client =
                    HttpClient(
                        MockEngine {
                            respond(
                                "{}",
                                HttpStatusCode.ServiceUnavailable,
                                headersOf(HttpHeaders.ContentType, "application/json"),
                            )
                        },
                    ) {
                        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                    }
                YouTubeRepository(
                    InnerTube(client, retryDelay = { throw CancellationException("cancelled") }),
                ).getHomePageData()
            }
        }
    }
}
