package com.metrolist.shared.viewmodels

import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.HttpHeaders
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

@OptIn(ExperimentalCoroutinesApi::class)
class AlbumContentFilterTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun unblockingRestoresInitiallyHiddenTracksWithoutReloadingTheAlbum() =
        runTest {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine { request ->
                        requests++
                        val browseId =
                            Json
                                .parseToJsonElement(
                                    (request.body as TextContent).text,
                                ).jsonObject["browseId"]
                                ?.jsonPrimitive
                                ?.content
                        respond(
                            if (browseId == "MPREb_test") header else tracks,
                            headers = headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
            try {
                val blocked = SongItem("blocked", "Blocked", null, emptyList(), null)
                BlockedContent.rememberDislikedSong(blocked)
                val viewModel = AlbumViewModel("MPREb_test", backgroundScope, YouTubeRepository(InnerTube(client)))
                runCurrent()
                withContext(Dispatchers.Default) {
                    withTimeout(5_000) {
                        while (viewModel.albumPage.value == null || viewModel.isLoading.value) delay(10)
                    }
                }
                assertEquals(listOf("clean"), viewModel.songs.value.map { it.id })
                assertNotNull(viewModel.albumPage.value?.playlistPage)

                BlockedContent.unblockSong(blocked.id)
                runCurrent()
                assertEquals(listOf("blocked", "clean"), viewModel.songs.value.map { it.id })
                assertEquals(listOf("blocked", "clean"), viewModel.allSongs().map { it.id })
                BlockedContent.rememberDislikedSong(blocked)
                runCurrent()
                assertEquals(listOf("clean"), viewModel.songs.value.map { it.id })
                assertEquals(listOf("clean"), viewModel.allSongs().map { it.id })
                assertEquals(2, requests)
            } finally {
                client.close()
            }
        }

    private val header = """{
      "microformat":{"microformatDataRenderer":{"urlCanonical":"https://www.youtube.com/playlist?list=OLAK5uy_test"}},
      "header":{"musicDetailHeaderRenderer":{"title":{"runs":[{"text":"Album"}]}}}
    }"""

    private val tracks = """{
      "contents":{"twoColumnBrowseResultsRenderer":{"secondaryContents":{"sectionListRenderer":{"contents":[{
        "musicPlaylistShelfRenderer":{"contents":[
          {"musicResponsiveListItemRenderer":{
            "flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Blocked"}]}}}],
            "playlistItemData":{"videoId":"blocked"}
          }},
          {"musicResponsiveListItemRenderer":{
            "flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Clean"}]}}}],
            "playlistItemData":{"videoId":"clean"}
          }}
        ]}
      }]}}}}
    }"""
}
