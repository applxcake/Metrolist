package com.metrolist.android.playback

import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.QueuePlaybackRequest
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QueuePlaybackRequestFlowTest {
    @Test
    fun rapidRequestsKeepTheLatestWhileCollectorIsBusy() =
        runBlocking {
            val requests = queuePlaybackRequestFlow()
            val firstReceived = CompletableDeferred<Unit>()
            val releaseCollector = CompletableDeferred<Unit>()
            val received = mutableListOf<QueuePlaybackRequest>()
            val collector =
                launch(start = CoroutineStart.UNDISPATCHED) {
                    requests
                        .onEach {
                            if (received.isEmpty()) {
                                firstReceived.complete(Unit)
                                releaseCollector.await()
                            }
                        }.take(2)
                        .toList(received)
                }

            assertTrue(requests.tryEmit(request(1)))
            firstReceived.await()
            assertTrue(requests.tryEmit(request(2)))
            assertTrue(requests.tryEmit(request(3)))
            assertTrue(requests.tryEmit(request(4)))
            assertEquals(4L, requests.replayCache.single().requestId)
            releaseCollector.complete(Unit)
            withTimeout(1_000) { collector.join() }

            assertEquals(listOf(1L, 3L), received.map(QueuePlaybackRequest::requestId))
        }

    @Test
    fun queueItemSwitchCarriesRequestedPosition() {
        assertEquals(42_000L, request(1, positionMs = 42_000L).positionMs)
    }

    @Test
    fun stoppedPlayerRequestsRestoredCurrentSongDespiteCachedRequest() {
        val restored = request(1).song

        assertTrue(shouldRequestQueueCurrent(currentSong = null, queueSong = restored, pendingSong = restored))
        assertFalse(shouldRequestQueueCurrent(currentSong = restored, queueSong = restored, pendingSong = restored))
    }

    private fun request(
        id: Long,
        positionMs: Long = 0L,
    ) = QueuePlaybackRequest(
        requestId = id,
        song = SongItem("song-$id", "Song $id", null, emptyList(), null),
        positionMs = positionMs,
    )
}
