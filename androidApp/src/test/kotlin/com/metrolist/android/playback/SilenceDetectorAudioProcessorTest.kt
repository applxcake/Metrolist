package com.metrolist.android.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SilenceDetectorAudioProcessorTest {
    @Test fun detectsAcrossBuffersWithoutDroppingPcmAndResetsOnNoiseFlushAndDisable() {
        val processor = SilenceDetectorAudioProcessor()
        processor.configure(AudioProcessor.AudioFormat(1_000, 2, C.ENCODING_PCM_16BIT))
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        processor.enabled = true
        repeat(2) {
            processor.queueInput(ByteBuffer.allocateDirect(4_000))
            assertEquals(4_000, processor.output.remaining())
        }
        assertTrue(processor.isSilent())
        processor.queueInput(ByteBuffer.allocateDirect(4).order(ByteOrder.LITTLE_ENDIAN).putShort(2, 256))
        assertFalse(processor.isSilent())
        processor.queueInput(ByteBuffer.allocateDirect(8_000))
        assertTrue(processor.isSilent())
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        assertFalse(processor.isSilent())
        processor.queueInput(ByteBuffer.allocateDirect(8_000))
        processor.enabled = false
        processor.queueInput(ByteBuffer.allocateDirect(4))
        processor.enabled = true
        assertFalse(processor.isSilent())
    }
}
