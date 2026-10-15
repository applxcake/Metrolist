package com.metrolist.android.playback

import android.content.ContextWrapper
import android.content.res.Resources
import androidx.room.Room
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.CachedAudioEntity
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class SongDownloadManagerTest {
    @Test
    fun cancellationDuringFileLookupReleasesTaskSoServiceRestartCanDrain() =
        runBlocking {
            val context =
                object : ContextWrapper(RuntimeEnvironment.getApplication()) {
                    @Suppress("DEPRECATION")
                    private val labels =
                        object : Resources(baseContext.assets, baseContext.resources.displayMetrics, baseContext.resources.configuration) {
                            override fun getString(id: Int): String = id.toString()

                            override fun getString(
                                id: Int,
                                vararg formatArgs: Any,
                            ): String = id.toString()
                        }

                    override fun getResources(): Resources = labels
                }
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val entered = CountDownLatch(1)
            val release = CountDownLatch(1)
            val database =
                Room
                    .inMemoryDatabaseBuilder(context, MusicDatabase::class.java)
                    .setQueryCallback({ sql, _ ->
                        if (sql.startsWith("SELECT * FROM cached_audio WHERE songId")) {
                            entered.countDown()
                            check(release.await(10, TimeUnit.SECONDS))
                        }
                    }, { it.run() })
                    .build()
            val file = File(context.cacheDir, "restart-download").apply { writeBytes(ByteArray(2048)) }
            var manager: SongDownloadManager? = null
            try {
                val song = SongItem("song", "Song", null, emptyList(), null)
                database.dao().upsert(
                    CachedAudioEntity(
                        "song",
                        "Song",
                        "Artist",
                        filePath = file.path,
                        fileSize = 2048,
                        cachedAt = 1,
                        lastAccessedAt = 1,
                        cacheLocation = "INTERNAL",
                        kind = KIND_DOWNLOAD,
                    ),
                )
                Settings.shared.downloadQueueJson = Json.encodeToString(listOf(DownloadRequest(song, enqueuedAt = 1)))
                val downloads = SongDownloadManager(context, AudioCacheManager(context, database))
                manager = downloads
                val worker = launch(Dispatchers.IO) { downloads.processNext() }
                assertTrue(entered.await(10, TimeUnit.SECONDS))
                worker.cancel()
                release.countDown()
                worker.join()
                downloads.resetInterruptedDownloads()
                assertTrue(downloads.processNext())
                assertEquals(DownloadQueueState.COMPLETED, downloads.queuedRequests().single().state)
            } finally {
                release.countDown()
                manager?.flushQueue()
                database.close()
                file.delete()
                Settings.replaceSharedForTest(null)
            }
        }
}
