package com.metrolist.shared.api.lyrics

import com.metrolist.shared.deviceconnect.DeviceCrypto
import com.metrolist.shared.network.bodyAsTextLimited
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.compression.ContentEncoding
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import io.ktor.http.content.TextContent
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.time.Clock

class LyprioLyricsProvider private constructor(
    httpClient: HttpClient,
    private val baseUrl: String,
    private val signingKey: ByteArray,
    private val nowEpochSeconds: () -> Long,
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

    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
        videoId: String? = null,
    ): String? =
        requestLyrics(title, artist, duration, album, videoId, allSources = false).firstOrNull()
            ?: requestLyrics(title, artist, duration, album, videoId, allSources = true).firstOrNull()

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
        val body =
            json.encodeToString(
                LyprioLyricsRequest(
                    title = title,
                    artist = artist,
                    album = album?.takeIf { it.isNotBlank() },
                    duration = duration?.takeIf { it > 0 }?.div(1_000),
                    videoId = videoId?.takeIf { it.isNotBlank() },
                    allSources = allSources,
                ),
            )
        val timestamp = nowEpochSeconds().toString()
        val response =
            httpClient.post("$baseUrl$SEARCH_PATH") {
                header("X-Lyprio-Timestamp", timestamp)
                header("X-Lyprio-Signature", lyprioRequestSignature(signingKey, timestamp, body))
                setBody(TextContent(body, ContentType.Application.Json))
            }
        val responseBody = response.bodyAsTextLimited(MAX_RESPONSE_BYTES) ?: error("Lyprio response is too large")
        if (response.status == HttpStatusCode.NotFound) return emptyList()
        check(response.status == HttpStatusCode.OK) { "Lyprio request failed with ${response.status.value}" }
        return json
            .decodeFromString<LyprioLyricsResponse>(responseBody)
            .results
            .sortedByDescending { it.syncQuality() }
            .mapNotNull { result -> result.toMlx(title, artist) }
    }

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
        private const val SEARCH_PATH = "/v1/lyrics/search"
        private const val REQUEST_TIMEOUT_MS = 25_000L
        internal const val SEARCH_TIMEOUT_MS = REQUEST_TIMEOUT_MS * 2
        private const val MAX_RESPONSE_BYTES = 8 * 1024 * 1024

        fun createOrNull(
            httpClient: HttpClient,
            baseUrl: String,
            signingKeyBase64: String,
            allowInsecureHttp: Boolean = false,
            nowEpochSeconds: () -> Long = { Clock.System.now().toEpochMilliseconds() / 1_000 },
        ): LyprioLyricsProvider? {
            val endpoint = lyprioEndpointOrNull(baseUrl, signingKeyBase64, allowInsecureHttp) ?: return null
            return LyprioLyricsProvider(httpClient, endpoint.baseUrl, endpoint.signingKey, nowEpochSeconds)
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
)

@Serializable
private data class LyprioLyricsResult(
    val subprovider: String,
    val format: String,
    val syncType: String,
    val lyrics: String,
)
