package com.metrolist.shared.playback

import com.metrolist.shared.playback.ffmpeg.FFmpegFrameGrabber
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_BGRA
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_NV12
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_YUV420P
import org.bytedeco.ffmpeg.global.avutil.av_frame_alloc
import org.bytedeco.ffmpeg.global.avutil.av_frame_free
import org.bytedeco.ffmpeg.global.avutil.av_frame_get_buffer
import org.bytedeco.ffmpeg.global.swscale.SWS_BILINEAR
import org.bytedeco.ffmpeg.global.swscale.sws_freeContext
import org.bytedeco.ffmpeg.global.swscale.sws_getContext
import org.bytedeco.ffmpeg.global.swscale.sws_scale
import org.bytedeco.javacpp.BytePointer
import org.bytedeco.javacpp.DoublePointer
import org.bytedeco.javacpp.Pointer
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorSpace
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class VideoPointerRenderingTest {
    @Test
    fun scalingSmallPortraitFramesStaysInsideVideoPlaneStorage() {
        FFmpegFrameGrabber.tryLoad()
        for (format in listOf(AV_PIX_FMT_YUV420P, AV_PIX_FMT_NV12)) {
            val grabber = FFmpegFrameGrabber("unused")
            val source = av_frame_alloc().width(720).height(1280).format(format)
            assertTrue(av_frame_get_buffer(source, 32) >= 0)
            val sourcePlanes = if (format == AV_PIX_FMT_NV12) 2 else 3
            repeat(sourcePlanes) { index ->
                source
                    .data(index)
                    .capacity(source.linesize(index).toLong() * if (index == 0) 1280 else 640)
                    .fill<Pointer>(if (index == 0) 100 else 128)
            }
            FFmpegFrameGrabber::class.java
                .getDeclaredField("picture")
                .apply { isAccessible = true }
                .set(grabber, source)
            try {
                for ((width, height) in listOf(4 to 6, 6 to 10, 318 to 564)) {
                    val planes = List(3) { Bitmap() }
                    val buffers = mutableListOf<BytePointer>()
                    try {
                        planes.forEachIndexed { index, bitmap ->
                            val planeWidth = if (index == 0) width else (width + 1) / 2
                            val planeHeight = if (index == 0) height else (height + 1) / 2
                            assertTrue(
                                bitmap.allocVideoPixels(ImageInfo(planeWidth, planeHeight, ColorType.ALPHA_8, ColorAlphaType.PREMUL)),
                            )
                            // Guard the same layout as the bitmap without risking corruption of the test process heap.
                            val size = bitmap.rowBytes.toLong() * (planeHeight - 1) + planeWidth
                            buffers += BytePointer(size + 64).apply { fill<Pointer>(197) }
                        }
                        assertNotNull(
                            grabber.processPlanarImageToAddresses(
                                buffers[0].address(),
                                planes[0].rowBytes,
                                buffers[1].address(),
                                planes[1].rowBytes,
                                buffers[2].address(),
                                planes[2].rowBytes,
                                width,
                                height,
                            ),
                        )
                        planes.forEachIndexed { index, bitmap ->
                            val size = bitmap.rowBytes.toLong() * (bitmap.height - 1) + bitmap.width
                            repeat(64) { offset ->
                                assertEquals(
                                    197.toByte(),
                                    buffers[index].get(size + offset),
                                    "format $format ${width}x$height plane $index offset $offset",
                                )
                            }
                        }
                    } finally {
                        buffers.forEach { it.close() }
                        planes.forEach { it.close() }
                    }
                }
            } finally {
                grabber.release()
            }
        }
    }

    private class DirectMemoryPointer(
        address: Long,
        size: Long,
    ) : Pointer() {
        init {
            this.address = address
            this.capacity = size
            this.limit = size
            this.position = 0
        }
    }

    @Test
    fun testSwsScaleDirectlyIntoSkiaBitmapPointer() {
        FFmpegFrameGrabber.tryLoad()

        val width = 64
        val height = 64
        val stride = width * 4
        val info = ImageInfo(width, height, ColorType.BGRA_8888, ColorAlphaType.PREMUL, ColorSpace.sRGB)

        val bitmap = Bitmap()
        bitmap.allocPixels(info, stride)
        val pixmap = bitmap.peekPixels()
        assertNotNull(pixmap)
        val dstAddr = pixmap.addr

        // Allocate a source AVFrame in YUV420P
        val srcFrame = av_frame_alloc()
        srcFrame.width(width)
        srcFrame.height(height)
        srcFrame.format(AV_PIX_FMT_YUV420P)
        av_frame_get_buffer(srcFrame, 32)

        // Fill Y with 255 (white), U and V with 128 (neutral chroma)
        srcFrame.data(0).fill<Pointer>(255)
        srcFrame.data(1).fill<Pointer>(128)
        srcFrame.data(2).fill<Pointer>(128)

        // SwsContext
        val sws =
            sws_getContext(
                width,
                height,
                AV_PIX_FMT_YUV420P,
                width,
                height,
                AV_PIX_FMT_BGRA,
                SWS_BILINEAR,
                null,
                null,
                null as DoublePointer?,
            )
        assertNotNull(sws)

        // Wrap the Skia native buffer address into an AVFrame destination
        val dstFrame = av_frame_alloc()
        dstFrame.width(width)
        dstFrame.height(height)
        dstFrame.format(AV_PIX_FMT_BGRA)
        val dstBytePtr = BytePointer(DirectMemoryPointer(dstAddr, (stride * height).toLong()))
        dstFrame.data(0, dstBytePtr)
        dstFrame.linesize(0, stride)

        val scaledHeight =
            sws_scale(
                sws,
                srcFrame.data(),
                srcFrame.linesize(),
                0,
                height,
                dstFrame.data(),
                dstFrame.linesize(),
            )
        assertEquals(height, scaledHeight)

        bitmap.notifyPixelsChanged()

        // Verify color: YUV (255, 128, 128) converted to RGBA is White (0xFFFFFFFF)
        val color = bitmap.getColor(0, 0)
        assertEquals(0xFFFFFFFF.toInt(), color)

        // Verify Skia Image can wrap the rendered Bitmap directly
        val skiaImage = Image.makeFromBitmap(bitmap)
        assertNotNull(skiaImage)
        assertEquals(width, skiaImage.width)
        assertEquals(height, skiaImage.height)

        sws_freeContext(sws)
        av_frame_free(srcFrame)
        av_frame_free(dstFrame)
    }

    @Test
    fun closingAFrameWaitsForAnActiveDrawAndRejectsLaterDraws() {
        val drawStarted = CountDownLatch(1)
        val releaseDraw = CountDownLatch(1)
        val frame = VideoFrame(2, 2, VideoPixelFormat.BGRA)
        val drawThread =
            Thread {
                frame.drawSafely {
                    drawStarted.countDown()
                    releaseDraw.await()
                }
            }.apply {
                isDaemon = true
                start()
            }
        assertTrue(drawStarted.await(5, TimeUnit.SECONDS))

        val closeStarted = CountDownLatch(1)
        val frameClosed = CountDownLatch(1)
        val closeThread =
            Thread {
                closeStarted.countDown()
                frame.close()
                frameClosed.countDown()
            }.apply {
                isDaemon = true
                start()
            }
        assertTrue(closeStarted.await(5, TimeUnit.SECONDS))
        assertFalse(frameClosed.await(50, TimeUnit.MILLISECONDS))

        releaseDraw.countDown()
        drawThread.join()
        closeThread.join()
        assertFalse(frame.drawSafely { error("Closed frame must not be drawn") })
    }
}
