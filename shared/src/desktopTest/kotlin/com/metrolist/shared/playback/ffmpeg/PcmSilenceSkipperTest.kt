package com.metrolist.shared.playback.ffmpeg

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PcmSilenceSkipperTest {
    @Test fun preservesShortGapsAndNoiseInEitherChannelAcrossBuffers() {
        val skipper = PcmSilenceSkipper(1_000, 2)
        val silence = ByteArray(99 * 4)
        val rightNoise = byteArrayOf(0, 0, 0, 8)
        assertEquals(0, skipper.process(silence, true, true) { _, _ -> error("Short silence skipped") }.size)
        assertContentEquals(silence + rightNoise, skipper.process(rightNoise, true, true) { _, _ -> error("Noise skipped") })
        assertFalse(skipper.isLongSilence)
    }

    @Test fun compressesAcrossBuffersAndCapsRetainedSilenceAtTwoSeconds() {
        val skipper = PcmSilenceSkipper(1_000, 1)
        var removed = 0L
        var written = 0
        repeat(120) {
            written += skipper.process(ByteArray(200), true, true) { _, frames -> removed += frames }.size
        }
        assertEquals(4_000, written)
        assertEquals(10_000L, removed)
        assertTrue(skipper.isLongSilence)
        skipper.reset()
        assertFalse(skipper.isLongSilence)
        assertEquals(40, skipper.process(ByteArray(200), true, false) { _, _ -> }.size)
    }

    @Test fun disableAndEofKeepBufferedAudioAndDoNotDetectInstantWhenDisabled() {
        val skipper = PcmSilenceSkipper(1_000, 1)
        val pending = ByteArray(100)
        skipper.process(pending, true, true) { _, _ -> }
        assertContentEquals(pending + pending, skipper.process(pending, false, true) { _, _ -> error("Disabled") })
        skipper.process(pending, true, false) { _, _ -> }
        assertContentEquals(pending, skipper.drain())
        assertEquals(0, skipper.drain().size)
        assertFalse(skipper.isLongSilence)
    }
}
