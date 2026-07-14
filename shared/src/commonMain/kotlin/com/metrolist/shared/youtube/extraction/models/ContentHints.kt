package com.metrolist.shared.youtube.extraction.models

import com.metrolist.shared.model.SongItem

data class ContentHints(
    val isExplicit: Boolean? = null,
    val isKidsContent: Boolean? = null,
    val isLive: Boolean? = null,
    val isUploaded: Boolean? = null,
    val isLocal: Boolean? = null,
    val endpointParams: String? = null,
)

private val LIVE_WORD_REGEX = Regex("\\blive\\b", RegexOption.IGNORE_CASE)

fun SongItem.toContentHints(): ContentHints {
    val normalizedType = musicVideoType?.uppercase()

    val kidsHint =
        when {
            normalizedType?.contains("KIDS") == true -> true
            normalizedType?.contains("YTKIDS") == true -> true
            else -> null
        }

    val liveHint =
        when {
            normalizedType?.contains("LIVE") == true -> true
            LIVE_WORD_REGEX.containsMatchIn(title) -> true
            else -> null
        }

    return ContentHints(
        isExplicit = isExplicit,
        isKidsContent = kidsHint,
        isLive = liveHint,
        isUploaded = isUploaded,
        isLocal = isLocal,
        endpointParams = endpointParams,
    )
}
