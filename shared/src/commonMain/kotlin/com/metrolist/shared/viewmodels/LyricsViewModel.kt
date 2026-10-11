package com.metrolist.shared.viewmodels

import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.model.AgentInfo
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.lyricsProviderLabel
import com.metrolist.shared.repository.LOCAL_LYRICS_PROVIDER
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.settings.Settings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class LyricsUiState(
    val songId: String? = null,
    val lyrics: List<LyricsEntry> = emptyList(),
    val rawLyrics: String? = null,
    val songwriters: List<String> = emptyList(),
    val agents: Map<String, AgentInfo> = emptyMap(),
    val provider: String? = null,
    val queryTitle: String? = null,
    val queryArtist: String? = null,
    val timingOffsetMs: Int = 0,
    val isLoading: Boolean = false,
    val providerResults: List<LyricsProviderResult> = emptyList(),
    val isProviderResultsLoading: Boolean = false,
    val manualAiTranslationEnabled: Boolean = false,
    val translationFailed: Boolean = false,
)

class LyricsViewModel(
    private val lyricsRepository: LyricsRepository,
    private val scope: CoroutineScope,
    private val workerDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private val _uiState = MutableStateFlow(LyricsUiState())
    val uiState: StateFlow<LyricsUiState> = _uiState.asStateFlow()

    // ponytail: one lock across songs; use per-song locks if bulk editing needs concurrency.
    private val lyricsWriteMutex = Mutex()
    private var lyricsFetchJob: Job? = null
    private var providerResultsJob: Job? = null
    private var lyricsRequestId = 0L
    private var providerResultsRequestId = 0L
    private var lyricsRequestKey: String? = null
    private var lyricsOffsetRequestId = 0L

    fun loadLyrics(
        song: SongItem,
        skipCache: Boolean = false,
        forceAiTranslation: Boolean = false,
        customTitle: String? = null,
        customArtist: String? = null,
    ) {
        val requestTitle = customTitle ?: song.title
        val requestArtist = customArtist ?: song.artists.joinToString { it.name }
        val requestKey = "${song.id}\u0000$requestTitle\u0000$requestArtist\u0000$forceAiTranslation"

        if (!skipCache && lyricsRequestKey == requestKey && _uiState.value.songId == song.id) {
            return
        }
        lyricsRequestKey = requestKey
        val requestId = ++lyricsRequestId
        val offsetRequestId = lyricsOffsetRequestId
        lyricsFetchJob?.cancel()
        providerResultsJob?.cancel()

        val isNewSong = _uiState.value.songId != song.id
        _uiState.update { current ->
            current.copy(
                songId = song.id,
                lyrics = if (isNewSong) emptyList() else current.lyrics,
                rawLyrics = if (isNewSong) null else current.rawLyrics,
                songwriters = if (isNewSong) emptyList() else current.songwriters,
                agents = if (isNewSong) emptyMap() else current.agents,
                provider = if (isNewSong) null else current.provider,
                queryTitle = requestTitle,
                queryArtist = requestArtist,
                timingOffsetMs = if (isNewSong) 0 else current.timingOffsetMs,
                isLoading = true,
                providerResults = if (isNewSong) emptyList() else current.providerResults,
                isProviderResultsLoading = false,
                manualAiTranslationEnabled = forceAiTranslation,
                translationFailed = false,
            )
        }

        lyricsFetchJob =
            scope.launch {
                try {
                    // Read after queued edits, without holding the lock during a network fetch.
                    lyricsWriteMutex.withLock {}
                    val offsetMs =
                        withContext(workerDispatcher) {
                            lyricsRepository.getLyricsOffset(song.id)
                        }

                    val result =
                        withContext(workerDispatcher) {
                            lyricsRepository.getLyrics(
                                videoId = song.id,
                                title = requestTitle,
                                artist = requestArtist,
                                duration = (song.duration ?: 0) * 1000L,
                                album = song.album?.name,
                                skipCache = skipCache,
                            )
                        }

                    if (requestId != lyricsRequestId || _uiState.value.songId != song.id) return@launch

                    val rawLyrics = result?.lyrics
                    val document =
                        withContext(workerDispatcher) {
                            rawLyrics?.let(LyricsUtils::parseMlxDocument)
                        }
                    val parsed =
                        document?.lines
                            ?: withContext(workerDispatcher) {
                                rawLyrics?.let(LyricsUtils::parseLyrics).orEmpty()
                            }

                    if (requestId != lyricsRequestId || _uiState.value.songId != song.id) return@launch

                    val mlxSongwriters = document?.song?.songwriters.orEmpty()
                    _uiState.update { current ->
                        current.copy(
                            lyrics = parsed,
                            rawLyrics = rawLyrics,
                            songwriters = mlxSongwriters,
                            agents = document?.agents ?: emptyMap(),
                            provider = lyricsProviderLabel(result?.provider, document),
                            timingOffsetMs = if (offsetRequestId == lyricsOffsetRequestId) offsetMs else current.timingOffsetMs,
                            isLoading = false,
                            manualAiTranslationEnabled = forceAiTranslation,
                        )
                    }

                    if (mlxSongwriters.isEmpty()) {
                        val ytWriters =
                            withContext(workerDispatcher) {
                                lyricsRepository.getSongwriters(song.id)
                            }
                        if (requestId == lyricsRequestId && _uiState.value.songId == song.id && ytWriters.isNotEmpty()) {
                            _uiState.update { it.copy(songwriters = ytWriters) }
                        }
                    }

                    if (parsed.isEmpty()) return@launch

                    val enriched =
                        withContext(workerDispatcher) {
                            enrichLyrics(song.id, parsed, requestId, forceAiTranslation)
                        }

                    if (requestId == lyricsRequestId && _uiState.value.songId == song.id && enriched != parsed) {
                        _uiState.update { it.copy(lyrics = enriched) }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    if (requestId == lyricsRequestId && _uiState.value.songId == song.id) {
                        _uiState.update { it.copy(isLoading = false) }
                    }
                }
            }
    }

    fun loadProviderResults(
        song: SongItem,
        customTitle: String? = null,
        customArtist: String? = null,
    ) {
        val requestId = ++providerResultsRequestId
        providerResultsJob?.cancel()

        _uiState.update {
            it.copy(
                queryTitle = customTitle ?: song.title,
                queryArtist = customArtist ?: song.artists.joinToString { artist -> artist.name },
                providerResults = emptyList(),
                isProviderResultsLoading = true,
            )
        }

        providerResultsJob =
            scope.launch {
                try {
                    val userOrder = LyricsProvider.parseUserOrderFromStoredCsv(Settings.shared.lyricsProviderOrder)
                    val enabledParsed = LyricsProvider.parseEnabledFromStoredCsv(Settings.shared.lyricsEnabledProviders)
                    val preferred = LyricsProvider.preferredProvidersForFetch(userOrder, enabledParsed)

                    lyricsRepository
                        .getProviderResultsFlow(
                            videoId = song.id,
                            title = customTitle ?: song.title,
                            artist = customArtist ?: song.artists.joinToString { it.name },
                            duration = (song.duration ?: 0) * 1000L,
                            album = song.album?.name,
                            preferredProviders = preferred,
                        ).collect { result ->
                            if (requestId != providerResultsRequestId || _uiState.value.songId != song.id) return@collect
                            _uiState.update { current ->
                                current.copy(providerResults = current.providerResults + result)
                            }
                        }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    // Ignore flow errors
                } finally {
                    if (requestId == providerResultsRequestId && _uiState.value.songId == song.id) {
                        _uiState.update { it.copy(isProviderResultsLoading = false) }
                    }
                }
            }
    }

    fun selectProviderResult(
        song: SongItem,
        result: LyricsProviderResult,
    ) {
        val requestId = ++lyricsRequestId
        val offsetRequestId = lyricsOffsetRequestId
        ++providerResultsRequestId
        lyricsFetchJob?.cancel()
        providerResultsJob?.cancel()

        _uiState.update {
            it.copy(
                songId = song.id,
                isLoading = true,
                isProviderResultsLoading = false,
                translationFailed = false,
            )
        }

        scope.launch {
            try {
                lyricsWriteMutex.withLock {
                    lyricsRepository.selectProviderResult(song.id, result)
                }

                if (requestId != lyricsRequestId) return@launch

                val document = LyricsUtils.parseMlxDocument(result.lyrics)
                val parsed = document?.lines ?: LyricsUtils.parseLyrics(result.lyrics)
                val offsetMs = lyricsRepository.getLyricsOffset(song.id)

                var songwriters = document?.song?.songwriters.orEmpty()
                if (songwriters.isEmpty()) {
                    songwriters = lyricsRepository.getSongwriters(song.id)
                }

                val enriched = enrichLyrics(song.id, parsed, requestId)

                if (requestId == lyricsRequestId) {
                    _uiState.update {
                        it.copy(
                            songId = song.id,
                            lyrics = enriched,
                            rawLyrics = result.lyrics,
                            songwriters = songwriters,
                            agents = document?.agents ?: emptyMap(),
                            provider = lyricsProviderLabel(result.providerName, document),
                            timingOffsetMs = if (offsetRequestId == lyricsOffsetRequestId) offsetMs else it.timingOffsetMs,
                            isLoading = false,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Handled in finally
            } finally {
                if (requestId == lyricsRequestId) {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun updateLyricsOffset(
        songId: String,
        offsetMs: Int,
    ) {
        if (_uiState.value.songId == songId) ++lyricsOffsetRequestId
        _uiState.update { current ->
            if (current.songId == songId) current.copy(timingOffsetMs = offsetMs) else current
        }
        scope.launch {
            lyricsWriteMutex.withLock {
                withContext(workerDispatcher) {
                    lyricsRepository.setLyricsOffset(songId, offsetMs)
                }
            }
        }
    }

    fun saveCustomLyrics(
        songId: String,
        lyricsText: String,
    ) {
        val updatesCurrentSong = _uiState.value.songId == songId
        val requestId =
            if (updatesCurrentSong) {
                ++lyricsRequestId
            } else {
                lyricsRequestId
            }
        val offsetRequestId = lyricsOffsetRequestId
        if (updatesCurrentSong) lyricsFetchJob?.cancel()
        _uiState.update { if (it.songId == songId) it.copy(isLoading = true, translationFailed = false) else it }
        scope.launch {
            try {
                lyricsWriteMutex.withLock {
                    withContext(workerDispatcher) {
                        lyricsRepository.saveCustomLyrics(songId, lyricsText)
                    }
                }

                if (requestId != lyricsRequestId || _uiState.value.songId != songId) return@launch

                val document =
                    withContext(workerDispatcher) {
                        LyricsUtils.parseMlxDocument(lyricsText)
                    }
                val parsed =
                    document?.lines
                        ?: withContext(workerDispatcher) {
                            LyricsUtils.parseLyrics(lyricsText)
                        }
                val offsetMs =
                    withContext(workerDispatcher) {
                        lyricsRepository.getLyricsOffset(songId)
                    }
                val songwriters =
                    document?.song?.songwriters.orEmpty().ifEmpty {
                        withContext(workerDispatcher) {
                            lyricsRepository.getSongwriters(songId)
                        }
                    }
                val enriched =
                    withContext(workerDispatcher) {
                        enrichLyrics(songId, parsed, requestId)
                    }

                if (requestId == lyricsRequestId && _uiState.value.songId == songId) {
                    _uiState.update {
                        it.copy(
                            lyrics = enriched,
                            rawLyrics = lyricsText,
                            songwriters = songwriters,
                            agents = document?.agents ?: emptyMap(),
                            provider = LOCAL_LYRICS_PROVIDER,
                            timingOffsetMs = if (offsetRequestId == lyricsOffsetRequestId) offsetMs else it.timingOffsetMs,
                            isLoading = false,
                        )
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (requestId == lyricsRequestId && _uiState.value.songId == songId) {
                    _uiState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    suspend fun prefetchLyrics(song: SongItem) {
        try {
            lyricsFetchJob?.join()
            withContext(workerDispatcher) {
                lyricsRepository.getLyrics(
                    videoId = song.id,
                    title = song.title,
                    artist = song.artists.joinToString { it.name },
                    duration = (song.duration ?: 0) * 1000L,
                    album = song.album?.name,
                )
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            // Prefetch failures are retried if the user opens the next song's lyrics.
        }
    }

    private suspend fun enrichLyrics(
        songId: String,
        entries: List<LyricsEntry>,
        requestId: Long,
        forceAiTranslation: Boolean = false,
    ): List<LyricsEntry> {
        var failed = false
        val enriched = lyricsRepository.enrichLyricsEntries(songId, entries, forceAiTranslation) { failed = true }
        if (requestId == lyricsRequestId && _uiState.value.songId == songId) {
            _uiState.update { it.copy(translationFailed = failed) }
        }
        return enriched
    }

    fun clear() {
        ++lyricsRequestId
        ++providerResultsRequestId
        lyricsRequestKey = null
        lyricsFetchJob?.cancel()
        providerResultsJob?.cancel()
        _uiState.value = LyricsUiState()
    }
}
