package com.metrolist.shared.api.lyrics

import androidx.compose.ui.text.style.TextAlign
import com.metrolist.shared.model.AgentInfo
import com.metrolist.shared.model.AgentType
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.MlxDocument

/**
 * Utility object for parsing and querying MLX-format lyrics.
 * All providers output the MLX format; this object is the single
 * entry point for the UI layer.
 */
object LyricsUtils {
    fun parseLyrics(lyrics: String): List<LyricsEntry> {
        if (lyrics.isBlank()) return emptyList()
        return try {
            MlxParser.parse(lyrics).lines
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun parseMlxDocument(lyrics: String): MlxDocument? {
        if (lyrics.isBlank()) return null
        return try {
            MlxParser.parse(lyrics)
        } catch (_: Exception) {
            null
        }
    }

    // Playback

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
        return when {
            line.endTime != null -> line.endTime
            !words.isNullOrEmpty() -> (words.last().endTime * 1000).toLong()
            nextLine != null -> nextLine.time
            else -> Long.MAX_VALUE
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
            if (active.size > 1) {
                val maxTime = active.maxOf { lines[it].time }
                active.removeAll { lines[it].time < maxTime }
            }
        }

        return active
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
            val rawEnd = getLineEndTime(lines[currentAudioIndex], lines[currentAudioIndex + 1])
            val gap = lines[currentAudioIndex + 1].time - rawEnd
            scrollLookAheadMs = gap.coerceIn(350L, 500L)
        }

        val predictiveTime = currentPosition + scrollLookAheadMs
        val activeAtPred = findActiveLineIndices(lines, predictiveTime)
        var primaryIndex = activeAtPred.maxOrNull() ?: -1

        if (primaryIndex != -1) {
            val endTime = getLineEndTime(lines[primaryIndex], lines.getOrNull(primaryIndex + 1))
            if (predictiveTime > endTime + 10) primaryIndex = -1
        }

        if (primaryIndex != -1) {
            val sorted = activeAtPred.sorted()
            val groupEnd = sorted.size - 1
            var groupStart = groupEnd
            while (groupStart > 0 && sorted[groupStart] - sorted[groupStart - 1] == 1) groupStart--
            val candidate = maxOf(sorted[groupStart], sorted[groupEnd] - 2)
            val lastStillActive = lastActiveIndex in activeAtPred
            primaryIndex = if (candidate < lastActiveIndex && lastStillActive) lastActiveIndex else candidate
        } else {
            primaryIndex =
                if (predictiveTime < lines[0].time) {
                    0
                } else {
                    lastActiveIndex.coerceIn(0, lines.lastIndex)
                }
        }

        if (lastActiveIndex in 0..<primaryIndex) {
            val currentEnd = getLineEndTime(lines[lastActiveIndex], lines.getOrNull(lastActiveIndex + 1))
            val candidateEnd = getLineEndTime(lines[primaryIndex], lines.getOrNull(primaryIndex + 1))
            if (candidateEnd == currentEnd && activeAtPred.size <= 3) primaryIndex = lastActiveIndex
        }

        return primaryIndex
    }

    fun calculateScrollDuration(scrollLookAheadMs: Long): Long =
        minOf(450L, scrollLookAheadMs)

    fun calculateScrollDelayIncrement(scrollDurationMs: Long): Float =
        scrollDurationMs * 0.1f

    // Alignment

    /**
     * Assign a [TextAlign] to each lyric line index.
     *
     * When [agents] is provided (from a parsed [MlxDocument]), agent type is read directly
     * from [AgentInfo.type]. Otherwise the legacy heuristics apply (`v1000` = group, etc.).
     */
    fun assignLineAlignments(
        lyrics: List<LyricsEntry>,
        agents: Map<String, AgentInfo> = emptyMap(),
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
        var lastPersonId: String? = null
        var rightCount = 0
        var totalCount = 0

        lyrics.forEachIndexed { index, line ->
            val singerId = line.agent
            var textAlign: TextAlign

            if (singerId != null) {
                // Prefer explicit AgentInfo type; fall back to legacy heuristics
                val agentInfo = agents[singerId]
                val type =
                    when {
                        agentInfo?.type == AgentType.GROUP -> "group"
                        agentInfo?.type == AgentType.OTHER -> "other"
                        agentInfo != null -> "person"
                        singerId == "v1000" || singerId.startsWith("g") -> "group"
                        singerId == "v2000" || singerId.startsWith("o") -> "other"
                        else -> "person"
                    }

                textAlign =
                    when {
                        type == "group" -> {
                            TextAlign.Center
                        }

                        !respectAgentPositioning -> {
                            base
                        }

                        else -> {
                            if (lastPersonId == null) {
                                currentSideIsLeft = type != "other"
                            } else if (singerId != lastPersonId) {
                                currentSideIsLeft = !currentSideIsLeft
                            }
                            lastPersonId = singerId
                            if (currentSideIsLeft) TextAlign.Start else TextAlign.End
                        }
                    }
            } else {
                textAlign = base
            }

            if (textAlign != TextAlign.Center) {
                totalCount++
                if (textAlign == TextAlign.End) rightCount++
            }
            assignments[index] = textAlign
        }

        // Flip: if >= 85 % of positioned lines are on the right, swap Start and End
        if (respectAgentPositioning && totalCount > 0 &&
            (rightCount.toFloat() / totalCount) >= 0.85f
        ) {
            assignments.keys.forEach { idx ->
                assignments[idx] =
                    when (assignments[idx]) {
                        TextAlign.Start -> TextAlign.End
                        TextAlign.End -> TextAlign.Start
                        else -> assignments[idx]!!
                    }
            }
        }

        return assignments
    }
}
