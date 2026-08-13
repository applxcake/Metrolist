/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.di

import com.metrolist.desktop.youtube.DesktopPageBoundTokenRuntime
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.daos.DatabaseDao
import com.metrolist.shared.db.getDatabaseBuilder
import com.metrolist.shared.youtube.playback.DesktopTokenProvider
import com.metrolist.shared.youtube.playback.TokenProvider
import org.koin.dsl.module

val composeStateModule =
    module {
        single<MusicDatabase> { getDatabaseBuilder().build() }
        single<DatabaseDao> { get<MusicDatabase>().dao() }
        single { DesktopPageBoundTokenRuntime() }
        single<TokenProvider> { DesktopTokenProvider(get<DesktopPageBoundTokenRuntime>()) }
    }
