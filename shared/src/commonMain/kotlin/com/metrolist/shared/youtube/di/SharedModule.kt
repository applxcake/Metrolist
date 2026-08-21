package com.metrolist.shared.youtube.di

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.cipher.RemotePlayerConfigStore
import com.metrolist.shared.api.innertube.cipher.YouTubeCipherService
import com.metrolist.shared.api.lyrics.LyricsClient
import com.metrolist.shared.api.lyrics.LyricsTranslationClient
import com.metrolist.shared.api.lyrics.YouTubeLyricsApi
import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.youtube.extraction.InnerTubeExtractor
import com.metrolist.shared.youtube.extraction.PlayerClientDirector
import com.metrolist.shared.youtube.extraction.StreamExtractor
import com.metrolist.shared.youtube.extraction.YtConfigParser
import com.metrolist.shared.youtube.extraction.YtConfigParserImpl
import com.metrolist.shared.youtube.logging.MetrolistInnerTubeLogger
import com.metrolist.shared.youtube.lyrics.InnerTubeLyricsApi
import com.metrolist.shared.youtube.playback.DefaultStreamResolver
import com.metrolist.shared.youtube.playback.MetrolistPlayerConfigRepository
import com.metrolist.shared.youtube.playback.PlatformTokenProvider
import com.metrolist.shared.youtube.playback.StreamResolver
import com.metrolist.shared.youtube.playback.TokenProvider
import com.metrolist.shared.youtube.strategy.ClientFallbackStrategy
import com.metrolist.shared.youtube.strategy.ClientHealthTracker
import com.metrolist.shared.youtube.strategy.ContentAwareFallbackStrategy
import kotlinx.serialization.json.Json
import org.koin.dsl.module

val sharedModule =
    module {
        single {
            Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
            }
        }
        single { RemotePlayerConfigStore(get(), MetrolistPlayerConfigRepository, MetrolistInnerTubeLogger) }
        single<YtConfigParser> { YtConfigParserImpl(get(), get(), get()) }

        single { ClientHealthTracker() }
        single<ClientFallbackStrategy> { ContentAwareFallbackStrategy(get()) }

        single {
            PlayerClientDirector(
                innerTube = get(),
                fallbackStrategy = get(),
                tokenProvider = get(),
                clientHealthTracker = get(),
            )
        }

        single { YouTubeCipherService(get(), get(), MetrolistInnerTubeLogger) }

        single<TokenProvider> { PlatformTokenProvider() }

        single<StreamExtractor> {
            InnerTubeExtractor(
                configParser = get(),
                clientDirector = get(),
                cipherService = get(),
                innerTube = get<InnerTube>(),
            )
        }

        single<StreamResolver> {
            DefaultStreamResolver(
                extractor = get(),
                innerTube = get(),
                tokenProvider = getOrNull(),
                clientHealthTracker = get(),
                playerConfigRefresh = { get<YouTubeCipherService>().refreshAfterStreamRejection() },
                musicVideoResolver = get(),
            )
        }

        single<MusicVideoResolver> { MusicVideoResolver() }

        single { com.metrolist.shared.state.GlobalYouTube.repository }
        single<YouTubeLyricsApi> { InnerTubeLyricsApi(get()) }
        single { LyricsClient(get(), get()) }
        single<com.metrolist.shared.api.lyrics.LyricsFetcher> { get<LyricsClient>() }
        single { LyricsTranslationClient(get()) }
        single {
            com.metrolist.shared.repository
                .LyricsRepository(get(), get(), getOrNull())
        }
    }
