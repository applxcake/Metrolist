package com.metrolist.shared.playlistimport

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.FilterInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.PushbackInputStream
import java.net.URI
import java.net.URLDecoder
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

object UniversalPlaylistParser {
    private val json =
        Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

    private val numberingRegex = Regex("""^\s*(?:\[\d+]|\d+[\.\-\):\s]+)\s*""")
    private val bareYoutubeIdRegex = Regex("[A-Za-z0-9_-]{11}")
    private val youtubeHosts = setOf("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be")

    fun parse(
        text: String,
        resolveLocalReference: (String) -> String? = { null },
    ): List<PlaylistImportManager.CsvTrack> {
        val trimmed = text.removePrefix("\uFEFF").trim()
        if (trimmed.isBlank()) return emptyList()

        if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            val fromJson = parseJson(trimmed, resolveLocalReference)
            if (fromJson.isNotEmpty()) return fromJson
        }

        if (trimmed.startsWith("#EXTM3U", ignoreCase = true) || trimmed.contains("#EXTINF:", ignoreCase = true)) {
            val fromM3u = parseM3u(trimmed, resolveLocalReference)
            if (fromM3u.isNotEmpty()) return fromM3u
        }

        if (trimmed.contains('\t') || trimmed.contains(",") || trimmed.contains(";")) {
            val fromDelimited = parseDelimited(trimmed, resolveLocalReference)
            if (fromDelimited.isNotEmpty()) return fromDelimited
        }

        return parsePlainTextLines(trimmed, resolveLocalReference)
    }

    private fun parseJson(
        text: String,
        resolveLocalReference: (String) -> String?,
    ): List<PlaylistImportManager.CsvTrack> =
        try {
            val root = json.parseToJsonElement(text)
            val items =
                when (root) {
                    is JsonArray -> root
                    is JsonObject -> root["tracks"] ?: root["songs"] ?: root["items"] ?: root["data"]
                    else -> null
                } as? JsonArray ?: return emptyList()

            items
                .mapNotNull { element ->
                    (element as? JsonObject)?.let { extractTrackFromJsonObject(it, resolveLocalReference) }
                }.take(PlaylistImportManager.MAX_PLAYLIST_TRACKS)
        } catch (_: Exception) {
            emptyList()
        }

    private fun extractTrackFromJsonObject(
        obj: JsonObject,
        resolveLocalReference: (String) -> String?,
    ): PlaylistImportManager.CsvTrack? {
        val title = firstString(obj, listOf("title", "name", "trackName", "track_name", "song", "songTitle"))
        val artistKeys = listOf("artist", "artistName", "artist_name", "artists", "creator", "author")
        val artist =
            artistKeys
                .firstNotNullOfOrNull { key ->
                    when (val value = obj[key]) {
                        is JsonArray -> {
                            value
                                .mapNotNull { item ->
                                    if (item is JsonObject) {
                                        item["name"]?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
                                    } else {
                                        runCatching { item.jsonPrimitive.content }.getOrNull()
                                    }
                                }.takeIf(List<String>::isNotEmpty)
                                ?.joinToString(", ")
                        }

                        null -> {
                            null
                        }

                        else -> {
                            runCatching { value.jsonPrimitive.content.trim() }.getOrNull()?.takeIf(String::isNotBlank)
                        }
                    }
                }.orEmpty()
        val rawReference =
            firstString(obj, listOf("videoId", "video_id", "youtubeId", "youtube_id", "url", "uri", "link"))
        val videoId = rawReference?.let(::extractVideoId)
        val directReference =
            rawReference?.takeIf { videoId == null && looksLikeDirectReference(it) }?.let {
                resolveDirectReference(it, resolveLocalReference)
            }
        if (title.isNullOrBlank() && videoId == null && directReference == null) return null
        return PlaylistImportManager.CsvTrack(
            title.orEmpty(),
            artist,
            videoId,
            directReference?.first,
            directReference?.second == true,
        )
    }

    private fun firstString(
        obj: JsonObject,
        keys: List<String>,
    ): String? =
        keys.firstNotNullOfOrNull { key ->
            obj[key]
                ?.let { runCatching { it.jsonPrimitive.content.trim() }.getOrNull() }
                ?.takeIf(String::isNotBlank)
        }

    private fun parseM3u(
        text: String,
        resolveLocalReference: (String) -> String?,
    ): List<PlaylistImportManager.CsvTrack> {
        val results = mutableListOf<PlaylistImportManager.CsvTrack>()
        var pendingInfo: String? = null
        for (line in text.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isBlank()) continue
            if (trimmed.startsWith("#EXTINF:", ignoreCase = true)) {
                pendingInfo = trimmed.substringAfter(',').trim().takeIf { ',' in trimmed && it.isNotBlank() }
                continue
            }
            if (trimmed.startsWith("#")) continue

            val videoId = extractVideoId(trimmed)
            val directReference = if (videoId == null) resolveDirectReference(trimmed, resolveLocalReference) else null
            val fallbackTitle = referenceTitle(trimmed)
            val (artist, title) = pendingInfo?.let(::splitArtistAndTitle) ?: ("" to fallbackTitle)
            pendingInfo = null
            if (title.isNotBlank() || videoId != null || directReference != null) {
                results +=
                    PlaylistImportManager.CsvTrack(
                        title,
                        artist,
                        videoId,
                        directReference?.first,
                        directReference?.second == true,
                    )
            }
            if (results.size >= PlaylistImportManager.MAX_PLAYLIST_TRACKS) break
        }
        return results
    }

    private fun parseDelimited(
        text: String,
        resolveLocalReference: (String) -> String?,
    ): List<PlaylistImportManager.CsvTrack> {
        val parsed = runCatching { PlaylistImportManager.parseCsv(text, resolveLocalReference) }.getOrDefault(emptyList())
        if (parsed.isNotEmpty() && parsed.any { it.title.isNotBlank() && it.artist.isNotBlank() }) return parsed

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
                .lineSequence()
                .map(String::trim)
                .filter(String::isNotBlank)
                .map { it.split(delimiter).map { cell -> cell.trim().trim('"').trim() } }
                .toList()
        if (rows.isEmpty()) return emptyList()

        val headers = rows.first().map(String::lowercase)
        val titleIndex = headers.indexOfFirst { it in setOf("title", "track", "track name", "song", "song title", "name") }
        val artistIndex = headers.indexOfFirst { it in setOf("artist", "artists", "artist name", "artist names") }
        val idIndex = headers.indexOfFirst { it in setOf("video id", "videoid", "youtube id", "url", "uri", "link") }
        val hasHeader = titleIndex >= 0 || artistIndex >= 0 || idIndex >= 0
        val effectiveTitleIndex = titleIndex.takeIf { it >= 0 } ?: 0
        val effectiveArtistIndex = artistIndex.takeIf { it >= 0 } ?: 1

        return rows
            .drop(if (hasHeader) 1 else 0)
            .take(PlaylistImportManager.MAX_PLAYLIST_TRACKS)
            .mapNotNull { row ->
                val title = row.getOrNull(effectiveTitleIndex).orEmpty()
                val artist = row.getOrNull(effectiveArtistIndex).orEmpty()
                val rawReference = row.getOrNull(idIndex).orEmpty()
                val videoId = extractVideoId(rawReference)
                val directReference =
                    rawReference.takeIf { videoId == null && looksLikeDirectReference(it) }?.let {
                        resolveDirectReference(it, resolveLocalReference)
                    }
                if (title.isBlank() && videoId == null && directReference == null) return@mapNotNull null
                PlaylistImportManager.CsvTrack(
                    title,
                    artist,
                    videoId,
                    directReference?.first,
                    directReference?.second == true,
                )
            }
    }

    private fun parsePlainTextLines(
        text: String,
        resolveLocalReference: (String) -> String?,
    ): List<PlaylistImportManager.CsvTrack> =
        text
            .lineSequence()
            .map(String::trim)
            .filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("//") }
            .take(PlaylistImportManager.MAX_PLAYLIST_TRACKS)
            .mapNotNull { line ->
                val cleaned = numberingRegex.replace(line, "").trim()
                if (cleaned.isBlank()) return@mapNotNull null
                val videoId = extractVideoId(cleaned)
                val directReference =
                    cleaned.takeIf { videoId == null && looksLikeDirectReference(it) }?.let {
                        resolveDirectReference(it, resolveLocalReference)
                    }
                val (artist, title) =
                    if (directReference == null) splitArtistAndTitle(cleaned) else "" to referenceTitle(cleaned)
                if (title.isBlank() && videoId == null && directReference == null) return@mapNotNull null
                PlaylistImportManager.CsvTrack(
                    title.ifBlank { cleaned },
                    artist,
                    videoId,
                    directReference?.first,
                    directReference?.second == true,
                )
            }.toList()

    private fun resolveDirectReference(
        value: String,
        resolveLocalReference: (String) -> String?,
    ): Pair<String, Boolean> {
        val uri = runCatching { URI(value) }.getOrNull()
        if (uri?.scheme.equals("http", true) || uri?.scheme.equals("https", true)) return value to false
        val local = resolveLocalReference(value)
        return (local ?: value) to (local != null)
    }

    private fun looksLikeDirectReference(value: String): Boolean {
        if (value.isBlank()) return false
        val uri = runCatching { URI(value) }.getOrNull()
        return uri?.scheme != null || value.startsWith(".") || value.startsWith("/") || value.startsWith("\\") ||
            value.contains('/') || value.contains('\\')
    }

    private fun referenceTitle(value: String): String {
        val path = runCatching { URI(value).path }.getOrNull().orEmpty().ifBlank { value }
        return path
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .substringBeforeLast('.')
            .ifBlank { value }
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
            if (title.isNotBlank() && artist.isNotBlank()) return artist to title
        }
        for (separator in listOf(" - ", " – ", " — ", " : ", " | ")) {
            val index = trimmed.indexOf(separator)
            if (index > 0 && index + separator.length < trimmed.length) {
                return trimmed.substring(0, index).trim().trim('"', '\'', '“', '”') to
                    trimmed.substring(index + separator.length).trim().trim('"', '\'', '“', '”')
            }
        }
        return "" to trimmed.trim('"', '\'', '“', '”')
    }

    internal fun extractVideoId(input: String): String? {
        if (input.isBlank()) return null
        return extractYouTubeUrlVideoId(input) ?: input.takeIf { it.matches(bareYoutubeIdRegex) }
    }

    private fun extractYouTubeUrlVideoId(input: String): String? {
        val uri = runCatching { URI(input.trim()) }.getOrNull() ?: return null
        if (uri.scheme?.lowercase() !in setOf("http", "https") || uri.userInfo != null) return null
        if (uri.port !in setOf(-1, 80, 443)) return null
        val host = uri.host?.lowercase() ?: return null
        if (host !in youtubeHosts) return null
        if (host == "youtu.be") {
            return uri.path
                .trim('/')
                .substringBefore('/')
                .takeIf { it.matches(bareYoutubeIdRegex) }
        }
        if (uri.path != "/watch") return null
        return uri.rawQuery
            ?.split('&')
            ?.asSequence()
            ?.mapNotNull { part ->
                val separator = part.indexOf('=')
                if (separator < 0 || part.substring(0, separator) != "v") return@mapNotNull null
                runCatching { URLDecoder.decode(part.substring(separator + 1), StandardCharsets.UTF_8) }.getOrNull()
            }?.firstOrNull { it.matches(bareYoutubeIdRegex) }
    }
}

fun readPlaylistText(
    input: InputStream,
    maxCharacters: Int = PlaylistImportManager.MAX_CSV_CHARACTERS,
): String {
    val bounded = BoundedInputStream(input, maxCharacters * 4L + 4L)
    val stream = PushbackInputStream(bounded, 3)
    val prefix = ByteArray(3)
    val prefixSize = stream.read(prefix)
    val charset =
        when {
            prefixSize >= 3 && prefix[0] == 0xEF.toByte() && prefix[1] == 0xBB.toByte() && prefix[2] == 0xBF.toByte() -> {
                if (prefixSize > 3) stream.unread(prefix, 3, prefixSize - 3)
                StandardCharsets.UTF_8
            }

            prefixSize >= 2 && prefix[0] == 0xFF.toByte() && prefix[1] == 0xFE.toByte() -> {
                if (prefixSize > 2) stream.unread(prefix, 2, prefixSize - 2)
                StandardCharsets.UTF_16LE
            }

            prefixSize >= 2 && prefix[0] == 0xFE.toByte() && prefix[1] == 0xFF.toByte() -> {
                if (prefixSize > 2) stream.unread(prefix, 2, prefixSize - 2)
                StandardCharsets.UTF_16BE
            }

            prefixSize >= 2 && prefix[0] == 0.toByte() && prefix[1] != 0.toByte() -> {
                stream.unread(prefix, 0, prefixSize)
                StandardCharsets.UTF_16BE
            }

            prefixSize >= 2 && prefix[0] != 0.toByte() && prefix[1] == 0.toByte() -> {
                stream.unread(prefix, 0, prefixSize)
                StandardCharsets.UTF_16LE
            }

            else -> {
                if (prefixSize > 0) stream.unread(prefix, 0, prefixSize)
                StandardCharsets.UTF_8
            }
        }
    val decoder = charset.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
    return InputStreamReader(stream, decoder).use { reader ->
        val output = StringBuilder()
        val buffer = CharArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val read = reader.read(buffer)
            if (read < 0) break
            check(output.length + read <= maxCharacters) { "Playlist file is too large" }
            output.appendRange(buffer, 0, read)
        }
        output.toString()
    }
}

fun decodePlaylistText(bytes: ByteArray): String = bytes.inputStream().use(::readPlaylistText)

private class BoundedInputStream(
    input: InputStream,
    private val limit: Long,
) : FilterInputStream(input) {
    private var count = 0L

    override fun read(): Int = super.read().also { if (it >= 0) add(1) }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int = super.read(buffer, offset, length).also { if (it > 0) add(it.toLong()) }

    private fun add(bytes: Long) {
        count += bytes
        check(count <= limit) { "Playlist file is too large" }
    }
}
