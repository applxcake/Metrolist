package com.metrolist.android

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupMaintenanceTest {
    @Test
    fun successfulAuditSuppressesRepeatedColdStartsUntilItsDeadline() {
        val completed = 1_000_000L
        assertFalse(startupMaintenanceDue(completed, completed, STORAGE_AUDIT_INTERVAL_MS))
        assertFalse(startupMaintenanceDue(completed, completed + STORAGE_AUDIT_INTERVAL_MS - 1, STORAGE_AUDIT_INTERVAL_MS))
        assertTrue(startupMaintenanceDue(completed, completed + STORAGE_AUDIT_INTERVAL_MS, STORAGE_AUDIT_INTERVAL_MS))
    }

    @Test
    fun newRestoredAndClockRolledBackInstallationsAreAudited() {
        assertTrue(startupMaintenanceDue(0, 100, STORAGE_AUDIT_INTERVAL_MS))
        assertTrue(startupMaintenanceDue(200, 100, STORAGE_AUDIT_INTERVAL_MS))
        assertTrue(startupMaintenanceDue(-1, 100, STORAGE_AUDIT_INTERVAL_MS))
    }
}
