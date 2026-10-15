package com.metrolist.shared.api

import com.metrolist.innertubex.InnerTube
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class PlaylistEditSessionTest {
    @Test
    fun queuedEditsRejectAnAccountSwitchBeforeSending() =
        runBlocking {
            val mutations: List<suspend (YouTubePlaylistEdits) -> Any> =
                listOf(
                    { it.setPlaylistSaved("PL", true) },
                    { it.renamePlaylist("PL", "Name") },
                    { it.setPlaylistDescription("PL", "Description") },
                    { it.setPlaylistThumbnail("PL", byteArrayOf(1)) },
                    { it.removePlaylistThumbnail("PL") },
                    { it.movePlaylistSong("PL", "set", null) },
                    { it.removePlaylistSong("PL", "set", "song") },
                    { it.removePlaylistSongs("PL", listOf("set" to "song")) },
                    { it.addToPlaylist("PL", "song") },
                    { it.deletePlaylist("PL") },
                )
            for (mutation in mutations) {
                var calls = 0
                val client =
                    HttpClient(
                        MockEngine {
                            calls++
                            respond("{}")
                        },
                    )
                val tube = InnerTube(client, retryDelay = {}).apply { cookie = "SAPISID=original" }
                val edits = YouTubePlaylistEdits(tube, {}, { _, _ -> false })
                try {
                    val release = CompletableDeferred<Unit>()
                    val blocker = launch(start = CoroutineStart.UNDISPATCHED) { edits.runQueuedPlaylistEdit { release.await() } }
                    val queued = async(start = CoroutineStart.UNDISPATCHED) { mutation(edits) }
                    tube.cookie = "SAPISID=replacement"
                    release.complete(Unit)
                    blocker.join()
                    assertFailsWith<CancellationException> { queued.await() }
                    assertEquals(0, calls)
                } finally {
                    tube.close()
                    client.close()
                }
            }
        }

    @Test
    fun successfulResponseFromAnOldAccountIsRejected(): Unit =
        runBlocking {
            lateinit var tube: InnerTube
            val client =
                HttpClient(
                    MockEngine {
                        tube.cookie = "SAPISID=replacement"
                        respond("{}")
                    },
                ) { install(ContentNegotiation) { json() } }
            tube = InnerTube(client, retryDelay = {}).apply { cookie = "SAPISID=original" }
            try {
                val edits = YouTubePlaylistEdits(tube, {}, { _, _ -> false })
                assertFailsWith<CancellationException> { edits.renamePlaylist("PL", "Name") }
            } finally {
                tube.close()
                client.close()
            }
        }
}
