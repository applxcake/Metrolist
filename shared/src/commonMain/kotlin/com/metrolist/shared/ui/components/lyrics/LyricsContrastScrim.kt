package com.metrolist.shared.ui.components.lyrics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import com.metrolist.shared.ui.components.artworkBackdropRequest
import com.metrolist.shared.ui.player.LocalPlayerTrackArtwork
import com.metrolist.shared.ui.utils.toImageBitmap
import kotlinx.coroutines.delay

internal fun lyricsContrastScrimAlpha(
    textColor: Color,
    backgrounds: List<Color>,
): Float {
    fun readable(alpha: Float): Boolean =
        backgrounds.all { background ->
            val luminance =
                Color.Black
                    .copy(alpha = alpha)
                    .compositeOver(background)
                    .luminance()
            (textColor.luminance() + 0.05f) / (luminance + 0.05f) >= 4.5f
        }

    if (readable(0f)) return 0f
    var low = 0f
    var high = 1f
    repeat(16) {
        val middle = (low + high) / 2f
        if (readable(middle)) high = middle else low = middle
    }
    return high
}

private fun Color.upperBound(other: Color): Color = Color(maxOf(red, other.red), maxOf(green, other.green), maxOf(blue, other.blue))

/** Adds only the black scrim still needed after the backdrop's existing treatment. */
@Composable
fun LyricsContrastScrim(
    backgroundColors: List<Color>,
    artworkUrl: String? = null,
    artworkScrimAlpha: Float = 0f,
    artworkWhiteAlpha: Float = 0f,
    artworkColorScale: Float = 1f,
) {
    val textColor = resolveLyricsTextColor(Color.White)
    val context = LocalPlatformContext.current
    val prepared = LocalPlayerTrackArtwork.current?.takeIf { it.url == artworkUrl }?.bitmap
    val bitmap =
        if (artworkUrl != null && prepared == null) {
            val request = remember(context, artworkUrl) { artworkBackdropRequest(context, artworkUrl) }
            val painter = key(artworkUrl) { rememberAsyncImagePainter(request) }
            val state by painter.state.collectAsState()
            remember(state) { (state as? AsyncImagePainter.State.Success)?.result?.image?.toImageBitmap() }
        } else {
            prepared
        }
    val artworkUpperBound =
        remember(bitmap) {
            bitmap?.toPixelMap()?.let { pixels ->
                var bound = Color.Black
                // The backdrop is heavily blurred; use a normalized grid even for full-size prepared covers.
                repeat(64) { y ->
                    repeat(64) { x ->
                        bound = bound.upperBound(pixels[x * pixels.width / 64, y * pixels.height / 64])
                    }
                }
                bound
            } ?: Color.White
        }
    var previousUpperBound by remember { mutableStateOf(artworkUpperBound) }
    LaunchedEffect(artworkUpperBound) {
        // Cover both images until the existing artwork and liquid crossfades finish.
        previousUpperBound = previousUpperBound.upperBound(artworkUpperBound)
        delay(1000)
        previousUpperBound = artworkUpperBound
    }
    val backgrounds =
        if (artworkUrl != null) {
            val sourceBound = artworkUpperBound.upperBound(previousUpperBound)
            val bound =
                Color(
                    (sourceBound.red * artworkColorScale).coerceAtMost(1f),
                    (sourceBound.green * artworkColorScale).coerceAtMost(1f),
                    (sourceBound.blue * artworkColorScale).coerceAtMost(1f),
                )
            val treated =
                Color.White.copy(alpha = artworkWhiteAlpha).compositeOver(
                    Color.Black.copy(alpha = artworkScrimAlpha).compositeOver(bound),
                )
            if (bitmap == null) backgroundColors + treated else listOf(treated)
        } else {
            backgroundColors
        }
    val alpha = lyricsContrastScrimAlpha(textColor, backgrounds)
    if (alpha > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = alpha)))
}
