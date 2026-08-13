package com.metrolist.android.playback.sabr

import com.metrolist.shared.api.innertube.sabr.SabrResponseDiagnostics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SabrPlaybackDiagnosticsTest {
    @Test
    fun recoveryPreservesCountersAndRecordsTokenRefresh() {
        val diagnostics = SabrPlaybackDiagnostics()
        diagnostics.begin("video", "WEB_SABR__nopo")
        diagnostics.recordResponse("video", response(requestNumber = 2, bytes = 100))
        diagnostics.recordBytes("video", 60)
        diagnostics.recordTokenRefresh("video")
        diagnostics.begin("video", "WEB_SABR__po", preserveExisting = true)
        diagnostics.recordResponse("video", response(requestNumber = 0, bytes = 200))
        diagnostics.recordBytes("video", 90)

        val snapshot = requireNotNull(diagnostics.snapshot("video"))
        assertEquals(1, snapshot.tokenRefreshCount)
        assertEquals(4, snapshot.umpRequestCount)
        assertEquals(150, snapshot.bytesTransferred)
        assertEquals(4, snapshot.segmentCount)
        assertEquals(PlaybackTokenSource.ANDROID_WEBVIEW, snapshot.tokenSource)
    }

    @Test
    fun newCaseReplacesPriorTelemetryAndClearRemovesIt() {
        val diagnostics = SabrPlaybackDiagnostics()
        diagnostics.begin("video", "WEB_SABR__po")
        diagnostics.recordBytes("video", 25)
        diagnostics.begin("video", "WEB_REMIX_SABR__nopo")

        assertEquals(0L, diagnostics.snapshot("video")?.bytesTransferred)
        assertEquals(PlaybackTokenSource.NONE, diagnostics.snapshot("video")?.tokenSource)
        diagnostics.clear("video")
        assertNull(diagnostics.snapshot("video"))
    }

    private fun response(
        requestNumber: Int,
        bytes: Long,
    ) = SabrResponseDiagnostics(
        requestNumber = requestNumber,
        requestPlayerTimeMs = 0,
        observedPlaybackPositionMs = 0,
        bufferedRanges = emptyList(),
        receivedSequences = listOf(requestNumber),
        receivedStartRanges = emptyList(),
        receivedContentLengths = emptyList(),
        initializationReceived = requestNumber == 0,
        playbackCookieSize = 0,
        contextTypes = emptySet(),
        activeContextTypes = emptySet(),
        targetAudioReadaheadMs = 0,
        minAudioReadaheadMs = 0,
        maxTimeSinceLastRequestMs = 0,
        backoffTimeMs = 0,
        selectedMediaBytes = bytes,
        cumulativeMediaBytes = bytes,
        selectedSegmentCount = 1,
        cumulativeSegmentCount = requestNumber + 1,
    )
}
