package com.metrolist.shared.api.artwork

import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AppleMusicArtworkServiceTest {
    @Test
    fun albumArtworkUsesCollectionEditionAndKeepsExplicitCachesSeparate(): Unit =
        runBlocking {
            withFreshSettings {
                val client = searchClient(songSearch(CLEAN_ALBUM_TRACK, EXPLICIT_ALBUM_TRACK))
                val service = AppleMusicArtworkService(client)

                try {
                    val clean = service.fetchArtwork("Track", "Artist", "Album (Clean)", explicit = false)
                    val explicit = service.fetchArtwork("Track", "Artist", "Album (Explicit)", explicit = true)

                    assertEquals(CLEAN_ARTWORK, clean)
                    assertEquals(EXPLICIT_ARTWORK, explicit)
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun albumlessArtworkUsesTrackExplicitness(): Unit =
        runBlocking {
            withFreshSettings {
                val client = searchClient(songSearch(CLEAN_TRACK_ON_EXPLICIT_ALBUM, EXPLICIT_TRACK_ON_CLEAN_ALBUM))
                val service = AppleMusicArtworkService(client)

                try {
                    assertEquals(CLEAN_ARTWORK, service.fetchArtwork("Single", "Artist", explicit = false))
                    assertEquals(EXPLICIT_ARTWORK, service.fetchArtwork("Single", "Artist", explicit = true))
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun unknownExplicitnessDoesNotConstrainArtworkEdition(): Unit =
        runBlocking {
            withFreshSettings {
                val client = searchClient(songSearch(EXPLICIT_ALBUM_TRACK))
                val service = AppleMusicArtworkService(client)

                try {
                    assertEquals(EXPLICIT_ARTWORK, service.fetchArtwork("Track", "Artist", "Album", explicit = null))
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun trackBadgeDoesNotChooseAnAlbumEdition(): Unit =
        runBlocking {
            withFreshSettings {
                val client = searchClient(songSearch(CLEAN_ALBUM_TRACK))
                val service = AppleMusicArtworkService(client)

                try {
                    assertEquals(CLEAN_ARTWORK, service.fetchArtwork("Track", "Artist", "Album", explicit = true))
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun distinctAlbumReleasesDoNotBorrowArtwork(): Unit =
        runBlocking {
            withFreshSettings {
                val client =
                    searchClient(
                        songSearch(
                            """{"trackName":"Cartunez Song","artistName":"Artist","collectionName":"xperiment","artworkUrl100":"$CLEAN_SOURCE","kind":"song","trackId":20}""",
                            """{"trackName":"Space Song","artistName":"Artist","collectionName":"UY SCUTI (Supernova Edition)","artworkUrl100":"$CLEAN_SOURCE","kind":"song","trackId":21}""",
                            """{"trackName":"Sick Song","artistName":"Artist","collectionName":"Love Sick (Deluxe)","artworkUrl100":"$CLEAN_SOURCE","kind":"song","trackId":22}""",
                        ),
                    )
                val service = AppleMusicArtworkService(client)

                try {
                    assertNull(service.fetchArtwork("Cartunez Song", "Artist", "xperiment - cartunez"))
                    assertNull(service.fetchArtwork("Space Song", "Artist", "UY SCUTI"))
                    assertNull(service.fetchArtwork("Sick Song", "Artist", "Love Sick"))
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    private suspend fun <T> withFreshSettings(block: suspend () -> T): T {
        Settings.replaceSharedForTest(
            Settings(MapSettings()).apply {
                lastResolvedContentCountry = "CA"
                appleMusicArtworkCacheJson = "{}"
            },
        )
        return try {
            block()
        } finally {
            Settings.replaceSharedForTest(null)
        }
    }

    private fun searchClient(responseJson: String): HttpClient =
        HttpClient(
            MockEngine { request ->
                if (request.url.parameters["entity"] == "song") {
                    respond(responseJson, HttpStatusCode.OK)
                } else {
                    respond(EMPTY_RESULTS, HttpStatusCode.OK)
                }
            },
        )

    private fun songSearch(vararg results: String): String = """{"resultCount":${results.size},"results":[${results.joinToString(",")}]}"""

    private companion object {
        const val CLEAN_SOURCE = "https://is1-ssl.mzstatic.com/image/thumb/Music/clean/100x100bb.jpg"
        const val EXPLICIT_SOURCE = "https://is1-ssl.mzstatic.com/image/thumb/Music/explicit/100x100bb.jpg"
        const val CLEAN_ARTWORK = "https://is1-ssl.mzstatic.com/image/thumb/Music/clean/4000x4000bb.jpg"
        const val EXPLICIT_ARTWORK = "https://is1-ssl.mzstatic.com/image/thumb/Music/explicit/4000x4000bb.jpg"
        const val EMPTY_RESULTS = """{"resultCount":0,"results":[]}"""

        const val CLEAN_ALBUM_TRACK =
            """{"trackName":"Track","artistName":"Artist","collectionName":"Album","artworkUrl100":"$CLEAN_SOURCE","kind":"song","trackId":1,"collectionExplicitness":"cleaned","trackExplicitness":"explicit"}"""
        const val EXPLICIT_ALBUM_TRACK =
            """{"trackName":"Track","artistName":"Artist","collectionName":"Album","artworkUrl100":"$EXPLICIT_SOURCE","kind":"song","trackId":2,"collectionExplicitness":"explicit","trackExplicitness":"notExplicit"}"""
        const val CLEAN_TRACK_ON_EXPLICIT_ALBUM =
            """{"trackName":"Single","artistName":"Artist","collectionName":"Collection A","artworkUrl100":"$CLEAN_SOURCE","kind":"song","trackId":3,"collectionExplicitness":"explicit","trackExplicitness":"cleaned"}"""
        const val EXPLICIT_TRACK_ON_CLEAN_ALBUM =
            """{"trackName":"Single","artistName":"Artist","collectionName":"Collection B","artworkUrl100":"$EXPLICIT_SOURCE","kind":"song","trackId":4,"collectionExplicitness":"notExplicit","trackExplicitness":"explicit"}"""
    }
}
