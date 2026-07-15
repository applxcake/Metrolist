/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state
import com.metrolist.shared.settings.Settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.AgentInfo
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.launch

object LyricsState {
    private val lyricsRepository: com.metrolist.shared.repository.LyricsRepository by lazy {
        org.koin.core.context.GlobalContext
            .get()
            .get()
    }
    var currentLyrics by mutableStateOf<String?>(null)
    var currentLyricsAgents by mutableStateOf<Map<String, AgentInfo>>(emptyMap())
    var currentLyricsEntries by mutableStateOf<List<LyricsEntry>>(emptyList())
    var isLyricsLoading by mutableStateOf(false)
    var currentLyricsProvider by mutableStateOf<String?>(null)

    private val defaultLyricsOrder = LyricsProvider.userConfigurable

    var lyricsProviderOrder by mutableStateOf(
        LyricsProvider.parseUserOrderFromStoredCsv(Settings.shared.lyricsProviderOrder).takeIf { it.isNotEmpty() }
            ?: defaultLyricsOrder,
    )

    var lyricsEnabledProviders by mutableStateOf(
        LyricsProvider.parseEnabledFromStoredCsv(Settings.shared.lyricsEnabledProviders),
    )

    fun fetchLyrics(
        song: SongItem,
        skipCache: Boolean = false,
    ) {
        currentLyrics = null
        currentLyricsAgents = emptyMap()
        currentLyricsEntries = emptyList()
        currentLyricsProvider = null
        isLyricsLoading = true
        AppState.scope.launch {
            try {
                val preferred =
                    LyricsProvider.preferredProvidersForFetch(
                        lyricsProviderOrder,
                        lyricsEnabledProviders,
                    )
                val result =
                    lyricsRepository.getLyrics(
                        videoId = song.id,
                        title = song.title,
                        artist = song.artists.joinToString { it.name },
                        duration = (song.duration ?: 0) * 1000,
                        album = song.album?.name,
                        preferredProviders = preferred,
                        skipCache = skipCache,
                    )

                if (PlayerState.currentTrack?.id != song.id) return@launch

                val document = result?.lyrics?.let(LyricsUtils::parseMlxDocument)
                currentLyrics = result?.lyrics
                currentLyricsAgents = document?.agents ?: emptyMap()
                currentLyricsEntries = lyricsRepository.enrichLyricsEntries(song.id, document?.lines.orEmpty())
                currentLyricsProvider = result?.provider
            } catch (_: Exception) {
                if (PlayerState.currentTrack?.id == song.id) {
                    currentLyrics = "Lyrics not found"
                }
            } finally {
                if (PlayerState.currentTrack?.id == song.id) {
                    isLyricsLoading = false
                }
            }
        }
    }

    fun updateLyricsProviderOrder(order: List<LyricsProvider>) {
        lyricsProviderOrder = order
        Settings.shared.lyricsProviderOrder = order.joinToString(",") { it.name }
        PlayerState.currentTrack?.let { fetchLyrics(it) }
    }

    fun toggleLyricsProvider(
        provider: LyricsProvider,
        enabled: Boolean,
    ) {
        if (provider !in LyricsProvider.userConfigurable) return
        lyricsEnabledProviders = if (enabled) lyricsEnabledProviders + provider else lyricsEnabledProviders - provider
        Settings.shared.lyricsEnabledProviders = lyricsEnabledProviders.joinToString(",") { it.name }
        PlayerState.currentTrack?.let { fetchLyrics(it) }
    }

    fun updateLyricsEnabledProviders(providers: List<LyricsProvider>) {
        lyricsEnabledProviders =
            providers.filter { it in LyricsProvider.userConfigurable }.toSet()
        Settings.shared.lyricsEnabledProviders = lyricsEnabledProviders.joinToString(",") { it.name }
        PlayerState.currentTrack?.let { fetchLyrics(it) }
    }
}
