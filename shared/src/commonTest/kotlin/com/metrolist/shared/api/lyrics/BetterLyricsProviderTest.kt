package com.metrolist.shared.api.lyrics

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class BetterLyricsProviderTest {
    @Test
    fun getLyricsDoesNotSwallowCancellation() {
        assertFailsWith<CancellationException> {
            runBlocking {
                val client =
                    HttpClient(
                        MockEngine {
                            throw CancellationException("cancelled")
                        },
                    )
                try {
                    BetterLyricsProvider(client).getLyrics("title", "artist", null)
                } finally {
                    client.close()
                }
            }
        }
    }

    @Test
    fun ttmlParserRejectsDoctypeAndExternalEntities() {
        val maliciousTtml =
            """
            <!DOCTYPE tt [<!ENTITY xxe SYSTEM "file:///etc/passwd">]>
            <tt xmlns="http://www.w3.org/ns/ttml"><body><div><p begin="0s" end="1s">&xxe;</p></div></body></tt>
            """.trimIndent()

        assertEquals("", parseTtmlToMlx(maliciousTtml, "title", "artist", "test"))
    }
}
