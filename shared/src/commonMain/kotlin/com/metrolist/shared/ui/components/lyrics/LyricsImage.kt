package com.metrolist.shared.ui.components.lyrics

import androidx.compose.ui.graphics.Color
import com.materialkolor.quantize.QuantizerCelebi
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.ui.theme.toHsv

internal const val LYRICS_SHARE_LINE_LIMIT = 5

internal fun toggleLyricsShareLine(
    selected: Set<Int>,
    index: Int,
): Set<Int> =
    when {
        index in selected -> selected - index
        selected.size < LYRICS_SHARE_LINE_LIMIT -> selected + index
        else -> selected
    }

internal fun selectedLyricsText(
    lyrics: List<LyricsEntry>,
    selected: Set<Int>,
): String = selected.sorted().mapNotNull { lyrics.getOrNull(it)?.text?.takeIf(String::isNotBlank) }.joinToString("\n")

internal fun lyricsArtworkPalette(pixels: IntArray): List<Color> =
    QuantizerCelebi
        .quantize(pixels.filter { it ushr 24 >= 128 }.toIntArray(), 16)
        .entries
        .sortedByDescending { it.value }
        .map { Color(it.key) }
        .filter { it.toHsv()[1] > 0.2f }
        .take(5)

// A small software blur also works on Android versions without RenderEffect support.
internal fun blurLyricsArtwork(
    pixels: IntArray,
    width: Int,
    height: Int,
    radius: Int,
): IntArray {
    require(width > 0 && height > 0 && pixels.size == width * height && radius >= 0)
    var source = pixels.copyOf()
    for (horizontal in listOf(true, false)) {
        val output = IntArray(source.size)
        for (y in 0 until height) {
            for (x in 0 until width) {
                var red = 0
                var green = 0
                var blue = 0
                for (offset in -radius..radius) {
                    val sx = if (horizontal) (x + offset).coerceIn(0, width - 1) else x
                    val sy = if (horizontal) y else (y + offset).coerceIn(0, height - 1)
                    val color = source[sy * width + sx]
                    red += color ushr 16 and 255
                    green += color ushr 8 and 255
                    blue += color and 255
                }
                val count = radius * 2 + 1
                output[y * width + x] = (255 shl 24) or ((red / count) shl 16) or ((green / count) shl 8) or (blue / count)
            }
        }
        source = output
    }
    return source
}
