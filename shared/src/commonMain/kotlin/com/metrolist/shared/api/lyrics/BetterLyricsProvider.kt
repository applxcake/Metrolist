package com.metrolist.shared.api.lyrics

import com.metrolist.shared.model.AgentType
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class BetterLyricsResponse(val ttml: String)

class BetterLyricsProvider(private val httpClient: HttpClient) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
    ): String? = try {
        val response = httpClient.get("https://lyrics-api.boidu.dev/getLyrics") {
            parameter("s", title)
            parameter("a", artist)
            if (duration != null && duration > 0) parameter("d", duration / 1000)
            if (!album.isNullOrBlank()) parameter("al", album)
            header("Accept", "application/json")
        }
        if (response.status == HttpStatusCode.OK) {
            val ttml = json.decodeFromString<BetterLyricsResponse>(response.body<String>()).ttml
            parseTtmlToMlx(ttml, title, artist).takeIf { it.isNotBlank() }
        } else null
    } catch (_: Exception) { null }
}

private val pBlockRegex   = Regex("""<p\s([^>]*)>(.*?)</p>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
private val innerSpanRegex = Regex("""<span\s([^>]*)[^>]*>.*?</span>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
private val anyTagRegex   = Regex("""<[^>]+>""")
private val audioOffsetRegex = Regex("""<audio[^>]*lyricOffset="([^"]+)"[^>]*/?""", RegexOption.IGNORE_CASE)

private data class TtmlWord(
    val text: String,
    val startSec: Double,
    val endSec: Double,
    val hasTrailingSpace: Boolean = true,
)

private data class TtmlLine(
    val text: String,
    val startTime: Double,
    val endTime: Double? = null,
    val words: List<TtmlWord>,
    val agent: String?,
    val isBackground: Boolean,
)

private fun parseTtmlToMlx(ttml: String, title: String, artist: String): String {
    val globalOffset = audioOffsetRegex.find(ttml)?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
    val lines        = mutableListOf<TtmlLine>()

    pBlockRegex.findAll(ttml).forEach { pMatch ->
        val pAttrs   = pMatch.groupValues[1]
        val pContent = pMatch.groupValues[2]

        val pBegin = getAttr(pAttrs, "begin") ?: return@forEach
        val lineStartSec = parseTime(pBegin) + globalOffset
        val lineEndSec   = getAttr(pAttrs, "end")?.let { parseTime(it) + globalOffset }
        val agent        = getAttr(pAttrs, "agent")?.takeIf { it.isNotEmpty() }
        val isPBackground = getAttr(pAttrs, "role") == "x-bg"

        val mainSpans       = mutableListOf<TtmlWord>()
        val backgroundLines = mutableListOf<TtmlLine>()

        innerSpanRegex.findAll(pContent).forEach { spanMatch ->
            val spanAttrs    = spanMatch.groupValues[1]
            val rawText      = spanMatch.groupValues[0]
            val innerContent = rawText.substringAfter(">").substringBeforeLast("</span>")
            val spanRawContent = stripTags(innerContent)
            val spanText     = spanRawContent.trim()
            if (spanText.isEmpty()) return@forEach

            val role = getAttr(spanAttrs, "role")
            if (role == "x-translation" || role == "x-roman") return@forEach

            val wBegin = getAttr(spanAttrs, "begin") ?: return@forEach
            val wEnd   = getAttr(spanAttrs, "end")   ?: return@forEach
            val wordStart = parseTime(wBegin) + globalOffset
            val wordEnd   = parseTime(wEnd)   + globalOffset

            if (role == "x-bg" && !isPBackground) {
                val bgWords = parseNestedSpans(innerContent, globalOffset)
                if (bgWords.isNotEmpty()) {
                    val bgText = bgWords.joinToString("") { it.text.trimEnd() + if (it.hasTrailingSpace) " " else "" }.trim()
                    backgroundLines.add(TtmlLine(bgText, wordStart, wordEnd, bgWords, null, true))
                }
            } else {
                mainSpans.add(TtmlWord(spanText, wordStart, wordEnd, spanRawContent.endsWith(' ') && !spanText.endsWith('-')))
            }
        }

        val mergedWords = mergeSpansIntoWords(mainSpans)
        val lineText = if (mergedWords.isNotEmpty()) {
            mergedWords.joinToString("") { it.text.trimEnd() + if (it.hasTrailingSpace) " " else "" }.trim()
        } else {
            stripTags(pContent).trim()
        }

        if (lineText.isNotEmpty() || backgroundLines.isNotEmpty()) {
            lines.add(TtmlLine(lineText, lineStartSec, lineEndSec, mergedWords, agent, isPBackground))
            lines.addAll(backgroundLines)
        }
    }

    // Build agent map
    data class AgentEntry(val mlxId: String, val type: AgentType)
    val agentMap    = mutableMapOf<String, AgentEntry>()
    val personCount = intArrayOf(0)
    val groupCount  = intArrayOf(0)
    val otherCount  = intArrayOf(0)
    val headEnd     = ttml.indexOf("<body>")
    if (headEnd != -1) {
        Regex("""<ttm:agent\s+([^>]+)/>""", RegexOption.IGNORE_CASE)
            .findAll(ttml.substring(0, headEnd))
            .forEach { match ->
                val attrs = match.groupValues[1]
                val id    = getAttr(attrs, "xml:id") ?: return@forEach
                val type  = when (getAttr(attrs, "type")?.lowercase()) {
                    "group" -> AgentType.GROUP
                    "other" -> AgentType.OTHER
                    else    -> AgentType.PERSON
                }
                val mlxId = when (type) {
                    AgentType.GROUP  -> "v${1000 + ++groupCount[0]}"
                    AgentType.OTHER  -> "v${2000 + ++otherCount[0]}"
                    AgentType.PERSON -> "v${++personCount[0]}"
                }
                agentMap[id] = AgentEntry(mlxId, type)
            }
    }

    val isMultiAgent = agentMap.size > 1
    val sortedLines  = lines.sortedBy { it.startTime }

    val builder = MlxBuilder().meta("BetterLyrics").song(title = title, artist = artist)
    if (isMultiAgent) agentMap.forEach { (_, e) -> builder.agent(e.mlxId, e.type) }

    val consumed = mutableSetOf<Int>()
    sortedLines.forEachIndexed { idx, line ->
        if (idx in consumed) return@forEachIndexed

        val startMs = (line.startTime * 1000).toLong()
        val endMs   = line.endTime?.let { (it * 1000).toLong() }
        val agentId = if (isMultiAgent) line.agent?.let { agentMap[it]?.mlxId } else null

        val nextBg = sortedLines.getOrNull(idx + 1)?.takeIf { it.isBackground }
        val bgWords = if (nextBg != null && !line.isBackground) {
            consumed.add(idx + 1)
            nextBg.words
        } else null

        if (line.words.isNotEmpty() && endMs != null) {
            val mainWords = line.words.map { MlxWord(it.text, (it.startSec * 1000).toLong(), (it.endSec * 1000).toLong(), it.hasTrailingSpace) }
            val bg = bgWords?.map { MlxWord(it.text, (it.startSec * 1000).toLong(), (it.endSec * 1000).toLong(), it.hasTrailingSpace) }
            builder.line(startMs, endMs, agentId, mainWords, bg)
        } else if (endMs != null) {
            val bgText = bgWords?.joinToString("") { it.text.trimEnd() + if (it.hasTrailingSpace) " " else "" }?.trim()
            builder.line(startMs, endMs, line.text, agentId, bgText)
        } else {
            builder.line(startMs, line.text)
        }
    }

    return builder.build()
}

private fun parseNestedSpans(content: String, globalOffset: Double): List<TtmlWord> {
    val words = mutableListOf<TtmlWord>()
    innerSpanRegex.findAll(content).forEach { spanMatch ->
        val spanAttrs    = spanMatch.groupValues[1]
        val innerContent = spanMatch.groupValues[0].substringAfter(">").substringBeforeLast("</span>")
        val rawText          = stripTags(innerContent)
        val hasTrailingSpace = rawText.endsWith(' ')
        val text             = rawText.trim()
        if (text.isEmpty()) return@forEach
        val role = getAttr(spanAttrs, "role")
        if (role == "x-translation" || role == "x-roman") return@forEach
        val begin = getAttr(spanAttrs, "begin") ?: return@forEach
        val end   = getAttr(spanAttrs, "end")   ?: return@forEach
        words.add(TtmlWord(text, parseTime(begin) + globalOffset, parseTime(end) + globalOffset, hasTrailingSpace))
    }
    return words
}

private fun mergeSpansIntoWords(spans: List<TtmlWord>): List<TtmlWord> {
    if (spans.isEmpty()) return emptyList()
    val merged  = mutableListOf<TtmlWord>()
    var curText  = StringBuilder(spans[0].text)
    var curStart = spans[0].startSec
    var curEnd   = spans[0].endSec

    for (i in 1..spans.lastIndex) {
        val prev        = spans[i - 1]
        val span        = spans[i]
        val shouldMerge = !prev.hasTrailingSpace || prev.text.endsWith('-')
        if (shouldMerge) {
            curText.append(span.text); curEnd = span.endSec
        } else {
            if (curText.isNotEmpty()) merged.add(TtmlWord(curText.toString(), curStart, curEnd))
            curText  = StringBuilder(span.text); curStart = span.startSec; curEnd = span.endSec
        }
    }
    if (curText.isNotEmpty()) merged.add(TtmlWord(curText.toString(), curStart, curEnd, spans.last().hasTrailingSpace))
    return merged
}

private fun getAttr(attrs: String, name: String): String? {
    Regex("""(?:^|\s)$name="([^"]+)"""", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.get(1)?.let { return it }
    Regex("""(?:^|\s)ttm:$name="([^"]+)"""", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.get(1)?.let { return it }
    return null
}

private fun stripTags(s: String) = s.replace(anyTagRegex, "")

private fun parseTime(t: String): Double = try {
    val trimmed = t.trim().lowercase()
    when {
        trimmed.endsWith("ms") -> trimmed.removeSuffix("ms").toDoubleOrNull()?.div(1000.0) ?: 0.0
        trimmed.endsWith("s")  -> trimmed.removeSuffix("s").toDoubleOrNull() ?: 0.0
        trimmed.endsWith("m")  -> trimmed.removeSuffix("m").toDoubleOrNull()?.times(60.0) ?: 0.0
        trimmed.endsWith("h")  -> trimmed.removeSuffix("h").toDoubleOrNull()?.times(3600.0) ?: 0.0
        trimmed.contains(":") -> {
            val parts = trimmed.split(":")
            when (parts.size) {
                2    -> parts[0].toDouble() * 60 + parts[1].toDouble()
                3    -> parts[0].toDouble() * 3600 + parts[1].toDouble() * 60 + parts[2].toDouble()
                else -> trimmed.toDoubleOrNull() ?: 0.0
            }
        }
        else -> trimmed.toDoubleOrNull() ?: 0.0
    }
} catch (_: Exception) { 0.0 }
