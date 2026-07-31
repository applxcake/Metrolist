package com.metrolist.shared.api

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.model.BrowseItem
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
import kotlin.test.assertIs

class HomePageParsingTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun exploreKeepsMoodAndGenresShelfSeparateFromCategoryChips() =
        runBlocking {
            val repository = repository(EXPLORE_RESPONSE)

            val page = repository.getHomePageData(browseId = "FEmusic_explore")

            assertEquals(listOf("New releases"), page.chips.map { it.title })
            val section = page.sections.single()
            assertEquals("Moods and genres", section.title)
            assertEquals("FEmusic_moods_and_genres", section.browseId)
            assertEquals(listOf("Chill", "Energise"), section.items.map { it.title })
            assertIs<BrowseItem>(section.items.first())
            Unit
        }

    @Test
    fun homeContinuationKeepsShelvesAndNextToken() =
        runBlocking {
            val repository = repository(CONTINUATION_RESPONSE)

            val (sections, continuation) = repository.getHomeSectionsContinuation("page-1")

            assertEquals("page-2", continuation)
            assertEquals(listOf("Quick picks"), sections.map { it.title })
            assertEquals(listOf("song-1"), sections.single().items.map { it.id })
            assertIs<SongItem>(sections.single().items.single())
            Unit
        }

    private fun repository(response: String): YouTubeRepository {
        val client =
            HttpClient(
                MockEngine {
                    respond(
                        content = response,
                        status = HttpStatusCode.OK,
                        headers = headersOf(HttpHeaders.ContentType, "application/json"),
                    )
                },
            ) {
                install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
            }
        return YouTubeRepository(InnerTube(client))
    }

    private companion object {
        const val EXPLORE_RESPONSE =
            """
            {
              "contents": {"singleColumnBrowseResultsRenderer": {"tabs": [{"tabRenderer": {"content": {
                "sectionListRenderer": {"contents": [
                  {"musicCategoryListRenderer": {"items": [
                    {"musicCategoryListItemRenderer": {
                      "title": {"runs": [{"text": "New releases"}]},
                      "navigationEndpoint": {"browseEndpoint": {"browseId": "FEmusic_new_releases"}}
                    }}
                  ]}},
                  {"musicCarouselShelfRenderer": {
                    "header": {"musicCarouselShelfBasicHeaderRenderer": {
                      "title": {"runs": [{
                        "text": "Moods and genres",
                        "navigationEndpoint": {"browseEndpoint": {"browseId": "FEmusic_moods_and_genres"}}
                      }]}
                    }},
                    "contents": [
                      {"musicNavigationButtonRenderer": {
                        "buttonText": {"runs": [{"text": "Chill"}]},
                        "clickCommand": {"browseEndpoint": {"browseId": "FEmusic_moods_and_genres_category", "params": "chill"}}
                      }},
                      {"musicNavigationButtonRenderer": {
                        "buttonText": {"runs": [{"text": "Energise"}]},
                        "clickCommand": {"browseEndpoint": {"browseId": "FEmusic_moods_and_genres_category", "params": "energy"}}
                      }}
                    ]
                  }}
                ]}
              }}}]}}
            }
            """

        const val CONTINUATION_RESPONSE =
            """
            {
              "continuationContents": {"sectionListContinuation": {
                "contents": [{"musicCarouselShelfRenderer": {
                  "header": {"musicCarouselShelfBasicHeaderRenderer": {"title": {"runs": [{"text": "Quick picks"}]}}},
                  "contents": [{"musicResponsiveListItemRenderer": {
                    "flexColumns": [{"musicResponsiveListItemFlexColumnRenderer": {
                      "text": {"runs": [{"text": "Song one"}]}
                    }}],
                    "playlistItemData": {"videoId": "song-1"}
                  }}]
                }}],
                "continuations": [{"nextContinuationData": {"continuation": "page-2"}}]
              }}
            }
            """
    }
}
