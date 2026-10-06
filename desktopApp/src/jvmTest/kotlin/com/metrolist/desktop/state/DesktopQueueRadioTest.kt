package com.metrolist.desktop.state

import com.metrolist.desktop.state.playback.DesktopQueueRadio
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.MusicQueue
import com.metrolist.shared.playback.QUEUE_SOURCE_AUTO_MIX
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DesktopQueueRadioTest {
    private fun song(id: String) = SongItem(id = id, title = id, artists = emptyList(), thumbnail = null, album = null)

    @Test
    fun artistQueueFiltersVideosFromEveryRecommendationBatch() =
        runBlocking {
            val seed = song("seed")
            val audio = song("audio")
            val video = song("video").copy(musicVideoType = "MUSIC_VIDEO_TYPE_OMV")
            val queue = MusicQueue().apply { setQueue(listOf(seed), recommendationsSongsOnly = true) }
            val radio = DesktopQueueRadio(this, queue, {}, { listOf(video, audio) }, { false })
            radio.syncQueue()
            radio.load(4, seed, false) { true }
            radio.load(4, seed, false) { true }
            assertEquals(listOf("seed", "audio"), queue.items.value.map { it.id })
        }

    @Test
    fun staleRadioResponseDoesNotMutateQueueOrHistory() =
        runBlocking {
            val seed = song("seed")
            val next = song("next").copy(queueSourceTitle = QUEUE_SOURCE_AUTO_MIX)
            val response = CompletableDeferred<List<SongItem>>()
            val queue = MusicQueue().apply { setQueue(listOf(seed)) }
            var changes = 0
            var current = true
            val radio = DesktopQueueRadio(this, queue, { changes++ }, { response.await() }, { false })
            radio.syncQueue()
            val request = async { radio.load(4, seed, false) { current } }
            yield()
            current = false
            response.complete(listOf(next))
            assertNull(request.await())
            assertEquals(listOf(seed), queue.items.value)
            assertEquals(0, changes)

            assertNull(radio.load(4, seed, false) { true })
            assertEquals(listOf(seed, next), queue.items.value)
            assertEquals(1, changes)
            assertEquals(next, radio.load(4, seed, true) { true })
            assertEquals(next, queue.currentItem())
            assertEquals(2, changes)
            assertNull(radio.load(4, seed, false) { true })
            assertEquals(listOf(seed, next), queue.items.value)
            assertEquals(2, changes)
        }
}
