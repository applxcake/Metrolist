package com.metrolist.shared.api

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.InnerTubeHttpException
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.viewmodels.PlaylistPageLoader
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IncrementalPlaylistTest {
    @BeforeTest
    fun setUp() = Settings.replaceSharedForTest(Settings(MapSettings()))

    @AfterTest
    fun tearDown() = Settings.replaceSharedForTest(null)

    @Test
    fun missingSavedEpisodeTokenStopsAtTheFirstMatchingPage() =
        runBlocking {
            var browseRequests = 0
            var edits = 0
            val client =
                HttpClient(
                    MockEngine { request ->
                        if (request.url.encodedPath.endsWith("/browse/edit_playlist")) {
                            edits++
                            respond("{}", headers = headersOf(HttpHeaders.ContentType, "application/json"))
                        } else {
                            browseRequests++
                            respond(page(0, 100), headers = headersOf(HttpHeaders.ContentType, "application/json"))
                        }
                    },
                ) { install(ContentNegotiation) { json() } }
            try {
                val repository = YouTubeRepository(InnerTube(client))
                repository.setEpisodeSaved("song", saved = false).getOrThrow()
                assertEquals(1, browseRequests)
                assertEquals(1, edits)
            } finally {
                client.close()
            }
        }

    @Test
    fun streamIsColdAndFullCollectionKeepsOccurrencesAcrossOneHundredPages() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine { request ->
                        requests++
                        val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                        val index = body["continuation"]?.jsonPrimitive?.contentOrNull?.toInt() ?: 0
                        respond(page(index, 100), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                ) { install(ContentNegotiation) { json() } }
            try {
                val repository = YouTubeRepository(InnerTube(client))
                val pages = repository.getPlaylistPages("PLsource", applyContentFilters = false)
                assertEquals(0, requests)
                val initial = pages.first()
                assertEquals(1, requests)
                assertEquals(1, initial.songs.size)
                val deltas = repository.playlistPages(initial, applyContentFilters = false).toList()
                assertEquals(100, requests)
                assertTrue(deltas.all { it.songs.size == 1 })
                assertFalse(deltas.last().hasMore)
                assertEquals(1, initial.songs.size, "The initial cursor is immutable")
                val complete = repository.completePlaylistPage(initial, applyContentFilters = false)
                assertEquals(100, complete.songs.size)
                assertEquals((0 until 100).map { "occurrence-$it" }, complete.songs.map { it.playlistSetVideoId })
                assertFalse(complete.hasMore)
                requests = 0
                assertTrue(repository.playlistContainsSong("PLsource", "song"))
                assertEquals(1, requests)
            } finally {
                client.close()
            }
        }

    @Test
    fun failedContinuationCanRetryTheSameCursor() =
        runBlocking {
            var fail = true
            val client =
                HttpClient(
                    MockEngine { request ->
                        val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                        if (body["continuation"]?.jsonPrimitive?.contentOrNull != null && fail) {
                            respond("{}", HttpStatusCode.BadRequest)
                        } else {
                            respond(
                                page(
                                    if (body["continuation"]?.jsonPrimitive?.contentOrNull ==
                                        null
                                    ) {
                                        0
                                    } else {
                                        1
                                    },
                                    2,
                                ),
                                headers = headersOf(HttpHeaders.ContentType, "application/json"),
                            )
                        }
                    },
                ) { install(ContentNegotiation) { json() } }
            try {
                val repository = YouTubeRepository(InnerTube(client, retryDelay = {}))
                val first = repository.getPlaylistPageData("PLsource", false)
                assertFailsWith<InnerTubeHttpException> { repository.completePlaylistPage(first, false) }
                fail = false
                assertEquals(2, repository.completePlaylistPage(first, false).songs.size)
            } finally {
                client.close()
            }
        }

    @Test
    fun cumulativeCollectorsRecheckPreviouslyLoadedRowsAgainstCurrentBlocks() =
        runBlocking {
            val client =
                HttpClient(
                    MockEngine { request ->
                        val body = Json.parseToJsonElement((request.body as TextContent).text).jsonObject
                        val index = body["continuation"]?.jsonPrimitive?.contentOrNull?.toInt() ?: 0
                        respond(page(index, 2), headers = headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                ) { install(ContentNegotiation) { json() } }
            try {
                val repository = YouTubeRepository(InnerTube(client))
                val initial = repository.getPlaylistPageData("PLsource")
                BlockedContent.rememberDislikedSong(initial.songs.single())
                assertTrue(repository.completePlaylistPage(initial).songs.isEmpty())
                assertTrue(repository.continuePlaylistPage(initial).songs.isEmpty())
                val loader = PlaylistPageLoader(repository, "PLsource")
                loader.loadFirst()
                assertEquals(
                    1,
                    loader.page.value!!
                        .songs.size,
                )
                assertEquals(2, loader.complete().songs.size)
                assertEquals(1, initial.songs.size)
            } finally {
                BlockedContent.unblockSong("song")
                client.close()
            }
        }

    @Test
    fun podcastFirstPageDoesNotFetchSavedMembershipOrContinuations() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        requests++
                        respond(page(0, 100), headers = headersOf(HttpHeaders.ContentType, "application/json"))
                    },
                ) { install(ContentNegotiation) { json() } }
            try {
                val first = YouTubeRepository(InnerTube(client)).getPodcastPages("MPSPsource").first()
                assertEquals(1, requests)
                assertEquals(listOf("song"), first.episodes.map { it.id })
                assertEquals("1", first.continuation)
            } finally {
                client.close()
            }
        }

    @Test
    fun thumbnailFetchPropagatesCancellation() =
        runBlocking<Unit> {
            val client = HttpClient(MockEngine { throw CancellationException("cancelled") }) { install(ContentNegotiation) { json() } }
            try {
                assertFailsWith<CancellationException> { YouTubeRepository(InnerTube(client)).fetchArtistThumbnail("artist") }
            } finally {
                client.close()
            }
        }

    private fun page(
        index: Int,
        count: Int,
    ): String {
        val shelf = """{
          "contents":[{"musicResponsiveListItemRenderer":{
            "flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Song"}]}}}],
            "playlistItemData":{"videoId":"song","playlistSetVideoId":"occurrence-$index"}
          }}]
          ${if (index + 1 < count) ",\"continuations\":[{\"nextContinuationData\":{\"continuation\":\"${index + 1}\"}}]" else ""}
        }"""
        return if (index == 0) {
            """{"contents":{"sectionListRenderer":{"contents":[{"musicPlaylistShelfRenderer":$shelf}]}}}"""
        } else {
            """{"continuationContents":{"musicPlaylistShelfContinuation":$shelf}}"""
        }
    }
}
