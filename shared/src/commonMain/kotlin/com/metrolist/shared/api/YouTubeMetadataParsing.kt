package com.metrolist.shared.api

internal fun parseDurationSeconds(text: String?): Long? {
    val parts = text?.trim()?.split(':')?.map { it.toLongOrNull() ?: return null } ?: return null
    if (parts.size !in 2..3 || parts.any { it < 0L }) return null
    if (parts.last() >= 60L || parts[parts.lastIndex - 1] >= 60L) return null
    return if (parts.size == 2) {
        parts[0] * 60L + parts[1]
    } else {
        parts[0] * 3_600L + parts[1] * 60L + parts[2]
    }
}

internal fun String.playlistIdFromCanonicalUrl(): String? =
    substringAfter('?', missingDelimiterValue = "")
        .substringBefore('#')
        .split('&')
        .firstNotNullOfOrNull { parameter ->
            val name = parameter.substringBefore('=', missingDelimiterValue = "")
            val value = parameter.substringAfter('=', missingDelimiterValue = "").trim()
            value.takeIf { name == "list" && it.isNotEmpty() }
        }
