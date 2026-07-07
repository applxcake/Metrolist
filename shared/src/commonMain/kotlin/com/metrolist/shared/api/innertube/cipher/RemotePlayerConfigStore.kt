package com.metrolist.shared.api.innertube.cipher

import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.plugins.timeout
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.time.Clock

class RemotePlayerConfigStore(
    private val httpClient: HttpClient,
) {
    companion object {
        private const val TAG = "RemotePlayerConfigStore"
        private const val REFRESH_TTL_MS = 6 * 60 * 60 * 1000L
        private const val FARADAY_REQUEST_TIMEOUT_MS = 2_000L
        private const val MAX_SIGNATURE_TIMESTAMP_CACHE_ENTRIES = 16
        private const val REMOTE_URL = "https://raw.githubusercontent.com/MetrolistGroup/Metrolist/main/app/src/main/assets/player_configs.json"
        private const val OKHTTP_USER_AGENT = "okhttp/5.4.0"
    }

    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    @Volatile
    private var configs: Map<String, RemotePlayerConfigParser.HardcodedPlayerConfig> = emptyMap()

    private val faradaySignatureTimestamps = LinkedHashMap<String, CachedSignatureTimestamp>()

    private data class CachedSignatureTimestamp(
        val value: Int?,
        val fetchedAtMs: Long,
    )

    suspend fun refreshIfStale() {
        val now = Clock.System.now().toEpochMilliseconds()
        if (Settings.shared.playerConfigRemoteJson.isNotBlank() && now - Settings.shared.playerConfigRemoteFetchedAt < REFRESH_TTL_MS) {
            mutex.withLock { ensureLoadedFromCache() }
            return
        }
        refresh()
    }

    suspend fun refresh() {
        val body =
            try {
                httpClient.get(REMOTE_URL) {
                    header(HttpHeaders.UserAgent, OKHTTP_USER_AGENT)
                    header(HttpHeaders.Accept, "application/json")
                }.bodyAsText()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                YtLogger.w(TAG, "Remote player config refresh failed: ${e.message}")
                null
            }

        mutex.withLock {
            if (body == null) {
                ensureLoadedFromCache()
                return
            }
            when (val result = RemotePlayerConfigParser.parse(body)) {
                is RemotePlayerConfigParser.ParseResult.Success -> {
                    configs = result.configs
                    Settings.shared.playerConfigRemoteJson = body
                    Settings.shared.playerConfigRemoteFetchedAt = Clock.System.now().toEpochMilliseconds()
                    YtLogger.d(TAG, "Remote player configs applied (${result.configs.size} entries)")
                }
                is RemotePlayerConfigParser.ParseResult.Failure -> {
                    YtLogger.w(TAG, "Remote player configs rejected: ${result.reason}")
                    ensureLoadedFromCache()
                }
            }
        }
    }

    suspend fun getSignatureTimestamp(playerUrl: String): Int? {
        val hash = RemotePlayerConfigParser.extractPlayerHash(playerUrl) ?: return null
        val faradayTimestamp = getFaradaySignatureTimestamp(hash)
        if (faradayTimestamp != null) return faradayTimestamp
        refreshIfStale()
        return configs[hash]?.signatureTimestamp
    }

    fun knownHashes(): Set<String> = configs.keys

    private fun ensureLoadedFromCache() {
        if (configs.isNotEmpty()) return
        val cached = Settings.shared.playerConfigRemoteJson
        if (cached.isBlank()) return
        when (val result = RemotePlayerConfigParser.parse(cached)) {
            is RemotePlayerConfigParser.ParseResult.Success -> configs = result.configs
            is RemotePlayerConfigParser.ParseResult.Failure -> YtLogger.w(TAG, "Cached remote player configs rejected: ${result.reason}")
        }
    }

    private suspend fun getFaradaySignatureTimestamp(playerHash: String): Int? {
        if (!Settings.shared.githubNTransformEnabled) return null
        val now = Clock.System.now().toEpochMilliseconds()
        mutex.withLock {
            faradaySignatureTimestamps.remove(playerHash)
                ?.takeIf { now - it.fetchedAtMs < REFRESH_TTL_MS }
                ?.let {
                    faradaySignatureTimestamps[playerHash] = it
                    return it.value
                }
        }
        val configUrl = Settings.shared.githubNTransformConfigUrl.urlForPlayerHash(playerHash) ?: return null
        for (url in configUrls(configUrl)) {
            val value = fetchFaradaySignatureTimestamp(url, playerHash)
            if (value != null) {
                mutex.withLock {
                    putFaradaySignatureTimestampLocked(playerHash, CachedSignatureTimestamp(value, now))
                }
                return value
            }
        }
        mutex.withLock {
            putFaradaySignatureTimestampLocked(playerHash, CachedSignatureTimestamp(null, now))
        }
        return null
    }

    private fun putFaradaySignatureTimestampLocked(
        playerHash: String,
        value: CachedSignatureTimestamp,
    ) {
        faradaySignatureTimestamps.remove(playerHash)
        faradaySignatureTimestamps[playerHash] = value
        while (faradaySignatureTimestamps.size > MAX_SIGNATURE_TIMESTAMP_CACHE_ENTRIES) {
            val oldestKey = faradaySignatureTimestamps.keys.firstOrNull() ?: break
            faradaySignatureTimestamps.remove(oldestKey)
        }
    }

    private suspend fun fetchFaradaySignatureTimestamp(
        configUrl: String,
        playerHash: String,
    ): Int? =
        try {
            val response = httpClient.get(configUrl) {
                header(HttpHeaders.UserAgent, OKHTTP_USER_AGENT)
                header(HttpHeaders.Accept, "application/json")
                timeout {
                    requestTimeoutMillis = FARADAY_REQUEST_TIMEOUT_MS
                    connectTimeoutMillis = FARADAY_REQUEST_TIMEOUT_MS
                    socketTimeoutMillis = FARADAY_REQUEST_TIMEOUT_MS
                }
            }
            parseFaradaySignatureTimestamp(response.bodyAsText(), playerHash)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            YtLogger.d(TAG, "Faraday player config timestamp unavailable hash=$playerHash url=$configUrl: ${e.message}")
            null
        }

    private fun parseFaradaySignatureTimestamp(
        body: String,
        playerHash: String,
    ): Int? {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
        val hash = root["playerHash"]?.jsonPrimitive?.contentOrNull
        if (hash != null && hash != playerHash) return null
        return root.intField("signatureTimestamp") ?: root.intField("sts") ?: root.objField("player")?.let { player ->
            player.intField("signatureTimestamp") ?: player.intField("sts")
        }
    }

    private fun JsonObject.objField(name: String): JsonObject? = runCatching { get(name)?.jsonObject }.getOrNull()

    private fun JsonObject.intField(name: String): Int? =
        (get(name) as? JsonPrimitive)?.contentOrNull?.toIntOrNull()?.takeIf { it > 0 }

    private fun configUrls(configUrl: String): List<String> =
        buildList {
            add(configUrl)
            configUrl.jsdelivrRawGitHubFallback()?.let { fallback ->
                if (fallback !in this) add(fallback)
            }
        }

    private fun String.jsdelivrRawGitHubFallback(): String? {
        val match = Regex("^https://cdn\\.jsdelivr\\.net/gh/([^/]+)/([^@/]+)@([^/]+)/(.+)$").find(this) ?: return null
        val owner = match.groupValues[1]
        val repo = match.groupValues[2]
        val ref = match.groupValues[3]
        val path = match.groupValues[4]
        return "https://raw.githubusercontent.com/$owner/$repo/$ref/$path"
    }

    private fun String.urlForPlayerHash(playerHash: String): String? =
        trim()
            .takeIf { it.isNotBlank() }
            ?.replace("{playerHash}", playerHash)
            ?.replace("{playerTag}", "player-$playerHash")
}
