package com.metrolist.shared.api.artwork

import com.metrolist.shared.settings.AnimatedCoverResolution
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

/**
 * Fetches animated Apple Music artwork (motion covers).
 *
 * Pipeline:
 *   1. Extract a dev JWT from Apple Music's main JS bundle
 *   2. Resolve the iTunes collectionId via search/lookup
 *   3. Call the AMP API with `?extend=editorialVideo` to get motion master URLs
 *   4. Parse the HLS master playlist to pick the best MP4 variant
 *
 * Resolution selection respects [Settings.shared.animatedCoverResolution].
 */
class AnimatedArtworkService(
    private val httpClient: HttpClient,
) {
    private val cache = mutableMapOf<String, String?>()
    private val cacheMutex = Mutex()
    private val albumCache = mutableMapOf<String, String?>()
    private val albumCacheMutex = Mutex()
    private var saveJob: Job? = null
    private val scope = CoroutineScope(SupervisorJob())
    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

    private var tokenCache: TokenCache? = null
    private val tokenMutex = Mutex()

    init {
        loadCacheFromDisk()
    }

    companion object {
        private const val TAG = "AnimatedArtwork"
        private const val UA = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36"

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

        private val smartQuotePattern = Regex("""[\u2018\u2019\u201C\u201D]""")
    }

    private class TokenCache(
        val token: String,
        val expiresAt: Long,
    )

    private fun loadCacheFromDisk() {
        try {
            val raw = Settings.shared.animatedCoverCacheJson
            if (raw.isBlank() || raw == "{}") return
            val obj = json.parseToJsonElement(raw).jsonObject
            var hadStaleMp4 = false
            for ((key, value) in obj) {
                val url =
                    when (value) {
                        is JsonNull -> null
                        is JsonPrimitive -> value.content.ifBlank { null }
                        else -> null
                    }
                if (url != null && url.endsWith(".mp4")) {
                    hadStaleMp4 = true
                    continue
                }
                cache[key] = url
            }
            if (hadStaleMp4) {
                YtLogger.d(TAG, "Discarded stale mp4 cache entries, forcing re-fetch as HLS")
                scope.launch { saveCacheToDisk() }
            }
            YtLogger.d(TAG, "Loaded ${cache.size} entries from disk cache")
        } catch (e: Exception) {
            YtLogger.e(TAG, "Failed to load animated cover cache (${e::class.simpleName})")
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
            Settings.shared.animatedCoverCacheJson = encoded
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.e(TAG, "Failed to save animated cover cache (${e::class.simpleName})")
        }
    }

    suspend fun fetchAnimatedCover(
        title: String,
        artist: String,
        album: String? = null,
    ): AnimatedCoverResult? {
        if (!Settings.shared.enableAnimatedCovers) return null

        val cacheKey = buildCacheKey(title, artist, album)
        cacheMutex.withLock {
            if (cacheKey in cache) {
                val url = cache[cacheKey]
                if (url != null) {
                    YtLogger.d(TAG, "Animated artwork cache hit")
                    return AnimatedCoverResult(url = url)
                }
                return null
            }
        }

        try {
            YtLogger.d(TAG, "Fetching animated artwork")

            val collectionId = resolveCollectionId(title, artist, album)
            if (collectionId == null) {
                YtLogger.d(TAG, "[FAIL] No animated artwork collection ID")
                cacheAndSave(cacheKey, null)
                return null
            }

            val token = getDevToken()
            if (token == null) {
                YtLogger.w(TAG, "[FAIL] Cannot get Apple Music dev token")
                cacheAndSave(cacheKey, null)
                return null
            }

            val motionVideo = fetchMotionVideo(collectionId, token)
            if (motionVideo == null) {
                YtLogger.d(TAG, "[FAIL] No motion video for artwork collection")
                cacheAndSave(cacheKey, null)
                return null
            }

            val mp4Url = resolveBestVariant(motionVideo)
            if (mp4Url != null) {
                YtLogger.d(TAG, "[OK] Resolved animated artwork")
                cacheAndSave(cacheKey, mp4Url)
                return AnimatedCoverResult(url = mp4Url)
            }

            YtLogger.d(TAG, "[FAIL] No suitable variant found in m3u8")
            cacheAndSave(cacheKey, null)
            return null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            YtLogger.w(TAG, "Animated artwork fetch failed (${e::class.simpleName})")
            cacheAndSave(cacheKey, null)
            return null
        }
    }

    private suspend fun cacheAndSave(
        key: String,
        value: String?,
    ) {
        cacheMutex.withLock { cache[key] = value }
        saveJob?.cancel()
        saveJob =
            scope.launch {
                delay(2000.milliseconds)
                saveCacheToDisk()
            }
    }

    /**
     * Clears all cached animated cover URLs (in-memory and on disk).
     * Does NOT clear the ExoPlayer disk cache — that is managed separately.
     */
    suspend fun clearCache() {
        cacheMutex.withLock { cache.clear() }
        albumCacheMutex.withLock { albumCache.clear() }
        saveJob?.cancel()
        Settings.shared.animatedCoverCacheJson = "{}"
        YtLogger.d(TAG, "Animated cover URL cache cleared")
    }

    private fun buildCacheKey(
        title: String,
        artist: String,
        album: String?,
    ): String {
        val cleanArtist = artist.lowercase().trim()
        val cleanAlbum = album?.lowercase()?.trim()
        return if (!cleanAlbum.isNullOrBlank()) {
            "$cleanArtist|$cleanAlbum"
        } else {
            "$cleanArtist|${title.lowercase().trim()}"
        }
    }

    private suspend fun resolveCollectionId(
        title: String,
        artist: String,
        album: String?,
    ): Long? {
        val cleanTitle = cleanTitleText(title)
        val cleanArtist = normalizeArtist(artist)
        val cleanAlbum = album?.let { cleanTitleText(it) }

        val seen = mutableSetOf<Long>()
        val allResults = mutableListOf<Pair<AniTunesSearchResult, String>>()

        // Strategy 1: search by artist + album (covers are per-album)
        if (cleanAlbum != null) {
            val albumQuery = "$artist $cleanAlbum"
            YtLogger.d(TAG, "Searching iTunes by album")
            fetchSearchResults(albumQuery, seen).forEach { r ->
                allResults.add(r to "album")
            }
        }

        // Strategy 2: search by artist + title
        val titleQuery = "$artist $cleanTitle"
        YtLogger.d(TAG, "Searching iTunes for animated artwork")
        fetchSearchResults(titleQuery, seen).forEach { r ->
            allResults.add(r to "title")
        }

        // Strategy 3: if we have few results or no match, fall back to artist lookup
        val hasGoodMatch =
            allResults.any { (r, _) ->
                matchesArtist(r, cleanArtist) && matchesTitle(r, cleanTitle, title)
            }
        if (!hasGoodMatch || allResults.size < 5) {
            val artistId = resolveArtistId(cleanArtist)
            if (artistId != null) {
                YtLogger.d(TAG, "Looking up additional artist results")
                fetchArtistResults(artistId, seen).forEach { r ->
                    if (matchesArtist(r, cleanArtist)) {
                        allResults.add(r to "artist_lookup")
                    }
                }
            }
        }

        if (allResults.isEmpty()) {
            YtLogger.d(TAG, "No iTunes animated artwork results")
            return null
        }

        // Filter to matching artist only
        val artistMatches = allResults.filter { (r, _) -> matchesArtist(r, cleanArtist) }
        YtLogger.d(TAG, "Total results: ${allResults.size}, artist matches: ${artistMatches.size}")

        // Prefer album name match when available
        if (cleanAlbum != null) {
            val albumMatch =
                artistMatches.firstOrNull { (r, _) ->
                    val collectionName = r.collectionName
                    collectionName != null && albumNamesMatch(collectionName, cleanAlbum)
                }
            if (albumMatch != null) {
                YtLogger.d(
                    TAG,
                    "Resolved animated artwork via album match",
                )
                return albumMatch.first.collectionId
            }
        }

        // Fall back to title match
        val titleMatches =
            artistMatches.filter { (r, _) ->
                matchesTitle(r, cleanTitle, title)
            }
        val bestMatch = titleMatches.firstOrNull()
        if (bestMatch != null) {
            YtLogger.d(
                TAG,
                "Resolved animated artwork via title match",
            )
            return bestMatch.first.collectionId
        }

        // Last resort: any artist match with a collectionId
        val anyMatch = artistMatches.firstOrNull { (r, _) -> r.collectionId != null }
        if (anyMatch != null) {
            YtLogger.d(
                TAG,
                "Resolved animated artwork via fallback match",
            )
            return anyMatch.first.collectionId
        }

        YtLogger.d(TAG, "No animated artwork match (${artistMatches.size} candidate matches)")
        return null
    }

    private suspend fun fetchSearchResults(
        query: String,
        seen: MutableSet<Long>,
    ): List<AniTunesSearchResult> {
        try {
            val response =
                withTimeout(8_000.milliseconds) {
                    httpClient.get("https://itunes.apple.com/search") {
                        parameter("term", query)
                        parameter("entity", "song")
                        parameter("limit", 50)
                        parameter("country", "US")
                    }
                }
            val body = response.bodyAsText()
            if (!response.status.isSuccess() || body.isBlank()) {
                YtLogger.w(TAG, "iTunes search skipped: status=${response.status}, emptyBody=${body.isBlank()}")
                return emptyList()
            }
            val parsed = json.decodeFromString<AniTunesSearchResponse>(body)
            return parsed.results.filter { it.trackId !in seen }.also {
                it.forEach { r -> seen.add(r.trackId) }
            }
        } catch (_: TimeoutCancellationException) {
            YtLogger.w(TAG, "iTunes search timed out")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            YtLogger.w(TAG, "iTunes search failed (${e::class.simpleName})")
        }
        return emptyList()
    }

    private suspend fun fetchArtistResults(
        artistId: Long,
        seen: MutableSet<Long>,
    ): List<AniTunesSearchResult> {
        try {
            val response =
                withTimeout(10_000.milliseconds) {
                    httpClient.get("https://itunes.apple.com/lookup") {
                        parameter("id", artistId)
                        parameter("entity", "song")
                        parameter("limit", 200)
                        parameter("country", "US")
                    }
                }
            val body = response.bodyAsText()
            if (!response.status.isSuccess() || body.isBlank()) {
                YtLogger.w(TAG, "Artist lookup skipped: status=${response.status}, emptyBody=${body.isBlank()}")
                return emptyList()
            }
            val parsed = json.decodeFromString<AniTunesSearchResponse>(body)
            return parsed.results.filter { it.kind == "song" && it.trackId !in seen }.also {
                it.forEach { r -> seen.add(r.trackId) }
            }
        } catch (_: TimeoutCancellationException) {
            YtLogger.w(TAG, "Artist lookup timed out")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            YtLogger.w(TAG, "Artist lookup failed (${e::class.simpleName})")
        }
        return emptyList()
    }

    private suspend fun resolveArtistId(artistName: String): Long? {
        try {
            val response =
                withTimeout(8_000.milliseconds) {
                    httpClient.get("https://itunes.apple.com/search") {
                        parameter("term", artistName)
                        parameter("entity", "musicArtist")
                        parameter("attribute", "artistTerm")
                        parameter("limit", 3)
                        parameter("country", "US")
                    }
                }
            val body = response.bodyAsText()
            if (!response.status.isSuccess() || body.isBlank()) {
                YtLogger.w(TAG, "Artist ID lookup skipped: status=${response.status}, emptyBody=${body.isBlank()}")
                return null
            }
            val parsed = json.decodeFromString<AniTunesArtistSearchResponse>(body)
            val match =
                parsed.results.firstOrNull {
                    normalizeArtist(it.artistName) == artistName
                }
            return match?.artistId
        } catch (_: TimeoutCancellationException) {
            YtLogger.w(TAG, "Artist ID lookup timed out")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            YtLogger.w(TAG, "Artist ID lookup failed (${e::class.simpleName})")
        }
        return null
    }

    private fun matchesArtist(
        result: AniTunesSearchResult,
        cleanArtist: String,
    ): Boolean = normalizeArtist(result.artistName) == cleanArtist

    private fun matchesTitle(
        result: AniTunesSearchResult,
        cleanTitle: String,
        rawTitle: String,
    ): Boolean {
        val resultClean = cleanTitleText(result.trackName)
        // Exact match after cleaning
        if (resultClean == cleanTitle) return true
        // Also try without cleaning (handles feat. in title etc.)
        if (result.trackName.trim().equals(rawTitle.trim(), ignoreCase = true)) return true
        return false
    }

    private fun albumNamesMatch(
        itunesAlbum: String,
        targetAlbum: String,
    ): Boolean {
        val a = normalizeAlbum(itunesAlbum)
        val b = normalizeAlbum(targetAlbum)
        if (a == b) return true
        // "Part 1", "Part 2", "Part 1.5" etc.
        if (a.startsWith(b) || b.startsWith(a)) return true
        // Normalize and strip release-type suffixes
        val aBase = stripReleaseSuffixes(a)
        val bBase = stripReleaseSuffixes(b)
        if (aBase == bBase) return true
        if (aBase.contains(bBase) || bBase.contains(aBase)) return true
        return false
    }

    private fun cleanTitleText(title: String): String {
        var cleaned = title.trim()
        // Normalize smart quotes to straight quotes
        cleaned = cleaned.replace(smartQuotePattern, "'")
        for (pattern in titleCleanupPatterns) {
            cleaned = cleaned.replace(pattern, "")
        }
        return cleaned.trim().lowercase()
    }

    private fun normalizeArtist(artistName: String): String =
        artistName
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
            .split(",")
            .firstOrNull()
            ?.trim() ?: artistName.trim().lowercase()

    private fun normalizeAlbum(name: String): String =
        name
            .trim()
            .lowercase()
            .replace(smartQuotePattern, "'")
            .replace(Regex("""\s+"""), " ")

    private fun stripReleaseSuffixes(name: String): String {
        var stripped = name
        listOf(
            Regex("""\s*[-–—]\s*single\s*$"""),
            Regex("""\s*\(\s*single\s*\)\s*$"""),
            Regex("""\s*\[\s*single\s*]\s*$"""),
            Regex("""\s*[-–—]\s*ep\s*$"""),
            Regex("""\s*\(\s*ep\s*\)\s*$"""),
            Regex("""\s*\[\s*ep\s*]\s*$"""),
            Regex("""\s*[-–—]\s*deluxe\s*$"""),
            Regex("""\s*\(\s*deluxe edition\s*\)\s*$"""),
            Regex("""\s*\[\s*deluxe edition\s*]\s*$"""),
            Regex("""\s*\(\s*deluxe\s*\)\s*$"""),
            Regex("""\s*\[\s*deluxe\s*]\s*$"""),
            Regex("""\s*\(\s*(part\s*[0-9.]+)\s*\)\s*$""", RegexOption.IGNORE_CASE),
            Regex("""\s*\[\s*(part\s*[0-9.]+)\s*]\s*$""", RegexOption.IGNORE_CASE),
            Regex("""\s*[-–—]\s*(part\s*[0-9.]+)\s*$""", RegexOption.IGNORE_CASE),
            Regex("""\s*\(\s*(chapter\s*[0-9.]+)\s*\)\s*$""", RegexOption.IGNORE_CASE),
            Regex("""\s*\[\s*(chapter\s*[0-9.]+)\s*]\s*$""", RegexOption.IGNORE_CASE),
        ).forEach { regex ->
            stripped = regex.replace(stripped, "")
        }
        return stripped.trim()
    }

    private suspend fun getDevToken(): String? {
        val now = currentTimeSeconds()
        tokenMutex.withLock {
            tokenCache?.let { if (it.expiresAt - now > 300) return it.token }
        }

        try {
            YtLogger.d(TAG, "Fetching Apple Music browse page for dev token...")
            val browseHtml =
                withTimeout(15_000.milliseconds) {
                    httpClient
                        .get("https://music.apple.com/us/browse") {
                            header("User-Agent", UA)
                            header("Accept", "text/html")
                        }.bodyAsText()
                }
            YtLogger.d(TAG, "Browse page fetched: ${browseHtml.length} bytes")

            val bundleRegex = Regex("""/assets/index[^"'\s]*\.js""")
            val bundlePath = bundleRegex.find(browseHtml)?.value
            if (bundlePath == null) {
                YtLogger.w(TAG, "Cannot find JS bundle path in browse HTML")
                return null
            }
            YtLogger.d(TAG, "Found bundle: $bundlePath")

            val jsUrl = "https://music.apple.com$bundlePath"
            val js =
                withTimeout(15_000.milliseconds) {
                    httpClient
                        .get(jsUrl) {
                            header("User-Agent", UA)
                        }.bodyAsText()
                }
            YtLogger.d(TAG, "Bundle JS fetched: ${js.length} bytes")

            val jwtRegex = Regex("""eyJ[A-Za-z0-9_-]{20,}\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+""")
            val jwt = jwtRegex.find(js)?.value
            if (jwt == null) {
                YtLogger.w(TAG, "Cannot extract JWT from JS bundle")
                return null
            }

            var exp = now + 86400
            try {
                val parts = jwt.split('.')
                if (parts.size >= 2) {
                    val payload = json.decodeFromString<TokenPayload>(decodeBase64Url(parts[1]))
                    exp = payload.exp ?: exp
                }
            } catch (e: Exception) {
                YtLogger.w(TAG, "Failed to parse token expiry (${e::class.simpleName})")
            }

            val tc = TokenCache(jwt, exp)
            tokenMutex.withLock { tokenCache = tc }
            YtLogger.d(TAG, "Dev token obtained, expires in ${(exp - now) / 3600}h")
            return jwt
        } catch (_: TimeoutCancellationException) {
            YtLogger.w(TAG, "Dev token fetch timed out")
            return null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.w(TAG, "Failed to get dev token (${e::class.simpleName})")
            return null
        }
    }

    private fun decodeBase64Url(input: String): String {
        val padded =
            input
                .replace('-', '+')
                .replace('_', '/')
                .let { it + "=".repeat((4 - it.length % 4) % 4) }
        return try {
            kotlin.io.encoding.Base64
                .decode(padded)
                .decodeToString()
        } catch (_: Exception) {
            padded
        }
    }

    private suspend fun fetchMotionVideo(
        collectionId: Long,
        token: String,
    ): String? {
        try {
            val response =
                withTimeout(15_000.milliseconds) {
                    httpClient.get("https://amp-api.music.apple.com/v1/catalog/us/albums/$collectionId") {
                        header("Authorization", "Bearer $token")
                        header("Origin", "https://music.apple.com")
                        header("Accept", "application/json")

                        parameter("art[url]", "f")
                        parameter(
                            "extend",
                            "editorialArtwork,editorialVideo,extendedAssetUrls,offers,seoDescription,seoTitle",
                        )
                        parameter("fields[artists]", "name,url")
                        parameter("fields[curators]", "name")
                        parameter("fields[record-labels]", "name,url")
                        parameter("format[resources]", "map")
                        parameter("include", "record-labels,artists")
                        parameter("include[music-videos]", "artists")
                        parameter("include[playlists]", "curator")
                        parameter("include[songs]", "artists,composers,albums")
                        parameter("l", "en-GB")
                        parameter("meta[albums:tracks]", "popularity")
                        parameter("platform", "web")
                        parameter(
                            "views",
                            "appears-on,audio-extras,more-by-artist,other-versions,related-videos,video-extras,you-might-also-like",
                        )
                    }
                }
            val body = response.bodyAsText()
            if (response.status.value == 401) {
                tokenMutex.withLock { tokenCache = null }
                YtLogger.w(TAG, "AMP API 401 - token rejected")
            }
            if (!response.status.value
                    .toString()
                    .startsWith("2")
            ) {
                YtLogger.w(TAG, "AMP API returned ${response.status.value} (body omitted)")
                return null
            }

            val parsed = json.parseToJsonElement(body)

            val attributes =
                parsed.jsonObject["resources"]
                    ?.jsonObject
                    ?.get("albums")
                    ?.jsonObject
                    ?.get(collectionId.toString())
                    ?.jsonObject
                    ?.get("attributes")
                    ?.jsonObject
                    ?: parsed.jsonObject["data"]
                        ?.jsonArray
                        ?.firstOrNull()
                        ?.jsonObject
                        ?.get("attributes")
                        ?.jsonObject

            val ev = attributes?.get("editorialVideo")?.jsonObject
            if (ev == null) {
                YtLogger.d(TAG, "No editorialVideo in AMP response")
                return null
            }

            YtLogger.d(TAG, "editorialVideo keys: ${ev.keys}")

            val preferredKeys =
                listOf("motionSquareVideo1x1", "motionTallVideo3x4", "motionDetailSquare", "motionDetailTall")
            for (key in preferredKeys) {
                val videoUrl =
                    ev[key]
                        ?.jsonObject
                        ?.get("video")
                        ?.jsonPrimitive
                        ?.content
                if (!videoUrl.isNullOrBlank()) {
                    YtLogger.d(TAG, "Found motion video variant: $key")
                    return videoUrl
                }
            }

            for ((key, value) in ev) {
                if (key in preferredKeys) continue
                val videoUrl = value.jsonObject["video"]?.jsonPrimitive?.content
                if (!videoUrl.isNullOrBlank()) {
                    YtLogger.d(TAG, "Found motion video variant: $key (fallback)")
                    return videoUrl
                }
            }

            YtLogger.d(TAG, "No video URLs in editorialVideo")
            return null
        } catch (_: TimeoutCancellationException) {
            YtLogger.w(TAG, "AMP API request timed out")
            return null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.w(TAG, "AMP API error (${e::class.simpleName})")
            return null
        }
    }

    private suspend fun resolveBestVariant(masterUrl: String): String? {
        if (masterUrl.endsWith(".mp4")) return masterUrl
        if (!masterUrl.contains(".m3u8")) return null

        try {
            val playlist =
                withTimeout(10_000.milliseconds) {
                    httpClient.get(masterUrl).bodyAsText()
                }
            val lines = playlist.lines()

            var currentInfo: String? = null
            var bestVariant: String? = null
            var bestPixels = 0L
            val maxRes = maxResolutionForSetting()

            for (line in lines) {
                val trimmed = line.trim()
                if (trimmed.startsWith("#EXT-X-STREAM-INF:")) {
                    currentInfo = trimmed
                } else if (trimmed.startsWith("https://") && trimmed.endsWith(".m3u8") && currentInfo != null) {
                    val resMatch = Regex("""RESOLUTION=(\d+)x(\d+)""").find(currentInfo)
                    if (resMatch != null) {
                        val width = resMatch.groupValues[1].toInt()
                        val height = resMatch.groupValues[2].toInt()
                        val pixels = width * height.toLong()

                        if (pixels in (bestPixels + 1)..maxRes) {
                            bestVariant = trimmed
                            bestPixels = pixels
                        }
                    }
                    currentInfo = null
                }
            }

            if (bestVariant == null) return null

            YtLogger.d(TAG, "Selected HLS variant: $bestVariant")
            return bestVariant
        } catch (_: TimeoutCancellationException) {
            YtLogger.w(TAG, "M3U8 request timed out")
            return null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.w(TAG, "M3U8 parse error (${e::class.simpleName})")
            return null
        }
    }

    private fun maxResolutionForSetting(): Long =
        when (Settings.shared.animatedCoverResolution) {
            AnimatedCoverResolution.LOW_360 -> 360L * 360L
            AnimatedCoverResolution.MEDIUM_720 -> 720L * 720L
            AnimatedCoverResolution.HIGH_1080 -> 1080L * 1080L
            AnimatedCoverResolution.ORIGINAL -> Long.MAX_VALUE
        }

    private fun currentTimeSeconds(): Long = (Clock.System.now().toEpochMilliseconds() / 1000)
}

data class AnimatedCoverResult(
    val url: String,
)

@Serializable
private data class TokenPayload(
    val exp: Long? = null,
)

@Serializable
private data class AniTunesSearchResponse(
    val resultCount: Int = 0,
    val results: List<AniTunesSearchResult> = emptyList(),
)

@Serializable
private data class AniTunesSearchResult(
    val trackName: String = "",
    val artistName: String = "",
    val collectionId: Long? = null,
    val collectionName: String? = null,
    val kind: String = "",
    val trackId: Long = 0,
)

@Serializable
private data class AniTunesArtistSearchResponse(
    val resultCount: Int = 0,
    val results: List<AniTunesArtistResult> = emptyList(),
)

@Serializable
private data class AniTunesArtistResult(
    val artistName: String = "",
    val artistId: Long = 0,
)
