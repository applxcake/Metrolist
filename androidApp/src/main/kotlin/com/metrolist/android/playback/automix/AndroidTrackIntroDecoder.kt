package com.metrolist.android.playback.automix

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import timber.log.Timber
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max

/**
 * Decodes the first few seconds of an incoming audio track into mono 11025 Hz PCM
 * in the background using Android's hardware/platform MediaCodec and MediaExtractor.
 * Zero native C++ dependencies, pure Android platform API.
 */
object AndroidTrackIntroDecoder {
    private const val TAG = "Automix"
    private const val TIMEOUT_US = 10_000L
    private const val TARGET_SAMPLE_RATE = 11025

    fun decodeIntroMono(
        context: Context,
        url: String,
        headers: Map<String, String> = emptyMap(),
        maxDurationMs: Long = 6000L,
    ): ShortArray? =
        runCatching {
            val extractor = MediaExtractor()
            try {
                if (url.startsWith("/") || url.startsWith("file://")) {
                    val path = url.removePrefix("file://")
                    extractor.setDataSource(path)
                } else {
                    val uri = Uri.parse(url)
                    if (headers.isNotEmpty()) {
                        extractor.setDataSource(context, uri, headers)
                    } else {
                        extractor.setDataSource(context, uri, null)
                    }
                }

                var audioTrackIndex = -1
                var inputFormat: MediaFormat? = null
                for (i in 0 until extractor.trackCount) {
                    val format = extractor.getTrackFormat(i)
                    val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                    if (mime.startsWith("audio/")) {
                        audioTrackIndex = i
                        inputFormat = format
                        break
                    }
                }

                if (audioTrackIndex < 0 || inputFormat == null) {
                    Timber.tag(TAG).d("IntroDecoder: No audio track found in media source")
                    return null
                }

                extractor.selectTrack(audioTrackIndex)
                val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return null
                val sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                val channelCount = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

                val codec = MediaCodec.createDecoderByType(mime)
                try {
                    codec.configure(inputFormat, null, null, 0)
                    codec.start()

                    val bufferInfo = MediaCodec.BufferInfo()
                    var isExtractorEos = false
                    var isDecoderEos = false

                    val downsampleStep = max(1, sampleRate / TARGET_SAMPLE_RATE)
                    val maxTargetSamples = ((TARGET_SAMPLE_RATE * maxDurationMs) / 1000L).toInt()
                    val pcmCollector = ArrayList<Short>(maxTargetSamples)
                    var downsampleCounter = 0

                    val startTimeUs = System.currentTimeMillis() * 1000L
                    val maxTimeoutUs = 3_000_000L // 3s wall-clock decode limit

                    while (!isDecoderEos && pcmCollector.size < maxTargetSamples) {
                        if (System.currentTimeMillis() * 1000L - startTimeUs > maxTimeoutUs) {
                            Timber.tag(TAG).d("IntroDecoder: Timeout exceeded during decoding")
                            break
                        }

                        // Feed input buffers to decoder
                        if (!isExtractorEos) {
                            val inIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                            if (inIndex >= 0) {
                                val inBuffer = codec.getInputBuffer(inIndex)
                                if (inBuffer != null) {
                                    val sampleSize = extractor.readSampleData(inBuffer, 0)
                                    if (sampleSize < 0) {
                                        codec.queueInputBuffer(inIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                        isExtractorEos = true
                                    } else {
                                        codec.queueInputBuffer(inIndex, 0, sampleSize, extractor.sampleTime, 0)
                                        extractor.advance()
                                    }
                                }
                            }
                        }

                        // Read decoded output buffers from decoder
                        val outIndex = codec.dequeueOutputBuffer(bufferInfo, TIMEOUT_US)
                        if (outIndex >= 0) {
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                                isDecoderEos = true
                            }

                            val outBuffer = codec.getOutputBuffer(outIndex)
                            if (outBuffer != null && bufferInfo.size > 0) {
                                outBuffer.position(bufferInfo.offset)
                                outBuffer.limit(bufferInfo.offset + bufferInfo.size)
                                val readBuffer = outBuffer.order(ByteOrder.nativeOrder())

                                val frameSize = channelCount * 2
                                while (readBuffer.remaining() >= frameSize && pcmCollector.size < maxTargetSamples) {
                                    var sum = 0
                                    for (c in 0 until channelCount) {
                                        sum += readBuffer.short
                                    }
                                    if (downsampleCounter % downsampleStep == 0) {
                                        val monoSample = (sum / channelCount).coerceIn(-32768, 32767).toShort()
                                        pcmCollector.add(monoSample)
                                    }
                                    downsampleCounter++
                                }
                            }
                            codec.releaseOutputBuffer(outIndex, false)
                        }
                    }

                    if (pcmCollector.isEmpty()) return null
                    val result = ShortArray(pcmCollector.size)
                    for (i in pcmCollector.indices) {
                        result[i] = pcmCollector[i]
                    }
                    Timber.tag(TAG).d("IntroDecoder: Successfully decoded %d samples (%.1fs)", result.size, result.size.toFloat() / TARGET_SAMPLE_RATE)
                    return result
                } finally {
                    runCatching {
                        codec.stop()
                        codec.release()
                    }
                }
            } finally {
                runCatching { extractor.release() }
            }
        }.onFailure {
            Timber.tag(TAG).w(it, "IntroDecoder: Decoding failed for url=%s", url)
        }.getOrNull()
}
