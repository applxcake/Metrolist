/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.di

import com.metrolist.desktop.utils.HistoryRepository
import com.metrolist.desktop.youtube.DesktopPageBoundTokenRuntime
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.shared.api.dingaling.DingalingDemand
import com.metrolist.shared.api.dingaling.DingalingHistorySource
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.daos.DatabaseDao
import com.metrolist.shared.db.getDatabaseBuilder
import com.metrolist.shared.youtube.playback.DesktopTokenProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.koin.dsl.module

val composeStateModule =
    module {
        single<MusicDatabase> { getDatabaseBuilder().build() }
        single<DatabaseDao> { get<MusicDatabase>().dao() }
        single<DingalingHistorySource> {
            DingalingHistorySource {
                withContext(Dispatchers.IO) {
                    HistoryRepository.getMostPlayed(limit = Int.MAX_VALUE).map {
                        DingalingDemand(
                            videoId = it.songId,
                            title = it.title,
                            artist = it.artists,
                            album = it.album.orEmpty(),
                            playCount = it.playCount.toLong(),
                            watchMs = it.watchMs,
                        )
                    }
                }
            }
        }
        single { DesktopPageBoundTokenRuntime() }
        single<TokenProvider> { DesktopTokenProvider(get<DesktopPageBoundTokenRuntime>()) }
    }
