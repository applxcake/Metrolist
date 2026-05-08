package com.metrolist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.encodeURLParameter

/**
 * KuGou Lyrics Provider
 * Fetches lyrics from KuGou's lyrics API
 */
class KuGouLyricsProvider(
    private val httpClient: HttpClient,
) {
    companion object {
        private const val DURATION_TOLERANCE = 8
        private const val PAGE_SIZE = 8
    }

    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Int,
        album: String? = null,
    ): String? =
        try {
            val keyword = generateKeyword(title, artist, album)

            // Search for songs first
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
            val response =
                httpClient
                    .get("https://mobileservice.kugou.com/api/v3/search/song") {
                        parameter("version", 9108)
                        parameter("plat", 0)
                        parameter("pagesize", PAGE_SIZE)
                        parameter("showtype", 0)
                        val searchQuery = "${keyword.title} - ${keyword.artist}${keyword.album?.let { " $it" } ?: ""}"
                        url.encodedParameters.append("keyword", searchQuery.encodeURLParameter(spaceToPlus = false))
                    }.body<String>()

            // Simple parsing to get hash - in production use proper JSON parsing
            // For now return null as this is simplified
            null
        } catch (e: Exception) {
            null
        }

    private suspend fun downloadLyrics(
        id: Long,
        accessKey: String,
    ): String? =
        try {
            val response =
                httpClient
                    .get("https://lyrics.kugou.com/download") {
                        parameter("fmt", "lrc")
                        parameter("charset", "utf8")
                        parameter("client", "pc")
                        parameter("ver", 1)
                        parameter("id", id)
                        parameter("accesskey", accessKey)
                    }.body<String>()
            response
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
                // Remove useless header info
                var headCutLine = 0
                for (i in minOf(30, lines.lastIndex) downTo 0) {
                    if (lines[i].matches(bannedRegex)) {
                        headCutLine = i + 1
                        break
                    }
                }
                val filteredLines = lines.drop(headCutLine)

                // Remove useless footer info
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
