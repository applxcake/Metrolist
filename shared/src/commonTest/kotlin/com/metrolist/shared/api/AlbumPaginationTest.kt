package com.metrolist.shared.api

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.models.response.BrowseResponse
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
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class AlbumPaginationTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun albumUsesEmbeddedTracksAndDefersItsContinuation() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            if (requests++ == 0) initial else continuation,
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
            try {
                val repository = YouTubeRepository(InnerTube(client))
                val album = assertNotNull(repository.getAlbum("MPREb_test", loadAllPages = false))
                assertEquals(1, requests, "Embedded tracks must not trigger a second playlist browse or artist-artwork search")
                assertEquals(listOf("first"), album.songs.map { it.id })
                assertEquals(2, album.album.songCount, "Use the reported total, not the loaded page size")
                assertEquals(
                    "MPREb_test",
                    album.songs
                        .single()
                        .album
                        ?.id,
                )
                assertEquals(1, album.songs.single().trackNumber)
                assertEquals(
                    "Artist",
                    album.songs
                        .single()
                        .artists
                        .single()
                        .name,
                )
                assertNull(album.songs.single().totalTrackCount)
                val next = repository.continuePlaylistPage(assertNotNull(album.playlistPage))
                assertEquals(2, requests)
                assertEquals(listOf("first", "second"), next.songs.map { it.id })
                assertEquals(listOf(1, 2), next.songs.map { it.trackNumber })
                assertEquals(listOf(2, 2), next.songs.map { it.totalTrackCount })
                assertEquals(listOf("MPREb_test", "MPREb_test"), next.songs.map { it.album?.id })
                assertEquals(listOf("Artist", "Guest"), next.songs.map { it.artists.single().name })
                assertEquals(1, album.songs.size)
            } finally {
                client.close()
            }
        }

    @Test
    fun fullAlbumConsumersStillReceiveAllTracks() =
        runBlocking {
            var requests = 0
            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            if (requests++ == 0) initial else continuation,
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentType, "application/json"),
                        )
                    },
                ) { install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) } }
            try {
                val album = assertNotNull(YouTubeRepository(InnerTube(client)).getAlbum("MPREb_test"))
                assertEquals(2, requests)
                assertEquals(listOf("first", "second"), album.songs.map { it.id })
            } finally {
                client.close()
            }
        }

    @Test
    fun albumHeaderParserRetainsCanonicalPlaylistAndReportedCount() {
        val parsed =
            assertNotNull(YouTubeAlbumParser.parseAlbumHeader(repositoryJson.decodeFromString<BrowseResponse>(initial), "MPREb_test"))
        assertEquals("OLAK5uy_test", parsed.item.playlistId)
        assertEquals(2, parsed.item.songCount)
        assertEquals(
            "Artist",
            parsed.item.artists
                .single()
                .name,
        )
        assertNull(YouTubeAlbumParser.parseAlbumHeader(repositoryJson.decodeFromString<BrowseResponse>("{}"), "missing"))
    }

    private val initial = """{
      "microformat":{"microformatDataRenderer":{"urlCanonical":"https://www.youtube.com/playlist?list=OLAK5uy_test"}},
      "header":{"musicDetailHeaderRenderer":{
        "title":{"runs":[{"text":"Album"}]},
        "secondSubtitle":{"runs":[{"text":"2 songs"},{"text":" • "},{"text":"8 minutes"}]},
        "straplineTextOne":{"runs":[{"text":"Artist","navigationEndpoint":{"browseEndpoint":{"browseId":"UCtest"}}}]}
      }},
      "contents":{"twoColumnBrowseResultsRenderer":{"secondaryContents":{"sectionListRenderer":{"contents":[{
        "musicPlaylistShelfRenderer":{
          "contents":[{"musicResponsiveListItemRenderer":{
            "flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"First"}]}}}],
            "playlistItemData":{"videoId":"first"}
          }}],
          "continuations":[{"nextContinuationData":{"continuation":"page-2"}}]
        }
      }]}}}}
    }"""

    private val continuation = """{
      "continuationContents":{"musicPlaylistShelfContinuation":{"contents":[{"musicResponsiveListItemRenderer":{
        "flexColumns":[{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Second"}]}}},{"musicResponsiveListItemFlexColumnRenderer":{"text":{"runs":[{"text":"Guest","navigationEndpoint":{"browseEndpoint":{"browseId":"UCguest"}}}]}}}],
        "playlistItemData":{"videoId":"second"}
      }}]}}
    }"""
}
