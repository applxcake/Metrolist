package com.metrolist.shared.api.lyrics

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
    }

    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Int,
        album: String? = null,
    ): String? =
        try {
            val keyword = generateKeyword(title, artist, album)

            val searchResult = searchSongs(keyword, duration)
            if (searchResult != null) {
                val content = downloadLyrics(searchResult.first, searchResult.second)
                content?.normalize()
            } else {
                null
            }
        } catch (e: Exception) {
            println("KuGou lyrics error: ${e.message}")
            null
        }

    private suspend fun searchSongs(
        keyword: Keyword,
        duration: Int,
    ): Pair<Long, String>? =
        try {
            val searchQuery = "${keyword.title} - ${keyword.artist}${keyword.album?.let { " $it" } ?: ""}"
            val response: String =
                httpClient
                    .get("https://lyrics.kugou.com/search") {
                        parameter("ver", 1)
                        parameter("man", "yes")
                        parameter("client", "pc")
                        parameter("keyword", searchQuery)
                        parameter("duration", duration)
                    }.body()

            val json = Json { ignoreUnknownKeys = true }
            val root = json.parseToJsonElement(response).jsonObject

            val candidates = root["candidates"]?.jsonArray ?: return null

            val bestCandidate =
                candidates
                    .mapNotNull { element ->
                        val obj = element.jsonObject
                        val id = obj["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
                        val accessKey = obj["accesskey"]?.jsonPrimitive?.content ?: return@mapNotNull null
                        val candidateDuration = obj["duration"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
                        Triple(id, accessKey, candidateDuration)
                    }
                    .minByOrNull { (_, _, songDuration) ->
                        kotlin.math.abs(songDuration - duration)
                    } ?: return null

            if (kotlin.math.abs(bestCandidate.third - duration) > DURATION_TOLERANCE) {
                return null
            }

            Pair(bestCandidate.first, bestCandidate.second)
        } catch (e: Exception) {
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

            val json = Json { ignoreUnknownKeys = true }
            val root = json.parseToJsonElement(response).jsonObject
            val content = root["content"]?.jsonPrimitive?.content ?: return null

            val decoded = Base64.decode(content)
            decoded.decodeToString()
        } catch (e: Exception) {
            null
        }

    private fun generateKeyword(
        title: String,
        artist: String,
        album: String? = null,
    ): Keyword =
        Keyword(
            title = normalizeTitle(title),
            artist = normalizeArtist(artist),
            album = album,
        )

    private fun normalizeTitle(title: String): String =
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

    private fun normalizeArtist(artist: String): String =
        artist
            .replace(", ", "、")
            .replace(" & ", "、")
            .replace(".", "")
            .replace("和", "、")
            .replace(Regex("\\(.*\\)"), "")
            .replace(Regex("（.*）"), "")
            .trim()

    private fun String.normalize(): String {
        val acceptedRegex = Regex("""\[(\d\d):(\d\d)\.(\d{2,3})\].*""")
        val bannedRegex = Regex(".+].+[:：].+")

        return lines()
            .filter { it.matches(acceptedRegex) }
            .let { lines ->
                var headCutLine = 0
                for (i in minOf(30, lines.lastIndex) downTo 0) {
                    if (lines[i].matches(bannedRegex)) {
                        headCutLine = i + 1
                        break
                    }
                }
                val filteredLines = lines.drop(headCutLine)

                var tailCutLine = 0
                for (i in minOf(lines.size - 30, lines.lastIndex) downTo 0) {
                    if (lines[lines.lastIndex - i].matches(bannedRegex)) {
                        tailCutLine = i + 1
                        break
                    }
                }
                val finalLines = filteredLines.dropLast(tailCutLine)

                finalLines.joinToString("\n")
            }
    }
}

data class Keyword(
    val title: String,
    val artist: String,
    val album: String? = null,
)
