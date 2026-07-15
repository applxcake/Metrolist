package com.metrolist.shared.api

import com.metrolist.shared.model.AlbumItem
import com.metrolist.shared.model.ArtistItem
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.PlaylistItem
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.model.YTItem
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object YouTubeMusicParser {
    fun parseHomeSections(json: JsonObject): Map<String, List<YTItem>> {
        val sections = mutableMapOf<String, List<YTItem>>()
        try {
            val contents =
                json["contents"]
                    ?.jsonObject
                    ?.get("singleColumnBrowseResultsRenderer")
                    ?.jsonObject
                    ?.get("tabs")
                    ?.jsonArray
                    ?.get(0)
                    ?.jsonObject
                    ?.get("tabRenderer")
                    ?.jsonObject
                    ?.get("content")
                    ?.jsonObject
                    ?.get("sectionListRenderer")
                    ?.jsonObject
                    ?.get("contents")
                    ?.jsonArray

            contents?.forEach { section ->
                val shelf =
                    section.jsonObject["musicShelfRenderer"]?.jsonObject
                        ?: section.jsonObject["musicCarouselShelfRenderer"]?.jsonObject

                if (shelf != null) {
                    val title =
                        shelf["title"]
                            ?.jsonObject
                            ?.get("runs")
                            ?.jsonArray
                            ?.get(0)
                            ?.jsonObject
                            ?.get("text")
                            ?.jsonPrimitive
                            ?.content
                            ?: "Unknown"
                    val items =
                        shelf["contents"]?.jsonArray?.mapNotNull { item ->
                            parseItem(
                                item.jsonObject["musicResponsiveListItemRenderer"]?.jsonObject
                                    ?: item.jsonObject["musicTwoColumnItemRenderer"]?.jsonObject
                                    ?: item.jsonObject,
                            )
                        } ?: emptyList()
                    if (items.isNotEmpty()) {
                        sections[title] = items
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return sections
    }

    fun parseSearchResults(json: JsonObject): List<YTItem> {
        val results = mutableListOf<YTItem>()
        try {
            val contents =
                json["contents"]
                    ?.jsonObject
                    ?.get("sectionListRenderer")
                    ?.jsonObject
                    ?.get("contents")
                    ?.jsonArray
                    ?: json["contents"]
                        ?.jsonObject
                        ?.get("tabbedSearchResultsRenderer")
                        ?.jsonObject
                        ?.get("tabs")
                        ?.jsonArray
                        ?.get(0)
                        ?.jsonObject
                        ?.get("tabRenderer")
                        ?.jsonObject
                        ?.get("content")
                        ?.jsonObject
                        ?.get("sectionListRenderer")
                        ?.jsonObject
                        ?.get("contents")
                        ?.jsonArray

            contents?.forEach { section ->
                val shelf = section.jsonObject["musicShelfRenderer"]?.jsonObject
                shelf?.get("contents")?.jsonArray?.forEach { item ->
                    val ytItem = parseItem(item.jsonObject["musicResponsiveListItemRenderer"]?.jsonObject)
                    if (ytItem != null) results.add(ytItem)
                }
            }
        } catch (e: Exception) {
        }
        return results
    }

    private fun parseItem(item: JsonObject?): YTItem? {
        if (item == null) return null
        return try {
            // Handle musicMultiRowListItemRenderer
            if (item.containsKey("musicMultiRowListItemRenderer")) {
                return parseMultiRowItem(item["musicMultiRowListItemRenderer"]?.jsonObject)
            }

            val flexColumns = item["flexColumns"]?.jsonArray
            val titleColumn =
                flexColumns
                    ?.getOrNull(
                        0,
                    )?.jsonObject
                    ?.get("musicResponsiveListItemFlexColumnRenderer")
                    ?.jsonObject
            val title =
                titleColumn
                    ?.get("text")
                    ?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.get(0)
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.content
                    ?: return null

            val navigationEndpoint =
                item["navigationEndpoint"]?.jsonObject
                    ?: item["onTap"]?.jsonObject

            val browseId =
                navigationEndpoint
                    ?.get(
                        "browseEndpoint",
                    )?.jsonObject
                    ?.get("browseId")
                    ?.jsonPrimitive
                    ?.content
            val videoId =
                item["playlistItemData"]
                    ?.jsonObject
                    ?.get("videoId")
                    ?.jsonPrimitive
                    ?.content
                    ?: navigationEndpoint
                        ?.get("watchEndpoint")
                        ?.jsonObject
                        ?.get("videoId")
                        ?.jsonPrimitive
                        ?.content

            var thumbnail =
                item["thumbnail"]
                    ?.jsonObject
                    ?.get("musicThumbnailRenderer")
                    ?.jsonObject
                    ?.get(
                        "thumbnail",
                    )?.jsonObject
                    ?.get(
                        "thumbnails",
                    )?.jsonArray
                    ?.lastOrNull()
                    ?.jsonObject
                    ?.get("url")
                    ?.jsonPrimitive
                    ?.content

            // Enhance thumbnail quality by removing size constraints (e.g., =w120-h120-l90-rj)
            thumbnail = thumbnail?.replace(Regex("""=w\d+-h\d+.*$"""), "=s0")

            when {
                videoId != null -> {
                    val artistColumn =
                        flexColumns
                            .getOrNull(
                                1,
                            )?.jsonObject
                            ?.get("musicResponsiveListItemFlexColumnRenderer")
                            ?.jsonObject
                    val artistRuns =
                        artistColumn
                            ?.get("text")
                            ?.jsonObject
                            ?.get("runs")
                            ?.jsonArray
                    val artists = mutableListOf<ArtistTiny>()
                    artistRuns?.forEach { run ->
                        val text = run.jsonObject["text"]?.jsonPrimitive?.content
                        val aBrowseId =
                            run.jsonObject["navigationEndpoint"]
                                ?.jsonObject
                                ?.get("browseEndpoint")
                                ?.jsonObject
                                ?.get("browseId")
                                ?.jsonPrimitive
                                ?.content
                        val thumb =
                            run.jsonObject["thumbnail"]
                                ?.jsonObject
                                ?.get(
                                    "thumbnails",
                                )?.jsonArray
                                ?.lastOrNull()
                                ?.jsonObject
                                ?.get("url")
                                ?.jsonPrimitive
                                ?.content
                        if (text != null && text != " & " && text != ", " && text != " \u2022 ") {
                            artists.add(ArtistTiny(aBrowseId, text, thumb))
                        }
                    }
                    SongItem(
                        videoId,
                        title,
                        thumbnail,
                        artists,
                        null,
                        isExplicit = item.hasExplicitBadge(),
                        musicVideoType = item.musicVideoType(),
                    )
                }

                browseId != null -> {
                    if (browseId.startsWith("FEmusic_library_") || browseId.startsWith("VL")) {
                        PlaylistItem(browseId, title, thumbnail)
                    } else if (browseId.startsWith("UC")) {
                        ArtistItem(browseId, title, thumbnail)
                    } else {
                        AlbumItem(browseId, title, thumbnail, emptyList())
                    }
                }

                else -> {
                    null
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun parseMultiRowItem(item: JsonObject?): YTItem? {
        if (item == null) return null
        return try {
            val title =
                item["title"]
                    ?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.get(0)
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.content
                    ?: item["secondTitle"]
                        ?.jsonObject
                        ?.get("runs")
                        ?.jsonArray
                        ?.get(0)
                        ?.jsonObject
                        ?.get("text")
                        ?.jsonPrimitive
                        ?.content
                    ?: return null

            val navigationEndpoint =
                item["onTap"]?.jsonObject
                    ?: item["navigationEndpoint"]?.jsonObject

            val videoId =
                navigationEndpoint
                    ?.get("watchEndpoint")
                    ?.jsonObject
                    ?.get("videoId")
                    ?.jsonPrimitive
                    ?.content
            val browseId =
                navigationEndpoint
                    ?.get(
                        "browseEndpoint",
                    )?.jsonObject
                    ?.get("browseId")
                    ?.jsonPrimitive
                    ?.content

            var thumbnail =
                item["thumbnail"]
                    ?.jsonObject
                    ?.get("musicThumbnailRenderer")
                    ?.jsonObject
                    ?.get(
                        "thumbnail",
                    )?.jsonObject
                    ?.get(
                        "thumbnails",
                    )?.jsonArray
                    ?.lastOrNull()
                    ?.jsonObject
                    ?.get("url")
                    ?.jsonPrimitive
                    ?.content
            thumbnail = thumbnail?.replace(Regex("""=w\d+-h\d+.*$"""), "=s0")

            // Extract duration from playbackProgress
            val durationText =
                item["playbackProgress"]
                    ?.jsonObject
                    ?.get("musicPlaybackProgressRenderer")
                    ?.jsonObject
                    ?.get("durationText")
                    ?.jsonObject
                    ?.get("runs")
                    ?.jsonArray
                    ?.getOrNull(1)
                    ?.jsonObject
                    ?.get("text")
                    ?.jsonPrimitive
                    ?.content
            val duration = durationText?.let { parseDuration(it) }

            when {
                videoId != null -> {
                    val artists = mutableListOf<ArtistTiny>()
                    item["secondTitle"]?.jsonObject?.get("runs")?.jsonArray?.forEach { run ->
                        val text = run.jsonObject["text"]?.jsonPrimitive?.content
                        val aBrowseId =
                            run.jsonObject["navigationEndpoint"]
                                ?.jsonObject
                                ?.get("browseEndpoint")
                                ?.jsonObject
                                ?.get("browseId")
                                ?.jsonPrimitive
                                ?.content
                        if (text != null) {
                            artists.add(ArtistTiny(aBrowseId, text, null))
                        }
                    }
                    SongItem(
                        videoId,
                        title,
                        thumbnail,
                        artists,
                        null,
                        duration,
                        isExplicit = item.hasExplicitBadge(),
                        musicVideoType = item.musicVideoType(),
                    )
                }

                browseId != null -> {
                    if (browseId.startsWith("UC")) {
                        ArtistItem(browseId, title, thumbnail)
                    } else {
                        PlaylistItem(browseId, title, thumbnail)
                    }
                }

                else -> {
                    null
                }
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun parseDuration(text: String): Long? {
        // Parse duration strings like "15 min", "14 min 28 sec", "3:05"
        return try {
            when {
                text.contains("hour") -> {
                    val hours =
                        Regex("(\\d+)\\s*hour")
                            .find(text)
                            ?.groupValues
                            ?.get(1)
                            ?.toLong() ?: 0
                    val mins =
                        Regex("(\\d+)\\s*min")
                            .find(text)
                            ?.groupValues
                            ?.get(1)
                            ?.toLong() ?: 0
                    (hours * 3600 + mins * 60)
                }

                text.contains("min") && text.contains("sec") -> {
                    val mins =
                        Regex("(\\d+)\\s*min")
                            .find(text)
                            ?.groupValues
                            ?.get(1)
                            ?.toLong() ?: 0
                    val secs =
                        Regex("(\\d+)\\s*sec")
                            .find(text)
                            ?.groupValues
                            ?.get(1)
                            ?.toLong() ?: 0
                    (mins * 60 + secs)
                }

                text.contains("min") -> {
                    val mins =
                        Regex("(\\d+)\\s*min")
                            .find(text)
                            ?.groupValues
                            ?.get(1)
                            ?.toLong() ?: 0
                    (mins * 60)
                }

                text.contains("sec") -> {
                    val secs =
                        Regex("(\\d+)\\s*sec")
                            .find(text)
                            ?.groupValues
                            ?.get(1)
                            ?.toLong() ?: 0
                    secs
                }

                text.contains(":") -> {
                    val parts = text.split(":")
                    when (parts.size) {
                        2 -> parts[0].toLong() * 60 + parts[1].toLong()
                        3 -> parts[0].toLong() * 3600 + parts[1].toLong() * 60 + parts[2].toLong()
                        else -> null
                    }
                }

                else -> {
                    text.toLongOrNull()
                }
            }
        } catch (e: Exception) {
            null
        }
    }
}
