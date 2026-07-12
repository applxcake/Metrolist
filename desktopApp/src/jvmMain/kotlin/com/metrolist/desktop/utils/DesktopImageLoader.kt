package com.metrolist.desktop.utils

import coil3.ImageLoader
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import coil3.PlatformContext

object DesktopImageLoader {

    private var imageLoader: ImageLoader? = null

    fun create(context: PlatformContext): ImageLoader {
        val maxMemory = Runtime.getRuntime().maxMemory()
        val cacheSize = (maxMemory * 0.25).toLong()

        val loader = ImageLoader
            .Builder(context)
            .memoryCache {
                MemoryCache
                    .Builder()
                    .maxSizeBytes(cacheSize)
                    .build()
            }
            .memoryCachePolicy(CachePolicy.ENABLED)
            .build()

        imageLoader = loader
        return loader
    }

    fun release() {
        imageLoader?.memoryCache?.clear()
        imageLoader = null
    }
}
