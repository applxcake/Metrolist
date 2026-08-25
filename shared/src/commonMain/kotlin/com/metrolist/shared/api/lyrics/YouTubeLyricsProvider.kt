package com.metrolist.shared.api.lyrics

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class YouTubeLyricsProvider(
    private val youtubeLyricsApi: YouTubeLyricsApi,
) {
    suspend fun getLyrics(videoId: String): String? {
        return try {
            val nextResponse = youtubeLyricsApi.watchNext(videoId)
            val lyricsEndpointId = extractLyricsEndpointId(nextResponse) ?: return null
            val browseResponse = youtubeLyricsApi.browse(lyricsEndpointId)
            val text = extractLyricsText(browseResponse) ?: return null

            MlxBuilder()
                .meta(source = "YouTube")
                .apply { text.lines().forEach { line -> if (line.isNotBlank()) unsyncedLine(line.trim()) } }
                .build()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
    }

    private fun extractLyricsEndpointId(nextResponse: JsonObject): String? {
        val tabs =
            nextResponse["contents"]
                ?.jsonObject
                ?.get("singleColumnMusicWatchNextResultsRenderer")
                ?.jsonObject
                ?.get("tabbedRenderer")
                ?.jsonObject
                ?.get("watchNextTabbedResultsRenderer")
                ?.jsonObject
                ?.get("tabs")
                ?.jsonArray ?: return null

        tabs.forEach { tab ->
            val tabRenderer = tab.jsonObject["tabRenderer"]?.jsonObject ?: return@forEach
            if (tabRenderer["title"]?.jsonPrimitive?.contentOrNull == "Lyrics") {
                return tabRenderer["endpoint"]
                    ?.jsonObject
                    ?.get("browseEndpoint")
                    ?.jsonObject
                    ?.get("browseId")
                    ?.jsonPrimitive
                    ?.contentOrNull
            }
        }
        return null
    }

    private fun extractLyricsText(browseResponse: JsonObject): String? {
        val description =
            browseResponse["contents"]
                ?.jsonObject
                ?.get("sectionListRenderer")
                ?.jsonObject
                ?.get("contents")
                ?.jsonArray
                ?.getOrNull(0)
                ?.jsonObject
                ?.get("musicDescriptionShelfRenderer")
                ?.jsonObject
                ?.get("description")
                ?.jsonObject
                ?.get("runs")
                ?.jsonArray
                ?.joinToString("") { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull ?: "" }
        return if (description.isNullOrBlank()) null else description
    }
}
