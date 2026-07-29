/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.desktop.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.metrolist.desktop.state.UiState
import com.metrolist.shared.constants.ThumbnailCornerRadius
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.ui.components.ContainedLoadingIndicator
import com.metrolist.shared.ui.icons.MetrolistIcons
import com.metrolist.shared.ui.theme.ThemeColorExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URI
import java.util.LinkedHashMap
import org.jetbrains.skia.Image as SkiaImage

private val imageMemoryCache =
    object : LinkedHashMap<String, ImageBitmap>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>): Boolean = size > 50
    }

/** Scale a SkiaImage down to fit within [maxWidth], preserving aspect ratio. */
private fun org.jetbrains.skia.Image.scaledTo(maxWidth: Int): org.jetbrains.skia.Image {
    if (width <= maxWidth) return this
    val scale = maxWidth.toFloat() / width
    val dstW = maxWidth
    val dstH = (height * scale).toInt().coerceAtLeast(1)
    val surface =
        org.jetbrains.skia.Surface
            .makeRasterN32Premul(dstW, dstH)
    val paint =
        org.jetbrains.skia
            .Paint()
            .apply { isAntiAlias = true }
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
    return surface.makeImageSnapshot()
}

private data class ArtworkThemeData(
    val seedColor: Color,
    val isBright: Boolean,
)

private val artworkThemeCache =
    object : LinkedHashMap<String, ArtworkThemeData>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ArtworkThemeData>): Boolean = size > 15
    }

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
    // Use a distinct cache key when a decode cap is applied so the thumbnail and full-res
    // entries coexist without evicting each other.
    val cacheKey = if (maxDecodeWidth != null) "$url@$maxDecodeWidth" else url
    var bitmap by remember(cacheKey) { mutableStateOf(imageMemoryCache[cacheKey]) }
    var isLoading by remember(cacheKey) { mutableStateOf(bitmap == null) }

    LaunchedEffect(cacheKey, extractColor) {
        val isDynamicTheme = Settings.shared.dynamicTheme
        if (extractColor && isDynamicTheme) {
            artworkThemeCache[url]?.let { cachedTheme ->
                UiState.seedColor = cachedTheme.seedColor
                Settings.shared.applyAutoNightMode(
                    cachedTheme.isBright,
                    UiState.seedColor.red,
                    UiState.seedColor.green,
                    UiState.seedColor.blue,
                )
                if (bitmap != null) return@LaunchedEffect
            }
        } else if (bitmap != null) {
            return@LaunchedEffect
        }

        val needsBitmap = bitmap == null
        val needsTheme = extractColor && isDynamicTheme && artworkThemeCache[url] == null
        if (!needsBitmap && !needsTheme) return@LaunchedEffect

        isLoading = needsBitmap
        withContext(Dispatchers.IO) {
            try {
                fun fetchBytes(requestUrl: String): ByteArray {
                    val urlObj = URI(requestUrl).toURL()
                    val conn = urlObj.openConnection()
                    if (conn is java.net.HttpURLConnection) {
                        try {
                            conn.instanceFollowRedirects = true
                            conn.requestMethod = "GET"
                            conn.connectTimeout = 10_000
                            conn.readTimeout = 10_000
                            conn.setRequestProperty("User-Agent", "Mozilla/5.0")
                            conn.setRequestProperty("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
                            conn.setRequestProperty("Referer", "https://www.youtube.com/")
                            conn.connect()
                            val code = conn.responseCode
                            if (code >= 400) throw java.io.IOException("HTTP $code")
                            return conn.inputStream.readAllBytes()
                        } finally {
                            try {
                                conn.disconnect()
                            } catch (_: Exception) {
                            }
                        }
                    } else {
                        return conn.inputStream.use { it.readAllBytes() }
                    }
                }

                val bytes =
                    try {
                        fetchBytes(url)
                    } catch (e: Exception) {
                        val idx = url.indexOf("=w")
                        if (idx != -1) {
                            val alt = url.substring(0, idx)
                            try {
                                fetchBytes(alt)
                            } catch (_: Exception) {
                                throw e
                            }
                        } else {
                            throw e
                        }
                    }

                SkiaImage.makeFromEncoded(bytes).use { rawSkiaImage ->
                    val skiaImage =
                        if (maxDecodeWidth != null && rawSkiaImage.width > maxDecodeWidth) {
                            rawSkiaImage.scaledTo(maxDecodeWidth)
                        } else {
                            rawSkiaImage
                        }
                    if (needsBitmap) {
                        val loaded = skiaImage.toComposeImageBitmap()
                        bitmap = loaded
                        imageMemoryCache[cacheKey] = loaded
                    }
                    if (needsTheme && Settings.shared.dynamicTheme) {
                        val sampledColor = ThemeColorExtractor().extractSeedColor(skiaImage)
                        val bright = ThemeColorExtractor().isArtworkBright(skiaImage)
                        artworkThemeCache[url] = ArtworkThemeData(sampledColor, bright)
                        withContext(Dispatchers.Main) {
                            UiState.seedColor = sampledColor
                            Settings.shared.applyAutoNightMode(bright, sampledColor.red, sampledColor.green, sampledColor.blue)
                        }
                    }
                    if (skiaImage !== rawSkiaImage) skiaImage.close()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                isLoading = false
            }
        }
    }

    Box(modifier.clip(shape), contentAlignment = Alignment.Center) {
        val currentBitmap = bitmap
        if (currentBitmap != null) {
            Image(currentBitmap, null, Modifier.fillMaxSize(), contentScale = contentScale, alignment = alignment)
        } else {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                if (isLoading) {
                    // Reduce flicker: don't show indicator for very small thumbnails or if we just started loading
                    if (modifier.size(48.dp) == modifier) {
                        ContainedLoadingIndicator(
                            modifier = Modifier.width(24.dp),
                        )
                    }
                } else {
                    Icon(
                        MetrolistIcons.Default.BrokenImage,
                        null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f),
                    )
                }
            }
        }
    }
}
