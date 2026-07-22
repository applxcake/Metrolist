package com.metrolist.android.backup

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupRestoreCompatibilityTest {
    @Test
    fun legacyAndKmpSchemasWithSameVersionRequireConversion() {
        assertTrue(
            shouldConvertRestoredDatabase(
                backupVersion = 38,
                backupIdentityHash = "bcf76ed36a3cb785f239e5cfbd28440e",
                currentVersion = 38,
                currentIdentityHash = "ab917eed5930e2e178a42ef5b3d591f2",
            ),
        )
    }

    @Test
    fun olderKmpSchemaRequiresConversion() {
        assertTrue(
            shouldConvertRestoredDatabase(
                backupVersion = 44,
                backupIdentityHash = "f9dcf29fe3bf6a19566c256ed40f3ab2",
                currentVersion = 45,
                currentIdentityHash = "e7e4f07ce4641e2a1c5ffc29f13c2b44",
            ),
        )
    }

    @Test
    fun currentKmpSchemaDoesNotRequireConversion() {
        assertFalse(
            shouldConvertRestoredDatabase(
                backupVersion = 45,
                backupIdentityHash = "e7e4f07ce4641e2a1c5ffc29f13c2b44",
                currentVersion = 45,
                currentIdentityHash = "e7e4f07ce4641e2a1c5ffc29f13c2b44",
            ),
        )
    }

    @Test
    fun databaseWithoutRoomIdentityRequiresConversion() {
        assertTrue(
            shouldConvertRestoredDatabase(
                backupVersion = 45,
                backupIdentityHash = null,
                currentVersion = 45,
                currentIdentityHash = "e7e4f07ce4641e2a1c5ffc29f13c2b44",
            ),
        )
    }
}
