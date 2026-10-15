package com.metrolist.shared.api

import com.metrolist.innertubex.models.response.BrowseResponse
import com.metrolist.shared.api.YouTubeResponseParser.descriptionText
import com.metrolist.shared.api.YouTubeResponseParser.textContent
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.YTItem
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

internal object YouTubePlaylistParser {
    fun parsePlaylistSections(
        response: BrowseResponse,
        parsed: YouTubeResponseParser.ParsedBrowse,
        playlistId: String,
    ): Map<String, List<YTItem>> {
        val header = response.header
        var title: String? = null
        var thumbnail: String? = null
        var author: String? = null
        var description: String? = null
        var songCount: String? = null

        val responseText = response.toString()
        var isEditable = responseText.hasPlaylistEditControls()
        val detailHeader = header?.musicDetailHeaderRenderer
        if (detailHeader != null) {
            songCount = detailHeader["secondSubtitle"].textContent()?.substringBefore(" • ")?.takeIf { it.any(Char::isDigit) }
            title =
                detailHeader["title"]
                    ?.jsonObject
                    ?.get(
                        "runs",
                    )?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull
                    ?: detailHeader["title"]
                        ?.jsonObject
                        ?.get("simpleText")
                        ?.jsonPrimitive
                        ?.contentOrNull
            thumbnail =
                detailHeader["thumbnail"]
                    ?.jsonObject
                    ?.get(
                        "croppedSquareThumbnailRenderer",
                    )?.jsonObject
                    ?.get(
                        "thumbnail",
                    )?.jsonObject
                    ?.get("thumbnails")
                    ?.jsonArray
                    ?.lastOrNull()
                    ?.jsonObject
                    ?.get("url")
                    ?.jsonPrimitive
                    ?.contentOrNull
            author =
                detailHeader["subtitle"]
                    ?.jsonObject
                    ?.get(
                        "runs",
                    )?.jsonArray
                    ?.getOrNull(0)
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.contentOrNull
            description = detailHeader["description"].descriptionText()
        } else {
            val editableHeader = header?.musicEditablePlaylistDetailHeaderRenderer
            if (editableHeader != null) {
                isEditable = true
                val h = editableHeader["header"]?.jsonObject?.get("musicResponsiveHeaderRenderer")?.jsonObject
                songCount =
                    h
                        ?.get("secondSubtitle")
                        .textContent()
                        ?.substringBefore(" • ")
                        ?.takeIf { it.any(Char::isDigit) }
                title =
                    h
                        ?.get(
                            "title",
                        )?.jsonObject
                        ?.get("runs")
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("text")
                        ?.jsonPrimitive
                        ?.contentOrNull
                // Try thumbnail from inner musicResponsiveHeaderRenderer first, then root of editableHeader
                thumbnail =
                    h
                        ?.get(
                            "thumbnail",
                        )?.jsonObject
                        ?.get(
                            "musicThumbnailRenderer",
                        )?.jsonObject
                        ?.get(
                            "thumbnail",
                        )?.jsonObject
                        ?.get("thumbnails")
                        ?.jsonArray
                        ?.lastOrNull()
                        ?.jsonObject
                        ?.get("url")
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?: editableHeader["thumbnail"]
                            ?.jsonObject
                            ?.get(
                                "musicThumbnailRenderer",
                            )?.jsonObject
                            ?.get(
                                "thumbnail",
                            )?.jsonObject
                            ?.get("thumbnails")
                            ?.jsonArray
                            ?.lastOrNull()
                            ?.jsonObject
                            ?.get("url")
                            ?.jsonPrimitive
                            ?.contentOrNull
                        ?: editableHeader["thumbnail"]
                            ?.jsonObject
                            ?.get(
                                "croppedSquareThumbnailRenderer",
                            )?.jsonObject
                            ?.get(
                                "thumbnail",
                            )?.jsonObject
                            ?.get("thumbnails")
                            ?.jsonArray
                            ?.lastOrNull()
                            ?.jsonObject
                            ?.get("url")
                            ?.jsonPrimitive
                            ?.contentOrNull
                author =
                    h
                        ?.get(
                            "straplineTextOne",
                        )?.jsonObject
                        ?.get("runs")
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("text")
                        ?.jsonPrimitive
                        ?.contentOrNull
                description =
                    h?.get("description").descriptionText()
                        ?: editableHeader["description"].descriptionText()
            }
        }

        if (title == null || thumbnail == null || author == null || description == null || songCount == null) {
            val contents = response.contents
            val h =
                header?.musicResponsiveHeaderRenderer
                    ?: (contents?.singleColumnBrowseResultsRenderer ?: contents?.twoColumnBrowseResultsRenderer)
                        ?.let { it["tabs"]?.jsonArray?.getOrNull(0)?.jsonObject }
                        ?.get("tabRenderer")
                        ?.jsonObject
                        ?.get("content")
                        ?.jsonObject
                        ?.get("sectionListRenderer")
                        ?.jsonObject
                        ?.get("contents")
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("musicResponsiveHeaderRenderer")
                        ?.jsonObject

            if (songCount == null) {
                songCount =
                    h
                        ?.get("secondSubtitle")
                        .textContent()
                        ?.substringBefore(" • ")
                        ?.takeIf { it.any(Char::isDigit) }
            }
            if (title == null) {
                title =
                    h
                        ?.get("title")
                        ?.jsonObject
                        ?.get("runs")
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("text")
                        ?.jsonPrimitive
                        ?.contentOrNull
            }
            if (thumbnail == null) {
                thumbnail =
                    h
                        ?.get("thumbnail")
                        ?.jsonObject
                        ?.get("musicThumbnailRenderer")
                        ?.jsonObject
                        ?.get("thumbnail")
                        ?.jsonObject
                        ?.get("thumbnails")
                        ?.jsonArray
                        ?.lastOrNull()
                        ?.jsonObject
                        ?.get("url")
                        ?.jsonPrimitive
                        ?.contentOrNull
            }
            if (author == null) {
                author =
                    h
                        ?.get("straplineTextOne")
                        ?.jsonObject
                        ?.get("runs")
                        ?.jsonArray
                        ?.getOrNull(0)
                        ?.jsonObject
                        ?.get("text")
                        ?.jsonPrimitive
                        ?.contentOrNull
            }
            if (description == null) {
                description = h?.get("description").descriptionText()
            }
        }

        // Fallback to microformat for metadata omitted by renderer headers.
        if (title == null || thumbnail == null || description == null) {
            val microformat =
                response.microformat?.get("microformatDataRenderer")?.jsonObject
            if (title == null) {
                title = microformat?.get("title")?.jsonPrimitive?.contentOrNull
            }
            if (thumbnail == null) {
                thumbnail =
                    microformat
                        ?.get("thumbnail")
                        ?.jsonObject
                        ?.get("thumbnails")
                        ?.jsonArray
                        ?.lastOrNull()
                        ?.jsonObject
                        ?.get("url")
                        ?.jsonPrimitive
                        ?.contentOrNull
            }
            if (description == null) {
                description = microformat?.get("description").descriptionText()
            }
        }

        if (title == null && parsed.sections.values.all(List<YTItem>::isEmpty) && parsed.continuationBranches.isEmpty()) {
            return emptyMap()
        }

        val playlistInfo =
            PlaylistItem(
                id = playlistId,
                title = title ?: "Playlist",
                thumbnail = thumbnail,
                author = author,
                songCount = songCount,
                isEditable = isEditable,
                description = description,
            )

        val sections = parsed.sections.toMutableMap()
        sections["header"] = listOf(playlistInfo)
        return sections
    }
}
