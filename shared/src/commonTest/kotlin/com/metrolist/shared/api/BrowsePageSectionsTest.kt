package com.metrolist.shared.api

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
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
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BrowsePageSectionsTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun browsePageFollowsShelfContinuationWhenFirstPageIsEmpty() =
        runBlocking {
            val responses =
                ArrayDeque(
                    listOf(
                        EMPTY_FIRST_PAGE_PLAYLIST_BROWSE,
                        PLAYLIST_SHELF_CONTINUATION,
                    ),
                )
            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            content = responses.removeFirst(),
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) {
                        json(Json { ignoreUnknownKeys = true })
                    }
                }

            val pageData = YouTubeRepository(InnerTube(client)).getBrowsePageData("RDAMPLmoodmix")

            assertEquals(1, pageData.sections.size)
            assertEquals("Tracks", pageData.sections[0].title)
            assertTrue(pageData.sections[0].isListStyle)
            assertEquals(listOf("track"), pageData.sections[0].items.map { it.id })
            client.close()
        }

    @Test
    fun browsePageParsesListShelfDirectlyWhenContentsPresent() =
        runBlocking {
            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            content = DIRECT_TRACKS_PLAYLIST_BROWSE,
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) {
                        json(Json { ignoreUnknownKeys = true })
                    }
                }

            val pageData = YouTubeRepository(InnerTube(client)).getBrowsePageData("RDAMPLmoodmix")

            assertEquals(1, pageData.sections.size)
            assertEquals(listOf("track"), pageData.sections[0].items.map { it.id })
            client.close()
        }

    @Test
    fun browsePageFollowsActionBasedShelfContinuation() =
        runBlocking {
            val responses =
                ArrayDeque(
                    listOf(
                        EMPTY_FIRST_PAGE_PLAYLIST_BROWSE,
                        ACTIONS_PLAYLIST_CONTINUATION,
                    ),
                )
            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            content = responses.removeFirst(),
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) {
                        json(Json { ignoreUnknownKeys = true })
                    }
                }

            val pageData = YouTubeRepository(InnerTube(client)).getBrowsePageData("RDAMPLmoodmix")

            assertEquals(listOf("action-track"), pageData.sections.single().items.map { it.id })
            client.close()
        }

    @Test
    fun browsePageWithoutShelfContinuationStaysSinglePage() =
        runBlocking {
            val responses =
                ArrayDeque(
                    listOf(
                        EMPTY_FIRST_PAGE_PLAYLIST_BROWSE,
                    ),
                )
            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            content = responses.removeFirst(),
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) {
                        json(Json { ignoreUnknownKeys = true })
                    }
                }

            val pageData = YouTubeRepository(InnerTube(client)).getBrowsePageData("RDAMPLmoodmix")

            assertTrue(pageData.sections.isEmpty())
            client.close()
        }

    @Test
    fun browsePageUsesSecondaryContentsOverHeaderOnlyTabs() =
        runBlocking {
            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            content = TABS_HEADER_WITH_SECONDARY_TRACKS_BROWSE,
                            status = HttpStatusCode.OK,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) {
                    install(ContentNegotiation) {
                        json(Json { ignoreUnknownKeys = true })
                    }
                }

            val pageData = YouTubeRepository(InnerTube(client)).getBrowsePageData("RDAMPLmoodmix")

            assertEquals(1, pageData.sections.size)
            assertEquals(listOf("track"), pageData.sections[0].items.map { it.id })
            client.close()
        }

    private companion object {
        const val EMPTY_FIRST_PAGE_PLAYLIST_BROWSE =
            """{"contents":{"twoColumnBrowseResultsRenderer":{"secondaryContents":{"sectionListRenderer":{"contents":[{"musicPlaylistShelfRenderer":{"title":{"runs":[{"text":"Tracks"}]},"contents":[],"continuations":[{"nextContinuationData":{"continuation":"tracks-cont"}}]}}]}}}}}"""

        const val DIRECT_TRACKS_PLAYLIST_BROWSE =
            """{"contents":{"twoColumnBrowseResultsRenderer":{"secondaryContents":{"sectionListRenderer":{"contents":[{"musicPlaylistShelfRenderer":{"title":{"runs":[{"text":"Tracks"}]},"contents":[{"musicResponsiveListItemRenderer":{"flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Track"}]}}}],"playlistItemData":{"videoId":"track"}}}]}}]}}}}}"""

        const val PLAYLIST_SHELF_CONTINUATION =
            """{"continuationContents":{"musicPlaylistShelfContinuation":{"contents":[{"musicResponsiveListItemRenderer":{"flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Track"}]}}}],"playlistItemData":{"videoId":"track"}}}]}}}"""

        const val ACTIONS_PLAYLIST_CONTINUATION =
            """{"onResponseReceivedActions":[{"appendContinuationItemsAction":{"continuationItems":[{"musicResponsiveListItemRenderer":{"flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Action track"}]}}}],"playlistItemData":{"videoId":"action-track"}}}]}}]}"""

        const val TABS_HEADER_WITH_SECONDARY_TRACKS_BROWSE =
            """{"contents":{"twoColumnBrowseResultsRenderer":{"tabs":[{"tabRenderer":{"content":{"sectionListRenderer":{"contents":[{"musicResponsiveHeaderRenderer":{"title":{"runs":[{"text":"Mood Mix"}]}}}]}}}}],"secondaryContents":{"sectionListRenderer":{"contents":[{"musicPlaylistShelfRenderer":{"title":{"runs":[{"text":"Tracks"}]},"contents":[{"musicResponsiveListItemRenderer":{"flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Track"}]}}}],"playlistItemData":{"videoId":"track"}}}]}}]}}}}}"""
    }
}
