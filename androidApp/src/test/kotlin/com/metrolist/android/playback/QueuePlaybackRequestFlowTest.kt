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

    private fun request(id: Long) =
        QueuePlaybackRequest(
            requestId = id,
            song = SongItem("song-$id", "Song $id", null, emptyList(), null),
        )
}
