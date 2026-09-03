package com.metrolist.shared.utils

import com.metrolist.innertubex.utils.YouTubeUrlParser
import io.ktor.http.Url

private val youtubeVideoId = Regex("^[A-Za-z0-9_-]{11}$")

fun parseYouTubeUrl(value: String): YouTubeUrlParser.ParsedUrl? {
    val text = value.trim()
    YouTubeUrlParser.parse(text)?.let { return it }

    val url =
        runCatching {
            Url(if (text.contains("://")) text else "https://$text")
        }.getOrNull() ?: return null
    val host = url.host.lowercase().removeSuffix(".")
    val id =
        when {
            host == "youtu.be" -> {
                url.encodedPath.trim('/').substringBefore('/')
            }

            host == "youtube.com" || host.endsWith(".youtube.com") -> {
                when {
                    url.encodedPath == "/watch" -> url.parameters["v"]
                    url.encodedPath.startsWith("/shorts/") -> url.encodedPath.removePrefix("/shorts/").substringBefore('/')
                    url.encodedPath.startsWith("/live/") -> url.encodedPath.removePrefix("/live/").substringBefore('/')
                    url.encodedPath.startsWith("/embed/") -> url.encodedPath.removePrefix("/embed/").substringBefore('/')
                    else -> null
                }
            }

            else -> {
                null
            }
        }
    return id?.takeIf(youtubeVideoId::matches)?.let { YouTubeUrlParser.ParsedUrl.Video(it) }
}
