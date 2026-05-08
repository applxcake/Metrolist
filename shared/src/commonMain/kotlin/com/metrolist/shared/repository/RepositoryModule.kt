package com.metrolist.shared.repository

import com.metrolist.shared.state.GlobalYouTube
import org.koin.dsl.module

val repositoryModule =
    module {
        single { GlobalYouTube.repository }
        single { LyricsRepository(get(), getOrNull()) }
    }
