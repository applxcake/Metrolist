package com.metrolist.shared.api.lastfm

import com.metrolist.shared.api.ScrobbleApiException
import com.metrolist.shared.api.ScrobbleFailureDisposition
import com.metrolist.shared.api.parseRetryAfter
import com.metrolist.shared.api.scrobbleStatusDisposition
import com.metrolist.shared.network.bodyAsTextLimited
import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.HttpClient
import io.ktor.client.request.forms.submitForm
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.Parameters
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.security.MessageDigest

@Serializable
data class LastFmSession(
    val name: String = "",
    val key: String = "",
    val subscriber: Int = 0,
)

@Serializable
data class LastFmAuthResponse(
    val session: LastFmSession? = null,
    val error: Int? = null,
    val message: String? = null,
)

@Serializable
data class LastFmUserImage(
    @SerialName("#text") val url: String = "",
)

@Serializable
data class LastFmUserInfo(
    val name: String = "",
    val image: List<LastFmUserImage> = emptyList(),
)

@Serializable
private data class LastFmUserInfoResponse(
    val user: LastFmUserInfo = LastFmUserInfo(),
)

@Serializable
data class LastFmTopArtist(
    val name: String = "",
    val playcount: String? = null,
    val listeners: String? = null,
    val url: String = "",
    val image: List<LastFmUserImage> = emptyList(),
    @SerialName("@attr")
    val attr: LastFmRankAttr? = null,
)

@Serializable
data class LastFmRankAttr(
    val rank: String = "",
)

@Serializable
data class LastFmTopTrack(
    val name: String = "",
    val playcount: String? = null,
    val listeners: String? = null,
    val url: String = "",
    val image: List<LastFmUserImage> = emptyList(),
    val artist: LastFmTrackArtist? = null,
    @SerialName("@attr")
    val attr: LastFmRankAttr? = null,
)

@Serializable
data class LastFmTrackArtist(
    val name: String = "",
)

@Serializable
data class LastFmObsession(
    val artist: String = "",
    val track: String = "",
    val imageUrl: String? = null,
)

@Serializable
data class LastFmFriend(
    val name: String = "",
    val realname: String = "",
    val url: String = "",
    val image: List<LastFmUserImage> = emptyList(),
)

@Serializable
data class LastFmRecentTrack(
    val name: String = "",
    val url: String = "",
    val artist: JsonElement? = null,
    val image: List<LastFmUserImage> = emptyList(),
    val album: JsonElement? = null,
    val date: LastFmTrackDate? = null,
    @SerialName("@attr")
    val attr: LastFmNowPlayingAttr? = null,
)

@Serializable
data class LastFmTrackDate(
    val uts: String = "",
)

@Serializable
data class LastFmNowPlayingAttr(
    val nowplaying: String = "",
)

fun LastFmRecentTrack.artistName(): String? =
    when (val artistJson = artist) {
        is JsonObject -> artistJson["#text"]?.jsonPrimitive?.contentOrNull
        is JsonPrimitive -> artistJson.contentOrNull
        else -> null
    }

// Largest user avatar (300x300) without upscaling to the full-resolution ar0 variant,
// which is heavy to download and unnecessary for small UI avatars.
fun List<LastFmUserImage>.largestAvatar(): String? =
    lastOrNull { !it.url.contains(LASTFM_PLACEHOLDER_HASH) }
        ?.url
        ?.takeIf { it.isNotBlank() }

fun List<LastFmUserImage>.largest(): String? =
    lastOrNull { !it.url.contains(LASTFM_PLACEHOLDER_HASH) }
        ?.url
        ?.takeIf { it.isNotBlank() }
        ?.let { toFullResolution(it) }

const val LASTFM_PLACEHOLDER_HASH = "2a96cbd8b46e442fc41c2b86b821562f"

fun toFullResolution(url: String): String = url.replace(Regex("i/u/[a-zA-Z0-9]+/"), "i/u/ar0/")

object LastFM {
    private const val MAX_SCRAPED_HTML_BYTES = 2 * 1_024 * 1_024
    private const val MAX_SCRAPED_MATCHES = 100
    private const val TAG = "LastFM"
    private var apiKey: String = ""
    private var secret: String = ""
    var sessionKey: String? = null

    private val json =
        Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            isLenient = true
        }

    fun initialize(
        apiKey: String,
        secret: String,
    ) {
        if (apiKey.isNotBlank()) this.apiKey = apiKey
        if (secret.isNotBlank()) this.secret = secret
    }

    fun apiKeyConfigured(): Boolean = apiKey.isNotBlank()

    suspend fun getUserInfo(
        httpClient: HttpClient,
        username: String,
        apiKey: String,
    ): Result<LastFmUserInfo> =
        catchingApi {
            val response =
                httpClient.get("https://ws.audioscrobbler.com/2.0/") {
                    parameter("method", "user.getinfo")
                    parameter("user", username)
                    parameter("api_key", apiKey)
                    parameter("format", "json")
                }
            val payload = validateResponse(response.status.value, response.bodyAsText())
            json.decodeFromJsonElement<LastFmUserInfoResponse>(payload).user
        }

    private fun generateSignature(params: Map<String, String>): String {
        val signature = params.toSortedMap().entries.joinToString("") { it.key + it.value } + secret
        return MessageDigest.getInstance("MD5").digest(signature.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }

    suspend fun getMobileSession(
        httpClient: HttpClient,
        username: String,
        password: String,
    ): Result<LastFmAuthResponse> =
        catchingApi {
            if (apiKey.isBlank() || secret.isBlank()) {
                throw ScrobbleApiException(
                    "Last.fm API key or secret is missing. Please configure LASTFM_API_KEY and LASTFM_SECRET in local.properties or gradle.properties.",
                    ScrobbleFailureDisposition.PERMANENT,
                )
            }
            val params =
                mutableMapOf(
                    "method" to "auth.getMobileSession",
                    "username" to username,
                    "password" to password,
                    "api_key" to apiKey,
                )
            val apiSig = generateSignature(params)

            val response =
                httpClient.submitForm(
                    url = "https://ws.audioscrobbler.com/2.0/",
                    formParameters =
                        Parameters.build {
                            params.forEach { (k, v) -> append(k, v) }
                            append("api_sig", apiSig)
                            append("format", "json")
                        },
                )

            val jsonElement = validateResponse(response.status.value, response.bodyAsText())

            try {
                json.decodeFromJsonElement<LastFmAuthResponse>(jsonElement).also {
                    check(
                        it.session != null && it.session.key.isNotBlank() && it.session.name.isNotBlank(),
                    ) { "Last.fm returned an invalid session" }
                }
            } catch (e: Exception) {
                throw Exception("Failed to parse Last.fm success response: ${e.message}")
            }
        }

    suspend fun updateNowPlaying(
        httpClient: HttpClient,
        artist: String,
        track: String,
        album: String? = null,
        albumArtist: String? = null,
        duration: Long? = null,
        session: String? = sessionKey,
    ): Result<Unit> =
        catchingApi {
            val sk = session ?: throw ScrobbleApiException("No Last.fm session", ScrobbleFailureDisposition.AUTHENTICATION)
            val params =
                mutableMapOf(
                    "method" to "track.updateNowPlaying",
                    "artist" to artist,
                    "track" to track,
                    "api_key" to apiKey,
                    "sk" to sk,
                )
            album?.let { params["album"] = it }
            albumArtist?.let { params["albumArtist"] = it }
            duration?.let { params["duration"] = it.toString() }
            val apiSig = generateSignature(params)

            signedPost(httpClient, params, apiSig)
        }

    suspend fun scrobble(
        httpClient: HttpClient,
        artist: String,
        track: String,
        timestamp: Long,
        album: String? = null,
        albumArtist: String? = null,
        duration: Long? = null,
        session: String? = sessionKey,
    ): Result<Unit> =
        catchingApi {
            val sk = session ?: throw ScrobbleApiException("No Last.fm session", ScrobbleFailureDisposition.AUTHENTICATION)
            val params =
                mutableMapOf(
                    "method" to "track.scrobble",
                    "artist" to artist,
                    "track" to track,
                    "timestamp" to timestamp.toString(),
                    "api_key" to apiKey,
                    "sk" to sk,
                    "chosenByUser" to "1",
                )
            album?.let { params["album"] = it }
            albumArtist?.let { params["albumArtist"] = it }
            duration?.let { params["duration"] = it.toString() }
            val apiSig = generateSignature(params)

            val response = signedPost(httpClient, params, apiSig)
            val accepted =
                response["scrobbles"]
                    ?.jsonObject
                    ?.get("@attr")
                    ?.jsonObject
                    ?.get("accepted")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?.toIntOrNull()
            if (accepted == null || accepted <= 0) {
                throw ScrobbleApiException("Last.fm did not accept the scrobble", retryable = false)
            }
        }

    suspend fun love(
        httpClient: HttpClient,
        artist: String,
        track: String,
        love: Boolean = true,
        session: String? = sessionKey,
    ): Result<Unit> =
        catchingApi {
            val sk = session ?: throw ScrobbleApiException("No Last.fm session", ScrobbleFailureDisposition.AUTHENTICATION)
            val params =
                mutableMapOf(
                    "method" to if (love) "track.love" else "track.unlove",
                    "artist" to artist,
                    "track" to track,
                    "api_key" to apiKey,
                    "sk" to sk,
                )
            val apiSig = generateSignature(params)

            signedPost(httpClient, params, apiSig)
        }

    private suspend fun signedPost(
        httpClient: HttpClient,
        params: Map<String, String>,
        apiSig: String,
    ): JsonObject {
        if (apiKey.isBlank() || secret.isBlank()) {
            throw ScrobbleApiException(
                "Last.fm API key or secret is missing. Please configure LASTFM_API_KEY and LASTFM_SECRET in local.properties or gradle.properties.",
                ScrobbleFailureDisposition.PERMANENT,
            )
        }
        val response =
            httpClient.submitForm(
                url = "https://ws.audioscrobbler.com/2.0/",
                formParameters =
                    Parameters.build {
                        params.forEach { (key, value) -> append(key, value) }
                        append("api_sig", apiSig)
                        append("format", "json")
                    },
            )
        return validateResponse(
            response.status.value,
            response.bodyAsText(),
            response.headers[io.ktor.http.HttpHeaders.RetryAfter],
        ).jsonObject
    }

    private fun validateResponse(
        statusCode: Int,
        body: String,
        retryAfter: String? = null,
    ) = runCatching { json.parseToJsonElement(body) }
        .getOrElse {
            throw ScrobbleApiException(
                "Last.fm returned an invalid response (HTTP $statusCode)",
                disposition = scrobbleStatusDisposition(statusCode),
                statusCode = statusCode,
                retryAfterMs = parseRetryAfter(retryAfter),
            )
        }.also { element ->
            if (element is JsonObject && element.containsKey("error")) {
                val message = element["message"]?.jsonPrimitive?.contentOrNull ?: "Unknown Last.fm error"
                val code = element["error"]?.jsonPrimitive?.intOrNull ?: 0
                val disposition =
                    when (code) {
                        4, 9, 14 -> ScrobbleFailureDisposition.AUTHENTICATION
                        10 -> ScrobbleFailureDisposition.PERMANENT
                        11, 16, 29 -> ScrobbleFailureDisposition.RETRY
                        else -> ScrobbleFailureDisposition.PERMANENT
                    }
                throw ScrobbleApiException(
                    "Last.fm error ($code): $message",
                    disposition,
                    statusCode,
                    parseRetryAfter(retryAfter),
                )
            }
            if (statusCode !in 200..299) {
                throw ScrobbleApiException(
                    "Last.fm request failed (HTTP $statusCode)",
                    disposition = scrobbleStatusDisposition(statusCode),
                    statusCode = statusCode,
                    retryAfterMs = parseRetryAfter(retryAfter),
                )
            }
        }

    private suspend inline fun <T> catchingApi(crossinline block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Result.failure(error)
        }

    suspend fun getRecentTracks(
        httpClient: HttpClient,
        user: String,
        limit: Int = 50,
    ): Result<JsonObject> =
        runCatching {
            val response =
                httpClient.get("https://ws.audioscrobbler.com/2.0/") {
                    parameter("method", "user.getRecentTracks")
                    parameter("user", user)
                    parameter("api_key", apiKey)
                    parameter("limit", limit)
                    parameter("format", "json")
                    parameter("extended", 1)
                }
            val body = response.bodyAsText()
            json.parseToJsonElement(body).jsonObject["recenttracks"]?.jsonObject
                ?: throw Exception("No recent tracks found")
        }

    // Returns the friend's currently scrobbling track (nowplaying=true) or their most
    // recent scrobble (date.uts), or null when the friend has no scrobbles.
    suspend fun getRecentTrack(
        httpClient: HttpClient,
        user: String,
    ): Result<LastFmRecentTrack?> =
        catchingApi {
            val response =
                httpClient.get("https://ws.audioscrobbler.com/2.0/") {
                    parameter("method", "user.getRecentTracks")
                    parameter("user", user)
                    parameter("api_key", apiKey)
                    parameter("limit", 1)
                    parameter("format", "json")
                }
            val payload = validateResponse(response.status.value, response.bodyAsText())
            val trackJson =
                (payload.jsonObject["recenttracks"] as? JsonObject)?.get("track")
                    ?: return@catchingApi null
            val element =
                when (trackJson) {
                    is JsonArray -> trackJson.firstOrNull()
                    is JsonObject -> trackJson
                    else -> null
                } ?: return@catchingApi null
            json.decodeFromJsonElement<LastFmRecentTrack>(element)
        }

    suspend fun getFriends(
        httpClient: HttpClient,
        user: String,
        limit: Int = 50,
    ): Result<List<LastFmFriend>> =
        catchingApi {
            if (apiKey.isBlank()) {
                throw ScrobbleApiException(
                    "Last.fm API key is missing. Please configure LASTFM_API_KEY.",
                    ScrobbleFailureDisposition.PERMANENT,
                )
            }
            val response =
                httpClient.get("https://ws.audioscrobbler.com/2.0/") {
                    parameter("method", "user.getFriends")
                    parameter("user", user)
                    parameter("api_key", apiKey)
                    parameter("limit", limit)
                    parameter("format", "json")
                }
            val payload = validateResponse(response.status.value, response.bodyAsText())
            val friendsJson =
                payload.jsonObject["friends"]?.jsonObject
                    ?: throw ScrobbleApiException("Last.fm returned no friends data", retryable = false)
            val usersJson = friendsJson["user"] ?: return@catchingApi emptyList()
            val userElements =
                when (usersJson) {
                    is JsonArray -> usersJson.toList()
                    is JsonObject -> listOf(usersJson)
                    else -> emptyList()
                }
            userElements.mapNotNull { userJson ->
                runCatching { json.decodeFromJsonElement<LastFmFriend>(userJson) }.getOrNull()
            }
        }

    suspend fun getArtistInfo(
        httpClient: HttpClient,
        artist: String,
    ): JsonObject? =
        try {
            val response =
                httpClient.get("https://ws.audioscrobbler.com/2.0/") {
                    parameter("method", "artist.getInfo")
                    parameter("artist", artist)
                    parameter("api_key", apiKey)
                    parameter("format", "json")
                }
            val body = response.bodyAsText()
            val parsed = json.parseToJsonElement(body).jsonObject
            // Check for API error
            if (parsed.containsKey("error")) {
                return null
            }
            parsed["artist"]?.jsonObject
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }

    suspend fun getArtistPhotos(
        httpClient: HttpClient,
        artist: String,
    ): List<String> =
        try {
            val encodedArtist = artist.trim().replace(" ", "+")
            val url = "https://www.last.fm/music/$encodedArtist/+images"
            val response =
                httpClient.get(url) {
                    headers.append("User-Agent", "Mozilla/5.0 (X11; Linux x86_64; rv:109.0) Gecko/20100101 Firefox/115.0")
                }
            val html = response.bodyAsText()

            var photoUrls = extractGalleryPhotos(html)

            // If no gallery images found on /+images, try main page
            if (photoUrls.isEmpty()) {
                val mainUrl = "https://www.last.fm/music/$encodedArtist"
                val mainResponse =
                    httpClient.get(mainUrl) {
                        headers.append("User-Agent", "Mozilla/5.0 (X11; Linux x86_64; rv:109.0) Gecko/20100101 Firefox/115.0")
                    }
                val mainHtml = mainResponse.bodyAsText()
                photoUrls = extractGalleryPhotos(mainHtml)
            }

            // If still no gallery images found, try the artist header/avatar area
            if (photoUrls.isEmpty()) {
                val fullResUrl = Regex("i/u/[a-zA-Z0-9]+/")
                Regex(
                    """<div[^>]*class="[^"]*header-metadata[^"]*"[^>]*>.*?<img[^>]*src="([^"]*lastfm(?:-img)?\.freetls\.fastly\.net/i/u/[^"]+)"[^>]*>""",
                    RegexOption.DOT_MATCHES_ALL,
                ).findAll(html).forEach { match ->
                    photoUrls = photoUrls + match.groupValues[1].replace(fullResUrl, "i/u/ar0/")
                }
            }

            photoUrls.distinct()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }

    internal fun extractGalleryPhotos(html: String): List<String> {
        val photoUrls = mutableListOf<String>()
        val fullResUrl = Regex("i/u/[a-zA-Z0-9]+/")

        // Target image-list-item gallery sections with original full resolution (ar0)
        Regex(
            """<li[^>]*class="[^"]*image-list-item[^"]*"[^>]*>.*?<img[^>]*src="([^"]*lastfm(?:-img)?\.freetls\.fastly\.net/i/u/[^"]+)"[^>]*>""",
            RegexOption.DOT_MATCHES_ALL,
        ).findAll(html).forEach { match ->
            photoUrls.add(match.groupValues[1].replace(fullResUrl, "i/u/ar0/"))
        }

        // Fallback: any Last.fm image URLs
        if (photoUrls.isEmpty()) {
            Regex("""https://lastfm(?:-img)?\.freetls\.fastly\.net/i/u/[a-zA-Z0-9]+/[a-zA-Z0-9]+\.(jpg|png|webp|jpeg)""")
                .findAll(html)
                .take(5)
                .forEach { match ->
                    photoUrls.add(match.value.replace(fullResUrl, "i/u/ar0/"))
                }
        }

        return photoUrls.distinct()
    }

    data class ScrapedArtistPage(
        val bio: String? = null,
        val tags: List<String> = emptyList(),
        val listeners: String? = null,
        val scrobbles: String? = null,
        val avatarUrl: String? = null,
        val galleryPhotos: List<String> = emptyList(),
    )

    data class ArtistAudience(
        val genres: List<String> = emptyList(),
        val listeners: String? = null,
    )

    fun parseArtistAudience(
        info: JsonObject?,
        scraped: ScrapedArtistPage? = null,
    ): ArtistAudience =
        ArtistAudience(
            genres =
                info
                    ?.get("tags")
                    ?.jsonObject
                    ?.get("tag")
                    ?.jsonArray
                    ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }
                    .orEmpty()
                    .ifEmpty { scraped?.tags.orEmpty() },
            listeners =
                info
                    ?.get("stats")
                    ?.jsonObject
                    ?.get("listeners")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?: scraped?.listeners,
        )

    suspend fun scrapeArtistPage(
        httpClient: HttpClient,
        artist: String,
    ): ScrapedArtistPage =
        try {
            val url = "https://www.last.fm/music/${artist.replace(" ", "+")}"
            val response =
                httpClient.get(url) {
                    headers.append("User-Agent", "Mozilla/5.0 (X11; Linux x86_64; rv:109.0) Gecko/20100101 Firefox/115.0")
                }
            val html = response.bodyAsTextLimited(MAX_SCRAPED_HTML_BYTES) ?: return ScrapedArtistPage()

            if (html.length < 10000 || html.contains("Rate Limited")) {
                return ScrapedArtistPage()
            }

            // Bio from truncate-4-lines section
            val bio =
                html
                    .let { page ->
                        Regex("""truncate-4-lines[^>]*>(.*?)</(?:p|div)""", RegexOption.DOT_MATCHES_ALL)
                            .find(page)
                            ?.groupValues
                            ?.get(1)
                    }?.let { raw ->
                        raw
                            .replace(Regex("<[^>]+>"), "")
                            .replace(Regex("\\s*read more\\s*$", RegexOption.IGNORE_CASE), "")
                            .replace(Regex("\\s*…\\s*$"), "")
                            .replace("&amp;", "&")
                            .replace("&#x27;", "'")
                            .replace("&quot;", "\"")
                            .trim()
                            .ifBlank { null }
                    }
            // Listeners and scrobbles from header-metadata-tnew items
            val metadataItems =
                Regex(
                    """header-metadata-tnew-title[^>]*>\s*(\w+)\s*</h4.*?intabbr[^"]*"\s*title="([^"]+)""",
                    RegexOption.DOT_MATCHES_ALL,
                ).findAll(html).take(MAX_SCRAPED_MATCHES).associate { match ->
                    match.groupValues[1].lowercase() to match.groupValues[2]
                }
            val listeners = metadataItems["listeners"]
            val scrobbles = metadataItems["scrobbles"]

            // Tags from /tag/ links
            val tags =
                Regex("""href="/tag/([^"]+)"""")
                    .findAll(html)
                    .map { it.groupValues[1].replace("+", " ") }
                    .distinct()
                    .take(MAX_SCRAPED_MATCHES)
                    .toList()

            // Avatar image
            val avatar =
                Regex("""<img[^>]*src="([^"]*avatar[^"]+)" """)
                    .find(html)
                    ?.groupValues
                    ?.get(1)
                    ?.replace(Regex("""\d+s/"""), "300x300/")

            // Gallery photos via shared helper
            val galleryPhotos = extractGalleryPhotos(html)

            ScrapedArtistPage(
                bio = bio,
                tags = tags,
                listeners = listeners,
                scrobbles = scrobbles,
                avatarUrl = avatar,
                galleryPhotos = galleryPhotos,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            ScrapedArtistPage()
        }

    suspend fun getTopArtists(
        httpClient: HttpClient,
        user: String,
        period: String = "7day",
        limit: Int = 10,
    ): Result<List<LastFmTopArtist>> =
        runCatching {
            val response =
                httpClient.get("https://ws.audioscrobbler.com/2.0/") {
                    parameter("method", "user.getTopArtists")
                    parameter("user", user)
                    parameter("api_key", apiKey)
                    parameter("period", period)
                    parameter("limit", limit)
                    parameter("format", "json")
                }
            val payload = validateResponse(response.status.value, response.bodyAsText())
            payload.jsonObject["topartists"]?.jsonObject?.get("artist")
                ?: throw Exception("No top artists found")
            json.decodeFromJsonElement<List<LastFmTopArtist>>(
                payload.jsonObject["topartists"]!!.jsonObject["artist"]!!,
            )
        }

    suspend fun getTopTracks(
        httpClient: HttpClient,
        user: String,
        period: String = "7day",
        limit: Int = 10,
    ): Result<List<LastFmTopTrack>> =
        runCatching {
            val response =
                httpClient.get("https://ws.audioscrobbler.com/2.0/") {
                    parameter("method", "user.getTopTracks")
                    parameter("user", user)
                    parameter("api_key", apiKey)
                    parameter("period", period)
                    parameter("limit", limit)
                    parameter("format", "json")
                }
            val payload = validateResponse(response.status.value, response.bodyAsText())
            json.decodeFromJsonElement<List<LastFmTopTrack>>(
                payload.jsonObject["toptracks"]!!.jsonObject["track"]!!,
            )
        }

    suspend fun getSimilarArtists(
        httpClient: HttpClient,
        artist: String,
        limit: Int = 8,
    ): Result<List<LastFmTopArtist>> =
        runCatching {
            val response =
                httpClient.get("https://ws.audioscrobbler.com/2.0/") {
                    parameter("method", "artist.getSimilar")
                    parameter("artist", artist)
                    parameter("api_key", apiKey)
                    parameter("limit", limit)
                    parameter("format", "json")
                }
            val payload = validateResponse(response.status.value, response.bodyAsText())
            json.decodeFromJsonElement<List<LastFmTopArtist>>(
                payload.jsonObject["similarartists"]!!.jsonObject["artist"]!!,
            )
        }

    suspend fun getObsession(
        httpClient: HttpClient,
        user: String,
    ): LastFmObsession? =
        try {
            val url = "https://www.last.fm/user/$user"
            val response =
                httpClient.get(url) {
                    headers.append("User-Agent", "Mozilla/5.0 (X11; Linux x86_64; rv:109.0) Gecko/20100101 Firefox/115.0")
                }
            if (response.status.value !in 200..299) {
                YtLogger.w(TAG, "obsession fetch for $user returned HTTP ${response.status.value}")
                return null
            }
            val html = response.bodyAsText()

            if (html.length < 10000 || html.contains("Rate Limited")) return null

            val trackName =
                Regex("""data-analytics-action="ObsessionTrackName"[^>]*>\s*([^<]+)\s*<""")
                    .find(html)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.trim() ?: return null
            val artistName =
                Regex("""data-analytics-action="ObsessionArtistName"[^>]*>\s*([^<]+)\s*<""")
                    .find(html)
                    ?.groupValues
                    ?.getOrNull(1)
                    ?.trim() ?: return null
            val imageUrl =
                Regex("""<img[^>]*class="[^"]*obsession-artist-image[^"]*"[^>]*src="([^"]+)""")
                    .find(html)
                    ?.groupValues
                    ?.getOrNull(1)

            LastFmObsession(artist = artistName, track = trackName, imageUrl = imageUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
}
