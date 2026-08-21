package com.metrolist.shared.api

internal fun parseDurationSeconds(text: String?): Long? {
    val parts = text?.trim()?.split(':') ?: return null
    if (parts.isEmpty() || parts.size > 3) return null
    return parts.fold(0L) { total, part -> total * 60L + (part.toLongOrNull() ?: return null) }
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
