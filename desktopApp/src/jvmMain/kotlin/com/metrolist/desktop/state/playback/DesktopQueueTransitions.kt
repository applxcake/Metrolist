package com.metrolist.desktop.state.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicPlayer
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.playback.playbackCrossfadeProgress
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin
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
    private var consumeStaleEof = false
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
        if (consumeStaleEof) {
            consumeStaleEof = false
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
            player.setNextVolume((Settings.shared.volume * 100).toInt())
            if (player.swapToNext(token, resource)) {
                player.setCurrentSong(song, resource)
                onSongChanged(song, resource)
                queue.getNext()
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
                        player.prepareNextTrack(resource, originalInstanceId, originalResource?.videoId)
                    } ?: run {
                        abortCrossfade()
                        return@launch
                    }
                var waited = 0L
                while (waited < 2000L && player.nextPlayerPosition <= 0L) {
                    delay(50.milliseconds)
                    if (!isCrossfading) return@launch
                    if (player.nextPlayerFailed) {
                        abortCrossfade()
                        return@launch
                    }
                    waited += 50L
                }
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
                    val targetVolume = (Settings.shared.volume * 100).toInt()
                    val outgoingGain = cos(progress * kotlin.math.PI.toFloat() / 2f)
                    val incomingGain = sin(progress * kotlin.math.PI.toFloat() / 2f)
                    player.setTransitionVolume((targetVolume * outgoingGain).toInt())
                    player.setNextVolume((targetVolume * incomingGain).toInt())
                    if (progress < 1f) delay(40.milliseconds)
                }
                player.setTransitionVolume(0)
                player.setNextVolume((Settings.shared.volume * 100).toInt())
                if (player.nextPlayerFailed || !withContext(Dispatchers.IO) { player.swapToNext(token, resource) }) {
                    abortCrossfade()
                    return@launch
                }
                player.setCurrentSong(next, resource)
                onSongChanged(next, resource)
                queue.getNext()
                isCrossfading = false
                originalSong = null
                originalResource = null
                originalInstanceId = 0L
                pendingEof = false
                consumeStaleEof = true
                delay(500.milliseconds)
                consumeStaleEof = false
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
                val token = player.prepareNextTrack(resource, instanceId, videoId, startPaused = true) ?: return@launch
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
        consumeStaleEof = false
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
