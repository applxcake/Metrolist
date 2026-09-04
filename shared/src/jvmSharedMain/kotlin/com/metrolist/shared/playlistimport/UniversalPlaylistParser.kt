package com.metrolist.shared.playlistimport

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

object UniversalPlaylistParser {
    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

    private val numberingRegex = Regex("""^\s*(?:\[\d+]|\d+[\.\-\):\s]+)\s*""")
    private val youtubeIdRegex = Regex("""(?:[?&]v=|youtu\.be/|music\.youtube\.com/watch\?v=)([A-Za-z0-9_-]{11})""")

    fun parse(text: String): List<PlaylistImportManager.CsvTrack> {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return emptyList()

        if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            val fromJson = parseJson(trimmed)
            if (fromJson.isNotEmpty()) return fromJson
        }

        if (trimmed.startsWith("#EXTM3U") || trimmed.contains("#EXTINF:")) {
            val fromM3u = parseM3u(trimmed)
            if (fromM3u.isNotEmpty()) return fromM3u
        }

        if (trimmed.contains("\t") || trimmed.contains(",") || trimmed.contains(";")) {
            val fromDelimited = parseDelimited(trimmed)
            if (fromDelimited.isNotEmpty()) return fromDelimited
        }

        return parsePlainTextLines(trimmed)
    }

    private fun parseJson(text: String): List<PlaylistImportManager.CsvTrack> {
        return try {
            val root = json.parseToJsonElement(text)
            val items: JsonArray =
                when {
                    root is JsonArray -> {
                        root
                    }

                    root is JsonObject -> {
                        val tracksArray = root["tracks"] ?: root["songs"] ?: root["items"] ?: root["data"]
                        if (tracksArray is JsonArray) tracksArray else return emptyList()
                    }

                    else -> {
                        return emptyList()
                    }
                }

            items
                .mapNotNull { element ->
                    if (element !is JsonObject) return@mapNotNull null
                    extractTrackFromJsonObject(element)
                }.take(PlaylistImportManager.MAX_PLAYLIST_TRACKS)
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun extractTrackFromJsonObject(obj: JsonObject): PlaylistImportManager.CsvTrack? {
        val titleKeys = listOf("title", "name", "trackName", "track_name", "song", "songTitle")
        val artistKeys = listOf("artist", "artistName", "artist_name", "artists", "creator", "author")

        var title: String? = null
        for (key in titleKeys) {
            val value = obj[key]
            if (value != null) {
                title = runCatching { value.jsonPrimitive.content }.getOrNull()?.trim()
                if (!title.isNullOrBlank()) break
            }
        }

        var artist: String? = null
        for (key in artistKeys) {
            val value = obj[key]
            if (value != null) {
                if (value is JsonArray) {
                    val names =
                        value.mapNotNull { item ->
                            if (item is JsonObject) {
                                item["name"]?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
                            } else {
                                runCatching { item.jsonPrimitive.content }.getOrNull()
                            }
                        }
                    if (names.isNotEmpty()) {
                        artist = names.joinToString(", ")
                        break
                    }
                } else {
                    artist = runCatching { value.jsonPrimitive.content }.getOrNull()?.trim()
                    if (!artist.isNullOrBlank()) break
                }
            }
        }

        val videoIdKeys = listOf("videoId", "video_id", "youtubeId", "youtube_id", "url", "uri", "link")
        var videoId: String? = null
        for (key in videoIdKeys) {
            val raw = obj[key]?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }?.trim()
            if (!raw.isNullOrBlank()) {
                videoId = extractVideoId(raw)
                if (videoId != null) break
            }
        }

        if (title.isNullOrBlank() && videoId.isNullOrBlank()) return null
        return PlaylistImportManager.CsvTrack(
            title = title.orEmpty(),
            artist = artist.orEmpty(),
            videoId = videoId,
        )
    }

    private fun parseM3u(text: String): List<PlaylistImportManager.CsvTrack> {
        val lines = text.lines()
        val results = mutableListOf<PlaylistImportManager.CsvTrack>()

        var pendingInfo: String? = null
        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isBlank()) continue

            if (trimmed.startsWith("#EXTINF:", ignoreCase = true)) {
                val afterColon = trimmed.substringAfter(":", "").trim()
                val commaIndex = afterColon.indexOf(',')
                if (commaIndex >= 0) {
                    pendingInfo = afterColon.substring(commaIndex + 1).trim()
                }
                continue
            }

            if (trimmed.startsWith("#")) {
                continue
            }

            val videoId = extractVideoId(trimmed)
            if (pendingInfo != null) {
                val (artist, title) = splitArtistAndTitle(pendingInfo)
                results +=
                    PlaylistImportManager.CsvTrack(
                        title = title,
                        artist = artist,
                        videoId = videoId,
                    )
                pendingInfo = null
            } else if (videoId != null) {
                results +=
                    PlaylistImportManager.CsvTrack(
                        title = "",
                        artist = "",
                        videoId = videoId,
                    )
            } else {
                val filename =
                    trimmed
                        .substringAfterLast('/')
                        .substringAfterLast('\\')
                        .substringBeforeLast('.')
                if (filename.isNotBlank()) {
                    val (artist, title) = splitArtistAndTitle(filename)
                    results +=
                        PlaylistImportManager.CsvTrack(
                            title = title,
                            artist = artist,
                            videoId = null,
                        )
                }
            }
            if (results.size >= PlaylistImportManager.MAX_PLAYLIST_TRACKS) break
        }
        return results
    }

    private fun parseDelimited(text: String): List<PlaylistImportManager.CsvTrack> {
        val parsed = runCatching { PlaylistImportManager.parseCsv(text) }.getOrDefault(emptyList())
        if (parsed.isNotEmpty() && parsed.any { it.title.isNotBlank() && it.artist.isNotBlank() }) {
            return parsed
        }

        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: return emptyList()
        val delimiter =
            when {
                firstLine.contains('\t') -> '\t'
                firstLine.contains(';') -> ';'
                firstLine.contains(',') -> ','
                else -> return emptyList()
            }

        val rows =
            text
                .lines()
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .map { it.split(delimiter).map { cell -> cell.trim().trim('"').trim() } }

        if (rows.isEmpty()) return emptyList()

        val headers = rows.first().map { it.lowercase() }
        val titleIndex = headers.indexOfFirst { it in setOf("title", "track", "track name", "song", "song title", "name") }
        val artistIndex = headers.indexOfFirst { it in setOf("artist", "artists", "artist name", "artist names") }
        val idIndex = headers.indexOfFirst { it in setOf("video id", "videoid", "youtube id", "url", "uri", "link") }

        val hasHeader = titleIndex >= 0 || artistIndex >= 0 || idIndex >= 0
        val effectiveTitleIndex = if (titleIndex >= 0) titleIndex else 0
        val effectiveArtistIndex = if (artistIndex >= 0) artistIndex else 1

        return rows
            .drop(if (hasHeader) 1 else 0)
            .take(PlaylistImportManager.MAX_PLAYLIST_TRACKS)
            .mapNotNull { row ->
                val title = row.getOrNull(effectiveTitleIndex).orEmpty()
                val artist = row.getOrNull(effectiveArtistIndex).orEmpty()
                val rawId = if (idIndex >= 0) row.getOrNull(idIndex).orEmpty() else ""
                if (title.isBlank() && rawId.isBlank()) return@mapNotNull null
                PlaylistImportManager.CsvTrack(title, artist, extractVideoId(rawId))
            }
    }

    private fun parsePlainTextLines(text: String): List<PlaylistImportManager.CsvTrack> {
        return text
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("//") }
            .take(PlaylistImportManager.MAX_PLAYLIST_TRACKS)
            .mapNotNull { line ->
                val cleaned = numberingRegex.replace(line, "").trim()
                if (cleaned.isBlank()) return@mapNotNull null

                val videoId = extractVideoId(cleaned)
                val (artist, title) = splitArtistAndTitle(cleaned)

                if (title.isBlank() && videoId == null) return@mapNotNull null
                PlaylistImportManager.CsvTrack(
                    title = title.ifBlank { cleaned },
                    artist = artist,
                    videoId = videoId,
                )
            }
    }

    internal fun splitArtistAndTitle(line: String): Pair<String, String> {
        val trimmed = line.trim()

        val byMatch = Regex("""^(?:["'“](.+?)["'”]|(.+?))\s+by\s+(.+)$""", RegexOption.IGNORE_CASE).find(trimmed)
        if (byMatch != null) {
            val title = (byMatch.groups[1]?.value ?: byMatch.groups[2]?.value).orEmpty().trim()
            val artist =
                byMatch.groups[3]
                    ?.value
                    .orEmpty()
                    .trim()
            if (title.isNotBlank() && artist.isNotBlank()) {
                return artist to title
            }
        }

        val dashSeparators = listOf(" - ", " – ", " — ", " : ", " | ")
        for (sep in dashSeparators) {
            val idx = trimmed.indexOf(sep)
            if (idx > 0 && idx + sep.length < trimmed.length) {
                val part1 = trimmed.substring(0, idx).trim().trim('"', '\'', '“', '”')
                val part2 = trimmed.substring(idx + sep.length).trim().trim('"', '\'', '“', '”')
                return part1 to part2
            }
        }

        return "" to trimmed.trim('"', '\'', '“', '”')
    }

    internal fun extractVideoId(input: String): String? {
        if (input.isBlank()) return null
        return youtubeIdRegex.find(input)?.groupValues?.get(1)
            ?: input.takeIf { it.matches(Regex("[A-Za-z0-9_-]{11}")) }
    }
}
