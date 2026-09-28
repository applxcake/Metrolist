package com.metrolist.android.playback

import androidx.compose.runtime.snapshotFlow
import com.metrolist.android.deviceconnect.AndroidDeviceConnect
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.isPodcast
import com.metrolist.shared.model.isVideoSong
import com.metrolist.shared.playback.SleepTimerController
import com.metrolist.shared.playback.playbackCrossfadeGains
import com.metrolist.shared.playback.playbackCrossfadeProgress
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
    private val queue: AndroidQueueCoordinator,
    private val fetchPlaybackResource: suspend (SongItem, Boolean) -> PlaybackResource?,
    private val onAdvance: suspend () -> Unit,
) {
    companion object {
        private const val TAG = "MusicService"
    }

    private var nextTrackPreloadJob: Job? = null
    private var nextTrackPreloadToken: AndroidPlaybackPlayer.PlaybackPreloadToken? = null
    private var nextTrackPreloadResource: PlaybackResource? = null
    private var nextTrackPreloadExpectedInstanceId = 0L
    private var nextTrackPreloadAttempt: NextTrackPreloadAttempt? = null
    private var crossfadeJob: Job? = null
    var isCrossfading = false
        private set
    private val crossfadeCompletionGuard = CrossfadeCompletionGuard()
    private val crossfadeStateValue = MutableStateFlow<AndroidCrossfadeState?>(null)
    val crossfadeState: StateFlow<AndroidCrossfadeState?> = crossfadeStateValue.asStateFlow()
    private var queuePreCacheJob: Job? = null
    private var queueCacheCurrentSongId: String? = null

    fun observe(sleepTimer: SleepTimerController) {
        scope.launch {
            combine(
                player.currentPosition,
                player.currentMediaItemIndex,
                player.songQueue,
                queue.repeatMode,
            ) { position, currentIndex, queue, repeatMode ->
                val nextVideoId =
                    nextQueuedIndex(
                        queue.size,
                        currentIndex,
                        repeatMode,
                        this@AndroidQueueTransitions.queue.playlistPage?.hasMore == true,
                    )?.let { queue[it].id }
                val preloadToken = nextTrackPreloadToken
                NextTrackPreloadTrigger(
                    currentPlaybackInstanceId = player.currentPlaybackInstanceId,
                    nextVideoId = nextVideoId,
                    shouldPreload =
                        shouldPreloadNextTrack(
                            position,
                            nextVideoId,
                            repeatMode,
                            sleepTimer.isStopAfterCurrentSong,
                        ),
                    hasValidPreload =
                        preloadToken != null &&
                            preloadToken.videoId == nextVideoId &&
                            nextTrackPreloadExpectedInstanceId == player.currentPlaybackInstanceId &&
                            player.isPreloadedPlaybackActive(preloadToken),
                )
            }.distinctUntilChanged()
                .collectLatest { trigger ->
                    if (trigger.shouldPreload && trigger.nextVideoId != null) {
                        if (!trigger.hasValidPreload) {
                            if (nextTrackPreloadToken != null) cancelNextTrackPreload()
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
                val crossfadeDurationMs =
                    (Settings.shared.crossfadeDuration * 1_000f).toLong().coerceAtLeast(1_000L)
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
            ) { currentIndex, queue ->
                val currentSongId = queue.getOrNull(currentIndex)?.id
                val targetIds = upcomingPreCacheTracks(queue, currentIndex, QUEUE_PRE_CACHE_LIMIT).map { it.id }
                Triple(currentIndex, currentSongId, targetIds)
            }.distinctUntilChanged()
                .collect { (_, currentSongId, targetIds) ->
                    if (currentSongId != null && targetIds.isNotEmpty()) {
                        scheduleQueuePreCache(queue.queueSessionId)
                    }
                }
        }

        scope.launch {
            snapshotFlow { Pair(Settings.shared.autoLoadMore, Settings.shared.maxSongCacheSize) }
                .distinctUntilChanged()
                .collect { (autoLoad, cacheSize) ->
                    if (!autoLoad || cacheSize == 0) {
                        cancelSongCache()
                    } else {
                        scheduleQueuePreCache(queue.queueSessionId)
                    }
                }
        }
    }

    fun scheduleNextTrackPreload(trigger: NextTrackPreloadTrigger) {
        if (AndroidDeviceConnect.manager.playbackSync.isActive) return
        val attempt = NextTrackPreloadAttempt(trigger.currentPlaybackInstanceId, trigger.nextVideoId ?: return)
        val preloadToken = nextTrackPreloadToken
        if (
            preloadToken?.videoId == trigger.nextVideoId &&
            nextTrackPreloadExpectedInstanceId == trigger.currentPlaybackInstanceId &&
            player.isPreloadedPlaybackActive(preloadToken)
        ) {
            return
        }
        if (nextTrackPreloadAttempt == attempt) return
        cancelNextTrackPreload(resetAttempt = false)
        nextTrackPreloadAttempt = attempt
        val sessionId = queue.queueSessionId
        val currentVideoId = player.currentPlaybackResource.value?.videoId ?: return
        val nextSong =
            player.songQueue.value
                .getOrNull(player.currentMediaItemIndex.value + 1)
                ?.takeIf { it.id == trigger.nextVideoId } ?: return
        val wantNextVideo =
            shouldRequestQueueVideo(
                isVideoSong = nextSong.isVideoSong,
                isVideoModeActive = Settings.shared.videoViewerVisible,
                isLocal = nextSong.isLocal || nextSong.id.startsWith("local_"),
                isPodcast = nextSong.isPodcast,
            )
        nextTrackPreloadJob =
            scope.launch {
                val resource = fetchPlaybackResource(nextSong, wantNextVideo) ?: return@launch
                if (
                    sessionId != queue.queueSessionId ||
                    player.currentPlaybackInstanceId != trigger.currentPlaybackInstanceId ||
                    player.currentPlaybackResource.value?.videoId != currentVideoId ||
                    player.songQueue.value
                        .getOrNull(player.currentMediaItemIndex.value + 1)
                        ?.id != nextSong.id
                ) {
                    return@launch
                }
                val token =
                    withContext(Dispatchers.IO) {
                        player.prepareNextTrack(
                            resource = resource,
                            expectedCurrentPlaybackInstanceId = trigger.currentPlaybackInstanceId,
                            expectedCurrentVideoId = currentVideoId,
                            startPaused = true,
                        )
                    } ?: return@launch
                if (
                    sessionId != queue.queueSessionId ||
                    player.currentPlaybackInstanceId != trigger.currentPlaybackInstanceId ||
                    player.songQueue.value
                        .getOrNull(player.currentMediaItemIndex.value + 1)
                        ?.id != nextSong.id
                ) {
                    player.cancelNext()
                    return@launch
                }
                nextTrackPreloadToken = token
                nextTrackPreloadResource = resource
                nextTrackPreloadExpectedInstanceId = trigger.currentPlaybackInstanceId
                queuePreCacheJob?.join()
                scheduleQueuePreCache(sessionId)
            }
    }

    fun cancelNextTrackPreload(resetAttempt: Boolean = true) {
        nextTrackPreloadJob?.cancel()
        nextTrackPreloadJob = null
        nextTrackPreloadToken = null
        nextTrackPreloadResource = null
        nextTrackPreloadExpectedInstanceId = 0L
        if (resetAttempt) nextTrackPreloadAttempt = null
        player.cancelNext()
    }

    fun startAndroidCrossfade() {
        val token = nextTrackPreloadToken ?: return
        val resource = nextTrackPreloadResource ?: return
        val expectedInstanceId = nextTrackPreloadExpectedInstanceId
        val nextSong = player.songQueue.value.firstOrNull { it.id == token.videoId } ?: return
        if (expectedInstanceId != player.currentPlaybackInstanceId) return
        isCrossfading = true
        crossfadeCompletionGuard.arm(expectedInstanceId)
        crossfadeJob?.cancel()
        crossfadeJob =
            scope.launch {
                if (!player.startNextPlayback()) {
                    val advanceAfterAbort = crossfadeCompletionGuard.takeConsumedCompletion()
                    crossfadeCompletionGuard.clear()
                    cancelNextTrackPreload(resetAttempt = false)
                    isCrossfading = false
                    if (advanceAfterAbort) onAdvance()
                    return@launch
                }
                val startPositionMs = player.getRealtimePositionMs()
                val endPositionMs = player.duration.value
                var progress = 0f
                crossfadeStateValue.value = AndroidCrossfadeState(nextSong, progress)
                while (isActive) {
                    if (!player.isPreloadedPlaybackActive(token)) {
                        val advanceAfterAbort = crossfadeCompletionGuard.takeConsumedCompletion()
                        player.setTransitionVolume(100f)
                        crossfadeStateValue.value = null
                        crossfadeCompletionGuard.clear()
                        cancelNextTrackPreload()
                        isCrossfading = false
                        crossfadeJob = null
                        if (advanceAfterAbort) onAdvance()
                        return@launch
                    }
                    progress =
                        maxOf(
                            progress,
                            playbackCrossfadeProgress(
                                startPositionMs,
                                endPositionMs,
                                player.getRealtimePositionMs(),
                            ),
                        )
                    val (outgoingGain, incomingGain) = playbackCrossfadeGains(progress)
                    player.setTransitionVolume(outgoingGain * 100f)
                    player.setNextVolume(incomingGain * 100f)
                    crossfadeStateValue.value = AndroidCrossfadeState(nextSong, progress)
                    if (progress >= 1f) break
                    delay(CROSSFADE_UPDATE_INTERVAL_MS.milliseconds)
                }
                player.setTransitionVolume(0f)
                player.setNextVolume(100f)
                crossfadeStateValue.value = AndroidCrossfadeState(nextSong, 1f)
                var advanceAfterAbort = false
                if (
                    expectedInstanceId == player.currentPlaybackInstanceId &&
                    player.swapToPreloadedQueueNext(token, resource)
                ) {
                    crossfadeCompletionGuard.discardConsumedCompletion()
                    nextTrackPreloadJob = null
                    nextTrackPreloadToken = null
                    nextTrackPreloadResource = null
                    nextTrackPreloadExpectedInstanceId = 0L
                    nextTrackPreloadAttempt = null
                } else {
                    advanceAfterAbort = crossfadeCompletionGuard.takeConsumedCompletion()
                    player.setTransitionVolume(100f)
                    cancelNextTrackPreload(resetAttempt = false)
                    if (!advanceAfterAbort && expectedInstanceId == player.currentPlaybackInstanceId) player.skipToNext()
                }
                crossfadeStateValue.value = null
                isCrossfading = false
                crossfadeJob = null
                if (advanceAfterAbort) onAdvance()
            }
    }

    fun cancelAndroidCrossfade() {
        crossfadeJob?.cancel()
        crossfadeJob = null
        crossfadeStateValue.value = null
        crossfadeCompletionGuard.clear()
        if (isCrossfading) {
            player.setTransitionVolume(100f)
            player.setNextVolume(0f)
        }
        player.cancelNext()
        isCrossfading = false
    }

    fun cancelSongCache() {
        queuePreCacheJob?.cancel()
        queuePreCacheJob = null
        queueCacheCurrentSongId = null
    }

    fun scheduleQueuePreCache(sessionId: Long) {
        if (!Settings.shared.autoLoadMore || Settings.shared.maxSongCacheSize == 0) return

        val currentIndex = player.currentMediaItemIndex.value
        val currentQueue = player.songQueue.value
        val currentSongId = currentQueue.getOrNull(currentIndex)?.id ?: player.currentSong.value?.id ?: return
        val currentTrackChanged = currentSongId != queueCacheCurrentSongId

        if (currentTrackChanged) {
            queueCacheCurrentSongId = currentSongId
            queuePreCacheJob?.cancel()
            queuePreCacheJob = null
        } else if (queuePreCacheJob?.isActive == true) {
            return
        }

        queuePreCacheJob =
            scope.launch(Dispatchers.IO) {
                val failedSongIds = mutableSetOf<String>()
                while (isActive && sessionId == queue.queueSessionId) {
                    val queue = player.songQueue.value
                    val index = player.currentMediaItemIndex.value
                    val targets = upcomingPreCacheTracks(queue, index, QUEUE_PRE_CACHE_LIMIT)
                    val nextSong =
                        targets.firstOrNull { song ->
                            song.id !in failedSongIds && !audioCacheManager.isCached(song.id)
                        } ?: break

                    val resource =
                        nextTrackPreloadResource?.takeIf { candidate ->
                            candidate.videoId == nextSong.id
                        }
                    try {
                        audioCacheManager.cacheSong(nextSong, resource)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Timber.tag(TAG).w(e, "Failed to cache song in queue: %s", nextSong.id)
                    }
                    if (!audioCacheManager.isCached(nextSong.id)) {
                        failedSongIds.add(nextSong.id)
                    }
                }
            }
    }

    fun consumeCrossfadeCompletion(completedPlaybackInstanceId: Long?): Boolean =
        crossfadeCompletionGuard.consume(completedPlaybackInstanceId)

    fun consumePreloadedNext(completedPlaybackInstanceId: Long): Boolean {
        val token = nextTrackPreloadToken ?: return false
        val resource = nextTrackPreloadResource ?: return false
        if (nextTrackPreloadExpectedInstanceId != completedPlaybackInstanceId) {
            cancelNextTrackPreload()
            return false
        }
        val swapped = player.swapToPreloadedQueueNext(token, resource)
        nextTrackPreloadJob = null
        nextTrackPreloadToken = null
        nextTrackPreloadResource = null
        nextTrackPreloadExpectedInstanceId = 0L
        nextTrackPreloadAttempt = null
        if (!swapped) player.cancelNext()
        return swapped
    }

    internal data class NextTrackPreloadTrigger(
        val currentPlaybackInstanceId: Long,
        val nextVideoId: String?,
        val shouldPreload: Boolean,
        val hasValidPreload: Boolean,
    )

    internal data class NextTrackPreloadAttempt(
        val currentPlaybackInstanceId: Long,
        val nextVideoId: String,
    )
}
