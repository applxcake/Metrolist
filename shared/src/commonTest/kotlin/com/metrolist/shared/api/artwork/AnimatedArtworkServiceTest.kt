package com.metrolist.shared.api.artwork

import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock

class AnimatedArtworkServiceTest {
    @Test
    fun propagatesRequestCancellation(): Unit =
        runBlocking {
            withFreshSettings {
                val client = HttpClient(MockEngine { throw CancellationException("cancelled") })
                val service = AnimatedArtworkService(client)

                try {
                    assertFailsWith<CancellationException> {
                        service.fetchAnimatedCover("Title", "Artist")
                    }
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun singleSongWithoutAlbumPrefersSelfTitledSingleOverAlbum(): Unit =
        runBlocking {
            withFreshSettings {
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(albumTrack, singleTrack),
                        mapOf(ALBUM_ID to ALBUM_MP4, SINGLE_ID to SINGLE_MP4),
                        ampRequests,
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val result = service.fetchAnimatedCover("Sharks", "Imagine Dragons", null)
                    assertEquals(SINGLE_MP4, result?.url)
                    assertTrue(ampRequests.any { it.endsWith("/albums/$SINGLE_ID") })
                    assertTrue(ampRequests.none { it.endsWith("/albums/$ALBUM_ID") })
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun singleSongWithExplicitSingleAlbumPrefersSingle(): Unit =
        runBlocking {
            withFreshSettings {
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(albumTrack, singleTrack),
                        mapOf(ALBUM_ID to ALBUM_MP4, SINGLE_ID to SINGLE_MP4),
                        ampRequests,
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val result = service.fetchAnimatedCover("Sharks", "Imagine Dragons", "Sharks - Single")
                    assertEquals(SINGLE_MP4, result?.url)
                    assertTrue(ampRequests.any { it.endsWith("/albums/$SINGLE_ID") })
                    assertTrue(ampRequests.none { it.endsWith("/albums/$ALBUM_ID") })
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun albumTrackWithMatchingAlbumKeepsAlbumCover(): Unit =
        runBlocking {
            withFreshSettings {
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(albumTrack, singleTrack),
                        mapOf(ALBUM_ID to ALBUM_MP4, SINGLE_ID to SINGLE_MP4),
                        ampRequests,
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val result = service.fetchAnimatedCover("Sharks", "Imagine Dragons", "Mercury - Acts 1 & 2")
                    assertEquals(ALBUM_MP4, result?.url)
                    assertTrue(ampRequests.any { it.endsWith("/albums/$ALBUM_ID") })
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun videoResultsAreSkipped(): Unit =
        runBlocking {
            withFreshSettings {
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(videoTrack, albumTrack, singleTrack),
                        mapOf(ALBUM_ID to ALBUM_MP4, SINGLE_ID to SINGLE_MP4, VIDEO_ID to VIDEO_MP4),
                        ampRequests,
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val result = service.fetchAnimatedCover("Sharks", "Imagine Dragons", null)
                    assertEquals(SINGLE_MP4, result?.url)
                    assertTrue(ampRequests.any { it.endsWith("/albums/$SINGLE_ID") })
                    assertTrue(ampRequests.none { it.endsWith("/albums/$VIDEO_ID") })
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun onlyVideoResultsReturnNull(): Unit =
        runBlocking {
            withFreshSettings {
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(videoTrack),
                        mapOf(VIDEO_ID to VIDEO_MP4),
                        ampRequests,
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val result = service.fetchAnimatedCover("Sharks", "Imagine Dragons", null)
                    assertNull(result)
                    assertTrue(ampRequests.isEmpty())
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun albumlessSongWithOnlyAlbumMatchReturnsNull(): Unit =
        runBlocking {
            withFreshSettings {
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(albumTrack),
                        mapOf(ALBUM_ID to ALBUM_MP4),
                        ampRequests,
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val result = service.fetchAnimatedCover("Sharks", "Imagine Dragons", null)
                    assertNull(result)
                    assertTrue(ampRequests.isEmpty())
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun staleOldVersionCacheEntryIsBypassed(): Unit =
        runBlocking {
            withFreshSettings {
                Settings.shared.animatedCoverCacheJson =
                    """{"imagine dragons|sharks":"https://stale.example.com/stale"}"""
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(albumTrack, singleTrack),
                        mapOf(ALBUM_ID to ALBUM_MP4, SINGLE_ID to SINGLE_MP4),
                        ampRequests,
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val result = service.fetchAnimatedCover("Sharks", "Imagine Dragons", null)
                    assertEquals(SINGLE_MP4, result?.url)
                    assertTrue(ampRequests.any { it.endsWith("/albums/$SINGLE_ID") })
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun untrustedCachedUrlIsDroppedAndNotServed(): Unit =
        runBlocking {
            withFreshSettings {
                val now = Clock.System.now().toEpochMilliseconds() / 1000
                Settings.shared.animatedCoverCacheJson =
                    """{"v6|imagine dragons|T|sharks":{"url":"http://evil.example.com/x.m3u8","cachedAt":$now}}"""
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(albumTrack, singleTrack),
                        mapOf(ALBUM_ID to ALBUM_MP4, SINGLE_ID to SINGLE_MP4),
                        ampRequests,
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val result = service.fetchAnimatedCover("Sharks", "Imagine Dragons", null)
                    assertEquals(SINGLE_MP4, result?.url)
                    assertTrue(ampRequests.any { it.endsWith("/albums/$SINGLE_ID") })
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun freshCacheEntryIsServedWithoutRefetch(): Unit =
        runBlocking {
            withFreshSettings {
                val now = Clock.System.now().toEpochMilliseconds() / 1000
                Settings.shared.animatedCoverCacheJson =
                    """{"v6|imagine dragons|T|sharks":{"url":"$SINGLE_MP4","cachedAt":$now}}"""
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(albumTrack, singleTrack),
                        mapOf(ALBUM_ID to ALBUM_MP4, SINGLE_ID to SINGLE_MP4),
                        ampRequests,
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val result = service.fetchAnimatedCover("Sharks", "Imagine Dragons", null)
                    assertEquals(SINGLE_MP4, result?.url)
                    assertTrue(ampRequests.isEmpty())
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun expiredCacheEntryIsRefetched(): Unit =
        runBlocking {
            withFreshSettings {
                val now = Clock.System.now().toEpochMilliseconds() / 1000
                val stale = now - (32L * 24 * 60 * 60)
                Settings.shared.animatedCoverCacheJson =
                    """{"v6|imagine dragons|T|sharks":{"url":"$SINGLE_MP4","cachedAt":$stale}}"""
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(albumTrack, singleTrack),
                        mapOf(ALBUM_ID to ALBUM_MP4, SINGLE_ID to SINGLE_MP4),
                        ampRequests,
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val result = service.fetchAnimatedCover("Sharks", "Imagine Dragons", null)
                    assertEquals(SINGLE_MP4, result?.url)
                    assertTrue(ampRequests.any { it.endsWith("/albums/$SINGLE_ID") })
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun untrustedUserInfoUrlIsDroppedAndNotServed(): Unit =
        runBlocking {
            withFreshSettings {
                val now = Clock.System.now().toEpochMilliseconds() / 1000
                Settings.shared.animatedCoverCacheJson =
                    """{"v6|imagine dragons|T|sharks":{"url":"https://itunes.apple.com:99999@evil.example.com/x.m3u8","cachedAt":$now}}"""
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(albumTrack, singleTrack),
                        mapOf(ALBUM_ID to ALBUM_MP4, SINGLE_ID to SINGLE_MP4),
                        ampRequests,
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val result = service.fetchAnimatedCover("Sharks", "Imagine Dragons", null)
                    assertEquals(SINGLE_MP4, result?.url)
                    assertTrue(ampRequests.any { it.endsWith("/albums/$SINGLE_ID") })
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun untrustedMasterUrlIsNotFetchedOrResolved(): Unit =
        runBlocking {
            withFreshSettings {
                val requestedHosts = mutableListOf<String>()
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(albumTrack, singleTrack),
                        mapOf(
                            ALBUM_ID to "https://evil.example.com/evil.m3u8",
                            SINGLE_ID to SINGLE_MP4,
                        ),
                        ampRequests,
                        requestedHosts,
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val result =
                        service.fetchAnimatedCover("Sharks", "Imagine Dragons", "Mercury - Acts 1 & 2")
                    assertNull(result)
                    assertTrue(requestedHosts.none { it == "evil.example.com" })
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun portAndSuffixVariantsAreEnforcedOnCacheLoad(): Unit =
        runBlocking {
            withFreshSettings {
                val now = Clock.System.now().toEpochMilliseconds() / 1000
                Settings.shared.animatedCoverCacheJson =
                    """{"v6|imagine dragons|T|sharks":{"url":"https://video-ssl.itunes.apple.com:99999/x.m3u8","cachedAt":$now},"v6|imagine dragons|T|believer":{"url":"https://evil-apple.com/x.m3u8","cachedAt":$now},"v6|imagine dragons|T|radioactive":{"url":"https://video-ssl.itunes.apple.com:443/x.mp4","cachedAt":$now}}"""
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(albumTrack, singleTrack),
                        mapOf(ALBUM_ID to ALBUM_MP4, SINGLE_ID to SINGLE_MP4),
                        ampRequests,
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val sharks = service.fetchAnimatedCover("Sharks", "Imagine Dragons", null)
                    assertEquals(SINGLE_MP4, sharks?.url)
                    assertTrue(ampRequests.any { it.endsWith("/albums/$SINGLE_ID") })

                    val believer = service.fetchAnimatedCover("Believer", "Imagine Dragons", null)
                    assertNull(believer)

                    val radioactive = service.fetchAnimatedCover("Radioactive", "Imagine Dragons", null)
                    assertEquals("https://video-ssl.itunes.apple.com:443/x.mp4", radioactive?.url)
                    assertEquals(
                        listOf("https://amp-api.music.apple.com/v1/catalog/us/albums/$SINGLE_ID"),
                        ampRequests,
                    )
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun albumKeyAndTitleKeyForSameComponentDoNotAlias(): Unit =
        runBlocking {
            withFreshSettings {
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(mercuryAlbumTrack, mercurySingleTrack),
                        mapOf(
                            MERCURY_ALBUM_ID to MERCURY_ALBUM_MP4,
                            MERCURY_SINGLE_ID to MERCURY_SINGLE_MP4,
                        ),
                        ampRequests,
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val albumResult =
                        service.fetchAnimatedCover("Sharks", "Imagine Dragons", "Mercury")
                    assertEquals(MERCURY_ALBUM_MP4, albumResult?.url)
                    assertTrue(ampRequests.any { it.endsWith("/albums/$MERCURY_ALBUM_ID") })

                    val titleResult =
                        service.fetchAnimatedCover("Mercury", "Imagine Dragons", null)
                    assertEquals(MERCURY_SINGLE_MP4, titleResult?.url)
                    assertTrue(ampRequests.any { it.endsWith("/albums/$MERCURY_SINGLE_ID") })
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun pipeInArtistAndAlbumDoesNotAliasCacheKey(): Unit =
        runBlocking {
            withFreshSettings {
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(pipeArtistAlbumTrack, pipeAlbumTrack),
                        mapOf(PIPE_ARTIST_ALBUM_ID to PIPE_ARTIST_ALBUM_MP4, PIPE_ALBUM_ID to PIPE_ALBUM_MP4),
                        ampRequests,
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val first = service.fetchAnimatedCover("T1", "A|B", "X")
                    assertEquals(PIPE_ARTIST_ALBUM_MP4, first?.url)
                    assertTrue(ampRequests.any { it.endsWith("/albums/$PIPE_ARTIST_ALBUM_ID") })

                    val second = service.fetchAnimatedCover("T2", "A", "B|X")
                    assertEquals(PIPE_ALBUM_MP4, second?.url)
                    assertTrue(ampRequests.any { it.endsWith("/albums/$PIPE_ALBUM_ID") })
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun liveVariantTitleDoesNotResolveToAnotherAlbumsAnimatedCover(): Unit =
        runBlocking {
            withFreshSettings {
                val ampRequests = mutableListOf<String>()
                val client = buildClientVariantResponses(ampRequests)
                val service = AnimatedArtworkService(client)

                try {
                    val result =
                        service.fetchAnimatedCover(
                            "Illusion (Live From Mexico)",
                            "Dua Lipa",
                            "Dua Lipa (Live from the Royal Albert Hall)",
                        )
                    assertNull(result)
                    assertTrue(ampRequests.isEmpty())
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun variantTitleResolvesToItsOwnSelfTitledSingleCover(): Unit =
        runBlocking {
            withFreshSettings {
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClientVariantResponses(
                        ampRequests,
                        titleSearchJson = songSearch(mexicoSingleTrack, plainRahTrack, deluxeTrack, baseTrack),
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val result =
                        service.fetchAnimatedCover(
                            "Illusion (Live From Mexico)",
                            "Dua Lipa",
                            "Dua Lipa (Live from the Royal Albert Hall)",
                        )
                    assertEquals(MEXICO_MP4, result?.url)
                    assertTrue(ampRequests.any { it.endsWith("/albums/$MEXICO_ID") })
                    assertTrue(ampRequests.none { it.endsWith("/albums/$RAH_ID") })
                    assertTrue(ampRequests.none { it.endsWith("/albums/$DELUXE_ID") })
                    assertTrue(ampRequests.none { it.endsWith("/albums/$BASE_ID") })
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun variantAndBaseTitleWithSameAlbumDoNotAliasCacheKey(): Unit =
        runBlocking {
            withFreshSettings {
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClientVariantResponses(
                        ampRequests,
                        titleSearchJson = songSearch(mexicoSingleTrack, plainRahTrack, deluxeTrack, baseTrack),
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val variantResult =
                        service.fetchAnimatedCover(
                            "Illusion (Live From Mexico)",
                            "Dua Lipa",
                            "Dua Lipa (Live from the Royal Albert Hall)",
                        )
                    assertEquals(MEXICO_MP4, variantResult?.url)

                    val plainResult =
                        service.fetchAnimatedCover(
                            "Illusion",
                            "Dua Lipa",
                            "Dua Lipa (Live from the Royal Albert Hall)",
                        )
                    assertEquals(RAH_MP4, plainResult?.url)
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun liveAlbumTrackWithPlainTitleDoesNotResolveToBaseAlbumsAnimatedCover(): Unit =
        runBlocking {
            withFreshSettings {
                val ampRequests = mutableListOf<String>()
                val client = buildClientVariantResponses(ampRequests)
                val service = AnimatedArtworkService(client)

                try {
                    val result =
                        service.fetchAnimatedCover(
                            "Illusion",
                            "Dua Lipa",
                            "Dua Lipa (Live from the Royal Albert Hall)",
                        )
                    assertNull(result)
                    assertTrue(ampRequests.any { it.endsWith("/albums/$LIVE_ID") })
                    assertTrue(ampRequests.none { it.endsWith("/albums/$DELUXE_ID") })
                    assertTrue(ampRequests.none { it.endsWith("/albums/$BASE_ID") })
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun variantWithoutOwnReleaseInSearchResultsReturnsNullNotBaseCover(): Unit =
        runBlocking {
            withFreshSettings {
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClientVariantResponses(
                        ampRequests,
                        titleSearchJson = songSearch(mislabeledVariantTrack),
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val result =
                        service.fetchAnimatedCover(
                            "Illusion (Live From Mexico)",
                            "Dua Lipa",
                            "Dua Lipa (Live from the Royal Albert Hall)",
                        )
                    assertNull(result)
                    assertTrue(ampRequests.isEmpty())
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun albumLessVariantDoesNotResolveToMislabeledCollectionCover(): Unit =
        runBlocking {
            withFreshSettings {
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClientVariantResponses(
                        ampRequests,
                        titleSearchJson = songSearch(mislabeledVariantTrack),
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val result =
                        service.fetchAnimatedCover(
                            "Illusion (Live From Mexico)",
                            "Dua Lipa",
                            null,
                        )
                    assertNull(result)
                    assertTrue(ampRequests.isEmpty())
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    private suspend fun <T> withFreshSettings(block: suspend () -> T): T {
        Settings.replaceSharedForTest(Settings(MapSettings()).apply { enableAnimatedCovers = true })
        return try {
            block()
        } finally {
            Settings.replaceSharedForTest(null)
        }
    }

    private fun buildClient(
        songSearchJson: String,
        ampUrlByCollectionId: Map<Long, String>,
        requestedAmpUrls: MutableList<String> = mutableListOf(),
        requestedHosts: MutableList<String>? = null,
    ): HttpClient =
        HttpClient(
            MockEngine { request ->
                requestedHosts?.add(request.url.host)
                val host = request.url.host
                val path = request.url.encodedPath
                when {
                    host == "itunes.apple.com" && path == "/search" && request.url.parameters["entity"] == "song" -> {
                        respond(songSearchJson, HttpStatusCode.OK)
                    }

                    host == "itunes.apple.com" && path == "/search" && request.url.parameters["entity"] == "musicArtist" -> {
                        respond(EMPTY_ITUNES_RESULTS, HttpStatusCode.OK)
                    }

                    host == "itunes.apple.com" && path == "/lookup" -> {
                        respond(EMPTY_ITUNES_RESULTS, HttpStatusCode.OK)
                    }

                    host == "music.apple.com" && path == "/us/browse" -> {
                        respond(BROWSE_HTML, HttpStatusCode.OK)
                    }

                    host == "music.apple.com" && path == "/assets/index.js" -> {
                        respond(JS_BUNDLE, HttpStatusCode.OK)
                    }

                    host == "amp-api.music.apple.com" && path.startsWith("/v1/catalog/us/albums/") -> {
                        val collectionId = path.removePrefix("/v1/catalog/us/albums/").toLong()
                        requestedAmpUrls += "https://amp-api.music.apple.com/v1/catalog/us/albums/$collectionId"
                        val videoUrl = ampUrlByCollectionId[collectionId]
                        if (videoUrl == null) {
                            respond("""{"resources":{"albums":{}}}""", HttpStatusCode.OK)
                        } else {
                            respond(
                                """{"resources":{"albums":{"$collectionId":{"attributes":{"editorialVideo":{"motionSquareVideo1x1":{"video":"$videoUrl"}}}}}}}""",
                                HttpStatusCode.OK,
                            )
                        }
                    }

                    else -> {
                        respond("", HttpStatusCode.NotFound)
                    }
                }
            },
        )

    private fun buildClientVariantResponses(
        requestedAmpUrls: MutableList<String>,
        titleSearchJson: String = songSearch(liveTrack, deluxeTrack, baseTrack),
    ): HttpClient =
        HttpClient(
            MockEngine { request ->
                val host = request.url.host
                val path = request.url.encodedPath
                val term = request.url.parameters["term"] ?: ""
                when {
                    host == "itunes.apple.com" && path == "/search" && request.url.parameters["entity"] == "song" -> {
                        val json =
                            if (term.contains("illusion")) {
                                titleSearchJson
                            } else {
                                songSearch(deluxeTrack, baseTrack)
                            }
                        respond(json, HttpStatusCode.OK)
                    }

                    host == "itunes.apple.com" && path == "/search" && request.url.parameters["entity"] == "musicArtist" -> {
                        respond(EMPTY_ITUNES_RESULTS, HttpStatusCode.OK)
                    }

                    host == "itunes.apple.com" && path == "/lookup" -> {
                        respond(EMPTY_ITUNES_RESULTS, HttpStatusCode.OK)
                    }

                    host == "music.apple.com" && path == "/us/browse" -> {
                        respond(BROWSE_HTML, HttpStatusCode.OK)
                    }

                    host == "music.apple.com" && path == "/assets/index.js" -> {
                        respond(JS_BUNDLE, HttpStatusCode.OK)
                    }

                    host == "amp-api.music.apple.com" && path.startsWith("/v1/catalog/us/albums/") -> {
                        val collectionId = path.removePrefix("/v1/catalog/us/albums/").toLong()
                        requestedAmpUrls += "https://amp-api.music.apple.com/v1/catalog/us/albums/$collectionId"
                        val videoUrl =
                            when (collectionId) {
                                DELUXE_ID -> DELUXE_MP4
                                BASE_ID -> BASE_MP4
                                MEXICO_ID -> MEXICO_MP4
                                RAH_ID -> RAH_MP4
                                else -> null
                            }
                        if (videoUrl == null) {
                            respond("""{"resources":{"albums":{}}}""", HttpStatusCode.OK)
                        } else {
                            respond(
                                """{"resources":{"albums":{"$collectionId":{"attributes":{"editorialVideo":{"motionSquareVideo1x1":{"video":"$videoUrl"}}}}}}}""",
                                HttpStatusCode.OK,
                            )
                        }
                    }

                    else -> {
                        respond("", HttpStatusCode.NotFound)
                    }
                }
            },
        )

    private fun songSearch(vararg results: String): String = """{"resultCount":${results.size},"results":[${results.joinToString(",")}]}"""

    companion object {
        private const val ALBUM_ID = 111L
        private const val SINGLE_ID = 222L
        private const val VIDEO_ID = 333L
        private const val PIPE_ARTIST_ALBUM_ID = 444L
        private const val PIPE_ALBUM_ID = 555L
        private const val LIVE_ID = 666L
        private const val DELUXE_ID = 777L
        private const val BASE_ID = 888L
        private const val MEXICO_ID = 999L
        private const val RAH_ID = 1000L
        private const val MERCURY_ALBUM_ID = 1101L
        private const val MERCURY_SINGLE_ID = 1102L

        private const val ALBUM_MP4 = "https://video-ssl.itunes.apple.com/itunes-assets/mercury.mp4"
        private const val SINGLE_MP4 = "https://video-ssl.itunes.apple.com/itunes-assets/sharks-single.mp4"
        private const val VIDEO_MP4 = "https://video-ssl.itunes.apple.com/itunes-assets/video.mp4"
        private const val PIPE_ARTIST_ALBUM_MP4 =
            "https://video-ssl.itunes.apple.com/itunes-assets/pipe-artist-album.mp4"
        private const val PIPE_ALBUM_MP4 =
            "https://video-ssl.itunes.apple.com/itunes-assets/pipe-album.mp4"
        private const val DELUXE_MP4 = "https://video-ssl.itunes.apple.com/itunes-assets/dua-lipa-deluxe.mp4"
        private const val BASE_MP4 = "https://video-ssl.itunes.apple.com/itunes-assets/dua-lipa.mp4"
        private const val MEXICO_MP4 =
            "https://video-ssl.itunes.apple.com/itunes-assets/illusion-live-from-mexico-single.mp4"
        private const val RAH_MP4 = "https://video-ssl.itunes.apple.com/itunes-assets/dua-lipa-rah.mp4"
        private const val MERCURY_ALBUM_MP4 =
            "https://video-ssl.itunes.apple.com/itunes-assets/mercury-album.mp4"
        private const val MERCURY_SINGLE_MP4 =
            "https://video-ssl.itunes.apple.com/itunes-assets/mercury-single.mp4"

        private const val EMPTY_ITUNES_RESULTS = """{"resultCount":0,"results":[]}"""
        private const val BROWSE_HTML =
            """<html><head><script src="/assets/index.js"></script></head><body></body></html>"""
        private const val JS_BUNDLE =
            """window.token="eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJleHAiOjk5OTk5OTk5OTl9.XYZ";""" // gitleaks:allow

        private val albumTrack =
            """{"trackName":"Sharks","artistName":"Imagine Dragons","collectionId":$ALBUM_ID,"collectionName":"Mercury - Acts 1 & 2","kind":"song","trackId":1}"""
        private val singleTrack =
            """{"trackName":"Sharks","artistName":"Imagine Dragons","collectionId":$SINGLE_ID,"collectionName":"Sharks - Single","kind":"song","trackId":2}"""
        private val videoTrack =
            """{"trackName":"Sharks","artistName":"Imagine Dragons","collectionId":$VIDEO_ID,"collectionName":"Sharks - Single","kind":"music-video","trackId":3}"""
        private val pipeArtistAlbumTrack =
            """{"trackName":"T1","artistName":"A|B","collectionId":$PIPE_ARTIST_ALBUM_ID,"collectionName":"X","kind":"song","trackId":40}"""
        private val pipeAlbumTrack =
            """{"trackName":"T2","artistName":"A","collectionId":$PIPE_ALBUM_ID,"collectionName":"B|X","kind":"song","trackId":41}"""
        private val liveTrack =
            """{"trackName":"Illusion (Live From Mexico)","artistName":"Dua Lipa","collectionId":$LIVE_ID,"collectionName":"Dua Lipa (Live from the Royal Albert Hall)","kind":"song","trackId":70}"""
        private val deluxeTrack =
            """{"trackName":"Illusion","artistName":"Dua Lipa","collectionId":$DELUXE_ID,"collectionName":"Dua Lipa (Deluxe)","kind":"song","trackId":71}"""
        private val baseTrack =
            """{"trackName":"Illusion","artistName":"Dua Lipa","collectionId":$BASE_ID,"collectionName":"Dua Lipa","kind":"song","trackId":72}"""
        private val mislabeledVariantTrack =
            """{"trackName":"Illusion (Live From Mexico)","artistName":"Dua Lipa","collectionId":$DELUXE_ID,"collectionName":"Dua Lipa (Deluxe)","kind":"song","trackId":73}"""
        private val mexicoSingleTrack =
            """{"trackName":"Illusion (Live From Mexico)","artistName":"Dua Lipa","collectionId":$MEXICO_ID,"collectionName":"Illusion (Live From Mexico) - Single","kind":"song","trackId":74}"""
        private val plainRahTrack =
            """{"trackName":"Illusion","artistName":"Dua Lipa","collectionId":$RAH_ID,"collectionName":"Dua Lipa (Live from the Royal Albert Hall)","kind":"song","trackId":75}"""
        private val mercuryAlbumTrack =
            """{"trackName":"Sharks","artistName":"Imagine Dragons","collectionId":$MERCURY_ALBUM_ID,"collectionName":"Mercury","kind":"song","trackId":80}"""
        private val mercurySingleTrack =
            """{"trackName":"Mercury","artistName":"Imagine Dragons","collectionId":$MERCURY_SINGLE_ID,"collectionName":"Mercury - Single","kind":"song","trackId":81}"""
    }
}
