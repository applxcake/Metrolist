/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.api.lyrics

import androidx.compose.ui.text.style.TextAlign
import com.metrolist.shared.api.musicvideo.MusicVideoMatcher
import com.metrolist.shared.model.AgentInfo
import com.metrolist.shared.model.AgentType
import com.metrolist.shared.model.LyricsEntry
import com.metrolist.shared.model.LyricsTimingKind
import com.metrolist.shared.model.MlxDocument

/**
 * Utility object for parsing and querying MLX and legacy lyrics.
 * Providers output MLX; saved lyrics may also be Voxen or LRC. This is the single
 * entry point for the UI layer.
 */
object LyricsUtils {
    const val FINAL_DYNAMIC_LINE_DURATION_MS = 5_000L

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

    fun lyricsForEditing(
        rawLyrics: String?,
        entries: List<LyricsEntry>,
    ): String {
        val raw = rawLyrics.orEmpty()
        val original = parseLyrics(raw)
        // Displayed entries may be retimed for a music video; retain the source timing.
        if (original.size != entries.size || original.indices.any { original[it].text != entries[it].text }) return raw
        val translations =
            original.mapIndexed { index, line ->
                line.translatedText?.takeIf { it.isNotBlank() } ?: entries[index].translatedText?.takeIf { it.isNotBlank() }
            }
        if (original.indices.none { translations[it] != original[it].translatedText && translations[it] != null }) return raw
        return if (raw.trimStart().startsWith('{')) {
            MlxJsonParser.withTranslations(raw, translations)
        } else {
            MlxParser.withTranslations(raw, original, translations)
        }
    }

    fun toPlainText(lines: List<LyricsEntry>): String =
        lines.joinToString("\n") { line ->
            listOfNotNull(line.text, line.backgroundText?.takeIf { it.isNotBlank() }).joinToString("\n")
        }

    fun isCustomLyricsQuery(
        queryTitle: String,
        queryArtist: String,
        songTitle: String,
        songArtist: String,
    ): Boolean =
        MusicVideoMatcher.normalizeTitle(queryTitle) != MusicVideoMatcher.normalizeTitle(songTitle) ||
            MusicVideoMatcher.normalizeName(queryArtist) != MusicVideoMatcher.normalizeName(songArtist)

    /**
     * Whether a lyrics result's artist plausibly names the requested artist. Services can return a different song
     * with the same title by an artist sharing only one word, such as "Baby J." for "Baby Jane".
     */
    fun lyricsArtistsMatch(
        requestedArtist: String,
        resultArtist: String,
    ): Boolean {
        val requested = lyricsArtistNames(requestedArtist)
        val result = lyricsArtistNames(resultArtist)
        if (requested.isEmpty() || result.isEmpty()) return true
        // Romanized and native-script spellings of one artist cannot be compared by spelling.
        if ((requested + result).any { name -> name.any { it.isLetter() && it.code > LAST_LATIN_LETTER } }) return true
        return requested.any { name -> result.any { MusicVideoMatcher.levenshteinSimilarity(name, it) >= ARTIST_NAME_SIMILARITY } }
    }

    private fun lyricsArtistNames(artist: String): Set<String> =
        artist
            .split(ARTIST_SEPARATOR)
            .map { MusicVideoMatcher.normalizeName(it).removePrefix("the ").trim() }
            .filter { it.isNotEmpty() }
            .toSet()

    private val ARTIST_SEPARATOR =
        Regex("""\s*(?:,|&|\+|/|;|\bx\b|\band\b|\bfeat\.?|\bft\.?|\bfeaturing\b|\bwith\b|\bvs\.?)\s*""", RegexOption.IGNORE_CASE)
    private const val LAST_LATIN_LETTER = 0x24F
    private const val ARTIST_NAME_SIMILARITY = 0.8

    // Playback

    fun combinedLyricsOffsetMs(
        songOffsetMs: Int,
        globalOffsetMs: Int,
    ): Int = (songOffsetMs.toLong() + globalOffsetMs).coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong()).toInt()

    // Positive offsets advance lyrics, matching legacy backups.
    fun lyricsPositionForOffset(
        playbackPositionMs: Long,
        offsetMs: Int,
    ): Long = playbackPositionMs + offsetMs

    fun lyricsSeekPositionForOffset(
        lyricPositionMs: Long,
        offsetMs: Int,
    ): Long = (lyricPositionMs - offsetMs).coerceAtLeast(0L)

    fun hasPlaybackTiming(lines: List<LyricsEntry>): Boolean =
        lines.any { line ->
            line.time > 0L ||
                (line.endTime ?: 0L) > 0L ||
                line.words.orEmpty().any { it.endTime > it.startTime }
        }

    internal const val LINE_SELECTION_LOOK_AHEAD_MS = 100L

    fun findCurrentLineIndex(
        lines: List<LyricsEntry>,
        position: Long,
    ): Int {
        for (index in lines.indices) {
            if (lines[index].time >= position + LINE_SELECTION_LOOK_AHEAD_MS) return index - 1
        }
        return lines.lastIndex
    }

    fun getLineEndTime(
        line: LyricsEntry,
        nextLine: LyricsEntry?,
        finalLineDurationMs: Long? = null,
    ): Long {
        val words = line.words
        val wordsEnd = words?.maxOfOrNull { (it.endTime * 1000).toLong() }
        return when {
            line.endTime != null || wordsEnd != null -> {
                maxOf(line.endTime ?: Long.MIN_VALUE, wordsEnd ?: Long.MIN_VALUE)
            }

            nextLine != null -> {
                nextLine.time
            }

            finalLineDurationMs != null -> {
                if (line.time > Long.MAX_VALUE - finalLineDurationMs.coerceAtLeast(0L)) {
                    Long.MAX_VALUE - 2_000L
                } else {
                    (line.time + finalLineDurationMs.coerceAtLeast(0L)).coerceAtMost(Long.MAX_VALUE - 2_000L)
                }
            }

            else -> {
                Long.MAX_VALUE
            }
        }.coerceAtMost(Long.MAX_VALUE - 2_000L) // Leave room for compact lyrics' trailing grace period.
    }

    // Alignment

    fun textAlignment(lyricsTextPosition: String): TextAlign =
        when (lyricsTextPosition.uppercase()) {
            "LEFT" -> TextAlign.Start
            "RIGHT" -> TextAlign.End
            else -> TextAlign.Center
        }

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
        val base = textAlignment(lyricsTextPosition)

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

internal fun lyricsTimingKind(entries: List<LyricsEntry>): LyricsTimingKind =
    when {
        entries.any { entry -> entry.words.orEmpty().any { !it.isLineTimed && it.endTime > it.startTime } } -> LyricsTimingKind.WORD_SYNCED
        entries.any { it.time > 0L || (it.endTime ?: 0L) > 0L } -> LyricsTimingKind.LINE_SYNCED
        else -> LyricsTimingKind.UNSYNCED
    }
