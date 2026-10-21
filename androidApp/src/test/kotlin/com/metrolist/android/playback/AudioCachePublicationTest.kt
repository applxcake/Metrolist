package com.metrolist.android.playback

import androidx.room.Room
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.CachedAudioEntity
import com.metrolist.shared.db.entities.KIND_CACHE
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.model.ArtistTiny
import com.metrolist.shared.model.SongItem
import com.metrolist.shared.settings.Settings
import com.metrolist.shared.youtube.playback.PlaybackResource
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.util.concurrent.atomic.AtomicReference

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class AudioCachePublicationTest {
    private val bytes = ByteArray(4096) { (it % 251).toByte() }
    private val song = SongItem("publication", "Track", null, listOf(ArtistTiny("artist", "Artist")), null)
    private val resource =
        PlaybackResource(
            song.id,
            "https://media.example.test/audio",
            emptyMap(),
            null,
            null,
            contentLengthBytes = bytes.size.toLong(),
            mimeType = "audio/mp4",
            requireBoundedRange = false,
        )
    private val client =
        OkHttpClient
            .Builder()
            .addInterceptor { chain ->
                Response
                    .Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("fixture")
                    .body(bytes.toResponseBody())
                    .build()
            }.build()

    @Test
    fun failedPublicationKeepsPreviousCacheAndRemovesUntrackedDownload() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val context = RuntimeEnvironment.getApplication()
            val database = Room.inMemoryDatabaseBuilder(context, MusicDatabase::class.java).build()
            val source = File(context.cacheDir, "publication-source.cache").apply { writeBytes(bytes) }
            val manager = AudioCacheManager(context, database, client)
            try {
                for (migration in listOf(false, true)) {
                    val previous =
                        CachedAudioEntity(
                            song.id,
                            song.title,
                            "Artist",
                            filePath = source.path,
                            fileSize = source.length(),
                            cachedAt = 1,
                            lastAccessedAt = 1,
                            cacheLocation = "INTERNAL",
                            kind = if (migration) KIND_DOWNLOAD else KIND_CACHE,
                        )
                    database.dao().upsert(previous)
                    database.openHelper.writableDatabase.execSQL(
                        "CREATE TRIGGER reject_download BEFORE INSERT ON cached_audio " +
                            "WHEN NEW.kind = 'DOWNLOAD' BEGIN SELECT RAISE(ABORT, 'fixture publication failure'); END",
                    )
                    try {
                        if (migration) manager.migrateDownloadsToConfiguredLocation() else manager.downloadSong(song, resource)
                        fail("Publication must fail")
                    } catch (_: Exception) {
                        assertEquals(previous, database.dao().cachedAudio(song.id))
                        assertTrue("The previous offline copy must survive a failed commit", source.exists())
                        assertArrayEquals(bytes, source.readBytes())
                        assertTrue(
                            manager
                                .downloadDirectory()
                                .listFiles()
                                .orEmpty()
                                .isEmpty(),
                        )
                    } finally {
                        database.openHelper.writableDatabase.execSQL("DROP TRIGGER reject_download")
                    }
                }
            } finally {
                source.delete()
                manager.downloadDirectory().deleteRecursively()
                database.close()
                Settings.replaceSharedForTest(null)
            }
        }

    @Test
    fun cancellationDuringPublicationFinishesTheFileAndMetadataTogether() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val context = RuntimeEnvironment.getApplication()
            val publishingJob = AtomicReference<Job?>()
            val database =
                Room
                    .inMemoryDatabaseBuilder(context, MusicDatabase::class.java)
                    .setQueryCallback({ sql, _ ->
                        if (sql.startsWith("INSERT") && sql.contains("cached_audio")) publishingJob.getAndSet(null)?.cancel()
                    }, { it.run() })
                    .build()
            val manager = AudioCacheManager(context, database, client)
            try {
                val download = launch(Dispatchers.IO, start = CoroutineStart.LAZY) { manager.downloadSong(song, resource) }
                publishingJob.set(download)
                download.start()
                download.join()
                assertTrue(download.isCancelled)
                val entry = database.dao().cachedAudio(song.id)
                assertEquals(KIND_DOWNLOAD, entry?.kind)
                assertArrayEquals(bytes, File(checkNotNull(entry).filePath).readBytes())
                assertTrue(
                    database
                        .dao()
                        .getSongById(song.id)!!
                        .song.isDownloaded,
                )
                assertFalse(
                    manager
                        .downloadDirectory()
                        .listFiles()
                        .orEmpty()
                        .any { it.extension == "tmp" },
                )
            } finally {
                manager.downloadDirectory().deleteRecursively()
                database.close()
                Settings.replaceSharedForTest(null)
            }
        }

    @Test
    fun cancelledTransferDoesNotPublishAudio() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val context = RuntimeEnvironment.getApplication()
            val database = Room.inMemoryDatabaseBuilder(context, MusicDatabase::class.java).build()
            val manager = AudioCacheManager(context, database, client)
            val control = AudioDownloadControl()
            try {
                try {
                    manager.downloadSong(song, resource, control) { _, _ -> control.cancel() }
                    fail("A cancelled transfer must not publish")
                } catch (_: Exception) {
                    assertTrue(control.isCancelled)
                    assertNull(database.dao().cachedAudio(song.id))
                    assertTrue(
                        manager
                            .downloadDirectory()
                            .listFiles()
                            .orEmpty()
                            .isEmpty(),
                    )
                }
            } finally {
                manager.downloadDirectory().deleteRecursively()
                database.close()
                Settings.replaceSharedForTest(null)
            }
        }
}
