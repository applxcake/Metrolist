package com.metrolist.shared.playback.ffmpeg

import org.bytedeco.ffmpeg.global.avutil.AV_SAMPLE_FMT_S16
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.ShortBuffer
import javax.sound.sampled.AudioFormat

class AudioDecoder(path: String, isUrl: Boolean = false) {
    val frameGrabber = if (isUrl) {
        FFmpegFrameGrabber(URL(path)).apply {
            videoStream = -2 // Disable video
            sampleFormat = AV_SAMPLE_FMT_S16
            start()
        }
    } else {
        FFmpegFrameGrabber(path).apply {
            videoStream = -2 // Disable video
            sampleFormat = AV_SAMPLE_FMT_S16
            start()
        }
    }

    val audioFormat = AudioFormat(
        frameGrabber.sampleRate.toFloat(),
        16,
        frameGrabber.audioChannels,
        true,
        false
    )

    val duration = frameGrabber.getLengthInTime() / 1000

    @Volatile
    private var isPaused = false

    @Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")
    private val safeLock = Object()

    fun readPCMFrame(): ByteArray? {
        synchronized(safeLock) {
            while (isPaused) {
                safeLock.wait()
            }
        }

        val frame = frameGrabber.grabSamples()
        if (frame == null || frame.samples.isNullOrEmpty()) {
            return null
        }

        return when (val buffer = frame.samples!![0]) {
            is ShortBuffer -> {
                val byteArray = ByteArray(buffer.remaining() * 2)
                val resultByteBuffer = ByteBuffer.wrap(byteArray).order(ByteOrder.LITTLE_ENDIAN)
                val shorts = ShortArray(buffer.remaining())
                buffer.get(shorts)
                resultByteBuffer.asShortBuffer().put(shorts)
                byteArray
            }
            is ByteBuffer -> {
                val byteArray = ByteArray(buffer.remaining())
                buffer.get(byteArray)
                byteArray
            }
            else -> throw IllegalStateException("Unexpected buffer class: ${buffer?.javaClass?.simpleName}")
        }
    }

    fun seekTo(position: Long) {
        frameGrabber.setTimestamp(position * 1000, true)
        frameGrabber.flush()
    }

    fun getCurrentPosition(): Long = frameGrabber.timestamp / 1000

    fun pause() {
        synchronized(safeLock) {
            isPaused = true
        }
    }

    fun resume() {
        synchronized(safeLock) {
            isPaused = false
            safeLock.notifyAll()
        }
    }

    fun close() {
        frameGrabber.stop()
        frameGrabber.release()
    }
}
