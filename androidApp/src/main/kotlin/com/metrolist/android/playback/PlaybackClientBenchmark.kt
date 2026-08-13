package com.metrolist.android.playback

import android.os.SystemClock
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import com.metrolist.android.playback.sabr.SabrPlaybackTelemetry
import com.metrolist.shared.api.innertube.sabr.findSabrProtocolException
import com.metrolist.shared.youtube.strategy.PlaybackClientCatalog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import timber.log.Timber
import java.util.concurrent.CopyOnWriteArrayList

enum class PlaybackClientBenchmarkStage {
    RESOLVING,
    STARTING,
    PLAYING,
    SEEKING_BACK,
    SEEKING_FORWARD,
    COMPLETE,
}

data class PlaybackClientBenchmarkResult(
    val clientId: String,
    val videoId: String,
    val actualClientName: String? = null,
    val actualProfileId: String? = null,
    val isSabr: Boolean? = null,
    val ready: Boolean = false,
    val playedFor70Seconds: Boolean = false,
    val seekBackSucceeded: Boolean = false,
    val seekForwardSucceeded: Boolean = false,
    val seekBackStartupMs: Long? = null,
    val seekForwardStartupMs: Long? = null,
    val sabrTelemetry: SabrPlaybackTelemetry? = null,
    val failures: List<PlaybackClientBenchmarkFailure> = emptyList(),
    val terminalFailure: String? = null,
) {
    val passed: Boolean
        get() =
            ready &&
                playedFor70Seconds &&
                seekBackSucceeded &&
                seekForwardSucceeded &&
                failures.isEmpty() &&
                terminalFailure == null
}

data class PlaybackClientBenchmarkState(
    val isRunning: Boolean = false,
    val currentClientId: String? = null,
    val currentVideoId: String? = null,
    val stage: PlaybackClientBenchmarkStage? = null,
    val completedCases: Int = 0,
    val totalCases: Int = 0,
    val notTestedCases: Int = 0,
    val results: List<PlaybackClientBenchmarkResult> = emptyList(),
)

class PlaybackClientBenchmark(
    private val playerConnection: PlayerConnection,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(PlaybackClientBenchmarkState())
    val state: StateFlow<PlaybackClientBenchmarkState> = _state.asStateFlow()

    private var benchmarkJob: Job? = null

    fun start(selectedClientIds: Set<String>) {
        if (benchmarkJob?.isActive == true) return
        val clients =
            PlaybackClientCatalog.options
                .map { it.id }
                .filter(selectedClientIds::contains)
        if (clients.isEmpty()) return

        val totalCases = playbackClientBenchmarkCaseCount(clients.toSet())
        _state.value = PlaybackClientBenchmarkState(isRunning = true, totalCases = totalCases)
        Timber.tag(TAG).i("benchmark start clients=%d cases=%d", clients.size, totalCases)
        benchmarkJob =
            scope.launch {
                var originalPlaybackParameters: PlaybackParameters? = null
                try {
                    withTimeout(SERVICE_CONNECTION_TIMEOUT_MS) {
                        playerConnection.isConnected.first { it }
                    }
                    originalPlaybackParameters = playerConnection.exoPlayer()?.playbackParameters
                    playerConnection.beginPlaybackClientBenchmark()
                    clients.forEach { clientId ->
                        playbackClientBenchmarkProbes.forEach { probe ->
                            val result = runCase(clientId, probe)
                            val results = _state.value.results + result
                            _state.value =
                                _state.value.copy(
                                    completedCases = results.size,
                                    results = results,
                                )
                            logCaseSummary(result)
                        }
                    }
                } catch (error: CancellationException) {
                    Timber.tag(TAG).i("benchmark cancelled completed=%d total=%d", _state.value.completedCases, totalCases)
                } catch (error: Exception) {
                    Timber.tag(TAG).e(
                        "benchmark stopped type=%s completed=%d total=%d",
                        error.javaClass.simpleName,
                        _state.value.completedCases,
                        totalCases,
                    )
                } finally {
                    var restorationFailure: Throwable? = null
                    withContext(NonCancellable) {
                        runCatching { playerConnection.finishPlaybackClientBenchmark() }
                            .onFailure { restorationFailure = it }
                    }
                    runCatching {
                        originalPlaybackParameters?.let { playerConnection.exoPlayer()?.playbackParameters = it }
                    }
                    val results = _state.value.results
                    val notTestedCases = playbackClientBenchmarkNotTestedCaseCount(totalCases, results.size)
                    _state.value =
                        _state.value.copy(
                            isRunning = false,
                            currentClientId = null,
                            currentVideoId = null,
                            stage = null,
                            notTestedCases = notTestedCases,
                        )
                    logFinalSummary(results, totalCases, notTestedCases)
                    restorationFailure?.let { error ->
                        Timber.tag(TAG).e("benchmark restoration failed type=%s", error.javaClass.simpleName)
                    }
                }
            }
    }

    fun cancel() {
        benchmarkJob?.cancel()
    }

    private suspend fun runCase(
        clientId: String,
        probe: PlaybackClientBenchmarkProbe,
    ): PlaybackClientBenchmarkResult {
        val failures = CopyOnWriteArrayList<PlaybackClientBenchmarkFailure>()
        val observedProfiles = mutableSetOf<String>()
        val observer =
            object : PlaybackClientBenchmarkObserver {
                override fun onPlayerError(
                    mediaId: String?,
                    error: PlaybackException,
                ) {
                    if (mediaId != probe.song.id) return
                    val failure =
                        PlaybackClientBenchmarkFailure(
                            kind = PlaybackClientBenchmarkFailureKind.PLAYER_ERROR,
                            mediaId = mediaId,
                            errorCode = error.errorCode,
                            detail = error.findSabrProtocolException()?.kind?.name,
                            causeClass = error.cause?.javaClass?.simpleName,
                        )
                    failures += failure
                    Timber.tag(TAG).w(
                        "failure type=player requested=%s videoId=%s errorCode=%d cause=%s sabrKind=%s",
                        clientId,
                        probe.song.id,
                        error.errorCode,
                        failure.causeClass ?: "unknown",
                        failure.detail ?: "none",
                    )
                }
            }

        updateProgress(clientId, probe.song.id, PlaybackClientBenchmarkStage.RESOLVING)
        Timber.tag(TAG).i("case start requested=%s videoId=%s", clientId, probe.song.id)
        return try {
            val resolved = playerConnection.startPlaybackClientBenchmarkCase(probe, clientId, observer)
            val initialFallback = recordFallbackIfNeeded(clientId, probe.song.id, resolved.actualProfileId, observedProfiles)
            if (initialFallback != null) failures += initialFallback
            playerConnection.exoPlayer()?.playbackParameters = PlaybackParameters(1f)

            updateProgress(clientId, probe.song.id, PlaybackClientBenchmarkStage.STARTING)
            awaitReadyAndProgress(probe.song.id)

            updateProgress(clientId, probe.song.id, PlaybackClientBenchmarkStage.PLAYING)
            val player = checkNotNull(playerConnection.exoPlayer()) { "Player disconnected" }
            val playStartPosition = player.currentPosition
            awaitPosition(
                videoId = probe.song.id,
                targetPositionMs = playStartPosition + PLAYBACK_CLIENT_BENCHMARK_PLAY_MS,
                timeoutMs = PLAYBACK_CLIENT_BENCHMARK_PLAY_MS + PLAYBACK_PROGRESS_GRACE_MS,
                failures = failures,
                clientId = clientId,
                observedProfiles = observedProfiles,
            )

            updateProgress(clientId, probe.song.id, PlaybackClientBenchmarkStage.SEEKING_BACK)
            val beforeBackSeek = player.currentPosition
            val backTarget = playbackClientBenchmarkBackSeekTarget(beforeBackSeek)
            val backSeekStartedAt = SystemClock.elapsedRealtime()
            player.seekTo(backTarget)
            awaitSeekProgress(probe.song.id, backTarget, failures, clientId, observedProfiles)
            val seekBackStartupMs = SystemClock.elapsedRealtime() - backSeekStartedAt

            updateProgress(clientId, probe.song.id, PlaybackClientBenchmarkStage.SEEKING_FORWARD)
            val forwardTarget = playbackClientBenchmarkForwardSeekTarget(player.currentPosition, player.duration)
            val forwardSeekStartedAt = SystemClock.elapsedRealtime()
            player.seekTo(forwardTarget)
            awaitSeekProgress(probe.song.id, forwardTarget, failures, clientId, observedProfiles)
            val seekForwardStartupMs = SystemClock.elapsedRealtime() - forwardSeekStartedAt

            updateProgress(clientId, probe.song.id, PlaybackClientBenchmarkStage.COMPLETE)
            PlaybackClientBenchmarkResult(
                clientId = clientId,
                videoId = probe.song.id,
                actualClientName = resolved.actualClientName,
                actualProfileId = resolved.actualProfileId,
                isSabr = resolved.isSabr,
                ready = true,
                playedFor70Seconds = true,
                seekBackSucceeded = true,
                seekForwardSucceeded = true,
                seekBackStartupMs = seekBackStartupMs,
                seekForwardStartupMs = seekForwardStartupMs,
                sabrTelemetry = playerConnection.getSabrTelemetry(probe.song.id),
                failures = failures.toList(),
            )
        } catch (error: TimeoutCancellationException) {
            terminalResult(clientId, probe.song.id, failures, error)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            terminalResult(clientId, probe.song.id, failures, error)
        } finally {
            playerConnection.finishPlaybackClientBenchmarkCase()
        }
    }

    private suspend fun awaitReadyAndProgress(videoId: String) {
        withTimeout(PLAYBACK_CLIENT_BENCHMARK_READY_TIMEOUT_MS) {
            while (true) {
                val player = checkNotNull(playerConnection.exoPlayer()) { "Player disconnected" }
                if (
                    player.currentMediaItem?.mediaId == videoId &&
                    player.playbackState == Player.STATE_READY &&
                    player.isPlaying
                ) {
                    val position = player.currentPosition
                    delay(READINESS_PROGRESS_WINDOW_MS)
                    if (
                        player.currentMediaItem?.mediaId == videoId &&
                        player.playbackState == Player.STATE_READY &&
                        player.isPlaying &&
                        player.currentPosition >= position + MIN_PROGRESS_MS
                    ) {
                        Timber.tag(TAG).i("case ready videoId=%s positionMs=%d", videoId, player.currentPosition)
                        return@withTimeout
                    }
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private suspend fun awaitPosition(
        videoId: String,
        targetPositionMs: Long,
        timeoutMs: Long,
        failures: MutableList<PlaybackClientBenchmarkFailure>,
        clientId: String,
        observedProfiles: MutableSet<String>,
    ) {
        withTimeout(timeoutMs) {
            var lastPosition = -1L
            var lastProgressAt = SystemClock.elapsedRealtime()
            var lastLoggedSecond = -1L
            while (true) {
                val player = checkNotNull(playerConnection.exoPlayer()) { "Player disconnected" }
                check(player.currentMediaItem?.mediaId == videoId) { "Unexpected media transition" }
                check(player.playbackState != Player.STATE_ENDED) { "Playback ended before target" }
                recordActiveFallback(clientId, videoId, failures, observedProfiles)
                val position = player.currentPosition
                if (position >= targetPositionMs && player.playbackState == Player.STATE_READY && player.isPlaying) return@withTimeout
                if (position > lastPosition + MIN_PROGRESS_MS) {
                    lastPosition = position
                    lastProgressAt = SystemClock.elapsedRealtime()
                } else if (SystemClock.elapsedRealtime() - lastProgressAt >= STALL_THRESHOLD_MS) {
                    failures += stallFailure(videoId, "playback")
                    Timber.tag(TAG).w("failure type=stall requested=%s videoId=%s stage=playback", clientId, videoId)
                    lastProgressAt = SystemClock.elapsedRealtime()
                }
                val elapsedSeconds = ((position - (targetPositionMs - PLAYBACK_CLIENT_BENCHMARK_PLAY_MS)) / 1_000L).coerceAtLeast(0L)
                if (elapsedSeconds / PROGRESS_LOG_INTERVAL_SECONDS > lastLoggedSecond / PROGRESS_LOG_INTERVAL_SECONDS) {
                    lastLoggedSecond = elapsedSeconds
                    Timber.tag(TAG).i(
                        "case progress requested=%s videoId=%s playedSeconds=%d targetSeconds=%d",
                        clientId,
                        videoId,
                        elapsedSeconds,
                        PLAYBACK_CLIENT_BENCHMARK_PLAY_MS / 1_000L,
                    )
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private suspend fun awaitSeekProgress(
        videoId: String,
        targetPositionMs: Long,
        failures: MutableList<PlaybackClientBenchmarkFailure>,
        clientId: String,
        observedProfiles: MutableSet<String>,
    ) {
        withTimeout(PLAYBACK_CLIENT_BENCHMARK_SEEK_TIMEOUT_MS) {
            var targetReachedAt: Long? = null
            while (true) {
                val player = checkNotNull(playerConnection.exoPlayer()) { "Player disconnected" }
                check(player.currentMediaItem?.mediaId == videoId) { "Unexpected media transition" }
                check(player.playbackState != Player.STATE_ENDED) { "Playback ended during seek" }
                recordActiveFallback(clientId, videoId, failures, observedProfiles)
                val minimumSeekPosition = (targetPositionMs - SEEK_POSITION_TOLERANCE_MS).coerceAtLeast(0L)
                val maximumSeekPosition = targetPositionMs + SEEK_POSITION_TOLERANCE_MS
                val acceptedSeekPositions =
                    minimumSeekPosition..maximumSeekPosition
                if (player.playbackState == Player.STATE_READY && player.isPlaying) {
                    val reachedAt = targetReachedAt
                    if (reachedAt != null && player.currentPosition >= reachedAt + SEEK_PROGRESS_CONFIRMATION_MS) {
                        Timber.tag(TAG).i(
                            "seek ready requested=%s videoId=%s targetMs=%d positionMs=%d",
                            clientId,
                            videoId,
                            targetPositionMs,
                            player.currentPosition,
                        )
                        return@withTimeout
                    }
                    if (
                        reachedAt == null &&
                        player.currentPosition in acceptedSeekPositions
                    ) {
                        targetReachedAt = player.currentPosition
                    }
                }
                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private fun recordActiveFallback(
        clientId: String,
        videoId: String,
        failures: MutableList<PlaybackClientBenchmarkFailure>,
        observedProfiles: MutableSet<String>,
    ) {
        val profileId = playerConnection.getCurrentPlaybackResource()?.profileId ?: return
        val fallback = recordFallbackIfNeeded(clientId, videoId, profileId, observedProfiles) ?: return
        failures += fallback
    }

    private fun recordFallbackIfNeeded(
        clientId: String,
        videoId: String,
        profileId: String,
        observedProfiles: MutableSet<String>,
    ): PlaybackClientBenchmarkFailure? {
        if (!observedProfiles.add(profileId)) return null
        val actualManifest = PlaybackClientCatalog.manifestIdFromProfileId(profileId)
        if (actualManifest == clientId) return null
        Timber.tag(TAG).w(
            "failure type=fallback requested=%s videoId=%s actualProfile=%s",
            clientId,
            videoId,
            profileId,
        )
        return PlaybackClientBenchmarkFailure(
            kind = PlaybackClientBenchmarkFailureKind.FALLBACK,
            mediaId = videoId,
            detail = profileId,
            causeClass = null,
        )
    }

    private fun stallFailure(
        videoId: String,
        stage: String,
    ) = PlaybackClientBenchmarkFailure(
        kind = PlaybackClientBenchmarkFailureKind.STALL,
        mediaId = videoId,
        detail = stage,
        causeClass = null,
    )

    private fun terminalResult(
        clientId: String,
        videoId: String,
        failures: List<PlaybackClientBenchmarkFailure>,
        error: Throwable,
    ): PlaybackClientBenchmarkResult {
        Timber.tag(TAG).w(
            "case terminal requested=%s videoId=%s stage=%s type=%s",
            clientId,
            videoId,
            _state.value.stage?.name ?: "UNKNOWN",
            error.javaClass.simpleName,
        )
        val stage = _state.value.stage
        return PlaybackClientBenchmarkResult(
            clientId = clientId,
            videoId = videoId,
            actualClientName = playerConnection.getCurrentPlaybackResource()?.clientName,
            actualProfileId = playerConnection.getCurrentPlaybackResource()?.profileId,
            isSabr = playerConnection.getCurrentPlaybackResource()?.isSabr,
            ready = stage != PlaybackClientBenchmarkStage.RESOLVING && stage != PlaybackClientBenchmarkStage.STARTING,
            playedFor70Seconds = stage in setOf(PlaybackClientBenchmarkStage.SEEKING_BACK, PlaybackClientBenchmarkStage.SEEKING_FORWARD),
            seekBackSucceeded = stage == PlaybackClientBenchmarkStage.SEEKING_FORWARD,
            sabrTelemetry = playerConnection.getSabrTelemetry(videoId),
            failures = failures,
            terminalFailure = error.javaClass.simpleName,
        )
    }

    private fun updateProgress(
        clientId: String,
        videoId: String,
        stage: PlaybackClientBenchmarkStage,
    ) {
        _state.value =
            _state.value.copy(
                currentClientId = clientId,
                currentVideoId = videoId,
                stage = stage,
            )
        Timber.tag(TAG).i("case status requested=%s videoId=%s stage=%s", clientId, videoId, stage.name)
    }

    private fun logCaseSummary(result: PlaybackClientBenchmarkResult) {
        val telemetry = result.sabrTelemetry
        Timber.tag(TAG).i(
            "case summary requested=%s videoId=%s result=%s actualProfile=%s failures=%d terminal=%s " +
                "tokenSource=%s tokenRefreshes=%d protection=%s umpRequests=%d segments=%d sequence=%s..%s " +
                "downloadedMs=%d retries=%d noProgress=%d bytes=%d seekBackMs=%s seekForwardMs=%s",
            result.clientId,
            result.videoId,
            if (result.passed) "PASS" else "FAIL",
            result.actualProfileId ?: "none",
            result.failures.size,
            result.terminalFailure ?: "none",
            telemetry?.tokenSource?.name ?: "NONE",
            telemetry?.tokenRefreshCount ?: 0,
            telemetry?.protectionStatus?.toString() ?: "none",
            telemetry?.umpRequestCount ?: 0,
            telemetry?.segmentCount ?: 0,
            telemetry?.firstSegmentSequence?.toString() ?: "none",
            telemetry?.lastSegmentSequence?.toString() ?: "none",
            telemetry?.downloadedTimeMs ?: 0L,
            telemetry?.transientRetryCount ?: 0,
            telemetry?.noProgressRequestCount ?: 0,
            telemetry?.bytesTransferred ?: 0L,
            result.seekBackStartupMs?.toString() ?: "none",
            result.seekForwardStartupMs?.toString() ?: "none",
        )
    }

    private fun logFinalSummary(
        results: List<PlaybackClientBenchmarkResult>,
        totalCases: Int,
        notTestedCases: Int,
    ) {
        Timber.tag(TAG).i(
            "benchmark summary completed=%d total=%d passed=%d failed=%d notTested=%d",
            results.size,
            totalCases,
            results.count(PlaybackClientBenchmarkResult::passed),
            results.count { !it.passed },
            notTestedCases,
        )
        results.forEach(::logCaseSummary)
    }

    private companion object {
        const val TAG = "PlaybackClientBenchmark"
        const val SERVICE_CONNECTION_TIMEOUT_MS = 15_000L
        const val PLAYBACK_PROGRESS_GRACE_MS = 60_000L
        const val STALL_THRESHOLD_MS = 15_000L
        const val READINESS_PROGRESS_WINDOW_MS = 1_000L
        const val MIN_PROGRESS_MS = 500L
        const val SEEK_PROGRESS_CONFIRMATION_MS = 1_000L
        const val SEEK_POSITION_TOLERANCE_MS = 1_000L
        const val POLL_INTERVAL_MS = 250L
        const val PROGRESS_LOG_INTERVAL_SECONDS = 10L
    }
}
