package com.metrolist.android.playback

import androidx.test.platform.app.InstrumentationRegistry
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.playback.PlaybackFailureCategory
import com.metrolist.shared.youtube.playback.PlaybackResource
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class LargeQueuePlaybackTest {
    @Test
    fun androidPlayerKeepsLargeQueueItemsPendingUntilResolved() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val songs = List(3_710, ::song)
        var player: ExoPlaybackPlayer? = null

        try {
            instrumentation.runOnMainSync {
                val created = ExoPlaybackPlayer(instrumentation.targetContext)
                player = created
                created.setQueue(songs, startIndex = 0, startPlaying = false)
                created.skipToQueueItem(1)
            }

            val activePlayer = requireNotNull(player)
            assertEquals(3_710, activePlayer.songQueue.value.size)
            assertEquals(1, activePlayer.currentMediaItemIndex.value)
            assertEquals(songs[1], activePlayer.currentSong.value)
            assertNull(activePlayer.currentPlaybackResource.value)
        } finally {
            player?.let { instrumentation.runOnMainSync(it::release) }
        }
    }

    @Test
    fun androidPlayerPreparesLocalAudio() =
        runBlocking {
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            val context = instrumentation.targetContext
            val audioFile = context.cacheDir.resolve("android-player-test.wav")
            audioFile.writeBytes(silentWav())
            val song = song(0)
            var player: ExoPlaybackPlayer? = null

            try {
                val prepared =
                    withContext(Dispatchers.Main) {
                        ExoPlaybackPlayer(context).also { player = it }.prepareAndPlay(
                            song = song,
                            resource = PlaybackResource(song.id, audioFile.toURI().toString(), emptyMap(), null, null),
                            resumePlayback = false,
                        )
                    }

                assertTrue(prepared)
                val activePlayer = requireNotNull(player)
                assertEquals(song, activePlayer.currentSong.value)
                assertEquals(song.id, activePlayer.currentPlaybackResource.value?.videoId)

                val failure = async(start = CoroutineStart.UNDISPATCHED) { activePlayer.streamFailure.first() }
                withContext(Dispatchers.Default) { activePlayer.invalidateActiveStreamForNetworkChange() }
                assertEquals(PlaybackFailureCategory.NETWORK, withTimeout(5_000L) { failure.await() }.category)
            } finally {
                withContext(Dispatchers.Main) { player?.release() }
                audioFile.delete()
            }
        }

    @Test
    fun playbackBenchmarkUsesMedia3() =
        runBlocking {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val audioFile = context.cacheDir.resolve("media3-benchmark-test.wav")
            val httpClient = HttpClient()
            val player = ExoPlaybackBenchmarkPlayer(context)
            audioFile.writeBytes(silentWav())

            try {
                assertTrue(
                    player.prepare(
                        resource = PlaybackResource("benchmark", audioFile.toURI().toString(), emptyMap(), null, null),
                        httpClient = httpClient,
                        onResponseStatus = {},
                    ),
                )
                assertTrue(player.duration() > 0L)
            } finally {
                player.close()
                httpClient.close()
                audioFile.delete()
            }
        }

    @Test
    fun media3ShufflePropertyControlsThePlaybackQueue() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var player: ExoPlaybackPlayer? = null
        var adapter: MediaSessionPlayer? = null

        try {
            instrumentation.runOnMainSync {
                val createdPlayer = ExoPlaybackPlayer(instrumentation.targetContext)
                val createdAdapter = MediaSessionPlayer(createdPlayer)
                player = createdPlayer
                adapter = createdAdapter
                createdPlayer.setQueue(List(10, ::song), startIndex = 0, startPlaying = false)

                createdAdapter.shuffleModeEnabled = true
                assertTrue(createdAdapter.shuffleModeEnabled)
                assertTrue(createdPlayer.isShuffleEnabled)

                createdAdapter.shuffleModeEnabled = false
                assertFalse(createdAdapter.shuffleModeEnabled)
                assertFalse(createdPlayer.isShuffleEnabled)
            }
        } finally {
            adapter?.let { instrumentation.runOnMainSync(it::release) }
                ?: player?.let { instrumentation.runOnMainSync(it::release) }
        }
    }

    private fun song(index: Int) =
        SongItem(
            id = "queue-$index",
            title = "Queue $index",
            thumbnail = null,
            artists = listOf(ArtistTiny(id = null, name = "Artist")),
            album = null,
        )

    private fun silentWav(): ByteArray {
        val sampleRate = 8_000
        val pcm = ByteArray(sampleRate * 2)
        return ByteBuffer
            .allocate(44 + pcm.size)
            .order(ByteOrder.LITTLE_ENDIAN)
            .apply {
                put("RIFF".toByteArray())
                putInt(36 + pcm.size)
                put("WAVEfmt ".toByteArray())
                putInt(16)
                putShort(1)
                putShort(1)
                putInt(sampleRate)
                putInt(sampleRate * 2)
                putShort(2)
                putShort(16)
                put("data".toByteArray())
                putInt(pcm.size)
                put(pcm)
            }.array()
    }
}
