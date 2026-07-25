package com.metrolist.shared.api

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.model.SongItem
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

class PlaylistSectionsTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun playlistSongsExcludesSuggestions() {
        val track = song("track")
        val continuedTrack = song("continued")
        val suggestion = song("suggestion")

        val sections =
            mapOf(
                "Tracks" to listOf(track),
                "Continuation" to listOf(continuedTrack),
                "Suggestions" to listOf(suggestion),
            )

        assertEquals(listOf(track, continuedTrack), sections.playlistSongs())
        assertEquals(listOf(suggestion), sections.playlistSuggestions())
    }

    @Test
    fun sectionListContinuationKeepsSuggestionsSeparate() =
        runBlocking {
            val responses =
                ArrayDeque(
                    listOf(
                        INITIAL_EMPTY_PLAYLIST_RESPONSE,
                        SUGGESTIONS_CONTINUATION_RESPONSE,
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

            val sections = YouTubeRepository(InnerTube(client)).getPlaylist("PLtest")

            assertEquals(emptyList(), sections.playlistSongs())
            assertEquals(listOf("suggestion"), sections["Suggestions"]?.map { it.id })
            assertEquals(listOf("suggestion"), sections.playlistSuggestions().map { it.id })
            client.close()
        }

    @Test
    fun playlistReadsEveryContinuationActionAndCommand() =
        runBlocking {
            val responses =
                ArrayDeque(
                    listOf(
                        INITIAL_EMPTY_PLAYLIST_RESPONSE.replace("suggestions", "page-1"),
                        ACTIONS_CONTINUATION_RESPONSE,
                        COMMANDS_CONTINUATION_RESPONSE,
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

            val sections = YouTubeRepository(InnerTube(client)).getPlaylist("PLtest")

            assertEquals(listOf("first", "second"), sections.playlistSongs().map { it.id })
            client.close()
        }

    private fun song(id: String) =
        SongItem(
            id = id,
            title = id,
            thumbnail = null,
            artists = emptyList(),
            album = null,
        )

    private companion object {
        const val INITIAL_EMPTY_PLAYLIST_RESPONSE =
            """{"header":{"musicDetailHeaderRenderer":{"title":{"runs":[{"text":"hi"}]}}},"contents":{"twoColumnBrowseResultsRenderer":{"secondaryContents":{"sectionListRenderer":{"contents":[],"continuations":[{"nextContinuationData":{"continuation":"suggestions"}}]}}}}}"""

        const val SUGGESTIONS_CONTINUATION_RESPONSE =
            """{"continuationContents":{"sectionListContinuation":{"contents":[{"musicShelfRenderer":{"title":{"runs":[{"text":"Suggestions"}]},"contents":[{"musicResponsiveListItemRenderer":{"flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Suggested song"}]}}}],"playlistItemData":{"videoId":"suggestion"}}}]}}]}}}"""

        const val ACTIONS_CONTINUATION_RESPONSE =
            """{"onResponseReceivedActions":[{"appendContinuationItemsAction":{"continuationItems":[{"musicResponsiveListItemRenderer":{"flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"First"}]}}}],"playlistItemData":{"videoId":"first"}}}]}},{"appendContinuationItemsAction":{"continuationItems":[{"continuationItemRenderer":{"continuationEndpoint":{"continuationCommand":{"token":"page-2"}}}}]}}]}"""

        const val COMMANDS_CONTINUATION_RESPONSE =
            """{"onResponseReceivedCommands":[{"appendContinuationItemsCommand":{"continuationItems":[{"musicResponsiveListItemRenderer":{"flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Second"}]}}}],"playlistItemData":{"videoId":"second"}}}]}}]}"""
    }
}
