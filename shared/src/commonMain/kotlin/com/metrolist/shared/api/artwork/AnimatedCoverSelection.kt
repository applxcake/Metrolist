package com.metrolist.shared.api.artwork

fun selectAnimatedCoverUrl(
    spotifyUrl: String?,
    appleMusicUrl: String?,
    animatedCoversEnabled: Boolean,
    reduceVisualEffects: Boolean,
    failedUrls: Set<String> = emptySet(),
): String? {
    if (!animatedCoversEnabled || reduceVisualEffects) return null
    return listOfNotNull(spotifyUrl, appleMusicUrl).firstOrNull { it !in failedUrls }
}
