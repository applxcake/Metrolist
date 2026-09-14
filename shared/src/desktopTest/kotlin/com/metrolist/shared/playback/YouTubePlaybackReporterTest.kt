package com.metrolist.shared.playback

import com.metrolist.innertubex.InnerTube
import com.metrolist.innertubex.extraction.PlaybackTrackingData
import com.metrolist.shared.api.YouTubeRepository
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock

class YouTubePlaybackReporterTest {
    @Test
    fun overlappingPlayersReportSeparateListensAndCloseEachOnce() =
        runBlocking {
            val requests = mutableListOf<Url>()
            val client =
                HttpClient(
                    MockEngine { request ->
                        synchronized(requests) { requests += request.url }
                        respond("", HttpStatusCode.NoContent)
                    },
                )
            val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
            val previousPauseHistory = Settings.shared.pauseListenHistory
            Settings.shared.pauseListenHistory = false
            try {
                val repository = YouTubeRepository(InnerTube(client))
                val outgoing = YouTubePlaybackReporter(scope, repository)
                val incoming = YouTubePlaybackReporter(scope, repository)
                outgoing.onPlaybackSample(1L, trackedResource("outgoing"), 0L, true, true, 1f)
                incoming.onPlaybackSample(2L, trackedResource("incoming"), 0L, true, true, 1f)
                outgoing.onPlaybackSample(1L, trackedResource("outgoing"), 1_000L, true, true, 1f)
                incoming.onPlaybackSample(2L, trackedResource("incoming"), 1_000L, true, true, 1f)
                outgoing.onPlaybackStopped(1L, 1_000L)
                incoming.onPlaybackStopped(2L, 1_000L)
                outgoing.awaitPendingPings()
                incoming.awaitPendingPings()

                val recorded = synchronized(requests) { requests.toList() }
                for (cpn in listOf("outgoing", "incoming")) {
                    assertEquals(
                        1,
                        recorded.count { it.encodedPath == "/api/stats/playback" && it.parameters["cpn"] == cpn },
                    )
                    assertEquals(
                        1,
                        recorded.count { it.encodedPath == "/api/stats/watchtime" && it.parameters["cpn"] == cpn },
                    )
                }
            } finally {
                Settings.shared.pauseListenHistory = previousPauseHistory
                scope.cancel()
                client.close()
            }
        }

    @Test
    fun detectsRecoveryJumpThatWouldFabricateWatchtime() {
        assertTrue(
            isPlaybackPositionDiscontinuity(
                previousPositionMs = 0L,
                positionMs = 60_000L,
                elapsedRealtimeMs = 50L,
                playbackSpeed = 1f,
            ),
        )
    }

    @Test
    fun acceptsNormalProgressAtPlaybackSpeed() {
        assertFalse(
            isPlaybackPositionDiscontinuity(
                previousPositionMs = 10_000L,
                positionMs = 12_000L,
                elapsedRealtimeMs = 1_000L,
                playbackSpeed = 2f,
            ),
        )
    }

    @Test
    fun detectsLargeBackwardJump() {
        assertTrue(
            isPlaybackPositionDiscontinuity(
                previousPositionMs = 60_000L,
                positionMs = 40_000L,
                elapsedRealtimeMs = 50L,
                playbackSpeed = 1f,
            ),
        )
    }

    private fun trackedResource(cpn: String) =
        PlaybackResource(
            videoId = cpn,
            url = "https://music.youtube.com/media",
            headers = emptyMap(),
            loudnessDb = null,
            expiresAt = null,
            playbackTracking =
                PlaybackTrackingData(
                    clientPlaybackNonce = cpn,
                    playbackUrl = "https://music.youtube.com/api/stats/playback",
                    watchtimeUrl = "https://music.youtube.com/api/stats/watchtime",
                    scheduledFlushWalltimeSeconds = emptyList(),
                    defaultFlushIntervalSeconds = null,
                    resolvedAtEpochMs = Clock.System.now().toEpochMilliseconds(),
                ),
        )
}
