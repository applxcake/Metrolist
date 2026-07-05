/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.utils

import android.content.Context
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import com.metrolist.shared.settings.Settings
import okhttp3.OkHttpClient
import okio.Path.Companion.toPath
import java.util.concurrent.TimeUnit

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
            .build()

    return ImageLoader
        .Builder(appContext)
        .components {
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
                        .directory(appContext.cacheDir.resolve("coil").absolutePath.toPath())
                        .maxSizeBytes(maxImageCacheSize * 1024 * 1024L)
                        .build()
                }
                diskCachePolicy(CachePolicy.ENABLED)
            }
        }.memoryCachePolicy(CachePolicy.ENABLED)
        .build()
}
