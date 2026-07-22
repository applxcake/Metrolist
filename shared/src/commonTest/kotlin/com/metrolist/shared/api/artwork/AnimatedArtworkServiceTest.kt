package com.metrolist.shared.api.artwork

import com.metrolist.shared.settings.Settings
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertFailsWith

class AnimatedArtworkServiceTest {
    @Test
    fun propagatesRequestCancellation(): Unit =
        runBlocking {
            val wasEnabled = Settings.shared.enableAnimatedCovers
            Settings.shared.enableAnimatedCovers = true
            val client = HttpClient(MockEngine { throw CancellationException("cancelled") })

            try {
                assertFailsWith<CancellationException> {
                    AnimatedArtworkService(client).fetchAnimatedCover("Title", "Artist")
                }
            } finally {
                client.close()
                Settings.shared.enableAnimatedCovers = wasEnabled
            }
        }
}
