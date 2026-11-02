package com.metrolist.shared.api.lyrics

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class YouTubeSubtitleLyricsProviderTest {
    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun cueTracksOverlapWithBoundedConcurrencyAndKeepOrderDespiteFailures() =
        runTest {
            var active = 0
            var peak = 0
            val completed = mutableListOf<Int>()
            val api =
                object : YouTubeLyricsApi {
                    override suspend fun watchNext(videoId: String) = JsonObject(emptyMap())

                    override suspend fun browse(browseId: String) = JsonObject(emptyMap())

                    override suspend fun player(videoId: String): JsonObject {
                        delay(100)
                        return Json
                            .parseToJsonElement(
                                """{"captions":{"playerCaptionsTracklistRenderer":{"captionTracks":[${(1..8).joinToString {
                                    "{\"baseUrl\":\"https://www.youtube.com/api/timedtext?id=$it\",\"kind\":\"${if (it == 1) "asr" else ""}\"}"
                                }}]}}}""",
                            ).jsonObject
                    }

                    suspend fun fetch(id: Int) {
                        active++
                        peak = maxOf(peak, active)
                        try {
                            delay(if (id == 0) 1_000 else (10 - id) * 100L)
                            if (id == 3) error("Unavailable caption")
                            completed += id
                        } finally {
                            active--
                        }
                    }

                    override suspend fun transcript(videoId: String): List<YouTubeTranscriptCue> {
                        fetch(0)
                        return listOf(YouTubeTranscriptCue("default", 0, 1_000))
                    }

                    override suspend fun getText(url: String): String {
                        val id = url.substringAfter("id=").substringBefore('&').toInt()
                        fetch(id)
                        return """{"events":[{"tStartMs":0,"dDurationMs":1000,"segs":[{"utf8":"$id"}]}]}"""
                    }
                }
            val provider = YouTubeSubtitleLyricsProvider(api)
            val tracks = provider.getAllTranscriptCueTracks("video")
            assertEquals(listOf("2", "4", "5", "6", "7", "8", "1", "default"), tracks.map { it.single().text })
            assertEquals(4, peak)
            assertEquals(2_300L, testScheduler.currentTime)
            assertEquals(4, completed.first())
            assertEquals(0, active)

            completed.clear()
            val cancelled = async { provider.getAllTranscriptCueTracks("another-video") }
            advanceTimeBy(100)
            runCurrent()
            assertEquals(4, active)
            cancelled.cancel()
            cancelled.join()
            assertEquals(0, active)
            assertTrue(completed.isEmpty())
        }

    @Test
    fun emptyTranscriptsAreMissesButFailedRequestsCanRetry() =
        runBlocking {
            var fail = false
            val api =
                object : YouTubeLyricsApi {
                    override suspend fun watchNext(videoId: String) = JsonObject(emptyMap())

                    override suspend fun browse(browseId: String) = JsonObject(emptyMap())

                    override suspend fun player(videoId: String): JsonObject {
                        if (fail) error("Transient failure")
                        return JsonObject(emptyMap())
                    }

                    override suspend fun transcript(videoId: String) = emptyList<YouTubeTranscriptCue>()

                    override suspend fun getText(url: String) = ""
                }
            val provider = YouTubeSubtitleLyricsProvider(api)
            assertNull(provider.getLyricsOrNull("video"))
            fail = true
            assertFailsWith<IllegalStateException> { provider.getLyricsOrNull("video") }
            fail = false
            assertNull(provider.getLyricsOrNull("video"))
        }

    @Test
    fun transcriptWordTimingIsPreservedInLyrics() =
        runBlocking {
            val api =
                object : YouTubeLyricsApi {
                    override suspend fun watchNext(videoId: String) = JsonObject(emptyMap())

                    override suspend fun browse(browseId: String) = JsonObject(emptyMap())

                    override suspend fun player(videoId: String) = JsonObject(emptyMap())

                    override suspend fun transcript(videoId: String) =
                        listOf(
                            YouTubeTranscriptCue(
                                text = "hello world",
                                startMs = 1_000L,
                                durationMs = 1_000L,
                                words =
                                    listOf(
                                        YouTubeTranscriptWord("hello", 1_000L),
                                        YouTubeTranscriptWord("world", 1_500L),
                                    ),
                            ),
                        )

                    override suspend fun getText(url: String) = ""
                }

            val lyrics = YouTubeSubtitleLyricsProvider(api).getLyricsOrNull("video")
            val entry = LyricsUtils.parseLyrics(requireNotNull(lyrics)).single()

            assertEquals("hello world", entry.text)
            assertEquals(1.0, entry.words?.first()?.startTime)
            assertEquals(1.5, entry.words?.last()?.startTime)
            assertEquals(2.0, entry.words?.last()?.endTime)
        }

    @Test
    fun captionTracksAndCueTextAreBounded() =
        runBlocking {
            var captionFetches = 0
            var captionBody = """{"events":[{"tStartMs":0,"segs":[{"utf8":"${"x".repeat(4_097)}"}]}]}"""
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
                        return captionBody
                    }
                }

            val tracks = YouTubeSubtitleLyricsProvider(api).getAllTranscriptCueTracks("video")

            assertEquals(8, captionFetches)
            assertTrue(tracks.isEmpty())

            captionFetches = 0
            captionBody = """{"events":[${List(5_001) { """{"tStartMs":0,"segs":[{"utf8":"cue"}]}""" }.joinToString()}]}"""
            val bounded = YouTubeSubtitleLyricsProvider(api).getAllTranscriptCueTracks("video")
            assertEquals(listOf(5_000, 5_000, 5_000, 5_000), bounded.map { it.size })
            assertEquals(6, captionFetches)
        }
}
