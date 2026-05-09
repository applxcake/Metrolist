/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.composeApp.state
import com.metrolist.shared.settings.Settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.SongItem
import kotlinx.coroutines.launch

object LyricsState {
    private val lyricsRepository: com.metrolist.shared.repository.LyricsRepository by lazy {
        org.koin.core.context.GlobalContext
            .get()
            .get()
    }
    var currentLyrics by mutableStateOf<String?>(null)
    var isLyricsLoading by mutableStateOf(false)
    var currentLyricsProvider by mutableStateOf<String?>(null)

    // Lyrics provider preferences — ordered list with per-provider enable/disable
    private val defaultLyricsOrder =
        listOf(
            LyricsProvider.LRCLIB,
            LyricsProvider.BETTERLYRICS,
            LyricsProvider.SIMPMUSIC,
            LyricsProvider.KUGOU,
            LyricsProvider.LYRICSPLUS,
            LyricsProvider.YOUTUBESUBTITLE,
            LyricsProvider.YOUTUBE,
        )

    var lyricsProviderOrder by mutableStateOf(
        Settings.shared.settings.getStringOrNull("LYRICS_PROVIDER_ORDER")
            ?.split(",")
            ?.mapNotNull { provider: String -> runCatching { LyricsProvider.valueOf(provider.trim()) }.getOrNull() }
            ?.filter { it != LyricsProvider.AUTO }
            ?.takeIf { it.isNotEmpty() }
            ?: defaultLyricsOrder,
    )

    var lyricsEnabledProviders by mutableStateOf(
        Settings.shared.settings.getStringOrNull("LYRICS_ENABLED_PROVIDERS")
            ?.split(",")
            ?.mapNotNull { provider: String -> runCatching { LyricsProvider.valueOf(provider.trim()) }.getOrNull() }
            ?.toSet()
            ?: defaultLyricsOrder.toSet(),
    )

    fun fetchLyrics(song: SongItem) {
        currentLyrics = null
        currentLyricsProvider = null
        isLyricsLoading = true
        AppState.scope.launch {
            try {
                val orderedEnabled = lyricsProviderOrder.filter { it in lyricsEnabledProviders }
                val result =
                    lyricsRepository.getLyrics(
                        videoId = song.id,
                        title = song.title,
                        artist = song.artists.joinToString { it.name },
                        duration = (song.duration ?: 0) * 1000,
                        album = song.album?.name,
                        preferredProviders = orderedEnabled,
                    )

                if (PlayerState.currentTrack?.id != song.id) return@launch

                currentLyrics = result?.lyrics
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
        Settings.shared.settings.putString("LYRICS_PROVIDER_ORDER", order.joinToString(",") { it.toString() })
        PlayerState.currentTrack?.let { fetchLyrics(it) }
    }

    fun toggleLyricsProvider(
        provider: LyricsProvider,
        enabled: Boolean,
    ) {
        lyricsEnabledProviders = if (enabled) lyricsEnabledProviders + provider else lyricsEnabledProviders - provider
        Settings.shared.settings.putString("LYRICS_ENABLED_PROVIDERS", lyricsEnabledProviders.joinToString(",") { it.toString() })
        PlayerState.currentTrack?.let { fetchLyrics(it) }
    }

    fun updateLyricsEnabledProviders(providers: List<LyricsProvider>) {
        lyricsEnabledProviders = providers.toSet()
        Settings.shared.settings.putString("LYRICS_ENABLED_PROVIDERS", providers.joinToString(",") { it.toString() })
        PlayerState.currentTrack?.let { fetchLyrics(it) }
    }
}
