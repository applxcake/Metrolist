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

/**
 * Runtime store for Faraday/Zemer-style player configs.
 *
 * The store deliberately separates the normal six-hour refresh from the two
 * failure-triggered refreshes used by Zemer: an unknown player hash and a CDN
 * rejection. Both failure paths are single-flight and rate-limited so a bad
 * player rotation cannot create a request storm.
 */
class RemotePlayerConfigStore(
    private val httpClient: HttpClient,
) {
    companion object {
        private const val TAG = "RemotePlayerConfigStore"
        private const val REFRESH_TTL_MS = 6 * 60 * 60 * 1000L
        private const val FAILURE_RETRY_MS = 60 * 1000L
        private const val FAILURE_REFRESH_COOLDOWN_MS = 5 * 60 * 1000L
        private const val REQUEST_TIMEOUT_MS = 5_000L
        private const val MAX_LEGACY_TIMESTAMP_CACHE_ENTRIES = 16
        private const val LEGACY_FARADAY_CONFIG_URL =
            "https://github.com/MetrolistGroup/faraday/releases/download/{playerTag}/{playerHash}.json"
        private const val OKHTTP_USER_AGENT = "okhttp/5.4.0"
    }

    private val mutex = Mutex()
    private val refreshMutex = Mutex()
    private val legacyTimestampCache = LinkedHashMap<String, CachedLegacyTimestamp>()

    @Volatile
    private var configs: Map<String, RemotePlayerConfigParser.HardcodedPlayerConfig> = emptyMap()

    @Volatile
    private var configSourceUrl: String? = null

    /** Advances whenever a newly fetched or cached table changes the active config set. */
    @Volatile
    var configEpoch: Long = 0L
        private set

    @Volatile
    private var lastRefreshAttemptSourceUrl: String? = null

    @Volatile
    private var lastRefreshAttemptAtMs: Long = 0L

    @Volatile
    private var lastUnknownHashRefreshSourceUrl: String? = null

    @Volatile
    private var lastUnknownHashRefreshAtMs: Long = 0L

    @Volatile
    private var lastStreamRejectionRefreshSourceUrl: String? = null

    @Volatile
    private var lastStreamRejectionRefreshAtMs: Long = 0L

    private data class CachedLegacyTimestamp(
        val value: Int?,
        val fetchedAtMs: Long,
    )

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

    /** Compatibility entry point for callers that explicitly request a normal refresh. */
    suspend fun refresh() {
        if (!Settings.shared.githubNTransformEnabled) return
        configuredUrl()?.let { refresh(it, force = true) }
    }

    /**
     * Force a table refresh when the current player hash is not known locally.
     * Returns true only when the active table changed.
     */
    suspend fun forceRefresh(missingHash: String? = null): Boolean {
        if (!Settings.shared.githubNTransformEnabled) return false
        val sourceUrl = configuredUrl() ?: return false
        val now = Clock.System.now().toEpochMilliseconds()
        if (missingHash != null && isKnownHash(missingHash, sourceUrl)) return false
        if (withinCooldown(lastUnknownHashRefreshSourceUrl, lastUnknownHashRefreshAtMs, sourceUrl, now)) {
            return false
        }
        lastUnknownHashRefreshSourceUrl = sourceUrl
        lastUnknownHashRefreshAtMs = now
        return refresh(sourceUrl, force = true)
    }

    /**
     * Force a conditional refresh after a deciphered URL is rejected by the CDN.
     * This is intentionally separate from unknown-hash cooldown: a stale or wrong
     * solver can produce a bad signature without throwing an extraction exception.
     */
    suspend fun refreshAfterStreamRejection(): Boolean {
        if (!Settings.shared.githubNTransformEnabled) return false
        val sourceUrl = configuredUrl() ?: return false
        val now = Clock.System.now().toEpochMilliseconds()
        if (withinCooldown(lastStreamRejectionRefreshSourceUrl, lastStreamRejectionRefreshAtMs, sourceUrl, now)) {
            return false
        }
        lastStreamRejectionRefreshSourceUrl = sourceUrl
        lastStreamRejectionRefreshAtMs = now
        return refresh(sourceUrl, force = true)
    }

    private suspend fun refresh(
        sourceUrl: String,
        force: Boolean,
    ): Boolean =
        refreshMutex.withLock refreshLock@{
            if (configuredUrl() != sourceUrl) return@refreshLock false
            val now = Clock.System.now().toEpochMilliseconds()
            if (!force && hasFreshCache(sourceUrl, now)) {
                mutex.withLock { ensureLoadedFromCache(sourceUrl) }
                return@refreshLock false
            }
            if (!force && hasRecentRefreshAttempt(sourceUrl, now)) {
                mutex.withLock { ensureLoadedFromCache(sourceUrl) }
                return@refreshLock false
            }

            val cachedEtag = Settings.shared.playerConfigRemoteEtag
                .takeIf { Settings.shared.playerConfigRemoteSourceUrl == sourceUrl }
                ?.takeIf { it.isNotBlank() }
            val response =
                try {
                    httpClient.get(sourceUrl) {
                        header(HttpHeaders.UserAgent, OKHTTP_USER_AGENT)
                        header(HttpHeaders.Accept, "application/json")
                        cachedEtag?.let { header(HttpHeaders.IfNoneMatch, it) }
                        timeout {
                            requestTimeoutMillis = REQUEST_TIMEOUT_MS
                            connectTimeoutMillis = REQUEST_TIMEOUT_MS
                            socketTimeoutMillis = REQUEST_TIMEOUT_MS
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    YtLogger.w(TAG, "Remote player config refresh failed: ${e.message}")
                    null
                }

            lastRefreshAttemptSourceUrl = sourceUrl
            lastRefreshAttemptAtMs = Clock.System.now().toEpochMilliseconds()

            mutex.withLock stateLock@{
                if (configuredUrl() != sourceUrl) return@stateLock false
                if (response == null) {
                    ensureLoadedFromCache(sourceUrl)
                    return@stateLock false
                }

                val status = response.status.value
                val responseEtag = response.headers[HttpHeaders.ETag]
                if (status == 304) {
                    val fetchedAt = Clock.System.now().toEpochMilliseconds()
                    Settings.shared.playerConfigRemoteFetchedAt = fetchedAt
                    if (!responseEtag.isNullOrBlank()) Settings.shared.playerConfigRemoteEtag = responseEtag
                    ensureLoadedFromCache(sourceUrl)
                    YtLogger.d(TAG, "Remote player configs unchanged (304)")
                    return@stateLock false
                }
                if (status !in 200..299) {
                    YtLogger.w(TAG, "Remote player configs HTTP $status")
                    ensureLoadedFromCache(sourceUrl)
                    return@stateLock false
                }

                val body =
                    try {
                        response.bodyAsText()
                    } catch (e: Exception) {
                        YtLogger.w(TAG, "Remote player config body read failed: ${e.message}")
                        ensureLoadedFromCache(sourceUrl)
                        return@stateLock false
                    }
                when (val result = RemotePlayerConfigParser.parse(body)) {
                    is RemotePlayerConfigParser.ParseResult.Success -> {
                        val changed = applyConfigs(sourceUrl, result.configs)
                        Settings.shared.playerConfigRemoteJson = body
                        Settings.shared.playerConfigRemoteFetchedAt = Clock.System.now().toEpochMilliseconds()
                        Settings.shared.playerConfigRemoteSourceUrl = sourceUrl
                        responseEtag?.let { Settings.shared.playerConfigRemoteEtag = it }
                        YtLogger.d(
                            TAG,
                            "Remote player configs applied (${result.configs.size} entries) changed=$changed epoch=$configEpoch",
                        )
                        return@stateLock changed
                    }

                    is RemotePlayerConfigParser.ParseResult.Failure -> {
                        YtLogger.w(TAG, "Remote player configs rejected: ${result.reason}")
                        ensureLoadedFromCache(sourceUrl)
                        return@stateLock false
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

    private suspend fun isKnownHash(hash: String, sourceUrl: String): Boolean {
        mutex.withLock { ensureLoadedFromCache(sourceUrl) }
        return configs.takeIf { configSourceUrl == sourceUrl }?.containsKey(hash) == true
    }

    private fun applyConfigs(
        sourceUrl: String,
        newConfigs: Map<String, RemotePlayerConfigParser.HardcodedPlayerConfig>,
    ): Boolean {
        val changed = configSourceUrl != sourceUrl || configs != newConfigs
        configs = newConfigs
        configSourceUrl = sourceUrl
        if (changed) configEpoch += 1L
        return changed
    }

    private fun hasFreshCache(sourceUrl: String, now: Long): Boolean =
        Settings.shared.playerConfigRemoteJson.isNotBlank() &&
            Settings.shared.playerConfigRemoteSourceUrl == sourceUrl &&
            now - Settings.shared.playerConfigRemoteFetchedAt < REFRESH_TTL_MS

    private fun hasRecentRefreshAttempt(sourceUrl: String, now: Long): Boolean =
        lastRefreshAttemptSourceUrl == sourceUrl &&
            now - lastRefreshAttemptAtMs in 0 until FAILURE_RETRY_MS

    private fun withinCooldown(
        previousSourceUrl: String?,
        previousAtMs: Long,
        sourceUrl: String,
        now: Long,
    ): Boolean =
        previousSourceUrl == sourceUrl && now - previousAtMs in 0 until FAILURE_REFRESH_COOLDOWN_MS

    private fun ensureLoadedFromCache(sourceUrl: String) {
        if (configSourceUrl == sourceUrl && configs.isNotEmpty()) return
        if (Settings.shared.playerConfigRemoteSourceUrl != sourceUrl) return
        val cached = Settings.shared.playerConfigRemoteJson
        if (cached.isBlank()) return
        when (val result = RemotePlayerConfigParser.parse(cached)) {
            is RemotePlayerConfigParser.ParseResult.Success -> {
                applyConfigs(sourceUrl, result.configs)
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
