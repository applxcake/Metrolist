package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.cipher.RemotePlayerConfigStore
import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.youtube.extraction.models.PlayerConfig
import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlin.time.Clock

class YtConfigParserImpl(
    private val httpClient: HttpClient,
    private val innerTube: InnerTube,
    private val remotePlayerConfigStore: RemotePlayerConfigStore,
) : YtConfigParser {
    companion object {
        private const val TAG = "YtConfigParser"
        private const val CONFIG_PAGE_TIMEOUT_MS = 10_000L
        private const val PLAYER_JS_TIMESTAMP_TIMEOUT_MS = 8_000L
    }

    override suspend fun fetchConfig(
        videoId: String,
        useLoginCookies: Boolean,
    ): PlayerConfig =
        fetchConfigPage(
            videoId = videoId,
            useLoginCookies = useLoginCookies,
            pageUrl = "https://www.youtube.com/watch?v=$videoId&bpctr=9999999999&has_verified=1",
            pageKind = "watch",
        )

    override suspend fun fetchEmbeddedConfig(
        videoId: String,
        useLoginCookies: Boolean,
    ): PlayerConfig =
        fetchConfigPage(
            videoId = videoId,
            useLoginCookies = useLoginCookies,
            pageUrl = "https://www.youtube.com/embed/$videoId?html5=1",
            pageKind = "embed",
            referer = "https://www.reddit.com/",
        )

    private suspend fun fetchConfigPage(
        videoId: String,
        useLoginCookies: Boolean,
        pageUrl: String,
        pageKind: String,
        referer: String? = null,
    ): PlayerConfig {
        val startTime = Clock.System.now().toEpochMilliseconds()
        val c = innerTube.cookie?.trim().orEmpty()
        val attachCookie = useLoginCookies && c.isNotEmpty()
        YtLogger.d(
            TAG,
            "fetchConfig start page=$pageKind videoId=$videoId useLoginCookies=$useLoginCookies attachCookie=$attachCookie",
        )
        val html =
            httpClient
                .get(pageUrl) {
                    header(HttpHeaders.UserAgent, YouTubeClient.USER_AGENT_WEB)
                    header(HttpHeaders.Accept, "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    referer?.let { header("Referer", it) }
                    if (attachCookie) {
                        header(HttpHeaders.Cookie, c)
                    }
                    header(
                        HttpHeaders.AcceptLanguage,
                        "${innerTube.locale.hl}-${innerTube.locale.gl},${innerTube.locale.hl};q=0.9",
                    )
                    timeout {
                        requestTimeoutMillis = CONFIG_PAGE_TIMEOUT_MS
                        connectTimeoutMillis = CONFIG_PAGE_TIMEOUT_MS
                        socketTimeoutMillis = CONFIG_PAGE_TIMEOUT_MS
                    }
                }.bodyAsText()

        val playerUrl =
            extractPlayerUrl(html)
                ?: fetchIframePlayerUrl()
                ?: error("Unable to parse YouTube player JS URL from $pageKind page for videoId=$videoId")
        val sts = extractSignatureTimestamp(html)
        val visitorData = extractVisitorData(html)
        val resolvedSts =
            sts
                ?: remoteSignatureTimestamp(playerUrl)
                ?: fetchPlayerSignatureTimestamp(playerUrl)
        val clientVersion = extractClientVersion(html)
        val encryptedHostFlags = if (pageKind == "embed") extractEncryptedHostFlags(html) else null

        val elapsed = Clock.System.now().toEpochMilliseconds() - startTime
        YtLogger.d(
            TAG,
            "fetchConfig parsed page=$pageKind videoId=$videoId htmlSize=${html.length} " +
                "hasSts=${resolvedSts != null} hasVisitorData=${!visitorData.isNullOrBlank()} " +
                "hasEncryptedHostFlags=${!encryptedHostFlags.isNullOrBlank()} elapsed=${elapsed}ms",
        )

        return PlayerConfig(
            playerUrl = playerUrl,
            signatureTimestamp = resolvedSts,
            visitorData = visitorData,
            clientVersion = clientVersion,
            encryptedHostFlags = encryptedHostFlags,
        )
    }

    private suspend fun remoteSignatureTimestamp(playerUrl: String): Int? {
        val remote = remotePlayerConfigStore.getSignatureTimestamp(playerUrl)
        if (remote != null) {
            YtLogger.d(TAG, "fetchConfig resolved signatureTimestamp from remote player config: $remote")
        }
        return remote
    }

    private suspend fun fetchPlayerSignatureTimestamp(playerUrl: String): Int? =
        try {
            val playerJs =
                httpClient
                    .get(playerUrl) {
                        header(HttpHeaders.UserAgent, YouTubeClient.USER_AGENT_WEB)
                        timeout {
                            requestTimeoutMillis = PLAYER_JS_TIMESTAMP_TIMEOUT_MS
                            connectTimeoutMillis = PLAYER_JS_TIMESTAMP_TIMEOUT_MS
                            socketTimeoutMillis = PLAYER_JS_TIMESTAMP_TIMEOUT_MS
                        }
                    }.bodyAsText()
            extractSignatureTimestamp(playerJs)?.also { timestamp ->
                YtLogger.d(TAG, "fetchConfig resolved signatureTimestamp from player JS: $timestamp")
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            YtLogger.d(TAG, "fetchConfig player JS timestamp unavailable: ${error.message}")
            null
        }

    private suspend fun fetchIframePlayerUrl(): String? =
        try {
            val iframeApi =
                httpClient
                    .get("https://www.youtube.com/iframe_api") {
                        header(HttpHeaders.UserAgent, YouTubeClient.USER_AGENT_WEB)
                        timeout {
                            requestTimeoutMillis = PLAYER_JS_TIMESTAMP_TIMEOUT_MS
                            connectTimeoutMillis = PLAYER_JS_TIMESTAMP_TIMEOUT_MS
                            socketTimeoutMillis = PLAYER_JS_TIMESTAMP_TIMEOUT_MS
                        }
                    }.bodyAsText()
            val playerId = extractPlayerId(iframeApi) ?: return null
            "https://www.youtube.com/s/player/$playerId/player_ias.vflset/en_GB/base.js"
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }

    internal fun extractPlayerUrl(html: String): String? {
        val normalized = html.replace("\\/", "/").replace("\\u0026", "&")
        val patterns =
            listOf(
                Regex("\"PLAYER_JS_URL\":\"([^\"]+)\""),
                Regex("\"jsUrl\":\"([^\"]+)\""),
                Regex("(/s/player/[^\"'\\\\]+/base\\.js[^\"'\\\\]*)"),
            )
        for (pattern in patterns) {
            pattern.find(normalized)?.groups?.get(1)?.value?.let { path ->
                val absolutePath = if (path.startsWith('/')) path else "/$path"
                return if (path.startsWith("http")) path else "https://www.youtube.com$absolutePath"
            }
        }
        return null
    }

    internal fun extractPlayerId(script: String): String? =
        Regex("/s/player/([a-zA-Z0-9_-]+)/")
            .find(script.replace("\\/", "/"))
            ?.groupValues
            ?.getOrNull(1)

    internal fun extractSignatureTimestamp(html: String): Int? {
        val patterns =
            listOf(
                Regex("(?:signatureTimestamp|sts)\\s*:\\s*([0-9]{5})"),
                Regex("\"STS\":\\s*([0-9]{5})"),
            )
        for (pattern in patterns) {
            pattern
                .find(html)
                ?.groups
                ?.get(1)
                ?.value
                ?.toIntOrNull()
                ?.let { return it }
        }
        return null
    }

    private fun extractVisitorData(html: String): String? {
        Regex("\"visitorData\"\\s*:\\s*\"([^\"]+)\"")
            .find(html)
            ?.groups
            ?.get(1)
            ?.value
            ?.let { return it }
        return null
    }

    internal fun extractClientVersion(html: String): String? =
        Regex("\"INNERTUBE_CLIENT_VERSION\"\\s*:\\s*\"([^\"]+)\"")
            .find(html)
            ?.groupValues
            ?.getOrNull(1)

    internal fun extractEncryptedHostFlags(html: String): String? =
        Regex("\"encryptedHostFlags\"\\s*:\\s*\"([^\"]+)\"")
            .find(html)
            ?.groupValues
            ?.getOrNull(1)
}
