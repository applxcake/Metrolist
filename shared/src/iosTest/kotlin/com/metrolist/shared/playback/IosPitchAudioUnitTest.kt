@file:OptIn(ExperimentalForeignApi::class)

package com.metrolist.shared.playback

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.FloatVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.get
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.set
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.value
import platform.CoreAudioTypes.AudioBuffer
import platform.CoreAudioTypes.AudioBufferList
import platform.CoreAudioTypes.AudioStreamBasicDescription
import platform.CoreAudioTypes.kAudioFormatFlagIsFloat
import platform.CoreAudioTypes.kAudioFormatFlagIsNonInterleaved
import platform.CoreAudioTypes.kAudioFormatFlagIsPacked
import platform.CoreAudioTypes.kAudioFormatLinearPCM
import platform.CoreMedia.CMItemCountVar
import platform.MediaToolbox.MTAudioProcessingTapFlagsVar
import platform.MediaToolbox.kMTAudioProcessingTapFlag_EndOfStream
import platform.MediaToolbox.kMTAudioProcessingTapFlag_StartOfStream
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class IosPitchAudioUnitTest {
    @Test
    fun pitchChangesPreserveDurationAndChannelsAndResetAfterEndOfStream() {
        for ((channels, planar) in listOf(1 to false, 2 to false, 2 to true)) {
            memScoped {
                val sampleRate = 48_000
                val maxFrames = 1024
                val totalFrames = sampleRate * 2 + 73
                val bufferCount = if (planar) channels else 1
                val format = alloc<AudioStreamBasicDescription>()
                format.mSampleRate = sampleRate.toDouble()
                format.mFormatID = kAudioFormatLinearPCM
                format.mFormatFlags =
                    kAudioFormatFlagIsFloat or kAudioFormatFlagIsPacked or (if (planar) kAudioFormatFlagIsNonInterleaved else 0u)
                format.mBytesPerPacket = (Float.SIZE_BYTES * if (planar) 1 else channels).toUInt()
                format.mFramesPerPacket = 1u
                format.mBytesPerFrame = format.mBytesPerPacket
                format.mChannelsPerFrame = channels.toUInt()
                format.mBitsPerChannel = 32u
                format.mReserved = 0u
                val sourceData = List(bufferCount) { allocArray<FloatVar>(maxFrames * if (planar) 1 else channels) }
                var sourcePosition = 0
                var failSource = false
                val unit =
                    assertNotNull(
                        IosPitchAudioUnit.create(format.ptr, maxFrames) { requested, buffers, count, flags ->
                            if (failSource) return@create -50
                            val available = minOf(requested, totalFrames - sourcePosition)
                            repeat(buffers.pointed.mNumberBuffers.toInt()) { index ->
                                val buffer = buffers.pointed.mBuffers[index]
                                val data = sourceData[index]
                                buffer.mData = data
                                repeat(available) { frame ->
                                    repeat(buffer.mNumberChannels.toInt()) { channel ->
                                        val absoluteChannel = if (planar) index else channel
                                        data[frame * buffer.mNumberChannels.toInt() + channel] =
                                            (
                                                0.2 *
                                                    sin(
                                                        2 * PI * (440 + absoluteChannel * 220) * (sourcePosition + frame) / sampleRate,
                                                    )
                                            ).toFloat()
                                    }
                                }
                                buffer.mDataByteSize = available.toUInt() * buffer.mNumberChannels * Float.SIZE_BYTES.toUInt()
                            }
                            flags.pointed.value = if (sourcePosition == 0) kMTAudioProcessingTapFlag_StartOfStream else 0u
                            sourcePosition += available
                            if (sourcePosition ==
                                totalFrames
                            ) {
                                flags.pointed.value = flags.pointed.value or kMTAudioProcessingTapFlag_EndOfStream
                            }
                            count.pointed.value = available.toLong()
                            0
                        },
                    )
                try {
                    val buffers =
                        allocArray<ByteVar>(
                            sizeOf<AudioBufferList>() + sizeOf<AudioBuffer>() * (bufferCount - 1),
                        ).reinterpret<AudioBufferList>()
                    buffers.pointed.mNumberBuffers = bufferCount.toUInt()
                    repeat(bufferCount) { index ->
                        buffers.pointed.mBuffers[index].apply {
                            mNumberChannels = (if (planar) 1 else channels).toUInt()
                            mData = allocArray<FloatVar>(maxFrames * mNumberChannels.toInt())
                        }
                    }
                    val count = alloc<CMItemCountVar>()
                    val flags = alloc<MTAudioProcessingTapFlagsVar>()
                    // Reuse the unit after EOF, as a seek does, and change pitch while rendering.
                    for (ratio in listOf(0.5f, 2f, 1f)) {
                        sourcePosition = 0
                        assertEquals(0, unit.reset())
                        var rendered = 0
                        var renderCalls = 0
                        val captured = Array(channels) { mutableListOf<Float>() }
                        do {
                            assertTrue(++renderCalls < totalFrames / maxFrames + 64)
                            repeat(bufferCount) { index ->
                                val buffer = buffers.pointed.mBuffers[index]
                                buffer.mDataByteSize = maxFrames.toUInt() * buffer.mNumberChannels * Float.SIZE_BYTES.toUInt()
                            }
                            val livePitch = if (rendered < sampleRate) 1f else ratio
                            assertEquals(0, unit.render(maxFrames, buffers, livePitch, count.ptr, flags.ptr))
                            assertTrue(count.value in 0L..maxFrames.toLong())
                            processIosFloatAudioBuffers(
                                buffers,
                                count.value.toInt(),
                                channels,
                                FloatArray(maxFrames * channels),
                            ) { samples, size ->
                                repeat(size / channels) { frame ->
                                    repeat(channels) { channel -> captured[channel].add(samples[frame * channels + channel]) }
                                }
                            }
                            rendered += count.value.toInt()
                            assertTrue(rendered <= totalFrames + maxFrames)
                        } while (flags.value and kMTAudioProcessingTapFlag_EndOfStream == 0u)
                        assertEquals(totalFrames, rendered)
                        captured.forEachIndexed { channel, samples ->
                            val tail = samples.subList(sampleRate * 3 / 2, sampleRate * 2)
                            assertTrue(tail.all { it.isFinite() })
                            val crossings = tail.zipWithNext().count { (a, b) -> a <= 0 && b > 0 }
                            val frequency = crossings * sampleRate.toDouble() / (tail.size - 1)
                            assertTrue(
                                abs(frequency - (440 + channel * 220) * ratio) < 15,
                                "frequency=$frequency, pitch=$ratio, channel=$channel",
                            )
                        }
                    }
                    assertEquals(0, unit.reset())
                    failSource = true
                    assertEquals(-50, unit.render(maxFrames, buffers, 1f, count.ptr, flags.ptr))
                } finally {
                    unit.close()
                }
            }
        }
    }
}
