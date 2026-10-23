package com.metrolist.shared.playback.automix

import com.metrolist.shared.playback.ffmpeg.AudioDecoder
import com.metrolist.shared.youtube.playback.PlaybackResource
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max

/**
 * Decodes the initial seconds of an audio track into mono 11025 Hz PCM
 * on Desktop using AudioDecoder / FFmpegFrameGrabber.
 */
object DesktopTrackIntroDecoder {
    private const val TARGET_SAMPLE_RATE = 11025

    fun decodeIntroMono(
        resource: PlaybackResource,
        maxDurationMs: Long = 6000L,
    ): ShortArray? =
        runCatching {
            val decoder =
                try {
                    AudioDecoder(resource.url, resource.headers)
                } catch (e: Throwable) {
                    return null
                }

            try {
                val sampleRate = decoder.sampleRate
                val channelCount = decoder.audioChannels
                if (sampleRate <= 0 || channelCount <= 0) return null

                val downsampleStep = max(1, sampleRate / TARGET_SAMPLE_RATE)
                val maxTargetSamples = ((TARGET_SAMPLE_RATE * maxDurationMs) / 1000L).toInt()
                val pcmCollector = ArrayList<Short>(maxTargetSamples)
                var downsampleCounter = 0

                val startTimeMs = System.currentTimeMillis()
                val maxTimeoutMs = 3000L

                while (pcmCollector.size < maxTargetSamples) {
                    if (System.currentTimeMillis() - startTimeMs > maxTimeoutMs) break
                    val frameBytes = decoder.readPCMFrame(null) ?: break
                    val byteBuffer = ByteBuffer.wrap(frameBytes).order(ByteOrder.LITTLE_ENDIAN)
                    val shortBuffer = byteBuffer.asShortBuffer()
                    val frameCount = shortBuffer.remaining() / channelCount

                    for (i in 0 until frameCount) {
                        downsampleCounter++
                        if (downsampleCounter >= downsampleStep) {
                            downsampleCounter = 0
                            var sum = 0
                            for (c in 0 until channelCount) {
                                sum += shortBuffer.get()
                            }
                            val monoSample = (sum / channelCount).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                            pcmCollector.add(monoSample)
                            if (pcmCollector.size >= maxTargetSamples) break
                        } else {
                            shortBuffer.position(shortBuffer.position() + channelCount)
                        }
                    }
                }
                pcmCollector.toShortArray()
            } finally {
                decoder.close()
            }
        }.getOrNull()
}
