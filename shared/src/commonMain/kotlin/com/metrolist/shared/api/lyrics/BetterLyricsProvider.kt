package com.metrolist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class BetterLyricsResponse(
    val ttml: String,
)

class BetterLyricsProvider(
    private val httpClient: HttpClient,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
    ): String? =
        try {
            val response =
                httpClient.get("https://lyrics-api.boidu.dev/getLyrics") {
                    parameter("s", title)
                    parameter("a", artist)
                    if (duration != null && duration > 0) parameter("d", duration)
                    if (!album.isNullOrBlank()) parameter("al", album)
                    header("Accept", "application/json")
                }
            if (response.status == HttpStatusCode.OK) {
                val ttml = json.decodeFromString<BetterLyricsResponse>(response.body<String>()).ttml
                parseTtmlToLrc(ttml).takeIf { it.isNotBlank() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
}

// ── Improved TTML → LRC conversion (KMP-safe, handles namespace attributes) ──

private val pBlockRegex =
    Regex("""<p\s([^>]*)>(.*?)</p>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
private val spanRegex =
    Regex("""<span\s([^>]*)>(.*?)</span>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
private val innerSpanRegex =
    Regex("""<span\s([^>]*)[^>]*>.*?</span>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
private val attrBeginRegex = Regex("""(?:^|\s)begin="([^"]+)"""")
private val attrEndRegex = Regex("""(?:^|\s)end="([^"]+)"""")
private val attrRoleRegex = Regex("""(?:(?:ttm:)?role|role)="([^"]+)"""")
private val attrAgentRegex = Regex("""(?:(?:ttm:)?agent|agent)="([^"]+)"""")
private val anyTagRegex = Regex("""<[^>]+>""")
private val audioOffsetRegex = Regex("""<audio[^>]*lyricOffset="([^"]+)"[^>]*/?>""", RegexOption.IGNORE_CASE)

// For namespace-prefixed attributes
private val nsBeginRegex = Regex("""(?:^|\s)(?:ttml:)?begin="([^"]+)"""")
private val nsEndRegex = Regex("""(?:^|\s)(?:ttml:)?end="([^"]+)"""")
private val nsRoleRegex = Regex("""(?:^|\s)(?:ttm:)?role="([^"]+)"""")
private val nsAgentRegex = Regex("""(?:^|\s)(?:ttm:)?agent="([^"]+)"""")

private data class ParsedWord(
    val text: String,
    val startSec: Double,
    val endSec: Double,
    val hasTrailingSpace: Boolean = true,
)

private data class ParsedLine(
    val text: String,
    val startTime: Double,
    val endTime: Double? = null,
    val words: List<ParsedWord>,
    val agent: String?,
    val isBackground: Boolean,
)

private fun parseTtmlToLrc(ttml: String): String {
    // Extract global offset (Apple TTML style)
    val globalOffset =
        audioOffsetRegex
            .find(ttml)
            ?.groupValues
            ?.get(1)
            ?.toDoubleOrNull() ?: 0.0

    val lines = mutableListOf<ParsedLine>()

    pBlockRegex.findAll(ttml).forEach { pMatch ->
        val pAttrs = pMatch.groupValues[1]
        val pContent = pMatch.groupValues[2]

        // Get line begin time (try both plain and namespace-prefixed)
        val pBegin = getAttr(pAttrs, "begin") ?: return@forEach
        val lineStartSec = parseTime(pBegin) + globalOffset

        val pEnd = getAttr(pAttrs, "end")
        val lineEndSec = pEnd?.let { parseTime(it) + globalOffset }

        // Get agent/vocalist info
        val agent = getAttr(pAttrs, "agent")?.takeIf { it.isNotEmpty() }

        // Check if entire p is background
        val isPBackground = getAttr(pAttrs, "role") == "x-bg"

        // Parse spans within this p element
        val spanInfos = mutableListOf<ParsedWord>()
        val backgroundLines = mutableListOf<ParsedLine>()

        // Find all spans (including nested ones)
        innerSpanRegex.findAll(pContent).forEach { spanMatch ->
            val spanAttrs = spanMatch.groupValues[1]
            val rawText = spanMatch.groupValues[0]

            // Extract text content (strip outer span tag)
            val innerContent = rawText.substringAfter(">").substringBeforeLast("</span>")
            val spanText = stripTags(innerContent).trim()

            if (spanText.isEmpty()) return@forEach

            // Get role (check both plain and namespace-prefixed)
            val role = getAttr(spanAttrs, "role")

            // Skip translation and romanization
            if (role == "x-translation" || role == "x-roman") return@forEach

            // Get word timings
            val wBegin = getAttr(spanAttrs, "begin")
            val wEnd = getAttr(spanAttrs, "end")

            if (wBegin == null || wEnd == null) return@forEach

            val wordStart = parseTime(wBegin) + globalOffset
            val wordEnd = parseTime(wEnd) + globalOffset

            if (role == "x-bg" && !isPBackground) {
                // Background vocal line - add to background list
                val bgWords = parseNestedSpans(innerContent, globalOffset)
                if (bgWords.isNotEmpty()) {
                    val bgText = bgWords.joinToString(" ") { it.text }
                    backgroundLines.add(ParsedLine(bgText, wordStart, wordEnd, bgWords, null, true))
                }
            } else {
                // Regular word (or bg word if p is already marked as bg)
                val hasTrailingSpace = !spanText.endsWith('-')
                spanInfos.add(ParsedWord(spanText, wordStart, wordEnd, hasTrailingSpace))
            }
        }

        // Merge consecutive spans into words
        val mergedWords = mergeSpansIntoWords(spanInfos)

        // Build line text from merged words
        val lineText =
            if (mergedWords.isNotEmpty()) {
                mergedWords
                    .joinToString("") { word ->
                        word.text + if (word.hasTrailingSpace) " " else ""
                    }.trim()
            } else {
                stripTags(pContent).trim()
            }

        if (lineText.isNotEmpty() || backgroundLines.isNotEmpty()) {
            lines.add(
                ParsedLine(
                    text = lineText,
                    startTime = lineStartSec,
                    endTime = lineEndSec,
                    words = mergedWords,
                    agent = agent,
                    isBackground = isPBackground,
                ),
            )

            // Add background lines
            lines.addAll(backgroundLines)
        }
    }

    // Agent mapping
    val agentMap = mutableMapOf<String, String>()
    val typeCounts = mutableMapOf<String, Int>()
    val headEnd = ttml.indexOf("<body>")
    if (headEnd != -1) {
        val header = ttml.substring(0, headEnd)
        Regex("""<ttm:agent\s+([^>]+)/>""", RegexOption.IGNORE_CASE).findAll(header).forEach { match ->
            val attrs = match.groupValues[1]
            val id = getAttr(attrs, "xml:id") ?: return@forEach
            val type = getAttr(attrs, "type")?.lowercase() ?: "person"
            val prefix =
                when (type) {
                    "person" -> "v"
                    "other" -> "o"
                    "group" -> "g"
                    else -> "v"
                }
            val count = typeCounts.getOrDefault(prefix, 0) + 1
            typeCounts[prefix] = count
            agentMap[id] = "$prefix$count"
        }
    }

    // Sort by start time
    val sortedLines = lines.sortedBy { it.startTime }

    // Check if we need to show agent tags
    val isMultiAgent = agentMap.size > 1 || (agentMap.size == 1 && agentMap.values.first() != "v1")

    // Generate LRC output
    return buildString {
        sortedLines.forEach { line ->
            val timeMs = (line.startTime * 1000).toLong()
            val minutes = timeMs / 60000
            val seconds = (timeMs % 60000) / 1000
            val centiseconds = (timeMs % 1000) / 10
            val timestamp = "[${minutes.pad()}:${seconds.pad()}.${centiseconds.pad()}]"

            val mappedAgent = line.agent?.let { agentMap[it] }
            val agentTag =
                when {
                    line.isBackground || line.agent == "v1000" -> "{bg}"
                    isMultiAgent && mappedAgent != null -> "{agent:$mappedAgent}"
                    else -> ""
                }

            val endTimestamp =
                if (line.words.isEmpty() && line.endTime != null && line.endTime > line.startTime) {
                    val endMs = (line.endTime * 1000).toLong()
                    val eMin = endMs / 60000
                    val eSec = (endMs % 60000) / 1000
                    val eCs = (endMs % 1000) / 10
                    "[${eMin.pad()}:${eSec.pad()}.${eCs.pad()}]"
                } else {
                    ""
                }

            if (line.words.isNotEmpty()) {
                appendLine("$timestamp$agentTag${line.text}$endTimestamp")
                val wordData = line.words.joinToString("|") { "${it.text}:${it.startSec}:${it.endSec}" }
                appendLine("<$wordData>")
            } else {
                appendLine("$timestamp$agentTag${line.text}$endTimestamp")
            }
        }
    }
}

private fun parseNestedSpans(
    content: String,
    globalOffset: Double,
): List<ParsedWord> {
    val words = mutableListOf<ParsedWord>()

    innerSpanRegex.findAll(content).forEach { spanMatch ->
        val spanAttrs = spanMatch.groupValues[1]
        val innerContent = spanMatch.groupValues[0].substringAfter(">").substringBeforeLast("</span>")
        val text = stripTags(innerContent).trim()

        if (text.isEmpty()) return@forEach

        val role = getAttr(spanAttrs, "role")
        if (role == "x-translation" || role == "x-roman") return@forEach

        val begin = getAttr(spanAttrs, "begin") ?: return@forEach
        val end = getAttr(spanAttrs, "end") ?: return@forEach

        words.add(
            ParsedWord(
                text = text,
                startSec = parseTime(begin) + globalOffset,
                endSec = parseTime(end) + globalOffset,
            ),
        )
    }

    return words
}

private fun mergeSpansIntoWords(spans: List<ParsedWord>): List<ParsedWord> {
    if (spans.isEmpty()) return emptyList()

    val merged = mutableListOf<ParsedWord>()
    var currentText = StringBuilder()
    var currentStart = spans[0].startSec
    var currentEnd = spans[0].endSec

    for ((index, span) in spans.withIndex()) {
        if (index == 0) {
            currentText.append(span.text)
            currentStart = span.startSec
            currentEnd = span.endSec
        } else {
            val prev = spans[index - 1]
            // Merge if no trailing space or ends with hyphen
            val shouldMerge = !prev.hasTrailingSpace || prev.text.endsWith('-')

            if (shouldMerge) {
                currentText.append(span.text)
                currentEnd = span.endSec
            } else {
                // Save current word and start new one
                if (currentText.isNotEmpty()) {
                    merged.add(
                        ParsedWord(
                            text = currentText.toString().trim(),
                            startSec = currentStart,
                            endSec = currentEnd,
                            hasTrailingSpace = true,
                        ),
                    )
                }
                currentText = StringBuilder(span.text)
                currentStart = span.startSec
                currentEnd = span.endSec
            }
        }
    }

    // Add final word
    if (currentText.isNotEmpty()) {
        merged.add(
            ParsedWord(
                text = currentText.toString().trim(),
                startSec = currentStart,
                endSec = currentEnd,
                hasTrailingSpace = spans.lastOrNull()?.hasTrailingSpace ?: false,
            ),
        )
    }

    return merged
}

private fun getAttr(
    attrs: String,
    name: String,
): String? {
    // Try plain attribute first
    val plainRegex = Regex("""(?:^|\s)$name="([^"]+)"""", RegexOption.IGNORE_CASE)
    plainRegex
        .find(attrs)
        ?.groupValues
        ?.get(1)
        ?.let { return it }

    // Try namespace-prefixed attribute (ttm:role, etc.)
    val nsRegex = Regex("""(?:^|\s)ttm:$name="([^"]+)"""", RegexOption.IGNORE_CASE)
    nsRegex
        .find(attrs)
        ?.groupValues
        ?.get(1)
        ?.let { return it }

    return null
}

private fun stripTags(s: String) = s.replace(anyTagRegex, "")

private fun Long.pad() = toString().padStart(2, '0')

private fun parseTime(t: String): Double =
    try {
        val trimmed = t.trim().lowercase()
        when {
            trimmed.endsWith("ms") -> {
                trimmed.removeSuffix("ms").toDoubleOrNull()?.div(1000.0) ?: 0.0
            }

            trimmed.endsWith("s") -> {
                trimmed.removeSuffix("s").toDoubleOrNull() ?: 0.0
            }

            trimmed.endsWith("m") -> {
                trimmed.removeSuffix("m").toDoubleOrNull()?.times(60.0) ?: 0.0
            }

            trimmed.endsWith("h") -> {
                trimmed.removeSuffix("h").toDoubleOrNull()?.times(3600.0) ?: 0.0
            }

            trimmed.contains(":") -> {
                val parts = trimmed.split(":")
                when (parts.size) {
                    2 -> parts[0].toDouble() * 60 + parts[1].toDouble()
                    3 -> parts[0].toDouble() * 3600 + parts[1].toDouble() * 60 + parts[2].toDouble()
                    else -> trimmed.toDoubleOrNull() ?: 0.0
                }
            }

            else -> {
                trimmed.toDoubleOrNull() ?: 0.0
            }
        }
    } catch (_: Exception) {
        0.0
    }
