package com.metrolist.shared.playback.ffmpeg

import com.metrolist.shared.equalizer.EqualizerProfile
import com.metrolist.shared.equalizer.EqualizerProfiles
import com.metrolist.shared.equalizer.ParametricEqualizer
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.FloatControl
import javax.sound.sampled.SourceDataLine
import kotlin.math.log10

class AudioRenderer private constructor(
    private val sampleRate: Int,
    private val channelCount: Int,
    lineFactory: (AudioFormat, Int) -> SourceDataLine,
    private val activeEqualizer: () -> EqualizerProfile?,
) {
    constructor(sampleRate: Int, channelCount: Int) :
        this(sampleRate, channelCount, ::openAudioLine, { EqualizerProfiles.activeProfile })

    internal constructor(
        sampleRate: Int,
        channelCount: Int,
        line: SourceDataLine,
        activeEqualizer: () -> EqualizerProfile? = { null },
    ) : this(sampleRate, channelCount, { _, _ -> line }, activeEqualizer)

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
    private var playbackPitch = 1f
    private var processorPitch = 1f
    private var positionSpeed = 1f
    private var writtenFrameCount = 0L

    @Volatile
    private var outputGeneration = 0L
    private var tempoProcessor: AudioTempoProcessor? = null
    private val equalizer = ParametricEqualizer(sampleRate, channelCount)
    private val positionClock = AudioPositionClock(audioFormat.sampleRate)

    @Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")
    private val safeLock = Object()

    init {
        val latency = 0.15 // 150ms buffer for OS/GC protection
        val bufferSize = (latency * audioFormat.sampleRate * audioFormat.frameSize).toInt()
        line =
            lineFactory(audioFormat, bufferSize).apply {
                if (!isOpen) open(audioFormat, bufferSize)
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

    fun writePcmData(data: ByteArray?) {
        if (data == null || data.isEmpty()) return
        val (output, generation, outputSpeed) =
            synchronized(safeLock) {
                if (!line.isOpen) return
                val input = if (equalizer.update(activeEqualizer())) equalize(data) else data
                val chunks =
                    buildList {
                        if (tempoProcessor != null && processorPitch != playbackPitch) {
                            tempoProcessor?.process(null, ::add)
                            tempoProcessor?.close()
                            tempoProcessor = null
                        }
                        if ((playbackSpeed != 1f || playbackPitch != 1f) && tempoProcessor == null) {
                            tempoProcessor = AudioTempoProcessor(sampleRate, channelCount, playbackSpeed, playbackPitch)
                            processorPitch = playbackPitch
                        }
                        tempoProcessor?.process(input, ::add) ?: add(input)
                    }
                Triple(chunks, outputGeneration, playbackSpeed)
            }
        for (chunk in output) {
            if (!writeOutput(chunk, generation, outputSpeed)) return
        }
    }

    private fun writeOutput(
        data: ByteArray,
        generation: Long,
        outputSpeed: Float,
    ): Boolean {
        val currentVol = volume
        val processedData =
            if (masterGainControl == null && currentVol != 1.0f) {
                applyVolume(data, currentVol)
            } else {
                data
            }
        var offset = 0
        while (offset < processedData.size) {
            val writtenBytes =
                synchronized(safeLock) {
                    while (generation == outputGeneration && line.isOpen && !isPlaying) {
                        try {
                            safeLock.wait()
                        } catch (_: InterruptedException) {
                            Thread.currentThread().interrupt()
                            return false
                        }
                    }
                    if (generation != outputGeneration || !line.isOpen) return false
                    val writableBytes =
                        minOf(processedData.size - offset, line.available()) / audioFormat.frameSize * audioFormat.frameSize
                    if (writableBytes == 0) {
                        0
                    } else {
                        try {
                            if (outputSpeed != positionSpeed) {
                                positionClock.changeSpeed(writtenFrameCount, outputSpeed)
                                positionSpeed = outputSpeed
                            }
                            line.write(processedData, offset, writableBytes).also { writtenBytes ->
                                if (writtenBytes > 0) {
                                    writtenFrameCount += writtenBytes / audioFormat.frameSize
                                    hasWrittenAudio = true
                                }
                            }
                        } catch (_: Exception) {
                            return false
                        }
                    }
                }
            if (writtenBytes > 0) {
                offset += writtenBytes
            } else {
                try {
                    Thread.sleep(2)
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                    return false
                }
            }
        }
        return true
    }

    private fun equalize(data: ByteArray): ByteArray {
        val samples = ShortArray(data.size / 2)
        ByteBuffer
            .wrap(data)
            .order(ByteOrder.LITTLE_ENDIAN)
            .asShortBuffer()
            .get(samples)
        equalizer.processPcm16(samples)
        return ByteArray(data.size).also {
            ByteBuffer
                .wrap(it)
                .order(ByteOrder.LITTLE_ENDIAN)
                .asShortBuffer()
                .put(samples)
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

    fun resetPosition(mediaMs: Long) {
        synchronized(safeLock) {
            outputGeneration++
            safeLock.notifyAll()
            val lineFrame = line.longFramePosition
            writtenFrameCount = lineFrame
            positionSpeed = playbackSpeed
            positionClock.reset(mediaMs, lineFrame, playbackSpeed)
            hasWrittenAudio = false
        }
    }

    /**
     * Milliseconds of audio actually played through the line since [mediaMs] was anchored.
     */
    fun getPlayedPositionMs(): Long =
        if (line.isOpen) {
            // PCM writes may block on a full device buffer; clock reads must not wait for them.
            positionClock.position(line.longFramePosition)
        } else {
            0L
        }

    fun pause() {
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

    fun resume() {
        synchronized(safeLock) {
            isPlaying = true
            if (line.isOpen && !line.isActive) {
                try {
                    line.start()
                } catch (_: Exception) {
                }
            }
            safeLock.notifyAll()
        }
    }

    fun flush() {
        synchronized(safeLock) {
            outputGeneration++
            safeLock.notifyAll()
            tempoProcessor?.close()
            tempoProcessor = null
            equalizer.reset()
            if (line.isOpen) {
                line.flush()
            }
        }
    }

    fun setPlaybackPitch(pitch: Float) {
        require(pitch.isFinite() && pitch in 0.5f..2f)
        synchronized(safeLock) { playbackPitch = pitch }
    }

    fun setPlaybackSpeed(speed: Float) {
        require(speed.isFinite() && speed in 0.5f..2f)
        synchronized(safeLock) {
            if (speed != playbackSpeed) {
                tempoProcessor?.setSpeed(speed)
                playbackSpeed = speed
            }
        }
    }

    fun drain(shouldContinue: () -> Boolean): Boolean {
        val (pending, generation, outputSpeed) =
            synchronized(safeLock) {
                if (!shouldContinue()) return false
                Triple(buildList { tempoProcessor?.process(null, ::add) }, outputGeneration, playbackSpeed)
            }
        for (data in pending) {
            if (!shouldContinue() || !writeOutput(data, generation, outputSpeed)) return false
        }
        // SourceDataLine.drain() cannot be interrupted reliably on every mixer.
        return awaitAudioDrain(
            shouldContinue = { generation == outputGeneration && shouldContinue() },
            hasPendingAudio = { line.isOpen && line.available() < line.bufferSize },
        )
    }

    fun setVolume(volume: Float) {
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

    fun getVolume(): Float = this.volume

    fun isPlaying(): Boolean = isPlaying && hasWrittenAudio

    fun getAudioSessionId(): Int = 0

    fun setPreferredDevice(device: Any?) {
        // Not implemented on desktop yet
    }

    fun close() {
        synchronized(safeLock) {
            outputGeneration++
            safeLock.notifyAll()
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

private fun openAudioLine(
    format: AudioFormat,
    bufferSize: Int,
): SourceDataLine =
    (AudioSystem.getLine(DataLine.Info(SourceDataLine::class.java, format)) as SourceDataLine).apply {
        open(format, bufferSize)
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
