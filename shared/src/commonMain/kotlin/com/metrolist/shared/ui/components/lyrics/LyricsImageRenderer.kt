package com.metrolist.shared.ui.components.lyrics

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.metrolist.shared.ui.theme.getGradientColors

internal enum class LyricsImageBackground { SOLID, BLUR, GRADIENT }

internal data class LyricsImageStyle(
    val background: LyricsImageBackground = LyricsImageBackground.SOLID,
    val backgroundColor: Color = Color(0xFF242424),
    val textColor: Color = Color.White,
    val secondaryColor: Color = Color.White.copy(alpha = 0.7f),
    val alignment: TextAlign = TextAlign.Center,
)

private fun DrawScope.drawCover(
    image: ImageBitmap,
    topLeft: Offset,
    side: Float,
) {
    val crop = minOf(image.width, image.height)
    drawImage(
        image,
        srcOffset = IntOffset((image.width - crop) / 2, (image.height - crop) / 2),
        srcSize = IntSize(crop, crop),
        dstOffset = IntOffset(topLeft.x.toInt(), topLeft.y.toInt()),
        dstSize = IntSize(side.toInt(), side.toInt()),
        filterQuality = FilterQuality.High,
    )
}

internal fun prepareLyricsArtwork(image: ImageBitmap): Pair<List<Color>, ImageBitmap> {
    val sample = ImageBitmap(64, 64)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(sample), Size(64f, 64f)) {
        drawRect(Color.Black)
        drawCover(image, Offset.Zero, 64f)
    }
    val pixels = IntArray(64 * 64)
    sample.readPixels(pixels)
    val palette = lyricsArtworkPalette(pixels)
    val blurred = blurLyricsArtwork(pixels, 64, 64, 6)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(sample), Size(64f, 64f)) {
        blurred.forEachIndexed { index, pixel ->
            drawRect(Color(pixel), Offset((index % 64).toFloat(), (index / 64).toFloat()), Size(1f, 1f))
        }
    }
    return palette to sample
}

internal fun renderLyricsImage(
    lyrics: String,
    title: String,
    artist: String,
    appName: String,
    artwork: ImageBitmap?,
    blurredArtwork: ImageBitmap?,
    palette: List<Color>,
    style: LyricsImageStyle,
    textMeasurer: TextMeasurer,
    logo: Painter,
    layoutDirection: LayoutDirection,
): ImageBitmap {
    val bitmap = ImageBitmap(2160, 2160)
    val scale = 2160f / 340f
    val density = Density(scale, fontScale = 1f)
    val width = 284f * scale
    val lyricsTop = 110f * scale
    val lyricsHeight = 146f * scale
    val textStyle = TextStyle(color = style.textColor, fontWeight = FontWeight.Bold, textAlign = style.alignment)

    fun measureLyrics(size: Int) =
        textMeasurer.measure(
            lyrics,
            style = textStyle.copy(fontSize = size.sp, lineHeight = (size * 1.2f).sp),
            constraints = Constraints(minWidth = width.toInt(), maxWidth = width.toInt()),
            density = density,
            layoutDirection = layoutDirection,
        )
    var low = 1
    var high = 50
    while (low < high) {
        val mid = (low + high + 1) / 2
        if (measureLyrics(mid).size.height <= lyricsHeight) low = mid else high = mid - 1
    }
    val lyricsLayout = measureLyrics(low)
    require(lyricsLayout.size.height <= lyricsHeight) { "Lyrics do not fit in image" }
    CanvasDrawScope().draw(density, layoutDirection, Canvas(bitmap), Size(2160f, 2160f)) {
        val path = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(20 * scale))) }
        clipPath(path) {
            drawRect(style.backgroundColor)
            when (style.background) {
                LyricsImageBackground.SOLID -> {}

                LyricsImageBackground.BLUR -> {
                    if (blurredArtwork != null) {
                        drawCover(blurredArtwork, Offset.Zero, size.width)
                        drawRect(Color.Black.copy(alpha = 0.3f))
                    }
                }

                LyricsImageBackground.GRADIENT -> {
                    val colors = palette.firstOrNull()?.let(::getGradientColors) ?: listOf(style.backgroundColor, style.backgroundColor)
                    drawRect(Brush.linearGradient(colors))
                }
            }
            artwork?.let { drawCover(it, Offset(28 * scale, 28 * scale), 64 * scale) }

            fun label(
                text: String,
                x: Float,
                y: Float,
                fontSize: Float,
                color: Color,
                maxWidth: Float,
            ) {
                val layout =
                    textMeasurer.measure(
                        text,
                        style = TextStyle(color = color, fontSize = fontSize.sp, fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        constraints = Constraints(maxWidth = (maxWidth * scale).toInt()),
                        density = density,
                        layoutDirection = layoutDirection,
                    )
                drawText(layout, topLeft = Offset(x * scale, y * scale))
            }
            val headerX = if (artwork == null) 28f else 108f
            label(title, headerX, 34f, 20f, style.textColor, 312f - headerX)
            label(artist, headerX, 63f, 16f, style.secondaryColor, 312f - headerX)
            drawText(lyricsLayout, topLeft = Offset(28 * scale, lyricsTop + (lyricsHeight - lyricsLayout.size.height) / 2))
            drawCircle(style.secondaryColor, radius = 22 * scale, center = Offset(50 * scale, 290 * scale))
            translate(31 * scale, 271 * scale) {
                with(logo) { draw(Size(38 * scale, 38 * scale), colorFilter = ColorFilter.tint(style.backgroundColor)) }
            }
            label(appName, 80f, 281f, 14f, style.secondaryColor, 232f)
        }
    }
    return bitmap
}
