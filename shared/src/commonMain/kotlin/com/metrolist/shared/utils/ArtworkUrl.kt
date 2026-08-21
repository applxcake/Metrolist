package com.metrolist.shared.utils

private const val DefaultArtworkSizePx = 544
private const val MaxArtworkSizePx = 1200

private val GoogleArtworkSizeSuffix = Regex("=(?:s\\d+|w\\d+(?:-[^-?#=]+)*-h\\d+)([^?#]*)")

fun canonicalArtworkUrl(url: String): String = sizedArtworkUrl(url, MaxArtworkSizePx)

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

    val sizePx = (requestedSizePx ?: DefaultArtworkSizePx).coerceIn(1, MaxArtworkSizePx)
    if (GoogleArtworkSizeSuffix.containsMatchIn(url)) {
        return url.replace(GoogleArtworkSizeSuffix) { match -> "=s$sizePx${match.groupValues[1]}" }
    }

    if (!isGoogleArtworkHost) return url
    val suffixIndex = url.indexOfAny(charArrayOf('?', '#')).takeIf { it >= 0 } ?: url.length
    return url.substring(0, suffixIndex) + "=s$sizePx" + url.substring(suffixIndex)
}
