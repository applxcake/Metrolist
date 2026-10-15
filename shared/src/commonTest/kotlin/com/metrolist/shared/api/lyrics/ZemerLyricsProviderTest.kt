package com.metrolist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ZemerLyricsProviderTest {
    @Test
    fun sourceUrlsRequireExpectedHttpsHost() {
        assertTrue(isAllowedZemerSourceUrl("jkaraoke", "https://jkaraoke.com/api/songs?page=28"))
        assertTrue(isAllowedZemerSourceUrl("jyrics", "https://www.jyrics.com/lyrics/song/"))
        assertFalse(isAllowedZemerSourceUrl("jyrics", "http://www.jyrics.com/lyrics/song/"))
        assertFalse(isAllowedZemerSourceUrl("jyrics", "https://jyrics.com.evil.example/lyrics/song/"))
        assertFalse(isAllowedZemerSourceUrl("jyrics", "https://user@jyrics.com/lyrics/song/"))
        assertFalse(isAllowedZemerSourceUrl("jyrics", "https://127.0.0.1/lyrics/song/"))
        assertFalse(isAllowedZemerSourceUrl("unknown", "https://www.jyrics.com/lyrics/song/"))
    }

    @Test
    fun redirectsAreNotFollowed() =
        runBlocking {
            val engine =
                MockEngine { request ->
                    when (request.url.host) {
                        "search.zemer.io" -> {
                            respond(
                                """{"videoId":"video","sources":[{"type":"jyrics","url":"https://www.jyrics.com/lyrics/song/"}]}""",
                                HttpStatusCode.OK,
                            )
                        }

                        "www.jyrics.com" -> {
                            respond(
                                "",
                                HttpStatusCode.Found,
                                headersOf(HttpHeaders.Location, "https://127.0.0.1/private"),
                            )
                        }

                        else -> {
                            error("Unexpected redirect to ${request.url}")
                        }
                    }
                }

            assertFailsWith<IllegalStateException> { ZemerLyricsProvider(HttpClient(engine)).getLyrics("video", null, null) }
            assertEquals(2, engine.requestHistory.size)
        }

    @Test
    fun oversizedSourceBodiesAreRejected(): Unit =
        runBlocking {
            val engine =
                MockEngine { request ->
                    if (request.url.host == "search.zemer.io") {
                        respond(
                            """{"videoId":"video","sources":[{"type":"jyrics","url":"https://www.jyrics.com/lyrics/song/"}]}""",
                            HttpStatusCode.OK,
                        )
                    } else {
                        respond(
                            "one\ntwo\nthree\nfour",
                            HttpStatusCode.OK,
                            headersOf(HttpHeaders.ContentLength, "3000000"),
                        )
                    }
                }

            assertFailsWith<IllegalStateException> { ZemerLyricsProvider(HttpClient(engine)).getLyrics("video", null, null) }
        }

    @Test
    fun cancellationIsNotSwallowed() =
        runBlocking {
            val provider = ZemerLyricsProvider(HttpClient(MockEngine { throw CancellationException("cancelled") }))
            assertFailsWith<CancellationException> { provider.getLyrics("video", null, null) }
            Unit
        }

    @Test
    fun sourcesSortByRankOnly() {
        val sources =
            listOf(
                ZemerLyricsProvider.ZemerSource(type = "canonical", plain = "text"),
                ZemerLyricsProvider.ZemerSource(type = "booklet", syncedLrc = "[00:01.00]a", synced = true),
                ZemerLyricsProvider.ZemerSource(type = "shironet", url = "u"),
                ZemerLyricsProvider.ZemerSource(type = "jkaraoke", feedUrl = "f", songId = 1, synced = true),
            )
        val ordered = sources.sortedBy { zemerSourceRank(it.type) }
        assertEquals(listOf("jkaraoke", "shironet", "booklet", "canonical"), ordered.map { it.type })
    }

    @Test
    fun jkaraokeFeedBecomesMonotonicLrc() {
        val feed =
            """
            {"data":[{"id":7,"duration":200,"lyrics":[
              {"start":1.0,"text":"one"},
              {"start":2.5,"text":"two"},
              {"start":3.0,"text":"three"},
              {"start":4.25,"text":"four"}
            ]}]}
            """.trimIndent()
        val lrc = assertNotNull(jkaraokeLrc(feed, 7))
        assertEquals("[00:01.00]one", lrc.lines().first())
        assertEquals("[00:04.25]four", lrc.lines().last())
    }

    @Test
    fun jkaraokeRejectsNonMonotonicOrWrongSong() {
        val nonMonotonic =
            """
            {"data":[{"id":7,"lyrics":[
              {"start":5.0,"text":"a"},{"start":2.0,"text":"b"},{"start":6.0,"text":"c"},{"start":7.0,"text":"d"}
            ]}]}
            """.trimIndent()
        assertNull(jkaraokeLrc(nonMonotonic, 7))
        assertNull(jkaraokeLrc("""{"data":[{"id":8,"lyrics":[]}]}""", 7))
    }

    @Test
    fun syncedBodyConvertsToTimedMlx() {
        val mlx = assertNotNull(zemerBodyToMlx("[00:01.00]one\n[00:02.00]two\n[00:03.00]three\n[00:04.00]four", "T", "A", "vid"))
        val doc = assertNotNull(LyricsUtils.parseMlxDocument(mlx))
        assertEquals(4, doc.lines.size)
        assertEquals(1000L, doc.lines.first().time)
    }

    @Test
    fun plainBodyConvertsToUnsyncedMlx() {
        val mlx = assertNotNull(zemerBodyToMlx("one\ntwo\nthree\nfour", "T", "A", "vid"))
        val doc = assertNotNull(LyricsUtils.parseMlxDocument(mlx))
        assertEquals(4, doc.lines.size)
        assertTrue(doc.lines.all { it.time == 0L })
    }

    @Test
    fun shortBodiesAreRejected() {
        assertFalse(zemerHasBody("one\ntwo\nthree"))
        assertTrue(zemerHasBody("one\ntwo\n\nthree\nfour"))
    }

    @Test
    fun lrclibBodyPrefersSyncedAndSkipsInstrumental() {
        fun track(extra: String) = """{"id":1,"name":"T","artistName":"A","duration":200.0,"instrumental":false,$extra}"""
        assertEquals("[00:01.00]a", lrclibBody(track(""""syncedLyrics":"[00:01.00]a","plainLyrics":"a"""")))
        assertEquals("a", lrclibBody(track(""""plainLyrics":"a"""")))
        assertNull(
            lrclibBody(
                """{"id":1,"name":"T","artistName":"A","duration":200.0,"instrumental":true,"plainLyrics":"a"}""",
            ),
        )
    }

    @Test
    fun shironetSpanIsExtractedAndTidied() {
        val html = """<html><span class="artist_lyrics_text">שורה אחת<br>שורה שתיים<br><br>שורה שלוש</span></html>"""
        assertEquals("שורה אחת\nשורה שתיים\n\nשורה שלוש", parseShironet(html))
        assertNull(parseShironet("<html>no span</html>"))
    }
}
