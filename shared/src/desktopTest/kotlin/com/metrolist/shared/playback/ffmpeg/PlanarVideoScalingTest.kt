package com.metrolist.shared.playback.ffmpeg

import org.bytedeco.ffmpeg.global.avutil.AVCOL_RANGE_JPEG
import org.bytedeco.ffmpeg.global.avutil.AVCOL_RANGE_MPEG
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_NV12
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_NV21
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_YUV420P
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_YUVJ420P
import org.bytedeco.ffmpeg.global.avutil.av_frame_alloc
import org.bytedeco.ffmpeg.global.avutil.av_frame_free
import org.bytedeco.ffmpeg.global.avutil.av_frame_get_buffer
import org.bytedeco.javacpp.BytePointer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class PlanarVideoScalingTest {
    @Test
    fun scalingPreservesPlanesAndColorRangeAcrossSizesAndFormats() {
        FFmpegFrameGrabber.tryLoad()
        val grabber = FFmpegFrameGrabber("unused")
        val pictureField = FFmpegFrameGrabber::class.java.getDeclaredField("picture").apply { isAccessible = true }
        try {
            for (format in listOf(AV_PIX_FMT_NV12, AV_PIX_FMT_NV21, AV_PIX_FMT_YUV420P, AV_PIX_FMT_YUVJ420P)) {
                val source = assertNotNull(av_frame_alloc())
                try {
                    source.width(64).height(36).format(format)
                    val range = if (format == AV_PIX_FMT_YUVJ420P) AVCOL_RANGE_JPEG else AVCOL_RANGE_MPEG
                    source.color_range(range)
                    assertTrue(av_frame_get_buffer(source, 32) >= 0)
                    for (row in 0 until 36) {
                        for (column in 0 until 64) source.data(0).put((row * source.linesize(0) + column).toLong(), 100)
                    }
                    for (row in 0 until 18) {
                        for (column in 0 until 32) {
                            if (format == AV_PIX_FMT_NV12 || format == AV_PIX_FMT_NV21) {
                                val offset = (row * source.linesize(1) + 2 * column).toLong()
                                source.data(1).put(offset, if (format == AV_PIX_FMT_NV12) 80 else 180.toByte())
                                source.data(1).put(offset + 1, if (format == AV_PIX_FMT_NV12) 180.toByte() else 80)
                            } else {
                                source.data(1).put((row * source.linesize(1) + column).toLong(), 80)
                                source.data(2).put((row * source.linesize(2) + column).toLong(), 180.toByte())
                            }
                        }
                    }
                    pictureField.set(grabber, source)
                    for ((width, height) in listOf(32 to 18, 48 to 28, 64 to 36)) {
                        BytePointer((width * height).toLong()).use { y ->
                            BytePointer((width * height / 4).toLong()).use { u ->
                                BytePointer((width * height / 4).toLong()).use { v ->
                                    val result =
                                        assertNotNull(
                                            grabber.processPlanarImageToAddresses(
                                                y.address(),
                                                width,
                                                u.address(),
                                                width / 2,
                                                v.address(),
                                                width / 2,
                                                width,
                                                height,
                                            ),
                                        )
                                    assertEquals(width, result.width)
                                    assertEquals(height, result.height)
                                    assertEquals(range, result.colorRange)
                                    assertEquals(100.toByte(), y.get(0))
                                    assertEquals(80.toByte(), u.get(0))
                                    assertEquals(180.toByte(), v.get(0))
                                    assertEquals(100.toByte(), y.get((width * height - 1).toLong()))
                                }
                            }
                        }
                    }
                } finally {
                    pictureField.set(grabber, null)
                    av_frame_free(source)
                }
            }
        } finally {
            grabber.release()
        }
    }
}
