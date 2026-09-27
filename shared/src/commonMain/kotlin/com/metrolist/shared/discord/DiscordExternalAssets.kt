package com.metrolist.shared.discord

import com.metrolist.shared.utils.Logger
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object DiscordExternalAssets {
    private const val TAG = "DiscordSvc"
    private const val EXTERNAL_ASSETS_API = "https://discord.com/api/v9/applications/%s/external-assets"

    private val json = Json { ignoreUnknownKeys = true }
    private val cache = mutableMapOf<String, String>()
    private const val CACHE_MAX_SIZE = 128

    fun peekCache(imageUrl: String): String? {
        if (imageUrl.isBlank() || imageUrl.startsWith("mp:")) return imageUrl
        return cache[imageUrl]
    }

    suspend fun resolve(
        imageUrl: String,
        appId: String,
        token: String,
        httpClient: HttpClient,
    ): String? = resolveAll(listOf(imageUrl), appId, token, httpClient)[imageUrl]

    suspend fun resolveAll(
        imageUrls: List<String>,
        appId: String,
        token: String,
        httpClient: HttpClient,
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
                    imageUrl.startsWith("mp:") -> resolved[imageUrl] = imageUrl
                    cached != null -> resolved[imageUrl] = cached
                    else -> missing.add(imageUrl)
                }
            }

        if (missing.isEmpty()) return resolved

        Logger.d(TAG, "resolve: ${missing.size} cache misses, calling API")

        return try {
            val url = EXTERNAL_ASSETS_API.replace("%s", appId)
            val response =
                httpClient.post(url) {
                    header("Authorization", token)
                    header("User-Agent", DiscordSuperProperties.USER_AGENT)
                    header("X-Super-Properties", DiscordSuperProperties.base64)
                    header("Content-Type", "application/json")
                    setBody(json.encodeToString(ExternalAssetRequest.serializer(), ExternalAssetRequest(missing)))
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
                    }
                }
                trimCache()
            } else {
                Logger.w(TAG, "external-assets: HTTP $statusCode for ${missing.size} urls")
            }
            resolved
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            Logger.w(TAG, "external-assets: failed for ${missing.size} urls", e)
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
        cache.clear()
    }

    @Serializable
    private data class ExternalAssetRequest(
        val urls: List<String>,
    )

    @Serializable
    private data class ExternalAssetResponse(
        val url: String? = null,
        @SerialName("external_asset_path")
        val externalAssetPath: String? = null,
    )
}
