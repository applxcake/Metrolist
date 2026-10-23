package com.metrolist.desktop.state.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicPlayer
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.playback.playbackCrossfadeGains
import com.metrolist.shared.playback.playbackCrossfadeProgress
import com.metrolist.shared.playback.automix.AutomixCoordinator
import com.metrolist.shared.playback.automix.BeatAnalysis
import com.metrolist.shared.playback.automix.DesktopTrackIntroDecoder
import com.metrolist.shared.playback.automix.PureKotlinBeatTracker
import com.metrolist.shared.playback.automix.TrackTransitionMetadata
import com.metrolist.shared.playback.automix.TransitionTier
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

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
    private var pendingEof = false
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
            if (player.swapToNext(token, resource) {
                    queue.getNext()
                    player.setCurrentSong(song, resource)
                }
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
        val transitionsEnabled = Settings.shared.crossfadeEnabled || Settings.shared.automixEnabled
        if (gapless || !transitionsEnabled) preload(next) else crossfade(next)
    }

    private fun crossfade(next: SongItem) {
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

                // If Automix is enabled, run beat detection & 3-tier plan
                val automixEnabled = Settings.shared.automixEnabled
                if (automixEnabled) {
                    val introPcm = withContext(Dispatchers.IO) {
                        DesktopTrackIntroDecoder.decodeIntroMono(resource, maxDurationMs = 6000L)
                    }
                    val analysisB = if (introPcm != null && introPcm.isNotEmpty()) {
                        PureKotlinBeatTracker.analyze(introPcm)
                    } else {
                        BeatAnalysis(0f, 0f, 0L)
                    }
                    // For outgoing track, analyze default or beat match if available
                    val analysisA = BeatAnalysis(analysisB.bpm, analysisB.confidence, 0L)
                    val configuredFadeMs = (Settings.shared.crossfadeDuration * 1000f).toLong().coerceAtLeast(1000L)
                    val plan = AutomixCoordinator.planTransition(
                        trackerA = analysisA,
                        trackerB = analysisB,
                        trackBMetadata = TrackTransitionMetadata(firstLyricTimestampMs = null),
                        configuredDurationMs = configuredFadeMs,
                    )

                    when (plan.tier) {
                        TransitionTier.DROP_CUT -> {
                            player.resetNextPlaybackSpeed()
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

                        TransitionTier.BEATMIX, TransitionTier.SMART_TRUNCATION -> {
                            val durationMs = if (plan.tier == TransitionTier.BEATMIX) plan.overlapDurationMs else configuredFadeMs
                            if (plan.tier == TransitionTier.BEATMIX) {
                                player.setNextPlaybackSpeed(plan.tempoRatio)
                            }
                            val startMs = System.currentTimeMillis()
                            while (isActive) {
                                if (!isCrossfading || player.nextPlayerFailed) {
                                    abortCrossfade()
                                    return@launch
                                }
                                val elapsed = System.currentTimeMillis() - startMs
                                val progress = (elapsed.toFloat() / durationMs).coerceIn(0f, 1f)
                                val (gainA, gainB) = AutomixCoordinator.calculateEqualPowerGains(progress)
                                player.setTransitionVolume(gainA * 100f)
                                player.setNextVolume(gainB * 100f)
                                if (progress >= 1f) break
                                delay(40.milliseconds)
                            }
                            player.resetNextPlaybackSpeed()
                        }
                    }
                } else {
                    val startPosition = player.currentPosition.value
                    val endPosition = player.duration.value
                    var progress = 0f
                    while (progress < 1f) {
                        if (!isCrossfading) return@launch
                        if (player.nextPlayerFailed) {
                            abortCrossfade()
                            return@launch
                        }
                        progress =
                            nextDesktopCrossfadeProgress(
                                progress,
                                playbackCrossfadeProgress(startPosition, endPosition, player.currentPosition.value),
                                player.isPlaying.value,
                                pendingEof,
                            )
                        val (outgoingGain, incomingGain) = playbackCrossfadeGains(progress)
                        player.setTransitionVolume(outgoingGain * 100f)
                        player.setNextVolume(incomingGain * 100f)
                        if (progress < 1f) delay(40.milliseconds)
                    }
                }
                player.setTransitionVolume(0f)
                player.setNextVolume(100f)
                if (player.nextPlayerFailed ||
                    !player.swapToNext(token, resource) {
                        queue.getNext()
                        player.setCurrentSong(next, resource)
                    }
                ) {
                    abortCrossfade()
                    return@launch
                }
                onSongChanged(next, resource)
                isCrossfading = false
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
