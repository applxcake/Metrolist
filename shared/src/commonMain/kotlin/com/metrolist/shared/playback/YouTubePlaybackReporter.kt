package com.metrolist.shared.playback

import com.metrolist.innertubex.extraction.PlaybackTrackingData
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.utils.Logger
import com.metrolist.shared.youtube.playback.PlaybackResource
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.time.Clock
import kotlin.time.TimeSource

class YouTubePlaybackReporter internal constructor(
    private val scope: CoroutineScope,
    private val repository: YouTubeRepository,
    private val monotonicTimeMs: () -> Long = { monotonicTimeOrigin.elapsedNow().inWholeMilliseconds },
    private val epochTimeMs: () -> Long = { Clock.System.now().toEpochMilliseconds() },
    private val onPingResult: (PlaybackReporterPingResult) -> Unit = {},
) {
    internal sealed interface Ping {
        data class Start(
            val currentMediaTimeMs: Long,
        ) : Ping

        data class Watchtime(
            val segments: WatchTimeSegments.Drained,
            val currentMediaTimeMs: Long,
            val realTimeMs: Long,
            val final: Boolean,
        ) : Ping
    }

    private inner class Session(
        var playbackInstanceId: Long,
        val reportingGeneration: Long,
        val videoId: String,
        val initialTracking: PlaybackTrackingData,
        var format: Int?,
    ) {
        val startedAtMs = monotonicTimeMs()
        val playbackSession = repository.playbackTrackingSession()
        val segments = WatchTimeSegments()
        val pings = Channel<Ping>(Channel.UNLIMITED)
        var schedule = initialTracking.toSchedule()
        var nextScheduledFlush = 0
        var accumulating = false
        var wasRendering = false
        var finished = false
        var lastRenderingPositionMs: Long? = null
        var lastRenderingSampleAtMs: Long? = null

        fun realTimeMs(): Long = (monotonicTimeMs() - startedAtMs).coerceAtLeast(0L)
    }

    private val lock = SynchronizedObject()
    private var session: Session? = null
    private var reportingEnabled = true
    private var reportingGeneration = 0L
    private val consumerJobs = mutableSetOf<Job>()

    fun setReportingEnabled(enabled: Boolean) {
        synchronized(lock) {
            if (reportingEnabled == enabled) return
            reportingEnabled = enabled
            reportingGeneration++
            Logger.i(REPORTING_TAG, "reporting enabled=$enabled generation=$reportingGeneration")
            if (!enabled) session?.let { finishLocked(it, endPositionMs = null) }
        }
    }

    fun onPlaybackSample(
        playbackInstanceId: Long,
        resource: PlaybackResource?,
        positionMs: Long,
        isRendering: Boolean,
        wantsPlayback: Boolean,
        playbackSpeed: Float,
    ) {
        synchronized(lock) {
            if (!reportingEnabled) return
            val current = session
            if (current != null && current.playbackInstanceId != playbackInstanceId) {
                finishLocked(current, endPositionMs = null)
            }

            var active = session
            if (active == null) {
                val tracking = resource?.playbackTracking ?: return
                if (!isRendering || playbackInstanceId <= 0L) return
                val newSession =
                    Session(
                        playbackInstanceId = playbackInstanceId,
                        reportingGeneration = reportingGeneration,
                        videoId = resource.videoId,
                        initialTracking = tracking,
                        format = resource.itag,
                    )
                newSession.accumulating = true
                newSession.wasRendering = true
                newSession.segments.onPlay(positionMs)
                newSession.lastRenderingPositionMs = positionMs
                newSession.lastRenderingSampleAtMs = monotonicTimeMs()
                session = newSession
                newSession.pings.trySend(Ping.Start(positionMs.coerceAtLeast(0L)))
                val consumer = scope.launch { consume(newSession) }
                consumerJobs += consumer
                consumer.invokeOnCompletion {
                    synchronized(lock) { consumerJobs -= consumer }
                }
                active = newSession
            }

            if (!wantsPlayback) {
                if (active.accumulating) {
                    active.segments.onPause(positionMs)
                    active.accumulating = false
                    enqueueWatchtimeLocked(active, positionMs, final = false)
                }
                active.wasRendering = false
                active.lastRenderingPositionMs = null
                active.lastRenderingSampleAtMs = null
                return
            }
            if (!isRendering) {
                active.wasRendering = false
                active.lastRenderingPositionMs = positionMs
                active.lastRenderingSampleAtMs = monotonicTimeMs()
                return
            }
            if (!active.wasRendering) skipOverdueFlushes(active)
            if (!active.accumulating) {
                active.segments.onPlay(positionMs)
                active.accumulating = true
            } else if (hasPositionDiscontinuity(active, positionMs, playbackSpeed)) {
                active.segments.onSeek(active.segments.lastKnownPositionMs(), positionMs, continuePlaying = true)
                enqueueWatchtimeLocked(active, positionMs, final = false)
            } else {
                active.segments.onProgress(positionMs)
            }
            active.wasRendering = true
            active.lastRenderingPositionMs = positionMs
            active.lastRenderingSampleAtMs = monotonicTimeMs()
            flushScheduledWatchtime(active, positionMs)
        }
    }

    fun onSeek(
        playbackInstanceId: Long,
        fromPositionMs: Long,
        toPositionMs: Long,
        continuePlaying: Boolean,
    ) {
        synchronized(lock) {
            val active = session?.takeIf { it.playbackInstanceId == playbackInstanceId } ?: return
            active.segments.onSeek(fromPositionMs, toPositionMs, continuePlaying)
            active.accumulating = continuePlaying
            active.lastRenderingPositionMs = null
            active.lastRenderingSampleAtMs = null
            if (abs(toPositionMs - fromPositionMs) >= REAL_SEEK_MIN_MS) {
                enqueueWatchtimeLocked(active, toPositionMs, final = false)
            }
        }
    }

    fun onPlaybackInterrupted(
        playbackInstanceId: Long,
        positionMs: Long,
    ) {
        synchronized(lock) {
            val active = session?.takeIf { it.playbackInstanceId == playbackInstanceId } ?: return
            interruptLocked(active, positionMs)
        }
    }

    fun onPlaybackRecovered(
        previousPlaybackInstanceId: Long,
        playbackInstanceId: Long,
        positionMs: Long,
        format: Int?,
    ) {
        synchronized(lock) {
            val active = session?.takeIf { it.playbackInstanceId == previousPlaybackInstanceId } ?: return
            interruptLocked(active, positionMs)
            active.playbackInstanceId = playbackInstanceId
            active.format = format
        }
    }

    fun onPlaybackEnded(
        playbackInstanceId: Long,
        positionMs: Long,
    ) {
        synchronized(lock) {
            val active = session?.takeIf { it.playbackInstanceId == playbackInstanceId } ?: return
            finishLocked(active, positionMs)
        }
    }

    fun onPlaybackStopped(
        playbackInstanceId: Long,
        positionMs: Long,
    ) {
        synchronized(lock) {
            val active = session?.takeIf { it.playbackInstanceId == playbackInstanceId } ?: return
            finishLocked(active, positionMs)
        }
    }

    suspend fun awaitPendingPings() {
        synchronized(lock) { consumerJobs.toList() }.joinAll()
    }

    private fun flushScheduledWatchtime(
        active: Session,
        positionMs: Long,
    ) {
        val dueAt = active.schedule.flushOffsetMs(active.nextScheduledFlush) ?: return
        if (active.realTimeMs() < dueAt) return
        active.nextScheduledFlush++
        enqueueWatchtimeLocked(active, positionMs, final = false)
    }

    private fun skipOverdueFlushes(active: Session) {
        while (true) {
            val dueAt = active.schedule.flushOffsetMs(active.nextScheduledFlush) ?: return
            if (dueAt > active.realTimeMs()) return
            active.nextScheduledFlush++
        }
    }

    private fun interruptLocked(
        active: Session,
        positionMs: Long,
    ) {
        if (active.accumulating) {
            active.segments.onPause(positionMs)
            active.accumulating = false
            enqueueWatchtimeLocked(active, positionMs, final = false)
        }
        active.wasRendering = false
        active.lastRenderingPositionMs = null
        active.lastRenderingSampleAtMs = null
    }

    private fun hasPositionDiscontinuity(
        active: Session,
        positionMs: Long,
        playbackSpeed: Float,
    ): Boolean {
        val previousPositionMs = active.lastRenderingPositionMs ?: return false
        val previousSampleMs = active.lastRenderingSampleAtMs ?: return false
        return isPlaybackPositionDiscontinuity(
            previousPositionMs = previousPositionMs,
            positionMs = positionMs,
            elapsedRealtimeMs = (monotonicTimeMs() - previousSampleMs).coerceAtLeast(0L),
            playbackSpeed = playbackSpeed,
        )
    }

    private fun enqueueWatchtimeLocked(
        active: Session,
        currentMediaTimeMs: Long,
        final: Boolean,
    ) {
        val drained =
            active.segments.drain(
                currentPositionMs = currentMediaTimeMs,
                continuePlaying = active.accumulating && !final,
            ) ?: return
        active.pings.trySend(
            Ping.Watchtime(
                segments = drained,
                currentMediaTimeMs = currentMediaTimeMs.coerceAtLeast(0L),
                realTimeMs = active.realTimeMs(),
                final = final,
            ),
        )
    }

    private fun finishLocked(
        active: Session,
        endPositionMs: Long?,
    ) {
        if (active.finished) return
        active.finished = true
        if (session === active) session = null
        val lastKnownPositionMs = active.segments.lastKnownPositionMs()
        val end = endPositionMs?.takeIf { it >= 0L }?.coerceAtLeast(lastKnownPositionMs) ?: lastKnownPositionMs
        active.segments.onPause(end)
        active.accumulating = false
        val drained = active.segments.drain(end, continuePlaying = false)
        active.pings.trySend(
            Ping.Watchtime(
                segments =
                    drained
                        ?: WatchTimeSegments.Drained(
                            startSeconds = WatchTimeSegments.formatSeconds(end),
                            endSeconds = WatchTimeSegments.formatSeconds(end),
                            segments = emptyList(),
                        ),
                currentMediaTimeMs = end,
                realTimeMs = active.realTimeMs(),
                final = true,
            ),
        )
        active.pings.close()
    }

    private suspend fun consume(active: Session) {
        if (!isReportingEnabled(active)) {
            Logger.i(REPORTING_TAG, "suppressed phase=tracking generation=${active.reportingGeneration}")
            return
        }
        val initial = active.initialTracking.takeIf(::isFresh)
        val tracking =
            initial
                ?: try {
                    repository.getPlaybackTracking(
                        videoId = active.videoId,
                        clientPlaybackNonce = active.initialTracking.clientPlaybackNonce,
                        playbackSession = active.playbackSession,
                    )
                } catch (_: CancellationException) {
                    return
                } catch (_: Exception) {
                    null
                }
        if (!isReportingEnabled(active)) {
            Logger.i(REPORTING_TAG, "suppressed phase=tracking generation=${active.reportingGeneration}")
            return
        }
        if (tracking == null || tracking.playbackUrl == null) {
            Logger.i(REPORTING_TAG, "start outcome=unavailable generation=${active.reportingGeneration}")
            onPingResult(PlaybackReporterPingResult.Start(active.initialTracking.clientPlaybackNonce, success = false))
            return
        }
        synchronized(lock) {
            if (!active.finished) active.schedule = tracking.toSchedule()
        }

        var opened = false
        var suppressed = false
        for (ping in active.pings) {
            if (suppressed || !isReportingEnabled(active)) {
                if (!suppressed) Logger.i(REPORTING_TAG, "suppressed phase=submit generation=${active.reportingGeneration}")
                suppressed = true
                onPingResult(ping.result(tracking.clientPlaybackNonce, success = false))
                continue
            }
            try {
                val playbackUrl = tracking.playbackUrl
                when (ping) {
                    is Ping.Start -> {
                        Logger.i(REPORTING_TAG, "start attempt generation=${active.reportingGeneration}")
                        opened =
                            repository.registerPlayback(
                                playbackTrackingUrl = playbackUrl ?: continue,
                                clientPlaybackNonce = tracking.clientPlaybackNonce,
                                currentMediaTime = WatchTimeSegments.formatSeconds(ping.currentMediaTimeMs),
                                format = synchronized(lock) { active.format },
                                playbackSession = active.playbackSession,
                            )
                        Logger.i(
                            REPORTING_TAG,
                            "start outcome=${if (opened) "success" else "failure"} generation=${active.reportingGeneration}",
                        )
                        onPingResult(PlaybackReporterPingResult.Start(tracking.clientPlaybackNonce, opened))
                    }

                    is Ping.Watchtime -> {
                        Logger.i(REPORTING_TAG, "watchtime attempt final=${ping.final} generation=${active.reportingGeneration}")
                        val watchtimeUrl = tracking.watchtimeUrl
                        val success =
                            opened &&
                                watchtimeUrl != null &&
                                repository.registerWatchtime(
                                    watchtimeTrackingUrl = watchtimeUrl,
                                    clientPlaybackNonce = tracking.clientPlaybackNonce,
                                    startTimes = ping.segments.startSeconds,
                                    endTimes = ping.segments.endSeconds,
                                    currentMediaTime = WatchTimeSegments.formatSeconds(ping.currentMediaTimeMs),
                                    realTime = WatchTimeSegments.formatSeconds(ping.realTimeMs),
                                    final = ping.final,
                                    format = synchronized(lock) { active.format },
                                    playbackSession = active.playbackSession,
                                )
                        Logger.i(
                            REPORTING_TAG,
                            "watchtime outcome=${if (success) "success" else "failure"} final=${ping.final} generation=${active.reportingGeneration}",
                        )
                        onPingResult(
                            PlaybackReporterPingResult.Watchtime(
                                clientPlaybackNonce = tracking.clientPlaybackNonce,
                                success = success,
                                segments = ping.segments.segments,
                                final = ping.final,
                            ),
                        )
                    }
                }
            } catch (_: CancellationException) {
                return
            } catch (_: Exception) {
                Logger.i(REPORTING_TAG, "${ping.logType()} outcome=exception generation=${active.reportingGeneration}")
                onPingResult(ping.result(tracking.clientPlaybackNonce, success = false))
                if (!opened) return
            }
        }
    }

    private fun isReportingEnabled(active: Session): Boolean =
        synchronized(lock) { reportingEnabled && active.reportingGeneration == reportingGeneration } &&
            repository.isPlaybackReportingEnabled()

    private fun isFresh(tracking: PlaybackTrackingData): Boolean {
        val ageMs = epochTimeMs() - tracking.resolvedAtEpochMs
        return ageMs in 0L..TRACKING_MAX_AGE_MS && tracking.playbackUrl != null
    }

    private fun PlaybackTrackingData.toSchedule() =
        WatchTimeSchedule(
            scheduledSeconds = scheduledFlushWalltimeSeconds,
            defaultIntervalSeconds = defaultFlushIntervalSeconds,
        )

    companion object {
        fun create(
            scope: CoroutineScope,
            repository: YouTubeRepository,
        ) = YouTubePlaybackReporter(scope, repository)

        private val monotonicTimeOrigin = TimeSource.Monotonic.markNow()
        private const val REPORTING_TAG = "YouTubeReporter"
        private const val REAL_SEEK_MIN_MS = 1_000L
        private const val TRACKING_MAX_AGE_MS = 60L * 60L * 1000L
    }
}

internal sealed interface PlaybackReporterPingResult {
    val clientPlaybackNonce: String
    val success: Boolean

    data class Start(
        override val clientPlaybackNonce: String,
        override val success: Boolean,
    ) : PlaybackReporterPingResult

    data class Watchtime(
        override val clientPlaybackNonce: String,
        override val success: Boolean,
        val segments: List<Pair<Long, Long>>,
        val final: Boolean,
    ) : PlaybackReporterPingResult
}

private fun YouTubePlaybackReporter.Ping.logType(): String =
    when (this) {
        is YouTubePlaybackReporter.Ping.Start -> "start"
        is YouTubePlaybackReporter.Ping.Watchtime -> "watchtime"
    }

private fun YouTubePlaybackReporter.Ping.result(
    clientPlaybackNonce: String,
    success: Boolean,
): PlaybackReporterPingResult =
    when (this) {
        is YouTubePlaybackReporter.Ping.Start -> {
            PlaybackReporterPingResult.Start(clientPlaybackNonce, success)
        }

        is YouTubePlaybackReporter.Ping.Watchtime -> {
            PlaybackReporterPingResult.Watchtime(clientPlaybackNonce, success, segments.segments, final)
        }
    }

internal fun isPlaybackPositionDiscontinuity(
    previousPositionMs: Long,
    positionMs: Long,
    elapsedRealtimeMs: Long,
    playbackSpeed: Float,
): Boolean {
    val positionDeltaMs = positionMs - previousPositionMs
    val expectedAdvanceMs = (elapsedRealtimeMs.coerceAtLeast(0L) * playbackSpeed.coerceIn(0.1f, 4f)).toLong()
    return positionDeltaMs < -POSITION_DISCONTINUITY_TOLERANCE_MS ||
        positionDeltaMs > expectedAdvanceMs + POSITION_DISCONTINUITY_TOLERANCE_MS
}

private const val POSITION_DISCONTINUITY_TOLERANCE_MS = 1_500L
