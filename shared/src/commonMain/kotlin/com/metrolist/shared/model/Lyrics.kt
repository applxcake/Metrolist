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
    /** True when this interval was synthesized from the containing line rather than supplied as word timing. */
    val isLineTimed: Boolean = false,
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
    val backgroundText: String? = null,
    val backgroundTranslatedText: String? = null,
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
    val color: String? = null,
)

/** Metadata from the `[meta]` section. */
@Serializable
data class MlxMeta(
    val version: String = "1.0",
    val lyricSource: String? = null,
    val lastFetched: String? = null,
    val ignoreRetiming: Boolean = false,
    val provider: String? = null,
    val subprovider: String? = null,
    val sourceFormat: String? = null,
    val syncType: String? = null,
    val sourceId: String? = null,
    val curator: String? = null,
    val copyright: String? = null,
)

/** Song info from the `[song]` section. */
@Serializable
data class MlxSong(
    val title: String? = null,
    val artist: String? = null,
    val youtubeId: String? = null,
    val songwriters: List<String> = emptyList(),
    val album: String? = null,
    val durationMs: Long? = null,
    val isrc: String? = null,
    val platformId: String? = null,
    val language: String? = null,
    val romanizationLanguage: String? = null,
    val translationLanguage: String? = null,
)

@Serializable
data class MlxColors(
    val background: String? = null,
    val text: String? = null,
    val highlight: String? = null,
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
    val colors: MlxColors? = null,
)

fun lyricsProviderLabel(
    provider: String?,
    document: MlxDocument?,
): String? =
    if (provider.equals("Lyprio", ignoreCase = true)) {
        document
            ?.meta
            ?.subprovider
            ?.takeIf(String::isNotBlank)
            ?.let { "$provider/$it" }
            ?: provider
    } else {
        provider
    }

//  Legacy provider wrappers (kept for compatibility)

data class LyricsWithProvider(
    val lyrics: String,
    val provider: String,
    val isComplete: Boolean = true,
    val isUserSelected: Boolean = false,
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
    val song: MlxSong = MlxSong(),
    val preview: String = "",
)

val LyricsProvider.supportedTimingKinds: Set<LyricsTimingKind>
    get() =
        when (this) {
            LyricsProvider.AUTO -> {
                emptySet()
            }

            LyricsProvider.KUGOU -> {
                setOf(LyricsTimingKind.LINE_SYNCED)
            }

            LyricsProvider.LRCLIB, LyricsProvider.YOUTUBE, LyricsProvider.ZEMER -> {
                setOf(LyricsTimingKind.LINE_SYNCED, LyricsTimingKind.UNSYNCED)
            }

            LyricsProvider.USER, LyricsProvider.LYPRIO, LyricsProvider.UNISON -> {
                setOf(LyricsTimingKind.LINE_SYNCED, LyricsTimingKind.WORD_SYNCED, LyricsTimingKind.UNSYNCED)
            }

            LyricsProvider.BETTERLYRICS, LyricsProvider.LRCRED, LyricsProvider.PAXSENIX,
            LyricsProvider.LYRICSPLUS, LyricsProvider.YOUTUBESUBTITLE, LyricsProvider.SIMPMUSIC,
            -> {
                setOf(LyricsTimingKind.LINE_SYNCED, LyricsTimingKind.WORD_SYNCED)
            }
        }
