package com.metrolist.shared.playback.ffmpeg

import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.FloatControl
import javax.sound.sampled.SourceDataLine
import kotlin.math.log10

actual class AudioRenderer actual constructor(
    private val sampleRate: Int,
    private val channelCount: Int,
) {
    private val audioFormat = AudioFormat(sampleRate.toFloat(), 16, channelCount, true, false)
    private val line: SourceDataLine
    private val masterGainControl: FloatControl?

    @Volatile
    private var volume = 1.0f

    @Volatile
    private var isPlaying = false

    private var playbackSpeed = 1f
    private var tempoProcessor: AudioTempoProcessor? = null

    @Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")
    private val safeLock = Object()

    init {
        val info = DataLine.Info(SourceDataLine::class.java, audioFormat)
        line =
            (AudioSystem.getLine(info) as SourceDataLine).apply {
                val latency = 0.15 // 150ms buffer for OS/GC protection
                val bufferSize = (latency * audioFormat.sampleRate * audioFormat.frameSize).toInt()
                open(audioFormat, bufferSize)
                start()
                isPlaying = true
            }

        masterGainControl =
            if (line.isControlSupported(FloatControl.Type.MASTER_GAIN)) {
                line.getControl(FloatControl.Type.MASTER_GAIN) as? FloatControl
            } else {
                null
            }
    }

    actual fun writePcmData(data: ByteArray?) {
        if (data == null || data.isEmpty()) return
        if (!line.isOpen || !isPlaying) return

        val frames: List<ByteArray>? =
            synchronized(safeLock) {
                if (playbackSpeed != 1f && tempoProcessor == null) {
                    tempoProcessor = AudioTempoProcessor(sampleRate, channelCount, playbackSpeed)
                }
                val processor = tempoProcessor
                if (processor == null) null else buildList { processor.process(data, ::add) }
            }
        if (frames == null) writeOutput(data) else frames.forEach(::writeOutput)
    }

    private fun writeOutput(data: ByteArray) {
        val currentVol = volume
        val processedData =
            if (masterGainControl == null && currentVol != 1.0f) {
                applyVolume(data, currentVol)
            } else {
                data
            }

        try {
            if (line.isOpen && isPlaying) {
                line.write(processedData, 0, processedData.size)
            }
        } catch (_: Exception) {
            // Line closed or interrupted
        }
    }

    private var volumeBuffer = ByteArray(0)

    private fun applyVolume(
        data: ByteArray,
        volume: Float,
    ): ByteArray {
        if (volumeBuffer.size != data.size) {
            volumeBuffer = ByteArray(data.size)
        }
        val result = volumeBuffer
        var byteIdx = 0
        val len = data.size - 1
        while (byteIdx < len) {
            val low = data[byteIdx].toInt() and 0xFF
            val high = data[byteIdx + 1].toInt()
            val sample = (high shl 8) or low
            val scaled = (sample * volume).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            result[byteIdx] = (scaled and 0xFF).toByte()
            result[byteIdx + 1] = ((scaled shr 8) and 0xFF).toByte()
            byteIdx += 2
        }
        return result
    }

    @Volatile
    private var positionAnchorMediaMs = 0L

    @Volatile
    private var positionAnchorLineFrame = 0L

    actual fun resetPosition(mediaMs: Long) {
        positionAnchorMediaMs = mediaMs
        positionAnchorLineFrame = line.getLongFramePosition()
    }

    /**
     * Milliseconds of audio actually played through the line since [mediaMs] was anchored.
     */
    actual fun getPlayedPositionMs(): Long {
        val sampleRate = audioFormat.sampleRate
        return if (line.isOpen && sampleRate > 0f) {
            positionAnchorMediaMs + (line.getLongFramePosition() - positionAnchorLineFrame) * 1000L / sampleRate.toLong()
        } else {
            0L
        }
    }

    actual fun pause() {
        synchronized(safeLock) {
            isPlaying = false
            if (line.isOpen && line.isActive) {
                try {
                    line.stop()
                } catch (_: Exception) {
                }
            }
        }
    }

    actual fun resume() {
        synchronized(safeLock) {
            isPlaying = true
            if (line.isOpen && !line.isActive) {
                try {
                    line.start()
                } catch (_: Exception) {
                }
            }
        }
    }

    actual fun flush() {
        synchronized(safeLock) {
            tempoProcessor?.close()
            tempoProcessor = null
            if (line.isOpen) {
                line.flush()
            }
        }
    }

    actual fun setPlaybackSpeed(speed: Float) {
        require(speed.isFinite() && speed in 0.5f..2f)
        synchronized(safeLock) {
            tempoProcessor?.setSpeed(speed)
            playbackSpeed = speed
        }
    }

    actual fun drain(shouldContinue: () -> Boolean): Boolean {
        val frames =
            synchronized(safeLock) {
                if (!shouldContinue()) return false
                buildList { tempoProcessor?.process(null, ::add) }
            }
        frames.forEach {
            if (!shouldContinue()) return false
            writeOutput(it)
        }
        // SourceDataLine.drain() cannot be interrupted reliably on every mixer.
        return awaitAudioDrain(shouldContinue) { line.isOpen && line.available() < line.bufferSize }
    }

    actual fun setVolume(volume: Float) {
        val clampedVol = volume.coerceIn(0.0f, 1.0f)
        this.volume = clampedVol
        masterGainControl?.let { control ->
            try {
                if (clampedVol <= 0.0001f) {
                    control.value = control.minimum
                } else {
                    val dB = (20.0f * log10(clampedVol)).coerceIn(control.minimum, control.maximum)
                    control.value = dB
                }
            } catch (_: Exception) {
                // Ignore control failure and fallback
            }
        }
    }

    actual fun getVolume(): Float = this.volume

    actual fun isPlaying(): Boolean = this.isPlaying

    actual fun getAudioSessionId(): Int = 0

    actual fun setPreferredDevice(device: Any?) {
        // Not implemented on desktop yet
    }

    actual fun close() {
        synchronized(safeLock) {
            isPlaying = false
            tempoProcessor?.close()
            tempoProcessor = null
            if (line.isOpen) {
                line.flush()
                line.stop()
                line.close()
            }
        }
    }
}
