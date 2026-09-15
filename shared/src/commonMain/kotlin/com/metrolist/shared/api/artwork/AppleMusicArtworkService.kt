/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.api.artwork

import com.metrolist.shared.network.bodyAsTextLimited
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlin.time.Duration.Companion.milliseconds

private val artworkEditionSuffix =
    Regex(
        """(?:\s*[-–—]\s*(explicit|clean(?:ed)?)|\s*[\[(]\s*(explicit|clean(?:ed)?)\s*(?:\]|\)))\s*$""",
        RegexOption.IGNORE_CASE,
    )

internal fun resolveArtworkExplicitness(
    album: String?,
    trackExplicitness: Boolean?,
): Boolean? {
    if (album.isNullOrBlank()) return trackExplicitness
    val edition =
        artworkEditionSuffix
            .find(album)
            ?.groupValues
            ?.drop(1)
            ?.firstOrNull(String::isNotBlank)
    return when {
        edition.equals("explicit", ignoreCase = true) -> true
        edition != null -> false
        else -> null
    }
}

internal fun stripArtworkEditionSuffix(album: String): String = album.replace(artworkEditionSuffix, "").trim()

internal fun matchesAppleMusicExplicitness(
    trackExplicitness: String?,
    collectionExplicitness: String?,
    explicit: Boolean,
    albumKnown: Boolean,
): Boolean {
    val value =
        (if (albumKnown) collectionExplicitness ?: trackExplicitness else trackExplicitness ?: collectionExplicitness)
            ?.lowercase()
            ?: return false
    return if (explicit) value == "explicit" else value == "notexplicit" || value == "cleaned"
}

/**
 * Fetches high-quality album artwork from Apple's iTunes Search API.
 *
 * Strict matching: artist and title must match exactly after cleaning.
 * When multiple iTunes results share the same title+artist, the [album]
 * parameter is used to disambiguate (e.g. deluxe vs single vs EP,
 * original album vs remix single).
 *
 * Strategy:
 *   1. Search iTunes for "$artist $title", filter kind=song, deduplicate.
 *   2. If no results match the artist, or there are ambiguous exact matches,
 *      fall back to artist lookup (resolve artist ID → lookup full song catalog).
 *   3. Collect ALL exact title+artist matches.
 *   4. Use album metadata to pick the best match; return null if still ambiguous.
 */
class AppleMusicArtworkService(
    private val httpClient: HttpClient,
) {
    private val cache = mutableMapOf<String, String?>()
    private val cacheMutex = Mutex()
    private val albumCache = mutableMapOf<String, String?>()
    private val albumCacheMutex = Mutex()
    private val artistIdCache = mutableMapOf<String, Long?>()
    private val artistIdCacheMutex = Mutex()
    private var saveJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob())
    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

    init {
        loadCacheFromDisk()
    }

    internal fun dispose() {
        scope.cancel()
    }

    companion object {
        private const val TAG = "AppleMusicArtwork"
        private const val CACHE_KEY_VERSION = "v2"
        private const val ARTWORK_SIZE = 4000
        private const val MAX_CACHE_ENTRIES = 1_000
        private const val MAX_RESPONSE_BYTES = 2 * 1024 * 1024

        private val titleCleanupPatterns =
            listOf(
                Regex(
                    """\s*\([^)]*?(official|video|music|audio|lyrics|lyric|visualizer|hd|hq|4k|remaster|live|acoustic|version|edit|extended|radio|clean|explicit)[^)]*\)""",
                    RegexOption.IGNORE_CASE,
                ),
                Regex(
                    """\s*\[[^\]]*?(official|video|music|audio|lyrics|lyric|visualizer|hd|hq|4k|remaster|live|acoustic|version|edit|extended|radio|clean|explicit)[^\]]*]""",
                    RegexOption.IGNORE_CASE,
                ),
                Regex("""\s*【.*?】"""),
                Regex("""\s*\|\s*.*$"""),
                Regex(
                    """\s*-\s*(official|video|music|audio|lyrics|lyric|visualizer|hd|hq|4k|remaster|live|acoustic|version|edit|extended|radio|clean|explicit).*$""",
                    RegexOption.IGNORE_CASE,
                ),
                Regex("""\s*\([^)]*\d{4}[^)]*\)""", RegexOption.IGNORE_CASE),
            )

        private val artistSeparators =
            listOf(" & ", " and ", " x ", " X ", " feat. ", " feat ", " ft. ", " ft ", " featuring ", " with ", ", ")
    }

    private fun loadCacheFromDisk() {
        try {
            val raw = Settings.shared.appleMusicArtworkCacheJson
            if (raw.isBlank() || raw == "{}") return
            val obj = json.parseToJsonElement(raw).jsonObject
            obj.entries
                .filter { (key, _) -> key.startsWith("$CACHE_KEY_VERSION|") }
                .takeLast(MAX_CACHE_ENTRIES)
                .forEach { (key, value) ->
                    cache[key] =
                        when (value) {
                            is JsonNull -> null
                            is JsonPrimitive -> value.content.ifBlank { null }
                            else -> null
                        }
                }
            YtLogger.d(TAG, "Loaded ${cache.size} entries from disk cache")
        } catch (e: Exception) {
            YtLogger.e(TAG, "Failed to load artwork cache from disk (${e::class.simpleName})")
        }
    }

    private suspend fun saveCacheToDisk() {
        try {
            val snapshot = cacheMutex.withLock { cache.toMap() }
            val map =
                snapshot.mapValues { (_, v) ->
                    if (v != null) JsonPrimitive(v) else JsonNull
                }
            val encoded = json.encodeToString(JsonObject(map))
            Settings.shared.appleMusicArtworkCacheJson = encoded
        } catch (e: Exception) {
            YtLogger.e(TAG, "Failed to save artwork cache to disk (${e::class.simpleName})")
        }
    }

    suspend fun fetchArtwork(
        title: String,
        artist: String,
        album: String? = null,
        explicit: Boolean? = null,
    ): String? {
        val artworkExplicitness = resolveArtworkExplicitness(album, explicit)
        // Album-level cache: all songs from the same album edition share one lookup.
        if (!album.isNullOrBlank()) {
            val albumKey = buildAlbumCacheKey(artist, album, artworkExplicitness)
            val albumResult = albumCacheMutex.withLock { albumCache[albumKey] }
            if (albumResult != null) {
                val songKey = buildCacheKey(title, artist, album, artworkExplicitness)
                cacheMutex.withLock { cache[songKey] = albumResult }
                YtLogger.d(TAG, "Album artwork cache hit")
                return albumResult
            }
        }

        val cacheKey = buildCacheKey(title, artist, album, artworkExplicitness)
        cacheMutex.withLock {
            if (cacheKey in cache) {
                YtLogger.d(TAG, "Artwork cache hit")
                return cache[cacheKey]
            }
        }

        val result =
            try {
                val allResults = searchAll(title, artist, album, artworkExplicitness)
                if (allResults.isEmpty()) {
                    YtLogger.d(TAG, "No iTunes artwork results")
                    null
                } else {
                    val match = findExactMatch(allResults, title, artist, album, artworkExplicitness)
                    if (match != null) {
                        val artworkBase = match.artworkUrl100 ?: return null
                        val upscaled =
                            artworkBase.replace(
                                Regex("""/\d+x\d+bb\.\w+$"""),
                                "/${ARTWORK_SIZE}x${ARTWORK_SIZE}bb.jpg",
                            )
                        YtLogger.d(
                            TAG,
                            "Artwork match resolved",
                        )
                        upscaled
                    } else {
                        YtLogger.d(TAG, "No artwork match (${allResults.size} results inspected)")
                        null
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                YtLogger.w(TAG, "Artwork fetch failed (${e::class.simpleName})")
                return null
            }

        cacheMutex.withLock {
            cache[cacheKey] = result
            while (cache.size > MAX_CACHE_ENTRIES) cache.remove(cache.keys.first())
        }
        // Populate album-level cache so other songs from the same album edition skip the API.
        if (!album.isNullOrBlank() && result != null) {
            val albumKey = buildAlbumCacheKey(artist, album, artworkExplicitness)
            albumCacheMutex.withLock {
                albumCache[albumKey] = result
                while (albumCache.size > MAX_CACHE_ENTRIES) albumCache.remove(albumCache.keys.first())
            }
        }
        saveJob?.cancel()
        saveJob =
            scope.launch {
                delay(2000.milliseconds)
                saveCacheToDisk()
            }
        return result
    }

    private suspend fun searchAll(
        title: String,
        artist: String,
        album: String?,
        explicit: Boolean?,
    ): List<ITunesSearchResult> {
        val cleanTitle = cleanTitle(title).ifBlank { title.trim() }
        val cleanArtist = cleanArtist(artist).ifBlank { artist.trim() }
        val cleanAlbum = if (album != null) cleanTitle(album).ifBlank { album.trim() } else null

        val seen = mutableSetOf<Long>()
        val allResults = mutableListOf<ITunesSearchResult>()
        var hadFailedResponse = false

        val queries =
            buildList {
                add("$cleanArtist $cleanTitle")
                add("$cleanTitle $cleanArtist")
                if (cleanAlbum != null) {
                    add("$cleanArtist $cleanTitle $cleanAlbum")
                }
            }

        for (query in queries.distinct()) {
            YtLogger.d(TAG, "Searching iTunes for artwork")
            val response =
                httpClient.get("https://itunes.apple.com/search") {
                    parameter("term", query)
                    parameter("entity", "song")
                    parameter("limit", 50)
                    parameter("country", Settings.shared.lastResolvedContentCountry)
                }
            val body = response.bodyAsTextLimited(MAX_RESPONSE_BYTES)
            if (!response.status.isSuccess() || body.isNullOrBlank()) {
                YtLogger.w(
                    TAG,
                    "iTunes artwork search skipped: status=${response.status}, emptyBody=${body.isNullOrBlank()}",
                )
                hadFailedResponse = true
                continue
            }
            val parsed = json.decodeFromString<ITunesSearchResponse>(body)
            val newResults =
                parsed.results.filter {
                    it.artworkUrl100 != null && it.kind == "song" && it.trackId !in seen
                }
            newResults.forEach { seen.add(it.trackId) }
            allResults.addAll(newResults)
            YtLogger.d(TAG, "Artwork search returned ${newResults.size} results (total: ${allResults.size})")
        }

        val exactMatches =
            allResults.filter {
                normalizeTitleForMatch(it.trackName) == normalizeTitleForMatch(title) &&
                    normalizeArtist(it.artistName) == normalizeArtist(artist) &&
                    (explicit == null || matchesExplicit(it, explicit, album != null))
            }
        val hasArtistMatch = allResults.any { matchesArtist(it, cleanArtist) }
        val needsLookup =
            allResults.isEmpty() ||
                !hasArtistMatch ||
                exactMatches.size != 1 ||
                (
                    exactMatches.size == 1 && album != null &&
                        scoreAlbumMatch(exactMatches.first().collectionName, album) < 100
                )

        if (needsLookup) {
            YtLogger.d(TAG, "Artist lookup triggered for artwork disambiguation (${exactMatches.size} exact matches)")
            val artistResults = lookupArtistSongs(cleanArtist, cleanTitle, seen)
            if (artistResults.isNotEmpty()) {
                artistResults.forEach { seen.add(it.trackId) }
                allResults.addAll(artistResults)
                YtLogger.d(TAG, "Artist lookup → ${artistResults.size} additional results")
            }
        }

        if (allResults.isEmpty() && hadFailedResponse) {
            throw IllegalStateException("iTunes search returned no usable response.")
        }

        return allResults
    }

    private suspend fun lookupArtistSongs(
        cleanArtist: String,
        cleanTitle: String,
        seen: MutableSet<Long>,
    ): List<ITunesSearchResult> {
        val artistId = resolveArtistId(cleanArtist) ?: return emptyList()

        YtLogger.d(TAG, "Looking up additional artist artwork candidates")
        val response =
            httpClient.get("https://itunes.apple.com/lookup") {
                parameter("id", artistId)
                parameter("entity", "song")
                parameter("limit", 200)
                parameter("country", Settings.shared.lastResolvedContentCountry)
            }
        val body = response.bodyAsTextLimited(MAX_RESPONSE_BYTES)
        if (!response.status.isSuccess() || body.isNullOrBlank()) {
            YtLogger.w(
                TAG,
                "Artist artwork lookup skipped: status=${response.status}, emptyBody=${body.isNullOrBlank()}",
            )
            throw IllegalStateException("iTunes artist lookup returned no usable response.")
        }
        val parsed = json.decodeFromString<ITunesLookupResponse>(body)
        return parsed.results.filter {
            it.artworkUrl100 != null && it.kind == "song" && it.trackId !in seen
        }
    }

    private suspend fun resolveArtistId(artistName: String): Long? {
        artistIdCacheMutex.withLock {
            artistIdCache[artistName]?.let { return it }
        }

        val response =
            httpClient.get("https://itunes.apple.com/search") {
                parameter("term", artistName)
                parameter("entity", "musicArtist")
                parameter("attribute", "artistTerm")
                parameter("limit", 3)
                parameter("country", Settings.shared.lastResolvedContentCountry)
            }
        val body = response.bodyAsTextLimited(MAX_RESPONSE_BYTES)
        if (!response.status.isSuccess() || body.isNullOrBlank()) {
            YtLogger.w(
                TAG,
                "Artist ID lookup skipped: status=${response.status}, emptyBody=${body.isNullOrBlank()}",
            )
            throw IllegalStateException("iTunes artist search returned no usable response.")
        }
        val parsed = json.decodeFromString<ITunesArtistSearchResponse>(body)
        val match =
            parsed.results.firstOrNull {
                cleanArtist(it.artistName).equals(artistName, ignoreCase = true)
            }
        val id = match?.artistId
        artistIdCacheMutex.withLock { artistIdCache[artistName] = id }
        if (id != null) YtLogger.d(TAG, "Resolved artist ID for artwork lookup")
        return id
    }

    private fun findExactMatch(
        results: List<ITunesSearchResult>,
        targetTitle: String,
        targetArtist: String,
        targetAlbum: String?,
        explicit: Boolean?,
    ): ITunesSearchResult? {
        val normalizedTargetTitle = normalizeTitleForMatch(targetTitle)
        val normalizedTargetArtist = normalizeArtist(targetArtist)

        val matches =
            results.filter { result ->
                val resultTitle = normalizeTitleForMatch(result.trackName)
                val resultArtist = normalizeArtist(result.artistName)
                resultTitle == normalizedTargetTitle &&
                    resultArtist == normalizedTargetArtist &&
                    (explicit == null || matchesExplicit(result, explicit, targetAlbum != null))
            }

        if (matches.isEmpty()) {
            YtLogger.d(TAG, "No exact artwork match among ${results.size} results")
            return null
        }

        if (matches.size == 1) {
            val single = matches.first()
            if (targetAlbum == null) {
                return single
            }
            val score = scoreAlbumMatch(single.collectionName, targetAlbum)
            return if (score >= 100) {
                YtLogger.d(
                    TAG,
                    "Single exact artwork match selected via disambiguation (score=$score)",
                )
                single
            } else {
                YtLogger.d(
                    TAG,
                    "Single exact artwork match rejected (score=$score < 100)",
                )
                null
            }
        }

        // Multiple exact title+artist matches
        if (targetAlbum != null) {
            val scores = matches.map { it to scoreAlbumMatch(it.collectionName, targetAlbum) }
            scores.forEach { (_, score) ->
                YtLogger.d(TAG, "Artwork disambiguation candidate score=$score")
            }
            val bestScore = scores.maxOf { it.second }
            if (bestScore <= 0) {
                YtLogger.d(
                    TAG,
                    "Ambiguous artwork match (best score $bestScore <= 0)",
                )
                return null
            }
            val bestMatches = scores.filter { it.second == bestScore }.map { it.first }
            if (bestMatches.size == 1) {
                val chosen = bestMatches.first()
                YtLogger.d(TAG, "Selected artwork via disambiguation (score=$bestScore)")
                return chosen
            }
            // Tie at the top — try exact normalized collection name match
            val targetBase = stripReleaseTypeSuffixes(targetAlbum)
            val tiedExactMatches = bestMatches.filter { stripReleaseTypeSuffixes(it.collectionName ?: "") == targetBase }
            return if (tiedExactMatches.size == 1) {
                val chosen = tiedExactMatches.first()
                YtLogger.d(TAG, "Selected artwork via exact collection tie-break")
                chosen
            } else {
                YtLogger.d(
                    TAG,
                    "Ambiguous artwork match (${matches.size} releases, tie at $bestScore)",
                )
                null
            }
        }

        YtLogger.d(TAG, "Ambiguous artwork match across ${matches.size} releases")
        return null
    }

    private fun matchesArtist(
        result: ITunesSearchResult,
        cleanArtist: String,
    ): Boolean = cleanArtist(result.artistName).equals(cleanArtist, ignoreCase = true)

    private fun matchesExplicit(
        result: ITunesSearchResult,
        explicit: Boolean,
        albumKnown: Boolean,
    ): Boolean =
        matchesAppleMusicExplicitness(
            trackExplicitness = result.trackExplicitness,
            collectionExplicitness = result.collectionExplicitness,
            explicit = explicit,
            albumKnown = albumKnown,
        )

    private fun buildCacheKey(
        title: String,
        artist: String,
        album: String?,
        explicit: Boolean?,
    ): String =
        "$CACHE_KEY_VERSION|" +
            listOf(artist.lowercase().trim(), title.lowercase().trim(), album.orEmpty().lowercase().trim(), explicit.toString())
                .joinToString("|") { "${it.length}:$it" }

    private fun buildAlbumCacheKey(
        artist: String,
        album: String,
        explicit: Boolean?,
    ): String =
        "$CACHE_KEY_VERSION|" +
            listOf(artist.lowercase().trim(), album.lowercase().trim(), explicit.toString())
                .joinToString("|") { "${it.length}:$it" }

    private fun normalizeArtist(artist: String): String =
        artist
            .trim()
            .lowercase()
            .replace(" & ", ", ")
            .replace(" and ", ", ")
            .replace(" feat. ", ", ")
            .replace(" ft. ", ", ")
            .replace(" featuring ", ", ")
            .replace(" with ", ", ")
            .replace(" x ", ", ")
            .replace(" X ", ", ")

    /**
     * Normalize title for matching: strip metadata tags, then convert
     * [brackets] to (parens), sort parenthetical groups so YouTube's
     * "(Remix) (feat. X)" matches iTunes' "(feat. X) [Remix]".
     */
    private fun normalizeTitleForMatch(title: String): String {
        val stripped = cleanTitle(title).lowercase()
        val normalized = stripped.replace('[', '(').replace(']', ')')
        val groups = mutableListOf<String>()
        val base =
            Regex("""\(([^)]*)\)""")
                .replace(normalized) { match ->
                    groups.add(match.groupValues[1].trim())
                    ""
                }.trim()
        groups.sort()
        val suffix = groups.joinToString(" ") { "($it)" }
        return if (suffix.isNotEmpty()) "$base $suffix" else base
    }

    private fun cleanTitle(title: String): String {
        var cleaned = title.trim()
        for (pattern in titleCleanupPatterns) cleaned = cleaned.replace(pattern, "")
        return cleaned.trim()
    }

    private fun cleanArtist(artist: String): String {
        var cleaned = artist.trim()
        for (separator in artistSeparators) {
            if (cleaned.contains(separator, ignoreCase = true)) {
                cleaned = cleaned.split(separator, ignoreCase = true, limit = 2)[0]
                break
            }
        }
        return cleaned.trim()
    }

    private fun normalizeCollectionName(name: String): String = name.trim().lowercase().replace(Regex("""\s+"""), " ")

    private fun stripReleaseTypeSuffixes(name: String): String {
        var stripped = name.trim().lowercase()
        val suffixes =
            listOf(
                Regex("""\s*[-–—]\s*single\s*$""", RegexOption.IGNORE_CASE),
                Regex("""\s*\(\s*single\s*\)\s*$""", RegexOption.IGNORE_CASE),
                Regex("""\s*\[\s*single\s*]\s*$""", RegexOption.IGNORE_CASE),
                Regex("""\s*[-–—]\s*ep\s*$""", RegexOption.IGNORE_CASE),
                Regex("""\s*\(\s*ep\s*\)\s*$""", RegexOption.IGNORE_CASE),
                Regex("""\s*\[\s*ep\s*]\s*$""", RegexOption.IGNORE_CASE),
                Regex("""\s*[-–—]\s*explicit\s*$""", RegexOption.IGNORE_CASE),
                Regex("""\s*\(\s*explicit\s*\)\s*$""", RegexOption.IGNORE_CASE),
                Regex("""\s*\[\s*explicit\s*]\s*$""", RegexOption.IGNORE_CASE),
                Regex("""\s*[-–—]\s*clean\s*$""", RegexOption.IGNORE_CASE),
                Regex("""\s*\(\s*clean\s*\)\s*$""", RegexOption.IGNORE_CASE),
                Regex("""\s*\[\s*clean\s*]\s*$""", RegexOption.IGNORE_CASE),
            )
        for (regex in suffixes) {
            stripped = stripped.replace(regex, "")
        }
        return stripped.trim()
    }

    private fun extractReleaseTypeIndicators(name: String): Set<String> {
        val indicators = mutableSetOf<String>()
        val lower = name.lowercase()
        if (Regex("""\s*[-–—]\s*single\s*$|\s*\(\s*single\s*\)\s*$|\s*\[\s*single\s*]\s*$""").find(lower) != null) {
            indicators.add("single")
        }
        if (Regex("""\s*[-–—]\s*ep\s*$|\s*\(\s*ep\s*\)\s*$|\s*\[\s*ep\s*]\s*$""").find(lower) != null) {
            indicators.add("ep")
        }
        if (lower.contains("deluxe")) indicators.add("deluxe")
        if (lower.contains("remix")) indicators.add("remix")
        if (lower.contains("explicit")) indicators.add("explicit")
        if (lower.contains("clean")) indicators.add("clean")
        return indicators
    }

    private fun scoreAlbumMatch(
        collectionName: String?,
        targetAlbum: String,
    ): Int {
        if (collectionName.isNullOrBlank() || targetAlbum.isBlank()) return 0
        val collectionBase = stripReleaseTypeSuffixes(collectionName)
        val targetBase = stripReleaseTypeSuffixes(targetAlbum)
        val collectionIndicators = extractReleaseTypeIndicators(collectionName)
        val targetIndicators = extractReleaseTypeIndicators(targetAlbum)

        var score = 0
        if (collectionBase != targetBase) return 0
        score += 1000
        // Release type alignment
        val commonIndicators = collectionIndicators.intersect(targetIndicators)
        score += commonIndicators.size * 200
        // Penalize mismatched types
        if ("single" in collectionIndicators && "single" !in targetIndicators) score -= 150
        if ("remix" in collectionIndicators && "remix" !in targetIndicators) score -= 200
        if ("ep" in collectionIndicators && "ep" !in targetIndicators) score -= 50
        if ("deluxe" in collectionIndicators && "deluxe" !in targetIndicators) score -= 25

        return score.coerceAtLeast(0)
    }
}

@Serializable
private data class ITunesSearchResponse(
    val resultCount: Int = 0,
    val results: List<ITunesSearchResult> = emptyList(),
)

@Serializable
private data class ITunesArtistSearchResponse(
    val resultCount: Int = 0,
    val results: List<ITunesArtistResult> = emptyList(),
)

@Serializable
private data class ITunesArtistResult(
    val artistName: String = "",
    val artistId: Long = 0,
)

@Serializable
private data class ITunesLookupResponse(
    val resultCount: Int = 0,
    val results: List<ITunesSearchResult> = emptyList(),
)

@Serializable
private data class ITunesSearchResult(
    val trackName: String = "",
    val artistName: String = "",
    val collectionName: String? = null,
    val artworkUrl100: String? = null,
    val kind: String = "",
    val trackId: Long = 0,
    val trackCount: Int? = null,
    val collectionId: Long? = null,
    val trackExplicitness: String? = null,
    val collectionExplicitness: String? = null,
)
