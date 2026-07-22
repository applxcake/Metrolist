package com.metrolist.android.discord

import com.metrolist.shared.network.AndroidNetworkInspector
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import timber.log.Timber
import java.util.concurrent.ConcurrentHashMap

object DiscordExternalAssets {
    private const val TAG = "DiscordSvc"
    private const val EXTERNAL_ASSETS_API =
        "https://discord.com/api/v9/applications/%s/external-assets"

    private val json = Json { ignoreUnknownKeys = true }
    private val cache = ConcurrentHashMap<String, String>()
    private const val CACHE_MAX_SIZE = 128

    private val client: HttpClient by lazy {
        HttpClient(OkHttp) {
            install(HttpTimeout) {
                requestTimeoutMillis = 10_000L
                connectTimeoutMillis = 5_000L
                socketTimeoutMillis = 10_000L
            }
            engine {
                config {
                    AndroidNetworkInspector.configure(this)
                }
            }
            expectSuccess = false
        }
    }

    fun peekCache(imageUrl: String): String? {
        if (imageUrl.isBlank() || imageUrl.startsWith("mp:")) return imageUrl
        return cache[imageUrl]
    }

    suspend fun resolve(
        imageUrl: String,
        appId: String,
        token: String,
    ): String? = resolveAll(listOf(imageUrl), appId, token)[imageUrl]

    suspend fun resolveAll(
        imageUrls: List<String>,
        appId: String,
        token: String,
    ): Map<String, String> {
        val resolved = mutableMapOf<String, String>()
        val missing = mutableListOf<String>()

        imageUrls
            .asSequence()
            .filter { it.isNotBlank() }
            .distinct()
            .forEach { imageUrl ->
                val cached = cache[imageUrl]
                when {
                    imageUrl.startsWith("mp:") -> {
                        resolved[imageUrl] = imageUrl
                    }

                    cached != null -> {
                        Timber.tag(TAG).d("resolve: cache hit for %s -> %s", imageUrl.take(60), cached)
                        resolved[imageUrl] = cached
                    }

                    else -> {
                        missing.add(imageUrl)
                    }
                }
            }

        if (missing.isEmpty()) return resolved

        Timber.tag(TAG).d("resolve: %d cache misses, calling API", missing.size)

        return try {
            val body = json.encodeToString(ExternalAssetRequest.serializer(), ExternalAssetRequest(missing))
            val response =
                client.post(EXTERNAL_ASSETS_API.format(appId)) {
                    header("Authorization", token)
                    header("User-Agent", DiscordSuperProperties.USER_AGENT)
                    header("X-Super-Properties", DiscordSuperProperties.base64)
                    header("Content-Type", "application/json")
                    setBody(body)
                }

            val responseBody = response.bodyAsText()
            val statusCode = response.status.value

            if (statusCode in 200..299 && responseBody.isNotBlank()) {
                val parsed = json.decodeFromString<List<ExternalAssetResponse>>(responseBody)
                parsed.forEachIndexed { index, item ->
                    val assetPath = item.externalAssetPath ?: return@forEachIndexed
                    val originalUrl = item.url?.takeIf { it.isNotBlank() } ?: missing.getOrNull(index)
                    if (originalUrl != null) {
                        val result = "mp:$assetPath"
                        cache[originalUrl] = result
                        resolved[originalUrl] = result
                        Timber.tag(TAG).i("external-assets: resolved %s -> %s", originalUrl.take(60), result)
                    }
                }
                trimCache()
                if (parsed.none { it.externalAssetPath != null }) {
                    Timber.tag(TAG).w("external-assets: no paths in response for %d urls: %s", missing.size, responseBody.take(200))
                }
            } else {
                Timber.tag(TAG).w("external-assets: HTTP %d for %d urls: %s", statusCode, missing.size, responseBody.take(200))
            }
            resolved
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "external-assets: failed for %d urls", missing.size)
            resolved
        }
    }

    private fun trimCache() {
        if (cache.size > CACHE_MAX_SIZE) {
            val toRemove = cache.size - CACHE_MAX_SIZE
            cache.keys.take(toRemove).forEach { cache.remove(it) }
        }
    }

    fun clearCache() {
        Timber.tag(TAG).d("clearCache: clearing %d entries", cache.size)
        cache.clear()
    }

    fun close() {
        runCatching { client.close() }
    }

    @Serializable
    private data class ExternalAssetRequest(
        val urls: List<String>,
    )

    @Serializable
    private data class ExternalAssetResponse(
        val url: String? = null,
        @kotlinx.serialization.SerialName("external_asset_path")
        val externalAssetPath: String? = null,
    )
}
