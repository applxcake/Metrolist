package com.metrolist.shared.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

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
}
