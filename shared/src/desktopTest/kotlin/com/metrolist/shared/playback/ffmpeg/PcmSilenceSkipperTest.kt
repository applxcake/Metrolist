package com.metrolist.shared.playback.ffmpeg

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PcmSilenceSkipperTest {
    @Test
    fun batchedNoisePreservesPcmAndSkipClockAcrossChunkBoundaries() {
        val noise = ByteArray(1_000 * 4) { if (it % 2 == 1) 16 else 7 }
        val input = noise + ByteArray(150 * 4) + noise + ByteArray(250 * 4) + noise

        fun process(chunkBytes: Int): Pair<ByteArray, List<Pair<Long, Long>>> {
            val skipper = PcmSilenceSkipper(1_000, 2)
            val skips = mutableListOf<Pair<Long, Long>>()
            val output = mutableListOf<Byte>()
            for (offset in input.indices step chunkBytes) {
                output +=
                    skipper
                        .process(input.copyOfRange(offset, minOf(input.size, offset + chunkBytes)), true, true) { at, count ->
                            skips += at to count
                        }.toList()
            }
            output += skipper.drain().toList()
            return output.toByteArray() to skips
        }
        val whole = process(input.size)
        val split = process(124)
        assertContentEquals(whole.first, split.first)
        assertEquals(whole.second, split.second)
        assertEquals(listOf(1_020L to 80L, 2_090L to 80L, 2_110L to 80L), whole.second)
    }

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
