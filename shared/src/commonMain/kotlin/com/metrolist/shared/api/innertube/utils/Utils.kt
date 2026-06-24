package com.metrolist.shared.api.innertube.utils

fun sanitizeCookieString(cookie: String): String =
    cookie.filterNot { it.isISOControl() }.trim()

fun parseCookieString(cookie: String): Map<String, String> =
    sanitizeCookieString(cookie).split(";").map { it.trim() }.filter { it.isNotEmpty() }.associate {
        val parts = it.split("=", limit = 2)
        val rawKey = parts.getOrNull(0)?.trim() ?: ""
        val key = rawKey.removePrefix("Cookie:").removePrefix("cookie:").trim()
        val value = parts.getOrNull(1)?.trim() ?: ""
        key to value
    }

// Expect declaration for platform-specific SHA-1 implementation
expect fun sha1(input: String): String

fun ByteArray.toHex(): String = joinToString(separator = "") { eachByte -> "%02x".format(eachByte) }

fun String.parseTime(): Int? {
    return try {
        val parts = split(Regex("[:.,]")).map { it.toInt() }
        when (parts.size) {
            2 -> parts[0] * 60 + parts[1]
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> null
        }
    } catch (_: Exception) {
        null
    }
}

fun isPrivateId(browseId: String): Boolean = browseId.contains("privately")
