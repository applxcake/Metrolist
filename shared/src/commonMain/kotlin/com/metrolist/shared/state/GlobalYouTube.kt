package com.metrolist.shared.state

import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.models.YouTubeLocale
import com.metrolist.shared.network.createHttpClient
import com.metrolist.shared.youtube.playback.StreamResolver
import org.koin.dsl.module

val coreModule =
    module {
        single { GlobalYouTube.client }
        single { GlobalYouTube.innerTube }
    }

object GlobalYouTube {
    val client = createHttpClient()
    val innerTube: InnerTube = InnerTube(client)
    val repository: YouTubeRepository = YouTubeRepository(innerTube)

    fun updateCookie(cookie: String?) {
        innerTube.cookie = cookie
    }

    fun updateLocale(locale: YouTubeLocale) {
        innerTube.locale = locale
    }

    fun close() {
        client.close()
    }
}

object GlobalInnerTube {
    val client get() = GlobalYouTube.client
    val instance get() = GlobalYouTube.innerTube
}

object GlobalYouTubeRepository {
    val instance get() = GlobalYouTube.repository
    val streamResolver: StreamResolver? get() =
        try {
            org.koin.core.context.GlobalContext
                .get()
                .get()
        } catch (_: Exception) {
            null
        }
}
