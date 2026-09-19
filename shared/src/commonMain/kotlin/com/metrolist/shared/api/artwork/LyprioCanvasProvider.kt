package com.metrolist.shared.api.artwork

import com.metrolist.shared.api.lyrics.lyprioEndpointOrNull
import com.metrolist.shared.api.lyrics.lyprioRequestSignature
import com.metrolist.shared.network.bodyAsTextLimited
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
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
import kotlin.time.Clock

class LyprioCanvasProvider private constructor(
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
        }
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getCanvases(
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
        videoId: String? = null,
    ): LyprioCanvasUrls {
        val body =
            json.encodeToString(
                LyprioCanvasRequest(
                    title = title,
                    artist = artist,
                    album = album?.takeIf(String::isNotBlank),
                    duration = duration?.takeIf { it > 0 }?.div(1_000),
                    videoId = videoId?.takeIf(String::isNotBlank),
                ),
            )
        val timestamp = nowEpochSeconds().toString()
        val response =
            httpClient.post("$baseUrl$SEARCH_PATH") {
                header("X-Lyprio-Timestamp", timestamp)
                header("X-Lyprio-Signature", lyprioRequestSignature(signingKey, timestamp, body))
                setBody(TextContent(body, ContentType.Application.Json))
            }
        val responseBody = response.bodyAsTextLimited(MAX_RESPONSE_BYTES) ?: error("Lyprio canvas response is too large")
        if (response.status == HttpStatusCode.NotFound) return LyprioCanvasUrls()
        check(response.status == HttpStatusCode.OK) { "Lyprio canvas request failed with ${response.status.value}" }
        val results = json.decodeFromString<LyprioCanvasResponse>(responseBody).results
        return LyprioCanvasUrls(
            spotify = results.firstTrustedUrl("SPOTIFY"),
            appleMusic = results.firstTrustedUrl("APPLE_MUSIC"),
        )
    }

    private fun List<LyprioCanvasResult>.firstTrustedUrl(subprovider: String): String? =
        firstNotNullOfOrNull { result ->
            result.url.takeIf {
                result.subprovider == subprovider && isTrustedCanvasUrl(subprovider, it)
            }
        }

    companion object {
        private const val SEARCH_PATH = "/v1/canvas/search"
        private const val REQUEST_TIMEOUT_MS = 15_000L
        private const val MAX_RESPONSE_BYTES = 256 * 1024

        fun createOrNull(
            httpClient: HttpClient,
            baseUrl: String,
            signingKeyBase64: String,
            allowInsecureHttp: Boolean = false,
            nowEpochSeconds: () -> Long = { Clock.System.now().toEpochMilliseconds() / 1_000 },
        ): LyprioCanvasProvider? {
            val endpoint = lyprioEndpointOrNull(baseUrl, signingKeyBase64, allowInsecureHttp) ?: return null
            return LyprioCanvasProvider(httpClient, endpoint.baseUrl, endpoint.signingKey, nowEpochSeconds)
        }
    }
}

data class LyprioCanvasUrls(
    val spotify: String? = null,
    val appleMusic: String? = null,
)

private fun isTrustedCanvasUrl(
    subprovider: String,
    url: String,
): Boolean {
    val parsed = runCatching { Url(url) }.getOrNull() ?: return false
    if (parsed.protocol != URLProtocol.HTTPS || parsed.user != null || parsed.password != null || parsed.port != 443) return false
    val host = parsed.host.lowercase()
    return when (subprovider) {
        "SPOTIFY" -> {
            host.endsWith(".scdn.co")
        }

        "APPLE_MUSIC" -> {
            host == "itunes.apple.com" ||
                host.endsWith(".apple.com") ||
                host.endsWith(".mzstatic.com") ||
                host.endsWith(".akamaized.net")
        }

        else -> {
            false
        }
    }
}

@Serializable
private data class LyprioCanvasRequest(
    val title: String,
    val artist: String,
    val album: String? = null,
    val duration: Long? = null,
    val videoId: String? = null,
)

@Serializable
private data class LyprioCanvasResponse(
    val results: List<LyprioCanvasResult> = emptyList(),
)

@Serializable
private data class LyprioCanvasResult(
    val subprovider: String,
    val url: String,
)
