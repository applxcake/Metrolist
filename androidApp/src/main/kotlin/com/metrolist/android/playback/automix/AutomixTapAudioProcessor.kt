package com.metrolist.android.playback.automix

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max

/**
 * Taps a rolling ring buffer of downsampled mono PCM audio from the ExoPlayer pipeline
 * without modifying or delaying the passthrough audio stream.
 */
@OptIn(UnstableApi::class)
class AutomixTapAudioProcessor(
    private val bufferDurationSeconds: Int = 8,
) : BaseAudioProcessor() {
    var sampleRate: Int = 44100
        private set
    var channelCount: Int = 2
        private set

    val targetSampleRate = 11025
    private var downsampleStep = 4
    private var downsampleCounter = 0
    private var ringBuffer = ShortArray(0)
    private var writeHead = 0
    private var samplesWrittenTotal = 0L

    @Volatile
    var isCapturing: Boolean = true
        private set

    fun startCapture() {
        synchronized(this) {
            writeHead = 0
            samplesWrittenTotal = 0L
            downsampleCounter = 0
            isCapturing = true
        }
    }

    fun stopCapture() {
        isCapturing = false
    }

    fun getCapturedPcm(): ShortArray {
        synchronized(this) {
            val size = ringBuffer.size
            if (size == 0) return ShortArray(0)
            if (samplesWrittenTotal < size) {
                return ringBuffer.copyOf(writeHead)
            }
            val ordered = ShortArray(size)
            System.arraycopy(ringBuffer, writeHead, ordered, 0, size - writeHead)
            System.arraycopy(ringBuffer, 0, ordered, size - writeHead, writeHead)
            return ordered
        }
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        // Bypass non-PCM16 formats so player setup never fails.
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) return AudioProcessor.AudioFormat.NOT_SET

        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        downsampleStep = max(1, sampleRate / targetSampleRate)
        val targetSize = targetSampleRate * bufferDurationSeconds
        synchronized(this) {
            ringBuffer = ShortArray(targetSize)
            writeHead = 0
            samplesWrittenTotal = 0L
            downsampleCounter = 0
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return

        val remaining = inputBuffer.remaining()
        val output = replaceOutputBuffer(remaining).order(ByteOrder.nativeOrder())

        if (!isCapturing || ringBuffer.isEmpty()) {
            output.put(inputBuffer)
            output.flip()
            return
        }

        val initialPosition = inputBuffer.position()
        output.put(inputBuffer)
        output.flip()

        // Rewind to sample the PCM without extra allocation
        inputBuffer.position(initialPosition)
        val readBuffer = inputBuffer.order(ByteOrder.nativeOrder())
        val frameSize = channelCount * 2

        synchronized(this) {
            while (readBuffer.remaining() >= frameSize) {
                var monoSample = 0
                for (c in 0 until channelCount) {
                    monoSample += readBuffer.short.toInt()
                }
                monoSample /= channelCount

                if (downsampleCounter == 0) {
                    ringBuffer[writeHead] = monoSample.coerceIn(-32768, 32767).toShort()
                    writeHead = (writeHead + 1) % ringBuffer.size
                    samplesWrittenTotal++
                }
                downsampleCounter = (downsampleCounter + 1) % downsampleStep
            }
        }
        inputBuffer.position(inputBuffer.limit())
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        synchronized(this) {
            writeHead = 0
            samplesWrittenTotal = 0L
            downsampleCounter = 0
        }
    }

    override fun onReset() {
        synchronized(this) {
            isCapturing = false
            ringBuffer = ShortArray(0)
            writeHead = 0
            samplesWrittenTotal = 0L
            downsampleCounter = 0
        }
    }
}
