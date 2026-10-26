package com.metrolist.desktop.state.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicPlayer
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.playback.playbackCrossfadeGains
import com.metrolist.shared.playback.playbackCrossfadeProgress
import com.metrolist.shared.playback.shouldPromotePlaybackCrossfade
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Owns the outgoing/incoming players, EOF suppression and preload tokens for the current playback instance. */
internal class DesktopQueueTransitions(
    private val scope: CoroutineScope,
    private val player: MusicPlayer,
    private val queue: MusicQueue,
    private val video: DesktopVideoLifecycle,
    private val fetch: suspend (SongItem) -> PlaybackResource?,
    private val onSongChanged: (SongItem, PlaybackResource) -> Unit,
    private val onUnconsumedEof: () -> Unit,
) {
    private var crossfadeJob: Job? = null
    var isCrossfading = false
        private set
    private val pendingEofState = MutableStateFlow(false)
    private var pendingEof: Boolean
        get() = pendingEofState.value
        set(value) {
            pendingEofState.value = value
        }
    private var attemptedCrossfade: Pair<Long, Long?>? = null
    private var originalSong: SongItem? = null
    private var originalResource: PlaybackResource? = null
    private var originalInstanceId = 0L
    private var preloadJob: Job? = null
    private var preloadToken: MusicPlayer.PlaybackPreloadToken? = null
    private var preloadSong: SongItem? = null
    private var preloadResource: PlaybackResource? = null
    private var preloadInstanceId = 0L

    fun cancel() {
        crossfadeJob?.cancel()
        preloadJob?.cancel()
        preloadJob = null
        preloadToken = null
        preloadSong = null
        preloadResource = null
        preloadInstanceId = 0L
        player.cancelNext()
        resetCrossfade()
        pendingEof = false
    }

    fun failedOutgoingTrack(
        videoId: String?,
        instanceId: Long,
    ): SongItem? {
        val outgoing = originalSong ?: return null
        if (!isCrossfading || outgoing.id != videoId || originalInstanceId != instanceId) return null
        cancel()
        return outgoing
    }

    fun acceptsEof(instanceId: Long): Boolean =
        (isCrossfading && instanceId == originalInstanceId) || instanceId == player.currentPlaybackInstanceId

    /** Returns true if this EOF was consumed; false delegates normal queue advancement to the caller. */
    fun onEof(instanceId: Long): Boolean {
        if (!acceptsEof(instanceId)) return true
        if (isCrossfading) {
            pendingEof = true
            return true
        }
        val token = preloadToken
        val song = preloadSong
        val resource = preloadResource
        if (token != null && song != null && resource != null && preloadInstanceId == instanceId) {
            preloadToken = null
            preloadSong = null
            preloadResource = null
            preloadJob = null
            player.setNextVolume(100f)
            if (
                player.swapToNext(
                    token,
                    resource,
                    beforeResume = {
                        queue.getNext()
                        player.setCurrentSong(song, resource)
                    },
                )
            ) {
                onSongChanged(song, resource)
                return true
            }
            player.cancelNext()
        }
        return false
    }

    fun nearEnd(
        next: SongItem,
        gapless: Boolean,
    ) {
        if (gapless || !Settings.shared.crossfadeEnabled) preload(next) else crossfade(next)
    }

    private fun crossfade(next: SongItem) {
        val state = queue.state.value
        val target = state.entries.getOrNull(state.currentIndex + 1)?.key
        val attempt = player.currentPlaybackInstanceId to target
        if (attemptedCrossfade == attempt) return
        attemptedCrossfade = attempt
        crossfadeJob?.cancel()
        originalSong = player.currentSong.value
        originalResource = player.currentPlaybackResource.value
        originalInstanceId = player.currentPlaybackInstanceId
        isCrossfading = true
        player.isCrossfading = true
        crossfadeJob =
            scope.launch {
                video.stopVideo()
                val resource =
                    withContext(Dispatchers.IO) { fetch(next) } ?: run {
                        abortCrossfade()
                        return@launch
                    }
                val token =
                    withContext(Dispatchers.IO) {
                        val context = currentCoroutineContext()
                        player.prepareNextTrack(
                            resource,
                            originalInstanceId,
                            originalResource?.videoId,
                            startPaused = true,
                            shouldCommit = { context.isActive },
                        )
                    } ?: run {
                        abortCrossfade()
                        return@launch
                    }
                val startPosition = player.currentPosition.value
                val endPosition = player.duration.value
                var progress = 0f
                var promoted = false
                var incomingStartPosition = 0L
                var progressAtPromotion = 0f
                while (progress < 1f) {
                    if (!isCrossfading) return@launch
                    if (!promoted && player.nextPlayerFailed) {
                        abortCrossfade()
                        return@launch
                    }
                    val sampledPosition = player.currentPosition.value
                    val sampledPlaying = player.isPlaying.value
                    val mediaProgress =
                        if (promoted) {
                            progressAtPromotion +
                                (sampledPosition - incomingStartPosition).coerceAtLeast(0L).toFloat() /
                                (endPosition - startPosition).coerceAtLeast(1L)
                        } else {
                            playbackCrossfadeProgress(startPosition, endPosition, sampledPosition)
                        }
                    progress =
                        nextDesktopCrossfadeProgress(
                            progress,
                            mediaProgress.coerceIn(0f, 1f),
                            sampledPlaying,
                            pendingEof && !promoted,
                        )
                    val (outgoingGain, incomingGain) = playbackCrossfadeGains(progress)
                    if (promoted) {
                        player.setTransitionVolume(incomingGain * 100f)
                    } else {
                        player.setTransitionVolume(outgoingGain * 100f)
                        player.setNextVolume(incomingGain * 100f)
                        if (shouldPromotePlaybackCrossfade(incomingGain)) {
                            player.resumeNextTrack()
                            incomingStartPosition = player.nextPlayerPosition
                            progressAtPromotion = progress
                            promoted =
                                player.swapToNext(
                                    token,
                                    resource,
                                    beforeResume = {
                                        queue.getNext()
                                        player.setCurrentSong(next, resource)
                                    },
                                    initialTransitionGain = incomingGain,
                                )
                            if (!promoted) {
                                player.setTransitionVolume(100f)
                                abortCrossfade()
                                return@launch
                            }
                            onSongChanged(next, resource)
                            originalSong = null
                            originalResource = null
                            originalInstanceId = 0L
                            pendingEof = false
                        }
                    }
                    if (progress < 1f) {
                        combine(
                            player.currentPosition,
                            player.isPlaying,
                            player.playbackStateChanges,
                            pendingEofState,
                        ) { position, playing, _, eof ->
                            position != sampledPosition || playing != sampledPlaying || eof || player.nextPlayerFailed
                        }.first { it }
                    }
                }
                if (!promoted) {
                    abortCrossfade()
                    return@launch
                }
                player.setTransitionVolume(100f)
                player.setNextVolume(0f)
                isCrossfading = false
                player.isCrossfading = false
                originalSong = null
                originalResource = null
                originalInstanceId = 0L
                pendingEof = false
            }
    }

    private fun preload(next: SongItem) {
        val instanceId = player.currentPlaybackInstanceId
        if (preloadInstanceId == instanceId) return
        val videoId = player.currentPlaybackResource.value?.videoId ?: player.currentSong.value?.id
        preloadInstanceId = instanceId
        val job =
            scope.launch(Dispatchers.IO) {
                val resource = fetch(next)
                if (resource == null || player.currentPlaybackInstanceId != instanceId ||
                    player.currentPlaybackResource.value?.videoId != videoId
                ) {
                    return@launch
                }
                val context = currentCoroutineContext()
                val token =
                    player.prepareNextTrack(resource, instanceId, videoId, startPaused = true, shouldCommit = { context.isActive })
                        ?: return@launch
                withContext(Dispatchers.Main) {
                    if (preloadInstanceId != instanceId || player.currentPlaybackInstanceId != instanceId) {
                        player.cancelNext()
                        return@withContext
                    }
                    preloadSong = next
                    preloadResource = resource
                    preloadToken = token
                }
            }
        preloadJob = job
        job.invokeOnCompletion { if (preloadJob === job) preloadJob = null }
    }

    private fun resetCrossfade() {
        isCrossfading = false
        player.isCrossfading = false
        crossfadeJob = null
        originalSong?.let { player.setCurrentSong(it, originalResource) }
        originalSong = null
        originalResource = null
        originalInstanceId = 0L
        video.updateVideoAudioRouting()
    }

    private fun abortCrossfade() {
        player.cancelNext()
        resetCrossfade()
        if (pendingEof) {
            pendingEof = false
            scope.launch { onUnconsumedEof() }
        }
    }
}
