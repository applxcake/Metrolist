package com.metrolist.shared.playback

import com.metrolist.shared.playback.ffmpeg.FFmpegFrameGrabber
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_BGRA
import org.bytedeco.ffmpeg.global.avutil.AV_PIX_FMT_YUV420P
import org.bytedeco.ffmpeg.global.avutil.av_frame_alloc
import org.bytedeco.ffmpeg.global.avutil.av_frame_free
import org.bytedeco.ffmpeg.global.avutil.av_frame_get_buffer
import org.bytedeco.ffmpeg.global.swscale.SWS_BILINEAR
import org.bytedeco.ffmpeg.global.swscale.sws_freeContext
import org.bytedeco.ffmpeg.global.swscale.sws_getContext
import org.bytedeco.ffmpeg.global.swscale.sws_scale
import org.bytedeco.javacpp.BytePointer
import org.bytedeco.javacpp.Pointer
import org.bytedeco.javacpp.PointerPointer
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
                null as org.bytedeco.javacpp.DoublePointer?,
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

    @Test
    fun testHardwareAccelerationSetupAndRelease() {
        FFmpegFrameGrabber.tryLoad()

        val grabber =
            FFmpegFrameGrabber("dummy.mp4").apply {
                options["hwaccel"] = "auto"
            }
        assertEquals(false, grabber.isHardwareAccelerated)
        grabber.release()
        assertEquals(false, grabber.isHardwareAccelerated)
    }

    @Test
    fun testPlanarVideoFrameCreationAndProperties() {
        val width = 128
        val height = 72
        val yInfo = ImageInfo(width, height, ColorType.GRAY_8, ColorAlphaType.PREMUL)
        val planeY = Bitmap().apply { allocPixels(yInfo, width) }

        val chromaW = (width + 1) / 2
        val chromaH = (height + 1) / 2
        val uInfo = ImageInfo(chromaW, chromaH, ColorType.GRAY_8, ColorAlphaType.PREMUL)
        val planeU = Bitmap().apply { allocPixels(uInfo, chromaW) }
        val planeV = Bitmap().apply { allocPixels(uInfo, chromaW) }

        val frame =
            VideoFrame(
                width = width,
                height = height,
                format = VideoPixelFormat.YUV420P,
                colorSpace = VideoColorSpace.BT709,
                colorRange = VideoColorRange.LIMITED,
                planeY = planeY,
                planeU = planeU,
                planeV = planeV,
                timestampMs = 1234L,
            )

        assertEquals(width, frame.width)
        assertEquals(height, frame.height)
        assertEquals(VideoPixelFormat.YUV420P, frame.format)
        assertEquals(VideoColorSpace.BT709, frame.colorSpace)
        assertEquals(VideoColorRange.LIMITED, frame.colorRange)
        assertNotNull(frame.planeY)
        assertNotNull(frame.planeU)
        assertNotNull(frame.planeV)
        assertEquals(1234L, frame.timestampMs)
        assertTrue(frame.drawSafely { assertEquals(width, this.width) })
        frame.close()
        assertFalse(frame.drawSafely { error("Closed frame must not be drawn") })
    }
}
