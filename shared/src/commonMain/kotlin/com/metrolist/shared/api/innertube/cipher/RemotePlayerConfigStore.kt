package com.metrolist.shared.api.innertube.cipher

import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.HttpClient
import io.ktor.client.plugins.timeout
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

class RemotePlayerConfigStore(
    private val httpClient: HttpClient,
) {
    companion object {
        private const val TAG = "RemotePlayerConfigStore"
        private const val REFRESH_TTL_MS = 6 * 60 * 60 * 1000L
        private const val FAILURE_RETRY_MS = 60 * 1000L
        private const val REQUEST_TIMEOUT_MS = 5_000L
        private const val MAX_LEGACY_TIMESTAMP_CACHE_ENTRIES = 16
        private const val LEGACY_FARADAY_CONFIG_URL =
            "https://github.com/MetrolistGroup/faraday/releases/download/{playerTag}/{playerHash}.json"
        private const val OKHTTP_USER_AGENT = "okhttp/5.4.0"
    }

    private val mutex = Mutex()
    private val refreshMutex = Mutex()
    private val legacyTimestampCache = LinkedHashMap<String, CachedLegacyTimestamp>()

    private data class CachedLegacyTimestamp(
        val value: Int?,
        val fetchedAtMs: Long,
    )

    @Volatile
    private var configs: Map<String, RemotePlayerConfigParser.HardcodedPlayerConfig> = emptyMap()

    @Volatile
    private var configSourceUrl: String? = null

    @Volatile
    private var lastRefreshAttemptSourceUrl: String? = null

    @Volatile
    private var lastRefreshAttemptAtMs: Long = 0L

    suspend fun refreshIfStale() {
        if (!Settings.shared.githubNTransformEnabled) return
        val now = Clock.System.now().toEpochMilliseconds()
        val sourceUrl = configuredUrl() ?: return
        if (hasFreshCache(sourceUrl, now)) {
            mutex.withLock { ensureLoadedFromCache(sourceUrl) }
            return
        }
        if (hasRecentRefreshAttempt(sourceUrl, now)) {
            mutex.withLock { ensureLoadedFromCache(sourceUrl) }
            return
        }
        refresh(sourceUrl, force = false)
    }

    suspend fun refresh() {
        if (!Settings.shared.githubNTransformEnabled) return
        refresh(configuredUrl() ?: return, force = true)
    }

    private suspend fun refresh(
        sourceUrl: String,
        force: Boolean,
    ) {
        refreshMutex.withLock refreshLock@{
            if (configuredUrl() != sourceUrl) return@refreshLock
            if (!force && hasFreshCache(sourceUrl, Clock.System.now().toEpochMilliseconds())) {
                mutex.withLock { ensureLoadedFromCache(sourceUrl) }
                return@refreshLock
            }
            if (!force && hasRecentRefreshAttempt(sourceUrl, Clock.System.now().toEpochMilliseconds())) {
                mutex.withLock { ensureLoadedFromCache(sourceUrl) }
                return@refreshLock
            }
            val body =
                try {
                    httpClient
                        .get(sourceUrl) {
                            header(HttpHeaders.UserAgent, OKHTTP_USER_AGENT)
                            header(HttpHeaders.Accept, "application/json")
                            timeout {
                                requestTimeoutMillis = REQUEST_TIMEOUT_MS
                                connectTimeoutMillis = REQUEST_TIMEOUT_MS
                                socketTimeoutMillis = REQUEST_TIMEOUT_MS
                            }
                        }.bodyAsText()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    YtLogger.w(TAG, "Remote player config refresh failed: ${e.message}")
                    null
                }
            lastRefreshAttemptSourceUrl = sourceUrl
            lastRefreshAttemptAtMs = Clock.System.now().toEpochMilliseconds()

            mutex.withLock stateLock@{
                if (configuredUrl() != sourceUrl) return@stateLock
                if (body == null) {
                    ensureLoadedFromCache(sourceUrl)
                    return@stateLock
                }
                when (val result = RemotePlayerConfigParser.parse(body)) {
                    is RemotePlayerConfigParser.ParseResult.Success -> {
                        configs = result.configs
                        configSourceUrl = sourceUrl
                        Settings.shared.playerConfigRemoteJson = body
                        Settings.shared.playerConfigRemoteFetchedAt = Clock.System.now().toEpochMilliseconds()
                        Settings.shared.playerConfigRemoteSourceUrl = sourceUrl
                        YtLogger.d(TAG, "Remote player configs applied (${result.configs.size} entries)")
                    }

                    is RemotePlayerConfigParser.ParseResult.Failure -> {
                        YtLogger.w(TAG, "Remote player configs rejected: ${result.reason}")
                        ensureLoadedFromCache(sourceUrl)
                    }
                }
            }
        }
    }

    suspend fun getSignatureTimestamp(playerUrl: String): Int? =
        getConfig(playerUrl)?.signatureTimestamp ?: getLegacySignatureTimestamp(playerUrl)

    suspend fun getConfig(playerUrl: String): RemotePlayerConfigParser.HardcodedPlayerConfig? {
        if (!Settings.shared.githubNTransformEnabled) return null
        val hash = RemotePlayerConfigParser.extractPlayerHash(playerUrl) ?: return null
        val sourceUrl = configuredUrl() ?: return null
        refreshIfStale()
        return configs.takeIf { configSourceUrl == sourceUrl }?.get(hash)
    }

    fun knownHashes(): Set<String> = configs.keys

    private fun hasFreshCache(
        sourceUrl: String,
        now: Long,
    ): Boolean =
        Settings.shared.playerConfigRemoteJson.isNotBlank() &&
            Settings.shared.playerConfigRemoteSourceUrl == sourceUrl &&
            now - Settings.shared.playerConfigRemoteFetchedAt < REFRESH_TTL_MS

    private fun hasRecentRefreshAttempt(
        sourceUrl: String,
        now: Long,
    ): Boolean =
        lastRefreshAttemptSourceUrl == sourceUrl &&
            now - lastRefreshAttemptAtMs in 0 until FAILURE_RETRY_MS

    private fun ensureLoadedFromCache(sourceUrl: String) {
        if (configSourceUrl == sourceUrl && configs.isNotEmpty()) return
        if (Settings.shared.playerConfigRemoteSourceUrl != sourceUrl) return
        val cached = Settings.shared.playerConfigRemoteJson
        if (cached.isBlank()) return
        when (val result = RemotePlayerConfigParser.parse(cached)) {
            is RemotePlayerConfigParser.ParseResult.Success -> {
                configs = result.configs
                configSourceUrl = sourceUrl
            }

            is RemotePlayerConfigParser.ParseResult.Failure -> {
                YtLogger.w(TAG, "Cached remote player configs rejected: ${result.reason}")
            }
        }
    }

    private suspend fun getLegacySignatureTimestamp(playerUrl: String): Int? {
        if (!Settings.shared.githubNTransformEnabled) return null
        val playerHash = RemotePlayerConfigParser.extractPlayerHash(playerUrl) ?: return null
        val url = legacyConfigUrl(playerHash) ?: return null
        val now = Clock.System.now().toEpochMilliseconds()
        mutex.withLock {
            legacyTimestampCache
                .remove(url)
                ?.takeIf { now - it.fetchedAtMs < REFRESH_TTL_MS }
                ?.let { cached ->
                    legacyTimestampCache[url] = cached
                    return cached.value
                }
        }

        val value =
            try {
                val body =
                    httpClient
                        .get(url) {
                            header(HttpHeaders.UserAgent, OKHTTP_USER_AGENT)
                            header(HttpHeaders.Accept, "application/json")
                            timeout {
                                requestTimeoutMillis = REQUEST_TIMEOUT_MS
                                connectTimeoutMillis = REQUEST_TIMEOUT_MS
                                socketTimeoutMillis = REQUEST_TIMEOUT_MS
                            }
                        }.bodyAsText()
                RemotePlayerConfigParser.parseLegacySignatureTimestamp(body, playerHash)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                YtLogger.d(TAG, "Legacy player config timestamp unavailable hash=$playerHash: ${e.message}")
                null
            }

        mutex.withLock {
            legacyTimestampCache[url] = CachedLegacyTimestamp(value, now)
            while (legacyTimestampCache.size > MAX_LEGACY_TIMESTAMP_CACHE_ENTRIES) {
                legacyTimestampCache.remove(legacyTimestampCache.keys.firstOrNull() ?: break)
            }
        }
        return value
    }

    private fun legacyConfigUrl(playerHash: String): String? {
        val configured = Settings.shared.githubNTransformConfigUrl.trim()
        if (
            configured.isBlank() ||
            configured == LEGACY_FARADAY_CONFIG_URL ||
            configured.substringBefore('?').endsWith("/player_configs.json")
        ) {
            return null
        }
        return configured
            .replace("{playerHash}", playerHash)
            .replace("{playerTag}", "player-$playerHash")
    }

    private fun configuredUrl(): String? =
        Settings.shared.githubNTransformConfigUrl
            .trim()
            .takeIf { it.isNotBlank() }
            ?.let { configured ->
                when {
                    configured == LEGACY_FARADAY_CONFIG_URL -> Settings.DEFAULT_FARADAY_PLAYER_CONFIG_URL
                    configured.substringBefore('?').endsWith("/player_configs.json") -> configured
                    else -> null
                }
            }
}
