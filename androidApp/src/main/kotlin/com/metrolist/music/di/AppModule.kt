/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.music.di

import androidx.media3.database.DatabaseProvider
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.memory.MemoryCache
import coil3.request.CachePolicy
import com.metrolist.android.HomeViewModel
import com.metrolist.music.playback.PlayerConnection
import com.metrolist.music.utils.dataStore
import com.metrolist.music.viewmodels.AccountViewModel
import com.metrolist.music.viewmodels.AlbumViewModel
import com.metrolist.music.viewmodels.ArtistViewModel
import com.metrolist.music.viewmodels.HistoryViewModel
import com.metrolist.music.viewmodels.PlaybackViewModel
import com.metrolist.music.viewmodels.PlayerViewModel
import com.metrolist.music.viewmodels.PlaylistViewModel
import com.metrolist.music.viewmodels.PrivacyViewModel
import com.metrolist.music.viewmodels.SearchViewModel
import com.metrolist.music.viewmodels.SettingsViewModel
import com.metrolist.shared.constants.MaxSongCacheSizeKey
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
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.koin.plugin.module.dsl.viewModel

val appModule = module {
    single<CoroutineScope> {
        CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }

    single<MusicDatabase> {
        getDatabaseBuilder(androidContext()).build()
    }

    single<SimpleCache> {
        val cacheSize = runBlocking { androidContext().dataStore.data.first()[MaxSongCacheSizeKey] ?: 1024 }
        SimpleCache(
            androidContext().filesDir.resolve("exoplayer"),
            LeastRecentlyUsedCacheEvictor(cacheSize * 1024 * 1024L),
            get<DatabaseProvider>(),
        )
    }

    single<DatabaseDao> {
        get<MusicDatabase>().dao()
    }

    single<DatabaseProvider> {
        StandaloneDatabaseProvider(androidContext())
    }

    /* TODO: add downloading once its actually implemented */

    single<ImageLoader> {
        ImageLoader
            .Builder(androidContext())
            .memoryCache {
                MemoryCache
                    .Builder()
                    .maxSizeBytes((Runtime.getRuntime().maxMemory() * 0.25).toLong())
                    .build()
            }.diskCache {
                DiskCache
                    .Builder()
                    .directory(
                        androidContext().cacheDir
                            .resolve("image_cache")
                            .absolutePath
                            .toPath(),
                    ).maxSizeBytes(512L * 1024 * 1024) // 512MB
                    .build()
            }.memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .build()
    }

    single<PlayerConnection> {
        PlayerConnection(androidContext(), scope = get())
    }

    // List of view models
    viewModel<AlbumViewModel>()
    viewModel<ArtistViewModel>()
    viewModel<PlaybackViewModel>()
    viewModel<AccountViewModel>()
    viewModel<HistoryViewModel>()
    viewModel {
        HomeViewModel(
            get()
        )
    }
    viewModel<SearchViewModel>()
    viewModel<SettingsViewModel>()
    viewModel<PlaylistViewModel>()
    viewModel {
        com.metrolist.music.viewmodels.HomeViewModel(
            get(),
            get()
        )
    }

    viewModel {
        PlayerViewModel(
            get(),
            get(),
            get()
        )
    }

    viewModel {
        PrivacyViewModel(
            get(),
            get()
        )
    }
}
