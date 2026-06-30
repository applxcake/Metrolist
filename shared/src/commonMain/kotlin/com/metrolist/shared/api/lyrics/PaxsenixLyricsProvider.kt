package com.metrolist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.abs

class PaxsenixLyricsProvider(
    private val httpClient: HttpClient,
) {
    private val tokenManager = AppleTokenManager(httpClient)

    suspend fun getLyrics(
        title: String,
        artist: String,
        duration: Long?,
        album: String? = null,
    ): String? = try {
        val durationMs = duration ?: 0L
        val queries = buildList {
            val cleanTitle = cleanTitle(title)
            val cleanArtist = cleanArtist(artist)
            add("$cleanTitle $cleanArtist")
            add(cleanTitle)
            if (!album.isNullOrBlank()) add("$cleanTitle $cleanArtist $album")
        }

        var scoredResults: List<Pair<PaxsenixSearchResult, Double>> = emptyList()
        for (query in queries) {
            if (scoredResults.isEmpty()) {
                scoredResults = scoreAndFilterResults(search(query), title, artist, durationMs)
            }
        }

        var bestLyrics: String? = null
        var bestQuality = 0

        for ((result, _) in scoredResults.take(10)) {
            val lyrics = fetchLyricsForTrack(result.id, title, artist) ?: continue
            val quality = getQuality(lyrics)
            if (quality > bestQuality) {
                bestQuality = quality
                bestLyrics = lyrics
            }
            if (bestQuality == 3) break
        }

        bestLyrics
    } catch (_: Exception) {
        null
    }

    private suspend fun search(query: String): List<PaxsenixSearchResult> = try {
        searchWithToken(tokenManager.getToken(), query)
    } catch (e: ClientRequestException) {
        if (e.response.status.value == 401) {
            tokenManager.clearToken()
            runCatching { searchWithToken(tokenManager.getToken(), query) }.getOrDefault(emptyList())
        } else {
            emptyList()
        }
    } catch (_: Exception) {
        emptyList()
    }

    private suspend fun searchWithToken(token: String, query: String): List<PaxsenixSearchResult> {
        val response = httpClient.get(APPLE_MUSIC_API_BASE) {
            parameter("term", query)
            parameter("types", "songs")
            parameter("limit", 25)
            parameter("l", "en-US")
            parameter("platform", "web")
            parameter("format[resources]", "map")
            parameter("include[songs]", "artists")
            parameter("extend", "artistUrl")
            header("Authorization", "Bearer $token")
            header("Origin", "https://music.apple.com")
            header("Referer", "https://music.apple.com/")
            header("User-Agent", APPLE_USER_AGENT)
            header("Accept", "application/json")
            header("x-apple-renewal", "true")
        }
        val body = appleJson.decodeFromString<AppleMusicSearchResponse>(response.bodyAsText())
        val songs = body.results.songs?.data ?: return emptyList()
        return songs.mapNotNull { songData ->
            val detail = body.resources?.songs?.get(songData.id) ?: return@mapNotNull null
            val attr = detail.attributes
            PaxsenixSearchResult(
                id = songData.id,
                trackName = attr.name,
                artistName = attr.artistName,
                albumName = attr.albumName,
                durationMs = attr.durationInMillis,
            )
        }
    }

    private suspend fun fetchLyricsForTrack(
        id: String,
        title: String,
        artist: String,
    ): String? {
        val responseJson = httpClient.get("https://lyrics.paxsenix.org/apple-music/lyrics") {
            parameter("id", id)
            header("User-Agent", "Metrolist")
        }.bodyAsText()

        return paxsenixLyricsJsonToMlx(responseJson, title, artist)
    }

    private fun scoreAndFilterResults(
        results: List<PaxsenixSearchResult>,
        title: String,
        artist: String,
        durationMs: Long,
    ): List<Pair<PaxsenixSearchResult, Double>> {
        val cleanupRegex = Regex("""\s*\(.*?\)|\s*\[.*?]""")
        val targetTitle = title.replace(cleanupRegex, "").lowercase().trim()
        val targetArtist = cleanArtist(artist).lowercase()
        val targetIsMixed = title.contains("mixed", ignoreCase = true)
        val targetIsRemix = title.contains("remix", ignoreCase = true)

        return results.map { result ->
            var score = 0.0
            result.durationMs?.let { diff ->
                val delta = abs(diff - durationMs)
                score += when {
                    delta <= 2_000 -> 100.0
                    delta <= 5_000 -> 50.0
                    delta <= 10_000 -> 10.0
                    else -> -50.0
                }
            }

            val resultTitle = result.trackName.replace(cleanupRegex, "").lowercase().trim()
            when {
                resultTitle == targetTitle -> score += 80.0
                resultTitle.contains(targetTitle) || targetTitle.contains(resultTitle) -> score += 40.0
            }

            if (result.trackName.contains("mixed", ignoreCase = true) && !targetIsMixed) score -= 60.0
            if (result.trackName.contains("remix", ignoreCase = true) && !targetIsRemix) score -= 40.0

            val resultArtist = result.artistName.lowercase()
            if (resultArtist.contains(targetArtist)) {
                score += 50.0
            } else if (targetArtist.split(Regex("\\s+")).filter { it.length > 2 }.any { resultArtist.contains(it) }) {
                score += 25.0
            }

            result to score
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(10)
    }

    private fun getQuality(lyrics: String): Int {
        val parsed = LyricsUtils.parseLyrics(lyrics)
        return when {
            parsed.any { !it.words.isNullOrEmpty() } -> 3
            parsed.any { it.time > 0L } -> 2
            parsed.isNotEmpty() -> 1
            else -> 0
        }
    }

    private fun cleanTitle(title: String): String {
        var cleaned = title.trim()
        for (pattern in titleCleanupPatterns) cleaned = cleaned.replace(pattern, "")
        return cleaned.trim()
    }

    private fun cleanArtist(artist: String): String {
        var cleaned = artist.trim()
        for (separator in artistSeparators) {
            if (cleaned.contains(separator, ignoreCase = true)) {
                cleaned = cleaned.split(separator, ignoreCase = true, limit = 2)[0]
                break
            }
        }
        return cleaned.trim()
    }

    private class AppleTokenManager(private val httpClient: HttpClient) {
        private var cachedToken: String? = null
        private val mutex = Mutex()

        suspend fun getToken(): String = mutex.withLock {
            cachedToken?.let { return it }
            val mainPage = httpClient.get("https://beta.music.apple.com").bodyAsText()
            val indexJs = Regex("""/assets/index~[^/]+\.js""").find(mainPage)?.value
                ?: error("Could not find Apple Music index JS")
            val js = httpClient.get("https://beta.music.apple.com$indexJs").bodyAsText()
            val token = Regex("""eyJ[A-Za-z0-9\-_=]+\.[A-Za-z0-9\-_=]+\.[A-Za-z0-9\-_=]+""").find(js)?.value
                ?: error("Could not find Apple Music token")
            cachedToken = token
            token
        }

        fun clearToken() {
            cachedToken = null
        }
    }

    private companion object {
        const val APPLE_MUSIC_API_BASE = "https://amp-api.music.apple.com/v1/catalog/us/search"
        const val APPLE_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:95.0) Gecko/20100101 Firefox/95.0"

        val titleCleanupPatterns = listOf(
            Regex("""\s*\(.*?(official|video|audio|lyrics|lyric|visualizer|hd|hq|4k|remaster|remix|live|acoustic|version|edit|extended|radio|clean|explicit).*?\)""", RegexOption.IGNORE_CASE),
            Regex("""\s*\[.*?(official|video|audio|lyrics|lyric|visualizer|hd|hq|4k|remaster|remix|live|acoustic|version|edit|extended|radio|clean|explicit).*?]""", RegexOption.IGNORE_CASE),
            Regex("""\s*【.*?】"""),
            Regex("""\s*\|.*$"""),
            Regex("""\s*-\s*(official|video|audio|lyrics|lyric|visualizer).*$""", RegexOption.IGNORE_CASE),
            Regex("""\s*\(feat\..*?\)""", RegexOption.IGNORE_CASE),
            Regex("""\s*\(ft\..*?\)""", RegexOption.IGNORE_CASE),
            Regex("""\s*feat\..*$""", RegexOption.IGNORE_CASE),
            Regex("""\s*ft\..*$""", RegexOption.IGNORE_CASE),
            Regex("""\s*\([^)]*\d{4}[^)]*\)""", RegexOption.IGNORE_CASE),
        )

        val artistSeparators = listOf(" & ", " and ", ", ", " x ", " X ", " feat. ", " feat ", " ft. ", " ft ", " featuring ", " with ")
    }
}

@Serializable
private data class PaxsenixSearchResult(
    val id: String,
    val trackName: String = "",
    val artistName: String = "",
    val albumName: String? = null,
    val durationMs: Long? = null,
)

@Serializable
private data class PaxsenixLyricsResponse(
    val type: String? = null,
    val content: List<PaxsenixLyricsContent> = emptyList(),
    val elrc: String? = null,
    val elrcMultiPerson: String? = null,
    val ttmlContent: String? = null,
    val plain: String? = null,
)

@Serializable
private data class PaxsenixLyricsContent(
    val timestamp: Long = 0,
    val endtime: Long = 0,
    val duration: Long = 0,
    val structure: String? = null,
    val text: List<PaxsenixLyricText> = emptyList(),
    val background: Boolean = false,
    val backgroundText: List<PaxsenixLyricText> = emptyList(),
    val oppositeTurn: Boolean = false,
)

@Serializable
private data class PaxsenixLyricText(
    val text: String,
    val timestamp: Long,
    val endtime: Long,
    val duration: Long = 0,
    val part: Boolean = false,
)

@Serializable
private data class AppleMusicSearchResponse(
    val results: AppleMusicResults,
    val resources: AppleMusicResources? = null,
)

@Serializable
private data class AppleMusicResults(
    val songs: AppleMusicSongsResult? = null,
)

@Serializable
private data class AppleMusicSongsResult(
    val data: List<AppleMusicSongData> = emptyList(),
)

@Serializable
private data class AppleMusicSongData(
    val id: String,
)

@Serializable
private data class AppleMusicResources(
    val songs: Map<String, AppleMusicSongDetail>? = null,
)

@Serializable
private data class AppleMusicSongDetail(
    val attributes: AppleMusicSongAttributes,
)

@Serializable
private data class AppleMusicSongAttributes(
    val name: String,
    val artistName: String,
    val albumName: String? = null,
    val durationInMillis: Long? = null,
)

private val paxsenixLineRegex = Regex("""^\[(\d{1,2}:\d{2}[.:]\d{2,3})](?:(v\d+):\s*)?(.*)$""")
private val paxsenixBgRegex = Regex("""^\[bg:\s*(.*)]$""")
private val paxsenixPackedWordRegex = Regex("""<([^:|<>]+):([0-9.]+):([0-9.]+)>""")
private val ttmlPRegex = Regex("""<p\s([^>]*)>(.*?)</p>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
private val ttmlSpanRegex = Regex("""<span\s([^>]*)[^>]*>(.*?)</span>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
private val ttmlOpenSpanRegex = Regex("""<span\b([^>]*)>""", RegexOption.IGNORE_CASE)
private val ttmlSpanTagRegex = Regex("""</?span\b[^>]*>""", RegexOption.IGNORE_CASE)
private val tagRegex = Regex("""<[^>]+>""")
private val appleJson = Json { ignoreUnknownKeys = true; isLenient = true }

internal fun paxsenixLyricsJsonToMlx(jsonText: String, title: String, artist: String): String? {
    val response = appleJson.decodeFromString<PaxsenixLyricsResponse>(jsonText)

    response.ttmlContent?.takeIf { it.isNotBlank() }?.let { ttml ->
        ttmlToMlx(ttml, title, artist)?.let { return it }
    }
    response.elrcMultiPerson?.takeIf { it.isNotBlank() }?.let { elrc ->
        paxsenixElrcToMlx(elrc, title, artist)?.let { return it }
    }
    response.elrc?.takeIf { it.isNotBlank() }?.let { elrc ->
        lrcToMlx(elrc, title, artist)?.let { return it }
    }
    response.plain?.takeIf { it.isNotBlank() }?.let { plain ->
        return plainToMlx(plain, title, artist)
    }
    return contentToMlx(response.content, title, artist)
}

private fun plainToMlx(plain: String, title: String?, artist: String?): String =
    MlxBuilder().meta("Paxsenix").song(title = title, artist = artist).apply {
        plain.lines().forEach { line -> if (line.isNotBlank()) unsyncedLine(line.trim()) }
    }.build()

private fun contentToMlx(content: List<PaxsenixLyricsContent>, title: String, artist: String): String? {
    if (content.isEmpty()) return null
    val builder = MlxBuilder().meta("Paxsenix").song(title = title, artist = artist)
        .agent("v1", com.metrolist.shared.model.AgentType.PERSON)
        .agent("v2", com.metrolist.shared.model.AgentType.PERSON)
    var hasLyrics = false
    var index = 0
    while (index < content.size) {
        val line = content[index]
        val next = content.getOrNull(index + 1)
        val words = line.text.toMlxWords()
        val lineEnd = line.endtime.takeIf { it > line.timestamp }
            ?: (line.timestamp + line.duration).takeIf { it > line.timestamp }
            ?: line.timestamp
        val nextWords = next?.text?.toMlxWords().orEmpty()
        val nextEnd = next?.let {
            it.endtime.takeIf { end -> end > it.timestamp }
                ?: (it.timestamp + it.duration).takeIf { end -> end > it.timestamp }
                ?: it.timestamp
        } ?: 0L
        val nextIsInlineBackground = next != null &&
            !line.background &&
            line.backgroundText.isEmpty() &&
            !next.background &&
            next.backgroundText.isEmpty() &&
            line.structure == next.structure &&
            line.oppositeTurn == next.oppositeTurn &&
            next.timestamp < lineEnd &&
            nextEnd > lineEnd &&
            words.isNotEmpty() &&
            nextWords.isNotEmpty()

        val bgWords = if (nextIsInlineBackground) nextWords else line.backgroundText.toMlxWords()
        val text = words.toPlainText()
        val start = line.timestamp
        val end = maxOf(lineEnd, bgWords.maxOfOrNull { it.endMs } ?: lineEnd)
        val agent = if (line.oppositeTurn) "v2" else "v1"
        when {
            words.isNotEmpty() && end > start -> builder.line(start, end, agent, words, bgWords.takeIf { it.isNotEmpty() })
            text.isNotBlank() && end > start -> builder.line(start, end, text, agent)
            text.isNotBlank() -> builder.line(start, text)
        }
        hasLyrics = hasLyrics || text.isNotBlank() || words.isNotEmpty()
        index += if (nextIsInlineBackground) 2 else 1
    }
    return builder.build().takeIf { hasLyrics }
}

private fun List<PaxsenixLyricText>.toMlxWords(): List<MlxWord> =
    mapIndexedNotNull { index, word ->
        val text = word.text.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
        MlxWord(
            text = text.trimEnd(),
            startMs = word.timestamp,
            endMs = word.endtime,
            hasTrailingSpace = text.endsWith(' ') || (!word.part && index < lastIndex),
        )
    }

private fun List<MlxWord>.toPlainText(): String =
    joinToString("") { word -> word.text + if (word.hasTrailingSpace) " " else "" }.trim()

private fun paxsenixElrcToMlx(elrc: String, title: String, artist: String): String? {
    val lines = elrc.lines().filter { it.isNotBlank() }
    if (lines.isEmpty()) return null
    val builder = MlxBuilder().meta("Paxsenix").song(title = title, artist = artist)
        .agent("v1", com.metrolist.shared.model.AgentType.PERSON)
        .agent("v2", com.metrolist.shared.model.AgentType.PERSON)
    var hasLyrics = false
    var pendingBg: String? = null

    lines.forEach { raw ->
        val trimmed = raw.trim()
        val bgMatch = paxsenixBgRegex.matchEntire(trimmed)
        if (bgMatch != null) {
            pendingBg = bgMatch.groupValues[1]
            return@forEach
        }

        val match = paxsenixLineRegex.matchEntire(trimmed) ?: return@forEach
        val start = MlxParser.tsToMs(match.groupValues[1])
        val agent = match.groupValues[2].takeIf { it.isNotBlank() }
        val content = match.groupValues[3]
        val mainWords = parsePaxsenixWords(content)
        val bgWords = pendingBg?.let { parsePaxsenixWords(it) }
        val text = stripWordMarkers(content).trim()
        val end = listOfNotNull(mainWords.lastOrNull()?.endMs, bgWords?.lastOrNull()?.endMs).maxOrNull()
        if (mainWords.isNotEmpty() && end != null) {
            builder.line(start, end, agent, mainWords, bgWords?.takeIf { it.isNotEmpty() })
        } else if (text.isNotBlank()) {
            builder.line(start, text)
        }
        pendingBg = null
        hasLyrics = true
    }

    return builder.build().takeIf { hasLyrics }
}

private fun parsePaxsenixWords(content: String): List<MlxWord> {
    val timestampMatches = Regex("""<(\d{1,2}:\d{2}[.:]\d{2,3})>""").findAll(content).toList()
    if (timestampMatches.isNotEmpty()) {
        return timestampMatches.mapIndexedNotNull { index, match ->
            val start = MlxParser.tsToMs(match.groupValues[1])
            val segmentStart = match.range.last + 1
            val segmentEnd = timestampMatches.getOrNull(index + 1)?.range?.first ?: content.length
            val raw = content.substring(segmentStart, segmentEnd)
            val text = raw.trimEnd()
            if (text.isBlank()) return@mapIndexedNotNull null
            val end = timestampMatches.getOrNull(index + 1)?.groupValues?.get(1)?.let { MlxParser.tsToMs(it) } ?: (start + 500L)
            MlxWord(text, start, end, raw.endsWith(' '))
        }
    }

    return paxsenixPackedWordRegex.findAll(content).mapNotNull { match ->
        val text = match.groupValues[1]
        val start = (match.groupValues[2].toDoubleOrNull()?.times(1000))?.toLong() ?: return@mapNotNull null
        val end = (match.groupValues[3].toDoubleOrNull()?.times(1000))?.toLong() ?: return@mapNotNull null
        MlxWord(text.trimEnd(), start, end, text.endsWith(' '))
    }.toList()
}

private fun stripWordMarkers(content: String): String =
    content.replace(Regex("""<\d{1,2}:\d{2}[.:]\d{2,3}>"""), "")
        .replace(Regex("""<[^:|<>]+:[0-9.]+:[0-9.]+>"""), "")

private fun ttmlToMlx(ttml: String, title: String, artist: String): String? {
    val builder = MlxBuilder().meta("Paxsenix").song(title = title, artist = artist)
    var hasLyrics = false
    ttmlPRegex.findAll(ttml).forEach { p ->
        val attrs = p.groupValues[1]
        val content = p.groupValues[2]
        val start = attr(attrs, "begin")?.let { parseTtmlTime(it) } ?: return@forEach
        val end = attr(attrs, "end")?.let { parseTtmlTime(it) }
        val (mainContent, backgroundBlocks) = splitTtmlBackgroundBlocks(content)
        val spans = parseTtmlWords(mainContent)
        val backgroundSpans = backgroundBlocks.flatMap { parseTtmlWords(it) }
        val plain = mainContent.replace(tagRegex, "").trim()
        val lineEnd = maxOf(end ?: start, backgroundSpans.maxOfOrNull { it.endMs } ?: (end ?: start))
        when {
            spans.isNotEmpty() && end != null -> builder.line(
                start,
                lineEnd,
                attr(attrs, "agent"),
                spans,
                backgroundSpans.takeIf { it.isNotEmpty() },
            )
            plain.isNotBlank() && end != null -> builder.line(start, lineEnd, plain, attr(attrs, "agent"))
            plain.isNotBlank() -> builder.line(start, plain)
        }
        hasLyrics = hasLyrics || plain.isNotBlank() || spans.isNotEmpty() || backgroundSpans.isNotEmpty()
    }
    return builder.build().takeIf { hasLyrics }
}

private fun parseTtmlWords(content: String): List<MlxWord> {
    val spanMatches = ttmlSpanRegex.findAll(content).toList()
    return spanMatches.mapIndexedNotNull { index, span ->
        val spanAttrs = span.groupValues[1]
        val role = attr(spanAttrs, "role")
        if (role == "x-translation" || role == "x-roman" || role == "x-bg") return@mapIndexedNotNull null

        val rawText = span.groupValues[2].replace(tagRegex, "")
        val text = rawText.trimEnd()
        val wordStart = attr(spanAttrs, "begin")?.let { parseTtmlTime(it) } ?: return@mapIndexedNotNull null
        val wordEnd = attr(spanAttrs, "end")?.let { parseTtmlTime(it) } ?: return@mapIndexedNotNull null
        val nextSpanStart = spanMatches.getOrNull(index + 1)?.range?.first ?: content.length
        val betweenSpans = content.substring(span.range.last + 1, nextSpanStart)
        if (text.isBlank()) {
            null
        } else {
            MlxWord(text, wordStart, wordEnd, rawText.endsWith(' ') || betweenSpans.any { it.isWhitespace() })
        }
    }
}

private fun splitTtmlBackgroundBlocks(content: String): Pair<String, List<String>> {
    val main = StringBuilder()
    val backgroundBlocks = mutableListOf<String>()
    var position = 0

    while (position < content.length) {
        val open = ttmlOpenSpanRegex.find(content, position) ?: break
        val attrs = open.groupValues[1]
        if (attr(attrs, "role") != "x-bg") {
            main.append(content.substring(position, open.range.last + 1))
            position = open.range.last + 1
            continue
        }

        main.append(content.substring(position, open.range.first))
        val close = findMatchingSpanClose(content, open.range.first)
        if (close == null) {
            position = open.range.last + 1
            continue
        }
        backgroundBlocks += content.substring(open.range.last + 1, close.range.first)
        position = close.range.last + 1
    }

    if (position < content.length) main.append(content.substring(position))
    return main.toString() to backgroundBlocks
}

private fun findMatchingSpanClose(content: String, openStart: Int): MatchResult? {
    var depth = 0
    ttmlSpanTagRegex.findAll(content, openStart).forEach { tag ->
        if (tag.value.startsWith("</", ignoreCase = true)) {
            depth--
            if (depth == 0) return tag
        } else {
            depth++
        }
    }
    return null
}

private fun attr(attrs: String, name: String): String? =
    Regex("""(?:^|\s)$name="([^"]+)""", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.get(1)
        ?: Regex("""(?:^|\s)ttm:$name="([^"]+)""", RegexOption.IGNORE_CASE).find(attrs)?.groupValues?.get(1)

private fun parseTtmlTime(value: String): Long {
    val normalized = value.removeSuffix("s")
    if (":" !in normalized) return ((normalized.toDoubleOrNull() ?: 0.0) * 1000).toLong()
    val parts = normalized.split(":")
    val seconds = when (parts.size) {
        3 -> (parts[0].toDoubleOrNull() ?: 0.0) * 3600 + (parts[1].toDoubleOrNull() ?: 0.0) * 60 + (parts[2].toDoubleOrNull() ?: 0.0)
        2 -> (parts[0].toDoubleOrNull() ?: 0.0) * 60 + (parts[1].toDoubleOrNull() ?: 0.0)
        else -> 0.0
    }
    return (seconds * 1000).toLong()
}
