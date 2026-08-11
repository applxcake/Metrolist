package com.metrolist.shared.state

import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.cipher.YouTubeCipherService
import com.metrolist.shared.api.innertube.models.YouTubeLocale
import com.metrolist.shared.network.createHttpClient
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.youtube.playback.StreamResolver
import com.metrolist.shared.youtube.playback.TokenProvider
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
    val innerTube: InnerTube = InnerTube(client)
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

    private val languageToCountry =
        mapOf(
            "ar" to "SA", "bg" to "BG", "ca" to "ES", "cs" to "CZ",
            "da" to "DK", "de" to "DE", "el" to "GR", "en" to "US",
            "es" to "ES", "et" to "EE", "fa" to "IR", "fi" to "FI",
            "fr" to "FR", "he" to "IL", "hi" to "IN", "hr" to "HR",
            "hu" to "HU", "id" to "ID", "is" to "IS", "it" to "IT",
            "ja" to "JP", "ko" to "KR", "lt" to "LT", "lv" to "LV",
            "mk" to "MK", "ms" to "MY", "nl" to "NL", "no" to "NO",
            "pl" to "PL", "pt" to "BR", "ro" to "RO", "ru" to "RU",
            "sk" to "SK", "sl" to "SI", "sq" to "AL", "sr" to "RS",
            "sv" to "SE", "th" to "TH", "tl" to "PH", "tr" to "TR",
            "uk" to "UA", "vi" to "VN", "zh" to "CN",
        )

    fun applyContentRegion(
        contentCountry: String,
        contentLanguage: String,
        systemCountry: String,
        systemLanguage: String,
        settings: Settings = Settings.shared,
    ) {
        val resolvedHl = if (contentLanguage == SYSTEM) systemLanguage else contentLanguage
        val resolvedGl =
            if (contentCountry != SYSTEM) {
                contentCountry
            } else if (contentLanguage != SYSTEM) {
                languageToCountry[resolvedHl.lowercase()] ?: systemCountry
            } else {
                systemCountry
            }

        if (resolvedGl != settings.lastResolvedContentCountry) {
            settings.lastResolvedContentCountry = resolvedGl
            settings.visitorData = ""
            innerTube.visitorData = ""
        }
        settings.lastHomePageJson = ""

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
