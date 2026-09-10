package com.metrolist.shared.api.lyrics

import com.metrolist.shared.deviceconnect.DeviceCrypto
import com.metrolist.shared.model.LyricsProvider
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
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.time.Clock

class LyricsAvailabilityClient private constructor(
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

    suspend fun unavailableProviders(
        videoId: String,
        providers: List<LyricsProvider>,
    ): Set<LyricsProvider> {
        if (providers.isEmpty()) return emptySet()
        return try {
            val requested = providers.distinct()
            val body = json.encodeToString(AvailabilityQuery(videoId, requested.map { it.name }))
            request(QUERY_PATH, body)
                ?.takeIf { it.status == HttpStatusCode.OK }
                ?.bodyAsTextLimited(MAX_RESPONSE_BYTES)
                ?.let { response -> runCatching { json.decodeFromString<AvailabilityResponse>(response) }.getOrNull() }
                ?.providers
                .orEmpty()
                .asSequence()
                .filterNot { it.hasLyrics }
                .mapNotNull { result -> requested.find { it.name == result.provider } }
                .toSet()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            emptySet()
        }
    }

    suspend fun report(
        videoId: String,
        results: Map<LyricsProvider, Boolean>,
    ) {
        if (results.isEmpty()) return
        val body =
            json.encodeToString(
                AvailabilityReport(
                    videoId = videoId,
                    results = results.map { (provider, hasLyrics) -> ProviderAvailability(provider.name, hasLyrics) },
                ),
            )
        request(REPORT_PATH, body)
    }

    private suspend fun request(
        path: String,
        body: String,
    ) = try {
        val timestamp = nowEpochSeconds().toString()
        val signature =
            DeviceCrypto
                .hmacSha256(signingKey, "$timestamp\n$body".encodeToByteArray())
                .joinToString("") { byte -> (byte.toInt() and 0xff).toString(16).padStart(2, '0') }
        httpClient.post("$baseUrl$path") {
            header("X-Lyprio-Timestamp", timestamp)
            header("X-Lyprio-Signature", signature)
            setBody(TextContent(body, ContentType.Application.Json))
        }
    } catch (error: CancellationException) {
        throw error
    } catch (_: Exception) {
        null
    }

    companion object {
        private const val QUERY_PATH = "/v1/availability/query"
        private const val REPORT_PATH = "/v1/availability/report"
        private const val REQUEST_TIMEOUT_MS = 3_000L
        private const val MAX_RESPONSE_BYTES = 16 * 1024

        @OptIn(ExperimentalEncodingApi::class)
        fun createOrNull(
            httpClient: HttpClient,
            baseUrl: String,
            signingKeyBase64: String,
            nowEpochSeconds: () -> Long = { Clock.System.now().toEpochMilliseconds() / 1_000 },
        ): LyricsAvailabilityClient? {
            val normalizedUrl = baseUrl.trimEnd('/')
            val parsed = runCatching { Url(normalizedUrl) }.getOrNull() ?: return null
            if (parsed.protocol != URLProtocol.HTTPS || parsed.host.isBlank() || parsed.port != 443 || parsed.user != null ||
                parsed.password != null
            ) {
                return null
            }
            val key = runCatching { Base64.Default.decode(signingKeyBase64) }.getOrNull()?.takeIf { it.size == 32 } ?: return null
            return LyricsAvailabilityClient(httpClient, normalizedUrl, key, nowEpochSeconds)
        }
    }
}

@Serializable
private data class AvailabilityQuery(
    val videoId: String,
    val providers: List<String>,
)

@Serializable
private data class AvailabilityReport(
    val videoId: String,
    val results: List<ProviderAvailability>,
)

@Serializable
private data class AvailabilityResponse(
    val providers: List<ProviderAvailability> = emptyList(),
)

@Serializable
private data class ProviderAvailability(
    val provider: String,
    val hasLyrics: Boolean,
)
