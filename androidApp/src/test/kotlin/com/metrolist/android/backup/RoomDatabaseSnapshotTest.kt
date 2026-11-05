package com.metrolist.android.backup

import androidx.room3.useWriterConnection
import androidx.sqlite.driver.AndroidSQLiteDriver
import com.metrolist.shared.db.entities.SongEntity
import com.metrolist.shared.db.getDatabaseBuilder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [24, 29, 34])
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class RoomDatabaseSnapshotTest {
    @Test
    fun snapshotRestoresCommittedWalDataAndLeavesSourceWritable() =
        runBlocking {
            val context = RuntimeEnvironment.getApplication()
            val source = context.getDatabasePath("song.db")
            val snapshot = File(context.cacheDir, "snapshot.db")
            context.deleteDatabase("song.db")
            val database = getDatabaseBuilder(context).build()
            try {
                database.dao().upsert(SongEntity(id = "saved", title = "Saved"))
                database.useWriterConnection { connection ->
                    connection.usePrepared("PRAGMA wal_autocheckpoint = 0") { it.step() }
                }
                database.dao().upsert(SongEntity(id = "wal", title = "Committed to WAL"))
                assertTrue(File("${source.path}-wal").length() > 0)
                database.createRoomDatabaseSnapshot(source, snapshot)
                database.dao().upsert(SongEntity(id = "later", title = "After snapshot"))
                AndroidSQLiteDriver().open(snapshot.path).use { connection ->
                    connection.prepare("SELECT id FROM song ORDER BY id").use { statement ->
                        val ids = buildList { while (statement.step()) add(statement.getText(0)) }
                        assertEquals(listOf("saved", "wal"), ids)
                    }
                    connection.prepare("PRAGMA integrity_check").use {
                        check(it.step())
                        assertEquals("ok", it.getText(0))
                    }
                }
                database.close()
                context.deleteDatabase("song.db")
                snapshot.copyTo(source)
                val restored = getDatabaseBuilder(context).build()
                try {
                    assertEquals(
                        "Committed to WAL",
                        restored
                            .dao()
                            .getSongById("wal")
                            ?.song
                            ?.title,
                    )
                    assertEquals(null, restored.dao().getSongById("later"))
                } finally {
                    restored.close()
                }
                assertFalse(File("${snapshot.path}-wal").exists())
            } finally {
                database.close()
                context.deleteDatabase("song.db")
                snapshot.delete()
            }
        }
}
