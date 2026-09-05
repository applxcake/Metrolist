package com.metrolist.shared

import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.getDatabaseBuilder
import com.metrolist.shared.playback.MusicPlayer
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.state.coreModule
import com.metrolist.shared.youtube.di.sharedModule
import org.koin.core.context.startKoin
import org.koin.dsl.module

object MetrolistPlatform {
    private var isInitialized = false

    fun initialize() {
        if (isInitialized) return
        isInitialized = true
        startKoin {
            modules(
                coreModule,
                sharedModule,
                module {
                    single<MusicDatabase> { getDatabaseBuilder(null).build() }
                    single { MusicPlayer() }
                },
            )
        }
    }

    val youTubeRepository: YouTubeRepository
        get() = GlobalYouTube.repository
}
