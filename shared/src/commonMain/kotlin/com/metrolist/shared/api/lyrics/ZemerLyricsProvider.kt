/*
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.api.lyrics

import com.metrolist.shared.network.HttpFailureLog
import com.metrolist.shared.network.sharedHttpTransportHandlesFailures
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.prepareGet
import io.ktor.client.request.preparePost
import io.ktor.client.request.setBody
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLProtocol
import io.ktor.http.Url
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.roundToLong
import kotlin.time.Duration.Companion.milliseconds

/**
 * Zemer: lyrics for Jewish music, matched by YouTube videoId (exact identity, no title search).
 * The Zemer server returns pointers to the public sources carrying this track's lyrics (plus inline
 * text for content it hosts itself); the client fetches each pointer directly. 404 = Zemer has nothing.
 */
class ZemerLyricsProvider(
    httpClient: HttpClient,
) {
    private val httpClient =
        HttpClient(httpClient.engine) {
            install(HttpFailureLog) {
                transportHandledByEngine = sharedHttpTransportHandlesFailures
                expectedStatusCodes = setOf(HttpStatusCode.NotFound.value)
            }
            expectSuccess = false
            followRedirects = false
        }
    private val baseUrl = "https://search.zemer.io"

    private companion object {
        /** Budget per source pointer, so one slow host cannot consume the whole provider timeout. */
        const val SOURCE_TIMEOUT_MS = 3_000L
        const val MAX_RESOLVE_BYTES = 256 * 1024
        const val MAX_SOURCE_BYTES = 2 * 1024 * 1024
    }

    suspend fun getLyrics(
        videoId: String,
        title: String?,
        artist: String?,
    ): String? {
        val resolved = resolve(videoId)
        var failure: Exception? = null
        val lyrics =
            resolved?.sources?.sortedBy { zemerSourceRank(it.type) }?.firstNotNullOfOrNull { source ->
                try {
                    val body =
                        withTimeoutOrNull(SOURCE_TIMEOUT_MS.milliseconds) { fetchBody(source) to true }
                            ?: error("Lyrics source timed out")
                    body.first?.takeIf(::zemerHasBody)?.let { zemerBodyToMlx(it, title, artist, videoId) }
                } catch (error: CancellationException) {
                    throw error
                } catch (error: Exception) {
                    failure = error
                    null
                }
            }
        if (lyrics == null) failure?.let { throw it }
        return lyrics
    }

    @Serializable
    internal data class ZemerSource(
        val type: String,
        val url: String? = null,
        val songId: Long? = null,
        val feedUrl: String? = null,
        val trackId: Long? = null,
        val plain: String? = null,
        val syncedLrc: String? = null,
        val synced: Boolean = false,
    )

    @Serializable
    internal data class ZemerResolved(
        val videoId: String,
        val lang: String? = null,
        val verified: Boolean = false,
        val hasSynced: Boolean = false,
        val sources: List<ZemerSource> = emptyList(),
    )

    private suspend fun resolve(videoId: String): ZemerResolved? {
        val response =
            httpClient.prepareGet("$baseUrl/lyrics/resolve") {
                expectMissingLyrics()
                parameter("videoId", videoId)
                header(HttpHeaders.Accept, "application/json")
            }
        val body = response.readLyricsText(MAX_RESOLVE_BYTES) ?: return null
        return zemerJson.decodeFromString(ZemerResolved.serializer(), body)
    }

    private suspend fun fetchBody(source: ZemerSource): String? =
        when (source.type) {
            "jkaraoke" -> {
                source.feedUrl?.let { fetchText(source.type, it) }?.let { page -> source.songId?.let { jkaraokeLrc(page, it) } }
            }

            "lrclib" -> {
                source.trackId?.let { fetchText(source.type, "https://lrclib.net/api/get/$it") }?.let(::lrclibBody)
            }

            "jyrics" -> {
                source.url?.let { fetchText(source.type, it) }?.let(::parseJyrics)
            }

            "shironet" -> {
                source.url?.let { fetchText(source.type, it) }?.let(::parseShironet)
            }

            "zingmusic" -> {
                source.trackId?.let { zingLyricsHtml(it) }?.let(::zingToPlain)
            }

            "tab4u" -> {
                source.url?.let { fetchText(source.type, it) }?.let(::parseTab4u)
            }

            "zemirotdb" -> {
                source.url?.let { fetchText(source.type, it) }?.let(::parseZemirotDb)
            }

            "booklet", "manual", "canonical", "community" -> {
                source.syncedLrc?.takeIf { it.isNotBlank() } ?: source.plain?.takeIf { it.isNotBlank() }
            }

            else -> {
                null
            }
        }

    private suspend fun fetchText(
        sourceType: String,
        url: String,
    ): String? {
        if (!isAllowedZemerSourceUrl(sourceType, url)) return null
        val response =
            httpClient.prepareGet(url) {
                expectMissingLyrics()
                header(HttpHeaders.Accept, "text/html,application/json")
            }
        return response.readLyricsText(MAX_SOURCE_BYTES)
    }

    private suspend fun zingLyricsHtml(trackId: Long): String? {
        val response =
            httpClient.preparePost("https://jewishmusic.fm:8443/graphql") {
                expectMissingLyrics()
                header(HttpHeaders.ContentType, "application/json")
                setBody("""{"query":"{ track(where:{id:$trackId}){ heLyrics enLyrics } }"}""")
            }
        val body = response.readLyricsText(MAX_RESOLVE_BYTES) ?: return null
        val track =
            try {
                zemerJson
                    .parseToJsonElement(body)
                    .jsonObject["data"]
                    ?.jsonObject
                    ?.get("track")
                    ?.jsonObject
            } catch (error: Exception) {
                throw error
            } ?: return null
        return track["heLyrics"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: track["enLyrics"]?.jsonPrimitive?.contentOrNull
    }
}

private val zemerJson =
    Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

internal fun isAllowedZemerSourceUrl(
    sourceType: String,
    value: String,
): Boolean {
    val url = runCatching { Url(value) }.getOrNull() ?: return false
    if (url.protocol != URLProtocol.HTTPS || url.port != 443 || url.user != null || url.password != null) return false
    val allowedHosts =
        when (sourceType) {
            "jkaraoke" -> setOf("jkaraoke.com", "www.jkaraoke.com")
            "lrclib" -> setOf("lrclib.net")
            "jyrics" -> setOf("jyrics.com", "www.jyrics.com")
            "shironet" -> setOf("shironet.mako.co.il")
            "tab4u" -> setOf("tab4u.com", "www.tab4u.com")
            "zemirotdb" -> setOf("zemirotdatabase.org", "www.zemirotdatabase.org")
            else -> emptySet()
        }
    return url.host.lowercase() in allowedHosts
}

internal fun zemerSourceRank(type: String): Int =
    when (type) {
        "jkaraoke" -> 0
        "lrclib", "jyrics", "shironet", "zingmusic", "tab4u", "zemirotdb" -> 1
        "booklet", "manual" -> 2
        "canonical", "community" -> 3
        else -> 9
    }

internal fun zemerHasBody(text: String): Boolean = text.lineSequence().count { it.isNotBlank() } >= 4

private val LRC_TIMESTAMP = Regex("""\[\d{1,2}:\d{2}\.\d{2,3}\]""")

/** Raw body (synced LRC or plain text) to an MLX document. */
internal fun zemerBodyToMlx(
    body: String,
    title: String?,
    artist: String?,
    videoId: String?,
): String? =
    if (LRC_TIMESTAMP.containsMatchIn(body)) {
        lrcToMlx(body, title, artist)
    } else {
        val builder = MlxBuilder().meta("Zemer").song(title = title, artist = artist, youtubeId = videoId)
        var hasAny = false
        for (line in body.lines()) {
            val trimmed = line.trim()
            if (trimmed.isNotBlank()) {
                builder.unsyncedLine(trimmed)
                hasAny = true
            }
        }
        if (hasAny) builder.build() else null
    }

@Serializable
internal data class ZemerFeedLine(
    val start: Double? = null,
    val text: String? = null,
)

@Serializable
internal data class ZemerFeedSong(
    val id: Long,
    val duration: Int? = null,
    val lyrics: List<ZemerFeedLine> = emptyList(),
)

@Serializable
internal data class ZemerFeedPage(
    val data: List<ZemerFeedSong> = emptyList(),
)

internal fun jkaraokeLrc(
    pageJson: String,
    songId: Long,
): String? {
    val song =
        try {
            zemerJson.decodeFromString(ZemerFeedPage.serializer(), pageJson)
        } catch (_: Exception) {
            null
        }?.data?.firstOrNull { it.id == songId } ?: return null
    val lines = song.lyrics.filter { it.start != null && !it.text.isNullOrBlank() }
    if (lines.size < 4) return null
    for (k in 1 until lines.size) if (lines[k].start!! + 0.01 < lines[k - 1].start!!) return null
    val duration = song.duration
    if (lines.first().start!! < 0 || (duration != null && duration > 0 && lines.last().start!! > duration + 2)) return null
    return lines.joinToString("\n") { "[${lrcTime(it.start!!)}]${it.text!!.trim()}" }
}

private fun lrcTime(seconds: Double): String {
    val totalMs = (seconds * 1000).roundToLong()
    val minutes = totalMs / 60_000
    val secs = (totalMs % 60_000) / 1_000
    val hundredths = (totalMs % 1_000) / 10
    return "${minutes.toString().padStart(2, '0')}:${secs.toString().padStart(2, '0')}.${hundredths.toString().padStart(2, '0')}"
}

internal fun lrclibBody(body: String): String? =
    try {
        zemerJson.decodeFromString(LrcLibResponse.serializer(), body)
    } catch (_: Exception) {
        null
    }?.takeUnless { it.instrumental }
        ?.let { track -> track.syncedLyrics?.takeIf { it.isNotBlank() } ?: track.plainLyrics?.takeIf { it.isNotBlank() } }

private val NUMERIC_ENTITY = Regex("""&#(\d+);""")
private val TAG = Regex("""<[^>]+>""")
private val BR = Regex("""<br\s*/?>""", RegexOption.IGNORE_CASE)
private val SPACES = Regex("""[ \t ]+""")

private fun unescape(s: String): String =
    s
        .replace("&#8217;", "'")
        .replace("&rsquo;", "'")
        .replace("&#8211;", "–")
        .replace("&ndash;", "–")
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#039;", "'")
        .replace("&nbsp;", " ")
        .replace(NUMERIC_ENTITY) { m ->
            m.groupValues[1]
                .toInt()
                .toChar()
                .toString()
        }

private fun tidy(lines: List<String>): String {
    val out = ArrayList<String>()
    for (raw in lines) {
        val line = raw.replace(SPACES, " ").trim()
        if (line.isNotEmpty() || (out.isNotEmpty() && out.last().isNotEmpty())) out.add(line)
    }
    while (out.isNotEmpty() && out.last().isEmpty()) out.removeAt(out.size - 1)
    while (out.isNotEmpty() && out.first().isEmpty()) out.removeAt(0)
    return out.joinToString("\n")
}

private val JYRICS_CUT = Regex("""<ul[^>]*class="[^"]*related-list|<h\d[^>]*>\s*Other Songs from""", RegexOption.IGNORE_CASE)
private val JYRICS_SCRIPT = Regex("""<script[\s\S]*?</script>|<style[\s\S]*?</style>|<!--[\s\S]*?-->""")
private val JYRICS_NAV = Regex("""^(Print|SHARE|Added by|admin)$""", RegexOption.IGNORE_CASE)
private val LABEL =
    Regex(
        """^\(?\s*(verse|chorus|bridge|intro|outro|pre-?chorus|hook|refrain|interlude|פזמון|בית|גשר|מעבר|סיום|פתיחה)\s*[\d\w]*\s*:?\s*\)?$""",
        RegexOption.IGNORE_CASE,
    )
private val CREDIT =
    Regex(
        """^\(?\s*(composed|arranged|written|lyrics|words|music|produced|recorded|later recorded|originally|from the album|album)\b[^\n]*\bby\b|^\(?\s*(composed|arranged|recorded)\b|^(מילים|לחן|עיבוד|הפקה)\s*:""",
        RegexOption.IGNORE_CASE,
    )

internal fun parseJyrics(html: String): String? {
    var article = Regex("""<article[\s\S]*?</article>""").find(html)?.value ?: html
    JYRICS_CUT.find(article)?.let { article = article.substring(0, it.range.first) }
    val text =
        unescape(
            article
                .replace(JYRICS_SCRIPT, "")
                .replace(BR, "\n")
                .replace(Regex("""</p>\s*""", RegexOption.IGNORE_CASE), "\n\n")
                .replace(Regex("""</(div|h\d|li)>\s*""", RegexOption.IGNORE_CASE), "\n")
                .replace(TAG, ""),
        )
    val lines = text.split("\n").map { it.replace(SPACES, " ").trim() }
    val marker = lines.indexOfFirst { it.equals("LYRIC", ignoreCase = true) }
    val body =
        lines
            .subList(if (marker >= 0) marker + 1 else 0, lines.size)
            .filterNot { JYRICS_NAV.matches(it) }
            .toMutableList()
    while (body.isNotEmpty() && body.first().isEmpty()) body.removeAt(0)
    if (body.isNotEmpty()) body.removeAt(0)
    return tidy(body.filterNot { LABEL.matches(it) || CREDIT.containsMatchIn(it) }).ifBlank { null }
}

internal fun parseShironet(html: String): String? {
    val span =
        Regex("""<span[^>]*class="artist_lyrics_text"[^>]*>([\s\S]*?)</span>""")
            .find(html)
            ?.groupValues
            ?.get(1) ?: return null
    val text = unescape(span.replace(BR, "\n").replace(TAG, ""))
    return tidy(text.split("\n").filterNot { LABEL.matches(it.trim()) }).ifBlank { null }
}

internal fun zingToPlain(html: String): String? {
    val text =
        unescape(
            html
                .replace(BR, "\n")
                .replace(Regex("""</(p|div|pre|li|h\d)>""", RegexOption.IGNORE_CASE), "\n")
                .replace(TAG, "")
                .replace("&lt;", "<")
                .replace("&gt;", ">"),
        )
    return tidy(
        text.split("\n").filterNot {
            val line = it.trim()
            Regex("""^\[[^\]]*\]$""").matches(line) ||
                Regex("""^\((?:verse|chorus|bridge|intro|outro|פזמון|בית|מעבר|גשר)\b[^)]*\)$""", RegexOption.IGNORE_CASE).matches(line)
        },
    ).ifBlank { null }
}

internal fun parseTab4u(html: String): String? {
    val lines = ArrayList<String>()
    for (m in Regex("""<td class="song[^"]*"[^>]*>([\s\S]*?)</td>""").findAll(html)) {
        val t = unescape(m.groupValues[1].replace(TAG, "")).replace(SPACES, " ").trim()
        if (t.isEmpty() || !t.contains(Regex("""[א-ת]"""))) continue
        lines.add(t)
    }
    return tidy(lines).ifBlank { null }
}

internal fun parseZemirotDb(html: String): String? {
    val div =
        Regex("""<div id=['"]hebrew['"][^>]*>([\s\S]*?)</div>""")
            .find(html)
            ?.groupValues
            ?.get(1) ?: return null
    val text =
        unescape(
            div
                .replace(BR, "\n")
                .replace(Regex("""</p>\s*""", RegexOption.IGNORE_CASE), "\n\n")
                .replace(TAG, ""),
        )
    return tidy(text.split("\n")).ifBlank { null }
}
