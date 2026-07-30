/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.constants.ThumbnailCornerRadius
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.ThemeColorExtractor
import com.metrolist.shared.utils.sizedArtworkUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.net.URI
import java.util.LinkedHashMap
import java.util.concurrent.ConcurrentHashMap
import coil3.compose.AsyncImage as CoilAsyncImage
import org.jetbrains.skia.Image as SkiaImage

private const val THEME_SAMPLE_WIDTH = 256
private const val MAX_THEME_ARTWORK_BYTES = 12 * 1024 * 1024

/** Scale a SkiaImage down to fit within [maxWidth], preserving aspect ratio. */
private fun org.jetbrains.skia.Image.scaledTo(maxWidth: Int): org.jetbrains.skia.Image {
    if (width <= maxWidth) return this
    val scale = maxWidth.toFloat() / width
    val dstW = maxWidth
    val dstH = (height * scale).toInt().coerceAtLeast(1)
    return org.jetbrains.skia.Surface.makeRasterN32Premul(dstW, dstH).use { surface ->
        org.jetbrains.skia.Paint().use { paint ->
            paint.isAntiAlias = true
            surface.canvas.drawImageRect(
                this,
                org.jetbrains.skia.Rect
                    .makeWH(width.toFloat(), height.toFloat()),
                org.jetbrains.skia.Rect
                    .makeWH(dstW.toFloat(), dstH.toFloat()),
                org.jetbrains.skia.SamplingMode.LINEAR,
                paint,
                true,
            )
        }
        surface.makeImageSnapshot()
    }
}

private data class ArtworkThemeData(
    val seedColor: Color,
    val isBright: Boolean,
)

private val artworkThemeCache =
    object : LinkedHashMap<String, ArtworkThemeData>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ArtworkThemeData>): Boolean = size > 15
    }
private val artworkThemeCacheMutex = Mutex()
private val artworkThemeRequestMutexes = ConcurrentHashMap<String, Mutex>()

@Composable
fun AsyncImage(
    url: String,
    modifier: Modifier = Modifier,
    extractColor: Boolean = false,
    shape: Shape = RoundedCornerShape(ThumbnailCornerRadius),
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center,
    maxDecodeWidth: Int? = null, // if set, bitmap is downscaled to this width at decode time
) {
    if (url.isBlank()) {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant, shape), contentAlignment = Alignment.Center) {
            Icon(MetrolistIcons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))
        }
        return
    }
    val context = LocalPlatformContext.current
    val model =
        remember(url, maxDecodeWidth, context) {
            if (maxDecodeWidth == null) {
                url
            } else {
                ImageRequest
                    .Builder(context)
                    .data(url)
                    .size(maxDecodeWidth, maxDecodeWidth)
                    .build()
            }
        }
    var hasError by remember(url) { mutableStateOf(false) }

    LaunchedEffect(url, extractColor) {
        if (!extractColor || !Settings.shared.dynamicTheme) return@LaunchedEffect
        val requestMutex = artworkThemeRequestMutexes.computeIfAbsent(url) { Mutex() }
        val themeData =
            try {
                withContext(Dispatchers.IO) {
                    requestMutex.withLock {
                        artworkThemeCacheMutex.withLock { artworkThemeCache[url] }
                            ?: runCatching { loadArtworkTheme(url) }
                                .getOrNull()
                                ?.also { theme -> artworkThemeCacheMutex.withLock { artworkThemeCache[url] = theme } }
                    }
                }
            } finally {
                artworkThemeRequestMutexes.remove(url, requestMutex)
            } ?: return@LaunchedEffect
        if (Settings.shared.dynamicTheme) {
            UiState.seedColor = themeData.seedColor
            Settings.shared.applyAutoNightMode(
                themeData.isBright,
                themeData.seedColor.red,
                themeData.seedColor.green,
                themeData.seedColor.blue,
            )
        }
    }

    Box(modifier.clip(shape).background(MaterialTheme.colorScheme.surfaceVariant), contentAlignment = Alignment.Center) {
        CoilAsyncImage(
            model = model,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = contentScale,
            alignment = alignment,
            onSuccess = { hasError = false },
            onError = { hasError = true },
        )
        if (hasError) {
            Icon(
                MetrolistIcons.Default.BrokenImage,
                null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f),
            )
        }
    }
}

private fun loadArtworkTheme(url: String): ArtworkThemeData {
    val sampleUrl = sizedArtworkUrl(url, THEME_SAMPLE_WIDTH)
    val bytes =
        try {
            fetchArtworkBytes(sampleUrl)
        } catch (e: Exception) {
            if (sampleUrl == url) throw e
            runCatching { fetchArtworkBytes(url) }.getOrElse { throw e }
        }

    return SkiaImage.makeFromEncoded(bytes).use { rawImage ->
        val sampledImage = rawImage.scaledTo(THEME_SAMPLE_WIDTH)
        try {
            val extractor = ThemeColorExtractor()
            ArtworkThemeData(
                seedColor = extractor.extractSeedColor(sampledImage),
                isBright = extractor.isArtworkBright(sampledImage),
            )
        } finally {
            if (sampledImage !== rawImage) sampledImage.close()
        }
    }
}

private fun fetchArtworkBytes(requestUrl: String): ByteArray {
    val connection = URI(requestUrl).toURL().openConnection()
    connection.connectTimeout = 10_000
    connection.readTimeout = 10_000
    connection.setRequestProperty("User-Agent", "Mozilla/5.0")
    connection.setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
    connection.setRequestProperty("Referer", "https://www.youtube.com/")

    return if (connection is java.net.HttpURLConnection) {
        try {
            connection.instanceFollowRedirects = true
            connection.requestMethod = "GET"
            connection.connect()
            if (connection.responseCode >= 400) throw IOException("HTTP ${connection.responseCode}")
            connection.inputStream.use(InputStream::readArtworkBytes)
        } finally {
            connection.disconnect()
        }
    } else {
        connection.getInputStream().use(InputStream::readArtworkBytes)
    }
}

private fun InputStream.readArtworkBytes(): ByteArray {
    val bytes = readNBytes(MAX_THEME_ARTWORK_BYTES + 1)
    if (bytes.size > MAX_THEME_ARTWORK_BYTES) throw IOException("Remote artwork exceeds the response size limit")
    return bytes
}
