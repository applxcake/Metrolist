package com.metrolist.shared.repository

import com.metrolist.shared.api.lyrics.LyricsClient
import com.metrolist.shared.api.lyrics.LyricsFetcher
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.api.lyrics.YouTubeLyricsApi
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.youtube.lyrics.InnerTubeLyricsApi
import org.koin.dsl.module

val repositoryModule =
    module {
        single { GlobalYouTube.repository }
        single<YouTubeLyricsApi> { InnerTubeLyricsApi(GlobalYouTube.innerTube) }
        single { LyricsClient(GlobalYouTube.client, get()) }
        single<LyricsFetcher> { get<LyricsClient>() }
        single { LyricsTranslationClient(GlobalYouTube.client) }
        single { LyricsRepository(get(), get(), getOrNull()) }
    }
