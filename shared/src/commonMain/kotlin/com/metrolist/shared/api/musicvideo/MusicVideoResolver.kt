package com.metrolist.shared.api.musicvideo

import com.metrolist.shared.model.SearchFilter
import com.metrolist.shared.model.SearchResultPage
import com.metrolist.shared.model.SongItem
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
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import kotlin.time.Clock

sealed interface MusicVideoResult {
    data class Found(val videoId: String) : MusicVideoResult
    data object NotFound : MusicVideoResult
    data object Error : MusicVideoResult
}

class MusicVideoResolver(
    private val search: suspend (query: String, filter: SearchFilter) -> SearchResultPage = { query, filter ->
        GlobalYouTubeRepository.instance.searchFiltered(query, filter)
    },
    private val settings: Settings = Settings.shared,
    private val clock: Clock = Clock.System,
) {
    private data class CacheEntry(
        val videoId: String?,
        val cachedAtMs: Long,
    )

    private val cache = mutableMapOf<String, CacheEntry>()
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
        data class Await(val deferred: CompletableDeferred<MusicVideoResult>) : InFlightAction
        data class Execute(val deferred: CompletableDeferred<MusicVideoResult>) : InFlightAction
    }

    suspend fun resolveMusicVideo(song: SongItem): MusicVideoResult {
        val cacheKey = buildCacheKey(song)
        val cached = cacheMutex.withLock { cache[cacheKey]?.takeIf { !isExpired(it) } }
        if (cached != null) {
            YtLogger.d(TAG, "music video lookup cache hit key=$cacheKey")
            return if (cached.videoId != null) MusicVideoResult.Found(cached.videoId) else MusicVideoResult.NotFound
        }

        val action = cacheMutex.withLock {
            val existing = inFlight[cacheKey]
            if (existing != null) return@withLock InFlightAction.Await(existing)
            val deferred = CompletableDeferred<MusicVideoResult>()
            inFlight[cacheKey] = deferred
            InFlightAction.Execute(deferred)
        }
        val deferred =
            when (action) {
                is InFlightAction.Await -> {
                    YtLogger.d(TAG, "music video lookup joining in-flight key=$cacheKey")
                    return action.deferred.await()
                }
                is InFlightAction.Execute -> action.deferred
            }
        try {
            val result = runLookup(song)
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
            YtLogger.w(TAG, "music video lookup failed unexpectedly (${e::class.simpleName}): ${e.message}")
            cacheMutex.withLock { inFlight.remove(cacheKey) }
            deferred.complete(MusicVideoResult.Error)
            return MusicVideoResult.Error
        }
    }

    suspend fun evictMapping(song: SongItem) {
        val key = buildCacheKey(song)
        cacheMutex.withLock {
            cache.remove(key)
            inFlight.remove(key)?.let { if (!it.isCompleted) it.complete(MusicVideoResult.Error) }
        }
        saveCacheToDisk()
    }

    suspend fun clearCache() {
        cacheMutex.withLock {
            cache.clear()
            inFlight.values.forEach { if (!it.isCompleted) it.complete(MusicVideoResult.Error) }
            inFlight.clear()
        }
        settings.musicVideoCacheJson = "{}"
        YtLogger.d(TAG, "music video cache cleared")
    }

    private suspend fun runLookup(song: SongItem): MusicVideoResult {
        val page =
            try {
                search(buildSearchQuery(song), SearchFilter.VIDEO)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                YtLogger.w(TAG, "music video search failed (${e::class.simpleName}): ${e.message}")
                return MusicVideoResult.Error
            }
        val match = MusicVideoMatcher.findBestMatch(song, page.items)
        return if (match != null) MusicVideoResult.Found(match.id) else MusicVideoResult.NotFound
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
                    for ((key, entry) in snapshot) {
                        put(key, encodeCacheEntry(entry))
                    }
                }
            settings.musicVideoCacheJson = json.encodeToString(JsonObject(map))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.w(TAG, "failed to persist music video cache (${e::class.simpleName})")
        }
    }

    private fun encodeCacheEntry(entry: CacheEntry): JsonElement {
        val videoId = entry.videoId ?: return JsonNull
        return buildJsonObject {
            put("v", videoId)
            put("t", entry.cachedAtMs)
        }
    }

    private fun loadCacheFromDisk() {
        try {
            val raw = settings.musicVideoCacheJson
            if (raw.isBlank() || raw == "{}") return
            val obj = json.parseToJsonElement(raw).jsonObject
            for ((key, value) in obj) {
                cache[key] = decodeCacheEntry(value)
            }
            evictExpiredAndOversizedLocked()
            YtLogger.d(TAG, "loaded ${cache.size} music video cache entries")
        } catch (e: Exception) {
            YtLogger.w(TAG, "failed to load music video cache (${e::class.simpleName})")
        }
    }

    private fun decodeCacheEntry(value: JsonElement): CacheEntry {
        val obj = (value as? JsonObject) ?: return CacheEntry(videoId = legacyFlatVideoId(value), cachedAtMs = 0L)
        val videoId = obj["v"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
        val cachedAtMs = obj["t"]?.jsonPrimitive?.longOrNull ?: 0L
        return CacheEntry(videoId = videoId, cachedAtMs = cachedAtMs)
    }

    private fun legacyFlatVideoId(value: JsonElement): String? =
        (value as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() }

    private fun buildSearchQuery(song: SongItem): String {
        val artist = song.artists.firstOrNull()?.name
        val base = if (artist.isNullOrBlank()) {
            song.title.trim()
        } else {
            "${song.title.trim()} $artist".trim()
        }
        return "$base official video"
    }

    private fun buildCacheKey(song: SongItem): String {
        val artists = song.artists.map { MusicVideoMatcher.normalizeName(it.name) }.filter { it.isNotBlank() }.sorted()
        val artistPart = if (artists.isEmpty()) "" else artists.joinToString(",")
        return "$artistPart|${MusicVideoMatcher.normalizeTitle(song.title)}"
    }

    private fun Clock.nowMs(): Long = now().toEpochMilliseconds()

    companion object {
        private const val TAG = "MusicVideoResolver"
        private const val CACHE_FOUND_TTL_MS = 30L * 24 * 60 * 60 * 1000
        private const val CACHE_NEGATIVE_TTL_MS = 7L * 24 * 60 * 60 * 1000
        private const val CACHE_MAX_ENTRIES = 200
    }
}
