package com.metrolist.shared.api

import com.metrolist.innertubex.InnerTube
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class UploadValidationTest {
    @Test
    fun uploadValidationReturnsStructuredReasonsWithoutSendingContent() =
        runBlocking {
            val client = HttpClient(MockEngine { error("Invalid uploads must not use network") })
            val tube = InnerTube(client, retryDelay = {})
            val repository = YouTubeRepository(tube)
            try {
                suspend fun failure(
                    name: String,
                    size: Long,
                ) = repository.uploadSong(name, size) { ByteReadChannel.Empty }.failure
                assertEquals(UploadFailure.SIGN_IN_REQUIRED, failure("song.mp3", 10))
                tube.cookie = "SAPISID=session"
                assertEquals(UploadFailure.UNSUPPORTED_TYPE, failure("song.txt", 10))
                assertEquals(UploadFailure.EMPTY_FILE, failure("song.mp3", 0))
                assertEquals(UploadFailure.TOO_LARGE, failure("song.mp3", 300L * 1024 * 1024))
            } finally {
                tube.close()
                client.close()
            }
        }
}
