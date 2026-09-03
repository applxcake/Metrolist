package com.metrolist.shared.api

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.models.YouTubeClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SearchHistorySyncTest {
    @Test
    fun privateSearchOmitsAccountIdentity() =
        runBlocking {
            val engine = MockEngine { respondJson("{}") }
            val innerTube = authenticatedInnerTube(engine)

            innerTube.search(YouTubeClient.WEB_REMIX, query = "private lookup", setLogin = false)

            val request = engine.requestHistory.single()
            assertNull(request.headers[HttpHeaders.Authorization])
            assertNull(request.headers[HttpHeaders.Cookie])
            assertNull(requestBody(request)["context"]!!.jsonObject["user"]?.jsonObject?.get("onBehalfOfUser"))
        }

    @Test
    fun submittedSearchUsesAccountIdentity() =
        runBlocking {
            val engine = MockEngine { respondJson("{}") }
            val innerTube = authenticatedInnerTube(engine)

            innerTube.search(YouTubeClient.WEB_REMIX, query = "submitted search", setLogin = true)

            val request = engine.requestHistory.single()
            assertNotNull(request.headers[HttpHeaders.Authorization])
            assertTrue(request.headers[HttpHeaders.Cookie].orEmpty().contains("SAPISID=session"))
            assertEquals(
                "channel-sync-id",
                requestBody(request)["context"]!!
                    .jsonObject["user"]!!
                    .jsonObject["onBehalfOfUser"]!!
                    .jsonPrimitive.content,
            )
        }

    @Test
    fun remoteHistoryKeepsOnlyHistorySuggestionsAndRemovalTokens() =
        runBlocking {
            val response =
                """
                {
                  "contents": [{
                    "searchSuggestionsSectionRenderer": {
                      "contents": [
                        {
                          "historySuggestionRenderer": {
                            "suggestion": {"runs": [{"text": "website search"}]},
                            "icon": {"iconType": "SEARCH_HISTORY"},
                            "serviceEndpoint": {"feedbackEndpoint": {"feedbackToken": "remove-one"}}
                          }
                        },
                        {
                          "searchSuggestionRenderer": {
                            "suggestion": {"runs": [{"text": "ordinary suggestion"}]},
                            "icon": {"iconType": "SEARCH"}
                          }
                        },
                        {
                          "searchSuggestionRenderer": {
                            "suggestion": {"runs": [{"text": "older website search"}]},
                            "toggledServiceEndpoint": {"feedbackEndpoint": {"feedbackToken": "remove-two"}}
                          }
                        }
                      ]
                    }
                  }]
                }
                """.trimIndent()
            val engine = MockEngine { respondJson(response) }
            val repository = YouTubeRepository(authenticatedInnerTube(engine))

            val history = repository.getSearchHistory()

            assertEquals(
                listOf(
                    YouTubeSearchHistoryEntry("website search", "remove-one"),
                    YouTubeSearchHistoryEntry("older website search", "remove-two"),
                ),
                history,
            )
            val request = engine.requestHistory.single()
            assertNotNull(request.headers[HttpHeaders.Authorization])
            assertEquals("", requestBody(request)["input"]!!.jsonPrimitive.content)
        }

    @Test
    fun clearingRemoteHistoryContinuesPastTheVisiblePage() =
        runBlocking {
            var suggestionsRequest = 0
            val nextPage =
                """
                {"contents":[{"historySuggestionRenderer":{
                  "suggestion":{"runs":[{"text":"older search"}]},
                  "serviceEndpoint":{"feedbackEndpoint":{"feedbackToken":"remove-two"}}
                }}]}
                """.trimIndent()
            val engine =
                MockEngine { request ->
                    if (request.url.encodedPath.endsWith("/feedback")) {
                        respondJson("{}")
                    } else {
                        respondJson(if (suggestionsRequest++ == 0) nextPage else "{}")
                    }
                }
            val repository = YouTubeRepository(authenticatedInnerTube(engine))

            repository.clearSearchHistory(listOf("remove-one"))

            val removedTokens =
                engine.requestHistory
                    .filter { it.url.encodedPath.endsWith("/feedback") }
                    .map {
                        requestBody(it)["feedbackTokens"]!!
                            .jsonArray
                            .single()
                            .jsonPrimitive.content
                    }
            assertEquals(listOf("remove-one", "remove-two"), removedTokens)
        }

    @Test
    fun removingRemoteHistoryUsesAuthenticatedFeedback() =
        runBlocking {
            val engine = MockEngine { respondJson("{}") }
            val repository = YouTubeRepository(authenticatedInnerTube(engine))

            repository.removeSearchHistoryItems(listOf("remove-one", "remove-one", "", "remove-two"))

            val request = engine.requestHistory.single()
            assertTrue(request.url.encodedPath.endsWith("/feedback"))
            assertNotNull(request.headers[HttpHeaders.Authorization])
            val tokens = requestBody(request)["feedbackTokens"]!!.jsonArray.map { it.jsonPrimitive.content }
            assertEquals(listOf("remove-one", "remove-two"), tokens)
        }

    private fun authenticatedInnerTube(engine: MockEngine): InnerTube =
        InnerTube(
            HttpClient(engine) {
                install(ContentNegotiation) {
                    json(Json { ignoreUnknownKeys = true })
                }
            },
            retryDelay = {},
        ).apply {
            cookie = "SAPISID=session; PREF=theme=3"
            visitorData = "visitor-data"
            dataSyncId = "channel-sync-id"
            authUser = "0"
            useLoginForBrowse = true
        }

    private fun MockRequestHandleScope.respondJson(body: String) =
        respond(
            content = body,
            status = HttpStatusCode.OK,
            headers = headersOf(HttpHeaders.ContentType, "application/json"),
        )

    private fun requestBody(request: io.ktor.client.request.HttpRequestData) =
        Json.parseToJsonElement((request.body as io.ktor.http.content.TextContent).text).jsonObject
}
