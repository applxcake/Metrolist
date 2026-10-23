package com.metrolist.android.playback.automix

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class AutomixTapAudioProcessorTest {
    @Test
    fun rejectsNonPcm16() {
        val processor = AutomixTapAudioProcessor()
        val format = processor.configure(AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_FLOAT))
        assertEquals(AudioProcessor.AudioFormat.NOT_SET, format)
    }

    @Test
    fun passesAudioThroughUntouchedWhenNotCapturing() {
        val processor = AutomixTapAudioProcessor()
        processor.stopCapture()
        processor.configure(AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)

        val input = ByteBuffer.allocateDirect(8).order(ByteOrder.nativeOrder())
        input.putShort(100)
        input.putShort(200)
        input.putShort(300)
        input.putShort(400)
        input.flip()

        processor.queueInput(input)
        val output = processor.output.order(ByteOrder.nativeOrder())
        assertEquals(8, output.remaining())
        assertEquals(100.toShort(), output.short)
        assertEquals(200.toShort(), output.short)
        assertEquals(300.toShort(), output.short)
        assertEquals(400.toShort(), output.short)

        val captured = processor.getCapturedPcm()
        assertEquals(0, captured.size)
    }

    @Test
    fun capturesDownsampledMonoWhenCapturing() {
        val processor = AutomixTapAudioProcessor(bufferDurationSeconds = 1)
        processor.configure(AudioProcessor.AudioFormat(44100, 2, C.ENCODING_PCM_16BIT))
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        processor.startCapture()

        // 4 stereo frames (8 samples = 16 bytes). Downsample step from 44100 to 11025 is 4.
        val input = ByteBuffer.allocateDirect(16).order(ByteOrder.nativeOrder())
        input.putShort(1000)
        input.putShort(1000)
        input.putShort(2000)
        input.putShort(2000)
        input.putShort(3000)
        input.putShort(3000)
        input.putShort(4000)
        input.putShort(4000)
        input.flip()

        processor.queueInput(input)

        val captured = processor.getCapturedPcm()
        assertTrue(captured.isNotEmpty())
        assertEquals(1000, captured[0].toInt())

        processor.stopCapture()
        val nextInput = ByteBuffer.allocateDirect(8).order(ByteOrder.nativeOrder())
        nextInput.putShort(5000)
        nextInput.putShort(5000)
        nextInput.flip()
        processor.queueInput(nextInput)

        // Capture count should not increase after stopCapture
        assertEquals(captured.size, processor.getCapturedPcm().size)
    }
}
