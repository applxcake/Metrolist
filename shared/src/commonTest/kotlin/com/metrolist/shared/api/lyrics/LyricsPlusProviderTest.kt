package com.metrolist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class LyricsPlusProviderTest {
    @Test
    fun triesOnlyConfiguredMirrors() = runBlocking {
        val requestedHosts = mutableListOf<String>()
        val client = HttpClient(MockEngine { request ->
            requestedHosts += request.url.host
            respond("", HttpStatusCode.NotFound)
        })

        try {
            LyricsPlusProvider(client).getLyrics("Title", "Artist", 180_000)
        } finally {
            client.close()
        }

        assertEquals(
            listOf(
                "lyricsplus.binimum.org",
                "lyricsplus.prjktla.my.id",
                "lyricsplus-seven.vercel.app",
            ),
            requestedHosts,
        )
    }
}
