package com.metrolist.shared.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class HistorySchemaMigrationTest {
    @Test
    fun upgradeKeepsExistingEventTimeAndCascadesSnapshotsButNotProvenance() {
        val db = JdbcSQLiteDriver().open(":memory:")
        try {
            fun exec(sql: String) = db.prepare(sql).use { assertFalse(it.step()) }
            exec("PRAGMA foreign_keys = ON")
            exec("CREATE TABLE song (id TEXT PRIMARY KEY)")
            exec(
                "CREATE TABLE event (id INTEGER PRIMARY KEY, songId TEXT NOT NULL, timestamp INTEGER NOT NULL, playTime INTEGER NOT NULL, source TEXT NOT NULL, remoteFeedbackToken TEXT, remoteSynced INTEGER NOT NULL, FOREIGN KEY(songId) REFERENCES song(id))",
            )
            exec("INSERT INTO song VALUES ('song')")
            exec("INSERT INTO event VALUES (1,'song',1765000000000,30000,'LOCAL',NULL,0)")
            exec("INSERT INTO event VALUES (2,'song',1765000000001,240000,'YOUTUBE','remote',1)")
            MIGRATION_50_51.migrate(db)
            db.prepare("SELECT id, playTime, playTimeKnown, remoteFeedbackToken FROM event ORDER BY id").use {
                assertTrue(it.step())
                assertEquals(1L, it.getLong(0))
                assertEquals(30_000L, it.getLong(1))
                assertEquals(1L, it.getLong(2))
                assertTrue(it.step())
                assertEquals(2L, it.getLong(0))
                assertEquals(240_000L, it.getLong(1)) // Preserve the stored value; never count it as listened time.
                assertEquals(0L, it.getLong(2))
                assertEquals("remote", it.getText(3))
            }
            exec("INSERT INTO history_snapshot (eventId,title,artists) VALUES (1,'old','artist')")
            MIGRATION_51_52.migrate(db)
            db.prepare("SELECT artistNamesJson, albumId FROM history_snapshot WHERE eventId = 1").use {
                assertTrue(it.step())
                assertTrue(it.isNull(0)) // A v51 display string has no reliable artist boundaries.
                assertTrue(it.isNull(1))
            }
            exec("UPDATE history_snapshot SET remoteFeedbackToken = 'shared-token' WHERE eventId = 1")
            exec("INSERT INTO history_snapshot (eventId,title,artists,remoteFeedbackToken) VALUES (2,'other','artist','shared-token')")
            listOf("sorted_song_artist_map", "sorted_song_album_map", "playlist_song_map_preview").forEach {
                exec("CREATE VIEW $it AS SELECT 1")
            }
            MusicDatabase_AutoMigration_52_53_Impl().migrate(db)
            db.prepare("SELECT COUNT(*) FROM history_snapshot WHERE remoteFeedbackToken = 'shared-token'").use {
                assertTrue(it.step())
                assertEquals(2L, it.getLong(0))
            }
            db.prepare("PRAGMA index_info(index_history_snapshot_remoteFeedbackToken)").use {
                assertTrue(it.step())
                assertEquals("remoteFeedbackToken", it.getText(2))
            }
            exec("INSERT INTO history_provenance (source,legacyId,songId,playedAt,eventId) VALUES ('old',1,'song',1765000000000,1)")
            exec("DELETE FROM event WHERE id = 1")
            db.prepare("SELECT eventId FROM history_provenance WHERE legacyId = 1").use {
                assertTrue(it.step())
                assertTrue(it.isNull(0))
            }
            db.prepare("SELECT COUNT(*) FROM history_snapshot").use {
                assertTrue(it.step())
                assertEquals(1L, it.getLong(0))
            }
        } finally {
            db.close()
        }
    }
}
