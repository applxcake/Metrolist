package com.metrolist.android.playback

import androidx.compose.runtime.snapshotFlow
import androidx.media3.common.Player
import com.metrolist.android.deviceconnect.AndroidDeviceConnect
import com.metrolist.android.listentogether.AndroidListenTogetherManager
import com.metrolist.android.playback.automix.AndroidTrackIntroDecoder
import com.metrolist.android.playback.automix.AutomixCoordinator
import com.metrolist.android.playback.automix.SmartSilenceDetector
import com.metrolist.android.playback.automix.TrackTransitionMetadata
import com.metrolist.android.playback.automix.TransitionTier
import com.metrolist.shared.api.musicvideo.MusicVideoResolver
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.canSwitchToAudioTrack
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.playback.PlaybackCrossfadeController
import com.metrolist.shared.playback.SleepTimerController
import com.metrolist.shared.playback.automix.BeatAnalysis
import com.metrolist.shared.playback.automix.PureKotlinBeatTracker
import com.metrolist.shared.playback.hasReachedPlaybackCacheThreshold
import com.metrolist.shared.playback.playbackCrossfadeDurationMs
import com.metrolist.shared.playback.playbackCrossfadeGains
import com.metrolist.shared.playback.playbackCrossfadeProgress
import com.metrolist.shared.settings.BlockedContent
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.state.SongMetadataState
import com.metrolist.shared.youtube.playback.AndroidContextProvider
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import kotlin.time.Duration.Companion.milliseconds

internal class AndroidQueueTransitions(
    private val player: AndroidPlaybackPlayer,
    private val scope: CoroutineScope,
    private val audioCacheManager: AudioCacheManager,
    private val musicVideoResolver: MusicVideoResolver,
    private val queue: AndroidQueueCoordinator,
    private val database: MusicDatabase,
    private val fetchPlaybackResource: suspend (SongItem, Boolean) -> PlaybackResource?,
    private val onPreloadFailure: suspend (PlaybackResource, SongItem, Boolean, Throwable) -> Unit,
    private val onAdvance: suspend () -> Unit,
) {
    companion object {
        private const val TAG = "MusicService"
    }

    private var nextTrackPreloadJob: Job? = null
    private var nextTrackPreloadToken: AndroidPlaybackPlayer.PlaybackPreloadToken? = null
    private val nextTrackPreloadResourceState = MutableStateFlow<PlaybackResource?>(null)
    private var nextTrackPreloadResource: PlaybackResource?
        get() = nextTrackPreloadResourceState.value
        set(value) {
            nextTrackPreloadResourceState.value = value
        }
    private var nextTrackPreloadSong: SongItem? = null
    private var nextTrackPreloadSourceSong: SongItem? = null
    private var nextTrackPreloadExpectedInstanceId = 0L
    private var nextTrackPreloadAttempt: NextTrackPreloadAttempt? = null
    private var nextTrackPreloadAnalysis: BeatAnalysis? = null
    private val nextTrackPreloadInvalidation = MutableStateFlow(0L)
    private var crossfadeJob: Job? = null
    var isCrossfading = false
        private set
    private val crossfadeCompletionGuard = CrossfadeCompletionGuard()
    private val crossfadeController = PlaybackCrossfadeController<SongItem>()
    val crossfadeState: StateFlow<AndroidCrossfadeState?> = crossfadeController.state
    private val queuePreCacheScheduler = QueuePreCacheScheduler(scope)
    private val deferredSabrCacheSongs = linkedMapOf<String, SongItem>()
    private val pendingAutomaticCacheSongs = linkedMapOf<String, SongItem>()

    fun observe(sleepTimer: SleepTimerController) {
        scope.launch {
            nextTrackPreloadTriggers(
                playbackPosition = player.currentPosition,
                currentMediaItemIndex = player.currentMediaItemIndex,
                songQueue = player.songQueue,
                repeatMode = queue.repeatMode,
                invalidation = nextTrackPreloadInvalidation,
                currentPlaybackInstanceId = { player.currentPlaybackInstanceId },
                hasMore = { queue.playlistPage?.hasMore == true },
                stopAfterCurrentSong = { sleepTimer.isStopAfterCurrentSong },
                isPreloadedTargetActive = { instanceId, nextVideoId ->
                    val token = nextTrackPreloadToken
                    token != null && token.queueSongId == nextVideoId &&
                        nextTrackPreloadExpectedInstanceId == instanceId &&
                        player.isPreloadedPlaybackActive(token)
                },
            ).collectLatest { trigger ->
                if (trigger.shouldPreload && trigger.nextVideoId != null) {
                    if (!trigger.hasValidPreload) {
                        if (nextTrackPreloadToken != null) cancelNextTrackPreload(resetAttempt = false)
                        delay(NEXT_TRACK_PRELOAD_SETTLE_DELAY_MS.milliseconds)
                        scheduleNextTrackPreload(trigger)
                    }
                } else if (nextTrackPreloadToken != null || nextTrackPreloadJob?.isActive == true) {
                    cancelNextTrackPreload()
                }
            }
        }

        scope.launch {
            combine(
                player.currentPosition,
                player.duration,
                player.isPlaying,
            ) { position, duration, isPlaying ->
                Triple(position, duration, isPlaying)
            }.collect { (position, duration, isPlaying) ->
                val songs = player.songQueue.value
                val next =
                    nextQueuedIndex(
                        songs.size,
                        player.currentMediaItemIndex.value,
                        queue.repeatMode.value,
                        queue.playlistPage?.hasMore == true,
                    )?.let(songs::getOrNull)
                        ?: return@collect
                val current = player.currentSong.value
                val isGapless =
                    Settings.shared.crossfadeGapless &&
                        current?.album != null &&
                        next.album != null &&
                        current.album == next.album
                val automixEnabled = Settings.shared.automixEnabled
                val crossfadeDurationMs =
                    playbackCrossfadeDurationMs(
                        enabled = Settings.shared.crossfadeEnabled || automixEnabled,
                        preserveSameAlbumGapless = Settings.shared.crossfadeGapless,
                        sameAlbum = isGapless,
                        configuredDurationMs = (Settings.shared.crossfadeDuration * 1_000f).toLong().coerceAtLeast(1_000L),
                        outgoingDurationMs = duration,
                        incomingDurationMs = next.duration?.times(1_000L) ?: duration,
                    )
                if (
                    shouldStartAndroidCrossfade(
                        playbackPositionMs = position,
                        durationMs = duration,
                        crossfadeDurationMs = crossfadeDurationMs,
                        isPlaying = isPlaying,
                        crossfadeEnabled = Settings.shared.crossfadeEnabled,
                        isCrossfading = isCrossfading,
                        repeatMode = queue.repeatMode.value,
                        isGapless = isGapless,
                        stopAfterCurrentSong = sleepTimer.isStopAfterCurrentSong,
                        automixEnabled = automixEnabled,
                    )
                ) {
                    startAndroidCrossfade()
                }
            }
        }

        scope.launch {
            combine(
                player.currentMediaItemIndex,
                player.songQueue,
                player.currentPlaybackResource,
                player.playbackStateFlow,
                nextTrackPreloadResourceState,
            ) { currentIndex, queue, resource, playbackState, preloaded ->
                val currentSongId = queue.getOrNull(currentIndex)?.id
                val targetIds = upcomingPreCacheTracks(queue, currentIndex, QUEUE_PRE_CACHE_LIMIT).map { it.id }
                listOf(resource?.videoId, currentSongId, targetIds, playbackState, preloaded?.videoId)
            }.combine(queue.repeatMode) { targets, repeat -> targets to repeat }
                .distinctUntilChanged()
                .collect { scheduleQueuePreCache(queue.queueSessionId) }
        }

        scope.launch {
            combine(player.currentPosition, player.duration, player.isPlaying) { position, duration, playing ->
                playing && hasReachedPlaybackCacheThreshold(position, duration)
            }.distinctUntilChanged().collect { scheduleQueuePreCache(queue.queueSessionId) }
        }

        scope.launch {
            snapshotFlow { Settings.shared.videoViewerVisible }
                .distinctUntilChanged()
                .collect { cancelNextTrackPreload() }
        }

        scope.launch {
            snapshotFlow { Pair(Settings.shared.autoLoadMore, Settings.shared.maxSongCacheSize) }
                .distinctUntilChanged()
                .collect { (autoLoad, cacheSize) ->
                    if (!autoLoad || cacheSize == 0) {
                        deferredSabrCacheSongs.clear()
                        pendingAutomaticCacheSongs.clear()
                        cancelSongCache()
                    } else {
                        scheduleQueuePreCache(queue.queueSessionId)
                    }
                }
        }
    }

    fun scheduleNextTrackPreload(trigger: NextTrackPreloadTrigger) {
        if (trigger.invalidationGeneration != nextTrackPreloadInvalidation.value) return
        if (AndroidDeviceConnect.manager.remote.isActive || AndroidListenTogetherManager.isGuestPlaybackLocked) return
        val nextVideoId = trigger.nextVideoId ?: return
        val preloadToken = nextTrackPreloadToken
        if (
            preloadToken?.queueSongId == trigger.nextVideoId &&
            nextTrackPreloadExpectedInstanceId == trigger.currentPlaybackInstanceId &&
            player.isPreloadedPlaybackActive(preloadToken)
        ) {
            return
        }
        val sessionId = queue.queueSessionId
        val currentVideoId = player.currentPlaybackResource.value?.videoId ?: return
        val nextSong =
            player.songQueue.value
                .getOrNull(player.currentMediaItemIndex.value + 1)
                ?.takeIf { it.id == trigger.nextVideoId } ?: return
        val sourceSong = SongMetadataState.apply(nextSong)
        val wantNextVideo =
            shouldRequestQueueVideo(
                isVideoSong = nextSong.isVideoSong,
                isVideoModeActive = Settings.shared.videoViewerVisible,
                isLocal = nextSong.isLocal || nextSong.id.startsWith("local_"),
                isPodcast = nextSong.isPodcast,
                videoPlaybackEnabled = Settings.shared.musicVideoPlaybackEnabled,
            )
        val attempt = NextTrackPreloadAttempt(trigger.currentPlaybackInstanceId, nextSong.id, wantNextVideo)
        if (nextTrackPreloadAttempt == attempt) return
        cancelNextTrackPreload(resetAttempt = false)
        nextTrackPreloadAttempt = attempt
        nextTrackPreloadJob =
            scope.launch {
                queuePreCacheScheduler.prepare preparation@{
                    if (!isCurrentPreloadTarget(sessionId, trigger, currentVideoId, nextSong, wantNextVideo)) return@preparation
                    val cachedAudio =
                        if (!wantNextVideo && nextSong.canSwitchToAudioTrack) {
                            audioCacheManager.getCachedPlaybackResource(sourceSong)
                        } else {
                            null
                        }
                    val selection =
                        resolveAndroidAudioTrackSelection(
                            sourceSong = sourceSong,
                            positionMs = 0L,
                            wantVideo = wantNextVideo,
                            cachedAudio = cachedAudio,
                            allowCounterpartLookup =
                                !AndroidDeviceConnect.manager.remote.isActive &&
                                    !AndroidListenTogetherManager.isGuestPlaybackLocked,
                            isCounterpartAllowed = { !BlockedContent.isBlocked(it) },
                            resolveMusicTrack = musicVideoResolver::resolveMusicTrack,
                        )
                    var playbackSong = selection.song
                    var playbackPositionMs = selection.positionMs
                    var resource = cachedAudio ?: fetchPlaybackResource(playbackSong, wantNextVideo)
                    if (resource == null && playbackSong.id != nextSong.id) {
                        playbackSong = sourceSong
                        playbackPositionMs = 0L
                        resource = fetchPlaybackResource(playbackSong, wantNextVideo)
                    }
                    if (resource == null || !isCurrentPreloadTarget(sessionId, trigger, currentVideoId, nextSong, wantNextVideo)) {
                        return@preparation
                    }
                    var token =
                        withContext(Dispatchers.IO) {
                            player.prepareNextTrack(
                                resource = resource,
                                expectedCurrentPlaybackInstanceId = trigger.currentPlaybackInstanceId,
                                expectedCurrentVideoId = currentVideoId,
                                startPaused = true,
                                queueSongId = nextSong.id,
                                positionMs = playbackPositionMs,
                                onFailure = preloadFailureHandler(resource, playbackSong, wantNextVideo),
                            )
                        }
                    if (token == null && playbackSong.id != nextSong.id) {
                        playbackSong = sourceSong
                        playbackPositionMs = 0L
                        resource = fetchPlaybackResource(playbackSong, wantNextVideo) ?: return@preparation
                        token =
                            withContext(Dispatchers.IO) {
                                player.prepareNextTrack(
                                    resource = resource,
                                    expectedCurrentPlaybackInstanceId = trigger.currentPlaybackInstanceId,
                                    expectedCurrentVideoId = currentVideoId,
                                    startPaused = true,
                                    queueSongId = nextSong.id,
                                    positionMs = playbackPositionMs,
                                    onFailure = preloadFailureHandler(resource, playbackSong, wantNextVideo),
                                )
                            }
                    }
                    val preparedToken = token ?: return@preparation
                    if (!isCurrentPreloadTarget(sessionId, trigger, currentVideoId, nextSong, wantNextVideo)) {
                        if (player.isPreloadedPlaybackActive(preparedToken)) player.cancelNext()
                        return@preparation
                    }
                    nextTrackPreloadToken = preparedToken
                    nextTrackPreloadResource = resource
                    nextTrackPreloadSong = playbackSong
                    nextTrackPreloadSourceSong = sourceSong
                    nextTrackPreloadExpectedInstanceId = trigger.currentPlaybackInstanceId
                }
            }
    }

    private fun preloadFailureHandler(
        resource: PlaybackResource,
        song: SongItem,
        wantVideo: Boolean,
    ): (Throwable) -> Unit =
        { error ->
            scope.launch(Dispatchers.IO) { onPreloadFailure(resource, song, wantVideo, error) }
        }

    fun cancelNextTrackPreload(resetAttempt: Boolean = true) {
        nextTrackPreloadJob?.cancel()
        nextTrackPreloadJob = null
        nextTrackPreloadToken = null
        nextTrackPreloadResource = null
        nextTrackPreloadSong = null
        nextTrackPreloadSourceSong = null
        nextTrackPreloadExpectedInstanceId = 0L
        if (resetAttempt) {
            nextTrackPreloadAttempt = null
            nextTrackPreloadInvalidation.value++
        }
        player.cancelNext()
    }

    fun startAndroidCrossfade() {
        if (AndroidDeviceConnect.manager.remote.isActive || AndroidListenTogetherManager.isGuestPlaybackLocked) return
        if (isCrossfading) return
        if (nextTrackPreloadToken == null && nextTrackPreloadJob?.isActive == true) {
            Timber.tag(TAG).d("Automix: Preload job in flight, waiting before starting transition")
            scope.launch {
                nextTrackPreloadJob?.join()
                startAndroidCrossfade()
            }
            return
        }

        val expectedInstanceId = player.currentPlaybackInstanceId
        val songs = player.songQueue.value
        val currentIndex = player.currentMediaItemIndex.value
        val nextSong =
            nextTrackPreloadSong ?: nextQueuedIndex(
                songs.size,
                currentIndex,
                queue.repeatMode.value,
                queue.playlistPage?.hasMore == true,
            )?.let(songs::getOrNull) ?: run {
                Timber.tag(TAG).w("Automix: Cannot start transition, nextSong is null")
                return
            }

        isCrossfading = true
        crossfadeCompletionGuard.arm(expectedInstanceId)
        crossfadeJob?.cancel()
        crossfadeJob =
            scope.launch {
                var token = nextTrackPreloadToken
                var resource = nextTrackPreloadResource
                if (token == null || resource == null || !player.isPreloadedPlaybackActive(token)) {
                    Timber.tag(TAG).d("Automix: Preparing next track on demand for transition: %s", nextSong.title)
                    val sourceSong = SongMetadataState.apply(nextSong)
                    val wantNextVideo =
                        shouldRequestQueueVideo(
                            isVideoSong = nextSong.isVideoSong,
                            isVideoModeActive = Settings.shared.videoViewerVisible,
                            isLocal = nextSong.isLocal || nextSong.id.startsWith("local_"),
                            isPodcast = nextSong.isPodcast,
                            videoPlaybackEnabled = Settings.shared.musicVideoPlaybackEnabled,
                        )
                    val cachedAudio =
                        if (!wantNextVideo && nextSong.canSwitchToAudioTrack) {
                            audioCacheManager.getCachedPlaybackResource(sourceSong)
                        } else {
                            null
                        }
                    val currentVideoId = player.currentPlaybackResource.value?.videoId
                    val selection =
                        resolveAndroidAudioTrackSelection(
                            sourceSong = sourceSong,
                            positionMs = 0L,
                            wantVideo = wantNextVideo,
                            cachedAudio = cachedAudio,
                            allowCounterpartLookup =
                                !AndroidDeviceConnect.manager.remote.isActive &&
                                    !AndroidListenTogetherManager.isGuestPlaybackLocked,
                            isCounterpartAllowed = { !BlockedContent.isBlocked(it) },
                            resolveMusicTrack = musicVideoResolver::resolveMusicTrack,
                        )
                    var playbackSong = selection.song
                    var playbackPositionMs = selection.positionMs
                    resource = cachedAudio ?: fetchPlaybackResource(playbackSong, wantNextVideo)
                    if (resource == null && playbackSong.id != nextSong.id) {
                        playbackSong = sourceSong
                        playbackPositionMs = 0L
                        resource = fetchPlaybackResource(playbackSong, wantNextVideo)
                    }
                    if (resource == null) {
                        Timber.tag(TAG).w("Automix: Failed to fetch resource on demand")
                        isCrossfading = false
                        crossfadeCompletionGuard.clear()
                        return@launch
                    }
                    token =
                        withContext(Dispatchers.IO) {
                            player.prepareNextTrack(
                                resource = resource,
                                expectedCurrentPlaybackInstanceId = expectedInstanceId,
                                expectedCurrentVideoId = currentVideoId,
                                startPaused = true,
                                queueSongId = nextSong.id,
                                positionMs = playbackPositionMs,
                                onFailure = preloadFailureHandler(resource, playbackSong, wantNextVideo),
                            )
                        }
                    if (token == null) {
                        Timber.tag(TAG).w("Automix: Failed to prepare next track on demand")
                        isCrossfading = false
                        crossfadeCompletionGuard.clear()
                        return@launch
                    }
                    nextTrackPreloadToken = token
                    nextTrackPreloadResource = resource
                    nextTrackPreloadSong = playbackSong
                    nextTrackPreloadSourceSong = sourceSong
                    nextTrackPreloadExpectedInstanceId = expectedInstanceId
                }
                val pcmA = player.activeAutomixTap()?.getCapturedPcm() ?: ShortArray(0)
                val analysisA = if (pcmA.isNotEmpty()) PureKotlinBeatTracker.analyze(pcmA) else BeatAnalysis(0f, 0f, 0L)
                val pcmB = player.nextAutomixTap()?.getCapturedPcm() ?: ShortArray(0)
                val analysisB = if (pcmB.isNotEmpty()) PureKotlinBeatTracker.analyze(pcmB) else BeatAnalysis(0f, 0f, 0L)

                val rawLyrics = database.dao().cachedLyrics(nextSong.id)?.lyrics
                val firstLyricMs = extractFirstLyricTimestampMs(rawLyrics)
                val configuredFadeMs = (Settings.shared.crossfadeDuration * 1_000f).toLong().coerceAtLeast(1_000L)
                val plan =
                    AutomixCoordinator.planTransition(
                        trackerA = analysisA,
                        trackerB = analysisB,
                        trackBMetadata = TrackTransitionMetadata(firstLyricTimestampMs = firstLyricMs),
                        configuredDurationMs = configuredFadeMs,
                    )

                Timber.tag(TAG).i(
                    "Automix: Starting transition to '%s' (Tier=%s, overlap=%dms, tempoRatio=%.3f, analysisA=(BPM=%.1f, conf=%.2f), analysisB=(BPM=%.1f, conf=%.2f), firstLyricMs=%s)",
                    nextSong.title,
                    plan.tier,
                    plan.overlapDurationMs,
                    plan.tempoRatio,
                    analysisA.bpm,
                    analysisA.confidence,
                    analysisB.bpm,
                    analysisB.confidence,
                    firstLyricMs,
                )

                if (!player.startNextPlayback()) {
                    Timber.tag(TAG).w("Automix: startNextPlayback() failed!")
                    val advanceAfterAbort = crossfadeCompletionGuard.takeConsumedCompletion()
                    crossfadeCompletionGuard.clear()
                    cancelNextTrackPreload(resetAttempt = false)
                    isCrossfading = false
                    if (advanceAfterAbort) onAdvance()
                    return@launch
                }

                crossfadeController.start(nextSong)

                when (plan.tier) {
                    TransitionTier.DROP_CUT -> {
                        Timber.tag(TAG).i("Automix: Executing DROP_CUT on downbeat")
                        player.setNextPlaybackSpeed(1.0f)
                        player.setNextVolume(100f)
                        val steps = 5
                        for (i in 0..steps) {
                            val p = i.toFloat() / steps
                            val gain = AutomixCoordinator.calculateHannDropCutGain(p)
                            player.setTransitionVolume(gain * 100f)
                            delay(1.milliseconds)
                        }
                        player.setTransitionVolume(0f)
                    }

                    TransitionTier.BEATMIX -> {
                        Timber
                            .tag(
                                TAG,
                            ).i("Automix: Executing BEATMIX duration=%dms tempoRatio=%.3f", plan.overlapDurationMs, plan.tempoRatio)
                        player.setNextPlaybackSpeed(plan.tempoRatio)
                        player.activeAutomixEq()?.startLpfSweep(
                            fromHz = 20000f,
                            toHz = 300f,
                            targetGain = 0.7f,
                            durationMs = plan.overlapDurationMs,
                        )
                        val totalDurationMs = plan.overlapDurationMs.coerceAtLeast(1000L)
                        val startTimeMs = System.currentTimeMillis()
                        var bassKilled = false
                        while (isActive) {
                            if (AndroidDeviceConnect.manager.remote.isActive || AndroidListenTogetherManager.isGuestPlaybackLocked) {
                                cancelAndroidCrossfade()
                                cancelNextTrackPreload()
                                return@launch
                            }
                            if (!player.isPreloadedPlaybackActive(token)) {
                                val advanceAfterAbort = crossfadeCompletionGuard.takeConsumedCompletion()
                                player.setTransitionVolume(100f)
                                crossfadeController.cancel()
                                crossfadeCompletionGuard.clear()
                                cancelNextTrackPreload()
                                isCrossfading = false
                                crossfadeJob = null
                                if (advanceAfterAbort) onAdvance()
                                return@launch
                            }
                            val elapsed = System.currentTimeMillis() - startTimeMs
                            val progress = (elapsed.toFloat() / totalDurationMs).coerceIn(0f, 1f)
                            val (gainA, gainB) = AutomixCoordinator.calculateEqualPowerGains(progress)
                            player.setTransitionVolume(gainA * 100f)
                            player.setNextVolume(gainB * 100f)
                            crossfadeController.update(progress)
                            if (progress >= 0.5f && !bassKilled) {
                                bassKilled = true
                                player.activeAutomixEq()?.setBassKill(true)
                                player.nextAutomixEq()?.setBypass()
                            }
                            if (progress >= 1f) break
                            delay(CROSSFADE_UPDATE_INTERVAL_MS.milliseconds)
                        }
                        player.activeAutomixEq()?.setBassKill(true)
                        player.nextAutomixEq()?.setBypass()
                    }

                    TransitionTier.SMART_TRUNCATION -> {
                        Timber.tag(TAG).i("Automix: Executing SMART_TRUNCATION duration=%dms", plan.overlapDurationMs)
                        player.setNextPlaybackSpeed(1.0f)
                        val detector = SmartSilenceDetector()
                        val totalDurationMs = plan.overlapDurationMs.coerceAtLeast(1000L)
                        val startTimeMs = System.currentTimeMillis()
                        while (isActive) {
                            if (AndroidDeviceConnect.manager.remote.isActive || AndroidListenTogetherManager.isGuestPlaybackLocked) {
                                cancelAndroidCrossfade()
                                cancelNextTrackPreload()
                                return@launch
                            }
                            if (!player.isPreloadedPlaybackActive(token)) {
                                val advanceAfterAbort = crossfadeCompletionGuard.takeConsumedCompletion()
                                player.setTransitionVolume(100f)
                                crossfadeController.cancel()
                                crossfadeCompletionGuard.clear()
                                cancelNextTrackPreload()
                                isCrossfading = false
                                crossfadeJob = null
                                if (advanceAfterAbort) onAdvance()
                                return@launch
                            }
                            val pcm = player.activeAutomixTap()?.getCapturedPcm() ?: ShortArray(0)
                            val remaining = player.duration.value - player.getRealtimePositionMs()
                            detector.processChunk(pcm, remainingTrackTimeMs = remaining)

                            val elapsed = System.currentTimeMillis() - startTimeMs
                            val progress = (elapsed.toFloat() / totalDurationMs).coerceIn(0f, 1f)
                            val (gainA, gainB) = AutomixCoordinator.calculateEqualPowerGains(progress)
                            player.setTransitionVolume(gainA * 100f)
                            player.setNextVolume(gainB * 100f)
                            crossfadeController.update(progress)
                            if (progress >= 1f || (detector.isDecayed && progress >= 0.25f)) {
                                if (detector.isDecayed) {
                                    Timber.tag(TAG).i("Automix: Truncating silence tail at progress=%.2f", progress)
                                }
                                break
                            }
                            delay(CROSSFADE_UPDATE_INTERVAL_MS.milliseconds)
                        }
                    }
                }

                player.setTransitionVolume(0f)
                player.setNextVolume(100f)
                crossfadeController.complete()
                var advanceAfterAbort = false
                if (
                    expectedInstanceId == player.currentPlaybackInstanceId &&
                    player.swapToPreloadedQueueNext(token, resource, preloadedQueueSongForPromotion())
                ) {
                    Timber.tag(TAG).i("Automix: Successfully swapped to Deck B")
                    crossfadeCompletionGuard.discardConsumedCompletion()
                    nextTrackPreloadJob = null
                    nextTrackPreloadToken = null
                    nextTrackPreloadResource = null
                    nextTrackPreloadSong = null
                    nextTrackPreloadSourceSong = null
                    nextTrackPreloadExpectedInstanceId = 0L
                    nextTrackPreloadAttempt = null
                } else {
                    Timber.tag(TAG).w("Automix: Swap failed, aborting transition")
                    crossfadeController.cancel()
                    advanceAfterAbort = crossfadeCompletionGuard.takeConsumedCompletion()
                    player.setTransitionVolume(100f)
                    cancelNextTrackPreload(resetAttempt = false)
                    if (!advanceAfterAbort && expectedInstanceId == player.currentPlaybackInstanceId) player.skipToNext()
                }
                isCrossfading = false
                crossfadeJob = null
                if (advanceAfterAbort) onAdvance()
            }
    }

    fun cancelAndroidCrossfade() {
        crossfadeJob?.cancel()
        crossfadeJob = null
        crossfadeController.cancel()
        crossfadeCompletionGuard.clear()
        player.activeAutomixEq()?.setBypass()
        player.nextAutomixEq()?.setBypass()
        if (isCrossfading) {
            player.setTransitionVolume(100f)
            player.setNextVolume(0f)
        }
        player.cancelNext()
        isCrossfading = false
    }

    fun cancelSongCache() {
        queuePreCacheScheduler.cancel()
    }

    private fun activeSabrCacheIds(): Set<String> =
        activeSabrCacheTargets(
            current = player.currentPlaybackResource.value,
            currentSongId = player.currentSong.value?.id,
            playbackState = player.playbackStateFlow.value,
            preloaded = nextTrackPreloadResource,
            preloadedSongId = nextTrackPreloadToken?.queueSongId,
        )

    fun scheduleQueuePreCache(sessionId: Long) {
        if (!Settings.shared.autoLoadMore || Settings.shared.maxSongCacheSize == 0) {
            deferredSabrCacheSongs.clear()
            cancelSongCache()
            return
        }
        val currentResource = player.currentPlaybackResource.value
        val currentSong = player.currentSong.value
        val automatic =
            automaticCacheTracks(
                currentSong,
                currentResource,
                player.currentPosition.value,
                player.duration.value,
                player.isPlaying.value,
            )
        automatic.forEach { pendingAutomaticCacheSongs[it.id] = it }
        val upcoming =
            upcomingPreCacheTracks(
                player.songQueue.value,
                player.currentMediaItemIndex.value,
                repeatMode = queue.repeatMode.value,
            ).takeIf { it.firstOrNull()?.id == currentResource?.videoId }
                .orEmpty()
        val targets =
            if (queue.repeatMode.value == Player.REPEAT_MODE_ONE) {
                (pendingAutomaticCacheSongs.values + upcoming).distinctBy { it.id }
            } else {
                (deferredSabrCacheSongs.values + pendingAutomaticCacheSongs.values + upcoming).distinctBy { it.id }
            }
        if (targets.isEmpty()) {
            cancelSongCache()
            return
        }
        queuePreCacheScheduler.schedule {
            cacheQueueSequentially(
                targets = targets,
                isCurrent = { sessionId == queue.queueSessionId },
                isCached = { id ->
                    audioCacheManager.isCached(id).also { cached ->
                        if (cached) {
                            deferredSabrCacheSongs.remove(id)
                            pendingAutomaticCacheSongs.remove(id)
                        }
                    }
                },
                cache = { song ->
                    if (!song.isLocal) {
                        cacheWhenSabrReleased(
                            song = song,
                            deferred = deferredSabrCacheSongs,
                            activeIds = ::activeSabrCacheIds,
                            resolve = {
                                player.currentPlaybackResource.value?.takeIf { it.videoId == song.id && !it.isSabr }
                                    ?: nextTrackPreloadResource?.takeIf { it.videoId == song.id && !it.isSabr }
                                    ?: fetchPlaybackResource(song, false)
                            },
                            store = { resource ->
                                audioCacheManager.cacheSong(
                                    song = song,
                                    resource = resource,
                                    playbackInstanceId = player.currentPlaybackInstanceId,
                                    isCurrentSong = song.id == player.currentSong.value?.id,
                                )
                                audioCacheManager.isCached(resource.musicVideoId ?: song.id)
                            },
                        )
                    }
                },
                onFailure = { song, error -> Timber.tag(TAG).w(error, "Failed to cache song in queue: %s", song.id) },
            )
        }
    }

    fun consumeCrossfadeCompletion(completedPlaybackInstanceId: Long?): Boolean =
        crossfadeCompletionGuard.consume(completedPlaybackInstanceId)

    fun consumePreloadedNext(completedPlaybackInstanceId: Long): Boolean {
        val token = nextTrackPreloadToken ?: return false
        val resource = nextTrackPreloadResource ?: return false
        if (nextTrackPreloadExpectedInstanceId != completedPlaybackInstanceId ||
            AndroidDeviceConnect.manager.remote.isActive || AndroidListenTogetherManager.isGuestPlaybackLocked
        ) {
            cancelNextTrackPreload()
            return false
        }
        val swapped = player.swapToPreloadedQueueNext(token, resource, preloadedQueueSongForPromotion())
        nextTrackPreloadJob = null
        nextTrackPreloadToken = null
        nextTrackPreloadResource = null
        nextTrackPreloadSong = null
        nextTrackPreloadSourceSong = null
        nextTrackPreloadExpectedInstanceId = 0L
        nextTrackPreloadAttempt = null
        if (!swapped) player.cancelNext()
        return swapped
    }

    private fun preloadedQueueSongForPromotion(): SongItem? {
        val sourceSong = nextTrackPreloadSourceSong ?: return nextTrackPreloadSong
        val selectedSong = nextTrackPreloadSong ?: return null
        val queueSong =
            player.songQueue.value
                .getOrNull(player.currentMediaItemIndex.value + 1)
                ?.takeIf { it.id == nextTrackPreloadToken?.queueSongId }
                ?.let(SongMetadataState::apply) ?: return selectedSong
        return mergeSelectedQueueSong(selectedSong, sourceSong, queueSong)
    }

    private fun isCurrentPreloadTarget(
        sessionId: Long,
        trigger: NextTrackPreloadTrigger,
        currentVideoId: String,
        nextSong: SongItem,
        wantVideo: Boolean,
    ): Boolean =
        !AndroidDeviceConnect.manager.remote.isActive &&
            !AndroidListenTogetherManager.isGuestPlaybackLocked &&
            sessionId == queue.queueSessionId &&
            trigger.invalidationGeneration == nextTrackPreloadInvalidation.value &&
            player.currentPlaybackInstanceId == trigger.currentPlaybackInstanceId &&
            player.currentPlaybackResource.value?.videoId == currentVideoId &&
            player.songQueue.value
                .getOrNull(player.currentMediaItemIndex.value + 1)
                ?.id == nextSong.id &&
            shouldRequestQueueVideo(
                isVideoSong = nextSong.isVideoSong,
                isVideoModeActive = Settings.shared.videoViewerVisible,
                isLocal = nextSong.isLocal || nextSong.id.startsWith("local_"),
                isPodcast = nextSong.isPodcast,
                videoPlaybackEnabled = Settings.shared.musicVideoPlaybackEnabled,
            ) == wantVideo

    internal data class NextTrackPreloadAttempt(
        val currentPlaybackInstanceId: Long,
        val nextVideoId: String,
        val wantVideo: Boolean,
    )
}

internal suspend fun cacheQueueSequentially(
    targets: List<SongItem>,
    isCurrent: () -> Boolean,
    isCached: suspend (String) -> Boolean,
    cache: suspend (SongItem) -> Unit,
    onFailure: (SongItem, Exception) -> Unit,
) {
    for (song in targets) {
        if (!isCurrent()) return
        try {
            if (!isCached(song.id)) cache(song)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            onFailure(song, error)
        }
    }
}

internal fun extractFirstLyricTimestampMs(rawLyrics: String?): Long? {
    if (rawLyrics.isNullOrBlank()) return null
    val timestampRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?\](.*)""")
    for (line in rawLyrics.lineSequence()) {
        val match = timestampRegex.matchEntire(line.trim()) ?: continue
        val text = match.groupValues[4].trim()
        if (text.isNotBlank() && !text.startsWith("length:", ignoreCase = true) && !text.startsWith("offset:", ignoreCase = true)) {
            val minutes = match.groupValues[1].toLongOrNull() ?: 0L
            val seconds = match.groupValues[2].toLongOrNull() ?: 0L
            val fracStr = match.groupValues[3]
            val millis =
                when (fracStr.length) {
                    1 -> fracStr.toLong() * 100L
                    2 -> fracStr.toLong() * 10L
                    3 -> fracStr.toLong()
                    else -> 0L
                }
            return minutes * 60_000L + seconds * 1_000L + millis
        }
    }
    return null
}
