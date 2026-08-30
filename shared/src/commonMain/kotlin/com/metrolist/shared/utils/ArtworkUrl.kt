package com.metrolist.shared.utils

private const val DEFAULT_ARTWORK_SIZE_PX = 544
private const val CANONICAL_ARTWORK_SIZE_PX = 1200
private const val MAX_ARTWORK_SIZE_PX = 2400

private val GoogleArtworkSizeSuffix = Regex("=(?:s(\\d+)|w(\\d+)(?:-[^-?#=]+)*-h\\d+)([^?#]*)")

fun canonicalArtworkUrl(url: String): String {
    val requestedSize =
        GoogleArtworkSizeSuffix
            .find(url)
            ?.let { it.groupValues[1].ifEmpty { it.groupValues[2] }.toIntOrNull() }
    val canonicalSize = if ((requestedSize ?: 0) > CANONICAL_ARTWORK_SIZE_PX) MAX_ARTWORK_SIZE_PX else CANONICAL_ARTWORK_SIZE_PX
    return sizedArtworkUrl(url, canonicalSize)
}

fun highResolutionArtworkUrl(url: String): String = sizedArtworkUrl(url, MAX_ARTWORK_SIZE_PX)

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

    val sizePx = (requestedSizePx ?: DEFAULT_ARTWORK_SIZE_PX).coerceIn(1, MAX_ARTWORK_SIZE_PX)
    if (GoogleArtworkSizeSuffix.containsMatchIn(url)) {
        return url.replace(GoogleArtworkSizeSuffix) { match -> "=s$sizePx${match.groupValues[3]}" }
    }

    if (!isGoogleArtworkHost) return url
    val suffixIndex = url.indexOfAny(charArrayOf('?', '#')).takeIf { it >= 0 } ?: url.length
    return url.substring(0, suffixIndex) + "=s$sizePx" + url.substring(suffixIndex)
}
