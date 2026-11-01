package com.metrolist.shared.api.artwork

import com.metrolist.shared.settings.AnimatedCoverResolution
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackNetworkState
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

class AnimatedArtworkServiceTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun bothFetchesWaitForBackgroundCacheLoad() =
        runBlocking {
            withFreshSettings {
                val client = HttpClient(MockEngine { error("Cached artwork should not require a request") })
                val dispatcher = StandardTestDispatcher()
                val service = AnimatedArtworkService(client, dispatcher)
                seedArtworkCaches()

                try {
                    val cover = async(start = CoroutineStart.UNDISPATCHED) { service.fetchAnimatedCover("Sharks", "Imagine Dragons") }
                    val artist = async(start = CoroutineStart.UNDISPATCHED) { service.fetchArtistArtwork("Cached Artist") }
                    assertFalse(cover.isCompleted)
                    assertFalse(artist.isCompleted)

                    dispatcher.scheduler.runCurrent()

                    assertEquals(SINGLE_MP4, cover.await()?.url)
                    val artwork = artist.await() as ArtistArtworkFetchResult.Found
                    assertEquals(CACHED_ARTIST_IMAGE_URL, artwork.artwork.imageUrl)
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun mobileDataBlocksCachedAnimationsButKeepsStaticArtistImages() =
        runBlocking {
            withFreshSettings {
                val originalNetwork = PlaybackNetworkStateStore.current
                val client = HttpClient(MockEngine { error("Cached artwork should not require a request") })
                val dispatcher = StandardTestDispatcher()
                seedArtworkCaches()
                Settings.shared.enableAppleMusicArtistVideos = true
                Settings.shared.disableAnimatedArtworkOnMobileData = true
                val now = Clock.System.now().toEpochMilliseconds() / 1000
                val cachedVideo = "https://video-ssl.itunes.apple.com/cached-artist.mp4"
                Settings.shared.appleMusicArtistCacheJson =
                    """{
                        "us||cached artist|true|false|MEDIUM_720":{"imageUrl":"$CACHED_ARTIST_IMAGE_URL","cachedAt":$now},
                        "us||cached artist|true|true|MEDIUM_720":{"imageUrl":"$CACHED_ARTIST_IMAGE_URL","videoUrl":"$cachedVideo","cachedAt":$now}
                    }"""
                val service = AnimatedArtworkService(client, dispatcher)
                try {
                    dispatcher.scheduler.runCurrent()
                    PlaybackNetworkStateStore.publish(PlaybackNetworkState("mobile", isCellular = true))
                    assertNull(service.fetchAnimatedCover("Sharks", "Imagine Dragons"))
                    val staticArtist = service.fetchArtistArtwork("Cached Artist") as ArtistArtworkFetchResult.Found
                    assertEquals(CACHED_ARTIST_IMAGE_URL, staticArtist.artwork.imageUrl)
                    assertNull(staticArtist.artwork.videoUrl)
                    Settings.shared.enableAppleMusicArtistImages = false
                    assertEquals(ArtistArtworkFetchResult.Unavailable, service.fetchArtistArtwork("Cached Artist"))
                    Settings.shared.enableAppleMusicArtistImages = true

                    PlaybackNetworkStateStore.publish(PlaybackNetworkState("wifi"))
                    assertEquals(SINGLE_MP4, service.fetchAnimatedCover("Sharks", "Imagine Dragons")?.url)
                    val animatedArtist = service.fetchArtistArtwork("Cached Artist") as ArtistArtworkFetchResult.Found
                    assertEquals(cachedVideo, animatedArtist.artwork.videoUrl)
                } finally {
                    service.dispose()
                    client.close()
                    PlaybackNetworkStateStore.publish(originalNetwork)
                }
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun clearWaitsForBackgroundCacheLoadAndClearsBothCaches() =
        runBlocking {
            withFreshSettings {
                val client = buildClient(songSearch(singleTrack), mapOf(SINGLE_ID to ALBUM_MP4))
                val dispatcher = StandardTestDispatcher()
                val service = AnimatedArtworkService(client, dispatcher)
                seedArtworkCaches()

                try {
                    val clear = async(start = CoroutineStart.UNDISPATCHED) { service.clearCache() }
                    assertFalse(clear.isCompleted)

                    dispatcher.scheduler.runCurrent()
                    clear.await()

                    assertEquals("{}", Settings.shared.animatedCoverCacheJson)
                    assertEquals("{}", Settings.shared.appleMusicArtistCacheJson)
                    assertEquals(ALBUM_MP4, service.fetchAnimatedCover("Sharks", "Imagine Dragons")?.url)
                    assertEquals(ArtistArtworkFetchResult.Missing, service.fetchArtistArtwork("Cached Artist"))
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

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
                    Settings.shared.enableAppleMusicArtistImages = true
                    Settings.shared.lastResolvedContentCountry = "GB"
                    assertFailsWith<CancellationException> {
                        service.fetchArtistArtwork("Artist")
                    }
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun songArtworkUsesTheConfiguredAppleVideoResolution() =
        runBlocking {
            withFreshSettings {
                val masterUrl = "https://video-ssl.itunes.apple.com/itunes-assets/sharks/master.m3u8"
                val unsupportedMasterUrl = "https://video-ssl.itunes.apple.com/itunes-assets/unsupported/master.m3u8"
                val client =
                    buildClient(
                        songSearch(
                            singleTrack,
                            """{"trackName":"Other","artistName":"Imagine Dragons","collectionId":223,"collectionName":"Other - Single","kind":"song","trackId":4}""",
                        ),
                        mapOf(SINGLE_ID to masterUrl, 223L to unsupportedMasterUrl),
                        playlistResponses =
                            mapOf(
                                masterUrl to
                                    """#EXTM3U
#EXT-X-STREAM-INF:BANDWIDTH=500000,RESOLUTION=640x360
360.m3u8
#EXT-X-STREAM-INF:BANDWIDTH=1000000,RESOLUTION=1280x720
720.m3u8
#EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1920x1080
1080.m3u8
""",
                                unsupportedMasterUrl to
                                    """#EXTM3U
#EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1920x1080
https://untrusted.example/video.m3u8
""",
                            ),
                    )
                val service = AnimatedArtworkService(client)

                try {
                    Settings.shared.animatedCoverResolution = AnimatedCoverResolution.LOW_360
                    assertEquals(
                        "https://video-ssl.itunes.apple.com/itunes-assets/sharks/360.m3u8",
                        service.fetchAnimatedCover("Sharks", "Imagine Dragons")?.url,
                    )

                    Settings.shared.animatedCoverResolution = AnimatedCoverResolution.HIGH_1080
                    assertEquals(
                        "https://video-ssl.itunes.apple.com/itunes-assets/sharks/1080.m3u8",
                        service.fetchAnimatedCover("Sharks", "Imagine Dragons")?.url,
                    )

                    Settings.shared.animatedCoverResolution = AnimatedCoverResolution.ORIGINAL
                    assertEquals(
                        "https://video-ssl.itunes.apple.com/itunes-assets/sharks/1080.m3u8",
                        service.fetchAnimatedCover("Sharks", "Imagine Dragons")?.url,
                    )
                    assertNull(service.fetchAnimatedCover("Other", "Imagine Dragons"))
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun largeAppleBrowsePageStillResolvesAnimatedCover(): Unit =
        runBlocking {
            withFreshSettings {
                val client =
                    buildClient(
                        songSearch(singleTrack),
                        mapOf(SINGLE_ID to SINGLE_MP4),
                        browseHtml = BROWSE_HTML + " ".repeat(2 * 1024 * 1024 + 1),
                    )
                val service = AnimatedArtworkService(client)
                try {
                    assertEquals(SINGLE_MP4, service.fetchAnimatedCover("Sharks", "Imagine Dragons")?.url)
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun soleTrustedVideoVariantPlaysAboveSelectedCap(): Unit =
        runBlocking {
            withFreshSettings {
                Settings.shared.animatedCoverResolution = AnimatedCoverResolution.LOW_360
                val master = "https://video-ssl.itunes.apple.com/itunes-assets/sharks/master.m3u8"
                val client =
                    buildClient(
                        songSearch(singleTrack),
                        mapOf(SINGLE_ID to master),
                        playlistResponses = mapOf(master to "#EXTM3U\n#EXT-X-STREAM-INF:BANDWIDTH=1000000,RESOLUTION=1280x720\n720.m3u8"),
                    )
                val service = AnimatedArtworkService(client)
                try {
                    assertEquals(
                        "https://video-ssl.itunes.apple.com/itunes-assets/sharks/720.m3u8",
                        service.fetchAnimatedCover("Sharks", "Imagine Dragons")?.url,
                    )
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
                val searchRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(albumTrack, singleTrack),
                        mapOf(ALBUM_ID to ALBUM_MP4, SINGLE_ID to SINGLE_MP4),
                        ampRequests,
                        searchRequests = searchRequests,
                    )
                val service = AnimatedArtworkService(client)

                try {
                    val result = service.fetchAnimatedCover("Sharks", "Imagine Dragons", "Mercury - Acts 1 & 2")
                    assertEquals(ALBUM_MP4, result?.url)
                    assertEquals(1, searchRequests.size)
                    assertTrue(ampRequests.any { it.endsWith("/albums/$ALBUM_ID") })
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun equivalentAlbumCandidatesAreTriedWhenFirstReleaseHasNoMotion(): Unit =
        runBlocking {
            withFreshSettings {
                val first =
                    """{"trackName":"Sharks","artistName":"Imagine Dragons","collectionId":1200,"collectionName":"Mercury - Acts 1 & 2","kind":"song","trackId":1200}"""
                val second =
                    """{"trackName":"Sharks","artistName":"Imagine Dragons","collectionId":1201,"collectionName":"Mercury - Acts 1 & 2","kind":"song","trackId":1201}"""
                val ampRequests = mutableListOf<String>()
                val client = buildClient(songSearch(first, second), mapOf(1201L to SINGLE_MP4), ampRequests)
                val service = AnimatedArtworkService(client)

                try {
                    val result = service.fetchAnimatedCover("Sharks", "Imagine Dragons", "Mercury - Acts 1 & 2")
                    assertEquals(SINGLE_MP4, result?.url)
                    assertEquals(
                        listOf(
                            "https://amp-api.music.apple.com/v1/catalog/us/albums/1200",
                            "https://amp-api.music.apple.com/v1/catalog/us/albums/1201",
                        ),
                        ampRequests,
                    )
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun albumlessExplicitArtworkDoesNotReuseCleanTrack(): Unit =
        runBlocking {
            withFreshSettings {
                val clean =
                    """{"trackName":"Sharks","artistName":"Imagine Dragons","collectionId":1210,"collectionName":"Sharks - Single","collectionExplicitness":"notExplicit","trackExplicitness":"notExplicit","kind":"song","trackId":1210}"""
                val explicit =
                    """{"trackName":"Sharks","artistName":"Imagine Dragons","collectionId":1211,"collectionName":"Sharks - Single","collectionExplicitness":"explicit","trackExplicitness":"explicit","kind":"song","trackId":1211}"""
                val ampRequests = mutableListOf<String>()
                val client = buildClient(songSearch(clean, explicit), mapOf(1211L to SINGLE_MP4), ampRequests)
                val service = AnimatedArtworkService(client)

                try {
                    assertNull(service.fetchAnimatedCover("Sharks", "Imagine Dragons", explicit = false))
                    val result = service.fetchAnimatedCover("Sharks", "Imagine Dragons", explicit = true)
                    assertEquals(SINGLE_MP4, result?.url)
                    assertEquals(
                        listOf(
                            "https://amp-api.music.apple.com/v1/catalog/us/albums/1210",
                            "https://amp-api.music.apple.com/v1/catalog/us/albums/1211",
                        ),
                        ampRequests,
                    )
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun unknownExplicitnessDoesNotConstrainAnimatedArtworkEdition(): Unit =
        runBlocking {
            withFreshSettings {
                val explicit =
                    """{"trackName":"Sharks","artistName":"Imagine Dragons","collectionId":1211,"collectionName":"Mercury","collectionExplicitness":"explicit","trackExplicitness":"explicit","kind":"song","trackId":1211}"""
                val ampRequests = mutableListOf<String>()
                val client = buildClient(songSearch(explicit), mapOf(1211L to SINGLE_MP4), ampRequests)
                val service = AnimatedArtworkService(client)

                try {
                    assertEquals(
                        SINGLE_MP4,
                        service.fetchAnimatedCover("Sharks", "Imagine Dragons", "Mercury", explicit = null)?.url,
                    )
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun albumExplicitnessUsesCollectionEditionAndAcceptsCleaned(): Unit =
        runBlocking {
            withFreshSettings {
                val clean =
                    """{"trackName":"Sharks","artistName":"Imagine Dragons","collectionId":1220,"collectionName":"Mercury (Clean)","collectionExplicitness":"cleaned","trackExplicitness":"explicit","kind":"song","trackId":1220}"""
                val explicit =
                    """{"trackName":"Sharks","artistName":"Imagine Dragons","collectionId":1221,"collectionName":"Mercury (Explicit)","collectionExplicitness":"explicit","trackExplicitness":"notExplicit","kind":"song","trackId":1221}"""
                val ampRequests = mutableListOf<String>()
                val client = buildClient(songSearch(clean, explicit), mapOf(1220L to ALBUM_MP4, 1221L to SINGLE_MP4), ampRequests)
                val service = AnimatedArtworkService(client)

                try {
                    assertEquals(
                        ALBUM_MP4,
                        service.fetchAnimatedCover("Sharks", "Imagine Dragons", "Mercury (Clean)", explicit = false)?.url,
                    )
                    assertEquals(
                        SINGLE_MP4,
                        service.fetchAnimatedCover("Sharks", "Imagine Dragons", "Mercury (Explicit)", explicit = true)?.url,
                    )
                    assertEquals(2, ampRequests.size)
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun equivalentAlbumCandidateRequestsAreBounded(): Unit =
        runBlocking {
            withFreshSettings {
                val candidates =
                    (1L..20L).map { id ->
                        """{"trackName":"Sharks","artistName":"Imagine Dragons","collectionId":$id,"collectionName":"Mercury","kind":"song","trackId":$id}"""
                    }
                val ampRequests = mutableListOf<String>()
                val client = buildClient(songSearch(*candidates.toTypedArray()), emptyMap(), ampRequests)
                val service = AnimatedArtworkService(client)

                try {
                    assertNull(service.fetchAnimatedCover("Sharks", "Imagine Dragons", "Mercury"))
                    assertEquals(8, ampRequests.size)
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun shortAlbumNameDoesNotPartiallyMatchAnotherRelease(): Unit =
        runBlocking {
            withFreshSettings {
                val ampRequests = mutableListOf<String>()
                val shortAlbumTrack =
                    """{"trackName":"Xperiment","artistName":"Ken Carson","collectionId":1234,"collectionName":"X","kind":"song","trackId":99}"""
                val client = buildClient(songSearch(shortAlbumTrack), mapOf(1234L to ALBUM_MP4), ampRequests)
                val service = AnimatedArtworkService(client)

                try {
                    assertNull(service.fetchAnimatedCover("Xperiment", "Ken Carson", "Xperiment"))
                    assertTrue(ampRequests.isEmpty())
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
                    """{"v8|imagine dragons|T|sharks|RMEDIUM_720|CUS":{"url":"http://evil.example.com/x.m3u8","cachedAt":$now}}"""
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
                    """{"v8|imagine dragons|T|sharks|RMEDIUM_720|CUS":{"url":"$SINGLE_MP4","cachedAt":$now}}"""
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
    fun cachedArtworkDoesNotCrossStorefronts(): Unit =
        runBlocking {
            withFreshSettings {
                val now = Clock.System.now().toEpochMilliseconds() / 1000
                Settings.shared.animatedCoverCacheJson =
                    """{"v8|imagine dragons|T|sharks|RMEDIUM_720|CUS":{"url":"$SINGLE_MP4","cachedAt":$now}}"""
                val client = buildClient(songSearch(singleTrack), mapOf(SINGLE_ID to SINGLE_MP4))
                val service = AnimatedArtworkService(client)
                try {
                    assertEquals(SINGLE_MP4, service.fetchAnimatedCover("Sharks", "Imagine Dragons")?.url)
                    Settings.shared.lastResolvedContentCountry = "GB"
                    assertNull(service.fetchAnimatedCover("Sharks", "Imagine Dragons"))
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun cachedMissExpiresBeforeArtworkHit(): Unit =
        runBlocking {
            withFreshSettings {
                val stale = Clock.System.now().toEpochMilliseconds() / 1000 - 120
                Settings.shared.animatedCoverCacheJson =
                    """{"v8|imagine dragons|T|sharks|RMEDIUM_720|CUS":{"url":null,"cachedAt":$stale}}"""
                val ampRequests = mutableListOf<String>()
                val client = buildClient(songSearch(singleTrack), mapOf(SINGLE_ID to SINGLE_MP4), ampRequests)
                val service = AnimatedArtworkService(client)
                try {
                    assertEquals(SINGLE_MP4, service.fetchAnimatedCover("Sharks", "Imagine Dragons")?.url)
                    assertTrue(ampRequests.isNotEmpty())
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
                    """{"v8|imagine dragons|T|sharks|RMEDIUM_720|CUS":{"url":"$SINGLE_MP4","cachedAt":$stale}}"""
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
                    """{"v8|imagine dragons|T|sharks|RMEDIUM_720|CUS":{"url":"https://itunes.apple.com:99999@evil.example.com/x.m3u8","cachedAt":$now}}"""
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
                    """{"v8|imagine dragons|T|sharks|RMEDIUM_720|CUS":{"url":"https://video-ssl.itunes.apple.com:99999/x.m3u8","cachedAt":$now},"v8|imagine dragons|T|believer|RMEDIUM_720|CUS":{"url":"https://evil-apple.com/x.m3u8","cachedAt":$now},"v8|imagine dragons|T|radioactive|RMEDIUM_720|CUS":{"url":"https://video-ssl.itunes.apple.com:443/x.mp4","cachedAt":$now}}"""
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
    fun plainTitleDoesNotResolveToSelfTitledSingleWhenAlbumDiffers(): Unit =
        runBlocking {
            withFreshSettings {
                val ampRequests = mutableListOf<String>()
                val client = buildClient(songSearch(mercurySingleTrack), mapOf(MERCURY_SINGLE_ID to MERCURY_SINGLE_MP4), ampRequests)
                val service = AnimatedArtworkService(client)

                try {
                    assertNull(service.fetchAnimatedCover("Mercury", "Imagine Dragons", "Mercury - Acts 1 & 2"))
                    assertTrue(ampRequests.isEmpty())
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

    @Test
    fun artistArtworkSettingsControlImagesVideosAndVideoQuality(): Unit =
        runBlocking {
            withFreshSettings {
                Settings.shared.enableAppleMusicArtistImages = true
                Settings.shared.enableAppleMusicArtistVideos = false
                Settings.shared.appleMusicArtistVideoResolution = AnimatedCoverResolution.MEDIUM_720
                Settings.shared.lastResolvedContentCountry = "GB"
                Settings.shared.lastResolvedContentLanguage = "en"
                var artistLookupRequests = 0
                var artistAssetRequests = 0
                var failNextArtistLookup = true
                var failNextArtistAssetRequest = false
                val client =
                    HttpClient(
                        MockEngine { request ->
                            when {
                                request.url.host == "itunes.apple.com" -> {
                                    artistLookupRequests++
                                    if (failNextArtistLookup) {
                                        failNextArtistLookup = false
                                        respond("", HttpStatusCode.ServiceUnavailable)
                                    } else {
                                        respond(
                                            """{"resultCount":1,"results":[{"artistName":"Billie Eilish","artistId":1065981054}]}""",
                                            HttpStatusCode.OK,
                                        )
                                    }
                                }

                                request.url.encodedPath == "/gb/browse" -> {
                                    respond(BROWSE_HTML, HttpStatusCode.OK)
                                }

                                request.url.encodedPath == "/assets/index.js" -> {
                                    respond(JS_BUNDLE, HttpStatusCode.OK)
                                }

                                request.url.encodedPath == "/v1/catalog/gb/artists/1065981054" -> {
                                    artistAssetRequests++
                                    if (request.headers["Authorization"] != "Bearer $VALID_AMP_TOKEN") {
                                        respond("", HttpStatusCode.Unauthorized)
                                    } else if (failNextArtistAssetRequest) {
                                        failNextArtistAssetRequest = false
                                        respond("", HttpStatusCode.ServiceUnavailable)
                                    } else {
                                        respond(
                                            """{"resources":{"artists":{"1065981054":{"attributes":{"artwork":{"width":2923,"height":2923,"url":"https://is1-ssl.mzstatic.com/image/thumb/profile/{w}x{h}{c}.{f}"},"editorialVideo":{"motionArtistWide16x9":{"previewFrame":{"width":3840,"height":2160,"url":"https://is1-ssl.mzstatic.com/image/thumb/preview/{w}x{h}{c}.{f}"},"video":"$ARTIST_VIDEO"}}}}}}}""",
                                            HttpStatusCode.OK,
                                        )
                                    }
                                }

                                request.url.toString() == ARTIST_VIDEO -> {
                                    respond(
                                        """#EXTM3U
#EXT-X-STREAM-INF:BANDWIDTH=500000,RESOLUTION=640x360
$ARTIST_VIDEO_360
#EXT-X-STREAM-INF:BANDWIDTH=1000000,RESOLUTION=1280x720
$ARTIST_VIDEO_LOW
#EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1280x720
profile-high.m3u8?token=1
#EXT-X-STREAM-INF:BANDWIDTH=5000000,RESOLUTION=1920x1080
$ARTIST_VIDEO_1080
""",
                                        HttpStatusCode.OK,
                                    )
                                }

                                else -> {
                                    respond("", HttpStatusCode.NotFound)
                                }
                            }
                        },
                    )
                val service = AnimatedArtworkService(client)

                try {
                    assertEquals(ArtistArtworkFetchResult.Unavailable, service.fetchArtistArtwork("Billie Eilish"))
                    val imageOnly = (service.fetchArtistArtwork("Billie Eilish") as ArtistArtworkFetchResult.Found).artwork
                    assertEquals("https://is1-ssl.mzstatic.com/image/thumb/profile/2923x2923bb.webp", imageOnly.imageUrl)
                    assertNull(imageOnly.videoUrl)

                    Settings.shared.enableAppleMusicArtistVideos = true
                    val combined = (service.fetchArtistArtwork("Billie Eilish") as ArtistArtworkFetchResult.Found).artwork
                    assertEquals("https://is1-ssl.mzstatic.com/image/thumb/profile/2923x2923bb.webp", combined.imageUrl)
                    assertEquals(ARTIST_VIDEO_HIGH_QUERY, combined.videoUrl)

                    Settings.shared.enableAppleMusicArtistImages = false
                    Settings.shared.enableAppleMusicArtistVideos = true
                    Settings.shared.appleMusicArtistVideoResolution = AnimatedCoverResolution.HIGH_1080
                    failNextArtistAssetRequest = true
                    assertEquals(ArtistArtworkFetchResult.Unavailable, service.fetchArtistArtwork("Billie Eilish"))

                    val videoOnly = (service.fetchArtistArtwork("Billie Eilish") as ArtistArtworkFetchResult.Found).artwork
                    assertNull(videoOnly.imageUrl)
                    assertEquals(ARTIST_VIDEO_1080, videoOnly.videoUrl)
                    assertEquals(4, artistAssetRequests)

                    service.fetchArtistArtwork("Billie Eilish")
                    assertEquals(4, artistAssetRequests)
                    delay(600.milliseconds)
                    val restoredService = AnimatedArtworkService(client)
                    try {
                        val restored = restoredService.fetchArtistArtwork("Billie Eilish") as ArtistArtworkFetchResult.Found
                        assertEquals(ARTIST_VIDEO_1080, restored.artwork.videoUrl)
                        assertEquals(4, artistAssetRequests)
                    } finally {
                        restoredService.dispose()
                    }

                    assertEquals(ArtistArtworkFetchResult.Missing, service.fetchArtistArtwork("Nobody"))
                    val lookupRequestsAfterMiss = artistLookupRequests
                    assertEquals(ArtistArtworkFetchResult.Missing, service.fetchArtistArtwork("Nobody"))
                    assertEquals(lookupRequestsAfterMiss, artistLookupRequests)
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun rejectsAmbiguousArtistNameMatches(): Unit =
        runBlocking {
            withFreshSettings {
                Settings.shared.enableAppleMusicArtistImages = true
                Settings.shared.lastResolvedContentCountry = "GB"
                Settings.shared.lastResolvedContentLanguage = "en"
                var lookupRequests = 0
                val client =
                    HttpClient(
                        MockEngine { request ->
                            lookupRequests++
                            respond(
                                """{"resultCount":2,"results":[{"artistName":"Shared Name","artistId":101},{"artistName":" shared   name ","artistId":202}]}""",
                                HttpStatusCode.OK,
                            )
                        },
                    )
                val service = AnimatedArtworkService(client)
                try {
                    assertEquals(ArtistArtworkFetchResult.Missing, service.fetchArtistArtwork("Shared Name"))
                    assertEquals(ArtistArtworkFetchResult.Missing, service.fetchArtistArtwork("Shared Name"))
                    assertEquals(1, lookupRequests)
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun rejectsExpiredAndNonAppleMusicDevTokens(): Unit =
        runBlocking {
            withFreshSettings {
                Settings.shared.enableAppleMusicArtistImages = true
                Settings.shared.lastResolvedContentCountry = "GB"
                Settings.shared.lastResolvedContentLanguage = "en"
                var artistAssetRequests = 0
                val client =
                    HttpClient(
                        MockEngine { request ->
                            when {
                                request.url.host == "itunes.apple.com" -> {
                                    respond(
                                        """{"resultCount":1,"results":[{"artistName":"Billie Eilish","artistId":1065981054}]}""",
                                        HttpStatusCode.OK,
                                    )
                                }

                                request.url.encodedPath == "/gb/browse" -> {
                                    respond(BROWSE_HTML, HttpStatusCode.OK)
                                }

                                request.url.encodedPath == "/assets/index.js" -> {
                                    respond(INVALID_JS_BUNDLE, HttpStatusCode.OK)
                                }

                                request.url.encodedPath == "/v1/catalog/gb/artists/1065981054" -> {
                                    artistAssetRequests++
                                    respond("{}", HttpStatusCode.OK)
                                }

                                else -> {
                                    respond("", HttpStatusCode.NotFound)
                                }
                            }
                        },
                    )
                val service = AnimatedArtworkService(client)
                try {
                    assertEquals(ArtistArtworkFetchResult.Unavailable, service.fetchArtistArtwork("Billie Eilish"))
                    assertEquals(0, artistAssetRequests)
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun artistCacheRespectsTtlsTrustAndClearing(): Unit =
        runBlocking {
            withFreshSettings {
                Settings.shared.enableAppleMusicArtistImages = true
                Settings.shared.lastResolvedContentCountry = "GB"
                Settings.shared.lastResolvedContentLanguage = "en"
                val eightDaysAgo = Clock.System.now().toEpochMilliseconds() / 1000 - 8L * 24 * 60 * 60
                Settings.shared.appleMusicArtistCacheJson =
                    """
                    {
                        "gb|en|cached artist|true|false|MEDIUM_720":{"imageUrl":"https://is1-ssl.mzstatic.com/image/thumb/cached.webp","cachedAt":$eightDaysAgo,"isMissing":false,"shortLived":false},
                        "gb|en|missing artist|true|false|MEDIUM_720":{"cachedAt":$eightDaysAgo,"isMissing":true,"shortLived":true},
                        "gb|en|untrusted artist|true|false|MEDIUM_720":{"imageUrl":"https://example.com/evil.webp","cachedAt":${eightDaysAgo + 8L * 24 * 60 * 60},"isMissing":false,"shortLived":false}
                    }
                    """.trimIndent()
                var requests = 0
                val client =
                    HttpClient(
                        MockEngine {
                            requests++
                            respond("""{"resultCount":0,"results":[]}""", HttpStatusCode.OK)
                        },
                    )
                val service = AnimatedArtworkService(client)
                try {
                    val cached = service.fetchArtistArtwork("Cached Artist") as ArtistArtworkFetchResult.Found
                    assertEquals("https://is1-ssl.mzstatic.com/image/thumb/cached.webp", cached.artwork.imageUrl)
                    assertEquals(0, requests)

                    assertEquals(ArtistArtworkFetchResult.Missing, service.fetchArtistArtwork("Missing Artist"))
                    assertEquals(1, requests)
                    assertEquals(ArtistArtworkFetchResult.Missing, service.fetchArtistArtwork("Untrusted Artist"))
                    assertEquals(2, requests)

                    service.clearCache()
                    assertEquals("{}", Settings.shared.appleMusicArtistCacheJson)
                    assertEquals(ArtistArtworkFetchResult.Missing, service.fetchArtistArtwork("Cached Artist"))
                    assertEquals(3, requests)
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun trackBadgeDoesNotChooseAnAnimatedAlbumEdition(): Unit =
        runBlocking {
            withFreshSettings {
                val clean =
                    """{"trackName":"Sharks","artistName":"Imagine Dragons","collectionId":1300,"collectionName":"Mercury","collectionExplicitness":"cleaned","kind":"song","trackId":1300}"""
                val ampRequests = mutableListOf<String>()
                val client = buildClient(songSearch(clean), mapOf(1300L to ALBUM_MP4), ampRequests)
                val service = AnimatedArtworkService(client)
                try {
                    assertEquals(
                        ALBUM_MP4,
                        service.fetchAnimatedCover("Sharks", "Imagine Dragons", "Mercury", explicit = true)?.url,
                    )
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun distinctAlbumReleasesDoNotBorrowAnimatedArtwork(): Unit =
        runBlocking {
            withFreshSettings {
                val results =
                    songSearch(
                        """{"trackName":"Cartunez Song","artistName":"Artist","collectionId":1420,"collectionName":"xperiment","kind":"song","trackId":1420}""",
                        """{"trackName":"Space Song","artistName":"Artist","collectionId":1421,"collectionName":"UY SCUTI (Supernova Edition)","kind":"song","trackId":1421}""",
                        """{"trackName":"Sick Song","artistName":"Artist","collectionId":1422,"collectionName":"Love Sick (Deluxe)","kind":"song","trackId":1422}""",
                    )
                val ampRequests = mutableListOf<String>()
                val client = buildClient(results, emptyMap(), ampRequests)
                val service = AnimatedArtworkService(client)

                try {
                    assertNull(service.fetchAnimatedCover("Cartunez Song", "Artist", "xperiment - cartunez"))
                    assertNull(service.fetchAnimatedCover("Space Song", "Artist", "UY SCUTI"))
                    assertNull(service.fetchAnimatedCover("Sick Song", "Artist", "Love Sick"))
                    assertTrue(ampRequests.isEmpty())
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    @Test
    fun brokenCandidateDoesNotBlockTheNextAnimatedEdition(): Unit =
        runBlocking {
            withFreshSettings {
                val first =
                    """{"trackName":"Sharks","artistName":"Imagine Dragons","collectionId":1400,"collectionName":"Mercury","kind":"song","trackId":1400}"""
                val second =
                    """{"trackName":"Sharks","artistName":"Imagine Dragons","collectionId":1401,"collectionName":"Mercury","kind":"song","trackId":1401}"""
                val ampRequests = mutableListOf<String>()
                val client =
                    buildClient(
                        songSearch(first, second),
                        mapOf(
                            1400L to "https://video-ssl.itunes.apple.com/itunes-assets/broken.m3u8",
                            1401L to ALBUM_MP4,
                        ),
                        ampRequests,
                    )
                val service = AnimatedArtworkService(client)
                try {
                    assertEquals(
                        ALBUM_MP4,
                        service.fetchAnimatedCover("Sharks", "Imagine Dragons", "Mercury")?.url,
                    )
                    assertEquals(2, ampRequests.size)
                } finally {
                    service.dispose()
                    client.close()
                }
            }
        }

    private fun seedArtworkCaches() {
        val now = Clock.System.now().toEpochMilliseconds() / 1000
        Settings.shared.enableAppleMusicArtistImages = true
        Settings.shared.animatedCoverCacheJson =
            """{"v8|imagine dragons|T|sharks|RMEDIUM_720|CUS":{"url":"$SINGLE_MP4","cachedAt":$now}}"""
        Settings.shared.appleMusicArtistCacheJson =
            """{"us||cached artist|true|false|MEDIUM_720":{"imageUrl":"$CACHED_ARTIST_IMAGE_URL","cachedAt":$now,"isMissing":false,"shortLived":false}}"""
    }

    private suspend fun <T> withFreshSettings(block: suspend () -> T): T {
        Settings.replaceSharedForTest(
            Settings(MapSettings()).apply {
                enableAnimatedCovers = true
                lastResolvedContentCountry = "US"
            },
        )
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
        artistSearchJson: String = EMPTY_ITUNES_RESULTS,
        artistLookupJson: String = EMPTY_ITUNES_RESULTS,
        playlistResponses: Map<String, String> = emptyMap(),
        browseHtml: String = BROWSE_HTML,
        searchRequests: MutableList<String>? = null,
    ): HttpClient =
        HttpClient(
            MockEngine { request ->
                requestedHosts?.add(request.url.host)
                if (request.url.host == "itunes.apple.com") searchRequests?.add(request.url.encodedPath)
                val host = request.url.host
                val path = request.url.encodedPath
                when {
                    request.url.toString() in playlistResponses -> {
                        respond(playlistResponses.getValue(request.url.toString()), HttpStatusCode.OK)
                    }

                    host == "itunes.apple.com" && path == "/search" && request.url.parameters["entity"] == "song" -> {
                        respond(songSearchJson, HttpStatusCode.OK)
                    }

                    host == "itunes.apple.com" && path == "/search" && request.url.parameters["entity"] == "musicArtist" -> {
                        respond(artistSearchJson, HttpStatusCode.OK)
                    }

                    host == "itunes.apple.com" && path == "/lookup" -> {
                        respond(artistLookupJson, HttpStatusCode.OK)
                    }

                    host == "music.apple.com" && path == "/us/browse" -> {
                        respond(browseHtml, HttpStatusCode.OK)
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

        private const val ARTIST_VIDEO = "https://mvod.itunes.apple.com/itunes-assets/profile.m3u8"
        private const val CACHED_ARTIST_IMAGE_URL = "https://is1-ssl.mzstatic.com/image/thumb/cached.webp"
        private const val ARTIST_VIDEO_360 = "https://mvod.itunes.apple.com/itunes-assets/profile-360.m3u8"
        private const val ARTIST_VIDEO_LOW = "https://mvod.itunes.apple.com/itunes-assets/profile-low.m3u8"
        private const val ARTIST_VIDEO_HIGH_QUERY = "https://mvod.itunes.apple.com/itunes-assets/profile-high.m3u8?token=1"
        private const val ARTIST_VIDEO_1080 = "https://mvod.itunes.apple.com/itunes-assets/profile-1080.m3u8"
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
        private const val EXPIRED_AMP_TOKEN =
            "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJBTVBXZWJQbGF5IiwiZXhwIjoxfQ.XYZ" // gitleaks:allow
        private const val WRONG_ISSUER_TOKEN =
            "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJPdGhlciIsImV4cCI6OTk5OTk5OTk5OX0.XYZ" // gitleaks:allow
        private const val VALID_AMP_TOKEN =
            "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpc3MiOiJBTVBXZWJQbGF5IiwiZXhwIjo5OTk5OTk5OTk5fQ.XYZ" // gitleaks:allow
        private const val INVALID_JS_BUNDLE = "window.token=\"$EXPIRED_AMP_TOKEN\"; window.token=\"$WRONG_ISSUER_TOKEN\";"
        private val JS_BUNDLE =
            "window.token=\"$EXPIRED_AMP_TOKEN\"; window.token=\"$WRONG_ISSUER_TOKEN\"; window.token=\"$VALID_AMP_TOKEN\";"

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
