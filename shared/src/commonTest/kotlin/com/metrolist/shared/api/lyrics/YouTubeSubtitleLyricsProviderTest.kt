package com.metrolist.shared.api.lyrics

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class YouTubeSubtitleLyricsProviderTest {
    @Test
    fun captionTracksAndCueTextAreBounded() =
        runBlocking {
            var captionFetches = 0
            val api =
                object : YouTubeLyricsApi {
                    override suspend fun watchNext(videoId: String) = JsonObject(emptyMap())

                    override suspend fun browse(browseId: String) = JsonObject(emptyMap())

                    override suspend fun player(videoId: String) =
                        Json
                            .parseToJsonElement(
                                """{"captions":{"playerCaptionsTracklistRenderer":{"captionTracks":[${(1..10).joinToString {
                                    "{\"baseUrl\":\"https://www.youtube.com/api/timedtext?id=$it\"}"
                                }}]}}}""",
                            ).jsonObject

                    override suspend fun transcript(videoId: String) = emptyList<YouTubeTranscriptCue>()

                    override suspend fun getText(url: String): String {
                        captionFetches++
                        return """{"events":[{"tStartMs":0,"segs":[{"utf8":"${"x".repeat(4_097)}"}]}]}"""
                    }
                }

            val tracks = YouTubeSubtitleLyricsProvider(api).getAllTranscriptCueTracks("video")

            assertEquals(8, captionFetches)
            assertTrue(tracks.isEmpty())
        }
}
