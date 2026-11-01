package com.metrolist.shared.api

import com.metrolist.innertubex.InnerTube
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class YouTubePlaybackTrackingTest {
    @Test
    fun trackingUrlValidationPreventsRequestsOutsideAllowedHttpsEndpoints() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()).apply { pauseListenHistory = false })
            val engine = MockEngine { respond("") }
            val client = HttpClient(engine)
            val tube = InnerTube(client, retryDelay = {}).apply { cookie = "SAPISID=original" }
            try {
                val tracking = YouTubePlaybackTracking(tube)
                val session = tracking.playbackTrackingSession()
                val invalidUrls =
                    listOf(
                        "http://music.youtube.com/api/stats/playback",
                        "https://music.youtube.com.evil.example/api/stats/playback",
                        "https://evil-music.youtube.com/api/stats/playback",
                        "https://youtube.com/api/stats/playback",
                        "https://user@music.youtube.com/api/stats/playback",
                        "https://user:password@s.youtube.com/api/stats/playback",
                        "https://music.youtube.com:444/api/stats/playback",
                        "https://music.youtube.com/api/stats/other",
                        "https://music.youtube.com/api/stats/playback/extra",
                    )
                for (url in invalidUrls) {
                    assertEquals(false, tracking.registerPlayback(url, "nonce", "0", null, session), url)
                    assertEquals(false, tracking.registerWatchtime(url, "nonce", "0", "1", "1", "1", false, null, session), url)
                    assertEquals(0, engine.requestHistory.size, url)
                }
                for (host in listOf("music.youtube.com", "s.youtube.com")) {
                    assertEquals(true, tracking.registerPlayback("https://$host/api/stats/playback", "nonce", "0", null, session))
                    assertEquals(
                        true,
                        tracking.registerWatchtime("https://$host/api/stats/watchtime", "nonce", "0", "1", "1", "1", false, null, session),
                    )
                }
                assertEquals(4, engine.requestHistory.size)
                engine.requestHistory.forEach { assertNotNull(it.headers[HttpHeaders.Authorization]) }
            } finally {
                tube.close()
                client.close()
                Settings.replaceSharedForTest(null)
            }
        }
}
