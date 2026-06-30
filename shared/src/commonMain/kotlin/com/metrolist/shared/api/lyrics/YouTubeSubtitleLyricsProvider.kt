package com.metrolist.shared.api.lyrics

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.models.YouTubeClient
import com.metrolist.shared.api.innertube.models.response.GetTranscriptResponse
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Provider for fetching lyrics from YouTube subtitles/captions.
 */
class YouTubeSubtitleLyricsProvider(
    private val innerTube: InnerTube,
) {
    val name: String = "YouTube Subtitle"

    /**
     * Get lyrics from YouTube subtitle/transcript for a given video ID.
     */
    suspend fun getLyrics(videoId: String): Result<String> = runCatching {
        getInnertubeTranscriptLyrics(videoId)
            ?: getCaptionTrackLyrics(videoId)
            ?: error("No transcript lyrics returned")
    }

    private suspend fun getInnertubeTranscriptLyrics(videoId: String): String? = runCatching {
        val response = innerTube.getTranscript(YouTubeClient.WEB, videoId).body<GetTranscriptResponse>()
        val cueGroups = response.actions
            ?.firstOrNull()
            ?.updateEngagementPanelAction
            ?.content
            ?.transcriptRenderer
            ?.body
            ?.transcriptBodyRenderer
            ?.cueGroups
            .orEmpty()

        val builder = MlxBuilder()
            .meta(source = name)
            .song(youtubeId = videoId)

        var hasLyrics = false
        cueGroups.forEach { group ->
            val cue = group.transcriptCueGroupRenderer?.cues?.firstOrNull()?.transcriptCueRenderer ?: return@forEach
            val text = cue.cue?.simpleText
                ?.trim('♪')
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: return@forEach
            val startMs = cue.startOffsetMs ?: return@forEach
            val durationMs = cue.durationMs ?: 0L
            if (durationMs > 0L) {
                builder.line(startMs, startMs + durationMs, text)
            } else {
                builder.line(startMs, text)
            }
            hasLyrics = true
        }

        builder.build().takeIf { hasLyrics }
    }.getOrNull()

    private suspend fun getCaptionTrackLyrics(videoId: String): String? = runCatching {
        val playerResponse = innerTube.player(YouTubeClient.WEB, videoId).body<kotlinx.serialization.json.JsonObject>()
        val captionTracks = playerResponse["captions"]
            ?.jsonObject?.get("playerCaptionsTracklistRenderer")
            ?.jsonObject?.get("captionTracks")
            ?.jsonArray
            .orEmpty()
        val track = captionTracks.firstOrNull { track ->
            track.jsonObject["languageCode"]?.jsonPrimitive?.contentOrNull?.startsWith("en") == true &&
                track.jsonObject["kind"]?.jsonPrimitive?.contentOrNull != "asr"
        } ?: captionTracks.firstOrNull { track ->
            track.jsonObject["languageCode"]?.jsonPrimitive?.contentOrNull?.startsWith("en") == true
        } ?: captionTracks.firstOrNull()

        val baseUrl = track?.jsonObject?.get("baseUrl")?.jsonPrimitive?.contentOrNull ?: return@runCatching null
        val captionUrl = if (Regex("[?&]fmt=").containsMatchIn(baseUrl)) {
            baseUrl.replace(Regex("([?&])fmt=[^&]*"), "\$1fmt=json3")
        } else {
            "$baseUrl&fmt=json3"
        }
        val captions = innerTube.httpClient.get(captionUrl).bodyAsText()
        val response = kotlinx.serialization.json.Json.parseToJsonElement(captions).jsonObject
        val events = response["events"]?.jsonArray.orEmpty()
        val builder = MlxBuilder()
            .meta(source = name)
            .song(youtubeId = videoId)
        var hasLyrics = false

        events.forEach { event ->
            val obj = event.jsonObject
            val startMs = obj["tStartMs"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: return@forEach
            val durationMs = obj["dDurationMs"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
            val text = obj["segs"]?.jsonArray
                ?.joinToString("") { segment -> segment.jsonObject["utf8"]?.jsonPrimitive?.contentOrNull.orEmpty() }
                ?.replace('\n', ' ')
                ?.trim('♪')
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: return@forEach

            if (durationMs > 0L) {
                builder.line(startMs, startMs + durationMs, text)
            } else {
                builder.line(startMs, text)
            }
            hasLyrics = true
        }

        builder.build().takeIf { hasLyrics }
    }.getOrNull()

    /**
     * Search for lyrics by title and artist using YouTube search.
     */
    suspend fun searchAndFetch(
        videoId: String,
        title: String,
        artist: String,
        duration: Long? = null,
    ): Result<String> = getLyrics(videoId)
}
