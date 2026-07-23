package com.metrolist.shared.youtube.extraction

import com.metrolist.shared.api.innertube.InnerTube
import com.metrolist.shared.api.innertube.cipher.RemotePlayerConfigStore
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import kotlin.test.Test
import kotlin.test.assertEquals

class YtConfigParserTest {
    private val client = HttpClient(MockEngine { respondOk() })
    private val parser = YtConfigParserImpl(client, InnerTube(client), RemotePlayerConfigStore(client))

    @Test
    fun extractsEscapedPlayerUrl() {
        assertEquals(
            "https://www.youtube.com/s/player/abc123/player_ias.vflset/en_US/base.js",
            parser.extractPlayerUrl(
                "{\"PLAYER_JS_URL\":\"\\/s\\/player\\/abc123\\/player_ias.vflset\\/en_US\\/base.js\"}",
            ),
        )
    }

    @Test
    fun extractsPlayerIdFromIframeApi() {
        assertEquals(
            "abc123",
            parser.extractPlayerId(
                "https:\\/\\/www.youtube.com\\/s\\/player\\/abc123\\/www-widgetapi.vflset\\/www-widgetapi.js",
            ),
        )
    }
}
