package com.metrolist.shared.model

import kotlinx.serialization.Serializable

// Word-level timing

@Serializable
data class WordTimestamp(
    val text: String,
    val startTime: Double,
    val endTime: Double,
    val hasTrailingSpace: Boolean = true,
    val isBackground: Boolean = false,
)

// Line entry ─

@Serializable
data class LyricsEntry(
    val time: Long,
    val text: String,
    val words: List<WordTimestamp>? = null,
    val agent: String? = null,
    val endTime: Long? = null,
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

// MLX document models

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

@Serializable
data class AgentInfo(
    val id: String,
    val type: AgentType,
    val name: String? = null,
)

@Serializable
data class MlxMeta(
    val version: String = "1.0",
    val lyricSource: String? = null,
    val lastFetched: String? = null,
)

@Serializable
data class MlxSong(
    val title: String? = null,
    val artist: String? = null,
    val youtubeId: String? = null,
    val songwriters: List<String> = emptyList(),
)

@Serializable
data class MlxSongPart(
    val name: String,
    val startMs: Long,
    val endMs: Long? = null,
)

data class MlxDocument(
    val meta: MlxMeta = MlxMeta(),
    val song: MlxSong = MlxSong(),
    val agents: Map<String, AgentInfo> = emptyMap(),
    val lines: List<LyricsEntry> = emptyList(),
    val songParts: List<MlxSongPart> = emptyList(),
)

// Legacy provider wrappers (kept for compatibility)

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
