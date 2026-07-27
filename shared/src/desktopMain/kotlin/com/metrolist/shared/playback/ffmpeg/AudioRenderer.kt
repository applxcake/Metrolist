package com.metrolist.shared.playback.ffmpeg

import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.SourceDataLine

class AudioRenderer(private val audioFormat: AudioFormat) {
    private val line: SourceDataLine

    @Volatile
    private var volume = 1.0f

    @Volatile
    private var isPlaying = false

    @Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")
    private val safeLock = Object()

    init {
        val info = DataLine.Info(SourceDataLine::class.java, audioFormat)
        line = (AudioSystem.getLine(info) as SourceDataLine).apply {
            val latency = 0.05
            val bufferSize = (latency * audioFormat.sampleRate * audioFormat.frameSize).toInt()
            open(audioFormat, bufferSize)
            start()
            isPlaying = true
        }
    }

    fun writePcmData(data: ByteArray?) {
        if (data == null || data.isEmpty()) return
        synchronized(safeLock) {
            if (!line.isOpen) return

            val processedData = if (volume != 1f) applyVolume(data, volume) else data
            line.write(processedData, 0, processedData.size)
        }
    }

    private fun applyVolume(data: ByteArray, volume: Float): ByteArray {
        val originalBuffer = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val originalIntSamples = originalBuffer.asShortBuffer()

        val result = ByteArray(data.size)
        val resultBuffer = ByteBuffer.wrap(result).order(ByteOrder.LITTLE_ENDIAN)
        val resultIntSamples = resultBuffer.asShortBuffer()

        repeat(originalIntSamples.limit()) { i ->
            val sample = originalIntSamples[i]
            val scaled = (sample * volume).toInt()
            val clamped = scaled.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            resultIntSamples.put(i, clamped.toShort())
        }
        return result
    }

    fun pause() {
        synchronized(safeLock) {
            if (line.isOpen && line.isActive) {
                line.stop()
                isPlaying = false
            }
        }
    }

    fun resume() {
        synchronized(safeLock) {
            if (line.isOpen && !line.isActive) {
                line.start()
                isPlaying = true
            }
        }
    }

    fun setVolume(volume: Float) {
        this.volume = volume.coerceIn(0.0f, 1.0f)
    }

    fun getVolume(): Float = this.volume

    fun isPlaying(): Boolean = this.isPlaying

    fun close() {
        synchronized(safeLock) {
            if (line.isOpen) {
                line.drain()
                line.stop()
                line.close()
                isPlaying = false
            }
        }
    }
}
