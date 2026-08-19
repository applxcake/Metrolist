package com.metrolist.shared.ui.utils

import com.metrolist.shared.utils.getUrlHost

data class LinkSegment(
    val text: String,
    val url: String? = null,
)

private val URL_REGEX = Regex("""(?:https?:)?//[^\s<>"')\]]+""")

fun String.toLinkSegments(): List<LinkSegment> {
    if (isBlank()) return emptyList()
    val segments = mutableListOf<LinkSegment>()
    var lastIndex = 0
    URL_REGEX.findAll(this).forEach { match ->
        val matchStart = match.range.first
        val matchEnd = match.range.last + 1
        val url = normalizeUrl(substring(matchStart, matchEnd).trimEnd('.', ',', ';', ')', ']', '!', '?'))
        val label = linkLabel(url)
        val plainBeforeEnd = if (matchStart > 0 && this[matchStart - 1] == '(') matchStart - 1 else matchStart
        val plainAfterStart = if (matchEnd < length && this[matchEnd] == ')') matchEnd + 1 else matchEnd
        val plainText = substring(lastIndex, plainBeforeEnd)
        if (isCreativeCommonsUrl(url)) {
            val occ = findLicensePhraseStart(plainText)
            if (occ >= 0) {
                if (occ > 0) segments.add(LinkSegment(plainText.substring(0, occ)))
                segments.add(LinkSegment(plainText.substring(occ), url))
            } else {
                if (plainBeforeEnd > lastIndex) segments.add(LinkSegment(plainText))
                segments.add(LinkSegment(label, url))
            }
        } else {
            val occ = findLastWord(plainText, label)
            if (occ >= 0) {
                val wordEnd = occ + label.length
                if (occ > 0) segments.add(LinkSegment(plainText.substring(0, occ)))
                segments.add(LinkSegment(plainText.substring(occ, wordEnd), url))
                if (wordEnd < plainText.length) segments.add(LinkSegment(plainText.substring(wordEnd)))
            } else {
                if (plainBeforeEnd > lastIndex) segments.add(LinkSegment(plainText))
                segments.add(LinkSegment(label, url))
            }
        }
        lastIndex = plainAfterStart
    }
    if (lastIndex < length) {
        segments.add(LinkSegment(substring(lastIndex)))
    }
    return segments.filterNot { it.text.isBlank() }
}

private fun findLastWord(
    text: String,
    word: String,
): Int {
    var idx = text.lastIndexOf(word, ignoreCase = true)
    while (idx >= 0) {
        val before = if (idx == 0) ' ' else text[idx - 1]
        val after = if (idx + word.length >= text.length) ' ' else text[idx + word.length]
        if (!before.isLetterOrDigit() && !after.isLetterOrDigit()) return idx
        idx = text.lastIndexOf(word, idx - 1, ignoreCase = true)
    }
    return -1
}

private fun linkLabel(url: String): String =
    runCatching {
        val host = getUrlHost(url)?.lowercase() ?: return url
        when {
            host.contains("wikipedia.org") -> "Wikipedia"
            host.contains("creativecommons.org") -> creativeCommonsLicenseLabel(url) ?: "Creative Commons"
            host.contains("last.fm") -> "Last.fm"
            host.contains("musicbrainz.org") -> "MusicBrainz"
            host.contains("discogs.com") -> "Discogs"
            host.contains("facebook.com") -> "Facebook"
            host.contains("instagram.com") -> "Instagram"
            host.contains("twitter.com") || host.contains("x.com") -> "X"
            host.contains("youtube.com") || host.contains("youtu.be") -> "YouTube"
            host.contains("tiktok.com") -> "TikTok"
            host.contains("spotify.com") -> "Spotify"
            else -> host.removePrefix("www.")
        }
    }.getOrDefault(url)

private fun normalizeUrl(url: String): String = if (url.startsWith("//")) "https:$url" else url

private fun isCreativeCommonsUrl(url: String): Boolean = url.contains("creativecommons.org", ignoreCase = true)

private fun findLicensePhraseStart(text: String): Int {
    val match = Regex("(?i)(creative commons|\\bcc\\b)").find(text) ?: return -1
    return match.range.first
}

private fun creativeCommonsLicenseLabel(url: String): String? {
    val match =
        Regex("""creativecommons\.org/(?:licenses|publicdomain)/([^/\s]+)(?:/([^/\s]+))?""").find(url)
            ?: return null
    val license = match.groupValues[1]
    val version = match.groupValues[2].takeIf { it.isNotBlank() } ?: return null
    return when (license) {
        "zero" -> {
            "CC0 $version"
        }

        else -> {
            val codes = license.split("-")
            if (codes.isEmpty()) return null
            "CC " + codes.joinToString("-") { it.uppercase() } + " $version"
        }
    }
}
