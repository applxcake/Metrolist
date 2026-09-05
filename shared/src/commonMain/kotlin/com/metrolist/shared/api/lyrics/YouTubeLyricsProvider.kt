package com.metrolist.shared.api.lyrics

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.json.JsonArray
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
            val songwriters = getSongwriters(videoId)

            MlxBuilder()
                .meta(source = "YouTube")
                .apply {
                    if (songwriters.isNotEmpty()) {
                        song(songwriters = songwriters)
                    }
                    text.lines().forEach { line -> if (line.isNotBlank()) unsyncedLine(line.trim()) }
                }.build()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            null
        }
    }

    suspend fun getSongwriters(videoId: String): List<String> =
        try {
            val browseResponse = youtubeLyricsApi.browse("MPTC$videoId")
            extractSongwriters(browseResponse)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            emptyList()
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

    companion object {
        fun extractSongwriters(browseResponse: JsonObject): List<String> {
            val sections = findSections(browseResponse) ?: return emptyList()
            val writers = mutableListOf<String>()
            for (sectionElement in sections) {
                val sectionObj = (sectionElement as? JsonObject) ?: continue
                val contentSection = sectionObj["dismissableDialogContentSectionRenderer"]?.jsonObject ?: sectionObj
                val titleObj = contentSection["title"]?.jsonObject
                val titleText =
                    titleObj
                        ?.get("runs")
                        ?.jsonArray
                        ?.joinToString("") { (it as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull ?: "" }
                        ?: titleObj?.get("simpleText")?.jsonPrimitive?.contentOrNull
                        ?: contentSection["title"]?.jsonPrimitive?.contentOrNull
                        ?: ""

                if (!isSongwritersTitle(titleText)) continue

                val subtitleObj = contentSection["subtitle"]?.jsonObject
                val runs = subtitleObj?.get("runs")?.jsonArray
                if (runs != null) {
                    for (run in runs) {
                        val text = (run as? JsonObject)?.get("text")?.jsonPrimitive?.contentOrNull ?: continue
                        text.split('\n', ',').forEach { part ->
                            val trimmed = part.trim()
                            if (trimmed.isNotBlank()) {
                                writers.add(trimmed)
                            }
                        }
                    }
                } else {
                    val simpleText =
                        subtitleObj?.get("simpleText")?.jsonPrimitive?.contentOrNull
                            ?: contentSection["subtitle"]?.jsonPrimitive?.contentOrNull
                    if (simpleText != null) {
                        simpleText.split('\n', ',').forEach { part ->
                            val trimmed = part.trim()
                            if (trimmed.isNotBlank()) {
                                writers.add(trimmed)
                            }
                        }
                    }
                }
            }
            return writers.distinct()
        }

        private fun findSections(browseResponse: JsonObject): JsonArray? {
            val actions = browseResponse["onResponseReceivedActions"]?.jsonArray
            if (actions != null) {
                for (action in actions) {
                    val popup =
                        (action as? JsonObject)
                            ?.get("openPopupAction")
                            ?.jsonObject
                            ?.get("popup")
                            ?.jsonObject ?: continue
                    val dialog =
                        popup["dismissableDialogRenderer"]?.jsonObject
                            ?: popup.values.filterIsInstance<JsonObject>().firstOrNull { it.containsKey("sections") }
                    val sections = dialog?.get("sections")?.jsonArray
                    if (sections != null) return sections
                }
            }
            val popup = browseResponse["popup"]?.jsonObject
            if (popup != null) {
                val dialog =
                    popup["dismissableDialogRenderer"]?.jsonObject
                        ?: popup.values.filterIsInstance<JsonObject>().firstOrNull { it.containsKey("sections") }
                val sections = dialog?.get("sections")?.jsonArray
                if (sections != null) return sections
            }
            return null
        }

        private fun isSongwritersTitle(titleText: String): Boolean {
            val lower = titleText.trim().lowercase()
            if (lower.isEmpty()) return false
            if (lower.contains("perform") ||
                lower.contains("produc") ||
                lower.contains("metadata") ||
                lower.contains("provid") ||
                lower.contains("dibawakan") ||
                lower.contains("diproduksi") ||
                lower.contains("interpret")
            ) {
                return false
            }
            return lower.contains("written") ||
                lower.contains("writer") ||
                lower.contains("ditulis") ||
                lower.contains("geschrieben") ||
                lower.contains("écrit") ||
                lower.contains("ecrit") ||
                lower.contains("escrito") ||
                lower.contains("scritto") ||
                lower.contains("schrijver") ||
                lower.contains("geschreven") ||
                lower.contains("auteur") ||
                lower.contains("autor") ||
                lower.contains("autori") ||
                lower.contains("twórcy") ||
                lower.contains("napisane") ||
                lower.contains("yazan") ||
                lower.contains("söz yazarı") ||
                lower.contains("soz yazari") ||
                lower.contains("композитор") ||
                lower.contains("автор") ||
                lower.contains("تأليف") ||
                lower.contains("作詞") ||
                lower.contains("作曲") ||
                lower.contains("작사") ||
                lower.contains("composer")
        }
    }
}
