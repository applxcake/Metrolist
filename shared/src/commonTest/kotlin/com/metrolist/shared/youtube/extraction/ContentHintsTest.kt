package com.metrolist.shared.youtube.extraction

import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.diagnosticSummary
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.extraction.models.automaticVideoMaxHeight
import com.metrolist.shared.youtube.extraction.models.toContentHints
import com.metrolist.shared.youtube.playback.PlaybackBandwidthMeter
import com.metrolist.shared.youtube.playback.PlaybackNetworkState
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import com.russhwolf.settings.MapSettings
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContentHintsTest {
    @Test
    fun audioOnlyPlaybackOfVideoTracksKeepsContentMetadataWithoutRequiringVideoClients() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
        try {
            for (type in listOf("MUSIC_VIDEO_TYPE_OMV", "MUSIC_VIDEO_TYPE_UGC", "MUSIC_VIDEO_TYPE_LIVE")) {
                val song =
                    SongItem(
                        id = "video",
                        title = "Video",
                        thumbnail = null,
                        artists = emptyList(),
                        album = null,
                        musicVideoType = type,
                        isExplicit = true,
                        endpointParams = "playback-params",
                    )
                val defaultHints = song.toContentHints()
                assertTrue(defaultHints.wantVideo)
                assertEquals(defaultHints.copy(wantVideo = false), song.toContentHints(wantVideo = false))
                assertEquals(defaultHints, song.toContentHints(wantVideo = true))
            }
        } finally {
            Settings.replaceSharedForTest(null)
        }
    }

    @AfterTest
    fun resetNetworkState() {
        PlaybackNetworkStateStore.publish(PlaybackNetworkState(scope = "wifi", connected = true))
        PlaybackBandwidthMeter.reset()
    }

    @Test
    fun diagnosticSummaryDoesNotExposeSourceMetadata() {
        val summary =
            ContentHints(
                endpointParams = "private-endpoint-params",
            ).diagnosticSummary()

        assertFalse("private-endpoint-params" in summary)
        assertFalse("private-id" in summary)
        assertFalse("private-title" in summary)
        assertTrue("endpointParamsPresent=true" in summary)
        assertTrue("maxVideoHeight=null" in summary)
    }

    @Test
    fun automaticVideoHeightUsesBandwidthAndNetworkScope() {
        PlaybackNetworkStateStore.publish(PlaybackNetworkState(scope = "wifi", connected = true))
        PlaybackBandwidthMeter.reset(20_000_000L)
        assertEquals(2160, automaticVideoMaxHeight(deviceMaxHeight = 2160))
        assertEquals(1080, automaticVideoMaxHeight(deviceMaxHeight = 1080))
        assertEquals(1440, automaticVideoMaxHeight(deviceMaxHeight = 1440))

        PlaybackBandwidthMeter.reset(9_000_000L)
        assertEquals(1440, automaticVideoMaxHeight(deviceMaxHeight = 2160))
        assertEquals(1080, automaticVideoMaxHeight(deviceMaxHeight = 1080))

        PlaybackBandwidthMeter.reset(6_000_000L)
        assertEquals(1080, automaticVideoMaxHeight(deviceMaxHeight = 2160))

        PlaybackBandwidthMeter.reset(3_000_000L)
        assertEquals(720, automaticVideoMaxHeight(deviceMaxHeight = 2160))

        PlaybackBandwidthMeter.reset(1_000_000L)
        assertEquals(480, automaticVideoMaxHeight(deviceMaxHeight = 2160))

        PlaybackNetworkStateStore.publish(PlaybackNetworkState(scope = "cellular", connected = true))
        PlaybackBandwidthMeter.reset(50_000_000L)
        assertEquals(720, automaticVideoMaxHeight(deviceMaxHeight = 2160))
    }
}
