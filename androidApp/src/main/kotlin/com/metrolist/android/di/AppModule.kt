/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.di

import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import com.metrolist.android.playback.AudioCacheManager
import com.metrolist.android.playback.PlayerConnection
import com.metrolist.android.playback.SongDownloadManager
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.daos.DatabaseDao
import com.metrolist.shared.db.getDatabaseBuilder
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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
            val evictor =
                when (val cacheSize = Settings.shared.maxSongCacheSize) {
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

        single<AudioCacheManager> {
            AudioCacheManager(
                context = androidContext(),
                database = get(),
                scope = get(),
            )
        }

        single<SongDownloadManager> {
            SongDownloadManager(
                context = androidContext(),
                audioCacheManager = get(),
            )
        }

        single<ImageLoader> {
            val maxImageCacheSize = Settings.shared.maxImageCacheSize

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
