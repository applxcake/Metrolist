package com.metrolist.shared.api.lyrics

import com.metrolist.shared.state.GlobalYouTube
import kotlinx.coroutines.CancellationException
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
        runCatchingNonCancellation {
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
            runCatchingNonCancellation {
                val playerResponse = youtubeLyricsApi.player(videoId)
                playerResponse["captions"]
                    ?.jsonObject
                    ?.get("playerCaptionsTracklistRenderer")
                    ?.jsonObject
                    ?.get("captionTracks")
                    ?.jsonArray
                    .orEmpty()
            }.getOrNull()
                .orEmpty()

        val sortedTracks =
            captionTracks.sortedBy { trackElement ->
                val trackObj = trackElement.jsonObject
                val kind = trackObj["kind"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val vssId = trackObj["vssId"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val isAsr = kind.equals("asr", ignoreCase = true) || vssId.startsWith("a.", ignoreCase = true)
                if (isAsr) 1 else 0
            }

        for (trackElement in sortedTracks) {
            val trackObj = trackElement.jsonObject
            val baseUrl = trackObj["baseUrl"]?.jsonPrimitive?.contentOrNull ?: continue
            val cues = parseCaptionTrackUrl(baseUrl)
            if (!cues.isNullOrEmpty()) {
                tracks.add(cues)
            }
        }

        val defaultCues =
            runCatchingNonCancellation {
                youtubeLyricsApi.transcript(videoId)
            }.getOrNull()

        if (!defaultCues.isNullOrEmpty()) {
            tracks.add(defaultCues)
        }

        return tracks
    }

    private suspend fun parseCaptionTrackUrl(baseUrl: String): List<YouTubeTranscriptCue>? =
        runCatchingNonCancellation {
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
                val segs = obj["segs"]?.jsonArray
                if (segs.isNullOrEmpty()) return@mapNotNull null

                val hasWordOffsets =
                    segs.size > 1 &&
                        segs.any {
                            (
                                it.jsonObject["tOffsetMs"]
                                    ?.jsonPrimitive
                                    ?.contentOrNull
                                    ?.toLongOrNull() ?: 0L
                            ) > 0L
                        }

                val words = if (hasWordOffsets) mutableListOf<YouTubeTranscriptWord>() else null
                val textBuilder = StringBuilder()

                for (segElement in segs) {
                    val segObj = segElement.jsonObject
                    val segUtf8 = segObj["utf8"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    textBuilder.append(segUtf8)

                    if (words != null) {
                        val tOffsetMs = segObj["tOffsetMs"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0L
                        val wordStartMs = startMs + tOffsetMs
                        val cleanSeg = segUtf8.replace('\n', ' ').trim()
                        if (cleanSeg.isNotBlank() && cleanSeg != "♪" && cleanSeg != "♫") {
                            val splitWords = cleanSeg.split(whitespaceRegex).filter { it.isNotBlank() }
                            if (splitWords.isNotEmpty()) {
                                splitWords.forEach { w ->
                                    words.add(
                                        YouTubeTranscriptWord(
                                            text = w,
                                            startMs = wordStartMs,
                                            durationMs = 0L,
                                        ),
                                    )
                                }
                            }
                        }
                    }
                }

                val text =
                    textBuilder
                        .toString()
                        .replace('\n', ' ')
                        .trim('♪')
                        .trim()
                        .takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null

                YouTubeTranscriptCue(
                    text = text,
                    startMs = startMs,
                    durationMs = durationMs,
                    words = words?.takeIf { it.isNotEmpty() },
                )
            }
        }.getOrNull()

    private val whitespaceRegex = Regex("""\s+""")

    private suspend fun getInnertubeTranscriptLyrics(videoId: String): String? =
        runCatchingNonCancellation {
            val cues = youtubeLyricsApi.transcript(videoId)
            buildMlxFromCues(videoId, cues)
        }.getOrNull()

    private suspend fun getCaptionTrackLyrics(videoId: String): String? =
        runCatchingNonCancellation {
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
                    ?.contentOrNull ?: return@runCatchingNonCancellation null

            val cues = parseCaptionTrackUrl(baseUrl) ?: return@runCatchingNonCancellation null
            buildMlxFromCues(videoId, cues)
        }.getOrNull()

    private fun buildMlxFromCues(
        videoId: String,
        cues: List<YouTubeTranscriptCue>,
    ): String? {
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

    private inline fun <T> runCatchingNonCancellation(block: () -> T): Result<T> =
        runCatching(block).onFailure { error ->
            if (error is CancellationException) throw error
        }
}
