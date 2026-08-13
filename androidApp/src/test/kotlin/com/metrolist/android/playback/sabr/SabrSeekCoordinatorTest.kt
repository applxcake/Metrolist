package com.metrolist.android.playback.sabr

import com.metrolist.shared.api.innertube.sabr.SabrChunk
import org.junit.Assert.assertEquals
import org.junit.Test

class SabrSeekCoordinatorTest {
    @Test
    fun seekToZeroDoesNotLeakIntoLaterDataSourceOpen() {
        val coordinator = SabrSeekCoordinator()
        coordinator.requestSeek("video", 60_000L)

        assertEquals(0L, coordinator.initialPlayerTimeMs("video", bytePosition = 0L, durationMs = 120_000L))
        assertEquals(0L, coordinator.initialPlayerTimeMs("video", bytePosition = 10L, durationMs = 120_000L))
    }

    @Test
    fun knownByteRangeMapsToProtocolPreroll() {
        val coordinator = SabrSeekCoordinator()
        coordinator.recordChunk(
            "video",
            SabrChunk(
                data = ByteArray(10),
                startRange = 100L,
                isInitialization = false,
                sequenceNumber = 6,
                startMs = 60_000L,
                durationMs = 10_000L,
            ),
        )

        assertEquals(50_000L, coordinator.initialPlayerTimeMs("video", bytePosition = 105L, durationMs = 120_000L))
    }

    @Test
    fun clearRemovesAllProfileIndependentByteMappings() {
        val coordinator = SabrSeekCoordinator()
        coordinator.recordChunk(
            "video",
            SabrChunk(
                data = ByteArray(10),
                startRange = 100L,
                isInitialization = false,
                sequenceNumber = 6,
                startMs = 60_000L,
                durationMs = 10_000L,
            ),
        )

        coordinator.clear()

        assertEquals(0L, coordinator.initialPlayerTimeMs("video", bytePosition = 105L, durationMs = 120_000L))
    }
}
