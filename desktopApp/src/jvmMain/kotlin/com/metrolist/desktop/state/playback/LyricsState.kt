/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.AgentInfo
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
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
    var currentLyricsOffsetMs by mutableStateOf(0)
    var providerResults by mutableStateOf<List<LyricsProviderResult>>(emptyList())
    var isProviderResultsLoading by mutableStateOf(false)
    var providerResultsError by mutableStateOf<String?>(null)

    private var lyricsFetchJob: Job? = null
    private var providerResultsJob: Job? = null
    private var lyricsRequestId = 0L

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
        val requestId = ++lyricsRequestId
        lyricsFetchJob?.cancel()
        providerResultsJob?.cancel()
        currentLyrics = null
        currentLyricsAgents = emptyMap()
        currentLyricsEntries = emptyList()
        currentLyricsProvider = null
        currentLyricsOffsetMs = 0
        providerResults = emptyList()
        isProviderResultsLoading = false
        providerResultsError = null
        isLyricsLoading = true
        lyricsFetchJob =
            AppState.scope.launch {
                try {
                    val preferred =
                        LyricsProvider.preferredProvidersForFetch(
                            lyricsProviderOrder,
                            lyricsEnabledProviders,
                        )
                    val offsetMs = lyricsRepository.getLyricsOffset(song.id)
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

                    if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch

                    val document = result?.lyrics?.let(LyricsUtils::parseMlxDocument)
                    currentLyrics = result?.lyrics
                    currentLyricsAgents = document?.agents ?: emptyMap()
                    val parsed = document?.lines ?: result?.lyrics?.let(LyricsUtils::parseLyrics).orEmpty()
                    currentLyricsEntries = lyricsRepository.enrichLyricsEntries(song.id, parsed)
                    currentLyricsProvider = result?.provider
                    currentLyricsOffsetMs = offsetMs
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    if (PlayerState.currentTrack?.id == song.id && requestId == lyricsRequestId) {
                        currentLyrics = "Lyrics not found"
                    }
                } finally {
                    if (PlayerState.currentTrack?.id == song.id && requestId == lyricsRequestId) {
                        isLyricsLoading = false
                        val hasLyrics =
                            !currentLyrics.isNullOrBlank() &&
                                currentLyrics != "Lyrics not found" &&
                                (currentLyricsEntries.isNotEmpty() || currentLyrics != null)
                        if (hasLyrics) {
                            if (PlayerState.isExpanded) {
                                UiState.showLyricsDrawer = true
                            }
                        } else {
                            // Give user 2 seconds to read "No lyrics for this track" before auto-closing smoothly
                            kotlinx.coroutines.delay(2000)
                            if (PlayerState.currentTrack?.id == song.id && requestId == lyricsRequestId) {
                                val stillNoLyrics = currentLyrics.isNullOrBlank() || currentLyrics == "Lyrics not found"
                                if (stillNoLyrics) {
                                    UiState.showLyricsDrawer = false
                                }
                            }
                        }
                    }
                }
            }
    }

    fun fetchProviderResults(song: SongItem) {
        providerResultsJob?.cancel()
        providerResultsJob =
            AppState.scope.launch {
                providerResults = emptyList()
                isProviderResultsLoading = true
                providerResultsError = null
                val preferred =
                    LyricsProvider.preferredProvidersForFetch(
                        lyricsProviderOrder,
                        lyricsEnabledProviders,
                    )
                lyricsRepository
                    .getProviderResultsFlow(
                        videoId = song.id,
                        title = song.title,
                        artist = song.artists.joinToString { it.name },
                        duration = (song.duration ?: 0) * 1000,
                        album = song.album?.name,
                        preferredProviders = preferred,
                    ).collect { result ->
                        if (PlayerState.currentTrack?.id != song.id) return@collect
                        providerResults = providerResults + result
                    }
                if (PlayerState.currentTrack?.id == song.id) {
                    isProviderResultsLoading = false
                    providerResultsError = if (providerResults.isEmpty()) "No provider results found" else null
                }
            }
    }

    fun selectProviderResult(
        song: SongItem,
        result: LyricsProviderResult,
    ) {
        val requestId = ++lyricsRequestId
        lyricsFetchJob?.cancel()
        lyricsFetchJob =
            AppState.scope.launch {
                lyricsRepository.selectProviderResult(song.id, result)
                if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                val document = LyricsUtils.parseMlxDocument(result.lyrics)
                val parsed = document?.lines ?: LyricsUtils.parseLyrics(result.lyrics)
                currentLyrics = result.lyrics
                currentLyricsAgents = document?.agents ?: emptyMap()
                currentLyricsEntries = lyricsRepository.enrichLyricsEntries(song.id, parsed)
                currentLyricsProvider = result.providerName
                isLyricsLoading = false
            }
    }

    fun updateLyricsOffset(offsetMs: Int) {
        val songId = PlayerState.currentTrack?.id ?: return
        AppState.scope.launch {
            val clamped = offsetMs.coerceIn(-3000, 3000)
            if (lyricsRepository.setLyricsOffset(songId, clamped) && PlayerState.currentTrack?.id == songId) {
                currentLyricsOffsetMs = clamped
            }
        }
    }

    fun saveCustomLyrics(
        song: SongItem,
        lyricsText: String,
    ) {
        val requestId = ++lyricsRequestId
        lyricsFetchJob?.cancel()
        lyricsFetchJob =
            AppState.scope.launch {
                lyricsRepository.saveCustomLyrics(song.id, lyricsText)
                if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                val document = LyricsUtils.parseMlxDocument(lyricsText)
                val parsed = document?.lines ?: LyricsUtils.parseLyrics(lyricsText)
                currentLyrics = lyricsText
                currentLyricsAgents = document?.agents ?: emptyMap()
                currentLyricsEntries = lyricsRepository.enrichLyricsEntries(song.id, parsed)
                currentLyricsProvider = "Local"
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
