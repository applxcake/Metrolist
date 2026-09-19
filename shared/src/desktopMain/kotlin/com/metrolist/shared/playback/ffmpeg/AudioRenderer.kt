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

    @Volatile
    private var hasWrittenAudio = false

    private var playbackSpeed = 1f
    private var writtenFrameCount = 0L
    private var tempoProcessor: AudioTempoProcessor? = null
    private val positionClock = AudioPositionClock(audioFormat.sampleRate)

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
        synchronized(safeLock) {
            if (!line.isOpen || !isPlaying) return
            if (playbackSpeed != 1f && tempoProcessor == null) {
                tempoProcessor = AudioTempoProcessor(sampleRate, channelCount, playbackSpeed)
            }
            val processor = tempoProcessor
            if (processor == null) {
                writeOutput(data)
            } else {
                buildList { processor.process(data, ::add) }.forEach(::writeOutput)
            }
        }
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
                val writtenBytes = line.write(processedData, 0, processedData.size)
                if (writtenBytes > 0) {
                    writtenFrameCount += writtenBytes / audioFormat.frameSize
                    hasWrittenAudio = true
                }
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

    actual fun resetPosition(mediaMs: Long) {
        synchronized(safeLock) {
            val lineFrame = line.longFramePosition
            writtenFrameCount = lineFrame
            positionClock.reset(mediaMs, lineFrame, playbackSpeed)
            hasWrittenAudio = false
        }
    }

    /**
     * Milliseconds of audio actually played through the line since [mediaMs] was anchored.
     */
    actual fun getPlayedPositionMs(): Long =
        if (line.isOpen) {
            // PCM writes may block on a full device buffer; clock reads must not wait for them.
            positionClock.position(line.longFramePosition)
        } else {
            0L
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
            if (speed != playbackSpeed) {
                positionClock.changeSpeed(writtenFrameCount, speed)
                tempoProcessor?.setSpeed(speed)
                playbackSpeed = speed
            }
        }
    }

    actual fun drain(shouldContinue: () -> Boolean): Boolean {
        synchronized(safeLock) {
            if (!shouldContinue()) return false
            buildList { tempoProcessor?.process(null, ::add) }.forEach {
                if (!shouldContinue()) return false
                writeOutput(it)
            }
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

    actual fun isPlaying(): Boolean = isPlaying && hasWrittenAudio

    actual fun getAudioSessionId(): Int = 0

    actual fun setPreferredDevice(device: Any?) {
        // Not implemented on desktop yet
    }

    actual fun close() {
        synchronized(safeLock) {
            isPlaying = false
            hasWrittenAudio = false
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

internal class AudioPositionClock(
    private val sampleRate: Float,
) {
    private data class Segment(
        val lineFrame: Long,
        val mediaMs: Long,
        val speed: Float,
    )

    private val segments = mutableListOf(Segment(0L, 0L, 1f))
    private var lastPositionMs = 0L

    @Synchronized
    fun reset(
        mediaMs: Long,
        lineFrame: Long,
        playbackSpeed: Float,
    ) {
        lastPositionMs = mediaMs.coerceAtLeast(0L)
        segments.clear()
        segments += Segment(lineFrame, lastPositionMs, playbackSpeed)
    }

    @Synchronized
    fun changeSpeed(
        firstFrameAtNewSpeed: Long,
        playbackSpeed: Float,
    ) {
        val previous = segments.last()
        segments +=
            Segment(
                lineFrame = firstFrameAtNewSpeed,
                mediaMs = positionIn(previous, firstFrameAtNewSpeed),
                speed = playbackSpeed,
            )
    }

    @Synchronized
    fun position(lineFrame: Long): Long {
        if (sampleRate <= 0f) return lastPositionMs
        val segmentIndex = segments.indexOfLast { lineFrame >= it.lineFrame }.coerceAtLeast(0)
        val position = positionIn(segments[segmentIndex], lineFrame)
        if (segmentIndex > 0) segments.subList(0, segmentIndex).clear()
        lastPositionMs = position.coerceAtLeast(lastPositionMs)
        return lastPositionMs
    }

    private fun positionIn(
        segment: Segment,
        lineFrame: Long,
    ): Long =
        segment.mediaMs +
            (((lineFrame - segment.lineFrame).coerceAtLeast(0L) * 1_000.0 * segment.speed) / sampleRate).toLong()
}
