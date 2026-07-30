package com.metrolist.shared.state

import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.cipher.YouTubeCipherService
import com.metrolist.shared.api.innertube.models.YouTubeLocale
import com.metrolist.shared.network.createHttpClient
import com.metrolist.shared.youtube.playback.StreamResolver
import com.metrolist.shared.youtube.playback.TokenProvider
import org.koin.core.context.GlobalContext
import org.koin.dsl.module

val coreModule =
    module {
        single { GlobalYouTube.client }
        single { GlobalYouTube.innerTube }
    }

object GlobalYouTube {
    val client = createHttpClient()
    val innerTube: InnerTube = InnerTube(client)
    val repository: YouTubeRepository = YouTubeRepository(innerTube, ::currentStreamResolver)

    fun updateCookie(cookie: String?) {
        innerTube.cookie = cookie
    }

    fun updateLocale(locale: YouTubeLocale) {
        innerTube.locale = locale
    }

    fun updateSession(
        cookie: String?,
        visitorData: String?,
        dataSyncId: String?,
        authUser: String,
        useLoginForBrowse: Boolean,
    ) {
        innerTube.replaceSession(cookie, visitorData, dataSyncId, authUser, useLoginForBrowse)
    }

    suspend fun close() {
        currentStreamResolver()?.close()
        runCatching { GlobalContext.get().get<YouTubeCipherService>().dispose() }
        runCatching { GlobalContext.get().get<TokenProvider>().close() }
        client.close()
    }
}

private fun currentStreamResolver(): StreamResolver? =
    try {
        GlobalContext.get().get()
    } catch (_: Exception) {
        null
    }

object GlobalInnerTube {
    val client get() = GlobalYouTube.client
    val instance get() = GlobalYouTube.innerTube
}

object GlobalYouTubeRepository {
    val instance get() = GlobalYouTube.repository
    val streamResolver: StreamResolver? get() = currentStreamResolver()
}
