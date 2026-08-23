/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.api.lyrics.MusicVideoLyricsRetimer
import com.metrolist.shared.api.musicvideo.CounterpartPositionMap
import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.api.musicvideo.MusicVideoResult
import com.metrolist.shared.model.AgentInfo
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import org.koin.core.context.GlobalContext

object LyricsState {
    private val lyricsRepository: com.metrolist.shared.repository.LyricsRepository by lazy {
        GlobalContext.get().get()
    }
    private val musicVideoResolver: MusicVideoResolver by lazy {
        GlobalContext.get().get()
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

    /** True when the displayed lyrics have been retimed to the music-video timeline. */
    var mvLyricsRetimed by mutableStateOf(false)

    private var lyricsFetchJob: Job? = null
    private var providerResultsJob: Job? = null
    private var lyricsRetimingJob: Job? = null
    private var lyricsRequestId = 0L

    private val defaultLyricsOrder = LyricsProvider.userConfigurable

    var lyricsProviderOrder by mutableStateOf(
        LyricsProvider.parseUserOrderFromStoredCsv(Settings.shared.lyricsProviderOrder).takeIf { it.isNotEmpty() }
            ?: defaultLyricsOrder,
    )
        private set

    var lyricsEnabledProviders by mutableStateOf(
        LyricsProvider.parseEnabledFromStoredCsv(Settings.shared.lyricsEnabledProviders),
    )
        private set

    private suspend fun resolveMusicVideoIdAndPositionMap(song: SongItem): Pair<String?, CounterpartPositionMap?> {
        val currentMvId = PlayerState.mvVideoId
        val currentPosMap = PlayerState.mvPositionMap
        if (currentMvId != null || currentPosMap != null) {
            return Pair(currentMvId ?: (if (song.isVideoSong) song.id else null), currentPosMap)
        }
        if (song.isVideoSong) {
            return Pair(song.id, null)
        }
        println("[LyricsRetimer] Resolving counterpart music video for songId=${song.id}")
        val resolved =
            runCatching { musicVideoResolver.resolveMusicVideo(song) }
                .onFailure {
                    println("[LyricsRetimer] Music video resolution failed for songId=${song.id}: ${it::class.simpleName}")
                }.getOrNull()
        if (resolved is MusicVideoResult.Found) {
            println(
                "[LyricsRetimer] Resolved counterpart music video: mvId=${resolved.videoId}, hasPositionMap=${resolved.positionMap != null}, source=${resolved.source}",
            )
            PlayerState.mvVideoId = resolved.videoId
            PlayerState.mvPositionMap = resolved.positionMap
            return Pair(resolved.videoId, resolved.positionMap)
        } else {
            println("[LyricsRetimer] Counterpart music video not found for songId=${song.id}")
            return Pair(null, null)
        }
    }

    fun clearLyrics() {
        ++lyricsRequestId
        lyricsFetchJob?.cancel()
        providerResultsJob?.cancel()
        lyricsRetimingJob?.cancel()
        currentLyrics = null
        currentLyricsAgents = emptyMap()
        currentLyricsEntries = emptyList()
        isLyricsLoading = false
        currentLyricsProvider = null
        currentLyricsOffsetMs = 0
        providerResults = emptyList()
        isProviderResultsLoading = false
        providerResultsError = null
        mvLyricsRetimed = false
    }

    fun toggleLyricsDrawer() {
        val showLyrics = !UiState.showLyricsDrawer
        UiState.showLyricsDrawer = showLyrics
        if (showLyrics && currentLyrics == null && !isLyricsLoading) {
            PlayerState.currentTrack?.let(::fetchLyrics)
        }
    }

    fun fetchLyrics(
        song: SongItem,
        skipCache: Boolean = false,
    ) {
        val requestId = ++lyricsRequestId
        lyricsFetchJob?.cancel()
        providerResultsJob?.cancel()
        lyricsRetimingJob?.cancel()
        currentLyrics = null
        currentLyricsAgents = emptyMap()
        currentLyricsEntries = emptyList()
        currentLyricsProvider = null
        currentLyricsOffsetMs = 0
        providerResults = emptyList()
        isProviderResultsLoading = false
        providerResultsError = null
        mvLyricsRetimed = false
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
                    mvLyricsRetimed = false

                    // MV lyrics retiming: only retime when video player is actively enabled/open
                    val isVideoContext =
                        PlayerState.isVideoActive ||
                            UiState.showVideoViewer

                    println(
                        "[LyricsRetimer] fetchLyrics loaded lyrics for songId=${song.id}: " +
                            "isVideoContext=$isVideoContext (isVideoActive=${PlayerState.isVideoActive}, " +
                            "showVideoViewer=${UiState.showVideoViewer}), hasMlxDoc=${document != null}",
                    )

                    if (isVideoContext && document != null) {
                        val (mvId, positionMap) = resolveMusicVideoIdAndPositionMap(song)
                        println(
                            "[LyricsRetimer] fetchLyrics: Initiating retiming for songId=${song.id}, mvId=$mvId, hasPositionMap=${positionMap != null}",
                        )
                        val retimedDoc =
                            if (positionMap != null) {
                                MusicVideoLyricsRetimer.retimeLyricsWithPositionMap(document, positionMap)
                            } else if (mvId != null) {
                                runCatching {
                                    lyricsRepository.getRetimedMvLyrics(
                                        videoId = mvId,
                                        richLyrics = document,
                                        title = song.title,
                                        artist = song.artists.joinToString { it.name },
                                        duration = (song.duration ?: 0) * 1000L,
                                        album = song.album?.name,
                                    )
                                }.onFailure {
                                    println("[LyricsRetimer] fetchLyrics: getRetimedMvLyrics threw exception: ${it.message}")
                                }.getOrNull()
                            } else {
                                null
                            }
                        if (retimedDoc != null && PlayerState.currentTrack?.id == song.id && requestId == lyricsRequestId) {
                            println(
                                "[LyricsRetimer] fetchLyrics: Retiming succeeded (${retimedDoc.lines.size} lines retimed). Updating currentLyricsEntries.",
                            )
                            currentLyricsEntries = lyricsRepository.enrichLyricsEntries(song.id, retimedDoc.lines)
                            currentLyricsAgents = retimedDoc.agents
                            mvLyricsRetimed = true
                        } else {
                            println(
                                "[LyricsRetimer] fetchLyrics: Retiming result=${retimedDoc != null}, trackMatches=${PlayerState.currentTrack?.id == song.id}",
                            )
                        }
                    }
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    if (PlayerState.currentTrack?.id == song.id && requestId == lyricsRequestId) {
                        currentLyrics = "Lyrics not found"
                    }
                } finally {
                    if (PlayerState.currentTrack?.id == song.id && requestId == lyricsRequestId) {
                        isLyricsLoading = false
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
        if (UiState.showLyricsDrawer) PlayerState.currentTrack?.let(::fetchLyrics)
    }

    fun toggleLyricsProvider(
        provider: LyricsProvider,
        enabled: Boolean,
    ) {
        if (provider !in LyricsProvider.userConfigurable) return
        lyricsEnabledProviders = if (enabled) lyricsEnabledProviders + provider else lyricsEnabledProviders - provider
        Settings.shared.lyricsEnabledProviders = lyricsEnabledProviders.joinToString(",") { it.name }
        if (UiState.showLyricsDrawer) PlayerState.currentTrack?.let(::fetchLyrics)
    }

    fun updateLyricsEnabledProviders(providers: List<LyricsProvider>) {
        lyricsEnabledProviders =
            providers.filter { it in LyricsProvider.userConfigurable }.toSet()
        Settings.shared.lyricsEnabledProviders = lyricsEnabledProviders.joinToString(",") { it.name }
        if (UiState.showLyricsDrawer) PlayerState.currentTrack?.let(::fetchLyrics)
    }

    fun retimeCurrentLyricsIfPossible() {
        val song =
            PlayerState.currentTrack ?: run {
                println("[LyricsRetimer] retimeCurrentLyricsIfPossible: currentTrack is null")
                return
            }
        val rawLyricsText =
            currentLyrics ?: run {
                println("[LyricsRetimer] retimeCurrentLyricsIfPossible: currentLyrics is null for songId=${song.id}")
                return
            }
        if (!PlayerState.isVideoActive && !UiState.showVideoViewer) {
            println(
                "[LyricsRetimer] retimeCurrentLyricsIfPossible: video viewer is not active, skipping retiming for songId=${song.id}",
            )
            return
        }
        if (mvLyricsRetimed) {
            println("[LyricsRetimer] retimeCurrentLyricsIfPossible: lyrics are already retimed for songId=${song.id}")
            return
        }
        val document =
            LyricsUtils.parseMlxDocument(rawLyricsText) ?: run {
                println("[LyricsRetimer] retimeCurrentLyricsIfPossible: parseMlxDocument returned null for songId=${song.id}")
                return
            }
        val songId = song.id
        val requestId = lyricsRequestId

        lyricsRetimingJob?.cancel()
        lyricsRetimingJob =
            AppState.scope.launch {
                val (mvId, positionMap) = resolveMusicVideoIdAndPositionMap(song)
                println(
                    "[LyricsRetimer] retimeCurrentLyricsIfPossible: starting retiming job for songId=$songId, mvId=$mvId, hasPositionMap=${positionMap != null}, lines=${document.lines.size}",
                )
                val retimedDoc =
                    if (positionMap != null) {
                        println("[LyricsRetimer] Retiming with positionMap (${positionMap.segments.size} segments)")
                        MusicVideoLyricsRetimer.retimeLyricsWithPositionMap(document, positionMap)
                    } else if (mvId != null) {
                        println(
                            "[LyricsRetimer] Retiming via Unison/subtitle cues: querying lyricsRepository.getRetimedMvLyrics(mvId=$mvId)",
                        )
                        runCatching {
                            lyricsRepository.getRetimedMvLyrics(
                                videoId = mvId,
                                richLyrics = document,
                                title = song.title,
                                artist = song.artists.joinToString { it.name },
                                duration = (song.duration ?: 0) * 1000L,
                                album = song.album?.name,
                            )
                        }.onFailure {
                            println("[LyricsRetimer] getRetimedMvLyrics threw exception: ${it.message}")
                        }.getOrNull()
                    } else {
                        println("[LyricsRetimer] No counterpart music video found for songId=$songId")
                        null
                    }
                if (retimedDoc != null && PlayerState.currentTrack?.id == songId && requestId == lyricsRequestId) {
                    println(
                        "[LyricsRetimer] Successfully retimed lyrics for '$songId' (${retimedDoc.lines.size} lines, first line time=${retimedDoc.lines.firstOrNull()?.time}ms). Updating UI.",
                    )
                    currentLyricsEntries = lyricsRepository.enrichLyricsEntries(songId, retimedDoc.lines)
                    currentLyricsAgents = retimedDoc.agents
                    mvLyricsRetimed = true
                } else {
                    println(
                        "[LyricsRetimer] Retiming job completed without applying: retimedDoc=${retimedDoc != null}, trackMatches=${PlayerState.currentTrack?.id == songId}, reqMatches=${requestId == lyricsRequestId}",
                    )
                }
            }
    }

    fun restoreOriginalLyricsIfRetimed() {
        val song = PlayerState.currentTrack ?: return
        val rawLyricsText = currentLyrics ?: return
        if (!mvLyricsRetimed) return
        val document = LyricsUtils.parseMlxDocument(rawLyricsText) ?: return
        val songId = song.id
        val requestId = lyricsRequestId
        lyricsRetimingJob?.cancel()
        lyricsRetimingJob =
            AppState.scope.launch {
                val enriched = lyricsRepository.enrichLyricsEntries(songId, document.lines)
                if (PlayerState.currentTrack?.id == songId && requestId == lyricsRequestId) {
                    currentLyricsEntries = enriched
                    currentLyricsAgents = document.agents
                    mvLyricsRetimed = false
                    println("[LyricsRetimer] Restored original lyrics for $songId")
                }
            }
    }
}
