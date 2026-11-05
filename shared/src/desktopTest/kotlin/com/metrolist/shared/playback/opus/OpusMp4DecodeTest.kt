package com.metrolist.shared.playback.opus

import com.metrolist.shared.playback.ffmpeg.AudioDecoder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OpusMp4DecodeTest {
    @Test
    fun remuxedPacketsDecodeToTheSamePcmAndRemainSeekable() {
        val webm = opusWebmFixture()
        val mp4 = OpusMp4Remuxer.remux(webm)
        val expected = decode(webm)
        val actual = decode(mp4)
        // FFmpeg can emit decoded packet padding beyond the MP4 presentation duration.
        val paddingBytes = WebmOpusDemuxer.demux(webm).discardSamples * 2 * 2
        assertEquals(expected.size + paddingBytes, actual.size)
        assertContentEquals(expected, actual.copyOf(expected.size))

        val sought = decode(mp4, seekMs = 1000L)
        // The desktop decoder seeks to a complete 20 ms packet, not an individual PCM sample.
        assertTrue(sought.size in (48_000 - 960) * 4..(48_000 + 960) * 4 + paddingBytes)
        val samples = ByteBuffer.wrap(sought).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        var energy = 0.0
        val count = samples.remaining()
        while (samples.hasRemaining()) {
            val value = samples.get().toDouble()
            energy += value * value
        }
        assertTrue(sqrt(energy / count) / Short.MAX_VALUE in 0.04..0.09)
    }

    private fun decode(
        bytes: ByteArray,
        seekMs: Long? = null,
    ): ByteArray {
        val decoder = AudioDecoder(ByteArrayInputStream(bytes), maximumSize = bytes.size)
        try {
            assertEquals(48_000, decoder.sampleRate)
            assertEquals(2, decoder.audioChannels)
            if (seekMs != null) decoder.seekTo(seekMs)
            val pcm = ByteArrayOutputStream()
            while (true) {
                val frame = decoder.readPCMFrame() ?: break
                if (pcm.size() == 0 && seekMs != null) assertTrue(abs(decoder.getCurrentPosition() - seekMs) <= 20)
                pcm.write(frame)
            }
            return pcm.toByteArray()
        } finally {
            decoder.close()
        }
    }
}
