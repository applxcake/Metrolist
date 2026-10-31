/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state.playback

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.metrolist.desktop.state.app.AppState
import com.metrolist.desktop.state.app.UiState
import com.metrolist.shared.api.isLiveLyricsVideo
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.api.lyrics.MusicVideoLyricsRetimer
import com.metrolist.shared.model.AgentInfo
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.model.LyricsWithProvider
import com.metrolist.shared.model.MlxDocument
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.repository.LOCAL_LYRICS_PROVIDER
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.utils.Logger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.koin.core.context.GlobalContext
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds

object LyricsState {
    var cancelSelection: (() -> Unit)? = null

    private val lyricsRepository: LyricsRepository by lazy {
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
    var showLyricsOffsetEditor by mutableStateOf(false)
    var providerResults by mutableStateOf<List<LyricsProviderResult>>(emptyList())
    var isProviderResultsLoading by mutableStateOf(false)
    var currentLyricsSongId by mutableStateOf<String?>(null)

    /** True when the displayed lyrics have been retimed to the music-video timeline. */
    var mvLyricsRetimed by mutableStateOf(false)

    private var lyricsFetchJob: Job? = null
    private var providerResultsJob: Job? = null
    private var lyricsRetimingJob: Job? = null
    private var lyricsOffsetSaveJob: Job? = null
    private var lyricsRequestId = 0L
    private var providerResultsRequestId = 0L
    private var lyricsRequestKey: List<Any?>? = null
    private var lyricsMissExpiresAt: Long? = null

    private val defaultLyricsOrder = LyricsProvider.userConfigurable

    val lyricsProviderOrder: List<LyricsProvider>
        get() =
            LyricsProvider.parseUserOrderFromStoredCsv(Settings.shared.lyricsProviderOrder).takeIf { it.isNotEmpty() }
                ?: defaultLyricsOrder

    val lyricsEnabledProviders: Set<LyricsProvider>
        get() = LyricsProvider.parseEnabledFromStoredCsv(Settings.shared.lyricsEnabledProviders)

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
        val repository = GlobalContext.getOrNull()?.getOrNull<LyricsRepository>() ?: return
        AppState.scope.launch {
            val offset = repository.getLyricsOffset(targetId)
            if (PlayerState.currentTrack?.id == song.id) {
                currentLyricsOffsetMs = offset
            }
        }
    }

    fun clearLyrics() {
        ++lyricsRequestId
        ++providerResultsRequestId
        lyricsRequestKey = null
        lyricsMissExpiresAt = null
        lyricsFetchJob?.cancel()
        providerResultsJob?.cancel()
        lyricsRetimingJob?.cancel()
        lyricsOffsetSaveJob?.cancel()
        currentLyrics = null
        currentLyricsAgents = emptyMap()
        currentLyricsSongwriters = emptyList()
        currentLyricsEntries = emptyList()
        translationFailed = false
        currentLyricsSongId = null
        isLyricsLoading = false
        currentLyricsProvider = null
        currentLyricsOffsetMs = 0
        showLyricsOffsetEditor = false
        providerResults = emptyList()
        isProviderResultsLoading = false
        mvLyricsRetimed = false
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
        val preferred =
            LyricsProvider.preferredProvidersForFetch(
                lyricsProviderOrder,
                lyricsEnabledProviders,
            )
        val isVideoContext = isMvActive(song)
        val preferVideoProviders = isLiveLyricsVideo(song.musicVideoType, song.title)
        val requestKey =
            listOf(song.id, song.title, song.artists, song.duration, song.album, preferred, isVideoContext, preferVideoProviders)
        if (!skipCache && lyricsRequestKey == requestKey &&
            (
                lyricsFetchJob?.isActive == true || !currentLyrics.isNullOrBlank() ||
                    lyricsMissExpiresAt?.let { Clock.System.now().toEpochMilliseconds() < it } == true
            )
        ) {
            return
        }
        lyricsRequestKey = requestKey
        lyricsMissExpiresAt = null
        val requestId = ++lyricsRequestId
        ++providerResultsRequestId
        val previousFetchJob = lyricsFetchJob
        val previousRetimeJob = lyricsRetimingJob
        previousFetchJob?.cancel()
        providerResultsJob?.cancel()
        previousRetimeJob?.cancel()
        lyricsOffsetSaveJob?.cancel()
        currentLyrics = null
        currentLyricsAgents = emptyMap()
        currentLyricsSongwriters = emptyList()
        currentLyricsEntries = emptyList()
        translationFailed = false
        currentLyricsSongId = song.id
        currentLyricsProvider = null
        currentLyricsOffsetMs = 0
        showLyricsOffsetEditor = false
        providerResults = emptyList()
        isProviderResultsLoading = false
        mvLyricsRetimed = false
        isLyricsLoading = false
        lyricsFetchJob =
            AppState.scope.launch {
                withContext(Dispatchers.IO) {
                    previousFetchJob?.join()
                    previousRetimeJob?.join()
                }
                if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                try {
                    suspend fun cachedMissExpiry(): Long? =
                        withContext(Dispatchers.IO) {
                            lyricsRepository.getCachedLyricsMissExpiry(
                                videoId = song.id,
                                title = song.title,
                                artist = song.artists.joinToString { it.name },
                                duration = (song.duration ?: 0) * 1000,
                                album = song.album?.name,
                                preferredProviders = preferred,
                                isVideoContext = isVideoContext,
                                preferVideoProviders = preferVideoProviders,
                            )
                        }
                    val cachedMiss = if (skipCache) null else cachedMissExpiry()
                    val offsetMs = withContext(Dispatchers.IO) { lyricsRepository.getLyricsOffset(activeLyricsVideoId(song)) }
                    if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                    lyricsMissExpiresAt = cachedMiss
                    currentLyricsOffsetMs = offsetMs
                    if (cachedMiss != null) return@launch
                    isLyricsLoading = true
                    val publicationContext = currentCoroutineContext()

                    suspend fun publishLyrics(result: LyricsWithProvider?): MlxDocument? {
                        if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return null
                        val document = withContext(Dispatchers.Default) { result?.lyrics?.let(LyricsUtils::parseMlxDocument) }
                        val parsed =
                            document?.lines
                                ?: withContext(Dispatchers.Default) { result?.lyrics?.let(LyricsUtils::parseLyrics).orEmpty() }
                        if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return null
                        lyricsRetimingJob?.cancel()
                        if (currentLyrics == null) currentLyricsOffsetMs = offsetMs
                        currentLyrics = result?.lyrics
                        currentLyricsAgents = document?.agents ?: emptyMap()
                        val mlxSongwriters = document?.song?.songwriters.orEmpty()
                        currentLyricsSongwriters = mlxSongwriters
                        currentLyricsEntries = parsed
                        currentLyricsProvider = result?.provider
                        mvLyricsRetimed = false
                        isLyricsLoading = false
                        return document
                    }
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
                                isVideoContext = isVideoContext,
                                preferVideoProviders = preferVideoProviders,
                                onLyricsAvailable = { candidate ->
                                    withContext(publicationContext) { publishLyrics(candidate) }
                                },
                            )
                        }

                    if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch

                    if (result == null) {
                        val expiresAt = cachedMissExpiry()
                        if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                        lyricsMissExpiresAt = expiresAt
                        return@launch
                    }

                    val document = publishLyrics(result)
                    val parsed = currentLyricsEntries
                    val mlxSongwriters = document?.song?.songwriters.orEmpty()
                    if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch

                    if (mlxSongwriters.isEmpty()) {
                        val ytSongwriters = withContext(Dispatchers.IO) { lyricsRepository.getSongwriters(song.id) }
                        if (PlayerState.currentTrack?.id == song.id && requestId == lyricsRequestId && ytSongwriters.isNotEmpty()) {
                            currentLyricsSongwriters = ytSongwriters
                        }
                    }

                    val enriched = enrichLyrics(song.id, parsed, requestId)
                    if (PlayerState.currentTrack?.id != song.id || requestId != lyricsRequestId) return@launch
                    if (enriched != parsed) currentLyricsEntries = enriched
                    Logger.i(
                        "LyricsRetimer",
                        "fetchLyrics loaded lyrics for songId=${song.id}: isVideoContext=$isVideoContext " +
                            "(isVideoSong=${song.isVideoSong}, isVideoActive=${PlayerState.isVideoActive}, " +
                            "showVideoViewer=${UiState.showVideoViewer}, showVideoFullscreen=${UiState.showVideoFullscreen}), " +
                            "hasMlxDoc=${document != null}",
                    )

                    if (isVideoContext && document != null && !document.meta.ignoreRetiming) {
                        val (mvId, positionMap) = PlayerState.resolveVideoCounterpartForLyrics(song)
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
                        if (currentLyrics.isNullOrBlank() && lyricsMissExpiresAt == null) lyricsRequestKey = null
                        isLyricsLoading = false
                    }
                }
            }
    }

    fun fetchProviderResults(
        song: SongItem,
        customTitle: String? = null,
        customArtist: String? = null,
    ) {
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
                                title = customTitle ?: song.title,
                                artist = customArtist ?: song.artists.joinToString { it.name },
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
        lyricsMissExpiresAt = null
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
        val targetId = activeLyricsVideoId(song)
        currentLyricsOffsetMs = offsetMs
        lyricsOffsetSaveJob?.cancel()
        lyricsOffsetSaveJob =
            AppState.scope.launch {
                delay(150.milliseconds)
                withContext(Dispatchers.IO) {
                    lyricsRepository.setLyricsOffset(targetId, offsetMs)
                }
            }
    }

    fun saveCustomLyrics(
        song: SongItem,
        lyricsText: String,
    ) {
        lyricsMissExpiresAt = null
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
                if (document.meta.ignoreRetiming) return@launch
                val (mvId, positionMap) = PlayerState.resolveVideoCounterpartForLyrics(song)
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
