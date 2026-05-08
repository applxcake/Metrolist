package com.metrolist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.HttpStatusCode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
private data class AgentInfo(
    val type: String? = null,
    val name: String? = null,
    val alias: String? = null, // "v1", "v2", etc.
)

@Serializable
private data class LyricsMetadata(
    val agents: Map<String, AgentInfo>? = null,
    val title: String? = null,
    val language: String? = null,
)

@Serializable
private data class LyricWord(
    val time: Long = 0, // milliseconds
    val duration: Long = 0, // milliseconds
    val text: String = "",
    val isBackground: Boolean = false,
)

@Serializable
private data class LineElement(
    val key: String? = null,
    val singer: String? = null, // already-resolved alias, e.g. "v1"
)

@Serializable
private data class LyricLine(
    val time: Long = 0, // milliseconds
    val duration: Long = 0, // milliseconds
    val text: String = "",
    val syllabus: List<LyricWord>? = null,
    val element: LineElement? = null,
)

@Serializable
private data class LyricsPlusResponse(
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
        val prioritizedBackends = getPrioritizedBackends()

        for (backend in prioritizedBackends) {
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
                val data = response.body<LyricsPlusResponse>()
                convertToLrc(data)
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }

    private fun convertToLrc(response: LyricsPlusResponse): String? {
        val lyrics = response.lyrics?.takeIf { it.isNotEmpty() } ?: return null
        val isWordSync = response.type.equals("Word", ignoreCase = true)

        // Agent mapping
        val agentMap = mutableMapOf<String, String>() // raw alias -> lrc id (v1, o1, g1, etc)
        val typeCounts = mutableMapOf<String, Int>()

        response.metadata?.agents?.forEach { (id, info) ->
            val type = info.type?.lowercase() ?: "person"
            val prefix =
                when (type) {
                    "person" -> "v"
                    "other" -> "o"
                    "group" -> "g"
                    else -> "v"
                }
            val count = typeCounts.getOrDefault(prefix, 0) + 1
            typeCounts[prefix] = count
            agentMap[id.lowercase()] = "$prefix$count"
        }

        // Check if we need to show agent tags
        val isMultiAgent = agentMap.size > 1 || (agentMap.size == 1 && agentMap.values.first() != "v1")

        val sb = StringBuilder(lyrics.size * 128)
        var lastWasBg = false

        for (line in lyrics) {
            val mainWords = line.syllabus?.filter { !it.isBackground } ?: emptyList()
            val bgWords = line.syllabus?.filter { it.isBackground } ?: emptyList()

            val isFullBgLine =
                line.syllabus != null &&
                    mainWords.isEmpty() && bgWords.isNotEmpty()

            val mainText =
                when {
                    isWordSync && mainWords.isNotEmpty() -> buildText(mainWords)
                    isFullBgLine -> ""
                    else -> line.text.trim()
                }

            // main line
            if (mainText.isNotBlank()) {
                lastWasBg = false
                val agentId = agentMap[line.element?.singer?.lowercase()]
                val agentTag = if (isMultiAgent && agentId != null) "{agent:$agentId}" else ""
                sb.appendLrcLine(line.time, line.duration, agentTag, mainText)
                if (isWordSync && mainWords.isNotEmpty()) sb.appendWordBlock(mainWords)
            }

            // background vocals
            val bgToEmit =
                when {
                    bgWords.isNotEmpty() -> bgWords
                    else -> emptyList()
                }
            if (bgToEmit.isNotEmpty()) {
                val bgText = if (isWordSync) buildText(bgToEmit) else line.text.trim()
                if (bgText.isNotBlank()) {
                    val bgTime = bgWords.minOf { it.time }
                    val bgDuration = bgWords.maxOf { it.time + it.duration } - bgTime
                    val bgTag = if (lastWasBg) "" else "{bg}"
                    sb.appendLrcLine(bgTime, bgDuration, bgTag, bgText)
                    lastWasBg = true
                    if (isWordSync) sb.appendWordBlock(bgWords)
                }
            }
        }

        return sb.toString().trimEnd().ifBlank { null }
    }

    private fun buildText(words: List<LyricWord>): String = words.joinToString("") { it.text }.trim()

    private fun StringBuilder.appendLrcLine(
        timeMs: Long,
        durationMs: Long,
        tag: String,
        text: String,
    ) {
        append(formatLrcTime(timeMs))
        append(tag)
        append(text)
        if (durationMs > 0) {
            append(formatLrcTime(timeMs + durationMs))
        }
        append('\n')
    }

    private fun StringBuilder.appendWordBlock(words: List<LyricWord>) {
        val valid = words.filter { it.text.isNotBlank() }
        if (valid.isEmpty()) return
        append('<')
        valid.forEachIndexed { i, w ->
            val startSec = w.time / 1000.0
            val endSec = (w.time + w.duration) / 1000.0
            append(w.text.trim())
            append(':').append(startSec)
            append(':').append(endSec)
            if (i < valid.lastIndex) append('|')
        }
        append(">\n")
    }

    private fun formatLrcTime(timeMs: Long): String {
        val m = timeMs / 60000
        val s = (timeMs % 60000) / 1000
        val c = (timeMs % 1000) / 10
        return buildString {
            append('[')
            if (m < 10) append('0')
            append(m).append(':')
            if (s < 10) append('0')
            append(s).append('.')
            if (c < 10) append('0')
            append(c).append(']')
        }
    }

    private fun getPrioritizedBackends(): List<String> {
        val backends =
            listOf(
                "https://lyricsplus.binimum.org",
                "https://lyricsplus.atomix.one/",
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
