package com.metrolist.shared.youtube.di

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.cipher.RemotePlayerConfigStore
import com.metrolist.shared.api.innertube.cipher.YouTubeCipherService
import com.metrolist.shared.youtube.extraction.*
import com.metrolist.shared.youtube.playback.*
import com.metrolist.shared.youtube.strategy.ClientFallbackStrategy
import com.metrolist.shared.youtube.strategy.ContentAwareFallbackStrategy
import org.koin.dsl.module

val sharedModule =
    module {
        single { RemotePlayerConfigStore(get()) }
        single<YtConfigParser> { YtConfigParserImpl(get(), get(), get()) }

        single<ClientFallbackStrategy> { ContentAwareFallbackStrategy() }

        single {
            PlayerClientDirector(
                innerTube = get(),
                fallbackStrategy = get(),
                tokenProvider = get(),
            )
        }

        single { YouTubeCipherService(get()) }

        single<TokenProvider> { PlatformTokenProvider() }

        single {
            InnerTubeExtractor(
                configParser = get(),
                clientDirector = get(),
                cipherService = get(),
                innerTube = get<InnerTube>(),
            )
        }

        single<StreamResolver> { DefaultStreamResolver(get(), get()) }

        single { com.metrolist.shared.state.GlobalYouTube.repository }
        single {
            com.metrolist.shared.repository
                .LyricsRepository(get(), getOrNull())
        }
    }
