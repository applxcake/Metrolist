package com.metrolist.shared.state

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.cipher.YouTubeCipherService
import com.metrolist.innertubex.extraction.TokenProvider
import com.metrolist.innertubex.models.YouTubeLocale
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.network.createHttpClient
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.youtube.logging.MetrolistInnerTubeLogger
import com.metrolist.shared.youtube.playback.StreamResolver
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.koin.core.context.GlobalContext
import org.koin.dsl.module

val coreModule =
    module {
        single { GlobalYouTube.client }
        single { GlobalYouTube.innerTube }
    }

object GlobalYouTube {
    val client = createHttpClient()
    val innerTube: InnerTube = InnerTube(client, logger = MetrolistInnerTubeLogger)
    val repository: YouTubeRepository = YouTubeRepository(innerTube, ::currentStreamResolver)

    private val _regionApplied =
        MutableSharedFlow<YouTubeLocale>(
            replay = 0,
            extraBufferCapacity = 16,
            onBufferOverflow = BufferOverflow.DROP_OLDEST,
        )
    val regionApplied: SharedFlow<YouTubeLocale> = _regionApplied.asSharedFlow()

    fun updateCookie(cookie: String?) {
        innerTube.cookie = cookie
    }

    fun updateLocale(locale: YouTubeLocale) {
        innerTube.locale = locale
    }

    fun updateRegionOverride(active: Boolean) {
        innerTube.regionOverrideActive = active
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

    fun applyContentRegion(
        contentCountry: String,
        contentLanguage: String,
        systemCountry: String,
        systemLanguage: String,
        settings: Settings = Settings.shared,
    ) {
        val resolvedHl = if (contentLanguage == SYSTEM) systemLanguage else contentLanguage
        val resolvedGl = if (contentCountry != SYSTEM) contentCountry else systemCountry

        if (resolvedGl != settings.lastResolvedContentCountry) {
            settings.lastResolvedContentCountry = resolvedGl
            settings.visitorData = ""
            settings.lastHomePageJson = ""
            innerTube.visitorData = ""
        }
        if (resolvedHl != settings.lastResolvedContentLanguage) {
            settings.lastResolvedContentLanguage = resolvedHl
            settings.lastHomePageJson = ""
        }

        innerTube.locale = YouTubeLocale(gl = resolvedGl, hl = resolvedHl)
        innerTube.regionOverrideActive = true

        Logger.i(
            "ContentRegion",
            "applied hl=$resolvedHl gl=$resolvedGl " +
                "(contentLanguage=$contentLanguage contentCountry=$contentCountry " +
                "systemLanguage=$systemLanguage systemCountry=$systemCountry)",
        )
        _regionApplied.tryEmit(YouTubeLocale(gl = resolvedGl, hl = resolvedHl))
    }

    const val SYSTEM = "SYSTEM"

    suspend fun close() {
        currentStreamResolver()?.close()
        runCatching { GlobalContext.getOrNull()?.getOrNull<YouTubeCipherService>()?.dispose() }
        runCatching { GlobalContext.getOrNull()?.getOrNull<TokenProvider>()?.close() }
        innerTube.close()
        client.close()
    }
}

private fun currentStreamResolver(): StreamResolver? =
    try {
        GlobalContext.getOrNull()?.getOrNull()
    } catch (e: Exception) {
        Logger.w("GlobalYouTube", "Failed to resolve StreamResolver: ${e.message}")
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
