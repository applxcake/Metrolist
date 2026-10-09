/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.utils

import android.content.Context
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.intercept.Interceptor
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.ImageResult
import coil3.request.SuccessResult
import coil3.size.Dimension
import com.metrolist.shared.network.PublicArtworkDns
import com.metrolist.shared.network.sharedOkHttpClient
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.utils.isLowEndDevice
import com.metrolist.shared.utils.artworkCacheCandidates
import com.metrolist.shared.utils.bucketedArtworkUrl
import com.metrolist.shared.utils.canonicalArtworkUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody.Companion.asResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.Path.Companion.toPath
import okio.buffer
import java.io.IOException
import java.util.concurrent.TimeUnit
import okhttp3.Interceptor as OkHttpInterceptor

private const val MAX_REMOTE_ARTWORK_BYTES = 12L * 1024 * 1024

fun createAppImageLoader(context: Context): ImageLoader {
    val appContext = context.applicationContext
    val maxImageCacheSize = Settings.shared.maxImageCacheSize
    val memoryCacheRatio = if (isLowEndDevice(appContext)) 0.12 else 0.25
    val okHttpClient =
        sharedOkHttpClient
            .newBuilder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .dns(PublicArtworkDns)
            .addNetworkInterceptor(ResponseSizeLimitInterceptor)
            .build()

    lateinit var imageLoader: ImageLoader
    imageLoader =
        ImageLoader
            .Builder(appContext)
            .components {
                add(ArtworkSizingInterceptor { imageLoader })
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = { okHttpClient },
                    ),
                )
            }.memoryCache {
                MemoryCache
                    .Builder()
                    .maxSizeBytes((Runtime.getRuntime().maxMemory() * memoryCacheRatio).toLong())
                    .build()
            }.apply {
                if (maxImageCacheSize == 0) {
                    diskCachePolicy(CachePolicy.DISABLED)
                } else {
                    diskCache {
                        DiskCache
                            .Builder()
                            .directory(
                                appContext.cacheDir
                                    .resolve("coil")
                                    .absolutePath
                                    .toPath(),
                            ).maxSizeBytes(maxImageCacheSize * 1024 * 1024L)
                            .build()
                    }
                    diskCachePolicy(CachePolicy.ENABLED)
                }
            }.memoryCachePolicy(CachePolicy.ENABLED)
            .build()
    return imageLoader
}

internal class ArtworkSizingInterceptor(
    private val imageLoader: () -> ImageLoader,
) : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val url = request.data as? String ?: return chain.proceed()
        val width = (chain.size.width as? Dimension.Pixels)?.px
        val height = (chain.size.height as? Dimension.Pixels)?.px
        val resolvedSize = maxOf(width ?: 0, height ?: 0)
        val sizedUrl = if (resolvedSize > 0) bucketedArtworkUrl(url, resolvedSize) else canonicalArtworkUrl(url)
        if (resolvedSize > 0 && request.memoryCacheKey == null && request.diskCacheKey == null) {
            val loader = imageLoader()
            for (candidate in artworkCacheCandidates(url, resolvedSize)) {
                val inMemory =
                    request.memoryCachePolicy.readEnabled &&
                        loader.memoryCache?.get(MemoryCache.Key(candidate, request.memoryCacheKeyExtras)) != null
                val onDisk =
                    !inMemory && request.diskCachePolicy.readEnabled &&
                        withContext(Dispatchers.IO) {
                            loader.diskCache?.openSnapshot(candidate)?.use { true } == true
                        }
                if (!inMemory && !onDisk) continue
                // Let Coil validate decoded size, hardware compatibility and transformations.
                // A concurrent eviction must fall through to the requested small bucket, never fetch a larger one.
                val cached =
                    chain
                        .withRequest(
                            request
                                .newBuilder()
                                .data(candidate)
                                .networkCachePolicy(CachePolicy.DISABLED)
                                .build(),
                        ).proceed()
                if (cached is SuccessResult) return cached
            }
        }
        return if (sizedUrl == url) {
            chain.proceed()
        } else {
            chain.withRequest(request.newBuilder().data(sizedUrl).build()).proceed()
        }
    }
}

private object ResponseSizeLimitInterceptor : OkHttpInterceptor {
    override fun intercept(chain: OkHttpInterceptor.Chain): okhttp3.Response {
        val request = chain.request()
        val url = request.url
        if (!url.isHttps || url.port != 443 || url.username.isNotEmpty() || url.password.isNotEmpty()) {
            throw IOException("Remote artwork URL is not trusted")
        }
        val response = chain.proceed(request)
        val body = response.body
        if (body.contentLength() > MAX_REMOTE_ARTWORK_BYTES) {
            response.close()
            throw IOException("Remote artwork exceeds the response size limit")
        }

        var bytesRead = 0L
        val limitedSource =
            object : ForwardingSource(body.source()) {
                override fun read(
                    sink: Buffer,
                    byteCount: Long,
                ): Long {
                    val read = super.read(sink, minOf(byteCount, MAX_REMOTE_ARTWORK_BYTES + 1 - bytesRead))
                    if (read > 0L) bytesRead += read
                    if (bytesRead > MAX_REMOTE_ARTWORK_BYTES) {
                        response.close()
                        throw IOException("Remote artwork exceeds the response size limit")
                    }
                    return read
                }
            }.buffer()
        return response
            .newBuilder()
            .body(limitedSource.asResponseBody(body.contentType(), body.contentLength()))
            .build()
    }
}
