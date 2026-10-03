package com.metrolist.android.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import com.metrolist.shared.equalizer.EqualizerProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class EqualizerAudioProcessorTest {
    @Test
    fun activeProfileShapesPcmAndDisabledProfilePassesThrough() {
        var profile: EqualizerProfile? = EqualizerProfile("half", "half", emptyList(), preamp = -6.0206)
        val processor = EqualizerAudioProcessor { profile }
        processor.configure(AudioProcessor.AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT))
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)

        fun process(sample: Short): Short {
            processor.queueInput(ByteBuffer.allocateDirect(2).order(ByteOrder.nativeOrder()).putShort(0, sample))
            return processor.output.getShort(0)
        }

        assertEquals(500.toShort(), process(1000))
        profile = null
        assertEquals(1000.toShort(), process(1000))
    }

    @Test
    fun floatPcmBypassesProcessor() {
        val processor = EqualizerAudioProcessor { null }
        processor.configure(AudioProcessor.AudioFormat(48_000, 2, C.ENCODING_PCM_FLOAT))
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        assertFalse(processor.isActive)
    }
}
