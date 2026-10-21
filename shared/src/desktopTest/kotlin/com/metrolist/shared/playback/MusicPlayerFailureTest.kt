package com.metrolist.shared.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame

class MusicPlayerFailureTest {
    @BeforeTest
    fun setUp() {
        Settings.replaceSharedForTest(Settings(MapSettings()))
    }

    @AfterTest
    fun tearDown() {
        Settings.replaceSharedForTest(null)
    }

    @Test
    fun rejectedHttpPreparationEmitsOneFailureWithTheOriginalStatus() =
        runBlocking {
            val client =
                OkHttpClient
                    .Builder()
                    .addInterceptor { chain ->
                        Response
                            .Builder()
                            .request(chain.request())
                            .protocol(Protocol.HTTP_1_1)
                            .code(403)
                            .message("Forbidden")
                            .body(byteArrayOf().toResponseBody())
                            .build()
                    }.build()
            val player = MusicPlayer(mediaHttpClient = client)
            val failures = Channel<PlaybackFailure>(Channel.UNLIMITED)
            val collector = launch(start = CoroutineStart.UNDISPATCHED) { player.streamFailure.collect(failures::send) }
            try {
                val song = SongItem("rejected", "Rejected", null, emptyList(), null)
                val resource =
                    PlaybackResource(
                        videoId = song.id,
                        url = "https://media.example.test/videoplayback",
                        headers = emptyMap(),
                        loudnessDb = null,
                        expiresAt = null,
                        contentLengthBytes = 1_024L,
                    )

                assertFalse(player.playPaused(song, resource))
                val failure = withTimeout(5_000L) { failures.receive() }
                assertEquals("audio_prepare", failure.stage)
                assertEquals(403, failure.httpStatusCode, failure.cause?.stackTraceToString())
                assertEquals(403, assertNotNull(failure.cause).findPlaybackHttpStatusCode())
                assertEquals(PlaybackFailureCategory.CDN_FORBIDDEN, failure.category)
                assertEquals(player.currentPlaybackInstanceId, failure.playbackInstanceId)
                assertNull(player.loadFailure.value)
                assertNull(withTimeoutOrNull(250L) { failures.receive() }, "One rejected source must start recovery only once")

                var prepareFailure: Throwable? = null
                assertFalse(
                    player.playRecovered(
                        song = song,
                        resource = resource,
                        positionMs = 0L,
                        resumePlayback = false,
                        onPrepareFailure = { prepareFailure = it },
                    ),
                )
                assertEquals(403, assertNotNull(prepareFailure).findPlaybackHttpStatusCode())
                assertSame(resource, player.currentPlaybackResource.value)
                assertNull(withTimeoutOrNull(250L) { failures.receive() }, "A rejected candidate belongs to the active recovery")
            } finally {
                player.release()
                collector.cancelAndJoin()
                failures.close()
                client.connectionPool.evictAll()
                client.dispatcher.executorService.shutdownNow()
            }
        }
}
