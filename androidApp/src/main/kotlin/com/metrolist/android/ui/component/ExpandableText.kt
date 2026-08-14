/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.android.ui.component

import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.metrolist.android.LocalIsTv
import com.metrolist.android.R
import com.metrolist.android.ui.tv.tvFocusHighlight

data class LinkSegment(
    val text: String,
    val url: String? = null,
)

@Composable
fun ExpandableText(
    text: String = "",
    runs: List<LinkSegment>? = null,
    modifier: Modifier = Modifier,
    collapsedMaxLines: Int = 3,
) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    var hasOverflow by rememberSaveable { mutableStateOf(false) }
    var textLayoutResult by remember { mutableStateOf<TextLayoutResult?>(null) }
    val uriHandler = LocalUriHandler.current
    val isTv = LocalIsTv.current
    val linkColor = MaterialTheme.colorScheme.primary
    val bodyColor = MaterialTheme.colorScheme.onSurfaceVariant

    val annotatedText: AnnotatedString =
        remember(text, runs, linkColor) {
            if (runs.isNullOrEmpty()) {
                AnnotatedString(text)
            } else {
                buildAnnotatedString {
                    runs.forEach { segment ->
                        if (segment.url != null) {
                            pushStringAnnotation(tag = "URL", annotation = segment.url)
                            withStyle(SpanStyle(color = linkColor)) {
                                append(segment.text)
                            }
                            pop()
                        } else {
                            append(segment.text)
                        }
                    }
                }
            }
        }

    Column(
        modifier = modifier.animateContentSize(),
    ) {
        Text(
            text = annotatedText,
            modifier =
                if (isTv) {
                    Modifier
                } else {
                    Modifier.pointerInput(annotatedText, hasOverflow) {
                        detectTapGestures { position ->
                            val offset = textLayoutResult?.getOffsetForPosition(position) ?: return@detectTapGestures
                            annotatedText
                                .getStringAnnotations(tag = "URL", start = offset, end = offset)
                                .firstOrNull()
                                ?.let { annotation ->
                                    runCatching { uriHandler.openUri(annotation.item) }
                                    return@detectTapGestures
                                }
                            if (hasOverflow) {
                                isExpanded = !isExpanded
                            }
                        }
                    }
                },
            style = MaterialTheme.typography.bodyMedium.copy(color = bodyColor),
            maxLines = if (isExpanded) Int.MAX_VALUE else collapsedMaxLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { layoutResult ->
                textLayoutResult = layoutResult
                hasOverflow = layoutResult.hasVisualOverflow || layoutResult.lineCount > collapsedMaxLines
            },
        )

        if (hasOverflow) {
            Text(
                text = stringResource(if (isExpanded) R.string.show_less else R.string.show_more),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                modifier =
                    Modifier
                        .padding(top = 4.dp)
                        .clickable { isExpanded = !isExpanded },
            )
        }

        if (isTv) {
            runs.orEmpty().filter { it.url != null }.distinctBy { it.url }.forEach { segment ->
                TextButton(
                    onClick = { runCatching { uriHandler.openUri(segment.url!!) } },
                    modifier = Modifier.tvFocusHighlight(RoundedCornerShape(100.dp)),
                ) {
                    Text(segment.text)
                }
            }
        }
    }
}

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
        val host = Uri.parse(url).host?.lowercase() ?: return url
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
