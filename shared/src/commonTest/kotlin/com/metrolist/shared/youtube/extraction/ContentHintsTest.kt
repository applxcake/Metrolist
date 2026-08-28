package com.metrolist.shared.youtube.extraction

import com.metrolist.innertubex.extraction.ContentHints
import com.metrolist.innertubex.extraction.diagnosticSummary
import com.metrolist.shared.youtube.extraction.models.automaticVideoMaxHeight
import com.metrolist.shared.youtube.playback.PlaybackBandwidthMeter
import com.metrolist.shared.youtube.playback.PlaybackNetworkState
import com.metrolist.shared.youtube.playback.PlaybackNetworkStateStore
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ContentHintsTest {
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
        assertEquals(1080, automaticVideoMaxHeight())

        PlaybackBandwidthMeter.reset(8_000_000L)
        assertEquals(1080, automaticVideoMaxHeight())

        PlaybackBandwidthMeter.reset(3_000_000L)
        assertEquals(720, automaticVideoMaxHeight())

        PlaybackBandwidthMeter.reset(1_000_000L)
        assertEquals(480, automaticVideoMaxHeight())

        PlaybackNetworkStateStore.publish(PlaybackNetworkState(scope = "cellular", connected = true))
        PlaybackBandwidthMeter.reset(50_000_000L)
        assertEquals(720, automaticVideoMaxHeight())
    }
}
