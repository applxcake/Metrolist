/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.di

import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import com.metrolist.music.constants.MaxImageCacheSizeKey
import com.metrolist.music.constants.MaxSongCacheSizeKey
import com.metrolist.music.playback.PlayerConnection
import com.metrolist.music.utils.dataStore
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.daos.DatabaseDao
import com.metrolist.shared.db.getDatabaseBuilder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okio.Path.Companion.toPath
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

val appModule =
    module {
        single<CoroutineScope> {
            CoroutineScope(SupervisorJob() + Dispatchers.Default)
        }

        single<MusicDatabase> {
            getDatabaseBuilder(androidContext()).build()
        }

        single<SimpleCache> {
            val cacheSize = runBlocking { androidContext().dataStore.data.first()[MaxSongCacheSizeKey] ?: 1024 }
            val evictor =
                when (cacheSize) {
                    0 -> NoOpCacheEvictor()
                    -1 -> NoOpCacheEvictor()
                    else -> LeastRecentlyUsedCacheEvictor(cacheSize * 1024 * 1024L)
                }
            SimpleCache(
                androidContext().filesDir.resolve("exoplayer"),
                evictor,
                get<DatabaseProvider>(),
            )
        }

        single<DatabaseDao> {
            get<MusicDatabase>().dao()
        }

        single<DatabaseProvider> {
            StandaloneDatabaseProvider(androidContext())
        }

        // TODO: add downloading once its actually implemented

        single<ImageLoader> {
            val maxImageCacheSize =
                runBlocking {
                    androidContext().dataStore.data.first()[MaxImageCacheSizeKey] ?: 512
                }
            ImageLoader
                .Builder(androidContext())
                .memoryCache {
                    MemoryCache
                        .Builder()
                        .maxSizeBytes((Runtime.getRuntime().maxMemory() * 0.25).toLong())
                        .build()
                }.apply {
                    if (maxImageCacheSize == 0) {
                        diskCachePolicy(CachePolicy.DISABLED)
                    } else {
                        diskCache {
                            DiskCache
                                .Builder()
                                .directory(
                                    androidContext()
                                        .cacheDir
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

        single<PlayerConnection> {
            PlayerConnection(androidContext(), scope = get())
        }

        includes(viewModelsModule)
    }
