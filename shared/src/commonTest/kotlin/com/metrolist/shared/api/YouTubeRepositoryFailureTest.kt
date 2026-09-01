package com.metrolist.shared.api

import com.metrolist.innertubex.InnerTube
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
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class YouTubeRepositoryFailureTest {
    @Test
    fun playlistMembershipStopsAfterFindingSong() =
        runBlocking {
            var requestCount = 0
            val client =
                HttpClient(
                    MockEngine {
                        requestCount++
                        respond(
                            if (requestCount == 1) PLAYLIST_WITH_TARGET_AND_CONTINUATION else EMPTY_PLAYLIST,
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
                }

            assertTrue(YouTubeRepository(InnerTube(client, retryDelay = {})).playlistContainsSong("playlist", "target"))
            assertEquals(1, requestCount)
            client.close()
        }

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

    companion object {
        private const val PLAYLIST_WITH_TARGET_AND_CONTINUATION =
            """{"contents":{"twoColumnBrowseResultsRenderer":{"secondaryContents":{"sectionListRenderer":{"contents":[{"musicPlaylistShelfRenderer":{"contents":[{"musicResponsiveListItemRenderer":{"flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Target"}]}}}],"playlistItemData":{"videoId":"target"}}}],"continuations":[{"nextContinuationData":{"continuation":"next"}}]}}]}}}}}"""
        private const val EMPTY_PLAYLIST = "{}"
    }
}
