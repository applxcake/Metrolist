package com.metrolist.shared.youtube.benchmark

import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.api.innertube.sabr.ExperimentalSabrApi
import com.metrolist.shared.api.innertube.sabr.SabrAudioStream
import com.metrolist.shared.playback.PlaybackFailureClassifier
import com.metrolist.shared.playback.PlaybackReporterPingResult
import com.metrolist.shared.playback.WatchTimeSegments
import com.metrolist.shared.playback.YouTubePlaybackReporter
import com.metrolist.shared.playback.ffmpeg.AudioPlayer
import com.metrolist.shared.playback.ffmpeg.HttpRangeInputStream
import com.metrolist.shared.playback.ffmpeg.SabrInputStream
import com.metrolist.shared.youtube.extraction.models.ContentHints
import com.metrolist.shared.youtube.logging.MetrolistInnerTubeLogger
import com.metrolist.shared.youtube.logging.YtLogger
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.metrolist.shared.youtube.playback.StreamResolveException
import com.metrolist.shared.youtube.playback.StreamResolver
import com.metrolist.shared.youtube.playback.generateClientPlaybackNonce
import com.metrolist.shared.youtube.strategy.PlaybackClientCatalog
import com.metrolist.shared.youtube.strategy.PlaybackClientOption
import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.coroutineContext

data class PlaybackBenchmarkEnvironment(
    val httpClient: HttpClient,
    val resolverFor: (PlaybackClientOption) -> StreamResolver,
    val youtubeRepository: YouTubeRepository? = null,
)

class PlaybackBenchmarkRunner(
    private val environmentFor: (anonymousSession: Boolean) -> PlaybackBenchmarkEnvironment,
    private val watchtimeSink: LocalBenchmarkWatchtimeSink = NoOpLocalBenchmarkWatchtimeSink,
    private val onCaseCompleted: (PlaybackBenchmarkCaseResult) -> Unit = {},
) {
    private val _progress = MutableStateFlow(PlaybackBenchmarkProgress())
    val progress: StateFlow<PlaybackBenchmarkProgress> = _progress.asStateFlow()

    suspend fun run(config: PlaybackBenchmarkConfig): PlaybackBenchmarkReport =
        withContext(Dispatchers.Default) {
            val results = mutableListOf<PlaybackBenchmarkCaseResult>()
            val totalCases = config.selectedProfiles.size * config.samples.size
            val windowPerCase = config.playbackWindowPerCaseMs
            _progress.value = PlaybackBenchmarkProgress(totalCases = totalCases, running = true)
            val environment = environmentFor(config.anonymousSession)

            try {
                for (profile in config.selectedProfiles) {
                    for (sample in config.samples) {
                        coroutineContext.ensureActive()
                        _progress.value = _progress.value.copy(activeProfileId = profile.id, activeCase = sample.case)
                        val result = runCase(profile, sample, windowPerCase, config, environment)
                        results += result
                        onCaseCompleted(result)
                        YtLogger.d(
                            TAG,
                            "result profile=${result.profileId} case=${result.case.name} status=${result.status.name} " +
                                "failureCategory=${result.failureCategory ?: "none"} " +
                                "failureType=${result.failureType ?: "none"} mediaStatuses=${result.mediaStatuses} " +
                                "assertions=${result.assertions}",
                        )
                        _progress.value = _progress.value.copy(completedCases = results.size)
                    }
                }
                PlaybackBenchmarkReport(results, cancelled = false, anonymousSession = config.anonymousSession)
            } catch (_: CancellationException) {
                PlaybackBenchmarkReport(results, cancelled = true, anonymousSession = config.anonymousSession)
            } finally {
                _progress.value = _progress.value.copy(running = false, cancelled = results.size < totalCases)
            }
        }

    private suspend fun runCase(
        profile: PlaybackClientOption,
        sample: PlaybackBenchmarkSample,
        windowMs: Long,
        config: PlaybackBenchmarkConfig,
        environment: PlaybackBenchmarkEnvironment,
    ): PlaybackBenchmarkCaseResult {
        var nonce = generateClientPlaybackNonce()
        val resolver = environment.resolverFor(profile)
        val hints =
            ContentHints(
                isExplicit = sample.case == PlaybackBenchmarkCase.EXPLICIT,
                isKidsContent = sample.case == PlaybackBenchmarkCase.KIDS,
                playbackClientOverrideId = profile.id,
            )
        var resource: PlaybackResource? = null
        var player: AudioPlayer? = null
        var reporter: YouTubePlaybackReporter? = null
        var reporterScope: CoroutineScope? = null
        var startedAt = 0L
        var watchtimeEnd = 0L
        var duration: Long? = null
        var advanced = 0L
        var forwardSeek: Long? = null
        var backwardSeek: Long? = null
        var usable = false
        var noFailure = true
        var noHttp4xx = false
        var oneAttempt = false
        var requestedProfileUsed = false
        var stable = false
        var seeksSettled = false
        val mediaStatuses = mutableListOf<Int>()
        val attemptedProfileIds = mutableListOf<String>()
        val watchtimeRecorder = BenchmarkWatchtimeRecorder(watchtimeSink)
        val playbackStatsRecorder = BenchmarkPlaybackStatsRecorder()
        val watchtimeSegments = WatchTimeSegments()

        return try {
            resource = resolver.resolve(sample.videoId, hints)
            val resolvedResource = requireNotNull(resource)
            nonce = resolvedResource.playbackTracking?.clientPlaybackNonce ?: nonce
            val diagnostics = resolvedResource.streamDiagnostics
            val requestedAttempts = diagnostics?.attempts.orEmpty().filterNot { it.outcome.startsWith("selection:") }
            attemptedProfileIds += requestedAttempts.mapNotNull { it.profileId }
            requestedProfileUsed = PlaybackClientCatalog.manifestIdFromProfileId(resolvedResource.profileId) == profile.id
            oneAttempt = requestedAttempts.size == 1 && requestedAttempts.singleOrNull()?.let {
                PlaybackClientCatalog.manifestIdFromProfileId(it.profileId) == profile.id &&
                    it.clientName == resolvedResource.clientName && requestedProfileUsed
            } == true
            usable = resolvedResource.url.isNotBlank() && resolvedResource.videoId == sample.videoId
            val firstDuration = resolvedResource.sabrBootstrap?.durationMs ?: 0L
            val failure = AtomicReference<Throwable?>(null)
            val audioPlayer =
                AudioPlayer(
                    onPlaybackFailed = { _, error -> failure.set(error) },
                )
            player = audioPlayer
            environment.youtubeRepository?.let { repository ->
                reporterScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
                reporter =
                    YouTubePlaybackReporter(
                        scope = requireNotNull(reporterScope),
                        repository = repository,
                        onPingResult = playbackStatsRecorder::record,
                    )
            }
            if (!audioPlayer.prepareBenchmarkResource(resolvedResource, environment.httpClient, mediaStatuses::add)) {
                noFailure = false
            } else {
                duration = audioPlayer.getDuration().takeIf { it > 0L } ?: firstDuration.takeIf { it > 0L }
                audioPlayer.play()
                startedAt = audioPlayer.getCurrentPosition()
                watchtimeSegments.onPlay(startedAt)
                val initialPlaybackMs = minOf(windowMs, INITIAL_PLAYBACK_WINDOW_MS)
                advanced +=
                    playFor(
                        audioPlayer,
                        initialPlaybackMs,
                        failure,
                        watchtimeSegments,
                        reporter,
                        resolvedResource,
                    )
                val mainWindowEnd = audioPlayer.getCurrentPosition()
                watchtimeSegments.onProgress(mainWindowEnd)
                stable =
                    duration != null &&
                    duration == (audioPlayer.getDuration().takeIf { it > 0L } ?: duration)
                duration?.let { knownDuration ->
                    val forwardTarget = (mainWindowEnd + config.seekOffsetMs).coerceAtMost(knownDuration - 1L)
                    watchtimeSegments.onSeek(mainWindowEnd, forwardTarget, continuePlaying = true)
                    reporter?.onSeek(PLAYBACK_INSTANCE_ID, mainWindowEnd, forwardTarget, continuePlaying = true)
                    audioPlayer.seekTo(forwardTarget)
                    forwardSeek = awaitPosition(audioPlayer, forwardTarget, config.seekSettleTimeoutMs)
                    advanced +=
                        playFor(
                            audioPlayer,
                            POST_FORWARD_PLAYBACK_MS,
                            failure,
                            watchtimeSegments,
                            reporter,
                            resolvedResource,
                        )
                    val forwardEnd = audioPlayer.getCurrentPosition()
                    watchtimeSegments.onProgress(forwardEnd)
                    val backwardTarget = (forwardEnd - config.seekOffsetMs).coerceAtLeast(0L)
                    watchtimeSegments.onSeek(forwardEnd, backwardTarget, continuePlaying = true)
                    reporter?.onSeek(PLAYBACK_INSTANCE_ID, forwardEnd, backwardTarget, continuePlaying = true)
                    audioPlayer.seekTo(backwardTarget)
                    backwardSeek = awaitPosition(audioPlayer, backwardTarget, config.seekSettleTimeoutMs)
                    advanced +=
                        playFor(
                            player = audioPlayer,
                            durationMs = (windowMs - initialPlaybackMs - POST_FORWARD_PLAYBACK_MS).coerceAtLeast(0L),
                            failure = failure,
                            watchtimeSegments = watchtimeSegments,
                            reporter = reporter,
                            resource = resolvedResource,
                        )
                    val backwardEnd = audioPlayer.getCurrentPosition()
                    watchtimeSegments.onProgress(backwardEnd)
                    seeksSettled =
                        forwardTarget >= mainWindowEnd + MIN_SEEK_DIRECTION_MS &&
                        (forwardSeek ?: Long.MIN_VALUE) >= mainWindowEnd + MIN_SEEK_DIRECTION_MS &&
                        forwardEnd >= (forwardSeek ?: Long.MAX_VALUE) + MIN_POST_SEEK_ADVANCE_MS &&
                        backwardTarget <= forwardEnd - MIN_SEEK_DIRECTION_MS &&
                        (backwardSeek ?: Long.MAX_VALUE) <= forwardEnd - MIN_SEEK_DIRECTION_MS &&
                        backwardEnd >= (backwardSeek ?: Long.MAX_VALUE) + MIN_POST_SEEK_ADVANCE_MS
                }
                watchtimeEnd = audioPlayer.getCurrentPosition()
                watchtimeSegments
                    .drain(currentPositionMs = watchtimeEnd, continuePlaying = false)
                    ?.segments
                    .orEmpty()
                    .forEach { (startMs, endMs) ->
                        watchtimeRecorder.recordNonOverlappingWatchtime(nonce, startMs, endMs)
                    }
                reporter?.onPlaybackStopped(PLAYBACK_INSTANCE_ID, watchtimeEnd)
                reporter?.awaitPendingPings()
            }
            noFailure = noFailure && failure.get() == null
            watchtimeRecorder.recordFinal(nonce)
            noHttp4xx = mediaStatuses.none { it in 400..499 }
            val assertions =
                PlaybackBenchmarkAssertions(
                    oneAttempt,
                    requestedProfileUsed,
                    usable,
                    noHttp4xx && noFailure,
                    stable,
                    advanced >= windowMs - PLAYBACK_ADVANCE_TOLERANCE_MS,
                    seeksSettled,
                    if (reporter != null) playbackStatsRecorder.nonces == setOf(nonce) else watchtimeRecorder.nonces == setOf(nonce),
                    if (reporter != null) playbackStatsRecorder.nonOverlapping else watchtimeRecorder.nonOverlapping,
                    if (reporter != null) playbackStatsRecorder.finalRecorded else watchtimeRecorder.finalRecorded,
                    if (reporter != null) playbackStatsRecorder.successfulStarts == 1 else true,
                )
            PlaybackBenchmarkCaseResult(
                profile.id,
                sample.case,
                sample.videoId,
                nonce,
                if (assertions.passed) {
                    PlaybackBenchmarkStatus.PASSED
                } else {
                    PlaybackBenchmarkStatus.FAILED
                },
                assertions,
                duration,
                advanced,
                forwardSeek,
                backwardSeek,
                if (reporter != null) playbackStatsRecorder.totalRecordedMs else watchtimeRecorder.totalRecordedMs,
                if (reporter != null) playbackStatsRecorder.finalRecorded else watchtimeRecorder.finalRecorded,
                attemptedProfileIds,
                mediaStatuses.distinct(),
            )
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            if (reporter != null) {
                val finalPosition = runCatching { player?.getCurrentPosition() ?: 0L }.getOrDefault(0L)
                reporter.onPlaybackStopped(PLAYBACK_INSTANCE_ID, finalPosition)
                reporter.awaitPendingPings()
            } else {
                watchtimeRecorder.recordFinal(nonce)
            }
            val diagnostics = (error as? StreamResolveException)?.diagnostics
            val requestedAttempts = diagnostics?.attempts.orEmpty().filterNot { it.outcome.startsWith("selection:") }
            attemptedProfileIds += requestedAttempts.mapNotNull { it.profileId }
            oneAttempt =
                requestedAttempts.size == 1 &&
                PlaybackClientCatalog.manifestIdFromProfileId(requestedAttempts.singleOrNull()?.profileId) == profile.id
            PlaybackBenchmarkCaseResult(
                profile.id,
                sample.case,
                sample.videoId,
                nonce,
                PlaybackBenchmarkStatus.FAILED,
                PlaybackBenchmarkAssertions(
                    oneAttempt,
                    requestedProfileUsed,
                    usable,
                    noHttp4xx && noFailure,
                    stable,
                    advanced >= windowMs - PLAYBACK_ADVANCE_TOLERANCE_MS,
                    seeksSettled,
                    if (reporter != null) playbackStatsRecorder.nonces == setOf(nonce) else watchtimeRecorder.nonces == setOf(nonce),
                    if (reporter != null) playbackStatsRecorder.nonOverlapping else watchtimeRecorder.nonOverlapping,
                    if (reporter != null) playbackStatsRecorder.finalRecorded else watchtimeRecorder.finalRecorded,
                    if (reporter != null) playbackStatsRecorder.successfulStarts == 1 else false,
                ),
                attemptedProfileIds = attemptedProfileIds,
                mediaStatuses = mediaStatuses.distinct(),
                failureCategory = PlaybackFailureClassifier.fromThrowable(error).name,
                failureType = error::class.simpleName,
            )
        } finally {
            reporterScope?.cancel()
            player?.close()
            resolver.close()
        }
    }

    @OptIn(ExperimentalSabrApi::class)
    private fun AudioPlayer.prepareBenchmarkResource(
        resource: PlaybackResource,
        httpClient: HttpClient,
        onStatus: (Int) -> Unit,
    ): Boolean {
        val sabr = resource.sabrBootstrap
        if (sabr != null) {
            val input =
                SabrInputStream(
                    mediaSize = sabr.contentLengthBytes ?: resource.contentLengthBytes,
                    streamFactory = { initialPlayerTimeMs, playbackPositionMs ->
                        SabrAudioStream(
                            httpClient = httpClient,
                            bootstrap = sabr,
                            playbackPositionMs = playbackPositionMs,
                            initialPlayerTimeMs = initialPlayerTimeMs,
                            onResponse = { diagnostics -> diagnostics.httpStatus?.let(onStatus) },
                            logger = MetrolistInnerTubeLogger,
                        ).chunks()
                    },
                )
            val maximumSize =
                (sabr.contentLengthBytes ?: resource.contentLengthBytes)
                    ?.coerceIn(1L, Int.MAX_VALUE.toLong() - 8L)
                    ?.toInt() ?: 1
            return prepareStream(input, maximumSize, startPaused = false)
        }
        val contentLength = resource.contentLengthBytes
        if (contentLength != null && contentLength > 0L) {
            val input =
                HttpRangeInputStream(
                    httpClient = httpClient,
                    url = resource.url,
                    requestHeaders = resource.headers,
                    mediaSize = contentLength,
                    chunkSize = resource.rangeChunkSizeBytes.coerceIn(1L, Int.MAX_VALUE.toLong()).toInt(),
                    onResponseStatus = onStatus,
                )
            return prepareStream(
                input,
                contentLength.coerceIn(1L, Int.MAX_VALUE.toLong() - 8L).toInt(),
                startPaused = false,
            )
        }
        return prepareFile(resource.url, resource.headers, startPaused = false)
    }

    private suspend fun awaitPosition(
        player: AudioPlayer,
        target: Long,
        timeoutMs: Long,
    ): Long? {
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(timeoutMs)
        while (System.nanoTime() < deadline) {
            coroutineContext.ensureActive()
            val position = player.getCurrentPosition()
            if (kotlin.math.abs(position - target) <= 1_000L) return position
            kotlinx.coroutines.delay(50L)
        }
        return null
    }

    private suspend fun playFor(
        player: AudioPlayer,
        durationMs: Long,
        failure: AtomicReference<Throwable?>,
        watchtimeSegments: WatchTimeSegments,
        reporter: YouTubePlaybackReporter?,
        resource: PlaybackResource,
    ): Long {
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(durationMs)
        var sampledAtNanos = System.nanoTime()
        var sampledPositionMs = player.getCurrentPosition()
        var advancedMs = 0L
        while (System.nanoTime() < deadline && failure.get() == null) {
            coroutineContext.ensureActive()
            kotlinx.coroutines.delay(100L)
            val nowNanos = System.nanoTime()
            val positionMs = player.getCurrentPosition()
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(nowNanos - sampledAtNanos).coerceAtLeast(0L)
            val deltaMs = positionMs - sampledPositionMs
            if (deltaMs in 0L..(elapsedMs + POSITION_ADVANCE_TOLERANCE_MS)) advancedMs += deltaMs
            sampledAtNanos = nowNanos
            sampledPositionMs = positionMs
            watchtimeSegments.onProgress(positionMs)
            reporter?.onPlaybackSample(
                playbackInstanceId = PLAYBACK_INSTANCE_ID,
                resource = resource,
                positionMs = positionMs,
                isRendering = player.isPlaying(),
                wantsPlayback = player.wantsPlayback,
                playbackSpeed = 1f,
            )
        }
        return advancedMs
    }

    private companion object {
        const val TAG = "PlaybackBenchmark"
        const val INITIAL_PLAYBACK_WINDOW_MS = 45_000L
        const val POST_FORWARD_PLAYBACK_MS = 20_000L
        const val PLAYBACK_ADVANCE_TOLERANCE_MS = 5_000L
        const val POSITION_ADVANCE_TOLERANCE_MS = 1_500L
        const val MIN_SEEK_DIRECTION_MS = 4_000L
        const val MIN_POST_SEEK_ADVANCE_MS = 2_000L
        const val PLAYBACK_INSTANCE_ID = 1L
    }
}

private class BenchmarkWatchtimeRecorder(
    private val delegate: LocalBenchmarkWatchtimeSink,
) : LocalBenchmarkWatchtimeSink {
    val nonces = linkedSetOf<String>()
    var nonOverlapping = true
        private set
    var finalRecorded = false
        private set
    var totalRecordedMs = 0L
        private set
    private var previousEndMs = Long.MIN_VALUE

    override fun recordNonOverlappingWatchtime(
        nonce: String,
        startMs: Long,
        endMs: Long,
    ) {
        nonces += nonce
        if (startMs < previousEndMs || endMs < startMs) nonOverlapping = false
        previousEndMs = maxOf(previousEndMs, endMs)
        totalRecordedMs += (endMs - startMs).coerceAtLeast(0L)
        delegate.recordNonOverlappingWatchtime(nonce, startMs, endMs)
    }

    override fun recordFinal(nonce: String) {
        nonces += nonce
        finalRecorded = true
        delegate.recordFinal(nonce)
    }
}

private class BenchmarkPlaybackStatsRecorder {
    val nonces = linkedSetOf<String>()
    var successfulStarts = 0
        private set
    var nonOverlapping = true
        private set
    var finalRecorded = false
        private set
    var totalRecordedMs = 0L
        private set
    private var previousEndMs = Long.MIN_VALUE

    @Synchronized
    fun record(result: PlaybackReporterPingResult) {
        nonces += result.clientPlaybackNonce
        when (result) {
            is PlaybackReporterPingResult.Start -> {
                if (result.success) successfulStarts++
            }

            is PlaybackReporterPingResult.Watchtime -> {
                result.segments.forEach { (startMs, endMs) ->
                    if (startMs < previousEndMs || endMs < startMs) nonOverlapping = false
                    previousEndMs = maxOf(previousEndMs, endMs)
                    totalRecordedMs += (endMs - startMs).coerceAtLeast(0L)
                }
                if (result.final && result.success) finalRecorded = true
            }
        }
    }
}
