/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import coil3.PlatformContext
import coil3.request.ImageRequest
import com.metrolist.desktop.deviceconnect.DesktopDeviceConnect
import com.metrolist.desktop.playback.PlaybackErrorReporter
import com.metrolist.desktop.utils.AppLogger
import com.metrolist.desktop.utils.DesktopImageLoader
import com.metrolist.desktop.utils.DownloadManager
import com.metrolist.desktop.utils.HistoryEntry
import com.metrolist.desktop.utils.HistoryRepository
import com.metrolist.desktop.utils.HistoryStat
import com.metrolist.desktop.utils.SongCacheManager
import com.metrolist.innertubex.extraction.AudioQuality
import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.StreamResolveException
import com.metrolist.innertubex.extraction.strategy.PlaybackClientCatalog
import com.metrolist.innertubex.sabr.SabrFailureKind
import com.metrolist.innertubex.sabr.findSabrProtocolException
import com.metrolist.shared.BuildConfig
import com.metrolist.shared.api.artwork.AppleMusicArtworkService
import com.metrolist.shared.api.musicvideo.CounterpartPositionMap
import com.metrolist.shared.api.musicvideo.MusicTrackResult
import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.api.musicvideo.MusicVideoResult
import com.metrolist.shared.cast.CastConnectionStatus
import com.metrolist.shared.cast.CastDevice
import com.metrolist.shared.cast.CastError
import com.metrolist.shared.cast.CastMedia
import com.metrolist.shared.cast.JmDnsCastDiscovery
import com.metrolist.shared.cast.JvmCastManager
import com.metrolist.shared.cast.shouldHandleCastPlaybackEnd
import com.metrolist.shared.cast.systemCastNetworkAddresses
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.deviceconnect.DcLocalPlaybackState
import com.metrolist.shared.deviceconnect.DcPlaybackAction
import com.metrolist.shared.deviceconnect.DcPlaybackCommand
import com.metrolist.shared.deviceconnect.DcPlaybackSnapshot
import com.metrolist.shared.deviceconnect.DcRepeatMode
import com.metrolist.shared.deviceconnect.DcScrobbleSession
import com.metrolist.shared.deviceconnect.DcSyncError
import com.metrolist.shared.deviceconnect.DeviceConnectPlaybackPort
import com.metrolist.shared.discord.DiscordRpcManager
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.liked_song_title
import com.metrolist.shared.generated.resources.playback_error_age_restricted
import com.metrolist.shared.generated.resources.playback_error_explicit_sign_in
import com.metrolist.shared.generated.resources.playback_error_explicit_signed_in
import com.metrolist.shared.generated.resources.playback_error_network
import com.metrolist.shared.generated.resources.playback_error_no_music_video
import com.metrolist.shared.generated.resources.playback_error_no_playable_stream
import com.metrolist.shared.generated.resources.playback_error_sabr_attestation
import com.metrolist.shared.generated.resources.playback_error_track_not_found
import com.metrolist.shared.generated.resources.playback_error_track_unavailable
import com.metrolist.shared.generated.resources.playback_error_unable_to_play_link
import com.metrolist.shared.generated.resources.playback_error_unknown
import com.metrolist.shared.generated.resources.playback_error_unknown_resolution
import com.metrolist.shared.model.ArtistSource
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.MUSIC_VIDEO_TYPE_VIDEO
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.RepeatMode
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.artworkExplicitness
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.model.previewThumbnailUrl
import com.metrolist.shared.model.varyRadioRecommendations
import com.metrolist.shared.playback.MusicPlayer
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.playback.MusicQueueSnapshot
import com.metrolist.shared.playback.PlaybackErrorContext
import com.metrolist.shared.playback.PlaybackFailureCategory
import com.metrolist.shared.playback.PlaybackFailureClassifier
import com.metrolist.shared.playback.PlaybackRecoveryAction
import com.metrolist.shared.playback.PlaybackRecoveryBudget
import com.metrolist.shared.playback.PlaybackRecoveryPolicy
import com.metrolist.shared.playback.QueueRemoval
import com.metrolist.shared.playback.VideoFrame
import com.metrolist.shared.playback.VideoPlayer
import com.metrolist.shared.playback.VideoPlayerStats
import com.metrolist.shared.playback.findPlaybackHttpStatusCode
import com.metrolist.shared.playback.playbackCrossfadeProgress
import com.metrolist.shared.settings.AnimatedCoverResolution
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.GlobalYouTube
import com.metrolist.shared.state.GlobalYouTubeRepository
import com.metrolist.shared.state.PodcastLibrary
import com.metrolist.shared.state.SongLikeState
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.utils.ScrobbleManager
import com.metrolist.shared.utils.canonicalArtworkUrl
import com.metrolist.shared.youtube.extraction.models.toContentHints
import com.metrolist.shared.youtube.playback.JvmPlaybackNetworkMonitor
import com.metrolist.shared.youtube.playback.PlaybackErrorMessages
import com.metrolist.shared.youtube.playback.PlaybackEventKind
import com.metrolist.shared.youtube.playback.PlaybackEventLog
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.metrolist.shared.youtube.playback.toPlaybackLogDetails
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import org.jetbrains.compose.resources.getString
import org.koin.core.context.GlobalContext
import java.net.URI
import java.nio.file.Files
import java.nio.file.Path
import kotlin.math.cos
import kotlin.math.sin
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

private val WINDOWS_ABSOLUTE_PATH = Regex("^[A-Za-z]:[\\\\/].*")
private val URI_SCHEME_PREFIX = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")

internal fun validatedLocalMediaUrl(
    value: String?,
    relativeTo: Path? = null,
): String? {
    val raw = value?.trim()?.takeIf(String::isNotEmpty) ?: return null
    if (raw.startsWith("//") || raw.startsWith("\\\\")) return null
    return runCatching {
        val path =
            when {
                WINDOWS_ABSOLUTE_PATH.matches(raw) || URI_SCHEME_PREFIX.find(raw) == null -> {
                    relativeTo?.resolve(raw) ?: Path.of(raw)
                }

                else -> {
                    val uri = URI(raw)
                    if (!uri.scheme.equals("file", ignoreCase = true) || !uri.authority.isNullOrEmpty()) return null
                    Path.of(uri)
                }
            }
        val canonical = path.toRealPath()
        canonical.takeIf { Files.isRegularFile(it) }?.toUri()?.toString()
    }.getOrNull()
}

internal fun localPlaybackResource(
    videoId: String,
    hints: ContentHints,
): PlaybackResource? {
    val uri = validatedLocalMediaUrl(hints.endpointParams ?: videoId.takeIf { it.startsWith("file:") }) ?: return null
    return PlaybackResource(
        videoId = videoId,
        url = uri,
        headers = emptyMap(),
        loudnessDb = null,
        expiresAt = null,
        clientName = "local",
        profileId = "device-file",
    )
}

internal fun shouldRequestDesktopVideo(
    musicVideosEnabled: Boolean,
    autoPlayMusicVideos: Boolean,
    showVideoViewer: Boolean,
    showVideoFullscreen: Boolean,
    isVideoSong: Boolean,
    synchronizedPlayback: Boolean = false,
): Boolean =
    musicVideosEnabled &&
        ((autoPlayMusicVideos && isVideoSong) || (!synchronizedPlayback && (showVideoViewer || showVideoFullscreen)))

internal fun shouldRefreshVideoForManualRequest(
    isVideoAvailable: Boolean,
    currentResourceHasVideo: Boolean,
): Boolean = !isVideoAvailable || !currentResourceHasVideo

internal fun hasFreshVideoResource(
    resource: PlaybackResource?,
    now: Instant,
): Boolean = resource?.hasVideo == true && resource.expiresAt?.let { it > now + 60.seconds } != false

internal fun counterpartPlaybackPosition(
    positionMs: Long,
    positionMap: CounterpartPositionMap?,
    switchToVideo: Boolean,
): Long =
    when {
        positionMap == null -> positionMs
        switchToVideo -> positionMap.mapPosition(positionMs)
        else -> positionMap.reversed().mapPosition(positionMs)
    }

internal fun shouldSwitchToCounterpartAudio(
    songId: String,
    resource: PlaybackResource,
): Boolean = resource.videoId == songId && resource.musicVideoId != null

internal fun originalAudioResource(
    songId: String,
    resource: PlaybackResource?,
): PlaybackResource? = resource?.takeIf { it.videoId == songId && it.musicVideoId == null }

internal fun shouldResolveOriginalAudio(
    songId: String,
    resource: PlaybackResource,
    retainedSongId: String?,
): Boolean = shouldSwitchToCounterpartAudio(songId, resource) && retainedSongId != songId

internal fun nextDesktopCrossfadeProgress(
    previousProgress: Float,
    mediaProgress: Float,
    isPlaying: Boolean,
    hasEnded: Boolean,
): Float =
    when {
        isPlaying -> maxOf(previousProgress, mediaProgress)
        hasEnded -> 1f
        else -> previousProgress
    }

internal fun canUseDesktopVideoResource(
    song: SongItem?,
    resource: PlaybackResource?,
    synchronizedPlayback: Boolean,
): Boolean =
    song != null && resource != null &&
        (!synchronizedPlayback || (song.isVideoSong && (resource.musicVideoId ?: resource.videoId) == song.id))

internal fun directPlaybackQueue(
    target: SongItem,
    radioSongs: List<SongItem>,
    isBlocked: (SongItem) -> Boolean,
): List<SongItem> =
    listOf(target) +
        varyRadioRecommendations(
            radioSongs
                .filterNot { it.id == target.id || isBlocked(it) }
                .distinctBy(SongItem::id),
        )

internal fun selectFreshRecommendations(
    songs: List<SongItem>,
    excludedIds: Set<String>,
    previousIds: Set<String>,
    limit: Int,
    isBlocked: (SongItem) -> Boolean,
): List<SongItem> {
    val eligible =
        songs
            .asSequence()
            .filter { it.id.isNotBlank() && it.id !in excludedIds }
            .filterNot(isBlocked)
            .distinctBy(SongItem::id)
            .toList()
    return (eligible.filterNot { it.id in previousIds } + eligible.filter { it.id in previousIds }).take(limit)
}

internal data class RetainedArtworkUrls(
    val appleMusicArtworkUrl: String?,
    val animatedCoverUrl: String?,
)

internal fun retainedArtworkUrls(
    previousSongId: String?,
    nextSongId: String?,
    previousAlbumId: String?,
    nextAlbumId: String?,
    appleMusicArtworkUrl: String?,
    animatedCoverUrl: String?,
    appleMusicArtworkEnabled: Boolean,
    animatedCoversEnabled: Boolean,
): RetainedArtworkUrls {
    val sameSong = previousSongId != null && previousSongId == nextSongId
    val sameAlbum = previousAlbumId != null && previousAlbumId == nextAlbumId
    val sameRelease = sameSong && previousAlbumId == nextAlbumId
    return RetainedArtworkUrls(
        appleMusicArtworkUrl = appleMusicArtworkUrl.takeIf { appleMusicArtworkEnabled && sameRelease },
        animatedCoverUrl = animatedCoverUrl.takeIf { animatedCoversEnabled && (sameRelease || sameAlbum) },
    )
}

internal fun resolvedCurrentArtworkUrl(
    currentTrack: SongItem?,
    appleMusicArtworkUrl: String?,
    appleMusicArtworkSongId: String?,
): String? =
    appleMusicArtworkUrl.takeIf { currentTrack?.id != null && currentTrack.id == appleMusicArtworkSongId }
        ?: currentTrack?.previewThumbnailUrl

internal fun resolvedAnimatedCoverUrl(
    currentTrack: SongItem?,
    animatedCoverUrl: String?,
    animatedCoverSongId: String?,
    animatedCoverAlbumId: String?,
): String? {
    val track = currentTrack ?: return null
    return animatedCoverUrl.takeIf {
        track.id == animatedCoverSongId ||
            (track.album?.id != null && track.album?.id == animatedCoverAlbumId)
    }
}

data class ListenTogetherPlaybackRequest(
    val song: SongItem,
    val queue: List<SongItem> = emptyList(),
    val startIndex: Int = 0,
)

internal fun deviceConnectCanReusePlayback(
    localQueue: MusicQueueSnapshot,
    incomingQueue: MusicQueueSnapshot,
    currentSongId: String?,
    ready: Boolean,
    currentResourceId: String? = currentSongId,
): Boolean {
    if (!ready || currentSongId == null || currentResourceId != currentSongId ||
        currentSongId != incomingQueue.displayedItems.getOrNull(incomingQueue.currentIndex)?.id
    ) {
        return false
    }

    fun MusicQueueSnapshot.withoutAccountTokens() =
        copy(
            displayedItems = displayedItems.map { it.copy(libraryAddToken = null, libraryRemoveToken = null) },
            originalItems = originalItems.map { it.copy(libraryAddToken = null, libraryRemoveToken = null) },
        )
    return localQueue.withoutAccountTokens() == incomingQueue.withoutAccountTokens()
}

internal fun canResolveDeviceConnectTrack(song: SongItem): Boolean = !song.isLocal && !song.id.startsWith("local_")

internal fun MusicPlayer.setPlaying(playing: Boolean) {
    if (playing) resume() else pause()
}

object PlayerState {
    private val _listenTogetherPlaybackRequests = MutableSharedFlow<ListenTogetherPlaybackRequest>(extraBufferCapacity = 1)
    val listenTogetherPlaybackRequests: SharedFlow<ListenTogetherPlaybackRequest> = _listenTogetherPlaybackRequests.asSharedFlow()
    private val database by lazy { GlobalContext.get().get<MusicDatabase>() }
    private val musicVideoResolver by lazy { GlobalContext.get().get<MusicVideoResolver>() }
    private val appleMusicArtworkService by lazy { AppleMusicArtworkService(GlobalYouTube.client) }
    private val animatedArtworkService get() = AppState.animatedArtworkService
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private val castNetworkAddresses = ::systemCastNetworkAddresses
    val castManager =
        JvmCastManager(
            scope = scope,
            mdnsDiscovery = JmDnsCastDiscovery(castNetworkAddresses),
            localAddresses = castNetworkAddresses,
            appVersion = BuildConfig.APP_VERSION,
        )
    private val playbackNetworkMonitor = JvmPlaybackNetworkMonitor(scope) { player.invalidateActiveStreamForNetworkChange() }
    private var lastBlockedAutoSkipSongId: String? = null
    private val streamRecoveryBudgets = mutableMapOf<String, PlaybackRecoveryBudget>()
    private const val REPORTING_TAG = "DeviceConnectReporting"
    private const val VIDEO_FIRST_FRAME_WAIT_MS = 6_000L
    private const val GAPLESS_PRELOAD_WINDOW_MS = 5_000L
    private const val MAX_VIDEO_RECOVERY_ATTEMPTS = 3
    private const val VIDEO_STALL_TIMEOUT_MS = 8_000L

    private data class PlaybackFetchResult(
        val resource: PlaybackResource? = null,
        val failure: Throwable? = null,
    )

    @Volatile
    private var playbackTransitionGeneration = 0L
    private var playbackTransitionJob: Job? = null
        set(job) {
            field = job
            val generation = playbackTransitionGeneration
            job?.invokeOnCompletion {
                scope.launch {
                    if (field === job && isCurrentPlaybackTransition(generation)) isPlaybackLoading = false
                }
            }
        }
    private var automaticCacheJob: Job? = null
    private var automaticCacheAllowedForCurrentTrack = true
    private const val PERSISTENCE_INTERVAL_MS = 5000L
    private var restoringPersistedPlayback = false
    private val playbackStatePersistence = PlaybackStatePersistence()
    private val deviceConnect get() = DesktopDeviceConnect.manager.playbackSync

    @Volatile
    internal var externalReportingEnabled = true
    private var deviceConnectSessionId: String? = null
    private var deviceConnectTrackRevision = -1L
    private var deviceConnectDesiredPlaying = false
    private var deviceConnectBaseSpeed = Settings.shared.playbackSpeed
    private var deviceConnectReady = false
    private var deviceConnectAudioOutputEnabled = true
    private var queueTitle: String? = null
    private var queueFinite = false
    private var deviceConnectCanControl by mutableStateOf(true)

    private data class DeviceConnectQueueUndo(
        val removal: QueueRemoval,
        val originalQueue: MusicQueueSnapshot,
        val removedQueue: MusicQueueSnapshot,
        val sessionId: String,
        val expectedQueueRevision: Long,
    )

    private var deviceConnectQueueUndo: DeviceConnectQueueUndo? = null

    private val deviceConnectPlayback =
        object : DeviceConnectPlaybackPort {
            override suspend fun snapshot(): DcLocalPlaybackState =
                withContext(Dispatchers.Main) {
                    DcLocalPlaybackState(
                        queue = queue.snapshot(),
                        title = queueTitle,
                        repeatMode = DcRepeatMode.valueOf(repeatMode.name),
                        playing = if (deviceConnect.isActive) deviceConnectDesiredPlaying else player.wantsPlayback,
                        positionMs = player.currentPlaybackPositionMs(),
                        durationMs = player.duration.value,
                        speed = if (deviceConnect.isActive) deviceConnectBaseSpeed else player.playbackSpeed(),
                        ready =
                            player.playbackReady && player.loadFailure.value == null &&
                                (!deviceConnect.isActive || deviceConnectReady),
                        finite = queueFinite,
                        scrobbleSession = scrobbleManager.session(),
                    )
                }

            override suspend fun apply(
                snapshot: DcPlaybackSnapshot,
                positionMs: Long,
                shouldCommit: () -> Boolean,
            ) {
                applyDeviceConnectSnapshot(snapshot, positionMs, shouldCommit)
            }

            override suspend fun setPlaying(playing: Boolean) =
                withContext(Dispatchers.Main) {
                    setPlayingFromSync(playing)
                }

            override suspend fun seekTo(positionMs: Long) =
                withContext(Dispatchers.Main) {
                    if (deviceConnectDesiredPlaying) seekToPositionInternal(positionMs)
                }

            override suspend fun setSpeed(speed: Float) =
                withContext(Dispatchers.Main) {
                    applyPlaybackSpeed(speed)
                }

            override suspend fun setAudioOutputEnabled(enabled: Boolean) =
                withContext(Dispatchers.Main) {
                    deviceConnectAudioOutputEnabled = enabled
                    updateVideoAudioRouting()
                }

            override suspend fun extendQueue(shouldCommit: () -> Boolean): DcLocalPlaybackState? {
                if (!shouldCommit()) return null
                withContext(Dispatchers.Main) {
                    loadRecommendations(candidateLimit = 6, playImmediately = false, shouldCommit = shouldCommit)
                }
                return snapshot().takeIf { shouldCommit() }
            }

            override suspend fun acknowledge(snapshot: DcPlaybackSnapshot) =
                withContext(Dispatchers.Main) {
                    deviceConnectSessionId = snapshot.sessionId
                    deviceConnectTrackRevision = snapshot.trackRevision
                    deviceConnectBaseSpeed = snapshot.playback.speed
                }

            override fun setExternalReportingEnabled(
                enabled: Boolean,
                session: DcScrobbleSession?,
            ) {
                val reportingChanged = externalReportingEnabled != enabled
                externalReportingEnabled = enabled
                if (reportingChanged) Logger.i(REPORTING_TAG, "platform reporting enabled=$enabled")
                player.setExternalReportingEnabled(enabled)
                val song = player.currentSong.value
                scrobbleManager.setReportingEnabled(enabled, song, player.isPlaying.value, session)
                if (!enabled) {
                    DiscordRpcManager.clear()
                } else {
                    if (reportingChanged) resetPlaybackTimeTracking(song)
                    DiscordRpcState.updateDiscordRpc()
                }
            }
        }

    suspend fun release() {
        persistPlaybackState(force = true)
        deviceConnect.detach(deviceConnectPlayback)
        ListenTogetherState.close()
        playbackTransitionJob?.cancel()
        videoModeRequestJob?.cancel()
        runCatching { videoPlayer.close() }
        castManager.release()
        playbackNetworkMonitor.stop()
        scope.coroutineContext[Job]?.cancelAndJoin()
    }

    private fun beginPlaybackTransition(allowAutomaticCache: Boolean = true): Long {
        val generation = ++playbackTransitionGeneration
        isPlaybackLoading = true
        restoringPersistedPlayback = false
        automaticCacheAllowedForCurrentTrack = allowAutomaticCache
        playbackTransitionJob?.cancel()
        automaticCacheJob?.cancel()
        gaplessPreloadJob?.cancel()
        gaplessPreloadJob = null
        gaplessPreloadToken = null
        player.cancelNext()
        cancelCrossfadeForManualAction()
        consumeStaleEof = false
        streamRecoveryBudgets.clear()
        videoCrashRecoveryAttempts = 0
        videoPlaybackResource = null
        originalAudioPlayback = null
        showPlayerError = false
        playerErrorMessage = ""
        if (castManager.state.value.status != CastConnectionStatus.DISCONNECTED) {
            scope.launch { castManager.disconnect() }
        }
        return generation
    }

    private fun isCurrentPlaybackTransition(generation: Long): Boolean = generation == playbackTransitionGeneration

    private suspend fun <T> withTrackedPlaybackTransition(
        generation: Long,
        block: suspend () -> T,
    ): T =
        try {
            withContext(Dispatchers.IO) { block() }
        } finally {
            scope.launch {
                if (isCurrentPlaybackTransition(generation)) isPlaybackLoading = false
            }
        }

    val player = MusicPlayer()
    val queue = MusicQueue()
    internal val playbackConnected = MutableStateFlow(true)
    internal val desiredPlayback = MutableStateFlow(false)
    var currentTrack: SongItem? by mutableStateOf(null)
        private set
    private var _appleMusicArtworkUrl: String? by mutableStateOf(null)
    var appleMusicArtworkSongId: String? by mutableStateOf(null)
        private set
    val appleMusicArtworkUrl: String?
        get() = _appleMusicArtworkUrl.takeIf { currentTrack?.id != null && currentTrack?.id == appleMusicArtworkSongId }

    private var _animatedCoverUrl: String? by mutableStateOf(null)
    var animatedCoverSongId: String? by mutableStateOf(null)
        private set
    var animatedCoverAlbumId: String? by mutableStateOf(null)
        private set
    val animatedCoverUrl: String?
        get() = resolvedAnimatedCoverUrl(currentTrack, _animatedCoverUrl, animatedCoverSongId, animatedCoverAlbumId)

    val currentArtworkUrl: String?
        get() = resolvedCurrentArtworkUrl(currentTrack, _appleMusicArtworkUrl, appleMusicArtworkSongId)
    private var artworkFetchJob: Job? = null
    private var animatedCoverFetchJob: Job? = null
    var isPlaying by mutableStateOf(false)
    var isPlaybackLoading by mutableStateOf(false)
        private set
    var progress by mutableStateOf(0f)
    var bufferedProgress by mutableStateOf(0f)
    val playbackPosition = MutableStateFlow(0L)
    val playbackBufferedPosition = MutableStateFlow(0L)
    val playbackDuration = MutableStateFlow(0L)
    var volume by Settings.shared::volume
    internal val volumeState = MutableStateFlow(volume)
    var previousVolume by Settings.shared::previousVolume
    var crossfadeEnabled by Settings.shared::crossfadeEnabled
    var crossfadeDuration by Settings.shared::crossfadeDuration
    internal var crossfadeJob: Job? = null
    var isCrossfading = false
    private var consumeStaleEof = false
    private var pendingEOFDuringCrossfade = false
    private var crossfadeOriginalSong: SongItem? = null
    private var crossfadeOriginalResource: PlaybackResource? = null
    private var crossfadeOriginalPlaybackInstanceId = 0L
    private var gaplessPreloadJob: Job? = null
    private var gaplessPreloadToken: MusicPlayer.PlaybackPreloadToken? = null
    private var gaplessPreloadSong: SongItem? = null
    private var gaplessPreloadResource: PlaybackResource? = null
    private var gaplessPreloadExpectedInstanceId = 0L
    var isExpanded by mutableStateOf(false)
    var isFullscreen by mutableStateOf(false)
    var shuffleEnabled by Settings.shared::shuffleEnabled
    private var localRepeatMode by mutableStateOf(RepeatMode.OFF)
    var repeatMode: RepeatMode
        get() = localRepeatMode
        set(value) {
            if (deviceConnect.intercept(DcPlaybackCommand(DcPlaybackAction.REPEAT, repeatMode = DcRepeatMode.valueOf(value.name)))) return
            if (isListenTogetherGuest()) return
            localRepeatMode = value
        }
    var isSubtitleActive by mutableStateOf(false)

    // Video Viewer
    private val videoPlayer: VideoPlayer =
        VideoPlayer(
            onFrame = { frame ->
                videoFrame = frame
                lastVideoFrameMs = System.currentTimeMillis()
            },
            onEnded = { handleVideoEnded() },
            onSeekLanded = {
                if (isVideoActive) {
                    isVideoResolving = false
                }
            },
            onRenderedFirstFrame = {
                videoCrashRecoveryAttempts = 0
                videoRecoveryAttempts = 0
                isVideoResolving = false
                hasRenderedFirstFrame = true
                lastVideoFrameMs = System.currentTimeMillis()
                videoSeekTimeoutJob?.cancel()
                if (audioPausedForVideo) {
                    audioPausedForVideo = false
                    player.resume()
                }
            },
        )

    init {
        videoPlayer.onStreamExpired = { statusCode ->
            scope.launch { recoverVideo(videoPlayer.getStats().videoPtsMs, reportProfile = true, statusCode = statusCode) }
        }
    }

    var videoFrame by mutableStateOf<VideoFrame?>(null, policy = neverEqualPolicy())
    var isVideoAvailable by mutableStateOf(false)
    var isVideoResolving by mutableStateOf(false)
    var isVideoActive by mutableStateOf(false)
    var mvPositionMap by mutableStateOf<CounterpartPositionMap?>(null)
    var mvVideoId by mutableStateOf<String?>(null)

    private data class OriginalAudioPlayback(
        val songId: String,
        val resource: PlaybackResource,
    )

    private var videoPlaybackResource: PlaybackResource? = null
    private var originalAudioPlayback: OriginalAudioPlayback? = null

    /**
     * Set to the song id once counterpart-music-video resolution has run and found nothing usable,
     * so [LyricsState] does not re-resolve (and re-fetch the failing probe stream) on every
     * retime attempt. Reset on track change.
     */
    var mvResolutionFailedForSong by mutableStateOf<String?>(null)
    private var videoCrashRecoveryAttempts = 0
    private var audioPausedForVideo = false
    private var videoPlaybackJob: Job? = null
    private var videoModeRequestJob: Job? = null
    private var videoModeRequestId = 0L
    private var videoSeekTimeoutJob: Job? = null
    private var pendingVideoUrl: String? = null
    private var videoRecoveryStartMs: Long? = null
    private var videoStallWatchdogJob: Job? = null
    private var lastVideoFrameMs = 0L
    private var hasRenderedFirstFrame = false
    private var videoRecoveryActive = false

    /**
     * Serializes the video pipeline load/play sequence so that concurrent callers
     * (track change, lyrics counterpart resolution, stall watchdog, stream-expired)
     * cannot run [VideoPlayer.load]/[VideoPlayer.play] interleaved with each other or
     * with [stopVideo], which previously tore down the stream mid-open and produced
     * "Direct media stream is closed" / "load failed but recovery already in flight".
     */
    private val videoLoadMutex = Mutex()

    fun toggleVideoViewer() {
        if (UiState.showVideoViewer) {
            closeVideoViewer()
            return
        }
        val song = currentTrack ?: return
        val resource = videoPlaybackResource ?: player.currentPlaybackResource.value ?: return
        if (!isVideoAvailable || !hasFreshVideoResource(resource, Clock.System.now())) {
            refreshVideoForViewer(song)
            return
        }
        UiState.showVideoViewer = true
        scope.launch {
            if (!switchToVideoAudio(song, resource)) {
                if (
                    currentTrack?.id == song.id &&
                    (UiState.showVideoViewer || UiState.showVideoFullscreen)
                ) {
                    refreshVideoForViewer(song)
                }
                return@launch
            }
            if (!UiState.showVideoViewer && !UiState.showVideoFullscreen) return@launch
            LyricsState.retimeCurrentLyricsIfPossible()
            startVideo()
        }
    }

    fun requestVideoMode() {
        val song = currentTrack ?: return
        if (!Settings.shared.enableMusicVideos && !isVideoActive) return
        if (song.id.startsWith("local_") || song.musicVideoType == "MUSIC_VIDEO_TYPE_PODCAST_EPISODE") return
        if (
            !shouldRefreshVideoForManualRequest(
                isVideoAvailable = isVideoAvailable,
                currentResourceHasVideo =
                    hasFreshVideoResource(
                        videoPlaybackResource ?: player.currentPlaybackResource.value,
                        Clock.System.now(),
                    ),
            )
        ) {
            toggleVideoViewer()
            return
        }
        if (keepsCanonicalMedia()) {
            selectVideoMode(song, playbackTransitionGeneration)
        } else {
            refreshVideoForViewer(song)
        }
    }

    private fun refreshVideoForViewer(song: SongItem) {
        isVideoResolving = true
        UiState.showVideoViewer = true
        videoPlaybackResource = null
        attachBackgroundVideoResource(song, playbackTransitionGeneration)
    }

    private fun keepsCanonicalMedia(): Boolean = deviceConnect.isActive || ListenTogetherState.listenTogetherManager.isInRoom.value

    private fun selectVideoMode(
        song: SongItem,
        generation: Long,
        resolvedVideo: MusicVideoResult.Found? = null,
    ) {
        val sessionId = deviceConnect.state.value.sessionId
        val queueRevision = deviceConnect.queueRevision
        val trackRevision = deviceConnect.trackRevision
        val playbackInstanceId = player.currentPlaybackInstanceId
        val queueIndex = queue.currentIndex.value
        videoModeRequestJob?.cancel()
        val requestId = ++videoModeRequestId

        fun isCurrentRequest(): Boolean =
            requestId == videoModeRequestId && isCurrentPlaybackTransition(generation) &&
                sessionId == deviceConnect.state.value.sessionId

        fun isCurrentSource(): Boolean =
            isCurrentRequest() && player.currentPlaybackInstanceId == playbackInstanceId &&
                currentTrack?.id == song.id && queue.currentIndex.value == queueIndex

        videoModeRequestJob =
            scope.launch {
                isVideoResolving = true
                try {
                    val resolved =
                        resolvedVideo ?: if (song.isVideoSong) {
                            MusicVideoResult.Found(song.id)
                        } else {
                            withContext(Dispatchers.IO) { musicVideoResolver.resolveMusicVideo(song) } as? MusicVideoResult.Found
                        }
                    if (!isCurrentSource()) return@launch
                    val target =
                        if (resolved?.videoId == song.id) {
                            song
                        } else {
                            resolved?.let {
                                withContext(Dispatchers.IO) { GlobalYouTubeRepository.instance.getSongMetadata(it.videoId) }
                            }
                        }
                    if (!isCurrentSource()) return@launch
                    if (target == null || resolved == null) {
                        playerErrorMessage = getString(Res.string.playback_error_no_music_video)
                        showPlayerError = true
                        return@launch
                    }
                    val positionMs = player.currentPlaybackPositionMs()
                    val mappedPosition = resolved.positionMap?.mapPosition(positionMs) ?: positionMs
                    if (target.id != song.id &&
                        deviceConnect.intercept(
                            DcPlaybackCommand(
                                DcPlaybackAction.REPLACE_CURRENT,
                                songs = listOf(target),
                                positionMs = mappedPosition,
                                expectedTrackRevision = trackRevision,
                            ),
                            expectedQueueRevision = queueRevision,
                            expectedSessionId = sessionId,
                        )
                    ) {
                        UiState.showVideoViewer = true
                        return@launch
                    }
                    if (target.id != song.id && isListenTogetherGuest()) return@launch
                    val resource =
                        withContext(Dispatchers.IO) {
                            fetchPlaybackResource(target.id, target.toContentHints().copy(wantVideo = true), song = target)
                        }
                    if (!isCurrentSource()) return@launch
                    if (resource == null || !resource.hasVideo || (resource.musicVideoId ?: resource.videoId) != target.id) {
                        playerErrorMessage = getString(Res.string.playback_error_no_music_video)
                        showPlayerError = true
                        return@launch
                    }
                    if (target.id != song.id) {
                        if (deviceConnect.isActive || isListenTogetherGuest()) return@launch
                        val playing = player.wantsPlayback
                        val currentPosition = player.currentPlaybackPositionMs()
                        val targetPosition = resolved.positionMap?.mapPosition(currentPosition) ?: currentPosition
                        val prepared =
                            withContext(Dispatchers.IO) {
                                player.playRecovered(
                                    song = target,
                                    resource = resource,
                                    positionMs = targetPosition,
                                    resumePlayback = playing,
                                    shouldCommit = {
                                        isCurrentRequest() && currentTrack?.id == song.id && queue.currentIndex.value == queueIndex &&
                                            !deviceConnect.isActive && !isListenTogetherGuest()
                                    },
                                    replaceCurrentQueueItem = true,
                                )
                            }
                        if (!prepared || !isCurrentRequest()) return@launch
                        queue.replaceCurrent(target)
                        queueChanged()
                        updateCurrentTrack(target, startArtworkFetch = true)
                        desiredPlayback.value = playing
                        ListenTogetherState.listenTogetherManager.publishHostPlaybackChange(trackChanged = true)
                    } else {
                        player.attachPlaybackResource(resource)
                    }
                    UiState.showVideoViewer = true
                    isVideoAvailable = true
                    mvVideoId = target.id
                    mvPositionMap = resolved.positionMap
                    LyricsState.retimeCurrentLyricsIfPossible()
                    startVideo(force = true)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    if (isCurrentRequest()) showPlaybackFetchError(error)
                } finally {
                    if (requestId == videoModeRequestId) isVideoResolving = false
                }
            }
    }

    fun closeVideoViewer() {
        videoModeRequestId++
        videoModeRequestJob?.cancel()
        isVideoResolving = false
        videoCrashRecoveryAttempts = 0
        UiState.showVideoViewer = false
        UiState.showVideoFullscreen = false
        stopVideo()
        LyricsState.restoreOriginalLyricsIfRetimed()
        restoreOriginalAudioSource()
    }

    private suspend fun switchToVideoAudio(
        song: SongItem,
        resource: PlaybackResource,
        originalResource: PlaybackResource? = player.currentPlaybackResource.value,
    ): Boolean {
        if (!shouldSwitchToCounterpartAudio(song.id, resource)) return true
        if (
            originalAudioPlayback?.songId == song.id &&
            player.currentPlaybackResource.value?.musicVideoId == resource.musicVideoId
        ) {
            return true
        }
        val original =
            originalAudioPlayback
                ?.takeIf { it.songId == song.id }
                ?: originalAudioResource(song.id, originalResource)?.let { OriginalAudioPlayback(song.id, it) }
                ?: return false
        val playbackSong = player.currentSong.value?.takeIf { it.id == song.id } ?: return false
        val playbackInstanceId = player.currentPlaybackInstanceId
        val positionMap = mvPositionMap
        val switched =
            withContext(Dispatchers.IO) {
                player.playRecovered(
                    song = playbackSong,
                    resource = resource,
                    positionMs = 0L,
                    resumePlayback = player.wantsPlayback,
                    handoffPosition = { position ->
                        counterpartPlaybackPosition(position, positionMap, switchToVideo = true)
                    },
                    shouldCommit = {
                        currentTrack?.id == song.id &&
                            (UiState.showVideoViewer || UiState.showVideoFullscreen)
                    },
                    recoveryPlaybackInstanceId = playbackInstanceId,
                )
            }
        if (switched) {
            originalAudioPlayback = original
            if (!UiState.showVideoViewer && !UiState.showVideoFullscreen) restoreOriginalAudioSource()
        }
        return switched
    }

    private fun restoreOriginalAudioSource() {
        val original = originalAudioPlayback ?: return
        val song = player.currentSong.value?.takeIf { it.id == original.songId } ?: return
        val playbackInstanceId = player.currentPlaybackInstanceId
        val positionMap = mvPositionMap
        val resumePlayback = player.wantsPlayback
        scope.launch(Dispatchers.IO) {
            val restored =
                player.playRecovered(
                    song = song,
                    resource = original.resource,
                    positionMs = 0L,
                    resumePlayback = resumePlayback,
                    handoffPosition = { position ->
                        counterpartPlaybackPosition(position, positionMap, switchToVideo = false)
                    },
                    shouldCommit = {
                        currentTrack?.id == original.songId &&
                            (
                                !isVideoAvailable ||
                                    (!UiState.showVideoViewer && !UiState.showVideoFullscreen)
                            )
                    },
                    recoveryPlaybackInstanceId = playbackInstanceId,
                )
            if (restored && originalAudioPlayback === original) originalAudioPlayback = null
        }
    }

    private fun stopVideo() {
        videoSeekTimeoutJob?.cancel()
        videoStallWatchdogJob?.cancel()
        videoStallWatchdogJob = null
        videoPlaybackJob?.cancel()
        videoPlaybackJob = null
        pendingVideoUrl = null
        videoRecoveryStartMs = null
        videoFrame = null
        videoPlayer.close()
        isVideoActive = false
        isVideoResolving = false
        if (audioPausedForVideo) {
            audioPausedForVideo = false
            player.resume()
        }
        updateVideoAudioRouting()
    }

    private var videoRecoveryAttempts = 0

    private fun handleVideoEnded() {
        val currentMs = player.currentPosition.value
        val totalMs = player.duration.value
        val isAudioStillPlaying = player.isPlaying.value

        // If we know the duration and we're within 8 seconds of the end, it's a natural end.
        val isNearEnd = totalMs > 0 && currentMs >= totalMs - 8000L

        Logger.i(
            "PlayerState",
            "handleVideoEnded: pos=${currentMs}ms/${totalMs}ms" +
                " audioPlaying=$isAudioStillPlaying nearEnd=$isNearEnd" +
                " recoveryAttempt=$videoRecoveryAttempts/$MAX_VIDEO_RECOVERY_ATTEMPTS",
        )

        if (!isNearEnd &&
            isVideoAvailable &&
            (UiState.showVideoViewer || UiState.showVideoFullscreen)
        ) {
            recoverVideo(
                player.currentPosition.value,
                reportProfile = !isNearEnd,
            )
        } else {
            videoRecoveryAttempts = 0
            isVideoActive = false
            updateVideoAudioRouting()
        }
    }

    private fun recoverVideo(
        resumeMs: Long,
        reportProfile: Boolean = false,
        statusCode: Int? = null,
    ) {
        if (videoRecoveryActive) return
        if (videoRecoveryAttempts >= MAX_VIDEO_RECOVERY_ATTEMPTS) {
            Logger.w("PlayerState", "Video recovery aborted: max attempts reached")
            markVideoUnavailable()
            return
        }
        videoRecoveryActive = true
        videoRecoveryAttempts++
        val generation = playbackTransitionGeneration
        val resume = resumeMs.takeIf { it > 0 } ?: player.currentPosition.value
        scope.launch {
            try {
                if (reportProfile) reportVideoProfileFailure(statusCode)
                stopVideo()
                delay(1000)
                if (!isCurrentPlaybackTransition(generation)) return@launch
                Logger.i("PlayerState", "Refreshing playback resource for video recovery attempt #$videoRecoveryAttempts")
                val res = refreshVideoResource()
                val refreshed = res != null
                Logger.i(
                    "PlayerState",
                    "Refresh result: success=$refreshed hasVideo=${res?.hasVideo}" +
                        " hasSabrVideo=${res?.hasSabrVideo} hasDirectVideo=${res?.hasDirectVideo}",
                )
                if (refreshed && res?.hasVideo == true) {
                    startVideo(force = true, startMs = resume, resetRecovery = false)
                } else {
                    markVideoUnavailable()
                }
            } finally {
                videoRecoveryActive = false
            }
        }
    }

    private suspend fun refreshVideoResource(): PlaybackResource? {
        val song = queue.currentItem() ?: currentTrack ?: return null
        val generation = playbackTransitionGeneration
        val playbackInstanceId = player.currentPlaybackInstanceId
        if (!canUseDesktopVideoResource(song, player.currentPlaybackResource.value, keepsCanonicalMedia())) return null
        if (!player.refreshPlaybackResource(wantVideo = true)) return null
        return player.currentPlaybackResource.value?.takeIf {
            isCurrentPlaybackTransition(generation) && player.currentPlaybackInstanceId == playbackInstanceId &&
                currentTrack?.id == song.id && queue.currentItem()?.id == song.id &&
                canUseDesktopVideoResource(song, it, keepsCanonicalMedia())
        }
    }

    private suspend fun reportVideoProfileFailure(statusCode: Int?) {
        val resource = player.currentPlaybackResource.value ?: return
        val track = currentTrack ?: return
        val resolver = GlobalYouTubeRepository.streamResolver ?: return
        val category =
            when (statusCode) {
                401 -> PlaybackFailureCategory.TOKEN
                403 -> PlaybackFailureCategory.CDN_FORBIDDEN
                404, 410, 416 -> PlaybackFailureCategory.URL_EXPIRED
                else -> PlaybackFailureCategory.UNKNOWN
            }
        runCatching {
            resolver.reportPlaybackFailure(
                videoId = resource.videoId,
                clientName = resource.clientName,
                responseCode = statusCode,
                profileId = resource.profileId,
                hints = track.toContentHints(),
                category = category,
            )
        }
    }

    private fun startVideoStallWatchdog() {
        videoStallWatchdogJob?.cancel()
        videoStallWatchdogJob =
            scope.launch {
                while (videoStallWatchdogJob?.isActive == true) {
                    delay(1000)
                    val timeout = if (hasRenderedFirstFrame) VIDEO_STALL_TIMEOUT_MS else VIDEO_STALL_TIMEOUT_MS * 2
                    if (
                        shouldRecoverStalledVideo(
                            isVideoActive = isVideoActive,
                            isAudioPlaying = player.isPlaying.value,
                            isVideoResolving = isVideoResolving,
                            recoveryActive = videoRecoveryActive,
                            lastVideoFrameMs = lastVideoFrameMs,
                            nowMs = System.currentTimeMillis(),
                            timeoutMs = timeout,
                        )
                    ) {
                        Logger.w("PlayerState", "Video stall watchdog triggered (no frame for ${timeout}ms)")
                        recoverVideo(player.currentPosition.value)
                    }
                }
            }
    }

    fun getVideoStats(): VideoPlayerStats {
        val stats = videoPlayer.getStats()
        val song = currentTrack
        val vid = stats.videoId.ifBlank { song?.id ?: "" }
        val pos = player.currentPosition.value
        val res = player.currentPlaybackResource.value
        val isSabr = res?.hasSabrVideo == true
        val resolvedSource =
            if (stats.streamSource.isNotBlank()) {
                stats.streamSource
            } else if (isSabr) {
                "SABR Video Stream"
            } else if (res?.videoUrl?.startsWith("http", ignoreCase = true) == true) {
                "HTTP Range (Direct Chunked)"
            } else {
                "Local Video Stream"
            }
        val activeAudioClock = if (videoPlayer.hasOwnAudio) stats.audioClockMs else pos
        val syncOffset = activeAudioClock - stats.videoPtsMs
        val counterpart = res?.counterpartSource ?: ""
        val mvVid = res?.musicVideoId
        val displayVid = if (!mvVid.isNullOrBlank() && mvVid != vid) "$vid (MV: $mvVid)" else vid
        return stats.copy(
            videoId = displayVid,
            volume = volume,
            audioClockMs = activeAudioClock,
            avSyncOffsetMs = syncOffset,
            streamSource = resolvedSource,
            counterpartSource = counterpart,
            isResolving = isVideoResolving,
        )
    }

    fun copyVideoDebugInfo() {
        val stats = getVideoStats()
        val track = currentTrack
        val artistNames = track?.artists?.joinToString { it.name } ?: "Unknown"
        val videoBitrateStr = if (stats.videoBitrateKbps > 0) " (${stats.videoBitrateKbps} kbps)" else ""
        val audioBitrateStr = if (stats.audioBitrateKbps > 0) " (${stats.audioBitrateKbps} kbps)" else ""
        val optimalResStr =
            if (stats.optimalResolution.isNotBlank() && stats.optimalResolution != stats.videoResolution) {
                " (Optimal: ${stats.optimalResolution})"
            } else {
                ""
            }
        val pixelFormatStr =
            if (stats.colorSpace.isNotBlank()) {
                "${stats.pixelFormat.ifBlank { "N/A" }} (${stats.colorSpace})"
            } else {
                stats.pixelFormat.ifBlank { "N/A" }
            }
        val framesStr = "${stats.decodedFrames} decoded, ${stats.renderedFrames} rendered, ${stats.droppedFrames} dropped"
        val syncStr = "${stats.avSyncOffsetMs} ms (PTS: ${stats.videoPtsMs} ms, Audio: ${stats.audioClockMs} ms)"

        val sb = StringBuilder()
        sb.appendLine("=== Metrolist Video Stats for Nerds ===")
        sb.appendLine("Video ID: ${stats.videoId.ifBlank { "N/A" }}")
        sb.appendLine("Track: ${track?.title ?: "Unknown"} - $artistNames")
        if (stats.counterpartSource.isNotBlank()) {
            sb.appendLine("MV Source: ${stats.counterpartSource}")
        }
        sb.appendLine("CPN: ${stats.cpn.ifBlank { "N/A" }}")
        sb.appendLine("Video Codec: ${stats.videoCodec.ifBlank { "N/A" }}$videoBitrateStr")
        sb.appendLine("Audio Codec: ${stats.audioCodec.ifBlank { "N/A" }}$audioBitrateStr")
        sb.appendLine("Container: ${stats.containerFormat.ifBlank { "N/A" }}")
        sb.appendLine("Resolution: ${stats.videoResolution.ifBlank { "N/A" }}$optimalResStr")
        sb.appendLine("FPS: ${"%.2f".format(stats.fps)} / ${"%.2f".format(stats.targetFps)} (Nominal)")
        sb.appendLine("Pixel Format: $pixelFormatStr")
        sb.appendLine("Frames: $framesStr")
        sb.appendLine("A/V Sync Offset: $syncStr")
        sb.appendLine("Render Latency: ${"%.2f".format(stats.renderDurationMs)} ms")
        sb.appendLine("Stream Source: ${stats.streamSource.ifBlank { "N/A" }}")
        sb.appendLine("Stream Position: ${stats.streamPositionBytes} / ${stats.mediaSizeBytes} bytes")
        sb.appendLine("Volume: ${(stats.volume * 100).toInt()}%")
        AppState.copyToClipboard(sb.toString())
    }

    private fun updateVideoAudioRouting(level: Float = volume) {
        val videoOwnsAudio = isVideoActive && videoPlayer.hasOwnAudio
        player.setAudioOutputEnabled(deviceConnectAudioOutputEnabled && !videoOwnsAudio)
        player.setVolume((level * 100).toInt())
        videoPlayer.setVolume(if (deviceConnectAudioOutputEnabled) level else 0f)
    }

    private fun retainOriginalAudioForCounterpart(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        if (!shouldResolveOriginalAudio(song.id, resource, originalAudioPlayback?.songId)) return
        val playbackInstanceId = player.currentPlaybackInstanceId
        scope.launch(Dispatchers.IO) {
            val resolvedVideo = musicVideoResolver.resolveMusicVideo(song) as? MusicVideoResult.Found
            val original =
                originalAudioResource(
                    song.id,
                    fetchPlaybackResource(
                        song.id,
                        song.toContentHints().copy(wantVideo = false),
                        song = song,
                    ),
                ) ?: return@launch
            withContext(Dispatchers.Main) {
                if (
                    player.currentPlaybackInstanceId != playbackInstanceId ||
                    player.currentSong.value?.id != song.id ||
                    player.currentPlaybackResource.value?.musicVideoId != resource.musicVideoId ||
                    !shouldResolveOriginalAudio(song.id, resource, originalAudioPlayback?.songId)
                ) {
                    return@withContext
                }
                originalAudioPlayback = OriginalAudioPlayback(song.id, original)
                resolvedVideo?.takeIf { it.videoId == resource.musicVideoId }?.let {
                    mvVideoId = it.videoId
                    mvPositionMap = it.positionMap
                }
                if (!UiState.showVideoViewer && !UiState.showVideoFullscreen) {
                    restoreOriginalAudioSource()
                } else {
                    LyricsState.retimeCurrentLyricsIfPossible()
                }
            }
        }
    }

    private suspend fun onTrackPlaybackStarted(
        song: SongItem,
        resource: PlaybackResource,
        generation: Long,
    ) {
        if (deviceConnect.isActive && !deviceConnect.isFollowing) {
            deviceConnectDesiredPlaying = true
            deviceConnectReady = true
            desiredPlayback.value = true
            deviceConnect.localStateChanged(trackChanged = true)
        }
        if (resource.hasVideo) {
            withContext(Dispatchers.Main) {
                videoPlaybackResource = resource
                isVideoAvailable = true
                if (song.isVideoSong || UiState.showVideoViewer || UiState.showVideoFullscreen || isVideoActive) {
                    LyricsState.retimeCurrentLyricsIfPossible()
                }
                if (UiState.showVideoViewer || UiState.showVideoFullscreen || isVideoActive) {
                    startVideo(force = true)
                }
            }
        } else {
            if (resource.isSabr) {
                withContext(Dispatchers.Main) { markVideoUnavailable() }
            } else {
                attachBackgroundVideoResource(song, generation)
            }
        }
    }

    private fun startVideo(
        force: Boolean = false,
        startMs: Long? = null,
        resetRecovery: Boolean = true,
    ) {
        if (!UiState.showVideoViewer && !UiState.showVideoFullscreen) return
        val targetUrl = player.currentPlaybackResource.value?.videoUrl
        if (!force && pendingVideoUrl == targetUrl && targetUrl != null) {
            return
        }
        pendingVideoUrl = targetUrl
        videoRecoveryStartMs = startMs
        videoPlaybackJob?.cancel()
        videoPlaybackJob =
            scope.launch {
                isVideoResolving = true
                try {
                    var resource = player.currentPlaybackResource.value
                    if (resource == null) {
                        // Cached playback is resolving resource asynchronously, wait for it
                        pendingVideoUrl = null
                        return@launch
                    }
                    if (keepsCanonicalMedia() && (resource.musicVideoId ?: resource.videoId) != queue.currentItem()?.id) {
                        pendingVideoUrl = null
                        return@launch
                    }
                    val videoUrl = resource.videoUrl
                    val videoHeaders = resource.headers

                    val hasPot = videoUrl?.let { it.contains("&pot=") || it.contains("?pot=") } ?: false
                    val urlHost = videoUrl?.let { runCatching { java.net.URI(it).host }.getOrNull() } ?: "null"
                    Logger.i(
                        "PlayerState",
                        "startVideo: hasSabrVideo=${resource.hasSabrVideo}" +
                            " hasDirectVideo=${resource.hasDirectVideo} host=$urlHost" +
                            " hasPot=$hasPot client=${resource.clientName}" +
                            " clen=${resource.videoContentLengthBytes}",
                    )

                    if (!resource.hasVideo) {
                        markVideoUnavailable()
                        return@launch
                    }

                    val wasPlaying = isPlaying
                    val positionProvider: () -> Long = { videoRecoveryStartMs ?: player.currentPosition.value }

                    val loaded =
                        videoLoadMutex.withLock {
                            var loadedInner =
                                withContext(Dispatchers.IO) {
                                    if (resource!!.hasSabrVideo) {
                                        player.createSabrVideoSource(resource!!)?.let { source ->
                                            videoPlayer.load(source) { positionProvider() }
                                        } ?: false
                                    } else if (!videoUrl.isNullOrBlank() && !videoUrl.startsWith("sabr-video://")) {
                                        videoPlayer.load(videoUrl, videoHeaders) {
                                            positionProvider()
                                        }
                                    } else {
                                        false
                                    }
                                }

                            if (!loadedInner &&
                                !videoRecoveryActive &&
                                isCurrentPlaybackTransitionSafeForVideo() &&
                                (UiState.showVideoViewer || UiState.showVideoFullscreen)
                            ) {
                                val freshResource = refreshVideoResource()
                                if (freshResource != null) {
                                    val freshVideoUrl = freshResource.videoUrl
                                    val freshHeaders = freshResource.headers
                                    if (freshResource.hasVideo) {
                                        resource = freshResource
                                        loadedInner =
                                            withContext(Dispatchers.IO) {
                                                if (!canUseDesktopVideoResource(
                                                        queue.currentItem(),
                                                        freshResource,
                                                        keepsCanonicalMedia(),
                                                    )
                                                ) {
                                                    return@withContext false
                                                }
                                                if (freshResource.hasSabrVideo) {
                                                    player.createSabrVideoSource(freshResource)?.let { source ->
                                                        videoPlayer.load(source) { positionProvider() }
                                                    } ?: false
                                                } else if (!freshVideoUrl.isNullOrBlank() && !freshVideoUrl.startsWith("sabr-video://")) {
                                                    videoPlayer.load(freshVideoUrl, freshHeaders) {
                                                        positionProvider()
                                                    }
                                                } else {
                                                    false
                                                }
                                            }
                                        if (loadedInner) pendingVideoUrl = freshVideoUrl
                                    }
                                }
                            }
                            loadedInner
                        }

                    if (!loaded) {
                        if (videoRecoveryActive) {
                            Logger.w("PlayerState", "startVideo: load failed but recovery already in flight, deferring")
                            return@launch
                        }
                        Logger.w("PlayerState", "startVideo: load failed")
                        markVideoUnavailable()
                        return@launch
                    }
                    if (!isCurrentPlaybackTransitionSafeForVideo()) {
                        return@launch
                    }

                    val shouldStartPaused = !isPlaying
                    Logger.i("PlayerState", "startVideo: load succeeded, calling videoPlayer.play(startPaused=$shouldStartPaused)")
                    hasRenderedFirstFrame = false
                    lastVideoFrameMs = System.currentTimeMillis()
                    videoLoadMutex.withLock { videoPlayer.play(startPaused = shouldStartPaused) }
                    isVideoActive = true
                    if (resetRecovery) videoRecoveryAttempts = 0
                    videoRecoveryStartMs = null
                    updateVideoAudioRouting()
                    startVideoStallWatchdog()
                    waitForFirstVideoFrame()
                    if (isPlaying) {
                        videoPlayer.resume()
                    }
                    Logger.i("PlayerState", "startVideo: finished waitForFirstVideoFrame, hasVideoFrame=${videoFrame != null}")
                } finally {
                    isVideoResolving = false
                }
            }
    }

    /** Marks the current video unavailable. */
    private fun markVideoUnavailable() {
        videoCrashRecoveryAttempts = 0
        isVideoAvailable = false
        videoPlaybackResource = null
        if (originalAudioPlayback?.songId == currentTrack?.id) {
            restoreOriginalAudioSource()
        } else {
            originalAudioPlayback = null
        }
        mvPositionMap = null
        mvVideoId = null
        mvResolutionFailedForSong = null
        stopVideo()
        // The viewer remains open so if the next song has a video, it plays automatically.
    }

    private suspend fun waitForFirstVideoFrame() {
        val deadline = System.currentTimeMillis() + VIDEO_FIRST_FRAME_WAIT_MS
        while (videoFrame == null && System.currentTimeMillis() < deadline && videoPlaybackJob?.isActive == true) {
            delay(50)
        }
    }

    private fun isCurrentPlaybackTransitionSafeForVideo(): Boolean =
        videoPlaybackJob?.isActive == true && currentTrack?.id == player.currentSong.value?.id

    fun toggleExpandedMode() {
        if (isExpanded) exitExpanded() else enterExpanded()
    }

    fun enterExpanded() {
        isExpanded = true
        UiState.isPlayerExpanded = true
    }

    fun exitExpanded() {
        UiState.isPlayerExpanded = false
        isExpanded = false
    }

    internal var recommendationPool: List<SongItem> = emptyList()
    internal var recommendationCursor = 0
    internal val queuedSongIds = linkedSetOf<String>()
    private val recommendationLoadMutex = Mutex()
    private var recommendationPrefetchJob: Job? = null
    private var recentRecommendationIds = emptySet<String>()

    var swapPlayerControls by Settings.shared::swapPlayerControls
    var animatedGradient by Settings.shared::animatedGradient

    var showPlayerError by mutableStateOf(false)
    var playerErrorMessage by mutableStateOf("")

    // Liked songs
    var likedSongs by mutableStateOf<List<SongItem>>(emptyList())
    var userPlaylists by mutableStateOf<List<PlaylistItem>>(emptyList())
    var userPlaylistMembership by mutableStateOf<Set<String>>(emptySet())
    var isUserPlaylistsLoading by mutableStateOf(false)
    var showAddToPlaylistSong by mutableStateOf<SongItem?>(null)

    internal val scrobbleManager = ScrobbleManager(scope)

    internal fun updateCurrentTrack(
        newTrack: SongItem?,
        startArtworkFetch: Boolean = true,
    ) {
        val previousTrack = currentTrack
        val retained =
            retainedArtworkUrls(
                previousSongId = previousTrack?.id,
                nextSongId = newTrack?.id,
                previousAlbumId = previousTrack?.album?.id,
                nextAlbumId = newTrack?.album?.id,
                appleMusicArtworkUrl = _appleMusicArtworkUrl,
                animatedCoverUrl = _animatedCoverUrl,
                appleMusicArtworkEnabled = Settings.shared.enableAppleMusicArtwork,
                animatedCoversEnabled = Settings.shared.enableAnimatedCovers,
            )

        artworkFetchJob?.cancel()
        if (retained.animatedCoverUrl == null) {
            animatedCoverFetchJob?.cancel()
        }

        currentTrack = newTrack
        _appleMusicArtworkUrl = retained.appleMusicArtworkUrl
        appleMusicArtworkSongId = if (retained.appleMusicArtworkUrl != null) newTrack?.id else null
        _animatedCoverUrl = retained.animatedCoverUrl
        animatedCoverSongId = if (retained.animatedCoverUrl != null) newTrack?.id else null
        animatedCoverAlbumId = if (retained.animatedCoverUrl != null) newTrack?.album?.id else null

        if (newTrack != null && startArtworkFetch) {
            if (retained.appleMusicArtworkUrl == null) {
                fetchAppleMusicArtwork(newTrack)
            }
            if (retained.animatedCoverUrl == null) {
                fetchAnimatedCover(newTrack)
            }
        }
    }

    private fun fetchAppleMusicArtwork(song: SongItem) {
        if (!Settings.shared.enableAppleMusicArtwork) return
        val artist = song.artists.joinToString(", ") { it.name }
        if (artist.isBlank()) return
        val songId = song.id

        artworkFetchJob?.cancel()
        artworkFetchJob =
            scope.launch {
                val artworkUrl =
                    withContext(Dispatchers.IO) {
                        appleMusicArtworkService.fetchArtwork(
                            title = song.title,
                            artist = artist,
                            album = song.album?.name,
                            explicit = song.artworkExplicitness,
                        )
                    }
                if (artworkUrl != null && Settings.shared.enableAppleMusicArtwork && currentTrack?.id == songId) {
                    preloadAppleMusicArtwork(artworkUrl)
                    if (Settings.shared.enableAppleMusicArtwork && currentTrack?.id == songId) {
                        _appleMusicArtworkUrl = artworkUrl
                        appleMusicArtworkSongId = songId
                    }
                }
            }
    }

    private suspend fun preloadAppleMusicArtwork(url: String) {
        try {
            withContext(Dispatchers.IO) {
                val context = PlatformContext.INSTANCE
                val request =
                    ImageRequest
                        .Builder(context)
                        .data(canonicalArtworkUrl(url))
                        .size(720, 720)
                        .build()
                DesktopImageLoader.create(context).execute(request)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Preloading is an optimization; the normal image request still handles failures.
        }
    }

    private fun fetchAnimatedCover(song: SongItem) {
        if (!Settings.shared.enableAnimatedCovers) return
        val artist = song.artists.joinToString(", ") { it.name }
        if (artist.isBlank()) return
        val songId = song.id

        animatedCoverFetchJob?.cancel()
        animatedCoverFetchJob =
            scope.launch {
                val result =
                    withContext(Dispatchers.IO) {
                        animatedArtworkService.fetchAnimatedCover(
                            title = song.title,
                            artist = artist,
                            album = song.album?.name,
                            explicit = song.artworkExplicitness,
                        )
                    }
                if (Settings.shared.enableAnimatedCovers && currentTrack?.id == songId) {
                    _animatedCoverUrl = result?.url
                    animatedCoverSongId = songId
                    animatedCoverAlbumId = song.album?.id
                }
            }
    }

    init {
        playbackNetworkMonitor.start()
        scope.launch { likedSongs = loadLikedSongs() }
        // Legacy rows have no account owner and must never be submitted to a later account.
        scope.launch(Dispatchers.IO) {
            runCatching { HistoryRepository.clearQueuedScrobbles() }
                .onFailure { AppLogger.warning("PlayerState", "Failed to clear legacy queued scrobbles", it) }
        }
        // Apply initial volume to player
        updateVideoAudioRouting()
        val playbackSpeed = Settings.shared.playbackSpeed.coerceIn(0.5f, 2f)
        player.setPlaybackSpeed(playbackSpeed)
        videoPlayer.setPlaybackSpeed(playbackSpeed)

        scope.launch {
            snapshotFlow { Settings.shared.enableAppleMusicArtwork }
                .distinctUntilChanged()
                .collectLatest { enabled ->
                    if (enabled) {
                        currentTrack?.let(::fetchAppleMusicArtwork)
                    } else {
                        artworkFetchJob?.cancel()
                        _appleMusicArtworkUrl = null
                        appleMusicArtworkSongId = null
                    }
                }
        }

        scope.launch {
            snapshotFlow { Settings.shared.enableAnimatedCovers }
                .distinctUntilChanged()
                .collectLatest { enabled ->
                    if (enabled) {
                        currentTrack?.let(::fetchAnimatedCover)
                    } else {
                        animatedCoverFetchJob?.cancel()
                        _animatedCoverUrl = null
                        animatedCoverSongId = null
                        animatedCoverAlbumId = null
                    }
                }
        }

        scope.launch {
            var previousResolution: AnimatedCoverResolution? = null
            snapshotFlow { Settings.shared.animatedCoverResolution }
                .distinctUntilChanged()
                .collectLatest { resolution ->
                    val previous = previousResolution
                    previousResolution = resolution
                    if (previous != null && previous != resolution) {
                        animatedCoverFetchJob?.cancel()
                        _animatedCoverUrl = null
                        animatedCoverSongId = null
                        animatedCoverAlbumId = null
                        animatedArtworkService.clearCache()
                        currentTrack?.let(::fetchAnimatedCover)
                    }
                }
        }

        scope.launch {
            snapshotFlow {
                val song = currentTrack
                val isVideoContext =
                    song != null &&
                        (song.isVideoSong || isVideoActive || UiState.showVideoViewer || UiState.showVideoFullscreen)
                Triple(song?.id, isVideoContext, mvVideoId)
            }.distinctUntilChanged()
                .collectLatest {
                    LyricsState.syncLyricsOffsetForVideoMode()
                }
        }

        // Observe terminal player load errors.
        scope.launch {
            player.loadFailure.collectLatest { failure ->
                if (failure != null) {
                    val resource = player.currentPlaybackResource.value
                    PlaybackErrorReporter.report(
                        failure = failure,
                        context =
                            PlaybackErrorContext(
                                stage = failure.stage,
                                videoId = currentTrack?.id,
                                clientName = resource?.clientName,
                                profileId = resource?.profileId,
                                recovered = false,
                            ),
                    )
                    playerErrorMessage = failure.message
                    showPlayerError = true
                    PlaybackEventLog.error(
                        PlaybackEventKind.PLAYER,
                        "Terminal load failure (${failure.stage}): ${failure.message}. ${PlaybackErrorMessages.describe(failure.cause)}",
                        videoId = currentTrack?.id ?: failure.videoId,
                        clientName = resource?.clientName,
                        profileId = resource?.profileId,
                        details =
                            buildMap {
                                put("stage", failure.stage)
                                failure.sourceName?.let { put("sourceName", it) }
                                failure.code?.let { put("code", it) }
                                failure.sabrFailureKind?.let { put("sabrKind", it.name) }
                                put("playbackPositionMs", failure.playbackPositionMs.toString())
                                resource?.let { putAll(it.toPlaybackLogDetails()) }
                                currentTrack?.let { putAll(it.toPlaybackLogDetails()) }
                            },
                        error = failure.cause,
                    )
                } else {
                    showPlayerError = false
                }
            }
        }

        scope.launch {
            player.streamFailure.collect { failure ->
                val failedVideoId = failure.videoId
                val failedPlaybackInstanceId = failure.playbackInstanceId ?: return@collect
                if (failedPlaybackInstanceId != player.currentPlaybackInstanceId) return@collect
                val track =
                    if (
                        isCrossfading &&
                        crossfadeOriginalSong?.id == failedVideoId &&
                        crossfadeOriginalPlaybackInstanceId == failedPlaybackInstanceId
                    ) {
                        val outgoingTrack = crossfadeOriginalSong ?: return@collect
                        crossfadeJob?.cancel()
                        player.cancelNext()
                        cancelCrossfadeState()
                        outgoingTrack
                    } else if (failedVideoId != null) {
                        player.currentSong.value?.takeIf { it.id == failedVideoId } ?: return@collect
                    } else {
                        currentTrack ?: return@collect
                    }
                val videoId = track.id
                if (!failure.isMediaSourceFailure) {
                    player.finishInterruptedPlayback(failedPlaybackInstanceId, failure.playbackPositionMs)
                    return@collect
                }

                val generation = playbackTransitionGeneration
                val resolver = GlobalYouTubeRepository.streamResolver ?: return@collect
                val hints = track.toContentHints()
                var budget =
                    streamRecoveryBudgets[videoId]
                        ?: PlaybackRecoveryBudget.starting(System.nanoTime() / 1_000_000L)
                var resource = player.currentPlaybackResource.value
                var recoveryError = failure.cause ?: IllegalStateException(failure.message)
                var category =
                    failure.category.takeUnless { it == PlaybackFailureCategory.UNKNOWN }
                        ?: PlaybackFailureClassifier.fromThrowable(recoveryError)
                var attempts = 0

                while (
                    budget.canStart(System.nanoTime() / 1_000_000L) &&
                    isCurrentPlaybackTransition(generation) &&
                    player.currentPlaybackInstanceId == failedPlaybackInstanceId &&
                    currentTrack?.id == videoId
                ) {
                    val decision =
                        PlaybackRecoveryPolicy.decide(
                            category = category,
                            budget = budget,
                            nowMs = System.nanoTime() / 1_000_000L,
                        )
                    budget = decision.budget
                    if (decision.action == PlaybackRecoveryAction.NONE) break
                    attempts++

                    if (
                        resource != null &&
                        (
                            category == PlaybackFailureCategory.CDN_FORBIDDEN ||
                                category == PlaybackFailureCategory.SABR_PROTOCOL ||
                                decision.action == PlaybackRecoveryAction.RETRY_CLIENT
                        )
                    ) {
                        resolver.reportPlaybackFailure(
                            videoId = videoId,
                            clientName = resource.clientName,
                            responseCode = recoveryError.findPlaybackHttpStatusCode(),
                            profileId = resource.profileId,
                            hints = hints,
                            category = category,
                        )
                    }

                    val nextResource =
                        if (
                            decision.action == PlaybackRecoveryAction.RETRY_SAME_URL ||
                            decision.action == PlaybackRecoveryAction.REBUILD_RENDERER
                        ) {
                            resource
                        } else if (budget.requestsRemaining <= 0) {
                            null
                        } else {
                            when (decision.action) {
                                PlaybackRecoveryAction.REFRESH_TOKEN -> {
                                    resolver.invalidateAttestation()
                                }

                                PlaybackRecoveryAction.RELOAD_PLAYER_CONFIG -> {
                                    resolver.refreshPlayerConfigAfterStreamRejection()
                                }

                                PlaybackRecoveryAction.INVALIDATE_NETWORK -> {
                                    resolver.invalidateNetworkScope(PlaybackNetworkStateStore.current)
                                }

                                else -> {}
                            }
                            budget = budget.consumeRequest()
                            val retryHints =
                                hints.copy(
                                    playbackClientOverrideId =
                                        resource
                                            ?.profileId
                                            ?.let(PlaybackClientCatalog::manifestIdFromProfileId)
                                            ?.takeIf { decision.action == PlaybackRecoveryAction.REFRESH_TOKEN },
                                )
                            try {
                                withContext(Dispatchers.IO) {
                                    resolver.refresh(videoId, retryHints, playbackAudioQuality(), sourceSong = track)
                                }
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (error: Exception) {
                                recoveryError = error
                                category = PlaybackFailureClassifier.fromThrowable(error)
                                null
                            }
                        }
                    streamRecoveryBudgets[videoId] = budget
                    if (nextResource == null) continue

                    var prepareFailure: Throwable? = null
                    val recovered =
                        withContext(Dispatchers.IO) {
                            player.playRecovered(
                                song = track,
                                resource = nextResource,
                                positionMs = failure.playbackPositionMs,
                                resumePlayback = failure.resumePlayback,
                                shouldCommit = {
                                    isCurrentPlaybackTransition(generation) &&
                                        player.currentPlaybackInstanceId == failedPlaybackInstanceId &&
                                        currentTrack?.id == videoId
                                },
                                onPrepareFailure = { prepareFailure = it },
                                recoveryPlaybackInstanceId = failedPlaybackInstanceId,
                            )
                        }
                    PlaybackErrorReporter.report(
                        failure = failure,
                        context =
                            PlaybackErrorContext(
                                stage = "stream_recovery",
                                videoId = videoId,
                                clientName = resource?.clientName,
                                profileId = resource?.profileId,
                                recovered = recovered,
                                retryCount = attempts,
                            ),
                    )
                    if (recovered) {
                        streamRecoveryBudgets.remove(videoId)
                        showPlayerError = false
                        return@collect
                    }
                    resource = nextResource
                    recoveryError = prepareFailure ?: IllegalStateException("Refreshed stream could not be prepared")
                    category = PlaybackFailureClassifier.fromThrowable(recoveryError)
                }

                if (
                    isCurrentPlaybackTransition(generation) &&
                    player.currentPlaybackInstanceId == failedPlaybackInstanceId &&
                    currentTrack?.id == videoId
                ) {
                    PlaybackErrorReporter.report(
                        failure = failure,
                        context =
                            PlaybackErrorContext(
                                stage = "stream_retry_exhausted",
                                videoId = videoId,
                                clientName = resource?.clientName,
                                profileId = resource?.profileId,
                                recovered = false,
                                retryCount = attempts,
                            ),
                    )
                    streamRecoveryBudgets.remove(videoId)
                    showPlayerError = true
                    playerErrorMessage = failure.message
                    player.finishInterruptedPlayback(failedPlaybackInstanceId, failure.playbackPositionMs)
                }
            }
        }

        ListenTogetherState.initialize()
        scope.launch {
            player.isPlaying.collect {
                if (!deviceConnect.isActive) desiredPlayback.value = player.wantsPlayback
            }
        }

        // Sync UI state with local or remote playback.
        scope.launch {
            var wasConnected = false
            var handledEndGeneration: Long? = null
            castManager.state.collect { castState ->
                val connectionLost = wasConnected && !castState.isConnected && castState.error != null
                wasConnected = castState.isConnected
                if (!castState.isConnected) handledEndGeneration = null
                if (castState.isConnected) {
                    isPlaying = castState.isPlaying
                    playbackPosition.value = castState.positionMs
                    playbackDuration.value = castState.durationMs
                    progress =
                        if (castState.durationMs > 0L) {
                            castState.positionMs.toFloat() / castState.durationMs.toFloat()
                        } else {
                            0f
                        }
                    volume = castState.volume
                    volumeState.value = castState.volume
                } else if (connectionLost) {
                    resumeLocalAfterCast(castState.positionMs, castState.isPlaying)
                }
                if (shouldHandleCastPlaybackEnd(castState, handledEndGeneration)) {
                    handledEndGeneration = castState.mediaGeneration
                    advanceCastQueue()
                }
            }
        }
        scope.launch {
            combine(player.currentPosition, player.bufferedPosition, player.duration) { position, buffered, duration ->
                Triple(position, buffered, duration)
            }.collectLatest { (position, buffered, duration) ->
                if (!castManager.state.value.isConnected) {
                    playbackPosition.value = position
                    val inVideoMode = isVideoActive || UiState.showVideoViewer || UiState.showVideoFullscreen
                    val activeBuf =
                        if (inVideoMode) {
                            val videoBuf = videoPlayer.getBufferedPositionMs(duration)
                            if (buffered > 0L && videoBuf > 0L) {
                                minOf(buffered, videoBuf)
                            } else {
                                maxOf(buffered, videoBuf)
                            }
                        } else {
                            0L
                        }
                    playbackBufferedPosition.value = activeBuf
                    playbackDuration.value = duration
                }
            }
        }
        scope.launch {
            player.isPlaying.collectLatest {
                if (castManager.state.value.isConnected) return@collectLatest
                isPlaying = it
                if (it) {
                    isCurrentlyPlaying = true
                    playbackStartTimeMs = System.currentTimeMillis()
                    if (isVideoActive) videoPlayer.resume()
                } else {
                    if (isCurrentlyPlaying) {
                        val elapsed = System.currentTimeMillis() - playbackStartTimeMs
                        accumulatedPlayTimeMs += elapsed.coerceAtLeast(0L)
                        isCurrentlyPlaying = false
                    }
                    if (isVideoActive && !audioPausedForVideo) videoPlayer.pause()
                }
                DiscordRpcState.updateDiscordRpc()
                persistPlaybackState()
            }
        }

        scope.launch {
            player.currentSong.collectLatest { song ->
                val previousSongId = currentPlaybackSongId
                val previousSong = currentPlaybackSong ?: currentTrack
                val previousTrack = currentTrack
                // Calculate play time for previous song before resetting
                val previousSongPlayTime =
                    if (previousSongId != null) {
                        var totalPlayTime = accumulatedPlayTimeMs
                        if (isCurrentlyPlaying) {
                            val elapsed = System.currentTimeMillis() - playbackStartTimeMs
                            totalPlayTime += elapsed.coerceAtLeast(0L)
                        }
                        totalPlayTime
                    } else {
                        null
                    }

                updateCurrentTrack(song, startArtworkFetch = true)
                DiscordRpcState.updateDiscordRpc()
                if (previousSongId != song?.id) markVideoUnavailable()
                song?.let {
                    player.currentPlaybackResource.value?.takeIf(PlaybackResource::hasVideo)?.let { resource ->
                        videoPlaybackResource = resource
                        retainOriginalAudioForCounterpart(it, resource)
                    }
                    isVideoAvailable = it.isVideoSong || videoPlaybackResource != null
                    if (isVideoAvailable && (UiState.showVideoViewer || UiState.showVideoFullscreen)) startVideo()

                    if (it.isVideoSong) {
                        LyricsState.retimeCurrentLyricsIfPossible()
                        scope.launch {
                            val resolved = musicVideoResolver.resolveMusicTrack(it)
                            if (resolved is MusicTrackResult.Found && currentTrack?.id == it.id) {
                                val s = resolved.song
                                updateCurrentTrack(
                                    currentTrack?.copy(
                                        thumbnail = s.thumbnail ?: it.thumbnail,
                                        album = s.album ?: it.album,
                                    ),
                                    startArtworkFetch = true,
                                )
                                DiscordRpcState.updateDiscordRpc()
                            }
                        }
                    }

                    PlaybackErrorReporter.setActivePlayback(
                        song = it,
                        resource = player.currentPlaybackResource.value?.takeIf { resource -> resource.videoId == it.id },
                    )
                } ?: run {
                    isVideoAvailable = false
                    if (UiState.showVideoViewer || UiState.showVideoFullscreen) closeVideoViewer()
                    PlaybackErrorReporter.clearActivePlayback()
                }
                song?.let { streamRecoveryBudgets.remove(it.id) }
                if (song?.id != lastBlockedAutoSkipSongId) {
                    lastBlockedAutoSkipSongId = null
                }
                if (song != null && isSongBlocked(song)) {
                    autoSkipBlockedSong(song.id)
                    return@collectLatest
                }
                if (song != null) {
                    maybePrefetchRecommendationsForCurrentQueue(song)
                    // Sync previous song to YouTube if it was played long enough
                    if (previousSongId != null && previousSongId != song.id && previousSongPlayTime != null) {
                        recordPreviousSong(previousSong, previousSongPlayTime)
                    }
                    // Reset cached icon then try to resolve it only when Discord can display it.
                    DiscordRpcState.cachedArtistIcon = null
                    val firstArtist = song.artists.firstOrNull()
                    if (DiscordRpcState.discordRpcEnabled && DiscordRpcState.discordRpcShowArtistIcon && firstArtist != null) {
                        val existingThumb = firstArtist.thumbnail

                        // Icon Resolution Priority: Source Preference -> Explicit Selection -> Default Thumbnail
                        scope.launch {
                            val artistId = firstArtist.id
                            val cacheKey = artistId ?: firstArtist.name
                            val cachedIcon = DiscordRpcState.artistIconCache[cacheKey]

                            val icon =
                                cachedIcon ?: when (ArtistState.artistIconSource) {
                                    ArtistSource.YOUTUBE -> {
                                        existingThumb
                                            ?: (
                                                if (!artistId.isNullOrEmpty()) {
                                                    GlobalYouTubeRepository.instance.fetchArtistThumbnail(
                                                        artistId,
                                                    )
                                                } else {
                                                    null
                                                }
                                            )
                                    }

                                    ArtistSource.LASTFM -> {
                                        ArtistState.fetchLastFmIcon(firstArtist.name)
                                    }

                                    // Fallback to Last.fm only, not YouTube
                                    ArtistSource.CUSTOM -> {
                                        ArtistState.getCustomArtistBanner(artistId ?: firstArtist.name)
                                            ?: ArtistState.fetchLastFmIcon(firstArtist.name)
                                    }

                                    // Fallback to Last.fm if no custom banner set

                                    else -> {
                                        null
                                    }
                                }

                            val artistIconUrl =
                                (icon ?: existingThumb)?.let { url ->
                                    // Remove YouTube's image parameters (=w...) for Discord compatibility
                                    val idx = url.indexOf("=w")
                                    if (idx != -1) url.substring(0, idx) else url
                                }
                            DiscordRpcState.cachedArtistIcon = artistIconUrl
                            artistIconUrl?.let { DiscordRpcState.artistIconCache[cacheKey] = it }
                            DiscordRpcState.updateDiscordRpc()
                        }
                    }
                    if (previousSongId != song.id || previousTrack?.id != song.id || LyricsState.currentLyricsSongId != song.id) {
                        if (LyricsState.currentLyricsSongId != song.id) {
                            LyricsState.clearLyrics()
                        }
                        val shouldFetchLyrics =
                            UiState.showLyricsDrawer ||
                                (UiState.showVideoFullscreen && UiState.showVideoFullscreenLyrics) ||
                                isSubtitleActive
                        if (shouldFetchLyrics && LyricsState.currentLyricsSongId != song.id) {
                            LyricsState.fetchLyrics(song)
                        }
                    }
                    if (song.musicVideoType == "MUSIC_VIDEO_TYPE_PODCAST_EPISODE") {
                        scope.launch {
                            val position = PodcastLibrary.episodePosition(database, song.id)
                            if (position != null && currentTrack?.id == song.id && player.currentPosition.value < 1_000L) {
                                player.seekTo(position)
                            }
                        }
                    }
                    // If the song has no album (common for homepage/artist page carousels),
                    // fetch it in the background via /next and patch currentTrack.
                    if (song.album == null) {
                        scope.launch {
                            val album = GlobalYouTubeRepository.instance.getSongAlbum(song.id)
                            if (album != null && currentTrack?.id == song.id) {
                                updateCurrentTrack(currentTrack?.copy(album = album), startArtworkFetch = true)
                                DiscordRpcState.updateDiscordRpc()
                            }
                        }
                    }
                    refreshHistory()
                    resetPlaybackTimeTracking(song)
                } else {
                    // Sync previous song when playback stops
                    if (previousSongId != null && previousSongPlayTime != null) {
                        recordPreviousSong(previousSong, previousSongPlayTime)
                    }
                    currentPlaybackSong = null
                    currentPlaybackSongId = null
                    playbackStartTimeMs = 0L
                    accumulatedPlayTimeMs = 0L
                    isCurrentlyPlaying = false
                    LyricsState.currentLyrics = null
                    LyricsState.currentLyricsEntries = emptyList()
                    LyricsState.currentLyricsProvider = null
                    DiscordRpcState.cachedArtistIcon = null
                }
                DiscordRpcState.updateDiscordRpc()
                persistPlaybackState()
            }
        }
        scope.launch {
            var lastSavedEpisodeSecond = -1L
            player.currentPosition
                .map { it / 1000L }
                .distinctUntilChanged()
                .collectLatest { second ->
                    DiscordRpcState.updateDiscordRpc()
                    val episode = currentTrack
                    if (episode?.musicVideoType == "MUSIC_VIDEO_TYPE_PODCAST_EPISODE" && second / 5L != lastSavedEpisodeSecond / 5L) {
                        lastSavedEpisodeSecond = second
                        val duration = player.duration.value
                        val position =
                            player.currentPosition.value.takeUnless {
                                duration > 0L && (duration - it < 30_000L || it >= duration * 95L / 100L)
                            }
                        PodcastLibrary.updatePlaybackPosition(database, episode, position)
                    }
                }
        }
        scope.launch {
            combine(player.isPlaying, player.currentSong) { playing, song ->
                playing to song
            }.collectLatest { (playing, song) ->
                if (externalReportingEnabled) scrobbleManager.onPlayerStateChanged(playing, song)
                if (playing && song != null) {
                    player.currentPlaybackResource.value
                        ?.takeIf { it.videoId == song.id }
                        ?.let { scheduleAutomaticCache(song, it) }
                } else {
                    automaticCacheJob?.cancel()
                }
            }
        }
        scope.launch {
            combine(player.currentPosition, player.duration) { pos, dur ->
                if (dur > 0) pos.toFloat() / dur.toFloat() else 0f
            }.collectLatest {
                if (!castManager.state.value.isConnected) progress = it
            }
        }
        scope.launch {
            combine(player.bufferedPosition, player.duration) { buf, dur ->
                val inVideoMode = isVideoActive || UiState.showVideoViewer || UiState.showVideoFullscreen
                if (dur > 0 && inVideoMode) {
                    val videoBuf = videoPlayer.getBufferedPositionMs(dur)
                    val activeBuf =
                        if (buf > 0L && videoBuf > 0L) {
                            minOf(buf, videoBuf)
                        } else {
                            maxOf(buf, videoBuf)
                        }
                    (activeBuf.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                } else {
                    0f
                }
            }.collectLatest {
                if (!castManager.state.value.isConnected) bufferedProgress = it
            }
        }
        scope.launch {
            while (isActive) {
                val inVideoMode = isVideoActive || UiState.showVideoViewer || UiState.showVideoFullscreen
                if (inVideoMode) {
                    val dur = playbackDuration.value
                    if (dur > 0L) {
                        val videoBuf = videoPlayer.getBufferedPositionMs(dur)
                        val audioBuf = player.bufferedPosition.value
                        val combinedBuf =
                            if (audioBuf > 0L && videoBuf > 0L) {
                                minOf(audioBuf, videoBuf)
                            } else {
                                maxOf(audioBuf, videoBuf)
                            }
                        if (playbackBufferedPosition.value != combinedBuf) {
                            playbackBufferedPosition.value = combinedBuf
                        }
                        bufferedProgress = (combinedBuf.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    }
                } else {
                    if (playbackBufferedPosition.value != 0L) {
                        playbackBufferedPosition.value = 0L
                    }
                    if (bufferedProgress != 0f) {
                        bufferedProgress = 0f
                    }
                }
                delay(100)
            }
        }

        // Auto-play next song (stale EOF from old player after crossfade is discarded)
        scope.launch {
            player.onEOFPlaybackInstance.collect { completedPlaybackInstanceId ->
                val isOutgoingCrossfadeCompletion =
                    isCrossfading && completedPlaybackInstanceId == crossfadeOriginalPlaybackInstanceId
                if (!isOutgoingCrossfadeCompletion && completedPlaybackInstanceId != player.currentPlaybackInstanceId) {
                    return@collect
                }
                if (deviceConnect.isActive) {
                    if (sleepTimerStopAfterCurrentSong) {
                        setPlaybackPlaying(false)
                        clearSleepTimer()
                    } else {
                        deviceConnect.playbackEnded()
                    }
                    return@collect
                }
                if (isCrossfading) {
                    pendingEOFDuringCrossfade = true
                    return@collect
                }
                if (consumeStaleEof) {
                    consumeStaleEof = false
                    return@collect
                }

                val gaplessToken = gaplessPreloadToken
                val gaplessSong = gaplessPreloadSong
                val gaplessResource = gaplessPreloadResource
                if (
                    gaplessToken != null &&
                    gaplessSong != null &&
                    gaplessResource != null &&
                    gaplessPreloadExpectedInstanceId == completedPlaybackInstanceId
                ) {
                    gaplessPreloadToken = null
                    gaplessPreloadSong = null
                    gaplessPreloadResource = null
                    gaplessPreloadJob = null
                    player.setNextVolume((volume * 100).toInt())
                    if (player.swapToNext(gaplessToken, gaplessResource)) {
                        updateCurrentTrack(gaplessSong, startArtworkFetch = true)
                        player.setCurrentSong(gaplessSong, gaplessResource)
                        queue.getNext()
                        return@collect
                    }
                    player.cancelNext()
                }

                currentTrack?.takeIf { it.musicVideoType == "MUSIC_VIDEO_TYPE_PODCAST_EPISODE" }?.let {
                    PodcastLibrary.updatePlaybackPosition(database, it, null)
                }
                skipNext(fromEOF = true)
            }
        }

        // Crossfade: detect when track is near end and start overlapping fade
        scope.launch {
            combine(player.currentPosition, player.duration) { pos, dur -> pos to dur }
                .collectLatest { (pos, dur) ->
                    if (dur <= 0L || isCrossfading || deviceConnect.isActive) return@collectLatest
                    val remaining = dur - pos
                    val threshold =
                        if (crossfadeEnabled) {
                            (crossfadeDuration * 1000f).toLong()
                        } else {
                            GAPLESS_PRELOAD_WINDOW_MS
                        }
                    if (remaining in 1L..threshold && pos > 500L && repeatMode != RepeatMode.ONE) {
                        val next = queue.peekNext()
                        if (next != null) {
                            val isGapless =
                                Settings.shared.crossfadeGapless &&
                                    currentTrack?.album != null &&
                                    next.album != null &&
                                    currentTrack?.album == next.album
                            if (!isGapless && crossfadeEnabled) {
                                startCrossfade(next)
                            } else {
                                startGaplessPreload(next)
                            }
                        }
                    }
                }
        }

        // Periodic Discord RPC update for when nothing is playing (keep Paused state alive)
        scope.launch {
            while (true) {
                delay(30000.milliseconds)
                if (!isPlaying || currentTrack == null) DiscordRpcState.updateDiscordRpc()
            }
        }
        scope.launch {
            while (true) {
                delay(PERSISTENCE_INTERVAL_MS)
                persistPlaybackState()
            }
        }
        scope.launch {
            restorePersistedPlayback()
            deviceConnectDesiredPlaying = player.wantsPlayback
            desiredPlayback.value = deviceConnectDesiredPlaying
            deviceConnectReady = player.currentPlaybackInstanceId != 0L
            deviceConnect.attach(deviceConnectPlayback)
            deviceConnect.state.collectLatest {
                deviceConnectCanControl = deviceConnect.canControl
                if (deviceConnect.isActive) {
                    cancelCrossfadeForManualAction()
                    gaplessPreloadJob?.cancel()
                    gaplessPreloadToken = null
                    if (deviceConnect.isFollowing) resetRecommendationTracking()
                } else {
                    deviceConnectSessionId = null
                    deviceConnectTrackRevision = -1L
                }
            }
        }
    }

// Hope this doesn't break :(
    private fun resetRecommendationTracking() {
        recommendationPool = emptyList()
        recommendationCursor = 0
        recommendationPrefetchJob?.cancel()
        recommendationPrefetchJob = null
    }

    private fun rebuildQueuedSongIds(songs: List<SongItem> = queue.items.value) {
        queuedSongIds.clear()
        queuedSongIds.addAll(
            songs
                .asSequence()
                .map { it.id }
                .filter { it.isNotBlank() }
                .toList(),
        )
    }

    private fun persistPlaybackState(force: Boolean = false) {
        if (restoringPersistedPlayback && !force) return
        playbackStatePersistence.persist(queue.snapshot(), player.currentPosition.value, repeatMode, force)
    }

    private suspend fun restorePersistedPlayback() {
        val state = playbackStatePersistence.restore() ?: return

        val generation = playbackTransitionGeneration
        restoringPersistedPlayback = true
        val restoreQueue = state.queue
        queue.restore(restoreQueue)
        shuffleEnabled = restoreQueue.isShuffled
        localRepeatMode = state.repeatMode
        rebuildQueuedSongIds()
        updateCurrentTrack(queue.currentItem(), startArtworkFetch = true)

        withContext(Dispatchers.Main) {
            try {
                val track = queue.currentItem() ?: return@withContext
                val resource = withContext(Dispatchers.IO) { fetchPlaybackResource(track) }
                if (resource == null || !isCurrentPlaybackTransition(generation) || !restoringPersistedPlayback) return@withContext
                val prepared = withContext(Dispatchers.IO) { player.playPaused(track, resource) }
                if (prepared) {
                    player.seekTo(state.positionMs.coerceAtLeast(0L))
                }
            } finally {
                if (isCurrentPlaybackTransition(generation)) restoringPersistedPlayback = false
            }
        }
    }

    private fun queueChanged() {
        invalidatePersistedRestore()
        rebuildQueuedSongIds()
        persistPlaybackState()
    }

    private fun invalidatePersistedRestore() {
        restoringPersistedPlayback = false
    }

    private fun isSongQueued(songId: String): Boolean {
        if (songId.isBlank()) return false
        return queuedSongIds.contains(songId) || queue.items.value.any { it.id == songId }
    }

    private fun remainingQueuedSongs(): Int {
        val currentIndex = queue.currentIndex.value
        if (currentIndex !in queue.items.value.indices) return 0
        return (queue.items.value.size - currentIndex - 1).coerceAtLeast(0)
    }

    private fun maybePrefetchRecommendationsForCurrentQueue(song: SongItem) {
        if (repeatMode != RepeatMode.OFF || isListenTogetherGuest() || deviceConnect.isFollowing || queueFinite) return
        if (queue.currentItem()?.id != song.id) return
        if (remainingQueuedSongs() > 1) return
        tryLoadAndQueueRecommendationsAsync()
    }

    internal fun replaceQueue(
        songs: List<SongItem>,
        startIndex: Int = 0,
        resetRecommendations: Boolean = true,
    ) {
        val startSong = songs.getOrNull(startIndex)
        val filteredSongs = BlockedContent.filterSongs(songs)
        if (filteredSongs.isEmpty()) return
        val adjustedStartIndex =
            if (startSong != null && !isSongBlocked(startSong)) {
                songs.take(startIndex).count { !isSongBlocked(it) }
            } else {
                startIndex.coerceIn(0, filteredSongs.lastIndex)
            }

        if (resetRecommendations) {
            resetRecommendationTracking()
        }
        val retainShuffle = Settings.shared.persistentShuffleAcrossQueues && shuffleEnabled
        queueTitle = null
        queueFinite = false
        queue.setQueue(filteredSongs, adjustedStartIndex)
        shuffleEnabled = retainShuffle
        if (retainShuffle) queue.toggleShuffle()
        queueChanged()
    }

    private suspend fun applyDeviceConnectSnapshot(
        snapshot: DcPlaybackSnapshot,
        positionMs: Long,
        shouldCommit: () -> Boolean,
    ) = withContext(Dispatchers.Main) {
        if (!shouldCommit()) return@withContext
        val state = snapshot.playback
        val reuseInitialTrack =
            deviceConnectSessionId == null && !deviceConnect.isFollowing &&
                deviceConnectCanReusePlayback(
                    queue.snapshot(),
                    state.queue,
                    player.currentSong.value?.id,
                    player.playbackReady,
                    player.currentPlaybackResource.value?.let { it.musicVideoId ?: it.videoId } ?: player.currentSong.value?.id,
                )
        val trackChanged =
            !reuseInitialTrack &&
                (deviceConnectSessionId != snapshot.sessionId || deviceConnectTrackRevision != snapshot.trackRevision)
        if (reuseInitialTrack) deviceConnectReady = true
        deviceConnectSessionId = snapshot.sessionId
        deviceConnectTrackRevision = snapshot.trackRevision
        deviceConnectDesiredPlaying = state.playing
        deviceConnectBaseSpeed = state.speed
        queueTitle = state.title
        queueFinite = state.finite
        localRepeatMode = RepeatMode.valueOf(state.repeatMode.name)
        queue.restore(state.queue)
        shuffleEnabled = state.queue.isShuffled
        queueChanged()
        val track = queue.currentItem()
        if (track == null) {
            beginPlaybackTransition(allowAutomaticCache = false)
            player.stop()
            updateCurrentTrack(null)
            deviceConnectReady = false
            return@withContext
        }
        val loadedResourceId = player.currentPlaybackResource.value?.let { it.musicVideoId ?: it.videoId }
        val needsTrackLoad =
            trackChanged || player.currentSong.value?.id != track.id ||
                (loadedResourceId != null && loadedResourceId != track.id) || !deviceConnectReady
        if (isSongBlocked(track) || (needsTrackLoad && !canResolveDeviceConnectTrack(track))) {
            beginPlaybackTransition(allowAutomaticCache = false)
            player.stop()
            updateCurrentTrack(track)
            deviceConnectReady = false
            playerErrorMessage = getString(Res.string.playback_error_track_unavailable)
            showPlayerError = true
            return@withContext
        }
        if (needsTrackLoad) {
            deviceConnectReady = false
            val loaded = playTrackInternalSuspend(track, emptyList(), startPaused = true, shouldCommit = shouldCommit)
            if (!shouldCommit()) return@withContext
            deviceConnectReady = loaded
            if (!loaded) return@withContext
            seekToPositionInternal(positionMs)
        }
        if (!shouldCommit()) return@withContext
        applyPlaybackSpeed(state.speed)
        setPlayingFromSync(state.playing)
        scrobbleManager.setReportingEnabled(
            externalReportingEnabled,
            track,
            player.isPlaying.value,
            state.scrobbleSession,
        )
        if (!deviceConnect.isFollowing) maybePrefetchRecommendationsForCurrentQueue(track)
    }

    internal fun setPlayingFromSync(playing: Boolean) {
        deviceConnectDesiredPlaying = playing
        desiredPlayback.value = playing
        videoSeekTimeoutJob?.cancel()
        audioPausedForVideo = false
        player.setPlaying(playing)
        if (playing) {
            if (isVideoActive) videoPlayer.resume()
        } else {
            if (isVideoActive) videoPlayer.pause()
        }
    }

    internal fun setQueueTitleFromSync(title: String?) {
        queueTitle = title
    }

    private suspend fun loadLikedSongs(): List<SongItem> {
        val jsonString = Settings.shared.likedSongsJson
        return try {
            Json.decodeFromString<List<SongItem>>(jsonString)
        } catch (_: Exception) {
            val oldIds: List<String> =
                Settings.shared.likedSongIds
                    .split(",")
                    .filter { it.isNotBlank() }
            val fallbackTitle = getString(Res.string.liked_song_title)
            oldIds.map { id: String ->
                SongItem(
                    id = id,
                    title = fallbackTitle,
                    artists = listOf(),
                    thumbnail = "https://img.youtube.com/vi/$id/maxresdefault.jpg",
                    duration = null,
                    album = null,
                )
            }
        }
    }

    fun saveLikedSongs() {
        try {
            val jsonString = Json.encodeToString(likedSongs)
            Settings.shared.likedSongsJson = jsonString
        } catch (_: Exception) {
            val ids = likedSongs.joinToString(",") { it.id }
            Settings.shared.likedSongIds = ids
        }
    }

    fun isLiked(songId: String): Boolean = likedSongs.any { it.id == songId }

    fun isDisliked(songId: String): Boolean = SongLikeState.isDisliked(songId)

    fun toggleDislike(song: SongItem) {
        val disliked = SongLikeState.toggleDislike(song)
        if (disliked) {
            likedSongs = likedSongs.filterNot { it.id == song.id }
            saveLikedSongs()
            relatedSongs = relatedSongs.filterNot { it.id == song.id }
            if (deviceConnect.isActive) {
                removeQueueItems(
                    queue.items.value.indices
                        .filter { queue.items.value[it].id == song.id && it != queue.currentIndex.value }
                        .toSet(),
                )
            } else {
                queue.removeSongs(setOf(song.id), keepCurrent = true)
                queueChanged()
            }
            if (currentTrack?.id == song.id) {
                autoSkipBlockedSong(song.id)
            }
        }
    }

    // Sleep timer
    var sleepTimerEnabled by mutableStateOf(false)
    var sleepTimerTimeLeftMs by mutableStateOf(0L)
    var sleepTimerStopAfterCurrentSong by mutableStateOf(false)
    internal var sleepTimerJob: Job? = null
    internal var preSleepVolume: Float = 1f

    // Related songs for expanded player
    var relatedSongs by mutableStateOf<List<SongItem>>(emptyList())
    var isRelatedLoading by mutableStateOf(false)
    internal var lastRelatedFetchId: String? = null

    // Play history
    var historyEntries by mutableStateOf<List<HistoryEntry>>(emptyList())
    var topSongs by mutableStateOf<List<HistoryStat>>(emptyList())

    // Playback time tracking for YouTube sync
    internal var currentPlaybackSongId: String? = null
    internal var currentPlaybackSong: SongItem? = null
    internal var playbackStartTimeMs: Long = 0L
    internal var accumulatedPlayTimeMs: Long = 0L
    internal var isCurrentlyPlaying: Boolean = false

    // Miniplayer
    var showMiniplayer by Settings.shared::showMiniplayer
    var miniplayerFocusMode by Settings.shared::miniplayerFocusMode

    fun toggleShuffle() {
        if (deviceConnect.intercept(DcPlaybackCommand(DcPlaybackAction.SHUFFLE, enabled = !shuffleEnabled))) return
        if (isListenTogetherGuest()) return
        invalidatePersistedRestore()
        shuffleEnabled = !shuffleEnabled
        queue.toggleShuffle()
        persistPlaybackState()
    }

    fun cycleRepeatMode() {
        if (isListenTogetherGuest()) return
        invalidatePersistedRestore()
        repeatMode =
            when (repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
        persistPlaybackState()
    }

    fun setVolumeLevel(level: Float) {
        val volumeLevel = level.coerceIn(0f, 1f)
        volume = volumeLevel
        volumeState.value = volumeLevel
        if (castManager.state.value.isConnected) {
            scope.launch { castManager.setVolume(volumeLevel) }
        } else {
            updateVideoAudioRouting(volumeLevel)
        }
    }

    fun startCastDiscovery() = castManager.startDiscovery()

    fun stopCastDiscovery() = castManager.stopDiscovery()

    fun castTo(device: CastDevice) {
        if (isListenTogetherGuest() || deviceConnect.isActive) return
        val song = currentTrack
        if (song == null) {
            castManager.showError(CastError.NO_MEDIA)
            return
        }
        scope.launch {
            val resource =
                player.currentPlaybackResource.value?.takeIf { !it.isSabr && it.contentLengthBytes != null && it.mimeType != null }
                    ?: fetchPlaybackResource(
                        videoId = song.id,
                        hints = song.toContentHints().copy(wantVideo = false),
                        song = song,
                        forceDirect = true,
                    )
            if (resource == null) {
                castManager.showError(CastError.UNSUPPORTED_STREAM)
                return@launch
            }
            val position = playbackPosition.value
            val playing = isPlaying
            if (playing) player.pause()
            val connected =
                castManager.cast(
                    device = device,
                    media = CastMedia(song.title, currentArtworkUrl, resource, playbackDuration.value),
                    positionMs = position,
                    autoplay = playing,
                    volume = volume,
                )
            if (connected) {
                stopVideo()
            } else if (playing) {
                player.resume()
            }
        }
    }

    fun disconnectCast() {
        val remoteState = castManager.state.value
        scope.launch {
            castManager.disconnect()
            resumeLocalAfterCast(remoteState.positionMs, remoteState.isPlaying)
        }
    }

    private suspend fun resumeLocalAfterCast(
        positionMs: Long,
        resumePlayback: Boolean,
    ) {
        val song = currentTrack ?: return
        val resource = withContext(Dispatchers.IO) { fetchPlaybackResource(song, showError = true) } ?: return
        withContext(Dispatchers.IO) {
            player.playRecovered(
                song = song,
                resource = resource,
                positionMs = positionMs,
                resumePlayback = resumePlayback,
                shouldCommit = { !castManager.state.value.isConnected && currentTrack?.id == song.id },
            )
        }
    }

    private suspend fun advanceCastQueue() {
        val remoteState = castManager.state.value.takeIf { it.isConnected } ?: return
        var decision =
            decidePlaybackQueueTransition(
                repeatMode = repeatMode,
                fromEof = true,
                currentTrack = currentTrack,
                queueItems = queue.items.value,
                currentIndex = queue.currentIndex.value,
            )
        if (decision.action == PlaybackQueueAction.AUTOPLAY) {
            val queueSize = queue.items.value.size
            loadRecommendations(candidateLimit = 4, playImmediately = false)
            if (queue.items.value.size == queueSize) return
            decision =
                decidePlaybackQueueTransition(
                    repeatMode = repeatMode,
                    fromEof = true,
                    currentTrack = currentTrack,
                    queueItems = queue.items.value,
                    currentIndex = queue.currentIndex.value,
                )
        }
        val song = decision.song ?: return
        if (!decision.action.replacesCastMedia()) return
        val resource =
            withContext(Dispatchers.IO) {
                fetchPlaybackResource(
                    videoId = song.id,
                    hints = song.toContentHints().copy(wantVideo = false),
                    song = song,
                    forceDirect = true,
                )
            }
        if (resource == null) {
            castManager.showError(CastError.UNSUPPORTED_STREAM)
            return
        }
        val activeState = castManager.state.value
        if (
            !activeState.isConnected ||
            !activeState.hasEnded ||
            activeState.mediaGeneration != remoteState.mediaGeneration ||
            !castManager.replaceMedia(
                media = CastMedia(song.title, song.previewThumbnailUrl, resource, song.duration?.times(1_000L) ?: 0L),
                positionMs = 0L,
                autoplay = activeState.isPlaying || activeState.hasEnded,
                volume = activeState.volume,
            )
        ) {
            return
        }
        when (decision.action) {
            PlaybackQueueAction.PLAY_NEXT -> queue.getNext()
            PlaybackQueueAction.RESTART_QUEUE -> replaceQueue(queue.items.value, 0, resetRecommendations = false)
            else -> Unit
        }
        player.beginPendingPlayback(song)
        updateCurrentTrack(song, startArtworkFetch = true)
        queueChanged()
    }

    internal fun replaceUpcomingQueueFromListenTogether(songs: List<SongItem>) {
        if (player.currentSong.value == null) {
            queue.setQueue(songs, startIndex = -1)
        } else {
            queue.replaceUpcomingQueue(songs)
        }
        queueChanged()
    }

    internal fun addToQueueFromListenTogether(song: SongItem) {
        queue.addToQueue(song, Settings.shared.preventDuplicateTracksInQueue)
        queueChanged()
    }

    fun setPlaybackSpeed(speed: Float) {
        if (!speed.isFinite()) return
        val normalizedSpeed = speed.coerceIn(0.5f, 2f)
        if (deviceConnect.intercept(DcPlaybackCommand(DcPlaybackAction.SPEED, speed = normalizedSpeed))) return
        if (ListenTogetherState.listenTogetherManager.isInRoom.value) return
        Settings.shared.playbackSpeed = normalizedSpeed
        applyPlaybackSpeed(normalizedSpeed)
    }

    internal fun applyPlaybackSpeed(speed: Float) {
        val normalizedSpeed = speed.coerceIn(0.5f, 2f)
        player.setPlaybackSpeed(normalizedSpeed)
        videoPlayer.setPlaybackSpeed(normalizedSpeed)
    }

    fun setVideoTargetSize(
        width: Int,
        height: Int,
    ) {
        videoPlayer.setTargetSize(width, height)
    }

    fun setVideoCropTargetSize(
        width: Int,
        height: Int,
    ) {
        videoPlayer.setTargetSize(width, height, fillViewport = true)
    }

    private fun startCrossfade(next: SongItem) {
        crossfadeJob?.cancel()
        crossfadeOriginalSong = player.currentSong.value
        crossfadeOriginalResource = player.currentPlaybackResource.value
        crossfadeOriginalPlaybackInstanceId = player.currentPlaybackInstanceId
        isCrossfading = true
        player.isCrossfading = true
        crossfadeJob =
            scope.launch {
                stopVideo()

                val resource =
                    withContext(Dispatchers.IO) { fetchPlaybackResource(next) } ?: run {
                        cancelCrossfadeState()
                        consumePendingEOF()
                        return@launch
                    }

                val preloadToken =
                    withContext(Dispatchers.IO) {
                        player.prepareNextTrack(
                            resource,
                            expectedCurrentPlaybackInstanceId = crossfadeOriginalPlaybackInstanceId,
                            expectedCurrentVideoId = crossfadeOriginalResource?.videoId,
                        )
                    }
                if (preloadToken == null) {
                    player.cancelNext()
                    cancelCrossfadeState()
                    consumePendingEOF()
                    return@launch
                }

                var waited = 0L
                while (waited < 2000L && player.nextPlayerPosition <= 0L) {
                    delay(50.milliseconds)
                    if (!isCrossfading) return@launch
                    if (player.nextPlayerFailed) {
                        player.cancelNext()
                        cancelCrossfadeState()
                        consumePendingEOF()
                        return@launch
                    }
                    waited += 50
                }

                val startPositionMs = player.currentPosition.value
                val endPositionMs = player.duration.value
                var progress = 0f
                while (progress < 1f) {
                    if (!isCrossfading) return@launch
                    if (player.nextPlayerFailed) {
                        player.cancelNext()
                        cancelCrossfadeState()
                        consumePendingEOF()
                        return@launch
                    }
                    progress =
                        nextDesktopCrossfadeProgress(
                            previousProgress = progress,
                            mediaProgress =
                                playbackCrossfadeProgress(startPositionMs, endPositionMs, player.currentPosition.value),
                            isPlaying = player.isPlaying.value,
                            hasEnded = pendingEOFDuringCrossfade,
                        )
                    val targetVolume = (volume * 100).toInt()
                    val outgoingGain = cos(progress * kotlin.math.PI.toFloat() / 2f)
                    val incomingGain = sin(progress * kotlin.math.PI.toFloat() / 2f)
                    player.setTransitionVolume((targetVolume * outgoingGain).toInt())
                    player.setNextVolume((targetVolume * incomingGain).toInt())
                    if (progress < 1f) delay(40.milliseconds)
                }

                player.setTransitionVolume(0)
                player.setNextVolume((volume * 100).toInt())

                if (player.nextPlayerFailed) {
                    player.cancelNext()
                    cancelCrossfadeState()
                    consumePendingEOF()
                    return@launch
                }
                val swapped = withContext(Dispatchers.IO) { player.swapToNext(preloadToken, resource) }
                if (!swapped) {
                    player.cancelNext()
                    cancelCrossfadeState()
                    consumePendingEOF()
                    return@launch
                }
                player.setCurrentSong(next, resource)
                updateCurrentTrack(next, startArtworkFetch = true)
                if (!resource.hasVideo) {
                    attachBackgroundVideoResource(next, playbackTransitionGeneration)
                }
                queue.getNext()
                isCrossfading = false
                crossfadeOriginalSong = null
                crossfadeOriginalResource = null
                crossfadeOriginalPlaybackInstanceId = 0L
                pendingEOFDuringCrossfade = false
                consumeStaleEof = true
                delay(500.milliseconds)
                consumeStaleEof = false
            }
    }

    private fun startGaplessPreload(next: SongItem) {
        val expectedInstanceId = player.currentPlaybackInstanceId
        if (gaplessPreloadExpectedInstanceId == expectedInstanceId) return
        val expectedVideoId = player.currentPlaybackResource.value?.videoId ?: currentTrack?.id
        gaplessPreloadExpectedInstanceId = expectedInstanceId
        val preloadJob =
            scope.launch(Dispatchers.IO) {
                val resource = fetchPlaybackResource(next)
                if (
                    resource == null ||
                    player.currentPlaybackInstanceId != expectedInstanceId ||
                    player.currentPlaybackResource.value?.videoId != expectedVideoId
                ) {
                    return@launch
                }
                val token =
                    player.prepareNextTrack(
                        resource,
                        expectedCurrentPlaybackInstanceId = expectedInstanceId,
                        expectedCurrentVideoId = expectedVideoId,
                        startPaused = true,
                    ) ?: return@launch
                withContext(Dispatchers.Main) {
                    gaplessPreloadSong = next
                    gaplessPreloadResource = resource
                    gaplessPreloadToken = token
                }
            }
        gaplessPreloadJob = preloadJob
        preloadJob.invokeOnCompletion {
            if (gaplessPreloadJob === preloadJob) gaplessPreloadJob = null
        }
    }

    private fun cancelCrossfadeState() {
        isCrossfading = false
        player.isCrossfading = false
        crossfadeJob = null
        consumeStaleEof = false
        crossfadeOriginalSong?.let { player.setCurrentSong(it, crossfadeOriginalResource) }
        crossfadeOriginalSong = null
        crossfadeOriginalResource = null
        crossfadeOriginalPlaybackInstanceId = 0L
        updateVideoAudioRouting()
    }

    private fun consumePendingEOF() {
        if (pendingEOFDuringCrossfade) {
            pendingEOFDuringCrossfade = false
            scope.launch { skipNext(fromEOF = true) }
        }
    }

    /**
     * Check if user is a guest in a Listen Together room (not the host).
     * Guests should not be able to control playback via UI, but sync operations should work.
     */
    internal fun isListenTogetherGuest(): Boolean =
        !deviceConnectCanControl || ListenTogetherState.listenTogetherManager.isGuestPlaybackLocked

    fun playQueueItem(
        index: Int,
        expectedQueue: MusicQueueSnapshot = queue.snapshot(),
    ) {
        if (deviceConnect.intercept(DcPlaybackCommand(DcPlaybackAction.SELECT, index = index), expectedQueue = expectedQueue)) return
        if (isListenTogetherGuest()) return
        val song = queue.skipTo(index) ?: return
        playTrackInternal(song, emptyList())
    }

    fun playQueueOccurrence(key: Long) {
        val entry =
            queue.state.value.entries
                .firstOrNull { it.key == key } ?: return
        playTrack(entry.song, queue.items.value)
    }

    fun playTrack(
        track: SongItem,
        list: List<SongItem>? = null,
    ) {
        val songs = list?.takeIf { it.isNotEmpty() } ?: listOf(track)
        val index = songs.indexOfQueueOccurrence(track).coerceAtLeast(0)
        val action = if (list === queue.items.value) DcPlaybackAction.SELECT else DcPlaybackAction.REPLACE_QUEUE
        if (deviceConnect.intercept(
                DcPlaybackCommand(action, songs = songs, index = index, finite = list != null),
                expectedQueue = queue.snapshot(),
            )
        ) {
            return
        }
        // Guests in Listen Together cannot control playback (except during sync)
        if (isListenTogetherGuest()) {
            val startIndex = list?.indexOfFirst { it.id == track.id }?.coerceAtLeast(0) ?: 0
            _listenTogetherPlaybackRequests.tryEmit(
                ListenTogetherPlaybackRequest(
                    song = track,
                    queue = list ?: emptyList(),
                    startIndex = startIndex,
                ),
            )
            return
        }

        playTrackInternal(track, list)
    }

    internal suspend fun fetchPlaybackResource(
        song: SongItem,
        showError: Boolean = false,
    ): PlaybackResource? {
        val wantVideo =
            shouldRequestDesktopVideo(
                musicVideosEnabled = Settings.shared.enableMusicVideos,
                autoPlayMusicVideos = Settings.shared.autoPlayMusicVideos,
                showVideoViewer = UiState.showVideoViewer,
                showVideoFullscreen = UiState.showVideoFullscreen,
                isVideoSong = song.isVideoSong,
                synchronizedPlayback = keepsCanonicalMedia(),
            )
        val hints = song.toContentHints().copy(wantVideo = wantVideo)
        val resource = fetchPlaybackResource(song.id, hints, showError && !wantVideo, song)
        if (resource == null && wantVideo) {
            return fetchPlaybackResource(song.id, hints.copy(wantVideo = false), showError, song)
        }
        return resource
    }

    internal suspend fun fetchPlaybackResource(
        videoId: String,
        hints: ContentHints,
        showError: Boolean = false,
        song: SongItem? = null,
        forceDirect: Boolean = false,
    ): PlaybackResource? {
        val playbackHints =
            hints.copy(
                playbackClientOverrideId = if (forceDirect) null else forcedPlaybackClientId(),
                sabrFirst = !forceDirect && Settings.shared.devtoolsPlaybackClient == PlaybackClientCatalog.SABR_FIRST_ID,
            )
        val result = resolvePlaybackResource(videoId, playbackHints, song)
        val failure = result.failure
        if (showError && failure != null) {
            withContext(Dispatchers.Main) {
                showPlaybackFetchError(failure)
            }
            PlaybackErrorReporter.report(
                error = failure,
                context =
                    PlaybackErrorContext(
                        stage = "stream_resolve_direct",
                        videoId = videoId,
                        recovered = false,
                        song = song,
                    ),
            )
        }
        return result.resource
            ?.takeUnless { keepsCanonicalMedia() && (it.musicVideoId ?: it.videoId) != videoId }
            ?.copy(videoId = videoId)
    }

    private suspend fun resolvePlaybackResource(
        videoId: String,
        hints: ContentHints,
        sourceSong: SongItem?,
    ): PlaybackFetchResult =
        try {
            val resource =
                if (hints.isLocal == true || videoId.startsWith("local_")) {
                    localPlaybackResource(videoId, hints)
                } else {
                    val resolver =
                        GlobalYouTubeRepository.streamResolver
                            ?: throw IllegalStateException("Stream resolver is not available")
                    resolver.resolve(videoId, hints, playbackAudioQuality(), sourceSong = sourceSong)
                }
            PlaybackFetchResult(resource = resource)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            PlaybackFetchResult(failure = e)
        }

    private fun playbackAudioQuality(): AudioQuality =
        try {
            AudioQuality
                .valueOf(Settings.shared.audioQuality)
        } catch (_: Exception) {
            AudioQuality.AUTO
        }

    private suspend fun showPlaybackFetchError(error: Throwable) {
        playerErrorMessage = playbackFetchErrorMessage(error)
        showPlayerError = true
        PlaybackEventLog.error(
            PlaybackEventKind.RESOLVE,
            PlaybackErrorMessages.describe(error),
            videoId = currentTrack?.id,
            clientName = player.currentPlaybackResource.value?.clientName,
            profileId = player.currentPlaybackResource.value?.profileId,
            details =
                buildMap {
                    currentTrack?.let { putAll(it.toPlaybackLogDetails()) }
                    player.currentPlaybackResource.value?.let { putAll(it.toPlaybackLogDetails()) }
                },
            error = error,
        )
    }

    private suspend fun playbackFetchErrorMessage(error: Throwable): String =
        if (error.findSabrProtocolException()?.kind == SabrFailureKind.ATTESTATION_REQUIRED) {
            getString(Res.string.playback_error_sabr_attestation)
        } else {
            when (error) {
                is StreamResolveException -> {
                    when (error.reason) {
                        StreamResolveException.Reason.EXPLICIT_UNSUPPORTED -> {
                            if (AuthState.isSignedIn) {
                                getString(Res.string.playback_error_explicit_signed_in)
                            } else {
                                getString(Res.string.playback_error_explicit_sign_in)
                            }
                        }

                        StreamResolveException.Reason.NO_PLAYABLE_STREAM -> {
                            getString(Res.string.playback_error_no_playable_stream)
                        }

                        StreamResolveException.Reason.UNAVAILABLE -> {
                            getString(Res.string.playback_error_track_unavailable)
                        }

                        StreamResolveException.Reason.AGE_RESTRICTED -> {
                            getString(Res.string.playback_error_age_restricted)
                        }

                        StreamResolveException.Reason.NO_MUSIC_VIDEO -> {
                            getString(Res.string.playback_error_no_music_video)
                        }

                        StreamResolveException.Reason.NETWORK -> {
                            getString(Res.string.playback_error_network)
                        }

                        StreamResolveException.Reason.UNKNOWN -> {
                            getString(Res.string.playback_error_unknown_resolution)
                        }
                    }
                }

                else -> {
                    error.message?.takeIf { it.isNotBlank() } ?: getString(Res.string.playback_error_unknown)
                }
            }
        }

    /**
     * Internal method to play a track without guest checks.
     * Used by ListenTogetherManager for sync operations.
     */
    internal fun playTrackInternal(
        track: SongItem,
        list: List<SongItem>? = null,
    ) {
        cancelCrossfadeForManualAction()
        val generation = beginPlaybackTransition()
        playbackTransitionJob =
            scope.launch {
                val playableTrack: SongItem
                // Set up queue if list is provided (like Android app)
                if (!list.isNullOrEmpty()) {
                    val startIndex = list.indexOfQueueOccurrence(track).takeIf { it >= 0 } ?: 0
                    replaceQueue(list, startIndex)
                    playableTrack = queue
                        .currentItem()
                        ?.takeIf { current -> !isSongBlocked(current) && list.any { it.id == current.id } }
                        ?: return@launch
                    Logger.i("PlayerState", "Set up queue with ${list.size} songs, starting at index $startIndex")
                } else if (list == null) {
                    if (isSongBlocked(track)) return@launch
                    // Playing a single song - set up a queue with just that song
                    replaceQueue(listOf(track), 0)
                    playableTrack = queue.currentItem()?.takeIf { !isSongBlocked(it) } ?: return@launch
                    Logger.i("PlayerState", "Set up single-song queue")
                } else {
                    if (isSongBlocked(track)) return@launch
                    playableTrack = track
                }

                val forcedClientId = forcedPlaybackClientId()
                val localPath = if (forcedClientId == null) DownloadManager.getLocalAudioPath(playableTrack.id) else null
                val cachedPath =
                    if (forcedClientId == null) {
                        runCatching { SongCacheManager.getCachedFilePath(playableTrack.id) }.getOrNull()
                    } else {
                        null
                    }
                if (!isCurrentPlaybackTransition(generation)) return@launch
                val pendingTransitionId = player.beginPendingPlayback(playableTrack)
                if (currentTrack?.id != playableTrack.id || currentPlaybackSongId != playableTrack.id) {
                    LyricsState.clearLyrics()
                    val shouldFetchLyrics =
                        UiState.showLyricsDrawer ||
                            (UiState.showVideoFullscreen && UiState.showVideoFullscreenLyrics) ||
                            isSubtitleActive
                    if (shouldFetchLyrics) {
                        LyricsState.fetchLyrics(playableTrack)
                    }
                }
                updateCurrentTrack(playableTrack, startArtworkFetch = true)
                markVideoUnavailable()
                isVideoResolving = true
                if (localPath != null) {
                    val played = withContext(Dispatchers.IO) { player.playPending(playableTrack, localPath, pendingTransitionId) }
                    if (played) {
                        attachBackgroundVideoResource(playableTrack, generation)
                        Logger.i("PlayerState", "Started local playback")
                    } else if (isCurrentPlaybackTransition(generation)) {
                        isVideoResolving = false
                    }
                } else if (cachedPath != null) {
                    val played = withContext(Dispatchers.IO) { player.playPending(playableTrack, cachedPath, pendingTransitionId) }
                    if (played) {
                        attachBackgroundVideoResource(playableTrack, generation)
                        Logger.i("PlayerState", "Started cached playback")
                    } else if (isCurrentPlaybackTransition(generation)) {
                        isVideoResolving = false
                    }
                } else {
                    val resource = withContext(Dispatchers.IO) { fetchPlaybackResource(playableTrack, showError = true) }
                    if (resource != null && isCurrentPlaybackTransition(generation)) {
                        val played =
                            withContext(Dispatchers.IO) {
                                player.playPending(playableTrack, resource, pendingTransitionId)
                            }
                        if (played) {
                            onTrackPlaybackStarted(playableTrack, resource, generation)
                            Logger.i("PlayerState", "Started playback")
                        }
                        if (!played && isCurrentPlaybackTransition(generation)) isVideoResolving = false
                    } else if (isCurrentPlaybackTransition(generation)) {
                        isVideoResolving = false
                    }
                }
            }
    }

    private fun List<SongItem>.indexOfQueueOccurrence(song: SongItem): Int {
        indexOfFirst { it === song }.takeIf { it >= 0 }?.let { return it }
        song.playlistSetVideoId?.let { setVideoId ->
            indexOfFirst { it.id == song.id && it.playlistSetVideoId == setVideoId }
                .takeIf { it >= 0 }
                ?.let { return it }
        }
        indexOf(song).takeIf { it >= 0 }?.let { return it }
        return indexOfFirst { it.id == song.id }
    }

    /**
     * Suspend version of playTrackInternal for sync operations.
     * Fetches URL on IO dispatcher, then plays on Main.
     * Blocks until the player has actually started playing.
     */
    internal suspend fun playTrackInternalSuspend(
        track: SongItem,
        list: List<SongItem>? = null,
        startIndex: Int? = null,
        startPaused: Boolean = false,
        shouldCommit: () -> Boolean = { true },
    ): Boolean {
        if (!shouldCommit()) return false
        val generation = withContext(Dispatchers.Main) { beginPlaybackTransition(allowAutomaticCache = false) }

        fun isCurrent(): Boolean = shouldCommit() && isCurrentPlaybackTransition(generation)
        return withTrackedPlaybackTransition(generation) {
            val playableTrack =
                withContext(Dispatchers.Main) {
                    if (!isCurrent()) return@withContext null
                    // Set up queue if list is provided (like Android app)
                    if (!list.isNullOrEmpty()) {
                        val queueIndex = startIndex ?: list.indexOfQueueOccurrence(track).takeIf { it >= 0 } ?: 0
                        replaceQueue(list, queueIndex)
                        Logger.i("PlayerState", "Set up queue with ${list.size} songs, starting at index $queueIndex (suspend)")
                        queue
                            .currentItem()
                            ?.takeIf { current -> !isSongBlocked(current) && list.any { it.id == current.id } }
                    } else if (list == null) {
                        if (isSongBlocked(track)) return@withContext null
                        // Playing a single song - set up a queue with just that song
                        replaceQueue(listOf(track), 0)
                        Logger.i("PlayerState", "Set up single-song queue (suspend)")
                        queue.currentItem()?.takeIf { !isSongBlocked(it) }
                    } else {
                        track.takeIf { !isSongBlocked(it) }
                    }
                } ?: return@withTrackedPlaybackTransition false

            val forcedClientId = forcedPlaybackClientId()
            val localPath = if (forcedClientId == null) DownloadManager.getLocalAudioPath(playableTrack.id) else null
            val cachedPath =
                if (forcedClientId == null) {
                    runCatching { SongCacheManager.getCachedFilePath(playableTrack.id) }.getOrNull()
                } else {
                    null
                }
            if (!isCurrent()) return@withTrackedPlaybackTransition false
            val pendingTransitionId =
                withContext(Dispatchers.Main) {
                    if (!isCurrent()) return@withContext null
                    val pendingTransitionId = player.beginPendingPlayback(playableTrack)
                    if (currentTrack?.id != playableTrack.id || currentPlaybackSongId != playableTrack.id) {
                        LyricsState.clearLyrics()
                        val shouldFetchLyrics =
                            UiState.showLyricsDrawer ||
                                (UiState.showVideoFullscreen && UiState.showVideoFullscreenLyrics) ||
                                isSubtitleActive
                        if (shouldFetchLyrics) {
                            LyricsState.fetchLyrics(playableTrack)
                        }
                    }
                    updateCurrentTrack(playableTrack, startArtworkFetch = true)
                    markVideoUnavailable()
                    isVideoResolving = true
                    pendingTransitionId
                } ?: return@withTrackedPlaybackTransition false
            if (localPath != null) {
                if (!isCurrent()) return@withTrackedPlaybackTransition false
                if (!player.playPending(playableTrack, localPath, pendingTransitionId, startPaused, ::isCurrent)) {
                    withContext(Dispatchers.Main) {
                        if (isCurrent()) isVideoResolving = false
                    }
                    return@withTrackedPlaybackTransition false
                }
                attachBackgroundVideoResource(playableTrack, generation)
                Logger.i("PlayerState", "Started local playback (suspend)")
            } else if (cachedPath != null) {
                if (!isCurrent()) return@withTrackedPlaybackTransition false
                if (!player.playPending(playableTrack, cachedPath, pendingTransitionId, startPaused, ::isCurrent)) {
                    withContext(Dispatchers.Main) {
                        if (isCurrent()) isVideoResolving = false
                    }
                    return@withTrackedPlaybackTransition false
                }
                attachBackgroundVideoResource(playableTrack, generation)
                Logger.i("PlayerState", "Started cached playback (suspend)")
            } else {
                val resource = fetchPlaybackResource(playableTrack, showError = true)
                if (resource != null && isCurrent()) {
                    if (!player.playPending(playableTrack, resource, pendingTransitionId, startPaused, ::isCurrent)) {
                        withContext(Dispatchers.Main) {
                            if (isCurrent()) isVideoResolving = false
                        }
                        return@withTrackedPlaybackTransition false
                    }
                    if (resource.hasVideo) {
                        withContext(Dispatchers.Main) {
                            isVideoAvailable = true
                            if (playableTrack.isVideoSong || UiState.showVideoViewer || UiState.showVideoFullscreen || isVideoActive) {
                                LyricsState.retimeCurrentLyricsIfPossible()
                            }
                            if (UiState.showVideoViewer || UiState.showVideoFullscreen || isVideoActive) {
                                startVideo(force = true)
                            }
                        }
                    } else {
                        if (resource.isSabr) {
                            withContext(Dispatchers.Main) { markVideoUnavailable() }
                        } else {
                            attachBackgroundVideoResource(playableTrack, generation)
                        }
                    }
                    Logger.i("PlayerState", "Started playback (suspend)")
                } else {
                    withContext(Dispatchers.Main) {
                        if (isCurrent()) isVideoResolving = false
                    }
                    return@withTrackedPlaybackTransition false
                }
            }

            // Wait for the player to actually report the track as current
            var waited = 0L
            while (isCurrent() && currentTrack?.id != playableTrack.id && waited < 5000L) {
                delay(50.milliseconds)
                waited += 50
            }
            isCurrent() && currentTrack?.id == playableTrack.id
        }
    }

    /**
     * Cached playback plays a local audio file with no stream resource, which
     * would hide the video viewer. Resolve the stream in the background and
     * attach it once available so the viewer is offered without delaying
     * playback. Local downloads are skipped (they have no separate video).
     */
    private fun attachBackgroundVideoResource(
        song: SongItem,
        generation: Long,
    ) {
        if (!Settings.shared.enableMusicVideos || song.id.startsWith("local_") || (keepsCanonicalMedia() && !song.isVideoSong)) return
        scope.launch(Dispatchers.IO) {
            val hints = song.toContentHints().copy(wantVideo = true)
            var resource: PlaybackResource? = null

            if (song.isVideoSong) {
                resource =
                    runCatching {
                        fetchPlaybackResource(song.id, hints, showError = false, song = song)
                    }.getOrNull()
            } else {
                val resolved = musicVideoResolver.resolveMusicVideo(song)
                if (resolved is MusicVideoResult.Found) {
                    if (!isCurrentPlaybackTransition(generation) || currentTrack?.id != song.id || keepsCanonicalMedia()) return@launch
                    withContext(Dispatchers.Main) {
                        mvVideoId = resolved.videoId
                        mvPositionMap = resolved.positionMap
                        if (UiState.showVideoViewer || UiState.showVideoFullscreen || isVideoActive) {
                            LyricsState.retimeCurrentLyricsIfPossible()
                        }
                    }
                    resource =
                        runCatching {
                            fetchPlaybackResource(song.id, hints, showError = false, song = song)
                        }.getOrNull()
                }
                if (resource == null || !resource.hasVideo) {
                    // Fallback to the song's own direct video stream
                    resource =
                        runCatching {
                            fetchPlaybackResource(song.id, hints, showError = false, song = song)
                        }.getOrNull()
                }
            }

            if (isCurrentPlaybackTransition(generation) && currentTrack?.id == song.id) {
                if (resource != null && resource.hasVideo) {
                    val mediaId = resource.musicVideoId ?: resource.videoId
                    if (keepsCanonicalMedia() && mediaId != song.id) return@launch
                    val wasVideoAvailable = isVideoAvailable
                    val oldUrl = videoPlaybackResource?.videoUrl
                    val wantsVideo = UiState.showVideoViewer || UiState.showVideoFullscreen
                    videoPlaybackResource = resource
                    val ready =
                        if (wantsVideo) {
                            switchToVideoAudio(song, resource)
                        } else {
                            if (!shouldSwitchToCounterpartAudio(song.id, resource)) player.attachPlaybackResource(resource)
                            true
                        }
                    if (ready) {
                        withContext(Dispatchers.Main) {
                            isVideoAvailable = true
                            if (song.isVideoSong || UiState.showVideoViewer || UiState.showVideoFullscreen || isVideoActive) {
                                LyricsState.retimeCurrentLyricsIfPossible()
                                if (UiState.showVideoViewer || UiState.showVideoFullscreen || isVideoActive) {
                                    val sameUrlPlaying = isVideoActive && (videoPlayer.currentUrl == resource.videoUrl)
                                    startVideo(force = (!wasVideoAvailable || resource.videoUrl != oldUrl) && !sameUrlPlaying)
                                }
                            }
                        }
                    }
                } else {
                    withContext(Dispatchers.Main) {
                        markVideoUnavailable()
                    }
                }
            }
        }
    }

    fun skipNext(
        fromEOF: Boolean = false,
        fromListenTogether: Boolean = false,
    ) {
        if (fromEOF && deviceConnect.isActive) {
            deviceConnect.playbackEnded()
            return
        }
        if (!fromEOF && !fromListenTogether && deviceConnect.intercept(DcPlaybackCommand(DcPlaybackAction.NEXT))) return
        // Guests in Listen Together cannot control playback
        if (!fromEOF && !fromListenTogether && isListenTogetherGuest()) return

        consumeStaleEof = false

        // Sleep timer: stop after current song ends
        if (sleepTimerStopAfterCurrentSong) {
            setPlaybackPlaying(false)
            clearSleepTimer()
            return
        }

        // Cancel active crossfade so EOF can proceed normally
        if (fromEOF && isCrossfading) {
            cancelCrossfadeForManualAction()
        } else if (!fromEOF) {
            cancelCrossfadeForManualAction()
        }

        val generation = beginPlaybackTransition()
        playbackTransitionJob =
            scope.launch {
                stopVideo()
                val track = currentTrack
                var decision =
                    decidePlaybackQueueTransition(
                        repeatMode = repeatMode,
                        fromEof = fromEOF,
                        currentTrack = track,
                        queueItems = queue.items.value,
                        currentIndex = queue.currentIndex.value,
                    )
                if (decision.action == PlaybackQueueAction.REPLAY_CURRENT) {
                    val replaySong = decision.song ?: return@launch
                    val resource = withContext(Dispatchers.IO) { fetchPlaybackResource(replaySong, showError = true) }
                    if (resource != null && isCurrentPlaybackTransition(generation)) {
                        withContext(Dispatchers.IO) { player.play(replaySong, resource) }
                        onTrackPlaybackStarted(replaySong, resource, generation)
                        scrobbleManager.onPlaybackInstanceStart(replaySong)
                        return@launch
                    }
                    decision =
                        decidePlaybackQueueTransition(
                            repeatMode = repeatMode,
                            fromEof = fromEOF,
                            currentTrack = track,
                            queueItems = queue.items.value,
                            currentIndex = queue.currentIndex.value,
                            repeatCurrentAttempted = true,
                        )
                }

                if (decision.action == PlaybackQueueAction.PLAY_NEXT && decision.song != null) {
                    val resource = withContext(Dispatchers.IO) { fetchPlaybackResource(decision.song) }
                    if (resource != null && isCurrentPlaybackTransition(generation)) {
                        queue.getNext()
                        withContext(Dispatchers.IO) { player.play(decision.song, resource) }
                        onTrackPlaybackStarted(decision.song, resource, generation)
                    }
                } else if (decision.action == PlaybackQueueAction.RESTART_QUEUE) {
                    replaceQueue(queue.items.value, 0, resetRecommendations = false)
                    val first = queue.currentItem()
                    if (first != null) {
                        val resource = withContext(Dispatchers.IO) { fetchPlaybackResource(first) }
                        if (resource != null && isCurrentPlaybackTransition(generation)) {
                            withContext(Dispatchers.IO) { player.play(first, resource) }
                            onTrackPlaybackStarted(first, resource, generation)
                        }
                    }
                } else if (decision.action == PlaybackQueueAction.AUTOPLAY) {
                    tryLoadAndQueueRecommendations()
                }
            }
    }

    internal fun skipNextFromListenTogether() {
        skipNext(fromListenTogether = true)
    }

    private suspend fun tryLoadAndQueueRecommendations() {
        loadRecommendations(candidateLimit = 4, playImmediately = true)
    }

    private fun tryLoadAndQueueRecommendationsAsync() {
        if (recommendationPrefetchJob?.isActive == true) return

        var job: Job? = null
        job =
            scope.launch {
                try {
                    loadRecommendations(candidateLimit = 6, playImmediately = false)
                } finally {
                    if (recommendationPrefetchJob === job) {
                        recommendationPrefetchJob = null
                    }
                }
            }
        recommendationPrefetchJob = job
    }

    private suspend fun loadRecommendations(
        candidateLimit: Int,
        playImmediately: Boolean,
        shouldCommit: () -> Boolean = { true },
    ) {
        if (!shouldCommit()) return
        if (deviceConnect.isFollowing || queueFinite || isListenTogetherGuest()) return
        recommendationLoadMutex.withLock {
            if (playImmediately && queue.currentIndex.value + 1 < queue.items.value.size) {
                val nextQueuedSong = queue.getNext()
                if (nextQueuedSong != null) {
                    val resource = fetchPlaybackResource(nextQueuedSong)
                    if (resource != null) {
                        player.play(nextQueuedSong, resource)
                        onTrackPlaybackStarted(nextQueuedSong, resource, playbackTransitionGeneration)
                    }
                }
                return
            }

            val seedSong = currentTrack ?: return
            if (seedSong.id.isBlank()) return
            val generation = playbackTransitionGeneration

            try {
                val radioSongs = GlobalYouTubeRepository.instance.startRadio(seedSong.id)
                if (!shouldCommit() || !isCurrentPlaybackTransition(generation) || deviceConnect.isFollowing || queueFinite ||
                    isListenTogetherGuest()
                ) {
                    return
                }
                val candidates =
                    selectFreshRecommendations(
                        songs = varyRadioRecommendations(radioSongs),
                        excludedIds = queuedSongIds,
                        previousIds = recentRecommendationIds,
                        limit = candidateLimit,
                        isBlocked = ::isSongBlocked,
                    )
                recentRecommendationIds = candidates.mapTo(mutableSetOf(), SongItem::id)

                recommendationPool = candidates
                recommendationCursor = 0

                var queueMutated = false
                for (song in candidates) {
                    if (isSongQueued(song.id)) continue
                    queue.addToQueue(song)
                    queuedSongIds.add(song.id)
                    queueMutated = true
                }

                if (!playImmediately) {
                    if (queueMutated) queueChanged()
                    return
                }

                val firstRecommended = queue.getNext()
                if (queueMutated || firstRecommended != null) queueChanged()
                if (firstRecommended != null) {
                    val resource = withContext(Dispatchers.IO) { fetchPlaybackResource(firstRecommended) }
                    if (resource != null) {
                        withContext(Dispatchers.IO) { player.play(firstRecommended, resource) }
                        onTrackPlaybackStarted(firstRecommended, resource, playbackTransitionGeneration)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val action = if (playImmediately) "load" else "prefetch"
                Logger.w("PlayerState", "Failed to $action recommendations (${e::class.simpleName})")
            }
        }
    }

    fun skipPrevious(fromListenTogether: Boolean = false) {
        if (!fromListenTogether && deviceConnect.intercept(DcPlaybackCommand(DcPlaybackAction.PREVIOUS))) return
        // Guests in Listen Together cannot control playback
        if (!fromListenTogether && isListenTogetherGuest()) return

        cancelCrossfadeForManualAction()
        val generation = beginPlaybackTransition()
        playbackTransitionJob =
            scope.launch {
                val currentPos = player.currentPosition.value
                if (currentPos > 3000) {
                    player.seekTo(0)
                } else {
                    val prev = queue.getPrevious()
                    if (prev != null) {
                        val resource = withContext(Dispatchers.IO) { fetchPlaybackResource(prev) }
                        if (resource != null && isCurrentPlaybackTransition(generation)) {
                            withContext(Dispatchers.IO) { player.play(prev, resource) }
                            onTrackPlaybackStarted(prev, resource, generation)
                        }
                    } else {
                        player.seekTo(0)
                    }
                }
            }
    }

    internal fun skipPreviousFromListenTogether() {
        skipPrevious(fromListenTogether = true)
    }

    fun addToQueue(songs: List<SongItem>) {
        if (deviceConnect.intercept(DcPlaybackCommand(DcPlaybackAction.ADD, songs = BlockedContent.filterSongs(songs)))) return
        // Guests in Listen Together cannot modify queue
        if (isListenTogetherGuest()) return

        val filteredSongs = BlockedContent.filterSongs(songs)
        if (filteredSongs.isEmpty()) return

        queue.addToQueue(filteredSongs, Settings.shared.preventDuplicateTracksInQueue)
        queueChanged()
    }

    fun addToQueue(song: SongItem) = addToQueue(listOf(song))

    fun blockArtist(artist: ArtistTiny) {
        val artistId = artist.id ?: return
        BlockedContent.blockArtist(artist)
        relatedSongs = relatedSongs.filterNot { song -> song.artists.any { it.id == artistId } }
        removeQueueItems(
            queue.items.value.indices
                .filter { index ->
                    index != queue.currentIndex.value &&
                        queue.items.value[index]
                            .artists
                            .any { it.id == artistId }
                }.toSet(),
        )
        currentTrack?.takeIf { song -> song.artists.any { it.id == artistId } }?.let { song ->
            autoSkipBlockedSong(song.id)
        }
    }

    fun startSleepTimer(
        minutes: Int,
        stopAfterCurrentSong: Boolean,
        fadeOut: Boolean,
    ) {
        sleepTimerJob?.cancel()
        sleepTimerStopAfterCurrentSong = stopAfterCurrentSong
        sleepTimerEnabled = true
        if (stopAfterCurrentSong) {
            sleepTimerTimeLeftMs = 0L
            return
        }
        preSleepVolume = volume
        val totalMs = minutes * 60 * 1000L
        sleepTimerTimeLeftMs = totalMs
        sleepTimerJob =
            scope.launch {
                while (sleepTimerTimeLeftMs > 0) {
                    delay(500L.milliseconds)
                    sleepTimerTimeLeftMs = (sleepTimerTimeLeftMs - 500L).coerceAtLeast(0L)
                    // Fade out in last 60 seconds
                    if (fadeOut && sleepTimerTimeLeftMs in 1L..60_000L) {
                        val fadeFraction = sleepTimerTimeLeftMs.toFloat() / 60_000f
                        updateVideoAudioRouting(preSleepVolume * fadeFraction)
                    }
                }
                setPlaybackPlaying(false)
                if (fadeOut) updateVideoAudioRouting(preSleepVolume)
                clearSleepTimer()
            }
    }

    fun clearSleepTimer() {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        sleepTimerEnabled = false
        sleepTimerTimeLeftMs = 0L
        sleepTimerStopAfterCurrentSong = false
        updateVideoAudioRouting()
    }

    fun refreshHistory() {
        scope.launch(Dispatchers.IO) {
            HistoryRepository.syncFromYouTubeHistory()
            val recent = HistoryRepository.getRecentHistory(50)
            val top = HistoryRepository.getMostPlayed(100)
            withContext(Dispatchers.Main) {
                historyEntries = recent
                topSongs = top
            }
        }
    }

    fun fetchRelated(videoId: String) {
        if (isRelatedLoading || lastRelatedFetchId == videoId) return
        isRelatedLoading = true
        lastRelatedFetchId = videoId
        scope.launch {
            try {
                val songs = BlockedContent.filterSongs(GlobalYouTubeRepository.instance.startRadio(videoId))
                relatedSongs = songs.drop(1).take(25) // skip current song itself
            } catch (_: Exception) {
                relatedSongs = emptyList()
            } finally {
                isRelatedLoading = false
            }
        }
    }

    fun playNext(songs: List<SongItem>) {
        if (deviceConnect.intercept(DcPlaybackCommand(DcPlaybackAction.PLAY_NEXT, songs = BlockedContent.filterSongs(songs)))) return
        // Guests in Listen Together cannot modify queue
        if (isListenTogetherGuest()) return

        val filteredSongs = BlockedContent.filterSongs(songs)
        if (filteredSongs.isEmpty()) return

        queue.playNext(filteredSongs, Settings.shared.preventDuplicateTracksInQueue)
        queueChanged()
    }

    fun playNext(song: SongItem) = playNext(listOf(song))

    fun removeQueueItems(
        indices: Set<Int>,
        expectedQueue: MusicQueueSnapshot = queue.snapshot(),
    ): QueueRemoval? {
        if (isListenTogetherGuest()) return null
        if (deviceConnect.isActive) {
            val sessionId = deviceConnect.state.value.sessionId ?: return null
            val revision = deviceConnect.queueRevision ?: return null
            val originalQueue = expectedQueue
            val localQueue = MusicQueue().apply { restore(originalQueue) }
            val removal = localQueue.removeAt(indices) ?: return null
            deviceConnectQueueUndo = DeviceConnectQueueUndo(removal, originalQueue, localQueue.snapshot(), sessionId, revision + 1L)
            deviceConnect.intercept(
                DcPlaybackCommand(DcPlaybackAction.REMOVE, indices = indices),
                expectedQueueRevision = revision,
                expectedQueue = expectedQueue,
            )
            return removal
        }
        return queue.removeAt(indices).also { if (it != null) queueChanged() }
    }

    fun removeQueueOccurrence(key: Long): QueueRemoval? {
        if (isListenTogetherGuest() || Settings.shared.isQueueLocked) return null
        val state = queue.state.value
        val index = state.entries.indexOfFirst { it.key == key }
        if (index <= state.currentIndex) return null
        return removeQueueItems(setOf(index), queue.snapshot())
    }

    fun moveQueueItem(
        fromKey: Long,
        toKey: Long,
    ) {
        if (isListenTogetherGuest() || Settings.shared.isQueueLocked) return
        val state = queue.state.value
        val from = state.entries.indexOfFirst { it.key == fromKey }
        val to = state.entries.indexOfFirst { it.key == toKey }
        if (from <= state.currentIndex || to <= state.currentIndex || from == to) return
        moveQueueItem(from, to, queue.snapshot())
    }

    fun restoreQueueItems(removal: QueueRemoval) {
        if (isListenTogetherGuest()) return
        val undo = deviceConnectQueueUndo
        if (deviceConnect.isActive || undo?.removal === removal) {
            if (undo == null || undo.removal !== removal || undo.sessionId != deviceConnect.state.value.sessionId ||
                queue.snapshot() != undo.removedQueue
            ) {
                deviceConnect.reportError(DcSyncError.STALE_QUEUE)
                return
            }
            deviceConnectQueueUndo = null
            deviceConnect.intercept(
                DcPlaybackCommand(
                    DcPlaybackAction.RESTORE_QUEUE,
                    queue = undo.originalQueue,
                    indices = removal.items.mapTo(mutableSetOf()) { it.index },
                ),
                expectedQueueRevision = undo.expectedQueueRevision,
                expectedQueue = undo.removedQueue,
            )
            return
        }
        queue.restore(removal)
        queueChanged()
    }

    fun moveQueueItem(
        from: Int,
        to: Int,
        expectedQueue: MusicQueueSnapshot = queue.snapshot(),
    ) {
        if (deviceConnect.intercept(
                DcPlaybackCommand(DcPlaybackAction.MOVE, index = from, toIndex = to),
                expectedQueue = expectedQueue,
            )
        ) {
            return
        }
        if (isListenTogetherGuest()) return
        queue.move(from, to)
        queueChanged()
    }

    fun clearQueue() {
        if (deviceConnect.intercept(DcPlaybackCommand(DcPlaybackAction.CLEAR))) return
        if (isListenTogetherGuest()) return
        beginPlaybackTransition()
        queue.setQueue(emptyList(), -1)
        player.stop()
        updateCurrentTrack(null)
        queueChanged()
    }

    fun toggleLike(song: SongItem) {
        val isCurrentlyLiked = isLiked(song.id)

        val newLikedSongs = likedSongs.toMutableList()
        if (isCurrentlyLiked) {
            newLikedSongs.removeAll { it.id == song.id }
        } else {
            newLikedSongs.add(0, song)
            SongLikeState.removeDislike(song.id, sync = false)
        }
        likedSongs = newLikedSongs
        saveLikedSongs()

        if (AuthState.isSignedIn) {
            scope.launch {
                if (isCurrentlyLiked) {
                    GlobalYouTubeRepository.instance.unlikeVideo(song.id)
                } else {
                    GlobalYouTubeRepository.instance.likeVideo(song.id)
                }
            }
        }
    }

    fun startRadio(song: SongItem) {
        if (deviceConnect.intercept(
                DcPlaybackCommand(DcPlaybackAction.REPLACE_QUEUE, songs = listOf(song), index = 0, finite = false),
            )
        ) {
            return
        }
        // Guests in Listen Together cannot start radio
        if (isListenTogetherGuest()) return

        cancelCrossfadeForManualAction()
        val generation = beginPlaybackTransition()
        playbackTransitionJob =
            scope.launch {
                val radioSongs =
                    try {
                        withContext(Dispatchers.IO) { GlobalYouTubeRepository.instance.startRadio(song.id) }
                    } catch (error: CancellationException) {
                        throw error
                    } catch (error: Exception) {
                        Logger.w("PlayerState", "Failed to load radio recommendations type=${error::class.simpleName}")
                        emptyList()
                    }
                val filteredSongs =
                    BlockedContent
                        .filterSongs(
                            listOf(song) + varyRadioRecommendations(radioSongs.filterNot { it.id == song.id }),
                        ).distinctBy { it.id }
                if (filteredSongs.isNotEmpty() && isCurrentPlaybackTransition(generation)) {
                    val seedIndex = filteredSongs.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                    val seed = filteredSongs[seedIndex]
                    replaceQueue(filteredSongs, seedIndex)
                    val resource = withContext(Dispatchers.IO) { fetchPlaybackResource(seed) }
                    if (resource != null && isCurrentPlaybackTransition(generation)) {
                        withContext(Dispatchers.IO) { player.play(seed, resource) }
                        onTrackPlaybackStarted(seed, resource, generation)
                    }
                }
            }
    }

    fun playFromId(videoId: String) {
        if (isListenTogetherGuest()) return
        if (deviceConnect.isActive) {
            val generation = playbackTransitionGeneration
            scope.launch {
                val song = withContext(Dispatchers.IO) { GlobalYouTubeRepository.instance.getSongMetadata(videoId) }
                if (song != null && isCurrentPlaybackTransition(generation)) playTrack(song)
            }
            return
        }
        cancelCrossfadeForManualAction()
        val generation = beginPlaybackTransition()
        playbackTransitionJob =
            scope.launch {
                try {
                    val playerInfo =
                        withContext(Dispatchers.IO) {
                            GlobalYouTubeRepository.instance.getSongPlayerInformation(videoId)
                        }
                    val radioSongs =
                        try {
                            withContext(Dispatchers.IO) { GlobalYouTubeRepository.instance.startRadio(videoId) }
                        } catch (error: CancellationException) {
                            throw error
                        } catch (_: Exception) {
                            emptyList()
                        }
                    val target =
                        radioSongs.firstOrNull { it.id == videoId }
                            ?: playerInfo?.let { info ->
                                SongItem(
                                    id = videoId,
                                    title = info.title ?: videoId,
                                    artists = info.artist?.let { listOf(ArtistTiny(id = null, name = it)) }.orEmpty(),
                                    thumbnail = info.thumbnail,
                                    duration = info.durationSeconds,
                                    album = null,
                                    musicVideoType = info.musicVideoType ?: MUSIC_VIDEO_TYPE_VIDEO,
                                )
                            }
                            ?: withContext(Dispatchers.IO) { GlobalYouTubeRepository.instance.getSongMetadata(videoId) }
                            ?: run {
                                if (isCurrentPlaybackTransition(generation)) {
                                    playerErrorMessage = getString(Res.string.playback_error_track_not_found)
                                    showPlayerError = true
                                }
                                return@launch
                            }
                    val songs = directPlaybackQueue(target, radioSongs, BlockedContent::isBlocked)
                    if (isCurrentPlaybackTransition(generation)) {
                        replaceQueue(songs, 0)
                        val resource = withContext(Dispatchers.IO) { fetchPlaybackResource(target, showError = false) }
                        if (resource != null && isCurrentPlaybackTransition(generation)) {
                            withContext(Dispatchers.IO) { player.play(target, resource) }
                            onTrackPlaybackStarted(target, resource, generation)
                        } else if (resource == null && isCurrentPlaybackTransition(generation)) {
                            playerErrorMessage = getString(Res.string.playback_error_unable_to_play_link)
                            showPlayerError = true
                        }
                    }
                } catch (error: CancellationException) {
                    throw error
                } catch (_: Exception) {
                    if (isCurrentPlaybackTransition(generation)) {
                        playerErrorMessage = getString(Res.string.playback_error_unable_to_play_link)
                        showPlayerError = true
                    }
                }
            }
    }

    fun fetchUserPlaylists(song: SongItem) {
        isUserPlaylistsLoading = true
        userPlaylistMembership = emptySet()
        scope.launch {
            val playlists = GlobalYouTubeRepository.instance.getUserPlaylists().filter(PlaylistItem::isEditable)
            val membership =
                playlists
                    .filter { playlist ->
                        try {
                            GlobalYouTubeRepository.instance.playlistContainsSong(playlist.id, song.id)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            false
                        }
                    }.mapTo(mutableSetOf()) { it.id.removePrefix("VL") }
            if (showAddToPlaylistSong?.id == song.id) {
                userPlaylists = playlists
                userPlaylistMembership = membership
                isUserPlaylistsLoading = false
            }
        }
    }

    fun addToPlaylist(
        playlistId: String,
        song: SongItem,
        onResult: (Result<Unit>) -> Unit,
    ) {
        scope.launch {
            val result = GlobalYouTubeRepository.instance.addToPlaylist(playlistId, song.id)
            if (result.isSuccess && PlaylistAlbumState.selectedPlaylistId == playlistId) {
                PlaylistAlbumState.fetchPlaylistData(playlistId, addToHistory = false)
            }
            onResult(result)
        }
    }

    fun togglePlay() {
        if (isListenTogetherGuest()) return
        if (deviceConnect.isActive) {
            setPlaybackPlaying(!deviceConnectDesiredPlaying)
        } else {
            togglePlayInternal()
        }
    }

    fun play() = setPlaybackPlaying(true)

    fun pause() = setPlaybackPlaying(false)

    fun setPlaybackPlaying(playing: Boolean) {
        if (deviceConnect.intercept(DcPlaybackCommand(if (playing) DcPlaybackAction.PLAY else DcPlaybackAction.PAUSE))) return
        if (isListenTogetherGuest()) return
        if (playing) playInternal() else pauseInternal()
    }

    fun stop() {
        if (deviceConnect.intercept(DcPlaybackCommand(DcPlaybackAction.PAUSE))) return
        if (isListenTogetherGuest()) return
        ++playbackTransitionGeneration
        playbackTransitionJob?.cancel()
        playbackTransitionJob = null
        isPlaybackLoading = false
        cancelCrossfadeForManualAction()
        if (castManager.state.value.isConnected) scope.launch { castManager.stop() }
        player.stop()
        stopVideo()
        updateCurrentTrack(null)
        persistPlaybackState()
    }

    internal fun togglePlayInternal() {
        val playing =
            if (castManager.state.value.isConnected) {
                castManager.state.value.isPlaying
            } else {
                isPlaying
            }
        if (playing) pauseInternal() else playInternal()
    }

    private fun playInternal() {
        if (castManager.state.value.isConnected) {
            if (!castManager.state.value.isPlaying) scope.launch { castManager.play() }
            return
        }
        invalidatePersistedRestore()
        desiredPlayback.value = true
        videoSeekTimeoutJob?.cancel()
        audioPausedForVideo = false
        if (retryPendingTrack()) return
        player.setPlaying(true)
        if (isVideoActive) {
            videoPlayer.resume()
        } else if (isVideoAvailable) {
            startVideo()
        }
        persistPlaybackState()
    }

    private fun pauseInternal() {
        if (castManager.state.value.isConnected) {
            if (castManager.state.value.isPlaying) scope.launch { castManager.pause() }
            return
        }
        invalidatePersistedRestore()
        desiredPlayback.value = false
        videoSeekTimeoutJob?.cancel()
        audioPausedForVideo = false
        player.setPlaying(false)
        if (isVideoActive) videoPlayer.pause()
        persistPlaybackState()
    }

    private fun retryPendingTrack(): Boolean {
        val track = currentTrack ?: return false
        if (
            player.loadFailure.value == null &&
            (player.currentPlaybackInstanceId != 0L || player.currentPlaybackResource.value != null)
        ) {
            return false
        }
        playTrackInternal(track, emptyList())
        return true
    }

    private fun cancelCrossfadeForManualAction() {
        crossfadeJob?.cancel()
        player.cancelNext()
        cancelCrossfadeState()
        pendingEOFDuringCrossfade = false
    }

    fun seekRelative(deltaMs: Long) {
        val newPos =
            (playbackPosition.value + deltaMs)
                .coerceIn(0, playbackDuration.value)
        seekToPosition(newPos)
    }

    fun seekToPosition(positionMs: Long) {
        if (deviceConnect.intercept(DcPlaybackCommand(DcPlaybackAction.SEEK, positionMs = positionMs))) return
        if (isListenTogetherGuest()) return
        val dur = playbackDuration.value
        val targetMs = if (dur > 0) positionMs.coerceIn(0, dur) else positionMs.coerceAtLeast(0)
        ListenTogetherState.listenTogetherManager.sendSeek(targetMs)
        seekToPositionInternal(targetMs)
    }

    fun seekToPositionInternal(positionMs: Long) {
        if (castManager.state.value.isConnected) {
            scope.launch { castManager.seekTo(positionMs) }
            return
        }
        cancelCrossfadeForManualAction()
        invalidatePersistedRestore()
        val dur = player.duration.value
        val targetMs = if (dur > 0) positionMs.coerceIn(0, dur) else positionMs.coerceAtLeast(0)
        player.seekTo(targetMs)
        if (isVideoActive) {
            isVideoResolving = true
            videoSeekTimeoutJob?.cancel()
            if (isPlaying && !videoPlayer.hasOwnAudio) {
                audioPausedForVideo = true
                player.pause()
                videoSeekTimeoutJob =
                    scope.launch {
                        delay(2500L)
                        if (audioPausedForVideo) {
                            audioPausedForVideo = false
                            isVideoResolving = false
                            player.resume()
                        }
                    }
            }
            videoPlayer.seekTo(targetMs)
        }
        persistPlaybackState()
    }

    fun seekTo(fraction: Float) {
        if (!fraction.isFinite()) return
        if (deviceConnect.intercept(
                DcPlaybackCommand(
                    DcPlaybackAction.SEEK,
                    positionMs =
                        (
                            fraction.coerceIn(0f, 1f) *
                                playbackDuration.value
                        ).toLong(),
                ),
            )
        ) {
            return
        }
        // Guests in Listen Together cannot control playback (except during sync)
        if (isListenTogetherGuest()) return

        if (castManager.state.value.isConnected) {
            scope.launch { castManager.seekTo((fraction.coerceIn(0f, 1f) * playbackDuration.value).toLong()) }
            return
        }
        cancelCrossfadeForManualAction()
        invalidatePersistedRestore()
        val dur = player.duration.value
        if (dur > 0) {
            val positionMs = (fraction * dur).toLong()
            // Send seek to guests if we're the host
            ListenTogetherState.listenTogetherManager.sendSeek(positionMs)
        }
        seekToInternal(fraction)
        persistPlaybackState()
    }

    /**
     * Internal method to seek without guest checks.
     * Used by ListenTogetherManager for sync operations.
     */
    internal fun seekToInternal(fraction: Float) {
        val dur = playbackDuration.value
        if (dur > 0) {
            val targetMs = (fraction * dur).toLong()
            seekToPositionInternal(targetMs)
        }
    }

    fun resetPlaybackTimeTracking(songId: String) {
        currentPlaybackSongId = songId
        currentPlaybackSong = currentTrack?.takeIf { it.id == songId }
        playbackStartTimeMs = 0L
        accumulatedPlayTimeMs = 0L
        isCurrentlyPlaying = false
    }

    internal fun resetPlaybackTimeTracking(song: SongItem?) {
        currentPlaybackSongId = song?.id
        currentPlaybackSong = song
        playbackStartTimeMs = 0L
        accumulatedPlayTimeMs = 0L
        isCurrentlyPlaying = false
    }

    private fun scheduleAutomaticCache(
        song: SongItem,
        resource: PlaybackResource,
    ) {
        automaticCacheJob?.cancel()
        if (
            !automaticCacheAllowedForCurrentTrack ||
            !Settings.shared.songCacheEnabled ||
            resource.isSabr ||
            Settings.shared.devtoolsPlaybackClient != PlaybackClientCatalog.AUTOMATIC_ID
        ) {
            return
        }
        val mvId = resource.musicVideoId
        val targetSong =
            if (mvId != null && mvId != song.id) {
                song.copy(id = mvId)
            } else {
                song
            }
        automaticCacheJob =
            scope.launch {
                delay(10_000.milliseconds)
                if (currentTrack?.id == song.id && player.isPlaying.value) {
                    SongCacheManager.cacheSong(targetSong, resource)
                }
            }
    }

    private suspend fun recordPreviousSong(
        song: SongItem?,
        playTimeMs: Long,
    ) {
        val playedSong = song ?: return
        val minDurationMs = (Settings.shared.historyDuration * 1000).toLong()
        if (!externalReportingEnabled || playTimeMs < minDurationMs || Settings.shared.pauseListenHistory) return
        Logger.i(REPORTING_TAG, "local-history attempt")
        try {
            withContext(Dispatchers.IO) {
                HistoryRepository.recordPlay(playedSong)
            }
            Logger.i(REPORTING_TAG, "local-history outcome=success")
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Logger.w(REPORTING_TAG, "local-history outcome=failure type=${error::class.simpleName}")
            throw error
        }
    }

    private fun isSongBlocked(songId: String): Boolean = BlockedContent.isSongBlocked(songId)

    private fun forcedPlaybackClientId(): String? =
        Settings.shared.devtoolsPlaybackClient
            .takeUnless { it == PlaybackClientCatalog.AUTOMATIC_ID }
            ?.takeIf(PlaybackClientCatalog::isDevtoolsOverrideAllowed)

    private fun isSongBlocked(song: SongItem): Boolean = BlockedContent.isBlocked(song)

    private fun autoSkipBlockedSong(songId: String) {
        val currentIsBlocked = currentTrack?.id == songId && currentTrack?.let(::isSongBlocked) == true
        if (!currentIsBlocked && !isSongBlocked(songId)) return
        if (lastBlockedAutoSkipSongId == songId) return
        lastBlockedAutoSkipSongId = songId

        if (deviceConnect.isActive) {
            if (deviceConnect.canControl) {
                removeQueueItems(
                    queue.items.value.indices
                        .filter { queue.items.value[it].id == songId }
                        .toSet(),
                )
            } else {
                player.pause()
                deviceConnectReady = false
            }
            return
        }

        scope.launch {
            queue.removeSongs(setOf(songId), keepCurrent = false)
            queueChanged()
            skipNext(fromEOF = true)
        }
    }
}

internal fun shouldRecoverStalledVideo(
    isVideoActive: Boolean,
    isAudioPlaying: Boolean,
    isVideoResolving: Boolean,
    recoveryActive: Boolean,
    lastVideoFrameMs: Long,
    nowMs: Long,
    timeoutMs: Long,
): Boolean =
    lastVideoFrameMs > 0L &&
        nowMs - lastVideoFrameMs > timeoutMs &&
        isVideoActive &&
        isAudioPlaying &&
        !isVideoResolving &&
        !recoveryActive
