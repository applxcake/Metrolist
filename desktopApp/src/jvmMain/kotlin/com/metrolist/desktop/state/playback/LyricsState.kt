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
import com.metrolist.shared.repository.LOCAL_LYRICS_PROVIDER
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.context.GlobalContext

object LyricsState {
    private val lyricsRepository: LyricsRepository by lazy {
        GlobalContext.get().get()
    }
    private val musicVideoResolver: MusicVideoResolver by lazy {
        GlobalContext.get().get()
    }
    var currentLyrics by mutableStateOf<String?>(null)
    var currentLyricsAgents by mutableStateOf<Map<String, AgentInfo>>(emptyMap())
    var currentLyricsSongwriters by mutableStateOf<List<String>>(emptyList())
    var currentLyricsEntries by mutableStateOf<List<LyricsEntry>>(emptyList())
    var isLyricsLoading by mutableStateOf(false)
    var translationFailed by mutableStateOf(false)
    var currentLyricsProvider by mutableStateOf<String?>(null)
    var currentLyricsOffsetMs by mutableStateOf(0)
    var providerResults by mutableStateOf<List<LyricsProviderResult>>(emptyList())
    var isProviderResultsLoading by mutableStateOf(false)
    var currentLyricsSongId by mutableStateOf<String?>(null)

    /** True when the displayed lyrics have been retimed to the music-video timeline. */
    var mvLyricsRetimed by mutableStateOf(false)

    private var lyricsFetchJob: Job? = null
    private var providerResultsJob: Job? = null
    private var lyricsRetimingJob: Job? = null
    private var lyricsRequestId = 0L
    private var providerResultsRequestId = 0L
    private var lyricsRequestKey: String? = null

    private val defaultLyricsOrder = LyricsProvider.userConfigurable

    val lyricsProviderOrder: List<LyricsProvider>
        get() =
            LyricsProvider.parseUserOrderFromStoredCsv(Settings.shared.lyricsProviderOrder).takeIf { it.isNotEmpty() }
                ?: defaultLyricsOrder

    val lyricsEnabledProviders: Set<LyricsProvider>
        get() = LyricsProvider.parseEnabledFromStoredCsv(Settings.shared.lyricsEnabledProviders)

    private suspend fun resolveMusicVideoIdAndPositionMap(song: SongItem): Pair<String?, CounterpartPositionMap?> {
        val currentMvId = PlayerState.mvVideoId
        val currentPosMap = PlayerState.mvPositionMap
        if (currentMvId != null || currentPosMap != null) {
            return Pair(currentMvId ?: (if (song.isVideoSong) song.id else null), currentPosMap)
        }
        if (song.isVideoSong) {
            return Pair(song.id, null)
        }
        if (PlayerState.mvResolutionFailedForSong == song.id) {
            return Pair(null, null)
        }
        Logger.i("LyricsRetimer", "Resolving counterpart music video for songId=${song.id}")
        val resolved =
            runCatching { musicVideoResolver.resolveMusicVideo(song) }
                .onFailure {
                    Logger.w("LyricsRetimer", "Music video resolution failed for songId=${song.id}: ${it::class.simpleName}")
                }.getOrNull()
        if (resolved is MusicVideoResult.Found && resolved.videoId != song.id) {
            Logger.i(
                "LyricsRetimer",
                "Resolved counterpart music video: mvId=${resolved.videoId}, hasPositionMap=${resolved.positionMap != null}, source=${resolved.source}",
            )
            PlayerState.mvVideoId = resolved.videoId
            PlayerState.mvPositionMap = resolved.positionMap
            return Pair(resolved.videoId, resolved.positionMap)
        } else {
            PlayerState.mvResolutionFailedForSong = song.id
            return Pair(null, null)
        }
    }

    fun isMvActive(song: SongItem? = PlayerState.currentTrack): Boolean {
        if (song == null) return false
        return song.isVideoSong ||
            PlayerState.isVideoActive ||
            UiState.showVideoViewer ||
            UiState.showVideoFullscreen
    }

    fun activeLyricsVideoId(song: SongItem): String =
        if (isMvActive(song)) {
            PlayerState.mvVideoId ?: song.id
        } else {
            song.id
        }

    fun syncLyricsOffsetForVideoMode() {
        val song = PlayerState.currentTrack ?: return
        val targetId = activeLyricsVideoId(song)
        AppState.scope.launch {
            val offset = lyricsRepository.getLyricsOffset(targetId)
            if (PlayerState.currentTrack?.id == song.id) {
                currentLyricsOffsetMs = offset
            }
        }
    }

    fun clearLyrics() {
        ++lyricsRequestId
        ++providerResultsRequestId
        lyricsRequestKey = null
        lyricsFetchJob?.cancel()
        providerResultsJob?.cancel()
        lyricsRetimingJob?.cancel()
        currentLyrics = null
        currentLyricsAgents = emptyMap()
        currentLyricsSongwriters = emptyList()
        currentLyricsEntries = emptyList()
        translationFailed = false
        currentLyricsSongId = null
        isLyricsLoading = false
        currentLyricsProvider = null
        currentLyricsOffsetMs = 0
        providerResults = emptyList()
        isProviderResultsLoading = false
        mvLyricsRetimed = false
        PlayerState.mvResolutionFailedForSong = null
        PlayerState.mvVideoId = null
        PlayerState.mvPositionMap = null
    }

    fun toggleLyricsDrawer() {
        val showLyrics = !UiState.showLyricsDrawer
        UiState.showLyricsDrawer = showLyrics
        if (showLyrics) UiState.showDeviceConnectPanel = false
        if (showLyrics && currentLyrics == null && !isLyricsLoading) {
            PlayerState.currentTrack?.let(::fetchLyrics)
        }
    }

    fun fetchLyrics(
        song: SongItem,
        skipCache: Boolean = false,
    ) {
        val requestKey = "${song.id}\u0000$lyricsProviderOrder\u0000$lyricsEnabledProviders"
        if (!skipCache && lyricsRequestKey == requestKey) return
        lyricsRequestKey = requestKey
        val requestId = ++lyricsRequestId
        ++providerResultsRequestId
        val previousFetchJob = lyricsFetchJob
        val previousRetimeJob = lyricsRetimingJob
        previousFetchJob?.cancel()
        providerResultsJob?.cancel()
        previousRetimeJob?.cancel()
        currentLyrics = null
        currentLyricsAgents = emptyMap()
        currentLyricsSongwriters = emptyList()
        currentLyricsEntries = emptyList()
        translationFailed = false
        currentLyricsSongId = song.id
        currentLyricsProvider = null
        currentLyricsOffsetMs = 0
        providerResults = emptyList()
        isProviderResultsLoading = false
        mvLyricsRetimed = false
        isLyricsLoading = true
        lyricsFetchJob =
            AppState.scope.launch {
                withContext(Dispatchers.IO) {
                    previousFetchJob?.join()
                    previousRetimeJob?.join()
                }
                if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                try {
                    val preferred =
                        LyricsProvider.preferredProvidersForFetch(
                            lyricsProviderOrder,
                            lyricsEnabledProviders,
                        )
                    val offsetMs = withContext(Dispatchers.IO) { lyricsRepository.getLyricsOffset(activeLyricsVideoId(song)) }
                    val result =
                        withContext(Dispatchers.IO) {
                            lyricsRepository.getLyrics(
                                videoId = song.id,
                                title = song.title,
                                artist = song.artists.joinToString { it.name },
                                duration = (song.duration ?: 0) * 1000,
                                album = song.album?.name,
                                preferredProviders = preferred,
                                skipCache = skipCache,
                            )
                        }

                    if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch

                    val document = withContext(Dispatchers.Default) { result?.lyrics?.let(LyricsUtils::parseMlxDocument) }
                    val parsed =
                        document?.lines
                            ?: withContext(Dispatchers.Default) { result?.lyrics?.let(LyricsUtils::parseLyrics).orEmpty() }
                    if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                    currentLyrics = result?.lyrics
                    currentLyricsAgents = document?.agents ?: emptyMap()
                    val mlxSongwriters = document?.song?.songwriters.orEmpty()
                    currentLyricsSongwriters = mlxSongwriters
                    currentLyricsEntries = parsed
                    currentLyricsProvider = result?.provider
                    currentLyricsOffsetMs = offsetMs
                    mvLyricsRetimed = false

                    if (mlxSongwriters.isEmpty()) {
                        val ytSongwriters = withContext(Dispatchers.IO) { lyricsRepository.getSongwriters(song.id) }
                        if (PlayerState.currentTrack?.id == song.id && requestId == lyricsRequestId && ytSongwriters.isNotEmpty()) {
                            currentLyricsSongwriters = ytSongwriters
                        }
                    }

                    val enriched = enrichLyrics(song.id, parsed, requestId)
                    if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                    if (enriched != parsed) currentLyricsEntries = enriched

                    // MV lyrics retiming: only retime when video player is actively enabled/open, or if the played item is a music video
                    val isVideoContext =
                        song.isVideoSong ||
                            PlayerState.isVideoActive ||
                            UiState.showVideoViewer ||
                            UiState.showVideoFullscreen

                    Logger.i(
                        "LyricsRetimer",
                        "fetchLyrics loaded lyrics for songId=${song.id}: isVideoContext=$isVideoContext " +
                            "(isVideoSong=${song.isVideoSong}, isVideoActive=${PlayerState.isVideoActive}, " +
                            "showVideoViewer=${UiState.showVideoViewer}, showVideoFullscreen=${UiState.showVideoFullscreen}), " +
                            "hasMlxDoc=${document != null}",
                    )

                    if (isVideoContext && document != null) {
                        val (mvId, positionMap) = resolveMusicVideoIdAndPositionMap(song)
                        Logger.i(
                            "LyricsRetimer",
                            "fetchLyrics: Initiating retiming for songId=${song.id}, mvId=$mvId, hasPositionMap=${positionMap != null}",
                        )
                        val retimedDoc =
                            if (positionMap != null) {
                                withContext(Dispatchers.Default) {
                                    MusicVideoLyricsRetimer.retimeLyricsWithPositionMap(document, positionMap)
                                }
                            } else if (mvId != null) {
                                runCatching {
                                    withContext(Dispatchers.IO) {
                                        lyricsRepository.getRetimedMvLyrics(
                                            videoId = mvId,
                                            richLyrics = document,
                                            title = song.title,
                                            artist = song.artists.joinToString { it.name },
                                            duration = (song.duration ?: 0) * 1000L,
                                            album = song.album?.name,
                                        )
                                    }
                                }.onFailure {
                                    Logger.w("LyricsRetimer", "fetchLyrics: getRetimedMvLyrics failed: ${it::class.simpleName}")
                                }.getOrNull()
                            } else {
                                null
                            }
                        if (retimedDoc != null && PlayerState.currentTrack?.id == song.id && requestId == lyricsRequestId) {
                            Logger.i(
                                "LyricsRetimer",
                                "fetchLyrics: Retiming succeeded (${retimedDoc.lines.size} lines retimed). Updating currentLyricsEntries.",
                            )
                            val enrichedRetimed =
                                enrichLyrics(song.id, retimedDoc.lines, requestId)
                            if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                            currentLyricsEntries = enrichedRetimed
                            currentLyricsAgents = retimedDoc.agents
                            currentLyricsSongwriters = retimedDoc.song.songwriters
                            mvLyricsRetimed = true
                        } else {
                            Logger.i(
                                "LyricsRetimer",
                                "fetchLyrics: Retiming result=${retimedDoc != null}, trackMatches=${PlayerState.currentTrack?.id == song.id}",
                            )
                        }
                    }
                } catch (error: Exception) {
                    if (error is CancellationException) throw error
                    if (PlayerState.currentTrack?.id == song.id && requestId == lyricsRequestId) {
                        currentLyrics = null
                        currentLyricsEntries = emptyList()
                    }
                } finally {
                    if (PlayerState.currentTrack?.id == song.id && requestId == lyricsRequestId) {
                        isLyricsLoading = false
                    }
                }
            }
    }

    fun fetchProviderResults(song: SongItem) {
        val requestId = ++providerResultsRequestId
        providerResultsJob?.cancel()
        providerResultsJob =
            AppState.scope.launch {
                providerResults = emptyList()
                isProviderResultsLoading = true
                try {
                    val preferred =
                        LyricsProvider.preferredProvidersForFetch(
                            lyricsProviderOrder,
                            lyricsEnabledProviders,
                        )
                    withContext(Dispatchers.IO) {
                        lyricsRepository
                            .getProviderResultsFlow(
                                videoId = song.id,
                                title = song.title,
                                artist = song.artists.joinToString { it.name },
                                duration = (song.duration ?: 0) * 1000,
                                album = song.album?.name,
                                preferredProviders = preferred,
                            ).collect { result ->
                                if (requestId != providerResultsRequestId || PlayerState.currentTrack?.id != song.id) {
                                    return@collect
                                }
                                // Switch back to Main to write Compose state
                                withContext(Dispatchers.Main) {
                                    providerResults = providerResults + result
                                }
                            }
                    }
                } finally {
                    if (requestId == providerResultsRequestId && PlayerState.currentTrack?.id == song.id) {
                        isProviderResultsLoading = false
                    }
                }
            }
    }

    fun selectProviderResult(
        song: SongItem,
        result: LyricsProviderResult,
    ) {
        val requestId = ++lyricsRequestId
        ++providerResultsRequestId
        val previousFetchJob = lyricsFetchJob
        val previousRetimeJob = lyricsRetimingJob
        previousFetchJob?.cancel()
        previousRetimeJob?.cancel()
        providerResultsJob?.cancel()
        isLyricsLoading = true
        translationFailed = false
        isProviderResultsLoading = false
        lyricsFetchJob =
            AppState.scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        previousFetchJob?.join()
                        previousRetimeJob?.join()
                    }
                    if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                    withContext(Dispatchers.IO) { lyricsRepository.selectProviderResult(song.id, result) }
                    if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                    val document = withContext(Dispatchers.Default) { LyricsUtils.parseMlxDocument(result.lyrics) }
                    val parsed = document?.lines ?: withContext(Dispatchers.Default) { LyricsUtils.parseLyrics(result.lyrics) }
                    if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                    currentLyrics = result.lyrics
                    currentLyricsAgents = document?.agents ?: emptyMap()
                    val mlxSongwriters = document?.song?.songwriters.orEmpty()
                    currentLyricsSongwriters = mlxSongwriters
                    currentLyricsEntries = parsed
                    currentLyricsProvider = result.providerName
                    mvLyricsRetimed = false

                    if (mlxSongwriters.isEmpty()) {
                        val ytSongwriters = withContext(Dispatchers.IO) { lyricsRepository.getSongwriters(song.id) }
                        if (PlayerState.currentTrack?.id == song.id && requestId == lyricsRequestId && ytSongwriters.isNotEmpty()) {
                            currentLyricsSongwriters = ytSongwriters
                        }
                    }
                    val enriched = enrichLyrics(song.id, parsed, requestId)
                    if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                    if (enriched != parsed) currentLyricsEntries = enriched
                    retimeCurrentLyricsIfPossible()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    Logger.e("LyricsState", "Failed to select lyrics provider ${result.providerName}", error)
                } finally {
                    if (PlayerState.currentTrack?.id == song.id && requestId == lyricsRequestId) {
                        isLyricsLoading = false
                    }
                }
            }
    }

    fun updateLyricsOffset(offsetMs: Int) {
        val song = PlayerState.currentTrack ?: return
        val songId = song.id
        val targetId = activeLyricsVideoId(song)
        AppState.scope.launch {
            val clamped = offsetMs.coerceIn(-3000, 3000)
            val saved = withContext(Dispatchers.IO) { lyricsRepository.setLyricsOffset(targetId, clamped) }
            if (saved && PlayerState.currentTrack?.id == songId) {
                currentLyricsOffsetMs = clamped
            }
        }
    }

    fun saveCustomLyrics(
        song: SongItem,
        lyricsText: String,
    ) {
        val requestId = ++lyricsRequestId
        val previousFetchJob = lyricsFetchJob
        val previousRetimeJob = lyricsRetimingJob
        previousFetchJob?.cancel()
        previousRetimeJob?.cancel()
        isLyricsLoading = false
        translationFailed = false
        lyricsFetchJob =
            AppState.scope.launch {
                withContext(Dispatchers.IO) {
                    previousFetchJob?.join()
                    previousRetimeJob?.join()
                }
                if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                withContext(Dispatchers.IO) { lyricsRepository.saveCustomLyrics(song.id, lyricsText) }
                if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                val document = withContext(Dispatchers.Default) { LyricsUtils.parseMlxDocument(lyricsText) }
                val parsed = document?.lines ?: withContext(Dispatchers.Default) { LyricsUtils.parseLyrics(lyricsText) }
                if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                currentLyrics = lyricsText
                currentLyricsAgents = document?.agents ?: emptyMap()
                currentLyricsSongwriters = document?.song?.songwriters ?: emptyList()
                currentLyricsEntries = parsed
                currentLyricsProvider = LOCAL_LYRICS_PROVIDER
                mvLyricsRetimed = false
                val enriched = enrichLyrics(song.id, parsed, requestId)
                if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                if (enriched != parsed) currentLyricsEntries = enriched
                retimeCurrentLyricsIfPossible()
            }
    }

    private suspend fun enrichLyrics(
        songId: String,
        entries: List<LyricsEntry>,
        requestId: Long,
    ): List<LyricsEntry> {
        var failed = false
        val enriched =
            withContext(Dispatchers.IO) {
                lyricsRepository.enrichLyricsEntries(songId, entries) { failed = true }
            }
        withContext(Dispatchers.Main) {
            if (PlayerState.currentTrack?.id == songId && requestId == lyricsRequestId) translationFailed = failed
        }
        return enriched
    }

    fun updateLyricsProviderOrder(order: List<LyricsProvider>) {
        Settings.shared.lyricsProviderOrder = order.joinToString(",") { it.name }
        if (UiState.showLyricsDrawer) PlayerState.currentTrack?.let(::fetchLyrics)
    }

    fun toggleLyricsProvider(
        provider: LyricsProvider,
        enabled: Boolean,
    ) {
        if (provider !in LyricsProvider.userConfigurable) return
        val current = lyricsEnabledProviders
        val updated = if (enabled) current + provider else current - provider
        Settings.shared.lyricsEnabledProviders =
            if (updated.isEmpty()) {
                "NONE"
            } else {
                lyricsProviderOrder.filter { it in updated }.joinToString(",") { it.name }
            }
        if (UiState.showLyricsDrawer) PlayerState.currentTrack?.let(::fetchLyrics)
    }

    fun updateLyricsEnabledProviders(providers: List<LyricsProvider>) {
        val filtered = providers.filter { it in LyricsProvider.userConfigurable }.toSet()
        Settings.shared.lyricsEnabledProviders =
            if (filtered.isEmpty()) {
                "NONE"
            } else {
                lyricsProviderOrder.filter { it in filtered }.joinToString(",") { it.name }
            }
        if (UiState.showLyricsDrawer) PlayerState.currentTrack?.let(::fetchLyrics)
    }

    fun retimeCurrentLyricsIfPossible() {
        val song =
            PlayerState.currentTrack ?: run {
                return
            }
        val rawLyricsText =
            currentLyrics ?: run {
                return
            }
        if (!song.isVideoSong && !PlayerState.isVideoActive && !UiState.showVideoViewer && !UiState.showVideoFullscreen) {
            return
        }
        if (mvLyricsRetimed) {
            return
        }
        val songId = song.id
        val requestId = lyricsRequestId

        lyricsRetimingJob?.cancel()
        lyricsRetimingJob =
            AppState.scope.launch {
                val document = withContext(Dispatchers.Default) { LyricsUtils.parseMlxDocument(rawLyricsText) } ?: return@launch
                val (mvId, positionMap) = resolveMusicVideoIdAndPositionMap(song)
                val retimedDoc =
                    if (positionMap != null) {
                        withContext(Dispatchers.Default) {
                            MusicVideoLyricsRetimer.retimeLyricsWithPositionMap(document, positionMap)
                        }
                    } else if (mvId != null) {
                        runCatching {
                            withContext(Dispatchers.IO) {
                                lyricsRepository.getRetimedMvLyrics(
                                    videoId = mvId,
                                    richLyrics = document,
                                    title = song.title,
                                    artist = song.artists.joinToString { it.name },
                                    duration = (song.duration ?: 0) * 1000L,
                                    album = song.album?.name,
                                )
                            }
                        }.onFailure {
                        }.getOrNull()
                    } else {
                        null
                    }
                if (retimedDoc != null && PlayerState.currentTrack?.id == songId && requestId == lyricsRequestId) {
                    val enriched = enrichLyrics(songId, retimedDoc.lines, requestId)
                    if (PlayerState.currentTrack?.id == songId && requestId == lyricsRequestId) {
                        currentLyricsEntries = enriched
                        currentLyricsAgents = retimedDoc.agents
                        currentLyricsSongwriters = retimedDoc.song.songwriters.takeIf { it.isNotEmpty() } ?: currentLyricsSongwriters
                        mvLyricsRetimed = true
                    }
                }
            }
    }

    fun restoreOriginalLyricsIfRetimed() {
        val song = PlayerState.currentTrack ?: return
        if (song.isVideoSong) return
        val rawLyricsText = currentLyrics ?: return
        if (!mvLyricsRetimed) return
        val songId = song.id
        val requestId = lyricsRequestId
        lyricsRetimingJob?.cancel()
        lyricsRetimingJob =
            AppState.scope.launch {
                val document = withContext(Dispatchers.Default) { LyricsUtils.parseMlxDocument(rawLyricsText) } ?: return@launch
                val enriched = enrichLyrics(songId, document.lines, requestId)
                if (PlayerState.currentTrack?.id == songId && requestId == lyricsRequestId) {
                    currentLyricsEntries = enriched
                    currentLyricsAgents = document.agents
                    currentLyricsSongwriters = document.song.songwriters.takeIf { it.isNotEmpty() } ?: currentLyricsSongwriters
                    mvLyricsRetimed = false
                }
            }
    }
}
