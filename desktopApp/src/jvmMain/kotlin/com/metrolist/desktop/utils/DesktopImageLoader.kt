package com.metrolist.desktop.utils

import coil3.ImageLoader
import coil3.PlatformContext
import coil3.disk.DiskCache
import coil3.intercept.Interceptor
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.ImageResult
import coil3.size.Dimension
import com.metrolist.shared.utils.XdgUtils
import com.metrolist.shared.utils.sizedArtworkUrl
import okhttp3.OkHttpClient
import okhttp3.ResponseBody.Companion.asResponseBody
import okio.Buffer
import okio.ForwardingSource
import okio.Path.Companion.toPath
import okio.buffer
import java.io.File
import java.io.IOException
import okhttp3.Interceptor as OkHttpInterceptor

private const val MAX_REMOTE_ARTWORK_BYTES = 12L * 1024 * 1024

object DesktopImageLoader {
    private var imageLoader: ImageLoader? = null

    fun create(context: PlatformContext): ImageLoader {
        val maxMemory = Runtime.getRuntime().maxMemory()
        val cacheSize = (maxMemory * 0.15).toLong()
        val cacheDir = File(XdgUtils.getXdgCacheHome(), "metrolist/image_cache").also { check(it.mkdirs() || it.isDirectory) }

        val loader =
            ImageLoader
                .Builder(context)
                .components {
                    add(ArtworkSizingInterceptor)
                    add(
                        OkHttpNetworkFetcherFactory(
                            callFactory = {
                                OkHttpClient
                                    .Builder()
                                    .addNetworkInterceptor(ResponseSizeLimitInterceptor)
                                    .build()
                            },
                        ),
                    )
                }.memoryCache {
                    MemoryCache
                        .Builder()
                        .maxSizeBytes(cacheSize)
                        .build()
                }.diskCache {
                    DiskCache
                        .Builder()
                        .directory(cacheDir.absolutePath.toPath())
                        .maxSizeBytes(512L * 1024 * 1024)
                        .build()
                }.memoryCachePolicy(CachePolicy.ENABLED)
                .diskCachePolicy(CachePolicy.ENABLED)
                .build()

        imageLoader = loader
        return loader
    }

    fun release() {
        imageLoader?.memoryCache?.clear()
        imageLoader?.diskCache?.clear()
        imageLoader = null
    }
}

private object ArtworkSizingInterceptor : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val request = chain.request
        val url = request.data as? String ?: return chain.proceed()
        val requestedSizePx =
            listOf(chain.size.width, chain.size.height)
                .mapNotNull { (it as? Dimension.Pixels)?.px }
                .maxOrNull()
        val sizedUrl = sizedArtworkUrl(url, requestedSizePx)
        return if (sizedUrl == url) {
            chain.proceed()
        } else {
            chain.withRequest(request.newBuilder().data(sizedUrl).build()).proceed()
        }
    }
}

private object ResponseSizeLimitInterceptor : OkHttpInterceptor {
    override fun intercept(chain: OkHttpInterceptor.Chain): okhttp3.Response {
        val response = chain.proceed(chain.request())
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
