package com.metrolist.shared.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.ContentScale
import coil3.SingletonImageLoader
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import com.metrolist.shared.generated.resources.Res
import com.metrolist.shared.generated.resources.logo
import com.metrolist.shared.ui.components.images.AsyncImage
import com.metrolist.shared.ui.utils.toImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.painterResource

@Composable
fun PlaylistCoverImage(
    url: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    val context = LocalPlatformContext.current
    var isCollage by remember(url) { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(url, context) {
        isCollage =
            when {
                url.isNullOrBlank() -> {
                    true
                }

                isKnownGeneratedCollageUrl(url) -> {
                    true
                }

                else -> {
                    runCatching {
                        val request =
                            ImageRequest
                                .Builder(context)
                                .data(url)
                                .size(64, 64)
                                .build()
                        val result = SingletonImageLoader.get(context).execute(request) as? SuccessResult
                        result?.image?.toImageBitmap()?.let { bitmap ->
                            withContext(Dispatchers.Default) { bitmap.isFourTileCollage() }
                        } ?: false
                    }.getOrDefault(false)
                }
            }
    }

    if (isCollage == false && !url.isNullOrBlank()) {
        AsyncImage(url = url, modifier = modifier, contentScale = contentScale)
    } else {
        androidx.compose.foundation.Image(
            painter = painterResource(Res.drawable.logo),
            contentDescription = null,
            modifier = modifier,
            contentScale = contentScale,
        )
    }
}

internal fun isKnownGeneratedCollageUrl(url: String): Boolean {
    val normalizedUrl = url.lowercase()
    return "mosaic.scdn.co" in normalizedUrl || "/mosaic/" in normalizedUrl
}

internal fun ImageBitmap.isFourTileCollage(): Boolean {
    val pixels = toPixelMap()
    return isFourTileCollage(width, height) { x, y -> pixels[x, y].toArgb() }
}

internal fun isFourTileCollage(
    width: Int,
    height: Int,
    pixelAt: (Int, Int) -> Int,
): Boolean {
    val side = minOf(width, height)
    if (side < 8 || width.toFloat() / height.toFloat() !in 0.85f..1.15f) return false

    val centerX = width / 2
    val centerY = height / 2
    val verticalSeam = seamContrast(centerX, centerY, vertical = true, pixelAt)
    val horizontalSeam = seamContrast(centerY, centerX, vertical = false, pixelAt)
    return verticalSeam && horizontalSeam
}

private fun seamContrast(
    seam: Int,
    otherSeam: Int,
    vertical: Boolean,
    pixelAt: (Int, Int) -> Int,
): Boolean {
    val extent = otherSeam * 2
    val start = (extent / 8).coerceAtLeast(2)
    val end = (extent * 7 / 8).coerceAtMost(extent - 2)
    var seamContrast = 0.0
    var baselineContrast = 0.0
    var samples = 0

    for (position in start..end) {
        if (kotlin.math.abs(position - otherSeam) <= 4) continue
        val before = if (vertical) pixelAt(seam - 1, position) else pixelAt(position, seam - 1)
        val after = if (vertical) pixelAt(seam + 1, position) else pixelAt(position, seam + 1)
        val nearBefore = if (vertical) pixelAt(seam - 4, position) else pixelAt(position, seam - 4)
        val innerBefore = if (vertical) pixelAt(seam - 2, position) else pixelAt(position, seam - 2)
        val innerAfter = if (vertical) pixelAt(seam + 2, position) else pixelAt(position, seam + 2)
        val nearAfter = if (vertical) pixelAt(seam + 4, position) else pixelAt(position, seam + 4)
        val contrast = colorDistance(before, after)
        val baseline = (colorDistance(nearBefore, innerBefore) + colorDistance(innerAfter, nearAfter)) / 2.0
        seamContrast += contrast
        baselineContrast += baseline
        samples++
    }

    if (samples == 0) return false
    val meanSeam = seamContrast / samples
    val meanBaseline = baselineContrast / samples
    return meanSeam >= 24 && meanSeam >= meanBaseline * 1.7
}

private fun colorDistance(
    first: Int,
    second: Int,
): Int {
    val redDistance = kotlin.math.abs((first shr 16 and 0xFF) - (second shr 16 and 0xFF))
    val greenDistance = kotlin.math.abs((first shr 8 and 0xFF) - (second shr 8 and 0xFF))
    val blueDistance = kotlin.math.abs((first and 0xFF) - (second and 0xFF))
    return (redDistance + greenDistance + blueDistance) / 3
}
