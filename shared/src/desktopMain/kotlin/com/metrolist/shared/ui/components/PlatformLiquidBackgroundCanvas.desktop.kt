package com.metrolist.shared.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.RememberObserver
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import coil3.toBitmap
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Paint
import org.jetbrains.skia.PaintMode
import org.jetbrains.skia.Rect
import org.jetbrains.skia.SamplingMode
import org.jetbrains.skia.Surface
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.ColorMatrix as ComposeColorMatrix
import org.jetbrains.skia.Canvas as SkiaCanvas
import org.jetbrains.skia.ColorFilter as SkiaColorFilter
import org.jetbrains.skia.ColorMatrix as SkiaColorMatrix

private const val SCRIM_COLOR_1 = 0x80000000.toInt()
private const val SCRIM_COLOR_2 = 0x0DFFFFFF

private class DesktopArtImageSlot : AutoCloseable {
    private var art: LayerArt? = null
    private var image: Image? = null

    fun resolve(target: LayerArt?): Image? {
        if (target === art) return image
        image?.close()
        art = target
        image =
            target?.image?.let { img ->
                runCatching {
                    val skiaBitmap = (img as? coil3.BitmapImage)?.bitmap ?: img.toBitmap()
                    if (!skiaBitmap.isImmutable) {
                        skiaBitmap.setImmutable()
                    }
                    Image.makeFromBitmap(skiaBitmap)
                }.getOrNull()
            }
        return image
    }

    override fun close() {
        image?.close()
        image = null
        art = null
    }
}

private class DesktopLiquidBlurCache(
    val width: Int,
    val height: Int,
    val blurRadius: Float,
) : AutoCloseable {
    private val surface: Surface = Surface.makeRasterN32Premul(width, height)
    private val blurFilter: ImageFilter = ImageFilter.makeBlur(blurRadius, blurRadius, FilterTileMode.CLAMP)
    private val layerPaint: Paint = Paint()
    private val blurPaint: Paint = Paint().apply { imageFilter = blurFilter }
    private val scrimPaint: Paint = Paint().apply { mode = PaintMode.FILL }

    val srcRect: Rect = Rect.makeWH(width.toFloat(), height.toFloat())

    private val w = width.toFloat()
    private val h = height.toFloat()
    private val maxDim = (max(w, h) * 1.3f).roundToInt().toFloat()
    private val pivot = maxDim / 2f
    private val offsetX = -(maxDim - w) / 2f
    private val offsetY = -(maxDim - h) / 2f

    private var cachedSaturation: Float = -1f
    private var lastImage: Image? = null
    private var lastActive: Image? = null
    private var lastPrevious: Image? = null
    private var lastAlpha: Float = -1f
    private var lastRotation: Long = Long.MIN_VALUE

    fun render(
        activeImage: Image?,
        previousImage: Image?,
        crossfadeAlpha: Float,
        rotationTimeMs: Long,
        saturation: Float,
    ): Image {
        val cached = lastImage
        if (cached != null &&
            activeImage === lastActive &&
            previousImage === lastPrevious &&
            crossfadeAlpha == lastAlpha &&
            rotationTimeMs == lastRotation &&
            saturation == cachedSaturation
        ) {
            return cached
        }
        lastActive = activeImage
        lastPrevious = previousImage
        lastAlpha = crossfadeAlpha
        lastRotation = rotationTimeMs

        if (cachedSaturation != saturation) {
            cachedSaturation = saturation
            val matrix = ComposeColorMatrix().apply { setToSaturation(saturation) }
            layerPaint.colorFilter?.close()
            layerPaint.colorFilter = SkiaColorFilter.makeMatrix(SkiaColorMatrix(matrix.values))
        }

        val canvas = surface.canvas
        canvas.clear(0)

        val curRotM = -360f * (rotationTimeMs % 130_000L) / 130_000f
        val curRotN = 360f * (rotationTimeMs % 90_000L) / 90_000f
        val curRotO = 360f * (rotationTimeMs % 70_000L) / 70_000f

        val layerCount = canvas.saveLayer(null, blurPaint)

        if (previousImage != null && crossfadeAlpha < 1f) {
            drawLayers(canvas, previousImage, 1f - crossfadeAlpha, curRotM, curRotN, curRotO)
        }
        if (activeImage != null) {
            drawLayers(canvas, activeImage, crossfadeAlpha, curRotM, curRotN, curRotO)
        }

        // Apple Music background gradient scrims
        scrimPaint.color = SCRIM_COLOR_1
        canvas.drawPaint(scrimPaint)
        scrimPaint.color = SCRIM_COLOR_2
        canvas.drawPaint(scrimPaint)

        canvas.restoreToCount(layerCount)

        lastImage?.close()
        val snapshot = surface.makeImageSnapshot()
        lastImage = snapshot
        return snapshot
    }

    private fun drawLayers(
        canvas: SkiaCanvas,
        srcImage: Image,
        alpha: Float,
        curRotM: Float,
        curRotN: Float,
        curRotO: Float,
    ) {
        if (alpha <= 0f) return
        val srcH = srcImage.height.toFloat()
        if (srcImage.width <= 0 || srcH <= 0f) return

        layerPaint.alpha = (alpha * 255f).roundToInt().coerceIn(0, 255)

        val scale = maxDim / srcH

        // Layer 1: center rotation M
        val count1 = canvas.save()
        canvas.translate(offsetX, offsetY)
        canvas.rotate(curRotM, pivot, pivot)
        canvas.scale(scale, scale)
        canvas.drawImage(srcImage, 0f, 0f, layerPaint)
        canvas.restoreToCount(count1)

        // Layer 2: rotation N with offset
        val count2 = canvas.save()
        canvas.translate(offsetX - 0.95f * w, offsetY - 0.7f * h)
        canvas.rotate(curRotN, pivot, pivot)
        canvas.scale(scale, scale)
        canvas.drawImage(srcImage, 0f, 0f, layerPaint)
        canvas.restoreToCount(count2)

        // Layer 3: rotation O with offset and secondary center rotation
        val count3 = canvas.save()
        canvas.rotate(curRotO, w / 2f, h / 2f)
        canvas.translate(offsetX - 0.5f * w, offsetY + 0.7f * h)
        canvas.rotate(curRotO, pivot, pivot)
        canvas.scale(scale, scale)
        canvas.drawImage(srcImage, 0f, 0f, layerPaint)
        canvas.restoreToCount(count3)
    }

    override fun close() {
        lastImage?.close()
        lastImage = null
        surface.close()
        blurFilter.close()
        blurPaint.close()
        layerPaint.colorFilter?.close()
        layerPaint.close()
        scrimPaint.close()
    }
}

private class DesktopLiquidRenderer : RememberObserver {
    private var cache: DesktopLiquidBlurCache? = null
    private val activeSlot = DesktopArtImageSlot()
    private val previousSlot = DesktopArtImageSlot()

    fun draw(
        scope: DrawScope,
        activeArt: LayerArt,
        previousArt: LayerArt?,
        crossfadeAlpha: Float,
        rotationTimeMs: Long,
        reduceVisualEffects: Boolean,
    ) {
        val width = scope.size.width
        val height = scope.size.height
        if (width <= 0f || height <= 0f) return

        // Cap blur resolution so high-DPI / 4K displays don't exhaust CPU with massive convolution kernels.
        // Bilinear texture sampling during fullscreen upscale preserves identical soft liquid appearance.
        val maxTargetDim = if (reduceVisualEffects) 96f else 128f
        val aspect = width / height
        val scaledW: Int
        val scaledH: Int
        if (aspect >= 1f) {
            scaledW = maxTargetDim.roundToInt()
            scaledH = (maxTargetDim / aspect).roundToInt().coerceAtLeast(1)
        } else {
            scaledW = (maxTargetDim * aspect).roundToInt().coerceAtLeast(1)
            scaledH = maxTargetDim.roundToInt()
        }

        val blurRadius = if (reduceVisualEffects) 10f else 14f
        val saturation = if (reduceVisualEffects) 3.5f else 2.5f

        var current = cache
        if (current == null || current.width != scaledW || current.height != scaledH || current.blurRadius != blurRadius) {
            current?.close()
            current = DesktopLiquidBlurCache(scaledW, scaledH, blurRadius)
            cache = current
        }

        val renderedImage =
            current.render(
                activeImage = activeSlot.resolve(activeArt),
                previousImage = previousSlot.resolve(previousArt),
                crossfadeAlpha = crossfadeAlpha,
                rotationTimeMs = rotationTimeMs,
                saturation = saturation,
            )

        val bw = (width * 1.3f).roundToInt()
        val bh = (height * 1.3f).roundToInt()
        val tx = -(bw - width.roundToInt()) / 2
        val ty = -(bh - height.roundToInt()) / 2

        scope.drawIntoCanvas { canvas ->
            canvas.nativeCanvas.drawImageRect(
                renderedImage,
                current.srcRect,
                Rect.makeXYWH(tx.toFloat(), ty.toFloat(), bw.toFloat(), bh.toFloat()),
                SamplingMode.LINEAR,
                null,
                true,
            )
        }
    }

    private fun release() {
        cache?.close()
        cache = null
        activeSlot.close()
        previousSlot.close()
    }

    override fun onRemembered() = Unit

    override fun onForgotten() = release()

    override fun onAbandoned() = release()
}

@Composable
internal actual fun PlatformLiquidBackgroundCanvas(
    modifier: Modifier,
    activeArt: LayerArt,
    previousArt: LayerArt?,
    crossfadeAlpha: () -> Float,
    rotationTimeMs: () -> Long,
    reduceVisualEffects: Boolean,
) {
    val renderer = remember { DesktopLiquidRenderer() }
    Canvas(modifier = modifier.fillMaxSize()) {
        renderer.draw(
            scope = this,
            activeArt = activeArt,
            previousArt = previousArt,
            crossfadeAlpha = crossfadeAlpha(),
            rotationTimeMs = rotationTimeMs(),
            reduceVisualEffects = reduceVisualEffects,
        )
    }
}
