/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.viewmodels

import android.app.Application
import android.content.Intent
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.palette.graphics.Palette
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.decode.BlackholeDecoder
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.toBitmap
import com.metrolist.android.R
import com.metrolist.android.playback.PlayerConnection
import com.metrolist.android.playback.androidVideoMaxHeight
import com.metrolist.android.playback.isRecommendedQueueSource
import com.metrolist.android.playback.localizedQueueSourceTitle
import com.metrolist.android.playback.toAndroidContentHints
import com.metrolist.android.ui.theme.PlayerColorExtractor
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.shared.api.artwork.AnimatedArtworkService
import com.metrolist.shared.api.artwork.CanvasArtworkState
import com.metrolist.shared.api.artwork.DirectCanvasProvider
import com.metrolist.shared.api.artwork.YouTubeCanvasClip
import com.metrolist.shared.api.artwork.youtubeCanvasPlaybackClips
import com.metrolist.shared.api.lyrics.LyricsUtils
import com.metrolist.shared.api.lyrics.MusicVideoLyricsRetimer
import com.metrolist.shared.api.musicvideo.CounterpartPositionMap
import com.metrolist.shared.api.musicvideo.MusicTrackResult
import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.api.musicvideo.MusicVideoResult
import com.metrolist.shared.model.AgentInfo
import com.metrolist.shared.model.AlbumTiny
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.LyricsProvider
import com.metrolist.shared.model.LyricsProviderResult
import com.metrolist.shared.model.RadioQueueChip
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.artworkExplicitness
import com.metrolist.shared.model.isOfficialVideoType
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.model.lyricsProviderLabel
import com.metrolist.shared.playback.QueueRemoval
import com.metrolist.shared.repository.LOCAL_LYRICS_PROVIDER
import com.metrolist.shared.repository.LyricsRepository
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.MusicVideoQuality
import com.metrolist.shared.settings.PlayerThumbnailStyle
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.settings.YouTubeCanvasMode
import com.metrolist.shared.settings.targetHeight
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.ui.theme.DefaultThemeColor
import com.metrolist.shared.youtube.extraction.models.automaticVideoMaxHeight
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

class PlayerViewModel(
    private val playerConnection: PlayerConnection,
    private val imageLoader: ImageLoader,
    application: Application,
    private val lyricsRepository: LyricsRepository,
    private val directCanvasProvider: DirectCanvasProvider,
    private val animatedArtworkService: AnimatedArtworkService,
    private val musicVideoResolver: MusicVideoResolver,
) : AndroidViewModel(application) {
    private val context: Application
        get() = getApplication()
    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()
    val currentPosition: StateFlow<Long> = playerConnection.currentPosition
    val bufferedPosition: StateFlow<Long> = playerConnection.bufferedPosition
    val playbackSpeed: StateFlow<Float> = playerConnection.playbackSpeedFlow
    val isPlaybackLoading: StateFlow<Boolean> = playerConnection.isPlaybackLoading
    val progress: StateFlow<Float> = playerConnection.progress
    val bufferedProgress: StateFlow<Float> = playerConnection.bufferedProgress

    private val gradientColorsCache = mutableMapOf<String, List<Color>>()
    private var lastProcessedSongId: String? = null
    private var originalThumbnailUrl: String? = null
    private var lyricsFetchJob: Job? = null
    private var lyricsProviderResultsJob: Job? = null
    private var animatedCoverFetchJob: Job? = null
    private var musicVideoCanvasFetchJob: Job? = null
    private var counterpartFetchJob: Job? = null
    private var albumFetchJob: Job? = null
    private var retimeLyricsJob: Job? = null
    private var lyricsOffsetSaveJob: Job? = null
    private var preloadJob: Job? = null
    private var animatedCoverRequestKey: String? = null
    private var lyricsRequestId = 0L
    private var lyricsProviderResultsRequestId = 0L
    private var lyricsRequestKey: String? = null

    init {
        // Collect current song
        combine(playerConnection.currentSong, SongMetadataState.revision) { song, _ ->
            song?.let(SongMetadataState::apply)
        }.onEach { song ->
            val isNewSong = song?.id != lastProcessedSongId
            if (isNewSong) {
                lastProcessedSongId = song?.id
                originalThumbnailUrl = song?.thumbnail
                lyricsFetchJob?.cancel()
                lyricsProviderResultsJob?.cancel()
                animatedCoverFetchJob?.cancel()
                counterpartFetchJob?.cancel()
                albumFetchJob?.cancel()
                retimeLyricsJob?.cancel()
                lyricsRequestId++
                lyricsProviderResultsRequestId++
                lyricsRequestKey = null
            }

            val isSongLiked = song?.let { SongLikeState.isLiked(it.id) } ?: false
            val previousAlbumId = _uiState.value.currentSong?.albumId
            val previousAlbum = _uiState.value.currentSong?.album
            val previousSpotifyAnimatedCoverUrl =
                _uiState.value.currentSong
                    ?.spotifyAnimatedCoverUrl
                    .takeUnless { isNewSong }
            val previousAppleMusicAnimatedCoverUrl =
                _uiState.value.currentSong
                    ?.appleMusicAnimatedCoverUrl
                    .takeUnless { isNewSong }
            val previousMusicVideoCanvas =
                _uiState.value.currentSong
                    ?.musicVideoCanvas
                    .takeUnless { isNewSong }
            val previousCanvasState =
                _uiState.value.currentSong
                    ?.canvasState
                    .takeUnless { isNewSong } ?: CanvasArtworkState.NOT_REQUESTED
            _uiState.value =
                _uiState.value.copy(
                    isLiked = isSongLiked,
                    currentSong =
                        song?.let {
                            SongUiModel(
                                id = it.id,
                                title = it.title,
                                artists = it.artists,
                                thumbnail = originalThumbnailUrl,
                                duration = it.duration.toDurationMillis(),
                                albumId = it.album?.id ?: previousAlbumId.takeUnless { isNewSong },
                                album = it.album?.name ?: previousAlbum.takeUnless { isNewSong },
                                isExplicit = it.isExplicit,
                                explicitness = it.artworkExplicitness,
                                isUploaded = it.isUploaded,
                                isVideoSong = it.isVideoSong,
                                musicVideoType = it.musicVideoType,
                                isLiked = isSongLiked,
                                spotifyAnimatedCoverUrl = previousSpotifyAnimatedCoverUrl,
                                appleMusicAnimatedCoverUrl = previousAppleMusicAnimatedCoverUrl,
                                musicVideoCanvas = previousMusicVideoCanvas,
                                canvasState = previousCanvasState,
                            )
                        },
                    lyrics = if (isNewSong) emptyList() else _uiState.value.lyrics,
                    lyricsAgents = if (isNewSong) emptyMap() else _uiState.value.lyricsAgents,
                    lyricsSongwriters = if (isNewSong) emptyList() else _uiState.value.lyricsSongwriters,
                    rawLyrics = if (isNewSong) null else _uiState.value.rawLyrics,
                    isLyricsLoading = if (isNewSong) false else _uiState.value.isLyricsLoading,
                    lyricsProvider = if (isNewSong) null else _uiState.value.lyricsProvider,
                    lyricsQueryTitle = if (isNewSong) null else _uiState.value.lyricsQueryTitle,
                    lyricsQueryArtist = if (isNewSong) null else _uiState.value.lyricsQueryArtist,
                    lyricsOffsetMs = if (isNewSong) 0 else _uiState.value.lyricsOffsetMs,
                    lyricsProviderResults = if (isNewSong) emptyList() else _uiState.value.lyricsProviderResults,
                    isLyricsProviderResultsLoading = if (isNewSong) false else _uiState.value.isLyricsProviderResultsLoading,
                    currentLyricLine = if (isNewSong) 0 else _uiState.value.currentLyricLine,
                    manualAiTranslationEnabled = if (isNewSong) false else _uiState.value.manualAiTranslationEnabled,
                    lyricsTranslationFailed = if (isNewSong) false else _uiState.value.lyricsTranslationFailed,
                    mvVideoId = if (isNewSong) null else _uiState.value.mvVideoId,
                    mvPositionMap = if (isNewSong) null else _uiState.value.mvPositionMap,
                    mvLyricsRetimed = if (isNewSong) false else _uiState.value.mvLyricsRetimed,
                    counterpartTrackId = if (isNewSong) null else _uiState.value.counterpartTrackId,
                    isVideoAvailable = if (isNewSong) song?.isVideoSong == true else _uiState.value.isVideoAvailable,
                )
            if (isNewSong) {
                song?.let { extractColors(it.id, it.thumbnail) }
                song?.let { fetchAnimatedCover(it) }
                song?.let { fetchMusicVideoCanvas(it) }
                song?.let { fetchCounterpart(it) }
                song?.takeIf { it.album?.id == null }?.let(::fetchAlbum)
                preloadUpcomingThumbnails()
            } else if (
                Settings.shared.enableAnimatedCovers &&
                previousSpotifyAnimatedCoverUrl == null &&
                previousAppleMusicAnimatedCoverUrl == null &&
                song != null
            ) {
                fetchAnimatedCover(song)
            }
        }.launchIn(viewModelScope)

        snapshotFlow { SongLikeState.likedSongs.mapTo(mutableSetOf()) { it.id } }
            .distinctUntilChanged()
            .onEach { likedIds ->
                val currentSong = _uiState.value.currentSong
                val currentIsLiked = currentSong?.id in likedIds
                _uiState.value =
                    _uiState.value.copy(
                        isLiked = currentIsLiked,
                        currentSong = currentSong?.copy(isLiked = currentIsLiked),
                        queueItems =
                            _uiState.value.queueItems.map { item ->
                                item.copy(isLiked = item.id in likedIds)
                            },
                    )
            }.launchIn(viewModelScope)

        // Collect playback state
        playerConnection.currentPosition
            .onEach { position ->
                updateCurrentLyricLine(position)
            }.launchIn(viewModelScope)

        playerConnection.isPlaying
            .onEach { isPlaying ->
                _uiState.value = _uiState.value.copy(isPlaying = isPlaying)
            }.launchIn(viewModelScope)

        // Collect duration
        playerConnection.duration
            .onEach { duration ->
                _uiState.value = _uiState.value.copy(duration = duration)
            }.launchIn(viewModelScope)

        playerConnection.queueState
            .onEach { state ->
                _uiState.value =
                    _uiState.value.copy(
                        queueEntryKeys = state.entries.map { it.key },
                        queueItems =
                            state.entries.mapIndexed { index, entry ->
                                entry.song.toQueueItemUiModel(
                                    isSuggested =
                                        entry.song.queueSourceTitle.isRecommendedQueueSource() && index > state.currentIndex,
                                )
                            },
                        currentQueueIndex = state.currentIndex,
                    )
            }.launchIn(viewModelScope)

        playerConnection.isQueueLoading
            .onEach { isLoading ->
                _uiState.value = _uiState.value.copy(isQueueLoading = isLoading)
            }.launchIn(viewModelScope)

        playerConnection.queueTitle
            .onEach { queueTitle ->
                _uiState.value = _uiState.value.copy(queueTitle = queueTitle)
            }.launchIn(viewModelScope)

        playerConnection.queueChips
            .onEach { queueChips ->
                _uiState.value = _uiState.value.copy(queueChips = queueChips)
            }.launchIn(viewModelScope)

        // Collect repeat mode
        playerConnection.repeatMode
            .onEach { repeatMode ->
                _uiState.value = _uiState.value.copy(repeatMode = repeatMode)
            }.launchIn(viewModelScope)

        // Collect shuffle mode
        playerConnection.shuffleModeEnabled
            .onEach { isShuffleOn ->
                _uiState.value = _uiState.value.copy(isShuffleOn = isShuffleOn)
            }.launchIn(viewModelScope)

        playerConnection.isVideoModeActive
            .onEach { isActive ->
                _uiState.value = _uiState.value.copy(isVideoModeActive = isActive)
                val currentSong = _uiState.value.currentSong
                if (currentSong != null) {
                    syncLyricsOffsetForVideoMode(currentSong.id, isActive)
                    retimeLyricsIfVideoModeActive(currentSong.id)
                }
            }.launchIn(viewModelScope)

        playerConnection.isVideoModeResolving
            .onEach { isResolving ->
                _uiState.value = _uiState.value.copy(isVideoModeResolving = isResolving)
            }.launchIn(viewModelScope)

        snapshotFlow {
            Triple(
                Settings.shared.playerThumbnailStyle,
                Settings.shared.enableAnimatedCovers,
                Settings.shared.animatedCoverResolution,
            )
        }.distinctUntilChanged()
            .onEach { (style, enabled, _) ->
                val current = _uiState.value.currentSong ?: return@onEach
                animatedCoverFetchJob?.cancel()
                animatedCoverRequestKey = null
                musicVideoCanvasFetchJob?.cancel()
                _uiState.value =
                    _uiState.value.copy(
                        currentSong =
                            current.copy(
                                spotifyAnimatedCoverUrl = null,
                                appleMusicAnimatedCoverUrl = null,
                                musicVideoCanvas = null,
                                canvasState = CanvasArtworkState.NOT_REQUESTED,
                            ),
                    )
                if (enabled) {
                    playerConnection.currentSong.value?.let(::fetchAnimatedCover)
                    if (style == PlayerThumbnailStyle.CANVAS) playerConnection.currentSong.value?.let(::fetchMusicVideoCanvas)
                }
            }.launchIn(viewModelScope)

        snapshotFlow { Settings.shared.youtubeCanvasQuality to Settings.shared.youtubeCanvasMode }
            .distinctUntilChanged()
            .onEach {
                val current = _uiState.value.currentSong ?: return@onEach
                musicVideoCanvasFetchJob?.cancel()
                _uiState.value = _uiState.value.copy(currentSong = current.copy(musicVideoCanvas = null))
                playerConnection.currentSong.value?.let(::fetchMusicVideoCanvas)
            }.launchIn(viewModelScope)
    }

    private fun fetchAlbum(song: SongItem) {
        albumFetchJob =
            viewModelScope.launch {
                val album = GlobalYouTubeRepository.instance.getSongAlbum(song.id) ?: return@launch
                if (_uiState.value.currentSong?.id == song.id) {
                    _uiState.value =
                        _uiState.value.copy(
                            currentSong =
                                _uiState.value.currentSong?.copy(
                                    albumId = album.id,
                                    album = album.name,
                                ),
                        )
                    val enrichedSong = song.copy(album = album)
                    clearFetchedArtwork(song.id)
                    fetchAnimatedCover(enrichedSong)
                }
            }
    }

    private fun fetchCounterpart(song: SongItem) {
        counterpartFetchJob?.cancel()
        counterpartFetchJob =
            viewModelScope.launch {
                if (song.isVideoSong) {
                    _uiState.value = _uiState.value.copy(isVideoAvailable = true)
                    val result = musicVideoResolver.resolveMusicTrack(song)
                    if (result is MusicTrackResult.Found && _uiState.value.currentSong?.id == song.id) {
                        val track = result.song
                        _uiState.value =
                            _uiState.value.copy(
                                counterpartTrackId = track.id,
                                currentSong =
                                    _uiState.value.currentSong?.copy(
                                        thumbnail = track.thumbnail ?: _uiState.value.currentSong?.thumbnail,
                                        album = track.album?.name ?: _uiState.value.currentSong?.album,
                                        albumId = track.album?.id ?: _uiState.value.currentSong?.albumId,
                                    ),
                            )
                        val artworkSong = track.copy(id = song.id)
                        clearFetchedArtwork(song.id)
                        fetchAnimatedCover(artworkSong)
                        if (!_uiState.value.isVideoModeActive) {
                            syncLyricsOffsetForVideoMode(song.id, false)
                        }
                    }
                    retimeLyricsIfVideoModeActive(song.id)
                } else {
                    // Pre-resolve music video counterpart so it's ready for toggleVideoMode
                    val result = musicVideoResolver.resolveMusicVideo(song)
                    if (result is MusicVideoResult.Found && _uiState.value.currentSong?.id == song.id) {
                        _uiState.value =
                            _uiState.value.copy(
                                isVideoAvailable = true,
                                // Store MV ID and position map for lyrics retiming
                                mvVideoId = result.videoId,
                                mvPositionMap = result.positionMap,
                            )
                        if (_uiState.value.isVideoModeActive) {
                            syncLyricsOffsetForVideoMode(song.id, true)
                        }
                        retimeLyricsIfVideoModeActive(song.id)
                    } else if (_uiState.value.currentSong?.id == song.id) {
                        _uiState.value =
                            _uiState.value.copy(
                                isVideoAvailable = false,
                                mvVideoId = null,
                                mvPositionMap = null,
                            )
                    }
                }
            }
    }

    private fun clearFetchedArtwork(songId: String) {
        val currentSong = _uiState.value.currentSong?.takeIf { it.id == songId } ?: return
        animatedCoverFetchJob?.cancel()
        animatedCoverRequestKey = null
        _uiState.value =
            _uiState.value.copy(
                currentSong =
                    currentSong.copy(
                        spotifyAnimatedCoverUrl = null,
                        appleMusicAnimatedCoverUrl = null,
                    ),
            )
    }

    private fun fetchMusicVideoCanvas(song: SongItem) {
        if (Settings.shared.playerThumbnailStyle != PlayerThumbnailStyle.CANVAS || !Settings.shared.enableAnimatedCovers) {
            return
        }
        val songId = song.id
        musicVideoCanvasFetchJob?.cancel()
        musicVideoCanvasFetchJob =
            viewModelScope.launch {
                val resolved =
                    withContext(Dispatchers.IO) {
                        if (song.isVideoSong) {
                            MusicVideoResult.Found(
                                song.id,
                            )
                        } else {
                            musicVideoResolver.resolveMusicVideo(song) as? MusicVideoResult.Found
                        }
                    } ?: return@launch
                val target =
                    if (resolved.videoId == song.id) {
                        song
                    } else {
                        withContext(Dispatchers.IO) { GlobalYouTubeRepository.instance.getSongMetadata(resolved.videoId) }
                    } ?: return@launch
                val resource =
                    try {
                        withContext(Dispatchers.IO) {
                            GlobalYouTubeRepository.streamResolver?.resolve(
                                target.id,
                                target.toAndroidContentHints(wantVideo = true).copy(
                                    maxVideoHeight =
                                        Settings.shared.youtubeCanvasQuality.targetHeight
                                            ?: androidVideoMaxHeight(MusicVideoQuality.AUTO, automaticVideoMaxHeight()),
                                ),
                                AudioQuality.AUTO,
                                sourceSong = target,
                            )
                        }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        null
                    }?.takeIf { it.hasDirectVideo } ?: return@launch
                if (_uiState.value.currentSong?.id == songId) {
                    val durationMs =
                        target.duration.toDurationMillis()?.takeIf { it > 0L }
                            ?: resource.durationSeconds.toDurationMillis()?.takeIf { it > 0L }
                    _uiState.value =
                        _uiState.value.copy(
                            currentSong =
                                _uiState.value.currentSong?.copy(
                                    musicVideoCanvas =
                                        MusicVideoCanvas(
                                            resource = resource,
                                            clips = youtubeCanvasPlaybackClips(Settings.shared.youtubeCanvasMode, durationMs),
                                            needsActualDuration =
                                                Settings.shared.youtubeCanvasMode == YouTubeCanvasMode.SHORT_CLIPS && durationMs == null,
                                        ),
                                ),
                        )
                }
            }
    }

    private fun fetchAnimatedCover(song: SongItem) {
        if (!Settings.shared.enableAnimatedCovers) return
        val artist = song.artists.joinToString(", ") { it.name }
        if (artist.isBlank()) return
        val requestKey =
            listOf(song.id, song.title, artist, song.album?.name, Settings.shared.animatedCoverResolution).joinToString("|")
        if (animatedCoverRequestKey == requestKey) return
        animatedCoverRequestKey = requestKey
        val songId = song.id
        _uiState.value =
            _uiState.value.copy(
                currentSong = _uiState.value.currentSong?.copy(canvasState = CanvasArtworkState.LOADING),
            )

        animatedCoverFetchJob?.cancel()
        animatedCoverFetchJob =
            viewModelScope.launch {
                val canvases =
                    try {
                        withContext(Dispatchers.IO) {
                            coroutineScope {
                                val spotify =
                                    async {
                                        if (Settings.shared.playerThumbnailStyle != PlayerThumbnailStyle.CANVAS) return@async null
                                        directCanvasProvider.getSpotifyCanvas(
                                            title = song.title,
                                            artist = artist,
                                            album = song.album?.name,
                                            duration = song.duration.toDurationMillis(),
                                            primaryArtist = song.artists.firstOrNull()?.name,
                                        )
                                    }
                                val appleMusic =
                                    async {
                                        animatedArtworkService
                                            .fetchAnimatedCover(
                                                song.title,
                                                artist,
                                                song.album?.name,
                                                song.artworkExplicitness,
                                            )?.url
                                    }
                                spotify.await() to appleMusic.await()
                            }
                        }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        null
                    }
                val currentSong = _uiState.value.currentSong?.takeIf { it.id == songId } ?: return@launch
                _uiState.value =
                    _uiState.value.copy(
                        currentSong =
                            currentSong.copy(
                                spotifyAnimatedCoverUrl = canvases?.first,
                                appleMusicAnimatedCoverUrl = canvases?.second,
                                canvasState =
                                    if (canvases?.first != null) CanvasArtworkState.AVAILABLE else CanvasArtworkState.UNAVAILABLE,
                            ),
                    )
            }
    }

    // Warm the disk cache without retaining full-size bitmaps for unseen queue entries.
    @OptIn(ExperimentalCoilApi::class)
    private fun preloadUpcomingThumbnails() {
        preloadJob?.cancel()
        if (Settings.shared.maxImageCacheSize == 0) return
        val songs = playerConnection.queueSongs.value
        val currentIndex = playerConnection.currentMediaItemIndex.value
        if (songs.isEmpty() || currentIndex < 0) return

        val startIndex = (currentIndex + 1).coerceAtMost(songs.size)
        val endIndex = (startIndex + QUEUE_PRELOAD_COUNT).coerceAtMost(songs.size)
        val urls = (startIndex until endIndex).mapNotNull { songs[it].thumbnail }
        if (urls.isEmpty()) return

        preloadJob =
            viewModelScope.launch {
                urls
                    .map { url ->
                        async {
                            val request =
                                ImageRequest
                                    .Builder(context)
                                    .data(url)
                                    .memoryCachePolicy(CachePolicy.DISABLED)
                                    .decoderFactory(BlackholeDecoder.Factory())
                                    .build()
                            imageLoader.execute(request)
                        }
                    }.awaitAll()
            }
    }

    private fun extractColors(
        songId: String,
        thumbnailUrl: String?,
    ) {
        if (thumbnailUrl == null) {
            _uiState.value =
                _uiState.value.copy(
                    dominantColor = DefaultThemeColor,
                    gradientColors = createDefaultGradient(DefaultThemeColor),
                )
            return
        }

        val cached = gradientColorsCache[songId]
        if (cached != null) {
            _uiState.value =
                _uiState.value.copy(
                    dominantColor = cached.firstOrNull() ?: DefaultThemeColor,
                    gradientColors = cached,
                )
            return
        }

        viewModelScope.launch {
            try {
                val request =
                    ImageRequest
                        .Builder(context)
                        .data(thumbnailUrl)
                        .size(100, 100)
                        .memoryCacheKey("gradient_$songId")
                        .build()

                val result = imageLoader.execute(request)
                if (result is SuccessResult) {
                    val bitmap = result.image.toBitmap()
                    // Copy to ensure it's not a Hardware bitmap which Palette can't read
                    val swBitmap = bitmap.copy(android.graphics.Bitmap.Config.ARGB_8888, false)

                    if (swBitmap != null) {
                        val palette =
                            withContext(Dispatchers.Default) {
                                Palette
                                    .from(swBitmap)
                                    .maximumColorCount(8)
                                    .resizeBitmapArea(100 * 100)
                                    .generate()
                            }

                        val primaryColorInt =
                            palette.dominantSwatch?.rgb ?: palette.vibrantSwatch?.rgb
                                ?: palette.mutedSwatch?.rgb
                        val primaryColor = primaryColorInt?.let { Color(it) } ?: DefaultThemeColor
                        val fallbackColor = primaryColor.toArgb()

                        val gradientColors = PlayerColorExtractor.extractGradientColors(palette, fallbackColor)

                        gradientColorsCache[songId] = gradientColors

                        _uiState.value =
                            _uiState.value.copy(
                                dominantColor = primaryColor,
                                gradientColors = gradientColors,
                            )
                    }
                }
            } catch (e: Exception) {
                _uiState.value =
                    _uiState.value.copy(
                        dominantColor = DefaultThemeColor,
                        gradientColors = createDefaultGradient(DefaultThemeColor),
                    )
            }
        }
    }

    private fun createDefaultGradient(color: Color): List<Color> =
        listOf(
            color,
            color.copy(
                red = (color.red * 0.6f).coerceAtLeast(0f),
                green = (color.green * 0.6f).coerceAtLeast(0f),
                blue = (color.blue * 0.6f).coerceAtLeast(0f),
            ),
            Color.Black,
        )

    fun togglePlayPause() {
        playerConnection.togglePlayPause()
    }

    fun next() {
        playerConnection.skipToNext()
    }

    fun previous() {
        playerConnection.skipToPrevious()
    }

    fun playQueueEntry(entryKey: Long) {
        playerConnection.skipToQueueEntry(entryKey)
    }

    fun seekTo(progress: Float) {
        val position = (progress * _uiState.value.duration).toLong()
        playerConnection.seekTo(position)
    }

    fun seekToPosition(positionMs: Long) {
        playerConnection.seekTo(positionMs)
    }

    fun seekBy(deltaMs: Long) {
        val duration = _uiState.value.duration
        playerConnection.seekTo(computeSeekTarget(playerConnection.currentPositionMs(), duration, deltaMs))
    }

    fun retry() {
        // Retry playback - could reload the current song or restart the player
        _uiState.value = _uiState.value.copy(error = null)
        // Attempt to resume playback
        if (!_uiState.value.isPlaying) {
            playerConnection.togglePlayPause()
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }

    fun toggleLike() {
        val currentSong = playerConnection.currentSong.value ?: return
        val currentIsLiked = SongLikeState.isLiked(currentSong.id)
        val newIsLiked = !currentIsLiked

        SongLikeState.toggleLike(currentSong)

        // Update UI immediately
        _uiState.value =
            _uiState.value.copy(
                isLiked = newIsLiked,
                currentSong = _uiState.value.currentSong?.copy(isLiked = newIsLiked),
                queueItems =
                    _uiState.value.queueItems.map { item ->
                        if (item.id == currentSong.id) item.copy(isLiked = newIsLiked) else item
                    },
            )
    }

    fun toggleLikeQueueEntry(entryKey: Long) {
        toggleLikeQueueSong(playerConnection.queueSong(entryKey) ?: return)
    }

    private fun toggleLikeQueueSong(song: SongItem) {
        val liked = SongLikeState.toggleLike(song)
        _uiState.value =
            _uiState.value.copy(
                isLiked = if (_uiState.value.currentSong?.id == song.id) liked else _uiState.value.isLiked,
                currentSong =
                    _uiState.value.currentSong?.let { current ->
                        if (current.id == song.id) current.copy(isLiked = liked) else current
                    },
                queueItems =
                    _uiState.value.queueItems.map { item ->
                        if (item.id == song.id) item.copy(isLiked = liked) else item
                    },
            )
    }

    fun likeQueueEntries(entryKeys: Set<Long>) {
        likeQueueSongs(playerConnection.queueSongs(entryKeys))
    }

    private fun likeQueueSongs(songs: List<SongItem>) {
        val uniqueSongs = songs.distinctBy { it.id }
        uniqueSongs.forEach(SongLikeState::addLike)
        val likedIds = uniqueSongs.mapTo(mutableSetOf()) { it.id }
        _uiState.value =
            _uiState.value.copy(
                isLiked =
                    _uiState.value.currentSong
                        ?.id
                        ?.let(SongLikeState::isLiked) == true,
                currentSong =
                    _uiState.value.currentSong?.let { current ->
                        if (current.id in likedIds) current.copy(isLiked = true) else current
                    },
                queueItems =
                    _uiState.value.queueItems.map { item ->
                        if (item.id in likedIds) item.copy(isLiked = true) else item
                    },
            )
    }

    fun startRadio(song: SongItem) {
        playerConnection.startRadio(song)
    }

    fun selectQueueChip(chipId: String) {
        playerConnection.selectQueueChip(chipId)
    }

    fun addToQueue(song: SongItem) {
        playerConnection.addToQueue(song)
    }

    fun addQueueEntry(entryKey: Long) {
        playerConnection.addQueueEntry(entryKey)
    }

    fun setLyricsExpanded(expanded: Boolean) {
        _uiState.value = _uiState.value.copy(isLyricsExpanded = expanded)
    }

    fun setLyricsVisible(visible: Boolean) {
        _uiState.value =
            _uiState.value.copy(
                isLyricsVisible = visible,
                isLyricsExpanded = if (visible) _uiState.value.isLyricsExpanded else false,
                isQueueVisible = if (visible) false else _uiState.value.isQueueVisible,
            )
    }

    fun setQueueVisible(visible: Boolean) {
        _uiState.value =
            _uiState.value.copy(
                isQueueVisible = visible,
                isLyricsVisible = if (visible) false else _uiState.value.isLyricsVisible,
            )
    }

    fun setSubtitleActive(active: Boolean) {
        _uiState.value = _uiState.value.copy(isSubtitleActive = active)
    }

    fun shareSong() {
        val song = _uiState.value.currentSong ?: return
        shareSong(song.id)
    }

    fun shareSong(song: SongItem) {
        shareSong(song.id)
    }

    private fun shareSong(songId: String) {
        val intent =
            Intent().apply {
                action = Intent.ACTION_SEND
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "https://music.youtube.com/watch?v=$songId")
            }
        val chooser = Intent.createChooser(intent, null)
        chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(chooser)
    }

    fun toggleShuffle() {
        playerConnection.toggleShuffle()
    }

    fun changeMusicVideoResolution(quality: MusicVideoQuality) {
        playerConnection.changeMusicVideoResolution(quality)
    }

    fun toggleVideoMode() {
        playerConnection.toggleVideoMode()
    }

    fun setVideoMode(wantVideo: Boolean) {
        playerConnection.setVideoMode(wantVideo)
    }

    fun toggleFullscreen() {
        _uiState.value = _uiState.value.copy(isFullscreen = !_uiState.value.isFullscreen)
    }

    fun setFullscreen(isFullscreen: Boolean) {
        if (_uiState.value.isFullscreen != isFullscreen) {
            _uiState.value = _uiState.value.copy(isFullscreen = isFullscreen)
        }
    }

    fun toggleRepeat() {
        playerConnection.cycleRepeatMode()
    }

    fun removeQueueEntry(entryKey: Long) = playerConnection.removeQueueEntry(entryKey)

    fun removeQueueEntries(entryKeys: Set<Long>) = playerConnection.removeQueueEntries(entryKeys)

    fun pendingQueueRemovals(): List<QueueRemoval> = playerConnection.pendingQueueRemovals()

    fun discardQueueUndo(removals: List<QueueRemoval>) {
        playerConnection.discardQueueUndo(removals)
    }

    fun restoreQueueItems(removals: List<QueueRemoval>) {
        playerConnection.restoreQueueItems(removals)
    }

    fun moveQueueEntry(
        fromEntryKey: Long,
        toEntryKey: Long,
    ): Boolean = playerConnection.moveQueueEntry(fromEntryKey, toEntryKey)

    fun playNextQueueEntry(entryKey: Long) {
        playerConnection.playNextQueueEntry(entryKey)
    }

    fun blockCurrentArtist() {
        val song = playerConnection.currentSong.value ?: return
        val artist = song.artists.firstOrNull { it.id != null } ?: return
        BlockedContent.blockArtist(artist)
        artist.id?.let(playerConnection::blockArtist)
    }

    fun toggleDislikeCurrentSong() {
        val song = playerConnection.currentSong.value ?: return
        val disliked = SongLikeState.toggleDislike(song)
        val isLiked = if (disliked) false else _uiState.value.isLiked
        if (disliked) {
            playerConnection.onSongDisliked(song.id)
        }
        _uiState.value =
            _uiState.value.copy(
                isLiked = isLiked,
                currentSong = _uiState.value.currentSong?.copy(isLiked = isLiked),
                queueItems =
                    _uiState.value.queueItems.map { item ->
                        if (item.id == song.id) item.copy(isLiked = isLiked) else item
                    },
            )
    }

    fun getQueueSong(entryKey: Long): SongItem? = playerConnection.queueSong(entryKey)

    fun getQueueSongs(entryKeys: Set<Long>): List<SongItem> = playerConnection.queueSongs(entryKeys)

    suspend fun prefetchLyrics(song: QueueItemUiModel) {
        try {
            lyricsFetchJob?.join()
            lyricsRepository.getLyrics(
                videoId = song.id,
                title = song.title,
                artist = song.artists,
                duration = song.duration,
            )
        } catch (error: kotlinx.coroutines.CancellationException) {
            throw error
        } catch (_: Exception) {
            // Prefetch failures are retried if the user opens the next song's lyrics.
        }
    }

    fun loadLyrics(
        song: SongUiModel,
        skipCache: Boolean = false,
        forceAiTranslation: Boolean = false,
    ) {
        loadLyrics(
            songId = song.id,
            title = song.title,
            artist = song.artists.joinToString { it.name },
            duration = song.duration,
            album = song.album,
            skipCache = skipCache,
            forceAiTranslation = forceAiTranslation,
        )
    }

    fun loadLyrics(
        songId: String,
        title: String,
        artist: String = "",
        duration: Long? = null,
        album: String? = null,
        skipCache: Boolean = false,
        forceAiTranslation: Boolean = false,
    ) {
        val requestKey = "$songId\u0000$title\u0000$artist\u0000$forceAiTranslation"
        if (!skipCache && lyricsRequestKey == requestKey) return
        lyricsRequestKey = requestKey
        val requestId = ++lyricsRequestId
        val previousFetchJob = lyricsFetchJob
        val previousRetimeJob = retimeLyricsJob
        previousFetchJob?.cancel()
        previousRetimeJob?.cancel()
        _uiState.value = _uiState.value.copy(lyricsQueryTitle = title, lyricsQueryArtist = artist, lyricsTranslationFailed = false)
        lyricsFetchJob =
            viewModelScope.launch {
                previousFetchJob?.join()
                previousRetimeJob?.join()
                if (!isCurrentLyricsRequest(songId, requestId)) return@launch
                _uiState.value = _uiState.value.copy(isLyricsLoading = true)
                try {
                    val result =
                        lyricsRepository.getLyrics(
                            videoId = songId,
                            title = title,
                            artist = artist,
                            duration = duration,
                            album = album,
                            skipCache = skipCache,
                        )
                    val isVideo = _uiState.value.isVideoModeActive
                    val activeOffsetVideoId = resolveActiveLyricsOffsetVideoId(songId, isVideo)
                    val lyricsOffsetMs = lyricsRepository.getLyricsOffset(activeOffsetVideoId)
                    if (!isCurrentLyricsRequest(songId, requestId)) return@launch

                    val rawLyrics = result?.lyrics
                    val lyricsDoc =
                        withContext(Dispatchers.Default) {
                            rawLyrics?.let(LyricsUtils::parseMlxDocument)
                        }
                    val parsedLyrics =
                        lyricsDoc?.lines
                            ?: withContext(Dispatchers.Default) {
                                rawLyrics?.let(LyricsUtils::parseLyrics).orEmpty()
                            }
                    if (!isCurrentLyricsRequest(songId, requestId)) return@launch

                    val mlxSongwriters = lyricsDoc?.song?.songwriters.orEmpty()
                    _uiState.value =
                        _uiState.value.copy(
                            lyrics = parsedLyrics,
                            lyricsAgents = lyricsDoc?.agents ?: emptyMap(),
                            lyricsSongwriters = mlxSongwriters,
                            rawLyrics = rawLyrics,
                            currentLyricLine = 0,
                            lyricsProvider = lyricsProviderLabel(result?.provider, lyricsDoc),
                            lyricsOffsetMs = lyricsOffsetMs,
                            manualAiTranslationEnabled = forceAiTranslation,
                            mvLyricsRetimed = false,
                        )
                    if (mlxSongwriters.isEmpty()) {
                        val ytWriters = lyricsRepository.getSongwriters(songId)
                        if (isCurrentLyricsRequest(songId, requestId) && ytWriters.isNotEmpty()) {
                            _uiState.value = _uiState.value.copy(lyricsSongwriters = ytWriters)
                        }
                    }
                    if (parsedLyrics.isEmpty()) return@launch

                    val enrichedLyrics = enrichLyrics(songId, parsedLyrics, requestId, forceAiTranslation)
                    if (!isCurrentLyricsRequest(songId, requestId)) return@launch
                    if (enrichedLyrics != parsedLyrics) {
                        _uiState.value =
                            _uiState.value.copy(
                                lyrics = enrichedLyrics,
                                manualAiTranslationEnabled = forceAiTranslation,
                            )
                    }

                    retimeLyricsIfVideoModeActive(songId, forceAiTranslation, requestId)
                } finally {
                    if (isCurrentLyricsRequest(songId, requestId)) {
                        _uiState.value = _uiState.value.copy(isLyricsLoading = false)
                    }
                }
            }
    }

    private fun isCurrentLyricsRequest(
        songId: String,
        requestId: Long,
    ): Boolean = requestId == lyricsRequestId && _uiState.value.currentSong?.id == songId

    private fun retimeLyricsIfVideoModeActive(
        songId: String,
        forceAiTranslation: Boolean = _uiState.value.manualAiTranslationEnabled,
        requestId: Long = lyricsRequestId,
    ) {
        if (!isCurrentLyricsRequest(songId, requestId)) return
        val currentSong = _uiState.value.currentSong ?: return
        val rawLyrics = _uiState.value.rawLyrics ?: return
        val isVideoContext = _uiState.value.isVideoModeActive || currentSong.isVideoSong

        Timber.d(
            "[LyricsRetimer] Android retimeLyricsIfVideoModeActive: songId=$songId, isVideoContext=$isVideoContext, " +
                "isVideoModeActive=${_uiState.value.isVideoModeActive}, isVideoSong=${currentSong.isVideoSong}, " +
                "alreadyRetimed=${_uiState.value.mvLyricsRetimed}",
        )

        if (!isVideoContext) {
            if (_uiState.value.mvLyricsRetimed && !currentSong.isVideoSong) {
                Timber.d("[LyricsRetimer] Android: restoring original studio lyrics timing for $songId")
                retimeLyricsJob?.cancel()
                retimeLyricsJob =
                    viewModelScope.launch {
                        val lyricsDoc =
                            withContext(Dispatchers.Default) {
                                LyricsUtils.parseMlxDocument(rawLyrics)
                            } ?: return@launch
                        val parsedLyrics = lyricsDoc.lines
                        val enrichedLyrics =
                            enrichLyrics(songId, parsedLyrics, requestId, forceAiTranslation)
                        if (isCurrentLyricsRequest(songId, requestId)) {
                            _uiState.value =
                                _uiState.value.copy(
                                    lyrics = enrichedLyrics,
                                    lyricsAgents = lyricsDoc.agents,
                                    lyricsSongwriters =
                                        lyricsDoc.song.songwriters.takeIf { it.isNotEmpty() } ?: _uiState.value.lyricsSongwriters,
                                    mvLyricsRetimed = false,
                                )
                        }
                    }
            }
            return
        }

        retimeLyricsJob?.cancel()
        retimeLyricsJob =
            viewModelScope.launch {
                val lyricsDoc =
                    withContext(Dispatchers.Default) {
                        LyricsUtils.parseMlxDocument(rawLyrics)
                    } ?: return@launch
                var positionMap = _uiState.value.mvPositionMap
                if (positionMap == null && _uiState.value.mvVideoId == null && !currentSong.isVideoSong) {
                    val resolved = runCatching { musicVideoResolver.resolveMusicVideo(currentSong.toSongItem()) }.getOrNull()
                    if (resolved is MusicVideoResult.Found) {
                        positionMap = resolved.positionMap
                        if (isCurrentLyricsRequest(songId, requestId)) {
                            _uiState.value =
                                _uiState.value.copy(
                                    mvVideoId = resolved.videoId,
                                    mvPositionMap = resolved.positionMap,
                                )
                            if (_uiState.value.isVideoModeActive) {
                                syncLyricsOffsetForVideoMode(songId, true)
                            }
                        }
                    }
                }

                val retimedDoc =
                    positionMap?.let {
                        Timber.d("[LyricsRetimer] Android: applying CounterpartPositionMap")
                        withContext(Dispatchers.Default) {
                            MusicVideoLyricsRetimer.retimeLyricsWithPositionMap(lyricsDoc, it)
                        }
                    }

                if (retimedDoc != null && isCurrentLyricsRequest(songId, requestId)) {
                    Timber.d("[LyricsRetimer] Android: successfully retimed ${retimedDoc.lines.size} lines for $songId")
                    val enrichedRetimed =
                        enrichLyrics(songId, retimedDoc.lines, requestId, forceAiTranslation)
                    if (isCurrentLyricsRequest(songId, requestId)) {
                        _uiState.value =
                            _uiState.value.copy(
                                lyrics = enrichedRetimed,
                                lyricsAgents = retimedDoc.agents,
                                lyricsSongwriters =
                                    retimedDoc.song.songwriters.takeIf { it.isNotEmpty() } ?: _uiState.value.lyricsSongwriters,
                                mvLyricsRetimed = true,
                            )
                    }
                } else {
                    Timber.d("[LyricsRetimer] Android: retimedDoc is null or song changed (currentSong=${_uiState.value.currentSong?.id})")
                }
            }
    }

    fun loadLyricsProviderResults(
        songId: String,
        title: String,
        artist: String = "",
        duration: Long? = null,
        album: String? = null,
        providerOrder: String = Settings.shared.lyricsProviderOrder,
        enabledProviders: String = Settings.shared.lyricsEnabledProviders,
    ) {
        val requestId = ++lyricsProviderResultsRequestId
        lyricsProviderResultsJob?.cancel()
        lyricsProviderResultsJob =
            viewModelScope.launch {
                _uiState.value =
                    _uiState.value.copy(
                        lyricsQueryTitle = title,
                        lyricsQueryArtist = artist,
                        lyricsProviderResults = emptyList(),
                        isLyricsProviderResultsLoading = true,
                    )
                try {
                    val preferredProviders =
                        LyricsProvider.preferredProvidersForFetch(
                            LyricsProvider.parseUserOrderFromStoredCsv(providerOrder),
                            LyricsProvider.parseEnabledFromStoredCsv(enabledProviders),
                        )
                    lyricsRepository
                        .getProviderResultsFlow(
                            videoId = songId,
                            title = title,
                            artist = artist,
                            duration = duration,
                            album = album,
                            preferredProviders = preferredProviders,
                        ).collect { result ->
                            if (requestId != lyricsProviderResultsRequestId || _uiState.value.currentSong?.id != songId) {
                                return@collect
                            }
                            _uiState.value =
                                _uiState.value.copy(
                                    lyricsProviderResults = _uiState.value.lyricsProviderResults + result,
                                )
                        }
                } finally {
                    if (requestId == lyricsProviderResultsRequestId && _uiState.value.currentSong?.id == songId) {
                        _uiState.value = _uiState.value.copy(isLyricsProviderResultsLoading = false)
                    }
                }
            }
    }

    fun selectLyricsProviderResult(
        songId: String,
        result: LyricsProviderResult,
    ) {
        val requestId = ++lyricsRequestId
        ++lyricsProviderResultsRequestId
        val previousFetchJob = lyricsFetchJob
        val previousRetimeJob = retimeLyricsJob
        previousFetchJob?.cancel()
        previousRetimeJob?.cancel()
        lyricsProviderResultsJob?.cancel()
        _uiState.value =
            _uiState.value.copy(
                isLyricsLoading = false,
                isLyricsProviderResultsLoading = false,
                lyricsTranslationFailed = false,
            )
        lyricsFetchJob =
            viewModelScope.launch {
                previousFetchJob?.join()
                previousRetimeJob?.join()
                if (!isCurrentLyricsRequest(songId, requestId)) return@launch
                lyricsRepository.selectProviderResult(songId, result)
                if (!isCurrentLyricsRequest(songId, requestId)) return@launch
                val document =
                    withContext(Dispatchers.Default) {
                        LyricsUtils.parseMlxDocument(result.lyrics)
                    }
                val parsed =
                    document?.lines
                        ?: withContext(Dispatchers.Default) {
                            LyricsUtils.parseLyrics(result.lyrics)
                        }
                val mlxSongwriters = document?.song?.songwriters.orEmpty()
                _uiState.value =
                    _uiState.value.copy(
                        lyrics = parsed,
                        lyricsAgents = document?.agents ?: emptyMap(),
                        lyricsSongwriters = mlxSongwriters,
                        rawLyrics = result.lyrics,
                        lyricsProvider = lyricsProviderLabel(result.providerName, document),
                        currentLyricLine = 0,
                        manualAiTranslationEnabled = false,
                        mvLyricsRetimed = false,
                    )
                if (mlxSongwriters.isEmpty()) {
                    val ytWriters = lyricsRepository.getSongwriters(songId)
                    if (isCurrentLyricsRequest(songId, requestId) && ytWriters.isNotEmpty()) {
                        _uiState.value = _uiState.value.copy(lyricsSongwriters = ytWriters)
                    }
                }
                val enriched = enrichLyrics(songId, parsed, requestId)
                if (!isCurrentLyricsRequest(songId, requestId)) return@launch
                if (enriched != parsed) {
                    _uiState.value = _uiState.value.copy(lyrics = enriched)
                }
                retimeLyricsIfVideoModeActive(songId, requestId = requestId)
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
        if (isCurrentLyricsRequest(songId, requestId)) {
            _uiState.value = _uiState.value.copy(lyricsTranslationFailed = failed)
        }
        return enriched
    }

    private fun resolveActiveLyricsOffsetVideoId(
        songId: String,
        isVideoActive: Boolean,
    ): String {
        val currentSong = _uiState.value.currentSong
        return if (isVideoActive) {
            if (currentSong?.isVideoSong == true) currentSong.id else (_uiState.value.mvVideoId ?: songId)
        } else {
            if (currentSong?.isVideoSong == true) (_uiState.value.counterpartTrackId ?: songId) else songId
        }
    }

    private fun syncLyricsOffsetForVideoMode(
        songId: String,
        isVideoActive: Boolean,
    ) {
        viewModelScope.launch {
            val targetId = resolveActiveLyricsOffsetVideoId(songId, isVideoActive)
            val offset = lyricsRepository.getLyricsOffset(targetId)
            if (_uiState.value.currentSong?.id == songId && _uiState.value.isVideoModeActive == isVideoActive) {
                _uiState.value = _uiState.value.copy(lyricsOffsetMs = offset)
            }
        }
    }

    fun setLyricsOffset(
        songId: String,
        offsetMs: Int,
    ) {
        val targetId = resolveActiveLyricsOffsetVideoId(songId, _uiState.value.isVideoModeActive)
        if (_uiState.value.currentSong?.id == songId) {
            _uiState.value = _uiState.value.copy(lyricsOffsetMs = offsetMs)
        }
        lyricsOffsetSaveJob?.cancel()
        lyricsOffsetSaveJob =
            viewModelScope.launch {
                delay(150.milliseconds)
                lyricsRepository.setLyricsOffset(targetId, offsetMs)
            }
    }

    /**
     * Persists user-edited lyrics text directly to the Room database and immediately
     * updates [uiState] so the player reflects the changes without a network re-fetch.
     */
    fun saveCustomLyrics(
        songId: String,
        lyricsText: String,
    ) {
        val requestId = ++lyricsRequestId
        val previousFetchJob = lyricsFetchJob
        val previousRetimeJob = retimeLyricsJob
        previousFetchJob?.cancel()
        previousRetimeJob?.cancel()
        _uiState.value = _uiState.value.copy(isLyricsLoading = false, lyricsTranslationFailed = false)
        lyricsFetchJob =
            viewModelScope.launch {
                previousFetchJob?.join()
                previousRetimeJob?.join()
                if (!isCurrentLyricsRequest(songId, requestId)) return@launch
                lyricsRepository.saveCustomLyrics(songId, lyricsText)
                if (!isCurrentLyricsRequest(songId, requestId)) return@launch
                val lyricsDoc =
                    withContext(Dispatchers.Default) {
                        LyricsUtils.parseMlxDocument(lyricsText)
                    }
                val parsed =
                    lyricsDoc?.lines
                        ?: withContext(Dispatchers.Default) {
                            LyricsUtils.parseLyrics(lyricsText)
                        }
                val mlxSongwriters = lyricsDoc?.song?.songwriters.orEmpty()
                _uiState.value =
                    _uiState.value.copy(
                        lyrics = parsed,
                        lyricsAgents = lyricsDoc?.agents ?: emptyMap(),
                        lyricsSongwriters = mlxSongwriters,
                        rawLyrics = lyricsText,
                        lyricsProvider = LOCAL_LYRICS_PROVIDER,
                        currentLyricLine = 0,
                        mvLyricsRetimed = false,
                    )
                if (mlxSongwriters.isEmpty()) {
                    val ytWriters = lyricsRepository.getSongwriters(songId)
                    if (isCurrentLyricsRequest(songId, requestId) && ytWriters.isNotEmpty()) {
                        _uiState.value = _uiState.value.copy(lyricsSongwriters = ytWriters)
                    }
                }
                val enriched = enrichLyrics(songId, parsed, requestId)
                if (!isCurrentLyricsRequest(songId, requestId)) return@launch
                if (enriched != parsed) {
                    _uiState.value = _uiState.value.copy(lyrics = enriched)
                }
                retimeLyricsIfVideoModeActive(songId, requestId = requestId)
            }
    }

    fun updateCurrentLyricLine(positionMs: Long) {
        val lyrics = _uiState.value.lyrics
        if (lyrics.isEmpty()) return

        val lineIndex = LyricsUtils.findCurrentLineIndex(lyrics, positionMs)

        if (lineIndex != _uiState.value.currentLyricLine) {
            _uiState.value = _uiState.value.copy(currentLyricLine = lineIndex)
        }
    }

    data class MusicVideoCanvas(
        val resource: PlaybackResource,
        val clips: List<YouTubeCanvasClip>,
        val needsActualDuration: Boolean,
    ) {
        val url: String get() = resource.videoUrl.orEmpty()
    }

    data class PlayerUiState(
        val currentSong: SongUiModel? = null,
        val isPlaying: Boolean = false,
        val duration: Long = 0L,
        val error: String? = null,
        val lyrics: List<LyricsEntry> = emptyList(),
        val lyricsAgents: Map<String, AgentInfo> = emptyMap(),
        val lyricsSongwriters: List<String> = emptyList(),
        /** Raw lyrics string exactly as stored in the database (LRC/MLX/plain). Used for the edit dialog. */
        val rawLyrics: String? = null,
        val isLyricsLoading: Boolean = false,
        val lyricsProvider: String? = null,
        val lyricsQueryTitle: String? = null,
        val lyricsQueryArtist: String? = null,
        val lyricsOffsetMs: Int = 0,
        val lyricsProviderResults: List<LyricsProviderResult> = emptyList(),
        val isLyricsProviderResultsLoading: Boolean = false,
        val currentLyricLine: Int = 0,
        val manualAiTranslationEnabled: Boolean = false,
        val lyricsTranslationFailed: Boolean = false,
        val isLyricsVisible: Boolean = false,
        val isLyricsExpanded: Boolean = false,
        val dominantColor: Color = DefaultThemeColor,
        val gradientColors: List<Color> =
            listOf(
                DefaultThemeColor,
                Color(
                    (DefaultThemeColor.red * 0.6f),
                    (DefaultThemeColor.green * 0.6f),
                    (DefaultThemeColor.blue * 0.6f),
                ),
                Color.Black,
            ),
        val isLiked: Boolean = false,
        val repeatMode: Int = 0,
        val isShuffleOn: Boolean = false,
        val queueItems: List<QueueItemUiModel> = emptyList(),
        val queueEntryKeys: List<Long> = emptyList(),
        val currentQueueIndex: Int = -1,
        val isQueueLoading: Boolean = false,
        val queueTitle: String? = null,
        val queueChips: List<RadioQueueChip> = emptyList(),
        val isVideoModeActive: Boolean = false,
        val isVideoModeResolving: Boolean = false,
        val isFullscreen: Boolean = false,
        val isQueueVisible: Boolean = false,
        val isVideoAvailable: Boolean = false,
        val isSubtitleActive: Boolean = false,
        /** The YouTube video ID of the resolved MV counterpart (null for native video songs). */
        val mvVideoId: String? = null,
        /** The authoritative audio→video position map from the YouTube counterpart API. */
        val mvPositionMap: CounterpartPositionMap? = null,
        /** The YouTube video ID of the resolved audio counterpart (for native video songs). */
        val counterpartTrackId: String? = null,
        /** True when the currently displayed lyrics have been retimed to the music-video timeline. */
        val mvLyricsRetimed: Boolean = false,
    )

    data class SongUiModel(
        val id: String,
        val title: String,
        val artists: List<ArtistTiny>,
        val thumbnail: String?,
        val duration: Long?,
        val albumId: String? = null,
        val album: String? = null,
        val isExplicit: Boolean = false,
        val explicitness: Boolean? = null,
        val isUploaded: Boolean = false,
        val isVideoSong: Boolean = false,
        val musicVideoType: String? = null,
        val isLiked: Boolean = false,
        val isSaved: Boolean = false,
        val spotifyAnimatedCoverUrl: String? = null,
        val appleMusicAnimatedCoverUrl: String? = null,
        val musicVideoCanvas: MusicVideoCanvas? = null,
        val canvasState: CanvasArtworkState = CanvasArtworkState.NOT_REQUESTED,
    ) {
        val displayThumbnail: String? get() = thumbnail
        val isOfficialMusicVideo: Boolean
            get() = isOfficialVideoType(musicVideoType)
    }

    private fun SongUiModel.toSongItem(): SongItem =
        SongItem(
            id = id,
            title = title,
            thumbnail = thumbnail,
            artists = artists,
            album = album?.let { AlbumTiny(id = albumId, name = it) },
            duration = duration?.div(1000L),
            isExplicit = isExplicit,
            isUploaded = isUploaded,
            musicVideoType = musicVideoType,
            explicitness = explicitness,
        )

    data class LyricLineUiModel(
        val timeMs: Long,
        val text: String,
    )

    data class QueueItemUiModel(
        val id: String,
        val title: String,
        val artists: String,
        val thumbnail: String?,
        val duration: Long?,
        val isExplicit: Boolean = false,
        val isLiked: Boolean = false,
        val isSaved: Boolean = false,
        val sourceTitle: String? = null,
        val isSuggested: Boolean = false,
    )

    private fun SongItem.toQueueItemUiModel(isSuggested: Boolean): QueueItemUiModel =
        QueueItemUiModel(
            id = id,
            title = title,
            artists = artists.joinToString(", ") { it.name }.ifBlank { context.getString(R.string.unknown) },
            thumbnail = thumbnail,
            duration = duration.toDurationMillis(),
            isExplicit = isExplicit,
            isLiked = SongLikeState.isLiked(id),
            isSaved = libraryRemoveToken != null,
            sourceTitle = queueSourceTitle?.localizedQueueSourceTitle(context),
            isSuggested = isSuggested,
        )

    private fun Long?.toDurationMillis(): Long? = this?.coerceAtLeast(0L)?.times(1000L)

    companion object {
        private const val QUEUE_PRELOAD_COUNT = 5

        fun fromLyricsEntry(entry: LyricsEntry): LyricLineUiModel =
            LyricLineUiModel(
                timeMs = entry.time,
                text = entry.text,
            )
    }
}

internal fun computeSeekTarget(
    currentMs: Long,
    durationMs: Long,
    deltaMs: Long,
): Long =
    if (durationMs > 0L) {
        (currentMs + deltaMs).coerceIn(0L, durationMs)
    } else {
        (currentMs + deltaMs).coerceAtLeast(0L)
    }
