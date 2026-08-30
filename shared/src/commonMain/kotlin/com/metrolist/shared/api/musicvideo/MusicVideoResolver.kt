package com.metrolist.shared.api.musicvideo

import com.metrolist.shared.model.AlbumPage
import com.metrolist.shared.model.MusicVideoType
import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SearchResultPage
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import com.metrolist.shared.model.canSwitchToAudioTrack
import com.metrolist.shared.model.canSwitchToMusicVideo
import com.metrolist.shared.model.isOfficialVideoType
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.model.isVideoType
import com.metrolist.shared.model.parseMusicVideoType
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.youtube.logging.YtLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlin.time.Clock

private fun isOfficialOrLiveVideoType(type: String?): Boolean =
    isOfficialVideoType(type) || type?.contains("LIVE", ignoreCase = true) == true

private fun acceptsMusicVideoType(type: String?): Boolean = type == null || isOfficialOrLiveVideoType(type)

private fun acceptsMusicTrackType(type: String?): Boolean =
    type == null || parseMusicVideoType(type) == MusicVideoType.ATV || !isVideoType(type)

sealed interface MusicVideoResult {
    data class Found(
        val videoId: String,
        val positionMap: CounterpartPositionMap? = null,
        val source: CounterpartResolutionSource = CounterpartResolutionSource.HEURISTIC,
    ) : MusicVideoResult

    data object NotFound : MusicVideoResult

    data object Error : MusicVideoResult
}

sealed interface MusicTrackResult {
    data class Found(
        val song: SongItem,
        val positionMap: CounterpartPositionMap? = null,
        val source: CounterpartResolutionSource = CounterpartResolutionSource.HEURISTIC,
    ) : MusicTrackResult

    data object NotFound : MusicTrackResult

    data object Error : MusicTrackResult
}

class MusicVideoResolver(
    private val search: suspend (query: String, filter: SearchFilter) -> SearchResultPage = { query, filter ->
        GlobalYouTubeRepository.instance.searchFiltered(query, filter, recordSearchHistory = false)
    },
    private val counterpartLookup: suspend (SongItem) -> MusicVideoCounterpart? = { item ->
        GlobalYouTubeRepository.instance.getMusicVideoCounterpart(item.id, item.endpointParams)
    },
    private val albumLookup: suspend (String) -> AlbumPage? = { albumId ->
        GlobalYouTubeRepository.instance.getAlbumVideoPage(albumId)
            ?: GlobalYouTubeRepository.instance.getAlbum(albumId)
    },
    private val songLookup: suspend (String) -> SongItem? = { videoId ->
        GlobalYouTubeRepository.instance.getSongMetadata(videoId)
    },
    private val settings: Settings = Settings.shared,
    private val clock: Clock = Clock.System,
) {
    private data class CacheEntry(
        val videoId: String?,
        val cachedAtMs: Long,
        val positionMap: CounterpartPositionMap? = null,
    )

    private val cache = mutableMapOf<String, CacheEntry>()
    private val authoritativeCache = mutableMapOf<String, MusicVideoCounterpart>()
    private val inFlight = mutableMapOf<String, CompletableDeferred<MusicVideoResult>>()
    private val cacheMutex = Mutex()
    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

    init {
        loadCacheFromDisk()
    }

    private sealed interface InFlightAction {
        data class Await(
            val deferred: CompletableDeferred<MusicVideoResult>,
        ) : InFlightAction

        data class Execute(
            val deferred: CompletableDeferred<MusicVideoResult>,
        ) : InFlightAction
    }

    suspend fun resolveMusicVideo(song: SongItem): MusicVideoResult {
        if (!song.canSwitchToMusicVideo) return MusicVideoResult.NotFound
        YtLogger.d(TAG, "resolveMusicVideo start")
        lookupAuthoritative(song)?.let { counterpart ->
            val type = counterpart.targetMusicVideoType
            if (counterpart.targetVideoId != song.id && acceptsMusicVideoType(type)) {
                cacheMutex.withLock {
                    cache[buildCacheKey(song, true)] =
                        CacheEntry(
                            videoId = counterpart.targetVideoId,
                            cachedAtMs = clock.nowMs(),
                            positionMap = counterpart.positionMap,
                        )
                    evictExpiredAndOversizedLocked()
                }
                return MusicVideoResult.Found(
                    videoId = counterpart.targetVideoId,
                    positionMap = counterpart.positionMap,
                    source = CounterpartResolutionSource.AUTHORITATIVE,
                )
            }
        }

        // Try album tracklist lookup if the song belongs to an album/single release
        val albumId = song.album?.id ?: songLookup(song.id)?.album?.id
        if (albumId != null) {
            lookupAlbumVideo(song, albumId)?.takeIf { it != song.id }?.let { mvId ->
                cacheMutex.withLock {
                    cache[buildCacheKey(song, true)] =
                        CacheEntry(
                            videoId = mvId,
                            cachedAtMs = clock.nowMs(),
                            positionMap = null,
                        )
                    evictExpiredAndOversizedLocked()
                }
                return MusicVideoResult.Found(
                    videoId = mvId,
                    source = CounterpartResolutionSource.ALBUM_RELEASE,
                )
            }
        }

        return resolveVideoBySearch(song)
    }

    private suspend fun lookupAlbumVideo(
        song: SongItem,
        albumId: String,
    ): String? {
        val albumPage =
            try {
                albumLookup(albumId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                YtLogger.w(TAG, "album video lookup failed type=${e::class.simpleName ?: "unknown"}")
                null
            } ?: return null

        if (albumPage.songs.isEmpty()) return null

        val cleanSongTitle = MusicVideoMatcher.cleanCoreTitle(song.title)
        val normSongTitle = MusicVideoMatcher.normalizeTitle(song.title)

        val match =
            if (albumPage.songs.size == 1) {
                val single = albumPage.songs.first()
                if (single.id != song.id &&
                    (single.musicVideoType?.contains("OMV", ignoreCase = true) == true || single.isVideoSong)
                ) {
                    single
                } else {
                    null
                }
            } else {
                albumPage.songs.firstOrNull { albumSong ->
                    if (albumSong.id == song.id) return@firstOrNull false
                    val isVideo =
                        albumSong.musicVideoType?.contains("OMV", ignoreCase = true) == true ||
                            albumSong.isVideoSong
                    if (!isVideo) return@firstOrNull false
                    val cleanAlbumTitle = MusicVideoMatcher.cleanCoreTitle(albumSong.title)
                    val normAlbumTitle = MusicVideoMatcher.normalizeTitle(albumSong.title)
                    cleanAlbumTitle == cleanSongTitle ||
                        normAlbumTitle == normSongTitle ||
                        albumSong.title.equals(song.title, ignoreCase = true)
                }
            }

        if (match != null && match.id != song.id) {
            YtLogger.d(TAG, "resolved official music video from album release")
            return match.id
        }
        return null
    }

    private suspend fun resolveVideoBySearch(item: SongItem): MusicVideoResult {
        val cacheKey = buildCacheKey(item, isVideoLookup = true)
        val cached = cacheMutex.withLock { cache[cacheKey]?.takeIf { !isExpired(it) } }
        if (cached != null) {
            YtLogger.d(TAG, "media link lookup cache hit")
            return if (cached.videoId != null) MusicVideoResult.Found(cached.videoId) else MusicVideoResult.NotFound
        }

        val action =
            cacheMutex.withLock {
                val existing = inFlight[cacheKey]
                if (existing != null) return@withLock InFlightAction.Await(existing)
                val deferred = CompletableDeferred<MusicVideoResult>()
                inFlight[cacheKey] = deferred
                InFlightAction.Execute(deferred)
            }
        val deferred =
            when (action) {
                is InFlightAction.Await -> {
                    YtLogger.d(TAG, "media link lookup joining in-flight request")
                    return action.deferred.await()
                }

                is InFlightAction.Execute -> {
                    action.deferred
                }
            }
        try {
            val result = runLookup(item)
            cacheMutex.withLock {
                inFlight.remove(cacheKey)
                if (result !is MusicVideoResult.Error) {
                    cache[cacheKey] =
                        CacheEntry(
                            videoId = (result as? MusicVideoResult.Found)?.videoId,
                            cachedAtMs = clock.nowMs(),
                        )
                    evictExpiredAndOversizedLocked()
                }
            }
            if (result !is MusicVideoResult.Error) saveCacheToDisk()
            deferred.complete(result)
            return result
        } catch (e: CancellationException) {
            cacheMutex.withLock { inFlight.remove(cacheKey) }
            deferred.completeExceptionally(e)
            throw e
        } catch (e: Exception) {
            YtLogger.w(TAG, "media link lookup failed type=${e::class.simpleName ?: "unknown"}")
            cacheMutex.withLock { inFlight.remove(cacheKey) }
            deferred.complete(MusicVideoResult.Error)
            return MusicVideoResult.Error
        }
    }

    suspend fun resolveMusicTrack(video: SongItem): MusicTrackResult {
        if (!video.canSwitchToAudioTrack) return MusicTrackResult.NotFound
        lookupAuthoritative(video)?.let { counterpart ->
            val type = counterpart.targetMusicVideoType
            if (counterpart.targetVideoId != video.id && acceptsMusicTrackType(type)) {
                val song =
                    try {
                        songLookup(counterpart.targetVideoId)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        YtLogger.w(TAG, "counterpart track metadata failed type=${e::class.simpleName ?: "unknown"}")
                        null
                    }
                if (song != null && song.id != video.id) {
                    return MusicTrackResult.Found(
                        song = song,
                        positionMap = counterpart.positionMap,
                        source = CounterpartResolutionSource.AUTHORITATIVE,
                    )
                }
            }
        }
        val page =
            try {
                search(buildTrackSearchQuery(video), SearchFilter.SONG)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                YtLogger.w(TAG, "music track search failed type=${e::class.simpleName ?: "unknown"}")
                return MusicTrackResult.Error
            }
        val match = MusicVideoMatcher.findBestTrackMatch(video, page.items)
        return if (match != null && match.id != video.id) MusicTrackResult.Found(match) else MusicTrackResult.NotFound
    }

    suspend fun evictMapping(song: SongItem) {
        val videoKey = buildCacheKey(song, true)
        val songKey = buildCacheKey(song, false)
        cacheMutex.withLock {
            cache.remove(videoKey)
            cache.remove(songKey)
            authoritativeCache.remove(song.id)
            inFlight.remove(videoKey)?.let { if (!it.isCompleted) it.complete(MusicVideoResult.Error) }
            inFlight.remove(songKey)?.let { if (!it.isCompleted) it.complete(MusicVideoResult.Error) }
        }
        saveCacheToDisk()
    }

    suspend fun evictMappingById(id: String) {
        cacheMutex.withLock {
            authoritativeCache.remove(id)
            val iterator = cache.entries.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (entry.value.videoId == id) {
                    iterator.remove()
                }
            }
        }
        saveCacheToDisk()
    }

    suspend fun getCacheEntryCount(): Int = cacheMutex.withLock { cache.size }

    fun getCacheSizeBytes(): Long {
        val raw = settings.musicVideoCacheJson
        return if (raw.isBlank() || raw == "{}") 0L else raw.encodeToByteArray().size.toLong()
    }

    suspend fun clearCache() {
        cacheMutex.withLock {
            cache.clear()
            authoritativeCache.clear()
            inFlight.values.forEach { if (!it.isCompleted) it.complete(MusicVideoResult.Error) }
            inFlight.clear()
        }
        settings.musicVideoCacheJson = "{}"
        YtLogger.d(TAG, "media link cache cleared")
    }

    private suspend fun runLookup(item: SongItem): MusicVideoResult {
        val officialPage =
            try {
                search(buildVideoSearchQuery(item, includeOfficial = true), SearchFilter.VIDEO)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                YtLogger.w(TAG, "media link search failed type=${e::class.simpleName ?: "unknown"}")
                return MusicVideoResult.Error
            }
        val officialMatch = MusicVideoMatcher.findBestMatch(item, officialPage.items)
        if (officialMatch != null && isOfficialVideoType(officialMatch.musicVideoType)) {
            return MusicVideoResult.Found(officialMatch.id)
        }

        val widePage =
            try {
                search(buildVideoSearchQuery(item, includeOfficial = false), SearchFilter.VIDEO)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                YtLogger.w(TAG, "media link search (wide) failed type=${e::class.simpleName ?: "unknown"}")
                return MusicVideoResult.Error
            }
        val wideMatch = MusicVideoMatcher.findBestMatch(item, widePage.items)

        if (wideMatch != null && isOfficialVideoType(wideMatch.musicVideoType)) {
            return MusicVideoResult.Found(wideMatch.id)
        }

        val bestMatch =
            officialMatch?.takeIf { acceptsMusicVideoType(it.musicVideoType) }
                ?: wideMatch?.takeIf { acceptsMusicVideoType(it.musicVideoType) }

        return bestMatch?.let { MusicVideoResult.Found(it.id) } ?: MusicVideoResult.NotFound
    }

    private suspend fun lookupAuthoritative(item: SongItem): MusicVideoCounterpart? {
        cacheMutex.withLock { authoritativeCache[item.id] }?.let { return it }
        val counterpart =
            try {
                counterpartLookup(item)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                YtLogger.w(TAG, "authoritative counterpart lookup unavailable type=${e::class.simpleName ?: "unknown"}")
                null
            }
        if (counterpart != null) cacheMutex.withLock { authoritativeCache[item.id] = counterpart }
        return counterpart
    }

    private fun isExpired(entry: CacheEntry): Boolean {
        val ttlMs = if (entry.videoId != null) CACHE_FOUND_TTL_MS else CACHE_NEGATIVE_TTL_MS
        return clock.nowMs() - entry.cachedAtMs > ttlMs
    }

    private fun evictExpiredAndOversizedLocked() {
        val nowMs = clock.nowMs()
        val iterator = cache.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next().value
            val ttlMs = if (entry.videoId != null) CACHE_FOUND_TTL_MS else CACHE_NEGATIVE_TTL_MS
            if (nowMs - entry.cachedAtMs > ttlMs) iterator.remove()
        }
        while (cache.size > CACHE_MAX_ENTRIES) {
            val oldestKey = cache.minByOrNull { (_, entry) -> entry.cachedAtMs }?.key ?: return
            cache.remove(oldestKey)
        }
    }

    private suspend fun saveCacheToDisk() {
        try {
            val snapshot = cacheMutex.withLock { cache.toMap() }
            val map =
                buildJsonObject {
                    put(CACHE_SCHEMA_KEY, CACHE_SCHEMA_VERSION)
                    for ((key, entry) in snapshot) {
                        put(key, encodeCacheEntry(entry))
                    }
                }
            settings.musicVideoCacheJson = json.encodeToString(JsonObject(map))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.w(TAG, "failed to persist media link cache (${e::class.simpleName})")
        }
    }

    private fun encodeCacheEntry(entry: CacheEntry): JsonElement {
        val videoId = entry.videoId ?: return JsonNull
        return buildJsonObject {
            put("v", videoId)
            put("t", entry.cachedAtMs)
            entry.positionMap?.let { put("p", json.encodeToJsonElement(it)) }
        }
    }

    private fun loadCacheFromDisk() {
        try {
            val raw = settings.musicVideoCacheJson
            if (raw.isBlank() || raw == "{}") return
            val obj = json.parseToJsonElement(raw).jsonObject
            if (obj[CACHE_SCHEMA_KEY]?.jsonPrimitive?.contentOrNull != CACHE_SCHEMA_VERSION) {
                settings.musicVideoCacheJson = "{}"
                return
            }
            for ((key, value) in obj) {
                if (key == CACHE_SCHEMA_KEY) continue
                cache[key] = decodeCacheEntry(value)
            }
            evictExpiredAndOversizedLocked()
            YtLogger.d(TAG, "loaded ${cache.size} music video cache entries")
        } catch (e: Exception) {
            YtLogger.w(TAG, "failed to load music video cache (${e::class.simpleName})")
        }
    }

    private fun decodeCacheEntry(value: JsonElement): CacheEntry {
        val obj = (value as? JsonObject) ?: return CacheEntry(videoId = null, cachedAtMs = 0L)
        val videoId =
            obj["v"]?.let { stored ->
                (stored as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
                    ?: runCatching { json.decodeFromJsonElement(SongItem.serializer(), stored).id }.getOrNull()
            }
        val cachedAtMs = obj["t"]?.jsonPrimitive?.longOrNull ?: 0L
        val positionMap =
            obj["p"]?.let { runCatching { json.decodeFromJsonElement<CounterpartPositionMap>(it) }.getOrNull() }
        return CacheEntry(videoId = videoId, cachedAtMs = cachedAtMs, positionMap = positionMap)
    }

    private fun buildVideoSearchQuery(
        song: SongItem,
        includeOfficial: Boolean,
    ): String {
        val artists = song.artists.map { it.name.trim() }.filter { it.isNotBlank() }
        val artistPart =
            when {
                artists.isEmpty() -> ""
                artists.size == 1 -> artists[0]
                else -> artists.take(2).joinToString(" ")
            }
        val cleanTitle = song.title.trim()
        val base = if (artistPart.isBlank()) cleanTitle else "$cleanTitle $artistPart"
        return if (includeOfficial) "$base official video" else base
    }

    private fun buildCacheKey(
        item: SongItem,
        isVideoLookup: Boolean,
    ): String {
        val artists =
            item.artists
                .map { MusicVideoMatcher.normalizeName(it.name) }
                .filter { it.isNotBlank() }
                .sorted()
        val artistPart = if (artists.isEmpty()) "" else artists.joinToString(",")
        val prefix = if (isVideoLookup) "v:" else "s:"
        return "$prefix$artistPart|${MusicVideoMatcher.normalizeTitle(item.title)}"
    }

    private fun buildTrackSearchQuery(video: SongItem): String {
        val artist = video.artists.firstOrNull()?.name
        return listOf(video.title.trim(), artist?.trim()).filterNot { it.isNullOrBlank() }.joinToString(" ")
    }

    private fun Clock.nowMs(): Long = now().toEpochMilliseconds()

    companion object {
        private const val TAG = "MusicVideoResolver"
        private const val CACHE_FOUND_TTL_MS = 30L * 24 * 60 * 60 * 1000
        private const val CACHE_NEGATIVE_TTL_MS = 7L * 24 * 60 * 60 * 1000
        private const val CACHE_MAX_ENTRIES = 200
        private const val CACHE_SCHEMA_KEY = "_schema"
        private const val CACHE_SCHEMA_VERSION = "2"
    }
}
