package com.metrolist.shared.viewmodels

import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.api.responseDecodeDispatcher
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockEngineConfig
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BrowseViewModelTest {
    @Test
    fun emptyShelfLoadsOnDemandAndFailedCursorRetriesBeforeTheOuterPage() =
        runTest {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val previous = responseDecodeDispatcher
            responseDecodeDispatcher = StandardTestDispatcher(testScheduler)
            val requests = mutableListOf<String?>()
            var failShelf = true
            val client =
                HttpClient(
                    MockEngine(
                        MockEngineConfig().apply {
                            dispatcher = StandardTestDispatcher(testScheduler)
                            addHandler { request ->
                                val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                                val token = body["continuation"]?.jsonPrimitive?.content
                                requests += token
                                val response =
                                    when (token) {
                                        null -> {
                                            """{"contents":{"sectionListRenderer":{"contents":[{"musicShelfRenderer":{"title":{"simpleText":"Tracks"},

"contents":[],
"continuations":[{"nextContinuationData":{"continuation":"shelf"}}]}}],
"continuations":[{"nextContinuationData":{"continuation":"outer"}}]}}}"""
                                        }

                                        "shelf" -> {
                                            if (failShelf) {
                                                "{}"
                                            } else {
                                                """{"continuationContents":{"musicShelfContinuation":{"contents":[{"musicResponsiveListItemRenderer":{"playlistItemData":{"videoId":"song"},

"flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"simpleText":"Song"}}}]}}]}}}"""
                                            }
                                        }

                                        "outer" -> {
                                            """{"continuationContents":{"sectionListContinuation":{"contents":[{"musicShelfRenderer":{"title":{"simpleText":"Second"},

"contents":[],
"continuations":[{"nextContinuationData":{"continuation":"second-shelf"}}]}}]}}}"""
                                        }

                                        "second-shelf" -> {
                                            """{"continuationContents":{"musicShelfContinuation":{"contents":[]}}}"""
                                        }

                                        else -> {
                                            error("Unexpected cursor")
                                        }
                                    }
                                respond(
                                    response,
                                    if (token == "shelf" && failShelf) HttpStatusCode.BadRequest else HttpStatusCode.OK,
                                    headersOf(HttpHeaders.ContentType, "application/json"),
                                )
                            }
                        },
                    ),
                ) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
            try {
                val model =
                    BrowseViewModel("artist-songs", null, null, this, YouTubeRepository(InnerTube(client, retryDelay = {})))
                advanceUntilIdle()
                assertEquals(listOf<String?>(null), requests)
                assertFalse(model.isLoading)
                assertTrue(
                    model.page.sections
                        .single()
                        .items
                        .isEmpty(),
                )
                assertTrue(model.hasMore)
                model.loadMore()
                advanceUntilIdle()
                assertTrue(model.loadMoreFailed)
                assertEquals(
                    "shelf",
                    model.page.sections
                        .single()
                        .continuation,
                )
                failShelf = false
                model.loadMore()
                advanceUntilIdle()
                assertFalse(model.loadMoreFailed)
                assertEquals(
                    listOf("song"),
                    model.page.sections
                        .single()
                        .items
                        .map { it.id },
                )
                model.loadMore()
                advanceUntilIdle()
                assertEquals(listOf(null, "shelf", "shelf", "outer"), requests)
                assertEquals(
                    "second-shelf",
                    model.page.sections
                        .last()
                        .continuation,
                )
                model.loadMore()
                advanceUntilIdle()
                assertEquals(listOf(null, "shelf", "shelf", "outer", "second-shelf"), requests)
                assertFalse(model.hasMore)
                assertEquals(listOf("Tracks", "Second"), model.page.sections.map { it.title })
            } finally {
                client.close()
                responseDecodeDispatcher = previous
                Settings.replaceSharedForTest(null)
            }
        }
}
