/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.api.lyrics

import com.metrolist.shared.utils.Logger
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

class KuGouLyricsProvider(
    private val httpClient: HttpClient,
) {
    companion object {
        private const val DURATION_TOLERANCE = 8
        private val json = Json { ignoreUnknownKeys = true }
    }

    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Int,
        album: String? = null,
    ): String? =
        try {
            val keyword = generateKeyword(title, artist, album)
            val searchResult = searchSongs(keyword, duration) ?: return null
            val lrc = downloadLyrics(searchResult.first, searchResult.second) ?: return null
            lrcToMlx(lrc.normalize(), title, artist)
        } catch (e: Exception) {
            Logger.w("KuGouLyrics", "Lyrics fetch failed", e)
            null
        }

    private suspend fun searchSongs(
        keyword: Keyword,
        duration: Int,
    ): Pair<Long, String>? =
        try {
            val query = "${keyword.title} - ${keyword.artist}${keyword.album?.let { " $it" } ?: ""}"
            val response: String =
                httpClient
                    .get("https://lyrics.kugou.com/search") {
                        parameter("ver", 1)
                        parameter("man", "yes")
                        parameter("client", "pc")
                        parameter("keyword", query)
                        parameter("duration", duration)
                    }.body()
            val root = json.parseToJsonElement(response).jsonObject
            val candidates = root["candidates"]?.jsonArray ?: return null
            val best =
                candidates
                    .mapNotNull { el ->
                        val obj = el.jsonObject
                        Triple(
                            obj["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null,
                            obj["accesskey"]?.jsonPrimitive?.content ?: return@mapNotNull null,
                            obj["duration"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null,
                        )
                    }.minByOrNull { (_, _, d) -> kotlin.math.abs(d - duration) } ?: return null
            if (kotlin.math.abs(best.third - duration) > DURATION_TOLERANCE) return null
            Pair(best.first, best.second)
        } catch (_: Exception) {
            null
        }

    @OptIn(ExperimentalEncodingApi::class)
    private suspend fun downloadLyrics(
        id: Long,
        accessKey: String,
    ): String? =
        try {
            val response: String =
                httpClient
                    .get("https://lyrics.kugou.com/download") {
                        parameter("fmt", "lrc")
                        parameter("charset", "utf8")
                        parameter("client", "pc")
                        parameter("ver", 1)
                        parameter("id", id)
                        parameter("accesskey", accessKey)
                    }.body()
            val root = json.parseToJsonElement(response).jsonObject
            val content = root["content"]?.jsonPrimitive?.content ?: return null
            Base64.decode(content).decodeToString()
        } catch (_: Exception) {
            null
        }

    private fun generateKeyword(
        title: String,
        artist: String,
        album: String?,
    ) = Keyword(normalizeTitle(title), normalizeArtist(artist), album)

    private fun normalizeTitle(title: String) =
        title
            .replace(Regex("\\(.*\\)"), "")
            .replace(Regex("（.*）"), "")
            .replace(Regex("「.*」"), "")
            .replace(Regex("『.*』"), "")
            .replace(Regex("<.*>"), "")
            .replace(Regex("《.*》"), "")
            .replace(Regex("〈.*〉"), "")
            .replace(Regex("＜.*＞"), "")
            .trim()

    private fun normalizeArtist(artist: String) =
        artist
            .replace(", ", "、")
            .replace(" & ", "、")
            .replace(".", "")
            .replace("和", "、")
            .replace(Regex("\\(.*\\)"), "")
            .replace(Regex("（.*）"), "")
            .trim()

    private fun String.normalize(): String {
        val accepted = Regex("""(\d\d):(\d\d)\.(\d{2,3})""")
        val banned = Regex(".+].+[:：].+")
        return lines()
            .filter { it.contains(accepted) }
            .let { ls ->
                var head = 0
                for (i in minOf(30, ls.lastIndex) downTo 0) {
                    if (ls[i].matches(banned)) {
                        head = i + 1
                        break
                    }
                }
                var tail = 0
                for (i in minOf(ls.size - 30, ls.lastIndex) downTo 0) {
                    if (ls[ls.lastIndex - i].matches(banned)) {
                        tail = i + 1
                        break
                    }
                }
                ls.drop(head).dropLast(tail)
            }.joinToString("\n")
    }
}

data class Keyword(
    val title: String,
    val artist: String,
    val album: String? = null,
)

/** Convert a plain LRC string (simple `[MM:SS.mm]text` format) to MLX. */
internal fun lrcToMlx(
    lrc: String,
    title: String?,
    artist: String?,
): String? {
    if (lrc.isBlank()) return null
    val lineRegex = Regex("""^\[(\d{1,2}):(\d{2})\.(\d{2,3})\](.*)$""")
    val builder = MlxBuilder().meta("LRC").song(title = title, artist = artist)
    var hasAny = false

    for (rawLine in lrc.lines()) {
        val trimmed = rawLine.trim()
        if (trimmed.isBlank()) continue
        val match = lineRegex.matchEntire(trimmed)
        if (match != null) {
            val min = match.groupValues[1].toLong()
            val sec = match.groupValues[2].toLong()
            val msRaw = match.groupValues[3].toLong()
            val ms = if (match.groupValues[3].length == 2) msRaw * 10L else msRaw
            val time = min * 60_000L + sec * 1_000L + ms
            val text = match.groupValues[4].trim()
            if (text.isNotBlank()) {
                builder.line(time, text)
                hasAny = true
            }
        } else if (trimmed.isNotBlank() && !trimmed.startsWith("[")) {
            builder.unsyncedLine(trimmed)
            hasAny = true
        }
    }
    return if (hasAny) builder.build() else null
}
