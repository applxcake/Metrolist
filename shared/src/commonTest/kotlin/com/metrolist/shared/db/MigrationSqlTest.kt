package com.metrolist.shared.db

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MigrationSqlTest {
    @Test
    fun cachedAudioKindIsAddedOnlyInVersion41() {
        val version40Create = MIGRATION_39_40_SQL.single()
        val version41Alter = MIGRATION_40_41_SQL.single()

        assertFalse(Regex("\\bkind\\b", RegexOption.IGNORE_CASE).containsMatchIn(version40Create))
        assertTrue(Regex("ADD COLUMN kind\\b", RegexOption.IGNORE_CASE).containsMatchIn(version41Alter))
    }
}
