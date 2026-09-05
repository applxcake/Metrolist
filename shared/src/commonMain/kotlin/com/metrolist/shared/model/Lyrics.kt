package com.metrolist.shared.model

import kotlinx.serialization.Serializable

//  Word-level timing

@Serializable
data class WordTimestamp(
    val text: String,
    val startTime: Double,
    val endTime: Double,
    /** Whether a space follows this syllable/word when rendering. */
    val hasTrailingSpace: Boolean = true,
    /**
     * True when this syllable belongs to the background/harmony vocal
     * on the same line. Background words are part of the same [LyricsEntry]
     * as the main words; renderers can style them differently (smaller, italic).
     */
    val isBackground: Boolean = false,
)

//  Line entry ─

@Serializable
data class LyricsEntry(
    val time: Long,
    val text: String,
    val words: List<WordTimestamp>? = null,
    val agent: String? = null,
    val endTime: Long? = null,
    /** Whether this line is a background/harmony vocal that should be rendered smaller. */
    val isBackground: Boolean = false,
    val translatedText: String? = null,
    val romanizedText: String? = null,
    val romanizedWords: List<WordTimestamp>? = null,
    val songPart: String? = null,
) : Comparable<LyricsEntry> {
    override fun compareTo(other: LyricsEntry): Int = (time - other.time).toInt()

    companion object {
        val HEAD_LYRICS_ENTRY = LyricsEntry(0L, "")
    }
}

//  MLX document models

/** The vocal role of an agent in a lyrics document. */
enum class AgentType {
    PERSON,
    GROUP,
    OTHER,
    ;

    companion object {
        fun fromString(value: String): AgentType =
            when (value.trim().lowercase()) {
                "group" -> GROUP
                "other" -> OTHER
                else -> PERSON
            }
    }
}

/** An agent definition from the `[agents]` section of an MLX file. */
@Serializable
data class AgentInfo(
    val id: String,
    val type: AgentType,
    val name: String? = null,
)

/** Metadata from the `[meta]` section. */
@Serializable
data class MlxMeta(
    val version: String = "1.0",
    val lyricSource: String? = null,
    val lastFetched: String? = null,
)

/** Song info from the `[song]` section. */
@Serializable
data class MlxSong(
    val title: String? = null,
    val artist: String? = null,
    val youtubeId: String? = null,
    val songwriters: List<String> = emptyList(),
)

/** A song section/part (e.g. Chorus, Verse, Bridge, Outro). */
@Serializable
data class MlxSongPart(
    val name: String,
    val startMs: Long,
    val endMs: Long? = null,
)

/** A fully parsed MLX lyrics document. */
data class MlxDocument(
    val meta: MlxMeta = MlxMeta(),
    val song: MlxSong = MlxSong(),
    val agents: Map<String, AgentInfo> = emptyMap(),
    /** All lyric lines, sorted by time. Background lines have [LyricsEntry.isBackground] = true. */
    val lines: List<LyricsEntry> = emptyList(),
    val songParts: List<MlxSongPart> = emptyList(),
)

//  Legacy provider wrappers (kept for compatibility)

data class LyricsWithProvider(
    val lyrics: String,
    val provider: String,
)

enum class LyricsTimingKind {
    UNSYNCED,
    LINE_SYNCED,
    WORD_SYNCED,
}

data class LyricsProviderResult(
    val provider: LyricsProvider,
    val providerName: String,
    val lyrics: String,
    val timingKind: LyricsTimingKind,
)
