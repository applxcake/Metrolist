package com.metrolist.shared.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class LinuxCredentialSelectionTest {
    @Test
    fun headerOnlyDefaultCannotHideSavedAccountsInAnotherCollection() {
        val stored = LinuxCredentialRecord("innerTubeCookie=SAPISID=saved\nlastFmSession=saved-lastfm", 1, "/login/1")
        val truncated = LinuxCredentialRecord("#Metrolist desktop secrets\n", 2, "/default/1")
        assertEquals(stored, selectLinuxCredentialRecord(listOf(truncated, stored)))
        assertEquals(stored, selectLinuxCredentialRecord(listOf(stored, truncated)))
    }

    @Test
    fun populatedDuplicatesUseModificationTimeAndStablePathInsteadOfSearchOrder() {
        val old = LinuxCredentialRecord("innerTubeCookie=SAPISID=old", 1, "/login/3")
        val current = LinuxCredentialRecord("innerTubeCookie=SAPISID=current", 2, "/login/2")
        val tied = LinuxCredentialRecord("innerTubeCookie=SAPISID=tied", 2, "/default/1")
        assertEquals(current, selectLinuxCredentialRecord(listOf(old, current, tied)))
        assertEquals(current, selectLinuxCredentialRecord(listOf(tied, current, old)))
    }

    @Test
    fun explicitClearOutranksOlderPopulatedDuplicates() {
        val old = LinuxCredentialRecord("innerTubeCookie=SAPISID=old", 1, "/login/1")
        val cleared = LinuxCredentialRecord("__metrolist_clear__=true", 2, "/default/1")
        assertEquals(cleared, selectLinuxCredentialRecord(listOf(old, cleared)))
    }

    @Test
    fun malformedRecordCannotSilentlyBecomeAnEmptySession() {
        assertFailsWith<IllegalArgumentException> {
            LinuxCredentialRecord("innerTubeCookie=\\uXYZW", 1, "/login/1")
        }
    }

    @Test
    fun unreadableDuplicatesDoNotHideAValidRecord() {
        val stored = parseLinuxCredentialRecord("innerTubeCookie=SAPISID=saved", 1, "/default/1")
        val malformed = parseLinuxCredentialRecord("innerTubeCookie=\\uXYZW", 3, "/login/1")
        val locked = parseLinuxCredentialRecord(null, 2, "/login/2")
        assertNotNull(stored)
        assertNull(malformed)
        assertNull(locked)
        assertEquals(stored, selectLinuxCredentialRecord(listOfNotNull(malformed, stored, locked)))
        assertEquals(stored, selectLinuxCredentialRecord(listOfNotNull(locked, stored, malformed)))
    }

    @Test
    fun onlyUnreadableRecordsLeaveSelectionUnresolved() {
        val records =
            listOfNotNull(
                parseLinuxCredentialRecord("innerTubeCookie=\\u12", 1, "/login/1"),
                parseLinuxCredentialRecord(null, 2, "/login/2"),
            )
        assertNull(selectLinuxCredentialRecord(records))
    }
}
