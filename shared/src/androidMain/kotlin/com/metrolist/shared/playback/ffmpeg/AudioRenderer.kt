package com.metrolist.shared.playback.ffmpeg

import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import kotlin.math.log10

actual class AudioRenderer actual constructor(
    private val sampleRate: Int,
    private val channelCount: Int,
) {
    private val audioTrack: AudioTrack

    @Volatile
    private var volume = 1.0f

    @Volatile
    private var isPlaying = false

    private var writtenFrames = 0L

    @Suppress("PLATFORM_CLASS_MAPPED_TO_KOTLIN")
    private val safeLock = Object()

    init {
        val channelConfig = if (channelCount == 1) AudioFormat.CHANNEL_OUT_MONO else AudioFormat.CHANNEL_OUT_STEREO
        val audioFormat =
            AudioFormat
                .Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(channelConfig)
                .build()

        val minBufferSize = AudioTrack.getMinBufferSize(sampleRate, channelConfig, AudioFormat.ENCODING_PCM_16BIT)
        val targetBufferSize = (0.15 * sampleRate * channelCount * Short.SIZE_BYTES).toInt() // 150ms buffer
        val bufferSize = maxOf(minBufferSize, targetBufferSize)

        audioTrack =
            AudioTrack
                .Builder()
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build(),
                ).setAudioFormat(audioFormat)
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

        audioTrack.play()
        isPlaying = true
    }

    fun setPreferredDevice(device: AudioDeviceInfo?): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            audioTrack.setPreferredDevice(device)
        } else {
            false
        }

    actual fun writePcmData(data: ByteArray?) {
        if (data == null || data.isEmpty()) return

        synchronized(safeLock) {
            if (audioTrack.state == AudioTrack.STATE_INITIALIZED && isPlaying) {
                val written = audioTrack.write(data, 0, data.size)
                if (written > 0) writtenFrames += written / (channelCount * Short.SIZE_BYTES)
            }
        }
    }

    @Volatile
    private var positionAnchorMediaMs = 0L

    @Volatile
    private var positionAnchorTrackFrame = 0L

    actual fun resetPosition(mediaMs: Long) {
        positionAnchorMediaMs = mediaMs
        positionAnchorTrackFrame = getTrackFramePosition()
    }

    private fun getTrackFramePosition(): Long = audioTrack.playbackHeadPosition.toLong() and 0xFFFFFFFFL

    actual fun getPlayedPositionMs(): Long =
        if (audioTrack.state == AudioTrack.STATE_INITIALIZED && sampleRate > 0) {
            positionAnchorMediaMs + (getTrackFramePosition() - positionAnchorTrackFrame) * 1000L / sampleRate.toLong()
        } else {
            0L
        }

    actual fun getAudioSessionId(): Int = audioTrack.audioSessionId

    actual fun pause() {
        synchronized(safeLock) {
            isPlaying = false
            if (audioTrack.state == AudioTrack.STATE_INITIALIZED) {
                audioTrack.pause()
            }
        }
    }

    actual fun resume() {
        synchronized(safeLock) {
            isPlaying = true
            if (audioTrack.state == AudioTrack.STATE_INITIALIZED) {
                audioTrack.play()
            }
        }
    }

    actual fun flush() {
        synchronized(safeLock) {
            if (audioTrack.state == AudioTrack.STATE_INITIALIZED) {
                audioTrack.flush()
                writtenFrames = getTrackFramePosition()
            }
        }
    }

    actual fun setPlaybackSpeed(speed: Float) {
        require(speed.isFinite() && speed in 0.5f..2f)
        synchronized(safeLock) {
            audioTrack.playbackParams = audioTrack.playbackParams.setSpeed(speed)
        }
    }

    actual fun drain(shouldContinue: () -> Boolean): Boolean = awaitAudioDrain(shouldContinue) { getTrackFramePosition() < writtenFrames }

    actual fun setVolume(volume: Float) {
        this.volume = volume.coerceIn(0.0f, 1.0f)
        if (audioTrack.state == AudioTrack.STATE_INITIALIZED) {
            audioTrack.setVolume(this.volume)
        }
    }

    actual fun getVolume(): Float = this.volume

    actual fun isPlaying(): Boolean = this.isPlaying

    actual fun setPreferredDevice(device: Any?) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            audioTrack.setPreferredDevice(device as? AudioDeviceInfo)
        }
    }

    actual fun close() {
        synchronized(safeLock) {
            isPlaying = false
            if (audioTrack.state == AudioTrack.STATE_INITIALIZED) {
                audioTrack.stop()
                audioTrack.release()
            }
        }
    }
}
