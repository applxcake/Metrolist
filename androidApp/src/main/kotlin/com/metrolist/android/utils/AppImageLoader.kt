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
import com.metrolist.shared.network.AndroidNetworkInspector
import com.metrolist.shared.network.PublicArtworkDns
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.utils.isLowEndDevice
import com.metrolist.shared.utils.canonicalArtworkUrl
import okhttp3.OkHttpClient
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
    val memoryCacheRatio = if (isLowEndDevice(appContext)) 0.18 else 0.25
    val okHttpClient =
        OkHttpClient
            .Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .dns(PublicArtworkDns)
            .apply { AndroidNetworkInspector.configure(this) }
            .addNetworkInterceptor(ResponseSizeLimitInterceptor)
            .build()

    return ImageLoader
        .Builder(appContext)
        .components {
            add(ArtworkSizingInterceptor)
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
}

private object ArtworkSizingInterceptor : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val url = request.data as? String ?: return chain.proceed()
        val sizedUrl = canonicalArtworkUrl(url)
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
