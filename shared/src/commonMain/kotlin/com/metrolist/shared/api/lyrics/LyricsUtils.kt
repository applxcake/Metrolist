package com.metrolist.shared.api.lyrics

import androidx.compose.ui.text.style.TextAlign
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.WordTimestamp

/**
 * Utility object for parsing lyrics in various formats.
 * KMP-compatible version of the Android LyricsUtils.
 */
object LyricsUtils {
    val LINE_REGEX = "((\\[\\d\\d:\\d\\d\\.\\d{2,3}] ?)+)(.*)".toRegex()
    val TIME_REGEX = "\\[(\\d\\d):(\\d\\d)\\.(\\d{2,3})]".toRegex()

    // Regex for rich sync format: [MM:SS.mm]<MM:SS.mm> word <MM:SS.mm> word ...
    private val RICH_SYNC_LINE_REGEX = "\\[(\\d{1,2}):(\\d{2})\\.(\\d{2,3})](.*)".toRegex()
    private val RICH_SYNC_WORD_REGEX = "<(\\d{1,2}):(\\d{2})\\.(\\d{2,3})>([^<]+)".toRegex()
    private val TRAILING_TIME_REGEX = "[<\\[](\\d{1,2}):(\\d{2})\\.(\\d{2,3})[>\\]]\\s*$".toRegex()

    // Regex for Paxsenix v1/v2/bg format
    private val PAXSENIX_AGENT_LINE_REGEX = "\\[(\\d{1,2}):(\\d{2})\\.(\\d{2,3})](v\\d+):\\s*(.*)".toRegex()
    private val PAXSENIX_BG_LINE_REGEX = "^\\[bg:\\s*(.*)]$".toRegex()

    // Regex for agent and background markers
    private val AGENT_REGEX = "\\{agent:([^}]+)\\}".toRegex()
    private val BACKGROUND_REGEX = "^\\{bg\\}".toRegex()

    private val LRC_TIMESTAMP_HINT = Regex("""\[\d{1,2}:\d{2}""")

    /**
     * Whether raw lyrics text appears to be time-synced (LRC-style).
     */
    fun lyricsTextLooksSynced(lyrics: String?): Boolean {
        if (lyrics.isNullOrBlank()) return false
        val t = lyrics.trim().removePrefix("\uFEFF").trimStart()
        if (t.startsWith('[')) return true
        return LRC_TIMESTAMP_HINT.containsMatchIn(t.take(4096))
    }

    /**
     * Clean title for lyrics search by removing parenthetical content.
     */
    fun cleanTitleForSearch(title: String): String = title.replace(Regex("\\s*[(\\[].*?[)\\]]"), "").trim()

    /**
     * Filter out credit lines from lyrics.
     */
    fun filterLyricsCreditLines(lyrics: String): String =
        lyrics
            .lines()
            .filter { line ->
                var textContent = line.trim()

                var stripping = true
                while (stripping) {
                    val prevLength = textContent.length
                    textContent =
                        textContent
                            .replaceFirst(Regex("^\\[\\d\\d:\\d\\d\\.\\d{2,3}]"), "")
                            .replaceFirst(Regex("^\\{agent:[^}]+\\}"), "")
                            .replaceFirst(Regex("^\\{bg\\}"), "")
                            .replaceFirst(Regex("^\\[bg:.*]"), "")
                            .replaceFirst(Regex("^v\\d+:"), "")
                            .trim()
                    stripping = textContent.length < prevLength
                }

                val lowerText = textContent.lowercase()

                val isCredit =
                    lowerText.startsWith("synced by") ||
                        lowerText.startsWith("lyrics by") ||
                        lowerText.startsWith("music by") ||
                        lowerText.startsWith("arranged by") ||
                        (lowerText.startsWith("[") && lowerText.endsWith("]") && lowerText.length < 40 && lowerText.contains("synced by"))

                !isCredit
            }.joinToString("\n")

    /**
     * Parse lyrics string into a list of LyricsEntry.
     */
    fun parseLyrics(lyrics: String): List<LyricsEntry> {
        if (lyrics.isBlank()) return emptyList()

        // Fast unescape
        val unescapedLyrics =
            if (lyrics.contains('\\') || lyrics.startsWith("\"")) {
                val s = lyrics.trim().removePrefix("\"").removeSuffix("\"")
                val sb = StringBuilder(s.length)
                var j = 0
                while (j < s.length) {
                    val c = s[j]
                    if (c == '\\' && j + 1 < s.length) {
                        when (val next = s[j + 1]) {
                            '\\' -> sb.append('\\')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            else -> sb.append(c).append(next)
                        }
                        j += 2
                    } else {
                        sb.append(c)
                        j++
                    }
                }
                sb.toString()
            } else {
                lyrics
            }

        val decodedLyrics = decodeHtmlEntities(unescapedLyrics)

        val lines =
            decodedLyrics
                .lines()
                .filter {
                    it.isNotBlank() || it.trim().startsWith("[") || it.trim().startsWith("<")
                }.filter { !it.trim().startsWith("[offset:") }

        // Check if this is rich sync format (contains <MM:SS.mm> patterns)
        val isRichSync =
            lines.any { line ->
                val trimmed = line.trim()
                RICH_SYNC_LINE_REGEX.matches(trimmed) && RICH_SYNC_WORD_REGEX.containsMatchIn(trimmed)
            }

        return if (isRichSync) {
            parseRichSyncLyrics(lines)
        } else {
            parseStandardLyrics(lines)
        }
    }

    private val HEX_ENTITY_REGEX = "&#x([0-9a-fA-F]+);".toRegex()
    private val DEC_ENTITY_REGEX = "&#(\\d+);".toRegex()

    private fun decodeHtmlEntities(text: String): String {
        if (!text.contains('&')) return text
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '&') {
                val end = text.indexOf(';', i + 1)
                if (end != -1 && end - i < 12) {
                    val entity = text.substring(i, end + 1)
                    val decoded =
                        when {
                            entity == "&apos;" -> {
                                "'"
                            }

                            entity == "&quot;" -> {
                                "\""
                            }

                            entity == "&lt;" -> {
                                "<"
                            }

                            entity == "&gt;" -> {
                                ">"
                            }

                            entity == "&nbsp;" -> {
                                " "
                            }

                            entity == "&amp;" -> {
                                "&"
                            }

                            entity.startsWith("&#x") -> {
                                entity.substring(3, entity.length - 1).toIntOrNull(16)?.let { codePoint ->
                                    if (isValidCodePoint(codePoint)) String(codePointToChars(codePoint)) else "\uFFFD"
                                }
                            }

                            entity.startsWith("&#") -> {
                                entity.substring(2, entity.length - 1).toIntOrNull()?.let { codePoint ->
                                    if (isValidCodePoint(codePoint)) String(codePointToChars(codePoint)) else "\uFFFD"
                                }
                            }

                            else -> {
                                null
                            }
                        }
                    if (decoded != null) {
                        sb.append(decoded)
                        i = end + 1
                        continue
                    }
                }
            }
            sb.append(c)
            i++
        }
        return sb.toString()
    }

    private fun isValidCodePoint(codePoint: Int): Boolean = codePoint in 0..0x10FFFF

    private fun codePointToChars(codePoint: Int): CharArray =
        if (codePoint < 0x10000) {
            charArrayOf(codePoint.toChar())
        } else {
            val cp = codePoint - 0x10000
            charArrayOf(
                ((cp ushr 10) or 0xD800).toChar(),
                ((cp and 0x3FF) or 0xDC00).toChar(),
            )
        }

    /**
     * Parse rich sync lyrics format including Paxsenix extensions.
     */
    private fun parseRichSyncLyrics(lines: List<String>): List<LyricsEntry> {
        val result = mutableListOf<LyricsEntry>()
        var lastNonBgAgent: String? = null

        lines.forEachIndexed { index, line ->
            val trimmedLine = line.trim()

            // Try Paxsenix bg format first: [bg: <02:18.078>Yeah<02:19.341>]
            val bgMatch = PAXSENIX_BG_LINE_REGEX.find(trimmedLine)
            if (bgMatch != null) {
                val content = bgMatch.groupValues[1]
                val wordTimings = parseRichSyncWords(content, index, lines)

                val endTimeMatch = TRAILING_TIME_REGEX.find(content)
                val lineEndTimeMs =
                    endTimeMatch?.let { match ->
                        val min = match.groupValues[1].toLong()
                        val sec = match.groupValues[2].toLong()
                        val milString = match.groupValues[3]
                        var mil = milString.toLong()
                        if (milString.length == 2) mil *= 10
                        min * 60000 + sec * 1000 + mil
                    }
                val contentToClean =
                    if (endTimeMatch != null) {
                        content.replaceFirst(
                            TRAILING_TIME_REGEX,
                            "",
                        )
                    } else {
                        content
                    }
                val plainText = contentToClean.replace(Regex("<\\d{1,2}:\\d{2}\\.\\d{2,3}>\\s*"), "").trim()

                val lineTimeMs = wordTimings?.firstOrNull()?.startTime?.let { (it * 1000).toLong() } ?: 0L
                result.add(
                    LyricsEntry(
                        lineTimeMs,
                        plainText,
                        wordTimings,
                        agent = lastNonBgAgent ?: "bg",
                        isBackground = true,
                        endTime = lineEndTimeMs,
                    ),
                )
                return@forEachIndexed
            }

            // Try Paxsenix agent format: [00:00.000]v1: <00:00.000>I <00:00.154>promise...
            val agentMatch = PAXSENIX_AGENT_LINE_REGEX.find(trimmedLine)
            if (agentMatch != null) {
                val minutes = agentMatch.groupValues[1].toLongOrNull() ?: 0L
                val seconds = agentMatch.groupValues[2].toLongOrNull() ?: 0L
                val centiseconds = agentMatch.groupValues[3].toLongOrNull() ?: 0L
                val agent = agentMatch.groupValues[4]
                val content = agentMatch.groupValues[5]

                val millisPart = if (agentMatch.groupValues[3].length == 3) centiseconds else centiseconds * 10
                val lineTimeMs = minutes * 60000 + seconds * 1000 + millisPart

                val wordTimings = parseRichSyncWords(content, index, lines)

                val endTimeMatch = TRAILING_TIME_REGEX.find(content)
                val lineEndTimeMs =
                    endTimeMatch?.let { match ->
                        val min = match.groupValues[1].toLong()
                        val sec = match.groupValues[2].toLong()
                        val milString = match.groupValues[3]
                        var mil = milString.toLong()
                        if (milString.length == 2) mil *= 10
                        min * 60000 + sec * 1000 + mil
                    }
                val contentToClean =
                    if (endTimeMatch != null) {
                        content.replaceFirst(
                            TRAILING_TIME_REGEX,
                            "",
                        )
                    } else {
                        content
                    }
                val plainText = contentToClean.replace(Regex("<\\d{1,2}:\\d{2}\\.\\d{2,3}>\\s*"), "").trim()

                if (agent.isNotBlank()) lastNonBgAgent = agent
                result.add(
                    LyricsEntry(
                        lineTimeMs,
                        plainText,
                        wordTimings,
                        agent = agent,
                        isBackground = false,
                        endTime = lineEndTimeMs,
                    ),
                )
                return@forEachIndexed
            }

            // Try existing format: [MM:SS.mm]{agent:v1}... or [MM:SS.mm]{bg}...
            val matchResult = RICH_SYNC_LINE_REGEX.matchEntire(trimmedLine)
            if (matchResult != null) {
                val minutes = matchResult.groupValues[1].toLongOrNull() ?: 0L
                val seconds = matchResult.groupValues[2].toLongOrNull() ?: 0L
                val centiseconds = matchResult.groupValues[3].toLongOrNull() ?: 0L
                val millisPart = if (matchResult.groupValues[3].length == 3) centiseconds else centiseconds * 10
                val lineTimeMs = minutes * 60000 + seconds * 1000 + millisPart

                var content = matchResult.groupValues[4].trimStart()
                val oldAgentMatch = AGENT_REGEX.find(content)
                val agent = oldAgentMatch?.groupValues?.get(1)
                if (oldAgentMatch != null) content = content.replaceFirst(AGENT_REGEX, "")

                val isBackground = BACKGROUND_REGEX.containsMatchIn(content)
                if (isBackground) content = content.replaceFirst(BACKGROUND_REGEX, "")

                val wordTimings = parseRichSyncWords(content, index, lines)

                val endTimeMatch = TRAILING_TIME_REGEX.find(content)
                val lineEndTimeMs =
                    endTimeMatch?.let { match ->
                        val min = match.groupValues[1].toLong()
                        val sec = match.groupValues[2].toLong()
                        val milString = match.groupValues[3]
                        var mil = milString.toLong()
                        if (milString.length == 2) mil *= 10
                        min * 60000 + sec * 1000 + mil
                    }
                val contentToClean =
                    if (endTimeMatch != null) {
                        content.replaceFirst(
                            TRAILING_TIME_REGEX,
                            "",
                        )
                    } else {
                        content
                    }
                val plainText = contentToClean.replace(Regex("<\\d{1,2}:\\d{2}\\.\\d{2,3}>\\s*"), "").trim()

                if (!isBackground && !agent.isNullOrBlank()) lastNonBgAgent = agent
                result.add(
                    LyricsEntry(
                        lineTimeMs,
                        plainText,
                        wordTimings,
                        agent = if (isBackground) lastNonBgAgent ?: "bg" else agent,
                        isBackground = isBackground,
                        endTime = lineEndTimeMs,
                    ),
                )
            }
        }

        return result.sorted()
    }

    private fun parseRichSyncWords(
        content: String,
        currentIndex: Int,
        allLines: List<String>,
    ): List<WordTimestamp>? {
        val wordMatches = RICH_SYNC_WORD_REGEX.findAll(content).toList()

        if (wordMatches.isEmpty()) return null

        val lastMatchEnd = wordMatches.last().range.last
        val trailingContent = content.substring(lastMatchEnd + 1).trim()
        val angleTrailingMatch = "<(\\d{1,2}):(\\d{2})\\.(\\d{2,3})>".toRegex().find(trailingContent)
        val squareTrailingMatch = "\\[(\\d{1,2}):(\\d{2})\\.(\\d{2,3})]".toRegex().find(trailingContent)
        val trailingTimeMatch = angleTrailingMatch ?: squareTrailingMatch

        val trailingEndTime: Double? =
            if (trailingTimeMatch != null &&
                trailingContent.substring(trailingTimeMatch.range.last + 1).removeSuffix("]").isBlank()
            ) {
                val tMin = trailingTimeMatch.groupValues[1].toLongOrNull() ?: 0L
                val tSec = trailingTimeMatch.groupValues[2].toLongOrNull() ?: 0L
                val tFrac = trailingTimeMatch.groupValues[3].toLongOrNull() ?: 0L
                val tFracPart = if (trailingTimeMatch.groupValues[3].length == 3) tFrac / 1000.0 else tFrac / 100.0
                tMin * 60.0 + tSec + tFracPart
            } else {
                null
            }

        val wordTimings = mutableListOf<WordTimestamp>()

        wordMatches.forEachIndexed { index, match ->
            val minutes = match.groupValues[1].toLongOrNull() ?: 0L
            val seconds = match.groupValues[2].toLongOrNull() ?: 0L
            val fraction = match.groupValues[3].toLongOrNull() ?: 0L
            val fractionPart = if (match.groupValues[3].length == 3) fraction / 1000.0 else fraction / 100.0
            val startTimeSeconds = minutes * 60.0 + seconds + fractionPart

            val rawText = match.groupValues[4]
            val hasTrailingSpace = rawText.endsWith(" ")
            val words = rawText.trim().split(Regex("\\s+")).filter { it.isNotBlank() }

            val nextTimestamp: Double
            val nextLineTime: Double?

            if (index < wordMatches.size - 1) {
                val nextMatch = wordMatches[index + 1]
                val nextMin = nextMatch.groupValues[1].toLongOrNull() ?: 0L
                val nextSec = nextMatch.groupValues[2].toLongOrNull() ?: 0L
                val nextFrac = nextMatch.groupValues[3].toLongOrNull() ?: 0L
                val nextFracPart = if (nextMatch.groupValues[3].length == 3) nextFrac / 1000.0 else nextFrac / 100.0
                nextTimestamp = nextMin * 60.0 + nextSec + nextFracPart
                nextLineTime = null
            } else {
                nextLineTime = getNextLineStartTime(currentIndex, allLines)
                nextTimestamp = trailingEndTime ?: nextLineTime ?: (startTimeSeconds + 0.5)
            }

            words.forEachIndexed { wordIndex, word ->
                val isLastWordInGroup = wordIndex == words.lastIndex
                val isLastWordOverall = index == wordMatches.lastIndex && isLastWordInGroup

                val wordStartTime = startTimeSeconds + (nextTimestamp - startTimeSeconds) * wordIndex / words.size
                val wordEndTime =
                    if (!isLastWordInGroup) {
                        startTimeSeconds + (nextTimestamp - startTimeSeconds) * (wordIndex + 1) / words.size
                    } else if (!isLastWordOverall) {
                        nextTimestamp
                    } else {
                        trailingEndTime ?: nextLineTime ?: (startTimeSeconds + 0.5)
                    }

                val wordHasTrailingSpace =
                    if (!isLastWordInGroup) {
                        true
                    } else if (!isLastWordOverall) {
                        hasTrailingSpace
                    } else {
                        val textAfterMatch =
                            if (trailingTimeMatch != null) {
                                trailingContent.substring(
                                    0,
                                    trailingTimeMatch.range.first,
                                )
                            } else {
                                trailingContent
                            }
                        textAfterMatch.isNotBlank()
                    }

                if (word.isNotBlank()) {
                    wordTimings.add(WordTimestamp(word, wordStartTime, wordEndTime, wordHasTrailingSpace))
                }
            }
        }
        return if (wordTimings.isNotEmpty()) wordTimings else null
    }

    private fun getNextLineStartTime(
        currentIndex: Int,
        allLines: List<String>,
    ): Double? {
        if (currentIndex + 1 >= allLines.size) return null
        val nextLine = allLines[currentIndex + 1].trim()

        RICH_SYNC_LINE_REGEX.matchEntire(nextLine)?.let { match ->
            val min = match.groupValues[1].toLongOrNull() ?: return@let
            val sec = match.groupValues[2].toLongOrNull() ?: return@let
            val frac = match.groupValues[3].toLongOrNull() ?: 0L
            val fracPart = if (match.groupValues[3].length == 3) frac / 1000.0 else frac / 100.0
            return min * 60.0 + sec + fracPart
        }

        PAXSENIX_BG_LINE_REGEX.matchEntire(nextLine)?.let { match ->
            val content = match.groupValues[1]
            val wordMatch = RICH_SYNC_WORD_REGEX.find(content) ?: return@let
            val min = wordMatch.groupValues[1].toLongOrNull() ?: return@let
            val sec = wordMatch.groupValues[2].toLongOrNull() ?: return@let
            val frac = wordMatch.groupValues[3].toLongOrNull() ?: 0L
            val fracPart = if (wordMatch.groupValues[3].length == 3) frac / 1000.0 else frac / 100.0
            return min * 60.0 + sec + fracPart
        }

        return null
    }

    private fun parseStandardLyrics(lines: List<String>): List<LyricsEntry> {
        val result = mutableListOf<LyricsEntry>()
        var i = 0
        while (i < lines.size) {
            val line = lines[i]
            if (!line.trim().startsWith("<") || !line.trim().endsWith(">")) {
                val entries = parseLine(line, null)
                if (entries != null) {
                    val wordTimestamps =
                        if (i + 1 < lines.size) {
                            val nextLine = lines[i + 1]
                            if (nextLine.trim().startsWith("<") && nextLine.trim().endsWith(">")) {
                                parseWordTimestamps(nextLine.trim().removeSurrounding("<", ">"))
                            } else {
                                null
                            }
                        } else {
                            null
                        }

                    if (wordTimestamps != null) {
                        result.addAll(
                            entries.map { entry ->
                                LyricsEntry(
                                    entry.time,
                                    entry.text,
                                    wordTimestamps,
                                    agent = entry.agent,
                                    isBackground = entry.isBackground,
                                )
                            },
                        )
                    } else {
                        result.addAll(entries)
                    }
                }
            }
            i++
        }
        return result.sorted()
    }

    private fun parseWordTimestamps(data: String): List<WordTimestamp>? {
        if (data.isBlank()) return null
        return try {
            data.split("|").mapNotNull { wordData ->
                val parts = wordData.split(":")
                if (parts.size >= 3) {
                    val text = parts.dropLast(2).joinToString(":")
                    val startTime = parts[parts.size - 2].toDoubleOrNull() ?: 0.0
                    val endTime = parts[parts.size - 1].toDoubleOrNull() ?: 0.0
                    val isLast = wordData == data.split("|").last()
                    WordTimestamp(text, startTime, endTime, !isLast)
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun parseLine(
        line: String,
        words: List<WordTimestamp>? = null,
    ): List<LyricsEntry>? {
        val matchResult = LINE_REGEX.matchEntire(line.trim()) ?: return null
        val times = matchResult.groupValues[1]
        var text = matchResult.groupValues[3]
        val timeMatchResults = TIME_REGEX.findAll(times)

        val agentMatch = AGENT_REGEX.find(text)
        val agent = agentMatch?.groupValues?.get(1)
        if (agentMatch != null) text = text.replaceFirst(AGENT_REGEX, "")

        val isBackground = BACKGROUND_REGEX.containsMatchIn(text)
        if (isBackground) text = text.replaceFirst(BACKGROUND_REGEX, "")

        val endTimeMatch = TRAILING_TIME_REGEX.find(text)
        val parsedEndTime: Long? =
            endTimeMatch?.let { match ->
                val min = match.groupValues[1].toLong()
                val sec = match.groupValues[2].toLong()
                val milString = match.groupValues[3]
                var mil = milString.toLong()
                if (milString.length == 2) mil *= 10
                min * 60000 + sec * 1000 + mil
            }
        if (endTimeMatch != null) text = text.replaceFirst(TRAILING_TIME_REGEX, "")

        return timeMatchResults
            .map { timeMatchResult ->
                val min = timeMatchResult.groupValues[1].toLong()
                val sec = timeMatchResult.groupValues[2].toLong()
                val milString = timeMatchResult.groupValues[3]
                var mil = milString.toLong()
                if (milString.length == 2) mil *= 10
                val time = min * 60000 + sec * 1000 + mil
                LyricsEntry(time, text, words, agent = agent, isBackground = isBackground, endTime = parsedEndTime)
            }.toList()
    }

    fun findCurrentLineIndex(
        lines: List<LyricsEntry>,
        position: Long,
    ): Int {
        val threshold = 100L
        for (index in lines.indices) {
            if (lines[index].time >= position + threshold) return index - 1
        }
        return lines.lastIndex
    }

    fun getLineEndTime(
        line: LyricsEntry,
        nextLine: LyricsEntry?,
    ): Long {
        val words = line.words
        return if (!words.isNullOrEmpty()) {
            (words.last().endTime * 1000).toLong()
        } else if (line.endTime != null) {
            line.endTime
        } else if (nextLine != null) {
            nextLine.time
        } else {
            Long.MAX_VALUE
        }
    }

    fun findActiveLineIndices(
        lines: List<LyricsEntry>,
        position: Long,
    ): Set<Int> {
        val active = mutableSetOf<Int>()
        val hasExplicitDurations = lines.any { !it.words.isNullOrEmpty() || it.endTime != null }

        for (index in lines.indices) {
            val line = lines[index]
            if (line.time > position) break

            val lineEndMs = getLineEndTime(line, lines.getOrNull(index + 1))

            if (position <= lineEndMs) active.add(index)
        }

        if (!hasExplicitDurations && active.size > 1) {
            val mainActive = active.filter { lines[it].isBackground == false }
            if (mainActive.size > 1) {
                val maxTime = mainActive.maxOf { lines[it].time }
                active.removeAll { it in mainActive && lines[it].time < maxTime }
            }
        }

        val result = active.toMutableSet()
        for (i in 0 until lines.size - 1) {
            val current = lines[i]
            val next = lines[i + 1]
            if (next.isBackground) {
                val currentEnd = getLineEndTime(current, next)
                val inGap = position >= currentEnd && position < next.time
                if (result.contains(i) || inGap) {
                    result.add(i + 1)
                }
            }
        }

        return result
    }

    fun findPredictiveLineIndex(
        lines: List<LyricsEntry>,
        currentPosition: Long,
        lastActiveIndex: Int,
    ): Int {
        if (lines.isEmpty()) return -1

        var scrollLookAheadMs = 350L
        val activeAtNow = findActiveLineIndices(lines, currentPosition)
        val currentAudioIndex = activeAtNow.maxOrNull() ?: lastActiveIndex

        if (currentAudioIndex != -1 && currentAudioIndex + 1 < lines.size) {
            val currentLine = lines[currentAudioIndex]
            val nextLine = lines[currentAudioIndex + 1]
            val rawEndTime = getLineEndTime(currentLine, nextLine)
            val gap = nextLine.time - rawEndTime
            scrollLookAheadMs = gap.coerceIn(350L, 500L)
        }

        val predictiveTime = currentPosition + scrollLookAheadMs

        val activeAtPredictive = findActiveLineIndices(lines, predictiveTime)
        var primaryIndex = activeAtPredictive.maxOrNull() ?: -1

        if (primaryIndex != -1) {
            val lineToCheck = lines[primaryIndex]
            val endTime = getLineEndTime(lineToCheck, lines.getOrNull(primaryIndex + 1))
            if (predictiveTime > endTime + 10) {
                primaryIndex = -1
            }
        }

        if (primaryIndex != -1) {
            val activeIndices = activeAtPredictive.sorted()
            if (activeIndices.isNotEmpty()) {
                val groupEnd = activeIndices.size - 1
                var groupStart = groupEnd
                while (groupStart > 0 && activeIndices[groupStart] - activeIndices[groupStart - 1] == 1) {
                    groupStart--
                }

                val candidateIndex = maxOf(activeIndices[groupStart], activeIndices[groupEnd] - 2)

                val lastPrimaryStillActive = lastActiveIndex in activeIndices
                primaryIndex =
                    if (candidateIndex < lastActiveIndex && lastPrimaryStillActive) {
                        lastActiveIndex
                    } else {
                        candidateIndex
                    }
            }
        } else {
            val firstLineStartTime = lines[0].time
            if (predictiveTime < firstLineStartTime) {
                primaryIndex = 0
            } else {
                primaryIndex = lastActiveIndex.coerceIn(0, lines.lastIndex)
            }
        }

        if (primaryIndex > lastActiveIndex && lastActiveIndex >= 0) {
            val currentPrimaryLine = lines[lastActiveIndex]
            val candidateLine = lines[primaryIndex]
            val currentEndTime = getLineEndTime(currentPrimaryLine, lines.getOrNull(lastActiveIndex + 1))
            val candidateEndTime = getLineEndTime(candidateLine, lines.getOrNull(primaryIndex + 1))

            if (candidateEndTime == currentEndTime && activeAtPredictive.size <= 3) {
                primaryIndex = lastActiveIndex
            }
        }

        return primaryIndex
    }

    fun assignLineAlignments(
        lyrics: List<LyricsEntry>,
        respectAgentPositioning: Boolean = true,
        lyricsTextPosition: String = "CENTER",
    ): Map<Int, TextAlign> {
        val base =
            when (lyricsTextPosition.uppercase()) {
                "LEFT" -> TextAlign.Start
                "RIGHT" -> TextAlign.End
                else -> TextAlign.Center
            }
        val assignments = mutableMapOf<Int, TextAlign>()
        var currentSideIsLeft = true
        var lastPersonSingerId: String? = null
        var rightCount = 0
        var totalCount = 0

        lyrics.forEachIndexed { index, line ->
            val singerId = line.agent
            var textAlign = base

            if (singerId != null) {
                val type =
                    when {
                        singerId.startsWith("g") || singerId == "v1000" -> "group"
                        singerId.startsWith("o") || singerId == "v2000" -> "other"
                        else -> "person"
                    }

                if (type == "group" || line.isBackground) {
                    textAlign = TextAlign.Center
                } else if (!respectAgentPositioning) {
                    textAlign = base
                } else {
                    if (lastPersonSingerId == null) {
                        currentSideIsLeft = type != "other"
                    } else if (singerId != lastPersonSingerId) {
                        currentSideIsLeft = !currentSideIsLeft
                    }
                    textAlign = if (currentSideIsLeft) TextAlign.Start else TextAlign.End
                    lastPersonSingerId = singerId
                }
            } else if (line.isBackground) {
                textAlign = TextAlign.Center
            }

            if (textAlign != TextAlign.Center) {
                totalCount++
                if (textAlign == TextAlign.End) rightCount++
            }
            assignments[index] = textAlign
        }

        // Flip logic: if >= 85% are on the right, flip start/end (agent-relative layout only)
        if (respectAgentPositioning && totalCount > 0 && (rightCount.toFloat() / totalCount) >= 0.85f) {
            assignments.keys.forEach { idx ->
                assignments[idx] =
                    when (assignments[idx]) {
                        TextAlign.Start -> TextAlign.End
                        TextAlign.End -> TextAlign.Start
                        else -> assignments[idx] ?: TextAlign.Start
                    }
            }
        }

        return assignments
    }
}
