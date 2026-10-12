package com.metrolist.android.playback

import androidx.room.Room
import com.metrolist.shared.db.MusicDatabase
import com.metrolist.shared.db.entities.CachedAudioEntity
import com.metrolist.shared.db.entities.KIND_CACHE
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class AudioCacheRemovalTest {
    @Test
    fun customFolderIdentityIncludesProviderAndTreeInsteadOfOnlyStorageKind() {
        val document = "content://provider/tree/folder-a/document/folder-a%2Faudio.opus"
        assertTrue(audioBelongsToTree(document, "content://provider/tree/folder-a"))
        assertFalse(audioBelongsToTree(document, "content://provider/tree/folder-b"))
        assertFalse(audioBelongsToTree(document, "content://other-provider/tree/folder-a"))
        assertFalse(audioBelongsToTree("/downloads/audio.opus", "content://provider/tree/folder-a"))
    }

    @Test
    fun failedDeletionRetainsRecordsForRetryWhileAbsentFilesCanBeRemoved() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val context = RuntimeEnvironment.getApplication()
            val database = Room.inMemoryDatabaseBuilder(context, MusicDatabase::class.java).build()
            val directory = File(context.cacheDir, "undeletable-audio").apply { mkdirs() }
            val child = File(directory, "child").apply { writeText("audio") }
            try {
                val manager = AudioCacheManager(context, database)
                for (kind in listOf(KIND_CACHE, KIND_DOWNLOAD)) {
                    database.dao().upsert(SongEntity("song", "Song", isCached = kind == KIND_CACHE, isDownloaded = kind == KIND_DOWNLOAD))
                    val entry =
                        CachedAudioEntity(
                            "song",
                            "Song",
                            "Artist",
                            filePath = directory.path,
                            fileSize = 5,
                            cachedAt = 1,
                            lastAccessedAt = 1,
                            cacheLocation = "INTERNAL",
                            kind = kind,
                        )
                    database.dao().upsert(entry)
                    assertFalse(if (kind == KIND_DOWNLOAD) manager.removeDownload("song") else manager.removeCache("song"))
                    assertFalse(if (kind == KIND_DOWNLOAD) manager.clearDownloads() else manager.clearCache())
                    assertEquals(entry, database.dao().cachedAudio("song"))
                }
                child.delete()
                assertTrue(manager.removeDownload("song"))
                assertNull(database.dao().cachedAudio("song"))
                database.dao().upsert(
                    CachedAudioEntity(
                        "song",
                        "Song",
                        "Artist",
                        filePath = directory.path,
                        fileSize = 5,
                        cachedAt = 1,
                        lastAccessedAt = 1,
                        cacheLocation = "INTERNAL",
                        kind = KIND_DOWNLOAD,
                    ),
                )
                assertTrue(manager.removeDownload("song"))
                assertNull(database.dao().cachedAudio("song"))
            } finally {
                database.close()
                directory.deleteRecursively()
            }
        }
}
