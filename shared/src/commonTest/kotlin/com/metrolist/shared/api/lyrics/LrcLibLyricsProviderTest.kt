package com.metrolist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LrcLibLyricsProviderTest {
    @Test
    fun selectsMatchingRecordingInsteadOfFirstResult() =
        runTest {
            val client =
                HttpClient(
                    MockEngine {
                        respond(
                            """[
            {"id":1,"name":"Another track","artistName":"Artist","duration":180,"instrumental":false,"plainLyrics":"Wrong"},
            {"id":2,"name":"Track","artistName":"Artist","albumName":"Live","duration":260,"instrumental":false,"plainLyrics":"Wrong version"},
            {"id":3,"name":"Track","artistName":"Artist","albumName":"Album","duration":180,"instrumental":false,"plainLyrics":"Correct"}
        ]""",
                        )
                    },
                )
            try {
                val provider = LrcLibLyricsProvider(client)
                val lyrics = assertNotNull(provider.getLyrics("Track", "Artist", 180000, "Album"))
                assertEquals(
                    "Correct",
                    MlxParser
                        .parse(lyrics)
                        .lines
                        .single()
                        .text,
                )
                assertNull(provider.getLyrics("Missing", "Artist", 180000))
                assertNotNull(provider.getLyrics("Track", "Artist", 0, "Album"))
            } finally {
                client.close()
            }
        }
}
