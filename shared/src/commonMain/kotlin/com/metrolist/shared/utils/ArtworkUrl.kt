package com.metrolist.shared.utils

import coil3.ImageLoader

private const val DEFAULT_ARTWORK_SIZE_PX = 544
private const val CANONICAL_ARTWORK_SIZE_PX = 1200
private const val MAX_ARTWORK_SIZE_PX = 2400

private val GoogleArtworkSizeSuffix = Regex("=(?:s(\\d+)|w(\\d+)(?:-[^-?#=]+)*-h\\d+)([^?#]*)")
private val YouTubeVideoArtworkPath = Regex("/vi(?:_webp)?/[^/?#]+/(?:mqdefault|hqdefault|sddefault|hq720)\\.(?:jpg|webp)")

fun canonicalArtworkUrl(url: String): String {
    val requestedSize =
        GoogleArtworkSizeSuffix
            .find(url)
            ?.let { it.groupValues[1].ifEmpty { it.groupValues[2] }.toIntOrNull() }
    val canonicalSize = if ((requestedSize ?: 0) > CANONICAL_ARTWORK_SIZE_PX) MAX_ARTWORK_SIZE_PX else CANONICAL_ARTWORK_SIZE_PX
    return sizedArtworkUrl(url, canonicalSize)
}

fun highResolutionArtworkUrl(url: String): String = sizedArtworkUrl(url, MAX_ARTWORK_SIZE_PX)

fun String?.withArtworkCacheRevision(revision: Long): String? = this?.substringBefore('#')?.let { "$it#metrolist-refresh=$revision" }

fun ImageLoader.evictArtworkCache(url: String?) {
    if (url.isNullOrBlank()) return
    val cacheKeys = setOf(url, canonicalArtworkUrl(url))
    memoryCache?.let { cache ->
        cache.keys.filter { it.key in cacheKeys }.forEach(cache::remove)
    }
    diskCache?.let { cache -> cacheKeys.forEach(cache::remove) }
}

fun sizedArtworkUrl(
    url: String,
    requestedSizePx: Int?,
): String {
    val host =
        url
            .substringAfter("://", missingDelimiterValue = "")
            .substringBefore('/')
            .substringBefore(':')
            .lowercase()
    val isGoogleArtworkHost = host.endsWith(".googleusercontent.com") || host.endsWith(".ggpht.com")
    val isYouTubeArtworkHost = host == "i.ytimg.com" || host.endsWith(".ytimg.com")
    if (!isGoogleArtworkHost && !isYouTubeArtworkHost) return url

    if (isYouTubeArtworkHost && YouTubeVideoArtworkPath.containsMatchIn(url)) {
        val fragment = url.substringAfter('#', missingDelimiterValue = "")
        return url.substringBefore('#').substringBefore('?') + fragment.takeIf { it.isNotEmpty() }?.let { "#$it" }.orEmpty()
    }

    val sizePx = (requestedSizePx ?: DEFAULT_ARTWORK_SIZE_PX).coerceIn(1, MAX_ARTWORK_SIZE_PX)
    if (GoogleArtworkSizeSuffix.containsMatchIn(url)) {
        return url.replace(GoogleArtworkSizeSuffix) { match -> "=s$sizePx${match.groupValues[3]}" }
    }

    if (!isGoogleArtworkHost) return url
    val suffixIndex = url.indexOfAny(charArrayOf('?', '#')).takeIf { it >= 0 } ?: url.length
    return url.substring(0, suffixIndex) + "=s$sizePx" + url.substring(suffixIndex)
}
