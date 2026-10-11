package com.metrolist.shared.api.lyrics

import com.metrolist.shared.model.AgentType
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
internal data class LpAgentInfo(
    val type: String? = null,
    val name: String? = null,
    val alias: String? = null,
)

@Serializable
internal data class LpSongPart(
    val name: String = "",
    val time: Long = 0,
    val duration: Long = 0,
    val divIndex: Int? = null,
)

@Serializable
internal data class LyricsMetadata(
    val agents: Map<String, LpAgentInfo>? = null,
    val title: String? = null,
    val language: String? = null,
    val songWriters: List<String>? = null,
    val songwriters: List<String>? = null,
    val songParts: List<LpSongPart>? = null,
)

@Serializable
internal data class LyricWord(
    val time: Long = 0,
    val duration: Long = 0,
    val text: String = "",
    val isBackground: Boolean = false,
)

@Serializable
internal data class LineElement(
    val key: String? = null,
    val singer: String? = null,
    val songPartIndex: Int? = null,
)

@Serializable
internal data class TransliterationInfo(
    val lang: String? = null,
    val text: String? = null,
    val syllabus: List<LyricWord>? = null,
)

@Serializable
internal data class LyricLine(
    val time: Long = 0,
    val duration: Long = 0,
    val text: String = "",
    val syllabus: List<LyricWord>? = null,
    val element: LineElement? = null,
    val transliteration: TransliterationInfo? = null,
    val songPartIndex: Int? = null,
)

@Serializable
internal data class LyricsPlusResponse(
    val type: String? = null,
    val metadata: LyricsMetadata? = null,
    val lyrics: List<LyricLine>? = null,
)

class LyricsPlusProvider(
    private val httpClient: HttpClient,
) {
    companion object {
        private var lastWorkingBackend: String? = null
    }

    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Long?,
        videoId: String? = null,
    ): String? {
        for (backend in getPrioritizedBackends()) {
            val lyrics = fetchFromBackend(backend, title, artist, duration, videoId)
            if (lyrics != null) {
                lastWorkingBackend = backend
                return lyrics
            }
        }
        return null
    }

    private suspend fun fetchFromBackend(
        backend: String,
        title: String,
        artist: String,
        duration: Long?,
        videoId: String?,
    ): String? =
        try {
            val response =
                httpClient.get("${backend.removeSuffix("/")}/v2/lyrics/get") {
                    parameter("title", title)
                    parameter("artist", artist)
                    if (duration != null && duration > 0) parameter("duration", duration / 1000)
                    if (videoId != null) parameter("videoId", videoId)
                }
            if (response.status == HttpStatusCode.OK) {
                convertToMlx(json.decodeFromString<LyricsPlusResponse>(response.bodyAsText()), title, artist)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }

    private fun convertToMlx(
        response: LyricsPlusResponse,
        title: String,
        artist: String,
    ): String? {
        val lyrics = response.lyrics?.takeIf { it.isNotEmpty() } ?: return null
        val isWordSync = response.type.equals("Word", ignoreCase = true)

        // Build agent ID
        data class AgentEntry(
            val mlxId: String,
            val type: AgentType,
            val name: String?,
        )

        val agentEntries = mutableMapOf<String, AgentEntry>()
        val personCount = intArrayOf(0)
        val groupCount = intArrayOf(0)
        val otherCount = intArrayOf(0)

        response.metadata?.agents?.forEach { (id, info) ->
            val type =
                when (info.type?.lowercase()) {
                    "group" -> AgentType.GROUP
                    "other" -> AgentType.OTHER
                    else -> AgentType.PERSON
                }
            val mlxId =
                when (type) {
                    AgentType.GROUP -> "v${1000 + ++groupCount[0]}"
                    AgentType.OTHER -> "v${2000 + ++otherCount[0]}"
                    AgentType.PERSON -> "v${++personCount[0]}"
                }
            agentEntries[id.lowercase()] = AgentEntry(mlxId, type, info.name?.takeIf { it.isNotBlank() })
        }

        val isMultiAgent = agentEntries.size > 1

        val songwriters = response.metadata?.songWriters ?: response.metadata?.songwriters
        val songParts = response.metadata?.songParts.orEmpty()
        val builder =
            MlxBuilder()
                .meta(source = "LyricsPlus")
                .song(title = title, artist = artist, songwriters = songwriters?.takeIf { it.isNotEmpty() })

        if (isMultiAgent) {
            agentEntries.values.forEach { e -> builder.agent(e.mlxId, e.type, e.name) }
        }

        var lastMainPartIndex: Int? = null
        var lastRomanPartIndex: Int? = null

        for (line in lyrics) {
            val partIdx =
                line.element?.songPartIndex ?: line.songPartIndex
                    ?: songParts
                        .indexOfFirst { p ->
                            val end = p.time + p.duration
                            if (p.duration > 0) line.time in p.time..end else line.time >= p.time
                        }.takeIf { it >= 0 }

            if (partIdx != null && partIdx != lastMainPartIndex) {
                val part = songParts.getOrNull(partIdx)
                if (part != null) {
                    val endMs =
                        if (part.duration > 0) {
                            part.time + part.duration
                        } else {
                            null
                        }
                    builder.songPart(part.name, part.time, endMs)
                }
                lastMainPartIndex = partIdx
            }

            val startMs = line.time
            val endMs = line.time + line.duration
            val agentKey = line.element?.singer?.lowercase()
            val agentId =
                if (isMultiAgent) {
                    agentEntries[agentKey]?.mlxId
                } else {
                    null
                }

            val mainSyls = line.syllabus?.filter { !it.isBackground } ?: emptyList()
            val bgSyls = line.syllabus?.filter { it.isBackground } ?: emptyList()

            if (isWordSync && mainSyls.isNotEmpty()) {
                val mainWords =
                    mainSyls.map { w ->
                        val hasSpace = w.text.endsWith(' ')
                        MlxWord(
                            text = if (hasSpace) w.text.dropLast(1) else w.text,
                            startMs = w.time,
                            endMs = w.time + w.duration,
                            hasTrailingSpace = hasSpace,
                        )
                    }
                val bgWords =
                    if (bgSyls.isNotEmpty()) {
                        bgSyls.map { w ->
                            val hasSpace = w.text.endsWith(' ')
                            MlxWord(
                                text = if (hasSpace) w.text.dropLast(1) else w.text,
                                startMs = w.time,
                                endMs = w.time + w.duration,
                                hasTrailingSpace = hasSpace,
                            )
                        }
                    } else {
                        null
                    }

                builder.line(startMs, endMs, agentId, mainWords, bgWords)
            } else {
                val mainText =
                    if (mainSyls.isNotEmpty()) {
                        mainSyls.joinToString("") { it.text }.trim()
                    } else {
                        line.text.trim()
                    }
                if (mainText.isNotBlank()) {
                    val bgText =
                        if (bgSyls.isNotEmpty()) {
                            bgSyls.joinToString("") { it.text }.trim()
                        } else {
                            null
                        }
                    builder.line(startMs, endMs, mainText, agentId, bgText)
                }
            }

            val trans = line.transliteration
            if (trans != null) {
                if (partIdx != null && partIdx != lastRomanPartIndex) {
                    val part = songParts.getOrNull(partIdx)
                    if (part != null) {
                        val endMs =
                            if (part.duration > 0) {
                                part.time + part.duration
                            } else {
                                null
                            }
                        builder.romanSongPart(part.name, part.time, endMs)
                    }
                    lastRomanPartIndex = partIdx
                }
                val transSyls = trans.syllabus?.filter { !it.isBackground } ?: emptyList()
                val transBgSyls = trans.syllabus?.filter { it.isBackground } ?: emptyList()

                if (isWordSync && transSyls.isNotEmpty()) {
                    val mainTransWords =
                        transSyls.map { w ->
                            val hasSpace = w.text.endsWith(' ')
                            MlxWord(
                                text = if (hasSpace) w.text.dropLast(1) else w.text,
                                startMs = w.time,
                                endMs = w.time + w.duration,
                                hasTrailingSpace = hasSpace,
                            )
                        }
                    val bgTransWords =
                        if (transBgSyls.isNotEmpty()) {
                            transBgSyls.map { w ->
                                val hasSpace = w.text.endsWith(' ')
                                MlxWord(
                                    text = if (hasSpace) w.text.dropLast(1) else w.text,
                                    startMs = w.time,
                                    endMs = w.time + w.duration,
                                    hasTrailingSpace = hasSpace,
                                )
                            }
                        } else {
                            null
                        }

                    builder.romanLine(startMs, endMs, agentId, mainTransWords, bgTransWords)
                } else {
                    val transText =
                        if (transSyls.isNotEmpty()) {
                            transSyls.joinToString("") { it.text }.trim()
                        } else {
                            trans.text?.trim() ?: ""
                        }
                    if (transText.isNotBlank()) {
                        val bgTransText =
                            if (transBgSyls.isNotEmpty()) {
                                transBgSyls.joinToString("") { it.text }.trim()
                            } else {
                                null
                            }
                        builder.romanLine(startMs, endMs, transText, agentId, bgTransText)
                    }
                }
            }
        }

        return builder.build().takeIf { it.contains("[lyrics]") }
    }

    private fun getPrioritizedBackends(): List<String> {
        val backends =
            listOf(
                "https://lyricsplus.prjktla.my.id",
                "https://lyricsplus-seven.vercel.app",
            )
        val last = lastWorkingBackend
        return if (last != null && backends.contains(last)) {
            listOf(last) + backends.filter { it != last }
        } else {
            backends
        }
    }
}
