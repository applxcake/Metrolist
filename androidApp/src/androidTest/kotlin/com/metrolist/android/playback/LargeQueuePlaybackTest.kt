package com.metrolist.android.playback

import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.test.platform.app.InstrumentationRegistry
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.concurrent.atomic.AtomicReference

class LargeQueuePlaybackTest {
    @Test
    fun unresolvedItemInLargeQueueStaysPendingWithoutSourceError() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val cacheDirectory = File(context.cacheDir, "large-queue-playback-test").apply { deleteRecursively() }
        val cache = SimpleCache(cacheDirectory, NoOpCacheEvictor(), StandaloneDatabaseProvider(context))
        val player = ExoMusicPlayer()
        val observedError = AtomicReference<PlaybackException?>()
        val songs = List(3_710) { index -> song(index) }
        val items = songs.map(::placeholder)

        try {
            instrumentation.runOnMainSync {
                player.initialize(context, cache, configuredCacheLimitMb = 0)
                player.onObservedPlaybackError = { _, error -> observedError.set(error) }
                player.playQueueItems(items.take(1), songs.take(1))
                player.addToQueue(items.drop(1), songs.drop(1))
                player.skipToQueueItem(1)
            }

            Thread.sleep(1_000L)

            instrumentation.runOnMainSync {
                assertEquals(3_710, player.mediaItemCount)
                assertEquals(1, player.currentMediaItemIndex)
                assertTrue(player.exoPlayerInstance?.playbackState == Player.STATE_BUFFERING)
                assertNull(observedError.get())
            }
        } finally {
            instrumentation.runOnMainSync { player.release() }
            cache.release()
            cacheDirectory.deleteRecursively()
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

    private fun placeholder(song: SongItem) =
        MediaItem
            .Builder()
            .setMediaId(song.id)
            .setUri("metrolist://song/${song.id}")
            .build()
}
