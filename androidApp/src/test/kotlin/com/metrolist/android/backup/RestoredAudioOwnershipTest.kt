package com.metrolist.android.backup

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Intent
import android.content.pm.ProviderInfo
import android.content.pm.ResolveInfo
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.AtomicFile
import com.metrolist.android.playback.AudioCacheManager
import com.metrolist.shared.db.entities.CachedAudioEntity
import com.metrolist.shared.db.entities.KIND_CACHE
import com.metrolist.shared.db.entities.KIND_DOWNLOAD
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.db.getDatabaseBuilder
import com.metrolist.shared.settings.Settings
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.io.File
import java.nio.file.Files

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [33])
class RestoredAudioOwnershipTest {
    @Test
    fun unavailableMediaStoreRetainsItsReferenceForPermissionRecovery() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val context = RuntimeEnvironment.getApplication()
            context.deleteDatabase("song.db")
            val database = getDatabaseBuilder(context).build()
            val entry = documentRow("media", Uri.withAppendedPath(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, "701"))
            val providerInfo =
                ProviderInfo().apply {
                    authority = MediaStore.AUTHORITY
                    packageName = context.packageName
                    name = UnavailableDocumentsProvider::class.java.name
                }
            ShadowContentResolver.registerProviderInternal(
                MediaStore.AUTHORITY,
                UnavailableDocumentsProvider().apply { attachInfo(context, providerInfo) },
            )
            try {
                database.dao().upsert(entry)
                val manager = AudioCacheManager(context, database)
                manager.discardUnmanagedAudioReferences()
                assertEquals(entry, database.dao().cachedAudio(entry.songId))
                assertFalse(manager.clearDownloads())
                assertEquals(entry, database.dao().cachedAudio(entry.songId))
            } finally {
                database.close()
                context.deleteDatabase("song.db")
                Settings.replaceSharedForTest(null)
            }
        }

    @Test
    fun restoreDiscardsForeignRowsWithoutDeletingFilesAndKeepsManagedAudio() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val context = RuntimeEnvironment.getApplication()
            context.deleteDatabase("song.db")
            val sentinel = File(context.filesDir, "keep-database-backup").apply { writeBytes(ByteArray(4096) { 7 }) }
            val managed = File(File(context.filesDir, "downloads").apply { mkdirs() }, "saved.opus").apply { writeBytes(ByteArray(2048)) }
            var database = getDatabaseBuilder(context).build()
            try {
                database.dao().upsert(SongEntity("foreign", "Foreign", isCached = true))
                database.dao().upsert(row("foreign", sentinel, KIND_CACHE))
                database.dao().upsert(SongEntity("saved", "Saved", isDownloaded = true))
                database.dao().upsert(row("saved", managed, KIND_DOWNLOAD))
                database.close()
                database = getDatabaseBuilder(context).build()
                BackupRestoreManager(context, database).verifyRestoredDatabaseOpens()
                assertNull(database.dao().cachedAudio("foreign"))
                assertFalse(
                    database
                        .dao()
                        .getSongById("foreign")!!
                        .song.isCached,
                )
                assertEquals(managed.path, database.dao().cachedAudio("saved")?.filePath)
                assertTrue(AudioCacheManager(context, database).clearCache())
                assertTrue(sentinel.readBytes().all { it == 7.toByte() })
                assertTrue(managed.exists())
            } finally {
                database.close()
                context.deleteDatabase("song.db")
                sentinel.delete()
                managed.delete()
                Settings.replaceSharedForTest(null)
            }
        }

    @Test
    fun deletionRejectsForeignPathsAndSymlinksEvenWithoutRestoreValidation() =
        runBlocking {
            Settings.replaceSharedForTest(Settings(MapSettings()))
            val context = RuntimeEnvironment.getApplication()
            context.deleteDatabase("song.db")
            val database = getDatabaseBuilder(context).build()
            val sentinel = File(context.filesDir, "audio_cache-foreign").apply { writeBytes(ByteArray(2048)) }
            val link = File(File(context.filesDir, "audio_cache").apply { mkdirs() }, "foreign-link.opus")
            Files.createSymbolicLink(link.toPath(), sentinel.toPath())
            try {
                val manager = AudioCacheManager(context, database)
                for ((id, path, kind) in listOf(
                    Triple("foreign", sentinel, KIND_CACHE),
                    Triple("link", link, KIND_DOWNLOAD),
                )) {
                    database.dao().upsert(row(id, path, kind))
                }
                assertTrue(manager.clearCache())
                assertTrue(manager.clearDownloads())
                assertTrue(sentinel.exists())
                assertTrue(link.exists())
                assertTrue(database.dao().cachedAudioByLastAccessed(KIND_CACHE).isEmpty())
                assertTrue(database.dao().cachedAudioByLastAccessed(KIND_DOWNLOAD).isEmpty())
            } finally {
                database.close()
                context.deleteDatabase("song.db")
                link.delete()
                sentinel.delete()
                Settings.replaceSharedForTest(null)
            }
        }

    @Test
    fun localDocumentApprovalSurvivesRevocationAndRestartButImportedFolderDoesNotAuthorizeFiles() =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            context.deleteDatabase("song.db")
            val ownership = AtomicFile(File(context.noBackupFilesDir, "audio-document-trees"))
            ownership.delete()
            val authority = "restored-audio-documents"
            val providerInfo =
                ProviderInfo().apply {
                    this.authority = authority
                    packageName = context.packageName
                    name = UnavailableDocumentsProvider::class.java.name
                }
            shadowOf(context.packageManager).addResolveInfoForIntent(
                Intent(DocumentsContract.PROVIDER_INTERFACE),
                ResolveInfo().apply { this.providerInfo = providerInfo },
            )
            val provider = UnavailableDocumentsProvider().apply { attachInfo(context, providerInfo) }
            ShadowContentResolver.registerProviderInternal(authority, provider)
            val localTree = DocumentsContract.buildTreeDocumentUri(authority, "approved")
            val importedTree = DocumentsContract.buildTreeDocumentUri(authority, "imported")
            val localDocument = DocumentsContract.buildDocumentUriUsingTree(localTree, "approved/audio.opus")
            val importedDocument = DocumentsContract.buildDocumentUriUsingTree(importedTree, "imported/audio.opus")
            assertTrue(DocumentsContract.isDocumentUri(context, localDocument))
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(localTree, flags)
            Settings.replaceSharedForTest(
                Settings(MapSettings()).apply {
                    downloadLocation = AudioCacheManager.LOCATION_CUSTOM
                    customDownloadPath = importedTree.toString()
                },
            )
            val database = getDatabaseBuilder(context).build()
            try {
                database.dao().upsert(documentRow("approved", localDocument))
                database.dao().upsert(documentRow("imported", importedDocument))
                AudioCacheManager(context, database).discardUnmanagedAudioReferences()
                assertNotNull(database.dao().cachedAudio("approved"))
                assertNull(database.dao().cachedAudio("imported"))
                assertEquals(listOf(localTree.toString()), ownership.openRead().bufferedReader().use { it.readLines() })

                context.contentResolver.releasePersistableUriPermission(localTree, flags)
                assertTrue(context.contentResolver.persistedUriPermissions.isEmpty())
                database.dao().upsert(documentRow("imported", importedDocument))
                val restarted = AudioCacheManager(context, database)
                restarted.discardUnmanagedAudioReferences()
                assertNotNull(database.dao().cachedAudio("approved"))
                assertNull(database.dao().cachedAudio("imported"))
                assertFalse(restarted.clearDownloads())
                assertNotNull(database.dao().cachedAudio("approved"))
            } finally {
                database.close()
                context.deleteDatabase("song.db")
                context.contentResolver.releasePersistableUriPermission(localTree, flags)
                ownership.delete()
                Settings.replaceSharedForTest(null)
            }
        }

    private fun documentRow(
        id: String,
        uri: Uri,
    ) = CachedAudioEntity(
        id,
        id,
        "Artist",
        filePath = uri.toString(),
        fileSize = 2048L,
        cachedAt = 1,
        lastAccessedAt = 1,
        cacheLocation = AudioCacheManager.LOCATION_CUSTOM,
        kind = KIND_DOWNLOAD,
    )

    private class UnavailableDocumentsProvider : ContentProvider() {
        override fun onCreate(): Boolean = true

        override fun call(
            method: String,
            arg: String?,
            extras: Bundle?,
        ): Bundle = throw SecurityException("Document access revoked")

        override fun query(
            uri: Uri,
            projection: Array<out String>?,
            selection: String?,
            selectionArgs: Array<out String>?,
            sortOrder: String?,
        ): Cursor = throw SecurityException("Document access revoked")

        override fun getType(uri: Uri): String = "audio/ogg"

        override fun insert(
            uri: Uri,
            values: ContentValues?,
        ): Uri? = null

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = 0

        override fun delete(
            uri: Uri,
            selection: String?,
            selectionArgs: Array<out String>?,
        ): Int = throw SecurityException("Document access revoked")
    }

    private fun row(
        id: String,
        file: File,
        kind: String,
    ) = CachedAudioEntity(
        id,
        id,
        "Artist",
        filePath = file.path,
        fileSize = file.length(),
        cachedAt = 1,
        lastAccessedAt = 1,
        cacheLocation = "INTERNAL",
        kind = kind,
    )
}
