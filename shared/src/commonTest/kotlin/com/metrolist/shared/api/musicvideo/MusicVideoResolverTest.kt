package com.metrolist.shared.api.musicvideo

import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SearchResultPage
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Clock
import kotlin.time.Instant

class MusicVideoResolverTest {

    private fun song(
        id: String,
        title: String,
        artist: String,
        type: String? = null,
    ): SongItem =
        SongItem(
            id = id,
            title = title,
            thumbnail = null,
            artists = listOf(ArtistTiny(id = null, name = artist)),
            album = null,
            musicVideoType = type,
        )

    private fun resolverWith(
        settings: Settings,
        vararg pages: SearchResultPage,
    ): Pair<MusicVideoResolver, MutableList<Pair<String, SearchFilter>>> {
        val calls = mutableListOf<Pair<String, SearchFilter>>()
        var index = 0
        val resolver =
            MusicVideoResolver(
                search = { query, filter ->
                    calls.add(query to filter)
                    pages.getOrNull(index++) ?: SearchResultPage(emptyList(), null)
                },
                settings = settings,
            )
        return resolver to calls
    }

    @Test
    fun searchesWithTitleArtistAndVideoFilter() {
        val settings = Settings(MapSettings())
        val omv = song("MVID", "Never Gonna Give You Up", "Rick Astley", "MUSIC_VIDEO_TYPE_OMV")
        val (resolver, calls) =
            resolverWith(settings, SearchResultPage(listOf(omv), null))

        runBlocking {
            val result = resolver.resolveMusicVideo(song("TRACK", "Never Gonna Give You Up", "Rick Astley", "MUSIC_VIDEO_TYPE_ATV"))
            assertEquals(MusicVideoResult.Found("MVID"), result)
        }
        assertEquals(1, calls.size)
        assertEquals("Never Gonna Give You Up Rick Astley official video", calls[0].first)
        assertEquals(SearchFilter.VIDEO, calls[0].second)
    }

    @Test
    fun cachesResultWithoutSearchingAgain() {
        val settings = Settings(MapSettings())
        val omv = song("MVID", "Never Gonna Give You Up", "Rick Astley", "MUSIC_VIDEO_TYPE_OMV")
        val (resolver, calls) =
            resolverWith(settings, SearchResultPage(listOf(omv), null))
        val track = song("TRACK", "Never Gonna Give You Up", "Rick Astley", "MUSIC_VIDEO_TYPE_ATV")

        runBlocking {
            assertEquals(MusicVideoResult.Found("MVID"), resolver.resolveMusicVideo(track))
            assertEquals(MusicVideoResult.Found("MVID"), resolver.resolveMusicVideo(track))
        }
        assertEquals(1, calls.size)
    }

    @Test
    fun cachesNegativeResultAfterSuccessfulEmptySearch() {
        val settings = Settings(MapSettings())
        val (resolver, calls) = resolverWith(settings, SearchResultPage(emptyList(), null))
        val track = song("TRACK", "Obscure Track", "Obscure Artist", "MUSIC_VIDEO_TYPE_ATV")

        runBlocking {
            assertEquals(MusicVideoResult.NotFound, resolver.resolveMusicVideo(track))
            assertEquals(MusicVideoResult.NotFound, resolver.resolveMusicVideo(track))
        }
        assertEquals(1, calls.size)
    }

    @Test
    fun doesNotCacheWhenSearchThrows() {
        val settings = Settings(MapSettings())
        var searchCalls = 0
        val resolver =
            MusicVideoResolver(
                search = { _, _ ->
                    searchCalls++
                    throw RuntimeException("network down")
                },
                settings = settings,
            )
        val track = song("TRACK", "Obscure Track", "Obscure Artist", "MUSIC_VIDEO_TYPE_ATV")

        runBlocking {
            assertEquals(MusicVideoResult.Error, resolver.resolveMusicVideo(track))
            assertEquals(MusicVideoResult.Error, resolver.resolveMusicVideo(track))
        }
        assertEquals(2, searchCalls)
    }

    @Test
    fun usesTitleOnlyQueryWhenNoArtist() {
        val settings = Settings(MapSettings())
        val omv = song("MVID", "Instrumental Piece", "Studio", "MUSIC_VIDEO_TYPE_OMV")
        val (resolver, calls) =
            resolverWith(settings, SearchResultPage(listOf(omv), null))

        runBlocking {
            val result = resolver.resolveMusicVideo(song("TRACK", "Instrumental Piece", "", "MUSIC_VIDEO_TYPE_ATV"))
            assertEquals(MusicVideoResult.Found("MVID"), result)
        }
        assertEquals("Instrumental Piece official video", calls[0].first)
    }

    @Test
    fun propagatesCancellation() {
        val settings = Settings(MapSettings())
        val resolver =
            MusicVideoResolver(
                search = { _, _ -> throw CancellationException("cancelled") },
                settings = settings,
            )

        runBlocking {
            assertFailsWith<CancellationException> {
                resolver.resolveMusicVideo(song("TRACK", "Title", "Artist", "MUSIC_VIDEO_TYPE_ATV"))
            }
        }
    }

    @Test
    fun persistsCacheAcrossInstances() {
        val settings = Settings(MapSettings())
        val omv = song("MVID", "Never Gonna Give You Up", "Rick Astley", "MUSIC_VIDEO_TYPE_OMV")
        val track = song("TRACK", "Never Gonna Give You Up", "Rick Astley", "MUSIC_VIDEO_TYPE_ATV")
        var searchCalls = 0
        val search: suspend (String, SearchFilter) -> SearchResultPage = { _, _ ->
            searchCalls++
            SearchResultPage(listOf(omv), null)
        }

        runBlocking {
            MusicVideoResolver(search = search, settings = settings).resolveMusicVideo(track)
            val reloaded = MusicVideoResolver(search = search, settings = settings)
            assertEquals(MusicVideoResult.Found("MVID"), reloaded.resolveMusicVideo(track))
        }
        assertEquals(1, searchCalls)
    }

    @Test
    fun reSearchesAfterCacheEntryExpires() {
        val settings = Settings(MapSettings())
        val fakeClock = FakeClock(1_000_000L)
        val omv = song("MVID", "Never Gonna Give You Up", "Rick Astley", "MUSIC_VIDEO_TYPE_OMV")
        var searchCalls = 0
        val search: suspend (String, SearchFilter) -> SearchResultPage = { _, _ ->
            searchCalls++
            SearchResultPage(listOf(omv), null)
        }
        val track = song("TRACK", "Never Gonna Give You Up", "Rick Astley", "MUSIC_VIDEO_TYPE_ATV")

        runBlocking {
            val resolver = MusicVideoResolver(search = search, settings = settings, clock = fakeClock)
            resolver.resolveMusicVideo(track)
            fakeClock.advance(FOUND_TTL_PLUS_ONE_DAY)
            assertEquals(MusicVideoResult.Found("MVID"), resolver.resolveMusicVideo(track))
        }
        assertEquals(2, searchCalls)
    }

    @Test
    fun negativeCacheExpiresBeforeFoundCache() {
        val settings = Settings(MapSettings())
        val fakeClock = FakeClock(1_000_000L)
        var searchCalls = 0
        val search: suspend (String, SearchFilter) -> SearchResultPage = { _, _ ->
            searchCalls++
            SearchResultPage(emptyList(), null)
        }
        val track = song("TRACK", "Obscure Track", "Obscure Artist", "MUSIC_VIDEO_TYPE_ATV")

        runBlocking {
            val resolver = MusicVideoResolver(search = search, settings = settings, clock = fakeClock)
            assertEquals(MusicVideoResult.NotFound, resolver.resolveMusicVideo(track))
            fakeClock.advance(NEGATIVE_TTL_PLUS_ONE_DAY)
            assertEquals(MusicVideoResult.NotFound, resolver.resolveMusicVideo(track))
        }
        assertEquals(2, searchCalls)
    }

    @Test
    fun evictsOldestEntriesBeyondCapacity() {
        val settings = Settings(MapSettings())
        val fakeClock = FakeClock(1_000_000L)
        var searchCalls = 0
        val search: suspend (String, SearchFilter) -> SearchResultPage = { _, _ ->
            searchCalls++
            SearchResultPage(listOf(song("MVID", "Never Gonna Give You Up", "Rick Astley", "MUSIC_VIDEO_TYPE_OMV")), null)
        }

        runBlocking {
            val resolver = MusicVideoResolver(search = search, settings = settings, clock = fakeClock)
            for (i in 1..MUSIC_VIDEO_CACHE_CAPACITY) {
                resolver.resolveMusicVideo(song("T$i", "Track $i", "Artist $i", "MUSIC_VIDEO_TYPE_ATV"))
            }
            resolver.resolveMusicVideo(song("T-EXTRA", "Track Extra", "Artist Extra", "MUSIC_VIDEO_TYPE_ATV"))
            assertEquals(MUSIC_VIDEO_CACHE_CAPACITY + 1, searchCalls)
            resolver.resolveMusicVideo(song("T1", "Track 1", "Artist 1", "MUSIC_VIDEO_TYPE_ATV"))
            assertEquals(MUSIC_VIDEO_CACHE_CAPACITY + 2, searchCalls)
        }
    }

    @Test
    fun evictMappingForcesReSearch() {
        val settings = Settings(MapSettings())
        val omv = song("MVID", "Never Gonna Give You Up", "Rick Astley", "MUSIC_VIDEO_TYPE_OMV")
        var searchCalls = 0
        val search: suspend (String, SearchFilter) -> SearchResultPage = { _, _ ->
            searchCalls++
            SearchResultPage(listOf(omv), null)
        }
        val track = song("TRACK", "Never Gonna Give You Up", "Rick Astley", "MUSIC_VIDEO_TYPE_ATV")

        runBlocking {
            val resolver = MusicVideoResolver(search = search, settings = settings)
            resolver.resolveMusicVideo(track)
            resolver.evictMapping(track)
            assertEquals(MusicVideoResult.Found("MVID"), resolver.resolveMusicVideo(track))
        }
        assertEquals(2, searchCalls)
    }

    @Test
    fun cacheKeyIgnoresArtistOrder() {
        val settings = Settings(MapSettings())
        val omv = song("MVID", "Collab Track", "Band", "MUSIC_VIDEO_TYPE_OMV")
        var searchCalls = 0
        val search: suspend (String, SearchFilter) -> SearchResultPage = { _, _ ->
            searchCalls++
            SearchResultPage(listOf(omv), null)
        }
        val trackAB =
            SongItem(
                id = "T1",
                title = "Collab Track",
                thumbnail = null,
                artists = listOf(ArtistTiny(null, "Artist A"), ArtistTiny(null, "Artist B")),
                album = null,
                musicVideoType = "MUSIC_VIDEO_TYPE_ATV",
            )
        val trackBA =
            SongItem(
                id = "T2",
                title = "Collab Track",
                thumbnail = null,
                artists = listOf(ArtistTiny(null, "Artist B"), ArtistTiny(null, "Artist A")),
                album = null,
                musicVideoType = "MUSIC_VIDEO_TYPE_ATV",
            )
        val trackAOnly =
            SongItem(
                id = "T3",
                title = "Collab Track",
                thumbnail = null,
                artists = listOf(ArtistTiny(null, "Artist A")),
                album = null,
                musicVideoType = "MUSIC_VIDEO_TYPE_ATV",
            )

        runBlocking {
            val resolver = MusicVideoResolver(search = search, settings = settings)
            resolver.resolveMusicVideo(trackAB)
            resolver.resolveMusicVideo(trackBA)
            resolver.resolveMusicVideo(trackAOnly)
        }
        assertEquals(2, searchCalls)
    }

    @Test
    fun deduplicatesConcurrentLookupsForSameKey() {
        val settings = Settings(MapSettings())
        val omv = song("MVID", "Never Gonna Give You Up", "Rick Astley", "MUSIC_VIDEO_TYPE_OMV")
        val startGate = CompletableDeferred<Unit>()
        val releaseGate = CompletableDeferred<Unit>()
        var searchCalls = 0
        val search: suspend (String, SearchFilter) -> SearchResultPage = { _, _ ->
            searchCalls++
            startGate.complete(Unit)
            releaseGate.await()
            SearchResultPage(listOf(omv), null)
        }
        val track = song("TRACK", "Never Gonna Give You Up", "Rick Astley", "MUSIC_VIDEO_TYPE_ATV")

        runBlocking {
            val resolver = MusicVideoResolver(search = search, settings = settings)
            val first = async { resolver.resolveMusicVideo(track) }
            startGate.await()
            val second = async { resolver.resolveMusicVideo(track) }
            delay(50)
            releaseGate.complete(Unit)
            assertEquals(MusicVideoResult.Found("MVID"), first.await())
            assertEquals(MusicVideoResult.Found("MVID"), second.await())
        }
        assertEquals(1, searchCalls)
    }

    @Test
    fun clearCacheCancelsInFlightLookups() {
        val settings = Settings(MapSettings())
        val omv = song("MVID", "Never Gonna Give You Up", "Rick Astley", "MUSIC_VIDEO_TYPE_OMV")
        val startGate = CompletableDeferred<Unit>()
        val releaseGate = CompletableDeferred<Unit>()
        var searchCalls = 0
        val search: suspend (String, SearchFilter) -> SearchResultPage = { _, _ ->
            searchCalls++
            startGate.complete(Unit)
            releaseGate.await()
            SearchResultPage(listOf(omv), null)
        }
        val track = song("TRACK", "Never Gonna Give You Up", "Rick Astley", "MUSIC_VIDEO_TYPE_ATV")

        runBlocking {
            val resolver = MusicVideoResolver(search = search, settings = settings)
            val first = async { resolver.resolveMusicVideo(track) }
            startGate.await()
            val second = async { resolver.resolveMusicVideo(track) }
            delay(50)
            resolver.clearCache()
            releaseGate.complete(Unit)
            assertEquals(MusicVideoResult.Error, second.await())
        }
    }

    @Test
    fun cacheKeyWithBlankArtistNames() {
        val settings = Settings(MapSettings())
        val omv = song("MVID", "Song Title", "Studio", "MUSIC_VIDEO_TYPE_OMV")
        var searchCalls = 0
        val search: suspend (String, SearchFilter) -> SearchResultPage = { _, _ ->
            searchCalls++
            SearchResultPage(listOf(omv), null)
        }

        runBlocking {
            val resolver = MusicVideoResolver(search = search, settings = settings)
            val trackWithBlankArtist =
                SongItem(
                    id = "T1",
                    title = "Song Title",
                    thumbnail = null,
                    artists = listOf(ArtistTiny(null, "  ")),
                    album = null,
                    musicVideoType = "MUSIC_VIDEO_TYPE_ATV",
                )
            resolver.resolveMusicVideo(trackWithBlankArtist)
            resolver.resolveMusicVideo(trackWithBlankArtist)
        }
        assertEquals(1, searchCalls)
    }

    private class FakeClock(private var nowMs: Long) : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(nowMs)

        fun advance(ms: Long) {
            nowMs += ms
        }
    }

    companion object {
        private const val FOUND_TTL_PLUS_ONE_DAY = 31L * 24 * 60 * 60 * 1000
        private const val NEGATIVE_TTL_PLUS_ONE_DAY = 8L * 24 * 60 * 60 * 1000
        private const val MUSIC_VIDEO_CACHE_CAPACITY = 200
    }
}
