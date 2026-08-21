package com.metrolist.shared.youtube

import com.metrolist.innertubex.InnerTubeLogEvent
import com.metrolist.innertubex.InnerTubeLogLevel
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.logging.MetrolistInnerTubeLogger
import com.metrolist.shared.youtube.playback.MetrolistPlayerConfigRepository
import com.metrolist.shared.youtube.playback.PlaybackEventKind
import com.metrolist.shared.youtube.playback.PlaybackEventLog
import com.russhwolf.settings.MapSettings
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class InnerTubeAdaptersTest {
    private lateinit var settings: Settings

    @BeforeTest
    fun setUp() {
        settings = Settings(MapSettings())
        Settings.replaceSharedForTest(settings)
        PlaybackEventLog.clear()
    }

    @AfterTest
    fun tearDown() {
        PlaybackEventLog.clear()
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun playerConfigRepositoryDelegatesToSettings() {
        settings.githubNTransformEnabled = false
        settings.githubNTransformConfigUrl = "https://config.example/player.json"

        assertFalse(MetrolistPlayerConfigRepository.enabled)
        assertEquals("https://config.example/player.json", MetrolistPlayerConfigRepository.sourceUrl)
        assertEquals(Settings.DEFAULT_FARADAY_PLAYER_CONFIG_URL, MetrolistPlayerConfigRepository.defaultSourceUrl)

        MetrolistPlayerConfigRepository.cachedJson = "{}"
        MetrolistPlayerConfigRepository.cachedAtMs = 123L
        MetrolistPlayerConfigRepository.cachedSourceUrl = "https://cache.example/player.json"
        MetrolistPlayerConfigRepository.cachedEtag = "etag"

        assertEquals("{}", settings.playerConfigRemoteJson)
        assertEquals(123L, settings.playerConfigRemoteFetchedAt)
        assertEquals("https://cache.example/player.json", settings.playerConfigRemoteSourceUrl)
        assertEquals("etag", settings.playerConfigRemoteEtag)
    }

    @Test
    fun sabrLoggerForwardsSafeStructuredEvent() {
        MetrolistInnerTubeLogger.log(
            InnerTubeLogEvent(
                level = InnerTubeLogLevel.ERROR,
                tag = "SabrAudioStream",
                message = "SABR stream failed",
                mediaId = "video-id",
                details = mapOf("httpStatus" to "403"),
            ),
        )

        val event = PlaybackEventLog.events.value.single()
        assertEquals(PlaybackEventKind.SABR, event.kind)
        assertEquals("video-id", event.videoId)
        assertEquals("403", event.details["httpStatus"])
        assertEquals("SABR stream failed", event.message)
    }

    @Test
    fun generalLoggerForwardsSafeMessage() {
        MetrolistInnerTubeLogger.log(
            InnerTubeLogEvent(
                level = InnerTubeLogLevel.ERROR,
                tag = "InnerTube",
                message = "Request failed",
            ),
        )

        val event = PlaybackEventLog.events.value.single()
        assertEquals("[InnerTube] Request failed", event.message)
    }
}
