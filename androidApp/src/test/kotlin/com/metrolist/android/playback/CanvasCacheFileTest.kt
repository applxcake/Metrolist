package com.metrolist.android.playback

import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSpec
import com.metrolist.android.ui.player.CanvasCache
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.RandomAccessFile

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class CanvasCacheFileTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun largePreparedFileIsCachedAndReadableAfterSourceDeletion() =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val database = StandaloneDatabaseProvider(context)
            val cache = CanvasCache(temporary.newFolder("cache"), database, 128)
            val file = temporary.newFile("clips.media")
            val length = 64L * 1024 * 1024
            RandomAccessFile(file, "rw").use { it.setLength(length) }
            try {
                val entry = cache.storeClips("canvas-cache:///test", file, "video/mp4", 12000)
                assertNotNull(entry)
                assertEquals(length, cache.sizeBytes())
                file.delete()
                val source = cache.factory(entry!!.url, null).createDataSource()
                var read = 0L
                try {
                    source.open(DataSpec.Builder().setUri(entry.url).build())
                    val buffer = ByteArray(8192)
                    while (true) {
                        val size = source.read(buffer, 0, buffer.size)
                        if (size < 0) break
                        read += size
                    }
                } finally {
                    source.close()
                }
                assertEquals(length, read)
            } finally {
                cache.release()
                database.close()
            }
        }

    @Test
    fun disabledAndUndersizedCacheLeaveSourceAvailableForCallerCleanup() =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val database = StandaloneDatabaseProvider(context)
            val cache = CanvasCache(temporary.newFolder("cache"), database, 0)
            val file = temporary.newFile("clips.media")
            RandomAccessFile(file, "rw").use { it.setLength(2L * 1024 * 1024) }
            try {
                assertNull(cache.storeClips("canvas-cache:///test", file, "video/mp4", 12000))
                cache.setLimit(1)
                assertNull(cache.storeClips("canvas-cache:///test", file, "video/mp4", 12000))
                assertEquals(0L, cache.sizeBytes())
                assertEquals(2L * 1024 * 1024, file.length())
            } finally {
                cache.release()
                database.close()
            }
        }
}
