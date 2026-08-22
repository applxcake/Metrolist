package com.metrolist.shared.api.lyrics

import com.metrolist.shared.state.GlobalYouTube
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Provider for fetching lyrics from YouTube subtitles/captions.
 */
class YouTubeSubtitleLyricsProvider(
    private val youtubeLyricsApi: YouTubeLyricsApi,
) {
    val name: String = "YouTube Subtitle"

    /**
     * Get lyrics from YouTube subtitle/transcript for a given video ID.
     */
    suspend fun getLyrics(videoId: String): Result<String> =
        runCatching {
            getCaptionTrackLyrics(videoId)
                ?: getInnertubeTranscriptLyrics(videoId)
                ?: error("No transcript lyrics returned")
        }

    /**
     * Fetches all available subtitle/transcript cue tracks for [videoId] across all languages
     * (both human-written and ASR auto-generated).
     *
     * Used by the MV lyrics retimer to try all language tracks and pick the one matching the lyrics.
     */
    suspend fun getAllTranscriptCueTracks(videoId: String): List<List<YouTubeTranscriptCue>> {
        val tracks = mutableListOf<List<YouTubeTranscriptCue>>()

        val captionTracks =
            runCatching {
                val playerResponse = youtubeLyricsApi.player(videoId)
                playerResponse["captions"]
                    ?.jsonObject
                    ?.get("playerCaptionsTracklistRenderer")
                    ?.jsonObject
                    ?.get("captionTracks")
                    ?.jsonArray
                    .orEmpty()
            }.onFailure {
                println("[LyricsRetimer] YouTubeSubtitleLyricsProvider: player captions endpoint failed for $videoId: ${it.message}")
            }.getOrNull().orEmpty()

        println("[LyricsRetimer] YouTubeSubtitleLyricsProvider: player response has ${captionTracks.size} caption track(s) for $videoId")

        for (trackElement in captionTracks) {
            val trackObj = trackElement.jsonObject
            val lang = trackObj["languageCode"]?.jsonPrimitive?.contentOrNull ?: "unknown"
            val baseUrl = trackObj["baseUrl"]?.jsonPrimitive?.contentOrNull ?: continue
            val cues = parseCaptionTrackUrl(baseUrl)
            if (!cues.isNullOrEmpty()) {
                println("[LyricsRetimer] YouTubeSubtitleLyricsProvider: parsed caption track '$lang' (${cues.size} cues)")
                tracks.add(cues)
            } else {
                println("[LyricsRetimer] YouTubeSubtitleLyricsProvider: caption track '$lang' was empty or failed to parse")
            }
        }

        val defaultCues = runCatching {
            youtubeLyricsApi.transcript(videoId)
        }.onFailure {
            println("[LyricsRetimer] YouTubeSubtitleLyricsProvider: transcript endpoint failed for $videoId: ${it.message}")
        }.getOrNull()

        if (!defaultCues.isNullOrEmpty()) {
            println("[LyricsRetimer] YouTubeSubtitleLyricsProvider: default transcript returned ${defaultCues.size} cues")
            tracks.add(defaultCues)
        }

        return tracks
    }

    private suspend fun parseCaptionTrackUrl(baseUrl: String): List<YouTubeTranscriptCue>? =
        runCatching {
            val captionUrl =
                if (Regex("[?&]fmt=").containsMatchIn(baseUrl)) {
                    baseUrl.replace(Regex("([?&])fmt=[^&]*"), "$1fmt=json3")
                } else {
                    "$baseUrl&fmt=json3"
                }
            val captions = youtubeLyricsApi.getText(captionUrl)
            val response =
                kotlinx.serialization.json.Json
                    .parseToJsonElement(captions)
                    .jsonObject
            val events = response["events"]?.jsonArray.orEmpty()
            events.mapNotNull { event ->
                val obj = event.jsonObject
                val startMs = obj["tStartMs"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: return@mapNotNull null
                val durationMs = obj["dDurationMs"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
                val text =
                    obj["segs"]
                        ?.jsonArray
                        ?.joinToString("") { segment ->
                            segment.jsonObject["utf8"]
                                ?.jsonPrimitive
                                ?.contentOrNull
                                .orEmpty()
                        }?.replace('\n', ' ')
                        ?.trim('♪')
                        ?.trim()
                        ?.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null

                YouTubeTranscriptCue(
                    text = text,
                    startMs = startMs,
                    durationMs = durationMs,
                )
            }
        }.getOrNull()

    private suspend fun getInnertubeTranscriptLyrics(videoId: String): String? =
        runCatching {
            val cues = youtubeLyricsApi.transcript(videoId)
            buildMlxFromCues(videoId, cues)
        }.getOrNull()

    private suspend fun getCaptionTrackLyrics(videoId: String): String? =
        runCatching {
            val playerResponse = youtubeLyricsApi.player(videoId)
            val captionTracks =
                playerResponse["captions"]
                    ?.jsonObject
                    ?.get("playerCaptionsTracklistRenderer")
                    ?.jsonObject
                    ?.get("captionTracks")
                    ?.jsonArray
                    .orEmpty()
            val preferredLang = GlobalYouTube.innerTube.locale.hl
            // Prioritize: 1. manual in preferred language, 2. manual in any language, 3. ASR in preferred language, 4. any
            val track =
                captionTracks.firstOrNull { track ->
                    track.jsonObject["languageCode"]
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?.startsWith(preferredLang) == true &&
                        track.jsonObject["kind"]?.jsonPrimitive?.contentOrNull != "asr"
                } ?: captionTracks.firstOrNull { track ->
                    track.jsonObject["kind"]?.jsonPrimitive?.contentOrNull != "asr"
                } ?: captionTracks.firstOrNull { track ->
                    track.jsonObject["languageCode"]
                        ?.jsonPrimitive
                        ?.contentOrNull
                        ?.startsWith(preferredLang) == true
                } ?: captionTracks.firstOrNull()

            val baseUrl =
                track
                    ?.jsonObject
                    ?.get("baseUrl")
                    ?.jsonPrimitive
                    ?.contentOrNull ?: return@runCatching null

            val cues = parseCaptionTrackUrl(baseUrl) ?: return@runCatching null
            buildMlxFromCues(videoId, cues)
        }.getOrNull()

    private fun buildMlxFromCues(videoId: String, cues: List<YouTubeTranscriptCue>): String? {
        val builder =
            MlxBuilder()
                .meta(source = name)
                .song(youtubeId = videoId)
        var hasLyrics = false
        cues.forEach { cue ->
            if (cue.durationMs > 0L) {
                builder.line(cue.startMs, cue.startMs + cue.durationMs, cue.text)
            } else {
                builder.line(cue.startMs, cue.text)
            }
            hasLyrics = true
        }
        return builder.build().takeIf { hasLyrics }
    }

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
