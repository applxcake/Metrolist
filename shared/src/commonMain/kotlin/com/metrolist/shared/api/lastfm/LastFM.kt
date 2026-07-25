package com.metrolist.shared.api.lastfm

import com.metrolist.shared.api.ScrobbleApiException
import com.metrolist.shared.api.ScrobbleFailureDisposition
import com.metrolist.shared.api.parseRetryAfter
import com.metrolist.shared.api.scrobbleStatusDisposition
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
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.intOrNull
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

object LastFM {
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
        return MessageDigest.getInstance("MD5").digest(signature.toByteArray()).joinToString("") { "%02x".format(it) }
    }

    suspend fun getMobileSession(
        httpClient: HttpClient,
        username: String,
        password: String,
    ): Result<LastFmAuthResponse> =
        catchingApi {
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
                    check(!it.session?.key.isNullOrBlank() && !it.session.name.isNullOrBlank()) { "Last.fm returned an invalid session" }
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

    suspend fun getArtistInfo(
        httpClient: HttpClient,
        artist: String,
    ): JsonObject? =
        try {
            println("LastFM-API: getArtistInfo('$artist') apiKey=${apiKey.take(4)}...")
            val response =
                httpClient.get("https://ws.audioscrobbler.com/2.0/") {
                    parameter("method", "artist.getInfo")
                    parameter("artist", artist)
                    parameter("api_key", apiKey)
                    parameter("format", "json")
                }
            val body = response.bodyAsText()
            println("LastFM-API: getArtistInfo status=${response.status}, body length=${body.length}, first 200: ${body.take(200)}")
            val parsed = json.parseToJsonElement(body).jsonObject
            // Check for API error
            if (parsed.containsKey("error")) {
                println("LastFM-API: getArtistInfo ERROR: error=${parsed["error"]}, message=${parsed["message"]}")
                return null
            }
            parsed["artist"]?.jsonObject
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            println("LastFM-API: getArtistInfo EXCEPTION: ${e.message}")
            null
        }

    suspend fun getArtistPhotos(
        httpClient: HttpClient,
        artist: String,
    ): List<String> =
        try {
            val url = "https://www.last.fm/music/${artist.replace(" ", "+")}/+images"
            println("LastFM-API: getArtistPhotos('$artist') URL=$url")
            val response = httpClient.get(url)
            val html = response.bodyAsText()
            println("LastFM-API: getArtistPhotos status=${response.status}, html length=${html.length}")
            if (html.length < 1000) {
                println("LastFM-API: getArtistPhotos short HTML (may be rate limited): ${html.take(500)}")
            }

            var photoUrls = extractGalleryPhotos(html)

            // If no gallery images found, try the artist header/avatar area
            if (photoUrls.isEmpty()) {
                val fullResUrl = Regex("i/u/[a-zA-Z0-9]+/")
                Regex(
                    """<div[^>]*class="[^"]*header-metadata[^"]*"[^>]*>.*?<img[^>]*src="([^"]*lastfm\.freetls\.fastly\.net/i/u/[^"]+)"[^>]*>""",
                    RegexOption.DOT_MATCHES_ALL,
                ).findAll(html).forEach { match ->
                    photoUrls = photoUrls + match.groupValues[1].replace(fullResUrl, "i/u/ar0/")
                }
                println("LastFM-API: getArtistPhotos header pattern found ${photoUrls.size} photos")
            }

            println("LastFM-API: getArtistPhotos final result: ${photoUrls.distinct().size} photos")
            photoUrls.distinct()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            println("LastFM-API: getArtistPhotos EXCEPTION: ${e.message}")
            emptyList()
        }

    private fun extractGalleryPhotos(html: String): List<String> {
        val photoUrls = mutableListOf<String>()
        val fullResUrl = Regex("i/u/[a-zA-Z0-9]+/")

        // Target image-list-item gallery sections
        Regex(
            """<li[^>]*class="[^"]*image-list-item[^"]*"[^>]*>.*?<img[^>]*src="([^"]*lastfm\.freetls\.fastly\.net/i/u/[^"]+)"[^>]*>""",
            RegexOption.DOT_MATCHES_ALL,
        ).findAll(html).forEach { match ->
            photoUrls.add(match.groupValues[1].replace(fullResUrl, "i/u/ar0/"))
        }

        // Fallback: any Last.fm image URLs
        if (photoUrls.isEmpty()) {
            Regex("""https://lastfm\.freetls\.fastly\.net/i/u/[a-zA-Z0-9]+/[a-zA-Z0-9]+\.(jpg|png|webp|jpeg)""")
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

    suspend fun scrapeArtistPage(
        httpClient: HttpClient,
        artist: String,
    ): ScrapedArtistPage =
        try {
            val url = "https://www.last.fm/music/${artist.replace(" ", "+")}"
            println("LastFM-API: scrapeArtistPage('$artist') URL=$url")
            val response = httpClient.get(url) {
                headers.append("User-Agent", "Mozilla/5.0 (X11; Linux x86_64; rv:109.0) Gecko/20100101 Firefox/115.0")
            }
            val html = response.bodyAsText()
            println("LastFM-API: scrapeArtistPage status=${response.status}, html length=${html.length}")

            if (html.length < 10000 || html.contains("Rate Limited")) {
                println("LastFM-API: scrapeArtistPage page too short or rate limited")
                return ScrapedArtistPage()
            }

            // Bio from truncate-4-lines section
            val bio = html
                .let { page ->
                    Regex("""truncate-4-lines[^>]*>(.*?)</(?:p|div)""", RegexOption.DOT_MATCHES_ALL)
                        .find(page)
                        ?.groupValues?.get(1)
                }
                ?.let { raw ->
                    raw.replace(Regex("<[^>]+>"), "")
                        .replace(Regex("\\s*read more\\s*$", RegexOption.IGNORE_CASE), "")
                        .replace(Regex("\\s*…\\s*$"), "")
                        .replace("&amp;", "&")
                        .replace("&#x27;", "'")
                        .replace("&quot;", "\"")
                        .trim()
                        .ifBlank { null }
                }
            println("LastFM-API: scrapeArtistPage bio length=${bio?.length ?: 0}")

            // Listeners and scrobbles from header-metadata-tnew items
            val metadataItems = Regex(
                """header-metadata-tnew-title[^>]*>\s*(\w+)\s*</h4.*?intabbr[^"]*"\s*title="([^"]+)""",
                RegexOption.DOT_MATCHES_ALL,
            ).findAll(html).associate { match ->
                match.groupValues[1].lowercase() to match.groupValues[2]
            }
            val listeners = metadataItems["listeners"]
            val scrobbles = metadataItems["scrobbles"]
            println("LastFM-API: scrapeArtistPage listeners=$listeners, scrobbles=$scrobbles")

            // Tags from /tag/ links
            val tags = Regex("""href="/tag/([^"]+)"""")
                .findAll(html)
                .map { it.groupValues[1].replace("+", " ") }
                .distinct()
                .toList()
            println("LastFM-API: scrapeArtistPage tags=$tags")

            // Avatar image
            val avatar = Regex("""<img[^>]*src="([^"]*avatar[^"]+)" """)
                .find(html)
                ?.groupValues?.get(1)
                ?.replace(Regex("""\d+s/"""), "300x300/")
            println("LastFM-API: scrapeArtistPage avatar=$avatar")

            // Gallery photos via shared helper
            val galleryPhotos = extractGalleryPhotos(html)
            println("LastFM-API: scrapeArtistPage gallery=${galleryPhotos.size} photos")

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
        } catch (e: Exception) {
            println("LastFM-API: scrapeArtistPage EXCEPTION: ${e.message}")
            ScrapedArtistPage()
        }
}
