package com.metrolist.shared.playback

import com.metrolist.innertubex.extraction.generateClientPlaybackNonce
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.innertube.LiveInnerTubeSuite
import com.metrolist.shared.youtube.innertube.withLiveInnerTubeClient
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.TimeSource

class LivePlaybackTrackingApiProbeTest {
    @Test
    fun persistedDelayedReportsReplayIntoAuthenticatedHistory() =
        runBlocking {
            if (!enabled()) return@runBlocking

            requireReportingPreferences()
            val token = LiveInnerTubeSuite.requireToken()
            Settings.replaceSharedForTest(Settings(MapSettings()))
            try {
                withLiveInnerTubeClient(token) { _, innerTube ->
                    val repository = YouTubeRepository(innerTube)
                    val videoId = videoId()
                    val before = assertNotNull(repository.historyHeadId(), "Authenticated history must be readable before sending reports")
                    println("Synthetic reconnect probe: history head before=$before")
                    if (before == videoId) {
                        fail(
                            "Live playback tracking API probe target $videoId is already the YouTube Music history head; " +
                                "choose a different LIVE_PLAYBACK_TRACKING_VIDEO_ID.",
                        )
                    }
                    val metadata =
                        assertNotNull(
                            repository.getSongPlayerInformation(videoId),
                            "Target metadata must be readable before sending reports",
                        )
                    println(
                        "Synthetic delayed playback probe: target=$videoId " +
                            "title=${metadata.title} durationSeconds=${metadata.durationSeconds}; " +
                            "no actual audio is played",
                    )

                    assertTrue(PendingYouTubePlaybackReportStore.all().isEmpty(), "Refusing to send unrelated queued listens")
                    val accountKey = assertNotNull(repository.playbackReportingAccountKey(), "Authenticated profile identity required")
                    val clock = TimeSource.Monotonic.markNow()
                    delay(PLAYBACK_DELAY_MS)
                    val playedMs = clock.elapsedNow().inWholeMilliseconds
                    val nonce = generateClientPlaybackNonce()
                    val report =
                        PendingYouTubePlaybackReport(
                            id = "$accountKey:$nonce",
                            accountKey = accountKey,
                            videoId = videoId,
                            clientPlaybackNonce = nonce,
                            format = null,
                            pings =
                                listOf(
                                    PendingYouTubePlaybackPing.Start(0L, 0L),
                                    PendingYouTubePlaybackPing.Watchtime(
                                        offsetMs = playedMs,
                                        startSeconds = "0.0",
                                        endSeconds = WatchTimeSegments.formatSeconds(playedMs),
                                        currentMediaTimeMs = playedMs,
                                        realTimeMs = playedMs,
                                        final = true,
                                        segments = listOf(0L to playedMs),
                                    ),
                                ),
                        )
                    val replayJob = SupervisorJob(coroutineContext[Job])
                    val replayScope = CoroutineScope(coroutineContext + replayJob)
                    try {
                        PendingYouTubePlaybackReportStore.upsert(report)
                        delay(SUBMISSION_DELAY_MS)
                        println("Synthetic reconnect probe: replaying persisted 15s listen after ${clock.elapsedNow().inWholeSeconds}s")
                        Settings.shared.queueYouTubeHistoryWhenOffline = true
                        val reporter = YouTubePlaybackReporter(replayScope, repository)
                        withTimeout(120_000L) { reporter.awaitPendingPings() }
                        assertTrue(PendingYouTubePlaybackReportStore.all().isEmpty(), "Replay did not acknowledge every pending request")
                    } finally {
                        withContext(NonCancellable) {
                            try {
                                replayJob.cancelAndJoin()
                            } finally {
                                PendingYouTubePlaybackReportStore.remove(report.id)
                            }
                        }
                    }

                    repeat(HISTORY_POLL_ATTEMPTS) { attempt ->
                        val head = repository.historyHeadId()
                        println("Synthetic reconnect probe: poll=${attempt + 1} history head=$head")
                        if (head == videoId && head != before) return@withLiveInnerTubeClient
                        if (attempt < HISTORY_POLL_ATTEMPTS - 1) delay(HISTORY_POLL_DELAY_MS)
                    }
                    error(
                        "Delayed synthetic playback tracking returned HTTP success but did not move $videoId " +
                            "to the top of YouTube Music history",
                    )
                }
            } finally {
                withContext(NonCancellable) {
                    Settings.replaceSharedForTest(null)
                }
            }
        }

    private suspend fun YouTubeRepository.historyHeadId(): String? =
        getHistory()
            .firstOrNull()
            ?.song
            ?.id

    private fun enabled(): Boolean =
        listOf(
            System.getProperty("runLivePlaybackTrackingHistoryTest"),
            System.getenv("RUN_LIVE_PLAYBACK_TRACKING_HISTORY_TEST"),
        ).any { it.equals("true", ignoreCase = true) || it == "1" }

    private fun requireReportingPreferences() {
        if (Settings.shared.pauseListenHistory) {
            fail(
                "Live playback tracking API probe requires pauseListenHistory=false; " +
                    "refusing to mutate persisted settings.",
            )
        }
        if (!Settings.shared.ytmSync) {
            fail(
                "Live playback tracking API probe requires ytmSync=true so history can be preflighted; " +
                    "refusing to mutate persisted settings.",
            )
        }
    }

    private fun videoId(): String =
        listOf(
            System.getenv("LIVE_PLAYBACK_TRACKING_VIDEO_ID"),
            System.getProperty("livePlaybackTrackingVideoId"),
        ).firstOrNull { !it.isNullOrBlank() }
            ?: fail(
                "LIVE_PLAYBACK_TRACKING_VIDEO_ID or -DlivePlaybackTrackingVideoId is required " +
                    "for the synthetic playback tracking API probe.",
            )

    private companion object {
        const val PLAYBACK_DELAY_MS = 15_000L
        const val SUBMISSION_DELAY_MS = 45_000L
        const val HISTORY_POLL_ATTEMPTS = 12
        const val HISTORY_POLL_DELAY_MS = 5_000L
    }
}
