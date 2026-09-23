package com.metrolist.shared.api.lyrics

import com.metrolist.shared.api.parseRetryAfter
import com.metrolist.shared.deviceconnect.DeviceCrypto
import com.metrolist.shared.network.bodyAsTextLimited
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.content.TextContent
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.random.Random
import kotlin.time.Clock

class LyprioLyricsProvider private constructor(
    httpClient: HttpClient,
    private val baseUrl: String,
    private val signingKey: ByteArray,
    private val nowEpochSeconds: () -> Long,
    private val delayMillis: suspend (Long) -> Unit,
    private val nextJitterMs: () -> Long,
) {
    private val httpClient =
        HttpClient(httpClient.engine) {
            expectSuccess = false
            followRedirects = false
            install(HttpTimeout) {
                requestTimeoutMillis = REQUEST_TIMEOUT_MS
                connectTimeoutMillis = REQUEST_TIMEOUT_MS
                socketTimeoutMillis = REQUEST_TIMEOUT_MS
            }
            install(ContentEncoding) {
                gzip()
            }
        }
    private val json = Json { ignoreUnknownKeys = true }
    private var v2UnsupportedUntil: Long? = null

    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
        videoId: String? = null,
    ): String? = requestLyrics(title, artist, duration, album, videoId, allSources = false).firstOrNull()

    suspend fun getLyricsResults(
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
        videoId: String? = null,
    ): List<String> = requestLyrics(title, artist, duration, album, videoId, allSources = true)

    private suspend fun requestLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String?,
        videoId: String?,
        allSources: Boolean,
    ): List<String> {
        val request =
            LyprioLyricsRequest(
                title = title,
                artist = artist,
                album = album?.takeIf { it.isNotBlank() },
                duration = duration?.takeIf { it > 0 }?.div(1_000),
                videoId = videoId?.takeIf { it.isNotBlank() },
                allSources = allSources,
            )
        val body = json.encodeToString(request)
        return withTimeout(SEARCH_TIMEOUT_MS) {
            if (isV2Unsupported()) return@withTimeout requestV1Fallback(body, request, title, artist)
            requestV2(body, request, title, artist)
        }
    }

    private fun isV2Unsupported(): Boolean {
        val until = v2UnsupportedUntil ?: return false
        if (nowEpochSeconds() < until) return true
        v2UnsupportedUntil = null
        return false
    }

    private suspend fun requestV2(
        body: String,
        request: LyprioLyricsRequest,
        title: String,
        artist: String,
    ): List<String> {
        var retries = 0
        var totalWaitMs = 0L
        while (true) {
            val response = sendRequest(V2_SEARCH_PATH, body)
            val protocol = response.headers[PROTOCOL_HEADER]
            if ((response.status == HttpStatusCode.NotFound && protocol == null) ||
                response.status == HttpStatusCode.MethodNotAllowed
            ) {
                rememberV2Unsupported()
                return requestV1Fallback(body, request, title, artist)
            }
            check(protocol == PROTOCOL_VERSION) { "Lyprio returned an invalid protocol marker" }
            v2UnsupportedUntil = null

            val responseBody = response.bodyAsTextLimited(MAX_RESPONSE_BYTES) ?: error("Lyprio response is too large")
            val payload = json.decodeFromString<LyprioLyricsResponse>(responseBody)
            val responseStatus = checkNotNull(payload.status) { "Lyprio response has no status" }
            checkNotNull(payload.complete) { "Lyprio response has no completion state" }

            when (response.status) {
                HttpStatusCode.OK -> {
                    check(responseStatus == "ready") { "Lyprio returned an invalid ready response" }
                    val results = payload.toMlxResults(title, artist)
                    check(results.isNotEmpty()) { "Lyprio returned no usable lyrics" }
                    return results
                }

                HttpStatusCode.NotFound -> {
                    check(responseStatus == "not_found" && payload.complete) { "Lyprio returned an invalid miss response" }
                    check(payload.results.isEmpty()) { "Lyprio returned results with a miss status" }
                    return emptyList()
                }

                HttpStatusCode.Accepted, HttpStatusCode.TooManyRequests, HttpStatusCode.ServiceUnavailable -> {
                    val pending = response.status == HttpStatusCode.Accepted
                    check(
                        if (pending) {
                            responseStatus == "pending" && !payload.complete
                        } else {
                            responseStatus == "unavailable" && !payload.complete
                        },
                    ) { "Lyprio returned an invalid temporary response" }
                    check(retries < MAX_RETRIES) { "Lyprio retry limit reached" }
                    val waitMs = retryDelayMs(payload.retryAfterMs, response.headers[HttpHeaders.RetryAfter])
                    check(waitMs <= MAX_TOTAL_WAIT_MS - totalWaitMs) { "Lyprio retry delay exceeds the wait budget" }
                    delayMillis(waitMs)
                    totalWaitMs += waitMs
                    retries++
                }

                else -> {
                    error("Lyprio request failed with ${response.status.value}")
                }
            }
        }
    }

    private fun retryDelayMs(
        retryAfterMs: Long?,
        retryAfterHeader: String?,
    ): Long {
        val headerDelay =
            retryAfterHeader?.trim()?.let { value ->
                val seconds = value.toLongOrNull()
                when {
                    seconds != null -> {
                        check(seconds >= 0) { "Lyprio returned an invalid Retry-After" }
                        check(seconds <= Long.MAX_VALUE / 1_000) { "Lyprio Retry-After is too large" }
                        seconds * 1_000
                    }

                    value.isNotEmpty() && value.all { it in '0'..'9' } -> {
                        error("Lyprio Retry-After is too large")
                    }

                    else -> {
                        parseRetryAfter(value)
                    }
                }
            }
        val bodyDelay = retryAfterMs?.also { check(it >= 0) { "Lyprio returned an invalid retryAfterMs" } }
        val baseDelay = listOfNotNull(headerDelay, bodyDelay).maxOrNull() ?: error("Lyprio omitted its retry delay")
        val jitter = nextJitterMs()
        check(jitter in 1..MAX_JITTER_MS) { "Lyprio retry jitter is invalid" }
        check(baseDelay <= MAX_TOTAL_WAIT_MS - jitter) { "Lyprio retry delay exceeds the wait budget" }
        return baseDelay + jitter
    }

    private fun rememberV2Unsupported() {
        val now = nowEpochSeconds()
        v2UnsupportedUntil = if (now > Long.MAX_VALUE - UNSUPPORTED_TTL_SECONDS) Long.MAX_VALUE else now + UNSUPPORTED_TTL_SECONDS
    }

    private suspend fun requestV1Fallback(
        body: String,
        request: LyprioLyricsRequest,
        title: String,
        artist: String,
    ): List<String> {
        val results = requestV1(body, title, artist)
        if (request.allSources || results.isNotEmpty()) return results
        return requestV1(json.encodeToString(request.copy(allSources = true)), title, artist)
    }

    private suspend fun requestV1(
        body: String,
        title: String,
        artist: String,
    ): List<String> {
        val response = sendRequest(V1_SEARCH_PATH, body, useClientRomanization = true)
        val responseBody = response.bodyAsTextLimited(MAX_RESPONSE_BYTES) ?: error("Lyprio response is too large")
        if (response.status == HttpStatusCode.NotFound) return emptyList()
        check(response.status == HttpStatusCode.OK) { "Lyprio request failed with ${response.status.value}" }
        return json.decodeFromString<LyprioLyricsResponse>(responseBody).toMlxResults(title, artist)
    }

    private suspend fun sendRequest(
        path: String,
        body: String,
        useClientRomanization: Boolean = false,
    ): HttpResponse {
        val timestamp = nowEpochSeconds().toString()
        return httpClient.post("$baseUrl$path") {
            header("X-Lyprio-Timestamp", timestamp)
            header("X-Lyprio-Signature", lyprioRequestSignature(signingKey, timestamp, body))
            if (useClientRomanization) header(ROMANIZATION_HEADER, CLIENT_ROMANIZATION)
            setBody(TextContent(body, ContentType.Application.Json))
        }
    }

    private fun LyprioLyricsResponse.toMlxResults(
        title: String,
        artist: String,
    ): List<String> =
        results
            .sortedByDescending { it.syncQuality() }
            .mapNotNull { result -> result.toMlx(title, artist) }

    private fun LyprioLyricsResult.syncQuality(): Int =
        when (syncType.lowercase().replace('_', '-')) {
            "word", "words", "word-synced", "word-synchronized" -> 2
            "line", "lines", "line-synced", "line-synchronized" -> 1
            else -> 0
        }

    private fun LyprioLyricsResult.toMlx(
        title: String,
        artist: String,
    ): String? {
        val content = lyrics.takeIf { it.isNotBlank() } ?: return null
        return when (format.lowercase()) {
            "mlx" -> {
                content.takeIf(MlxParser::isMlxFormat)
            }

            "ttml" -> {
                parseTtmlToMlx(content, title, artist, "Lyprio").takeIf { it.isNotBlank() }
            }

            "lrc" -> {
                if (syncQuality() == 2) {
                    enhancedLrcToMlx(content, title, artist, "Lyprio") ?: lrcToMlx(content, title, artist)
                } else {
                    lrcToMlx(content, title, artist)
                }
            }

            "plain" -> {
                MlxBuilder()
                    .meta("Lyprio")
                    .song(title = title, artist = artist)
                    .apply { content.lineSequence().filter { it.isNotBlank() }.forEach { unsyncedLine(it.trimEnd()) } }
                    .build()
            }

            else -> {
                null
            }
        }
    }

    companion object {
        private const val V2_SEARCH_PATH = "/v2/lyrics/search"
        private const val V1_SEARCH_PATH = "/v1/lyrics/search"
        private const val PROTOCOL_HEADER = "X-Lyprio-Protocol"
        private const val PROTOCOL_VERSION = "2"
        private const val ROMANIZATION_HEADER = "X-Lyprio-Romanization"
        private const val CLIENT_ROMANIZATION = "client"
        private const val REQUEST_TIMEOUT_MS = 25_000L
        internal const val SEARCH_TIMEOUT_MS = 50_000L
        private const val MAX_RESPONSE_BYTES = 8 * 1024 * 1024
        private const val MAX_RETRIES = 5

        // ponytail: 20s polling wait ceiling, raise only with a larger repository lookup budget.
        private const val MAX_TOTAL_WAIT_MS = 20_000L
        private const val MAX_JITTER_MS = 1_000L
        private const val UNSUPPORTED_TTL_SECONDS = 600L

        fun createOrNull(
            httpClient: HttpClient,
            baseUrl: String,
            signingKeyBase64: String,
            allowInsecureHttp: Boolean = false,
            nowEpochSeconds: () -> Long = { Clock.System.now().toEpochMilliseconds() / 1_000 },
            delayMillis: suspend (Long) -> Unit = { delay(it) },
            nextJitterMs: () -> Long = { Random.nextLong(1, MAX_JITTER_MS + 1) },
        ): LyprioLyricsProvider? {
            val endpoint = lyprioEndpointOrNull(baseUrl, signingKeyBase64, allowInsecureHttp) ?: return null
            return LyprioLyricsProvider(
                httpClient,
                endpoint.baseUrl,
                endpoint.signingKey,
                nowEpochSeconds,
                delayMillis,
                nextJitterMs,
            )
        }
    }
}

internal data class LyprioEndpoint(
    val baseUrl: String,
    val signingKey: ByteArray,
)

@OptIn(ExperimentalEncodingApi::class)
internal fun lyprioEndpointOrNull(
    baseUrl: String,
    signingKeyBase64: String,
    allowInsecureHttp: Boolean,
): LyprioEndpoint? {
    val normalizedUrl = baseUrl.trimEnd('/')
    val parsed = runCatching { Url(normalizedUrl) }.getOrNull() ?: return null
    val validProtocol =
        parsed.protocol == URLProtocol.HTTPS ||
            (allowInsecureHttp && parsed.protocol == URLProtocol.HTTP)
    if (!validProtocol || parsed.host.isBlank() || parsed.user != null || parsed.password != null ||
        (parsed.protocol == URLProtocol.HTTPS && parsed.port != 443)
    ) {
        return null
    }
    val key =
        runCatching { Base64.decode(signingKeyBase64) }
            .getOrNull()
            ?.takeIf { it.size == 32 }
            ?: return null
    return LyprioEndpoint(normalizedUrl, key)
}

internal fun lyprioRequestSignature(
    signingKey: ByteArray,
    timestamp: String,
    body: String,
): String =
    DeviceCrypto
        .hmacSha256(signingKey, "$timestamp\n$body".encodeToByteArray())
        .joinToString("") { byte -> (byte.toInt() and 0xff).toString(16).padStart(2, '0') }

@Serializable
private data class LyprioLyricsRequest(
    val title: String,
    val artist: String,
    val album: String? = null,
    val duration: Long? = null,
    val videoId: String? = null,
    val allSources: Boolean = false,
)

@Serializable
private data class LyprioLyricsResponse(
    val results: List<LyprioLyricsResult> = emptyList(),
    val status: String? = null,
    val complete: Boolean? = null,
    val retryAfterMs: Long? = null,
)

@Serializable
private data class LyprioLyricsResult(
    val subprovider: String,
    val format: String,
    val syncType: String,
    val lyrics: String,
)
