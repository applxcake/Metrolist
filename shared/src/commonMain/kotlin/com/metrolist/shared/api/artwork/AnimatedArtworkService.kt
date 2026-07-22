package com.metrolist.shared.api.artwork

import com.metrolist.shared.api.sanitizeUrl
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
            for ((key, value) in obj) {
                cache[key] =
                    when (value) {
                        is JsonNull -> null
                        is JsonPrimitive -> value.content.ifBlank { null }
                        else -> null
                    }
            }
            YtLogger.d(TAG, "Loaded ${cache.size} entries from disk cache")
        } catch (e: Exception) {
            YtLogger.e(TAG, "Failed to load animated cover cache: ${e.message}", e)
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
            YtLogger.e(TAG, "Failed to save animated cover cache: ${e.message}", e)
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
                    YtLogger.d(TAG, "Cache hit: $cacheKey → ${sanitizeUrl(url)}")
                    return AnimatedCoverResult(url = url)
                }
                return null
            }
        }

        try {
            YtLogger.d(TAG, "Fetching animated cover for \"$title\" — $artist (album=$album)")

            val collectionId = resolveCollectionId(title, artist, album)
            if (collectionId == null) {
                YtLogger.d(TAG, "[FAIL] No collection ID for \"$title\" — $artist")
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
                YtLogger.d(TAG, "[FAIL] No motion video for collection $collectionId")
                cacheAndSave(cacheKey, null)
                return null
            }

            val mp4Url = resolveBestVariant(motionVideo)
            if (mp4Url != null) {
                YtLogger.d(TAG, "[OK] Resolved animated cover: ${sanitizeUrl(mp4Url)}")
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
            YtLogger.w(TAG, "Fetch failed for \"$title\" — $artist: ${e.message}")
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
            YtLogger.d(TAG, "iTunes search (album): \"$albumQuery\"")
            fetchSearchResults(albumQuery, seen).forEach { r ->
                allResults.add(r to "album")
            }
        }

        // Strategy 2: search by artist + title
        val titleQuery = "$artist $cleanTitle"
        YtLogger.d(TAG, "iTunes search (title): \"$titleQuery\"")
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
                YtLogger.d(TAG, "Artist lookup: id=$artistId")
                fetchArtistResults(artistId, seen).forEach { r ->
                    if (matchesArtist(r, cleanArtist)) {
                        allResults.add(r to "artist_lookup")
                    }
                }
            }
        }

        if (allResults.isEmpty()) {
            YtLogger.d(TAG, "No iTunes results for \"$title\" — $artist")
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
                    "Resolved via album: \"${albumMatch.first.trackName}\" [${albumMatch.first.collectionName}] → ${albumMatch.first.collectionId}",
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
                "Resolved via title: \"${bestMatch.first.trackName}\" [${bestMatch.first.collectionName}] → ${bestMatch.first.collectionId}",
            )
            return bestMatch.first.collectionId
        }

        // Last resort: any artist match with a collectionId
        val anyMatch = artistMatches.firstOrNull { (r, _) -> r.collectionId != null }
        if (anyMatch != null) {
            YtLogger.d(
                TAG,
                "Resolved via fallback: \"${anyMatch.first.trackName}\" [${anyMatch.first.collectionName}] → ${anyMatch.first.collectionId}",
            )
            return anyMatch.first.collectionId
        }

        YtLogger.d(TAG, "No match found for \"$title\" — $artist (${artistMatches.size} artist matches)")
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
                YtLogger.w(TAG, "iTunes search skipped for \"$query\": status=${response.status}, emptyBody=${body.isBlank()}")
                return emptyList()
            }
            val parsed = json.decodeFromString<AniTunesSearchResponse>(body)
            return parsed.results.filter { it.trackId !in seen }.also {
                it.forEach { r -> seen.add(r.trackId) }
            }
        } catch (e: TimeoutCancellationException) {
            YtLogger.w(TAG, "iTunes search timed out for \"$query\": ${e.message}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            YtLogger.w(TAG, "iTunes search failed for \"$query\": ${e.message}")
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
                YtLogger.w(TAG, "Artist lookup skipped for $artistId: status=${response.status}, emptyBody=${body.isBlank()}")
                return emptyList()
            }
            val parsed = json.decodeFromString<AniTunesSearchResponse>(body)
            return parsed.results.filter { it.kind == "song" && it.trackId !in seen }.also {
                it.forEach { r -> seen.add(r.trackId) }
            }
        } catch (e: TimeoutCancellationException) {
            YtLogger.w(TAG, "Artist lookup timed out for $artistId: ${e.message}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            YtLogger.w(TAG, "Artist lookup failed for $artistId: ${e.message}")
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
                YtLogger.w(TAG, "Artist ID lookup skipped for \"$artistName\": status=${response.status}, emptyBody=${body.isBlank()}")
                return null
            }
            val parsed = json.decodeFromString<AniTunesArtistSearchResponse>(body)
            val match =
                parsed.results.firstOrNull {
                    normalizeArtist(it.artistName) == artistName
                }
            return match?.artistId
        } catch (e: TimeoutCancellationException) {
            YtLogger.w(TAG, "Artist ID lookup timed out: ${e.message}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            currentCoroutineContext().ensureActive()
            YtLogger.w(TAG, "Artist ID lookup failed: ${e.message}")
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
                YtLogger.w(TAG, "Failed to parse token expiry: ${e.message}")
            }

            val tc = TokenCache(jwt, exp)
            tokenMutex.withLock { tokenCache = tc }
            YtLogger.d(TAG, "Dev token obtained, expires in ${(exp - now) / 3600}h")
            return jwt
        } catch (e: TimeoutCancellationException) {
            YtLogger.w(TAG, "Dev token fetch timed out: ${e.message}")
            return null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.w(TAG, "Failed to get dev token: ${e.message}")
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
        val url = "https://amp-api.music.apple.com/v1/catalog/us/albums/$collectionId?extend=editorialVideo"
        try {
            val response =
                withTimeout(10_000.milliseconds) {
                    httpClient.get(url) {
                        header("Authorization", "Bearer $token")
                        header("Origin", "https://music.apple.com")
                        header("Accept", "application/json")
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
            val ev =
                parsed.jsonObject["data"]
                    ?.jsonArray
                    ?.firstOrNull()
                    ?.jsonObject
                    ?.get("attributes")
                    ?.jsonObject
                    ?.get("editorialVideo")
                    ?.jsonObject

            if (ev == null) {
                YtLogger.d(TAG, "No editorialVideo in AMP response for collection $collectionId")
                return null
            }

            YtLogger.d(TAG, "editorialVideo keys: ${ev.keys}")
            for ((key, value) in ev) {
                val videoUrl = value.jsonObject["video"]?.jsonPrimitive?.content
                if (!videoUrl.isNullOrBlank()) {
                    YtLogger.d(TAG, "Found motion video: $key → ${sanitizeUrl(videoUrl)}")
                    return videoUrl
                }
            }
            YtLogger.d(TAG, "No video URLs in editorialVideo for collection $collectionId")
            return null
        } catch (e: TimeoutCancellationException) {
            YtLogger.w(TAG, "AMP API request timed out: ${e.message}")
            return null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.w(TAG, "AMP API error: ${e.message}")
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
            var bestMp4: String? = null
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
                            val mp4 =
                                if (trimmed.contains("_-.m3u8")) {
                                    trimmed.replace("_-.m3u8", "_-.mp4")
                                } else {
                                    trimmed.replace(".m3u8", "-.mp4")
                                }
                            bestMp4 = mp4
                            bestPixels = pixels
                        }
                    }
                    currentInfo = null
                }
            }

            return bestMp4
        } catch (e: TimeoutCancellationException) {
            YtLogger.w(TAG, "M3U8 request timed out after 10s: ${e.message}")
            return null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.w(TAG, "M3U8 parse error: ${e.message}")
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
