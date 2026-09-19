package com.metrolist.android.ui.player

import android.content.Context
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.logging.YtLogger
import java.io.File

/**
 * Manages a [SimpleCache] for animated cover video playback.
 *
 * The cache size is controlled by [Settings.shared.animatedCoverCacheSize] (in MB).
 * A value of 0 disables disk caching entirely.
 *
 * Uses a separate cache directory and database from the song audio cache.
 */
object AnimatedCoverCache {
    private const val TAG = "AnimatedCoverCache"
    private var simpleCache: SimpleCache? = null
    private var databaseProvider: StandaloneDatabaseProvider? = null
    private var currentCacheSizeMb: Int = -1

    @Synchronized
    fun getCache(context: Context): SimpleCache? {
        val cacheSizeMb = Settings.shared.animatedCoverCacheSize
        if (cacheSizeMb <= 0) {
            simpleCache?.release()
            simpleCache = null
            currentCacheSizeMb = -1
            return null
        }

        // Re-create cache if size setting changed
        if (simpleCache == null || currentCacheSizeMb != cacheSizeMb) {
            simpleCache?.release()
            val cacheDir = File(context.filesDir, "animated_cover_video_cache")
            val dbProvider =
                databaseProvider ?: StandaloneDatabaseProvider(context).also {
                    databaseProvider = it
                }
            val evictor = LeastRecentlyUsedCacheEvictor(cacheSizeMb.toLong() * 1024L * 1024L)
            simpleCache =
                SimpleCache(cacheDir, evictor, dbProvider).also {
                    currentCacheSizeMb = cacheSizeMb
                    YtLogger.d(TAG, "Created SimpleCache: ${cacheDir.absolutePath} (${cacheSizeMb}MB)")
                }
        }
        return simpleCache
    }

    /**
     * Creates a [CacheDataSource.Factory] that caches video data to disk.
     * Returns null if caching is disabled (cache size = 0).
     */
    fun createDataSourceFactory(
        context: Context,
        headers: Map<String, String> = emptyMap(),
    ): DataSource.Factory {
        val upstreamFactory =
            DefaultHttpDataSource
                .Factory()
                .setConnectTimeoutMs(30_000)
                .setReadTimeoutMs(60_000)
                .setDefaultRequestProperties(headers)
        val cache = getCache(context) ?: return upstreamFactory

        return CacheDataSource
            .Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    @Synchronized
    fun release() {
        simpleCache?.release()
        simpleCache = null
        databaseProvider = null
        currentCacheSizeMb = -1
    }
}
