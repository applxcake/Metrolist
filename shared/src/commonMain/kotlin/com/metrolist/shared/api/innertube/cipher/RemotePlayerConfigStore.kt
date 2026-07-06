package com.metrolist.shared.api.innertube.cipher

import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.logging.YtLogger
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

class RemotePlayerConfigStore(
    private val httpClient: HttpClient,
) {
    companion object {
        private const val TAG = "RemotePlayerConfigStore"
        private const val REFRESH_TTL_MS = 6 * 60 * 60 * 1000L
        private const val REMOTE_URL = "https://raw.githubusercontent.com/MetrolistGroup/Metrolist/main/app/src/main/assets/player_configs.json"
        private const val OKHTTP_USER_AGENT = "okhttp/5.4.0"
    }

    private val mutex = Mutex()

    @Volatile
    private var configs: Map<String, RemotePlayerConfigParser.HardcodedPlayerConfig> = emptyMap()

    suspend fun refreshIfStale() {
        val now = Clock.System.now().toEpochMilliseconds()
        if (Settings.shared.playerConfigRemoteJson.isNotBlank() && now - Settings.shared.playerConfigRemoteFetchedAt < REFRESH_TTL_MS) {
            ensureLoadedFromCache()
            return
        }
        refresh()
    }

    suspend fun refresh() {
        mutex.withLock {
            try {
                val body = httpClient.get(REMOTE_URL) {
                    header(HttpHeaders.UserAgent, OKHTTP_USER_AGENT)
                    header(HttpHeaders.Accept, "application/json")
                }.bodyAsText()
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
            } catch (e: Exception) {
                YtLogger.w(TAG, "Remote player config refresh failed: ${e.message}")
                ensureLoadedFromCache()
            }
        }
    }

    fun getSignatureTimestamp(playerUrl: String): Int? {
        val hash = RemotePlayerConfigParser.extractPlayerHash(playerUrl) ?: return null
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
}
